package com.example.kadzakadrom

import android.content.Context
import android.webkit.JavascriptInterface

class PrefsBridge(context: Context) {
    private val prefs = context.getSharedPreferences("kad_za_kadrom", Context.MODE_PRIVATE)

    @JavascriptInterface
    fun get(key: String, default: String): String = prefs.getString(key, default) ?: default

    @JavascriptInterface
    fun set(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    @JavascriptInterface
    fun remove(key: String) {
        prefs.edit().remove(key).apply()
    }
}