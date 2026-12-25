package com.example.kadzakadrom.utils

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

class VoskManager(private val context: Context) : RecognitionListener {

    interface Listener {
        fun onPartialResult(hypothesis: String)
        fun onFinalResult(hypothesis: String)
        fun onError(e: Exception)
        fun onModelLoadingProgress(progressText: String)
    }

    private var model: Model? = null
    private var speechService: SpeechService? = null
    private var listener: Listener? = null

    suspend fun startListening(listener: Listener) {
        this.listener = listener
        withContext(Dispatchers.IO) {
            try {
                val modelDir = File(context.filesDir, "vosk-model-small-ru")
                if (model == null) {
                    if (!modelDir.exists() || modelDir.listFiles().isNullOrEmpty()) {
                        withContext(Dispatchers.Main) {
                            listener.onModelLoadingProgress("Инициализация русской офлайн-модели...")
                        }
                        downloadAndUnzipModel(modelDir, listener)
                    }
                    model = Model(modelDir.absolutePath)
                }

                val recognizer = Recognizer(model, 16000.0f)
                speechService = SpeechService(recognizer, 16000.0f).apply {
                    startListening(this@VoskManager)
                }
            } catch (e: Exception) {
                Log.e("KAD_DEBUG", "VoskManager start error", e)
                withContext(Dispatchers.Main) {
                    listener.onError(e)
                }
            }
        }
    }

    private suspend fun downloadAndUnzipModel(targetDir: File, listener: Listener) {
        val modelUrl = "https://alphacephei.com/vosk/models/vosk-model-small-ru-0.22.zip"
        val zipFile = File(context.cacheDir, "vosk_model_ru.zip")
        try {
            val connection = (URL(modelUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 12000
                readTimeout = 12000
            }
            if (connection.responseCode == 200) {
                var downloadedBytes = 0
                connection.inputStream.use { input ->
                    FileOutputStream(zipFile).use { output ->
                        val buffer = ByteArray(16384)
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            downloadedBytes += read
                            val mb = String.format(java.util.Locale.US, "%.1f MB", downloadedBytes / (1024f * 1024f))
                            withContext(Dispatchers.Main) {
                                listener.onModelLoadingProgress("Загрузка офлайн-модели речи: $mb")
                            }
                        }
                    }
                }
                withContext(Dispatchers.Main) {
                    listener.onModelLoadingProgress("Распаковка модели речи...")
                }
                unzip(zipFile, targetDir.parentFile ?: context.filesDir)
                zipFile.delete()
            } else {
                throw Exception("Ошибка HTTP ${connection.responseCode} при скачивании модели речи")
            }
        } catch (e: Exception) {
            zipFile.delete()
            throw e
        }
    }

    private fun unzip(zipFile: File, targetDir: File) {
        ZipInputStream(zipFile.inputStream()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val name = entry.name.replace("vosk-model-small-ru-0.22", "vosk-model-small-ru")
                val newFile = File(targetDir, name)
                if (entry.isDirectory) {
                    newFile.mkdirs()
                } else {
                    newFile.parentFile?.mkdirs()
                    FileOutputStream(newFile).use { fos ->
                        zis.copyTo(fos)
                    }
                }
                entry = zis.nextEntry
            }
        }
    }

    fun stop() {
        try {
            speechService?.stop()
            speechService?.shutdown()
            speechService = null
        } catch (e: Exception) {
            Log.e("KAD_DEBUG", "Vosk stop error", e)
        }
    }

    override fun onPartialResult(hypothesis: String?) {
        hypothesis?.let {
            val text = parseVoskJson(it, "partial")
            if (text.isNotBlank()) {
                listener?.onPartialResult(text)
            }
        }
    }

    override fun onResult(hypothesis: String?) {
        hypothesis?.let {
            val text = parseVoskJson(it, "text")
            if (text.isNotBlank()) {
                listener?.onFinalResult(text)
            }
        }
    }

    override fun onFinalResult(hypothesis: String?) {
        hypothesis?.let {
            val text = parseVoskJson(it, "text")
            if (text.isNotBlank()) {
                listener?.onFinalResult(text)
            }
        }
    }

    override fun onError(exception: java.lang.Exception?) {
        exception?.let { listener?.onError(it) }
    }

    override fun onTimeout() {
        stop()
    }

    private fun parseVoskJson(jsonStr: String, key: String): String {
        return try {
            JSONObject(jsonStr).optString(key, "")
        } catch (_: Exception) {
            ""
        }
    }
}
