package com.example.kadzakadrom

import android.content.Context
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.kadzakadrom.ui.main.MainScreen
import com.example.kadzakadrom.utils.NetworkBridge

class MainActivity : FragmentActivity() {

    private var networkBridge: NetworkBridge? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            android.util.Log.e("KAD_DEBUG_CRASH", "Uncaught exception in thread ${thread.name}", throwable)
        }

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1001)
            }
        }

        val prefs = getSharedPreferences("kad_za_kadrom", Context.MODE_PRIVATE)
        val isPushEnabled = prefs.getString("push_notifications_enabled", "true") != "false"
        if (isPushEnabled) {
            try {
                com.google.firebase.messaging.FirebaseMessaging.getInstance().subscribeToTopic("updates")
                    .addOnCompleteListener { task ->
                        if (task.isSuccessful) {
                            android.util.Log.d("KAD_DEBUG", "FCM Subscribed to topic 'updates' successfully")
                        }
                    }
            } catch (e: Exception) {
                android.util.Log.e("KAD_DEBUG", "FCM topic subscription error", e)
            }
        }

        val isBiometricEnabled = prefs.getString("biometric_enabled", "false") == "true"

        if (isBiometricEnabled) {
            promptBiometricUnlock {
                initAppUI()
            }
        } else {
            initAppUI()
        }
    }

    private fun promptBiometricUnlock(onSuccess: () -> Unit) {
        val executor = ContextCompat.getMainExecutor(this)
        val biometricPrompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Авторизация")
            .setSubtitle("Подтвердите личность для входа в приложение")
            .setNegativeButtonText("Отмена")
            .build()

        biometricPrompt.authenticate(promptInfo)
    }

    private fun initAppUI() {
        setContent {
            var isOffline by remember { mutableStateOf(false) }

            remember {
                NetworkBridge(this) { online ->
                    isOffline = !online
                }.also { networkBridge = it }
            }

            val prefs = remember { getSharedPreferences("kad_za_kadrom", Context.MODE_PRIVATE) }
            var themeMode by remember { mutableStateOf(prefs.getString("theme_mode", "system") ?: "system") }
            var dynamicColorEnabled by remember { mutableStateOf(prefs.getString("dynamic_color_enabled", "true") == "true") }

            val systemInDark = isSystemInDarkTheme()
            val useDarkTheme = when (themeMode) {
                "dark" -> true
                "light" -> false
                else -> systemInDark
            }

            // Тёмная фирменная палитра (:root из styles.css)
            val kadDarkColors = darkColorScheme(
                primary = Color(0xFFD8F278),          // --accent
                onPrimary = Color(0xFF10110F),
                primaryContainer = Color(0xFF20231D), // --surface-soft
                onPrimaryContainer = Color(0xFFD8F278),
                secondary = Color(0xFFD8F278),
                onSecondary = Color(0xFF10110F),
                background = Color(0xFF10110F),       // --bg
                onBackground = Color(0xFFF4F3ED),     // --text
                surface = Color(0xFF171916),          // --surface
                onSurface = Color(0xFFF4F3ED),
                surfaceVariant = Color(0xFF20231D),   // --surface-soft
                onSurfaceVariant = Color(0xFF999B8F), // --muted
                outline = Color(0x26ECF1DC)
            )

            // Светлая палитра (из styles.css для светлой темы)
            val kadLightColors = lightColorScheme(
                primary = Color(0xFF4F5212),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFE5ECC2),
                onPrimaryContainer = Color(0xFF1A1D05),
                secondary = Color(0xFF5F6220),
                onSecondary = Color.White,
                background = Color(0xFFF5F6F0),
                onBackground = Color(0xFF10110F),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF10110F),
                surfaceVariant = Color(0xFFEBECE5),
                onSurfaceVariant = Color(0xFF5F6055),
                outline = Color(0x2610110F)
            )

            val context = LocalContext.current
            val supportsDynamicColor = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S
            val colorScheme = when {
                supportsDynamicColor && dynamicColorEnabled -> {
                    if (useDarkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                }
                useDarkTheme -> kadDarkColors
                else -> kadLightColors
            }

            MaterialTheme(
                colorScheme = colorScheme
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainScreen(
                        isOffline = isOffline,
                        themeMode = themeMode,
                        onThemeModeChange = { newMode ->
                            themeMode = newMode
                            prefs.edit().putString("theme_mode", newMode).apply()
                        },
                        dynamicColorEnabled = dynamicColorEnabled,
                        onDynamicColorChange = { enabled ->
                            dynamicColorEnabled = enabled
                            prefs.edit().putString("dynamic_color_enabled", if (enabled) "true" else "false").apply()
                        }
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        networkBridge?.unregister()
        super.onDestroy()
    }
}
