package com.example.kadzakadrom

import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.webkit.WebView
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class UpdateBridge(
    private val activity: Activity,
    private val webView: WebView
) {

    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable).apply { isDaemon = true }
    }
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile
    private var downloading = false

    @JavascriptInterface
    fun getCurrentVersion(): String {
        val info = activity.packageManager.getPackageInfo(activity.packageName, 0)
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
        return JSONObject().apply {
            put("versionCode", code)
            put("versionName", info.versionName ?: "")
        }.toString()
    }

    @JavascriptInterface
    fun checkForUpdate(versionJsonUrl: String) {
        executor.execute {
            try {
                val text = downloadText(versionJsonUrl)
                val json = JSONObject(text)
                val serverCode = json.optLong("versionCode", 0L)
                val currentInfo = JSONObject(getCurrentVersion())
                val currentCode = currentInfo.optLong("versionCode", 0L)

                val result = JSONObject().apply {
                    put("updateAvailable", serverCode > currentCode)
                    put("versionCode", serverCode)
                    put("versionName", json.optString("versionName", ""))
                    put("apkUrl", json.optString("apkUrl", ""))
                    put("changelog", json.optString("changelog", ""))
                    put("currentVersionCode", currentCode)
                    put("currentVersionName", currentInfo.optString("versionName", ""))
                }
                callJs("window.onUpdateChecked && window.onUpdateChecked($result)")
            } catch (error: Exception) {
                val err = JSONObject().apply {
                    put("error", error.message ?: "Ошибка проверки обновлений")
                }
                callJs("window.onUpdateChecked && window.onUpdateChecked($err)")
            }
        }
    }

    @JavascriptInterface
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
                        callJs(
                            "window.onUpdateError && window.onUpdateError(" +
                                    JSONObject.quote("Разрешите установку из этого источника и нажмите «Обновить» снова") +
                                    ")"
                        )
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

                val totalBytes = connection.contentLengthLong
                connection.inputStream.use { input ->
                    FileOutputStream(apkFile).use { output ->
                        val buffer = ByteArray(8192)
                        var downloadedBytes = 0L
                        var lastPercent = -1

                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloadedBytes += read
                            if (totalBytes > 0) {
                                val percent = ((downloadedBytes * 100) / totalBytes).toInt()
                                if (percent != lastPercent) {
                                    lastPercent = percent
                                    callJs("window.onUpdateProgress && window.onUpdateProgress($percent)")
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
                callJs(
                    "window.onUpdateError && window.onUpdateError(" +
                            JSONObject.quote(error.message ?: "Ошибка загрузки обновления") +
                            ")"
                )
            }
        }
    }

    private fun downloadText(url: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 15000
            readTimeout = 15000
            setRequestProperty("User-Agent", "KadZaKadrom")
        }
        return try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("Сервер вернул код $code")
            }
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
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
        callJs("window.onUpdateInstalling && window.onUpdateInstalling()")
    }

    private fun callJs(script: String) {
        mainHandler.post {
            if (activity.isFinishing || activity.isDestroyed) return@post
            webView.evaluateJavascript(script, null)
        }
    }
}