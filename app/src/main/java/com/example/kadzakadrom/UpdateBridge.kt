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

    fun downloadAndInstall(apkUrl: String) {
        if (downloading) return
        downloading = true

        executor.execute {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    !activity.packageManager.canRequestPackageInstalls()
                ) {
                    downloading = false
                    mainHandler.post {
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

                connection.inputStream.use { input ->
                    FileOutputStream(apkFile).use { output ->
                        val buffer = ByteArray(8192)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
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
                mainHandler.post {
                    Toast.makeText(
                        activity,
                        error.message ?: "Ошибка загрузки обновления",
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
