package com.example.kadzakadrom

import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebView
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import org.json.JSONObject

class BiometricBridge(
    private val activity: FragmentActivity,
    private val webView: WebView
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun isBiometricAvailable(): Boolean {
        val biometricManager = BiometricManager.from(activity)
        return biometricManager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    @JavascriptInterface
    fun authenticate(title: String, subtitle: String, callbackFunction: String) {
        mainHandler.post {
            if (activity.isFinishing || activity.isDestroyed) return@post

            val executor = ContextCompat.getMainExecutor(activity)
            val biometricPrompt = BiometricPrompt(
                activity,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        super.onAuthenticationSucceeded(result)
                        val json = JSONObject().apply {
                            put("success", true)
                        }
                        webView.evaluateJavascript("window.$callbackFunction && window.$callbackFunction($json)", null)
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        super.onAuthenticationError(errorCode, errString)
                        val json = JSONObject().apply {
                            put("success", false)
                            put("errorCode", errorCode)
                            put("error", errString.toString())
                        }
                        webView.evaluateJavascript("window.$callbackFunction && window.$callbackFunction($json)", null)
                    }

                    override fun onAuthenticationFailed() {
                        super.onAuthenticationFailed()
                    }
                }
            )

            val promptInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title.ifEmpty { "Авторизация" })
                .setSubtitle(subtitle.ifEmpty { "Подтвердите личность" })
                .setNegativeButtonText("Отмена")
                .build()

            biometricPrompt.authenticate(promptInfo)
        }
    }
}
