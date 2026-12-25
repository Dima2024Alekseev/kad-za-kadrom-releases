package com.example.kadzakadrom.utils

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log

class NativeSpeechManager(private val context: Context) : RecognitionListener {

    interface Listener {
        fun onReady()
        fun onBeginningOfSpeech()
        fun onRmsChanged(rmsdB: Float)
        fun onPartialResult(hypothesis: String)
        fun onFinalResult(hypothesis: String)
        fun onError(errorText: String)
    }

    private var speechRecognizer: SpeechRecognizer? = null
    private var listener: Listener? = null

    fun startListening(listener: Listener) {
        this.listener = listener
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            listener.onError("Распознавание речи недоступно на вашем устройстве")
            return
        }

        try {
            stop()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(this@NativeSpeechManager)
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            speechRecognizer?.startListening(intent)
        } catch (e: Exception) {
            Log.e("KAD_DEBUG", "NativeSpeechManager start error", e)
            listener.onError("Ошибка запуска микрофона: ${e.localizedMessage}")
        }
    }

    fun stop() {
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
            speechRecognizer = null
        } catch (e: Exception) {
            Log.e("KAD_DEBUG", "NativeSpeechManager stop error", e)
        }
    }

    override fun onReadyForSpeech(params: Bundle?) {
        listener?.onReady()
    }

    override fun onBeginningOfSpeech() {
        listener?.onBeginningOfSpeech()
    }

    override fun onRmsChanged(rmsdB: Float) {
        listener?.onRmsChanged(rmsdB)
    }

    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() {}

    override fun onError(error: Int) {
        val errorMsg = when (error) {
            SpeechRecognizer.ERROR_AUDIO -> "Ошибка записи звука"
            SpeechRecognizer.ERROR_CLIENT -> "Ошибка клиента речи"
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Нет разрешения на запись звука"
            SpeechRecognizer.ERROR_NETWORK -> "Нет подключения к интернету"
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Превышено время ожидания сети"
            SpeechRecognizer.ERROR_NO_MATCH -> "Речь не распознана, повторите"
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Движок речи занят"
            SpeechRecognizer.ERROR_SERVER -> "Ошибка сервера распознавания"
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Вы ничего не сказали"
            else -> "Ошибка распознавания (#$error)"
        }
        listener?.onError(errorMsg)
    }

    override fun onResults(results: Bundle?) {
        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
        val text = matches?.firstOrNull() ?: ""
        if (text.isNotBlank()) {
            listener?.onFinalResult(text)
        }
    }

    override fun onPartialResults(partialResults: Bundle?) {
        val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
        val text = matches?.firstOrNull() ?: ""
        if (text.isNotBlank()) {
            listener?.onPartialResult(text)
        }
    }

    override fun onEvent(eventType: Int, params: Bundle?) {}
}
