package com.example.kadzakadrom

import android.content.Context
import android.webkit.JavascriptInterface
import android.webkit.WebView
import com.google.firebase.messaging.FirebaseMessaging
import org.json.JSONObject

class PushBridge(
    private val context: Context,
    private val webView: WebView
) {

    @JavascriptInterface
    fun getFcmToken(callbackFunction: String) {
        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            val token = if (task.isSuccessful) task.result else ""
            val json = JSONObject().apply {
                put("token", token)
                put("success", task.isSuccessful)
            }
            webView.post {
                webView.evaluateJavascript("window.$callbackFunction && window.$callbackFunction($json)", null)
            }
        }
    }

    @JavascriptInterface
    fun subscribeToTopic(topic: String) {
        FirebaseMessaging.getInstance().subscribeToTopic(topic)
    }

    @JavascriptInterface
    fun unsubscribeFromTopic(topic: String) {
        FirebaseMessaging.getInstance().unsubscribeFromTopic(topic)
    }
}
