package com.example.kadzakadrom

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts

class FileChooserClient(private val activity: Activity) : WebChromeClient() {

    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private var launcher: ActivityResultLauncher<Intent>? = null

    init {
        if (activity is ComponentActivity) {
            launcher = activity.registerForActivityResult(
                ActivityResultContracts.StartActivityForResult()
            ) { result ->
                val data = result.data
                val results = if (result.resultCode == Activity.RESULT_OK && data != null) {
                    data.data?.let { arrayOf(it) } ?: emptyArray()
                } else {
                    emptyArray()
                }
                filePathCallback?.onReceiveValue(results)
                filePathCallback = null
            }
        }
    }

    override fun onShowFileChooser(
        webView: WebView,
        callback: ValueCallback<Array<Uri>>,
        params: FileChooserParams
    ): Boolean {
        filePathCallback?.onReceiveValue(null)
        filePathCallback = callback
        val intent = params.createIntent()
        return try {
            launcher?.launch(intent)
            true
        } catch (e: Exception) {
            filePathCallback = null
            false
        }
    }
}