package com.example.kadzakadrom

import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class UpdateBridge(
    private val activity: Activity
) {

    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable).apply { isDaemon = true }
    }
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var downloading = false

    fun downloadAndInstall(
        apkUrl: String,
        onProgress: (progressFraction: Float, downloadedMb: Double, totalMb: Double) -> Unit = { _, _, _ -> },
        onStart: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (downloading) return
        downloading = true

        mainHandler.post { onStart() }

        executor.execute {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    !activity.packageManager.canRequestPackageInstalls()
                ) {
                    downloading = false
                    mainHandler.post {
                        onError("Требуется разрешение на установку")
                        val intent = Intent(
                            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:${activity.packageName}")
                        )
                        activity.startActivity(intent)
                        Toast.makeText(
                            activity,
                            "Разрешите установку из этого источника и нажмите «Обновить» снова",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    return@execute
                }

                val updatesDir = File(activity.cacheDir, "updates").apply { mkdirs() }
                val apkFile = File(updatesDir, "update.apk")
                if (apkFile.exists()) apkFile.delete()

                val connection = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 20000
                    readTimeout = 30000
                    setRequestProperty("User-Agent", "KadZaKadrom")
                }
                connection.connect()

                val responseCode = connection.responseCode
                if (responseCode !in 200..299) {
                    connection.disconnect()
                    throw IllegalStateException("Сервер вернул код $responseCode")
                }

                val fileLength = connection.contentLengthLong
                var totalRead = 0L
                var lastProgressReportTime = 0L

                connection.inputStream.use { input ->
                    FileOutputStream(apkFile).use { output ->
                        val buffer = ByteArray(8192)
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            totalRead += read

                            val now = System.currentTimeMillis()
                            if (now - lastProgressReportTime > 80 || (fileLength > 0 && totalRead == fileLength)) {
                                lastProgressReportTime = now
                                val progress = if (fileLength > 0) totalRead.toFloat() / fileLength.toFloat() else -1f
                                val downloadedMb = totalRead.toDouble() / (1024.0 * 1024.0)
                                val totalMb = if (fileLength > 0) fileLength.toDouble() / (1024.0 * 1024.0) else 0.0
                                mainHandler.post {
                                    onProgress(progress, downloadedMb, totalMb)
                                }
                            }
                        }
                    }
                }
                connection.disconnect()

                if (!apkFile.exists() || apkFile.length() == 0L) {
                    throw IllegalStateException("Скачанный файл пуст")
                }

                mainHandler.post {
                    installingApk(apkFile)
                    downloading = false
                }
            } catch (error: Exception) {
                downloading = false
                val msg = error.message ?: "Ошибка загрузки обновления"
                mainHandler.post {
                    onError(msg)
                    Toast.makeText(
                        activity,
                        msg,
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private fun installingApk(apkFile: File) {
        if (activity.isFinishing || activity.isDestroyed) return
        val uri = FileProvider.getUriForFile(
            activity,
            "${activity.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            clipData = ClipData.newRawUri("apk", uri)
        }
        activity.startActivity(intent)
        activity.finishAndRemoveTask()
    }
}
