package com.example.kadzakadrom.ui.dialogs

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.kadzakadrom.utils.NativeSpeechManager

@Composable
fun VoiceInputDialog(
    promptText: String = "Произнесите название...",
    onDismiss: () -> Unit,
    onResult: (String) -> Unit
) {
    val context = LocalContext.current
    val speechManager = remember { NativeSpeechManager(context) }
    val focusRequester = remember { FocusRequester() }

    var recognizedText by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf("Говорите...") }
    var isListening by remember { mutableStateOf(false) }
    var hasError by remember { mutableStateOf(false) }
    var rmsdBValue by remember { mutableFloatStateOf(0f) }

    val systemSpeechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spokenText = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spokenText.isNullOrBlank()) {
                onResult(spokenText)
                onDismiss()
            } else {
                onDismiss()
            }
        } else {
            onDismiss()
        }
    }

    val launchSystemSpeech = {
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
                putExtra(RecognizerIntent.EXTRA_PROMPT, promptText)
            }
            systemSpeechLauncher.launch(intent)
        } catch (e: Exception) {
            hasError = true
            statusMessage = "Служба речи не установлена. Введите текст или нажмите 🎙️ на клавиатуре:"
        }
    }

    fun startListeningService() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            launchSystemSpeech()
            return
        }

        hasError = false
        speechManager.startListening(object : NativeSpeechManager.Listener {
            override fun onReady() {
                statusMessage = "Слушаю вас..."
                isListening = true
                hasError = false
            }

            override fun onBeginningOfSpeech() {
                statusMessage = "Слушаю..."
                isListening = true
            }

            override fun onRmsChanged(rmsdB: Float) {
                rmsdBValue = rmsdB
            }

            override fun onPartialResult(hypothesis: String) {
                recognizedText = hypothesis
                statusMessage = "Слушаю..."
                isListening = true
            }

            override fun onFinalResult(hypothesis: String) {
                recognizedText = hypothesis
                statusMessage = "Готово"
                isListening = false
            }

            override fun onError(errorText: String) {
                hasError = true
                statusMessage = "$errorText. Введите текст или нажмите 🎙️ на клавиатуре:"
                isListening = false
            }
        })
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            startListeningService()
        } else {
            hasError = true
            statusMessage = "Нет разрешения на микрофон"
        }
    }

    LaunchedEffect(Unit) {
        val permissionCheck = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
        if (permissionCheck == PackageManager.PERMISSION_GRANTED) {
            startListeningService()
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            speechManager.stop()
        }
    }

    val liveScale = remember(rmsdBValue, isListening) {
        if (isListening && rmsdBValue > 0f) {
            (1f + (rmsdBValue.coerceIn(0f, 10f) / 12f)).coerceIn(1f, 1.4f)
        } else 1f
    }

    Dialog(
        onDismissRequest = {
            speechManager.stop()
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Голосовой ввод",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )

                // Динамическая пульсирующая иконка микрофона
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(80.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .scale(liveScale)
                            .background(
                                color = if (isListening) MaterialTheme.colorScheme.primary.copy(alpha = 0.3f) else MaterialTheme.colorScheme.surfaceVariant,
                                shape = CircleShape
                            )
                    )
                    Surface(
                        shape = CircleShape,
                        color = if (isListening) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(52.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = null,
                                tint = if (isListening) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }

                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (hasError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                // Текстовое поле ввода (поддерживает и ручной ввод, и микрофон клавиатуры!)
                OutlinedTextField(
                    value = recognizedText,
                    onValueChange = { recognizedText = it },
                    placeholder = { Text(promptText, style = MaterialTheme.typography.bodyMedium) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    trailingIcon = {
                        Icon(Icons.Default.Keyboard, contentDescription = "Клавиатура", tint = MaterialTheme.colorScheme.primary)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            speechManager.stop()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Отмена")
                    }

                    Button(
                        onClick = {
                            speechManager.stop()
                            if (recognizedText.isNotBlank()) {
                                onResult(recognizedText)
                            }
                            onDismiss()
                        },
                        enabled = recognizedText.isNotBlank(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Применить")
                    }
                }
            }
        }
    }
}
