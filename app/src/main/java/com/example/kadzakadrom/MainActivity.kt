package com.example.kadzakadrom

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewClientCompat

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var prefsBridge: PrefsBridge
    private var lastInsets: WindowInsetsCompat? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1001)
            }
        }

        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = false

        webView = WebView(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#10110f"))
        }
        setContentView(webView)

        // Получаем insets через Compat-слушатель (работает на API 24+)
        ViewCompat.setOnApplyWindowInsetsListener(webView) { _, insets ->
            lastInsets = insets
            applySafeAreaToWebView(insets)
            insets
        }
        webView.requestApplyInsets()

        val assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        webView.webViewClient = object : WebViewClientCompat() {
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): WebResourceResponse? = assetLoader.shouldInterceptRequest(request.url)

            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean {
                val url = request.url.toString()
                if (url.startsWith("https://appassets.androidplatform.net")) return false
                startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, request.url))
                return true
            }

            override fun onPageFinished(view: WebView, url: String) {
                super.onPageFinished(view, url)
                // Повторно применяем insets после загрузки HTML,
                // иначе переменные --safe-* сбрасываются новым документом
                lastInsets?.let { applySafeAreaToWebView(it) }
            }
        }

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            mediaPlaybackRequiresUserGesture = false
            cacheMode = WebSettings.LOAD_DEFAULT
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            @Suppress("DEPRECATION")
            allowFileAccessFromFileURLs = false
            @Suppress("DEPRECATION")
            allowUniversalAccessFromFileURLs = false
        }

        webView.webChromeClient = FileChooserClient(this)

        prefsBridge = PrefsBridge(this)
        webView.addJavascriptInterface(prefsBridge, "NativePrefs")

        // Мост для проверки обновлений и установки APK
        webView.addJavascriptInterface(UpdateBridge(this, webView), "AndroidUpdate")

        // Мост для Push-уведомлений (FCM)
        webView.addJavascriptInterface(PushBridge(this, webView), "NativePush")
        com.google.firebase.messaging.FirebaseMessaging.getInstance().subscribeToTopic("updates")

        // Мост для биометрической аутентификации
        webView.addJavascriptInterface(BiometricBridge(this, webView), "NativeBiometric")

        webView.loadUrl("https://appassets.androidplatform.net/assets/index.html")

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                webView.evaluateJavascript(
                    "(function(){" +
                            "var d=document.querySelector('dialog[open]');" +
                            "if(d){d.close();return 'closed';}" +
                            "if(window.__goBack){return window.__goBack();}" +
                            "return 'exit';})();"
                ) { result ->
                    if (result != null && result.contains("exit")) finish()
                }
            }
        })
    }

    private fun applySafeAreaToWebView(insets: WindowInsetsCompat) {
        val bars = insets.getInsets(
            WindowInsetsCompat.Type.systemBars() or
                    WindowInsetsCompat.Type.displayCutout()
        )
        val density = resources.displayMetrics.density
        val top = (bars.top / density).toInt()
        val bottom = (bars.bottom / density).toInt()
        val left = (bars.left / density).toInt()
        val right = (bars.right / density).toInt()

        webView.evaluateJavascript(
            "(function(){" +
                    "var r=document.documentElement;" +
                    "if(!r)return;" +
                    "r.style.setProperty('--safe-top','${top}px');" +
                    "r.style.setProperty('--safe-bottom','${bottom}px');" +
                    "r.style.setProperty('--safe-left','${left}px');" +
                    "r.style.setProperty('--safe-right','${right}px');" +
                    "})();",
            null
        )
    }

    override fun onPause() {
        super.onPause()
        webView.onPause()
    }

    override fun onResume() {
        super.onResume()
        webView.onResume()
        webView.requestApplyInsets()
    }

    override fun onDestroy() {
        webView.destroy()
        super.onDestroy()
    }
}