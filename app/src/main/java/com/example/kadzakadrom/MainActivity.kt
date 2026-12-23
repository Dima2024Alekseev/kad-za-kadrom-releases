package com.example.kadzakadrom

import android.content.Context
import android.os.Bundle
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent

class MainActivity : FragmentActivity() {

    private var networkBridge: NetworkBridge? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1001)
            }
        }

        val prefs = getSharedPreferences("kad_za_kadrom", Context.MODE_PRIVATE)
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

            val darkColors = darkColorScheme(
                primary = androidx.compose.ui.graphics.Color(0xFF4F46E5),
                onPrimary = androidx.compose.ui.graphics.Color.White,
                background = androidx.compose.ui.graphics.Color(0xFF10110f),
                onBackground = androidx.compose.ui.graphics.Color(0xFFf3f4f6),
                surface = androidx.compose.ui.graphics.Color(0xFF161715),
                onSurface = androidx.compose.ui.graphics.Color(0xFFf3f4f6),
                surfaceVariant = androidx.compose.ui.graphics.Color(0xFF1f211d),
                onSurfaceVariant = androidx.compose.ui.graphics.Color(0xFF9ca3af)
            )

            MaterialTheme(
                colorScheme = darkColors
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainScreen(isOffline = isOffline)
                }
            }
        }
    }

    override fun onDestroy() {
        networkBridge?.unregister()
        super.onDestroy()
    }
}
