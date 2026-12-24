package com.example.kadzakadrom

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

data class CinemetaCandidate(
    val id: String,
    val title: String,
    val type: String,
    val year: String,
    val poster: String,
    val genre: String,
    val rating: Float,
    val description: String = ""
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditMovieDialog(
    initialMovie: MovieEntity? = null,
    defaultStatus: String = "watched",
    existingMovies: List<MovieEntity> = emptyList(),
    isOffline: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (MovieEntity) -> Unit
) {
    var title by remember { mutableStateOf(initialMovie?.title ?: "") }
    var type by remember { mutableStateOf(initialMovie?.type ?: "movie") }
    var status by remember { mutableStateOf(initialMovie?.status ?: defaultStatus) }
    var rating by remember { mutableStateOf(initialMovie?.rating?.let { if (it > 0f) String.format(java.util.Locale.US, "%.1f", it) else "" } ?: "") }
    var comment by remember { mutableStateOf(initialMovie?.comment ?: "") }
    var year by remember { mutableStateOf(initialMovie?.year ?: "") }
    var genre by remember { mutableStateOf(initialMovie?.genre ?: "") }
    var imageUri by remember { mutableStateOf(initialMovie?.image ?: "") }

    var candidates by remember { mutableStateOf<List<CinemetaCandidate>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var isFetchingDetails by remember { mutableStateOf(false) }
    var userIsTyping by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    var activeVoiceField by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val searchRepository = remember(context) { MovieSearchRepository(context) }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spokenText = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spokenText.isNullOrBlank()) {
                if (activeVoiceField == "title") {
                    title = spokenText
                    userIsTyping = true
                } else if (activeVoiceField == "comment") {
                    comment = if (comment.isBlank()) spokenText else "$comment $spokenText"
                }
            }
        }
    }

    val launchVoiceInput = { field: String, prompt: String ->
        activeVoiceField = field
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
                putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
            }
            speechLauncher.launch(intent)
        } catch (e: Exception) {
            android.widget.Toast.makeText(context, "Голосовой ввод недоступен на вашем устройстве", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    // Поиск выполняется с задержкой debounce (350 мс) только когда пользователь непосредственно печатает
    LaunchedEffect(title, userIsTyping, type) {
        if (!userIsTyping || title.trim().length < 2) {
            candidates = emptyList()
            return@LaunchedEffect
        }
        delay(350)
        isSearching = true
        try {
            candidates = searchRepository.searchMovieOrSeries(title.trim(), type)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            candidates = emptyList()
        } finally {
            isSearching = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialMovie == null) "Добавить фильм / сериал" else "Редактировать") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 500.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isOffline) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.WifiOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Нет подключения к интернету. Добавление и поиск по сети недоступны — введите данные вручную.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            type = "movie"
                            if (title.trim().length >= 2) userIsTyping = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = if (type == "movie") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Фильм")
                    }
                    Button(
                        onClick = {
                            type = "series"
                            if (title.trim().length >= 2) userIsTyping = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = if (type == "series") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Сериал")
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        userIsTyping = true
                    },
                    label = { Text("Название (поиск...)") },
                    trailingIcon = {
                        IconButton(onClick = { launchVoiceInput("title", "Произнесите название...") }) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = "Голосовой ввод",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                if (isSearching || isFetchingDetails) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                if (candidates.isNotEmpty()) {
                    Text("Результаты Кинопоиска (нажмите для выбора):", style = MaterialTheme.typography.bodySmall)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        candidates.take(8).forEach { candidate ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        userIsTyping = false
                                        candidates = emptyList()

                                        // 1. Мгновенное автозаполнение из превью Кинопоиска в 0 мс!
                                        title = candidate.title
                                        type = candidate.type
                                        if (candidate.year.isNotBlank()) year = candidate.year
                                        if (candidate.genre.isNotBlank()) genre = candidate.genre
                                        if (candidate.poster.isNotBlank()) imageUri = getSafePosterUrl(candidate.poster)
                                        if (candidate.rating > 0f) rating = String.format(java.util.Locale.US, "%.1f", candidate.rating)
                                        if (candidate.description.isNotBlank()) comment = candidate.description

                                        // 2. В фоновом режиме подтягиваем полный синопсис и детали Кинопоиска
                                        scope.launch {
                                            isFetchingDetails = true
                                            try {
                                                val details = searchRepository.fetchMovieDetails(candidate.id, candidate.type)
                                                if (details != null) {
                                                    if (details.title.isNotBlank()) title = details.title
                                                    if (details.year.isNotBlank()) year = details.year
                                                    if (details.genre.isNotBlank()) genre = details.genre
                                                    if (details.poster.isNotBlank()) imageUri = getSafePosterUrl(details.poster)
                                                    if (details.rating > 0f) rating = String.format(java.util.Locale.US, "%.1f", details.rating)
                                                    if (details.description.isNotBlank()) comment = details.description
                                                }
                                            } catch (e: Exception) {
                                                Log.e("KAD_DEBUG", "Error fetching candidate details", e)
                                            } finally {
                                                isFetchingDetails = false
                                            }
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val posterUrl = candidate.poster.trim()
                                    var isCandidateImageLoading by remember(posterUrl) { mutableStateOf(posterUrl.isNotBlank()) }
                                    var isCandidateImageError by remember(posterUrl) { mutableStateOf(posterUrl.isBlank()) }

                                    Box(
                                        modifier = Modifier
                                            .size(40.dp, 60.dp)
                                            .clip(MaterialTheme.shapes.extraSmall)
                                    ) {
                                        if (isCandidateImageError) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                modifier = Modifier.fillMaxSize()
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.fillMaxSize()
                                                ) {
                                                    Icon(
                                                        imageVector = if (candidate.type == "series") Icons.Default.Tv else Icons.Default.Movie,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                                        modifier = Modifier.size(22.dp)
                                                    )
                                                }
                                            }
                                        } else {
                                            if (isCandidateImageLoading) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .shimmerLoading()
                                                )
                                            }
                                            AsyncImage(
                                                model = getSafePosterUrl(posterUrl),
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                onLoading = { isCandidateImageLoading = true },
                                                onSuccess = {
                                                    isCandidateImageLoading = false
                                                    isCandidateImageError = false
                                                },
                                                onError = {
                                                    isCandidateImageLoading = false
                                                    isCandidateImageError = true
                                                },
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        val kindTag = if (candidate.type == "series") " [Сериал]" else " [Фильм]"
                                        Text("${candidate.title}$kindTag", style = MaterialTheme.typography.bodyMedium)
                                        Text("${candidate.year} • ${candidate.genre}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = year,
                    onValueChange = { year = it },
                    label = { Text("Год") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = genre,
                    onValueChange = { genre = it },
                    label = { Text("Жанр") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = rating,
                    onValueChange = { rating = it },
                    label = { Text("Рейтинг (0-10)") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    label = { Text("Комментарий / Описание") },
                    trailingIcon = {
                        IconButton(onClick = { launchVoiceInput("comment", "Надиктуйте описание...") }) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = "Голосовой ввод",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val context = LocalContext.current
            Button(
                onClick = {
                    val trimmedTitle = title.trim()
                    Log.d("KAD_DEBUG", "Confirm button clicked! Title='$trimmedTitle'")
                    if (trimmedTitle.isNotBlank()) {
                        val targetId = initialMovie?.id

                        // 1. Проверяем дубликат среди АКТИВНЫХ элементов коллекции (не в корзине)
                        val activeDuplicate = existingMovies.find { existing ->
                            !existing.isTrash &&
                            existing.id != targetId &&
                            existing.title.trim().equals(trimmedTitle, ignoreCase = true) &&
                            existing.type == type
                        }

                        if (activeDuplicate != null) {
                            val kindText = if (type == "series") "Сериал" else "Фильм"
                            android.widget.Toast.makeText(
                                context,
                                "$kindText «$trimmedTitle» уже добавлен в коллекцию",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                            return@Button
                        }

                        // 2. Проверяем, находится ли этот фильм/сериал в КОРЗИНЕ
                        val trashedItem = existingMovies.find { existing ->
                            existing.isTrash &&
                            existing.id != targetId &&
                            existing.title.trim().equals(trimmedTitle, ignoreCase = true) &&
                            existing.type == type
                        }

                        val movie = MovieEntity(
                            id = initialMovie?.id ?: trashedItem?.id ?: UUID.randomUUID().toString(),
                            title = trimmedTitle,
                            type = type,
                            status = status,
                            rating = rating.replace(',', '.').toFloatOrNull() ?: 0f,
                            comment = comment,
                            image = imageUri,
                            year = year,
                            genre = genre,
                            dateAdded = initialMovie?.dateAdded ?: trashedItem?.dateAdded ?: System.currentTimeMillis().toString(),
                            isTrash = false // Автоматически восстанавливаем из корзины!
                        )
                        Log.d("KAD_DEBUG", "Created MovieEntity: $movie")
                        onSave(movie)

                        val toastMsg = if (trashedItem != null) {
                            "Восстановлено из Корзины: ${movie.title}"
                        } else if (initialMovie != null) {
                            "Обновлено: ${movie.title}"
                        } else {
                            "Сохранено: ${movie.title}"
                        }
                        android.widget.Toast.makeText(context, toastMsg, android.widget.Toast.LENGTH_SHORT).show()

                        onDismiss()
                    } else {
                        Log.d("KAD_DEBUG", "Title is blank! Cannot save.")
                        val kindText = if (type == "series") "сериала" else "фильма"
                        android.widget.Toast.makeText(context, "Укажите название $kindText", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            ) {
                Text("Сохранить")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    )
}
