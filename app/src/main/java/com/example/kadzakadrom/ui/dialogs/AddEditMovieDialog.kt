package com.example.kadzakadrom.ui.dialogs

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
import com.example.kadzakadrom.data.local.MovieEntity
import com.example.kadzakadrom.data.remote.ActorItem
import com.example.kadzakadrom.data.remote.MovieSearchRepository
import com.example.kadzakadrom.data.remote.getSafePosterUrl
import com.example.kadzakadrom.ui.components.shimmerLoading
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
    val description: String = "",
    val country: String = "",
    val seasonsInfo: String = "",
    val durationInfo: String = "",
    val castList: List<ActorItem> = emptyList(),
    val ageRating: String = ""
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

    var activeVoiceField by remember { mutableStateOf<String?>(null) }
    var showVoiceInputDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val launchVoiceInput = { field: String, prompt: String ->
        activeVoiceField = field
        showVoiceInputDialog = true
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
                        onClick = { type = "movie" },
                        colors = ButtonDefaults.buttonColors(containerColor = if (type == "movie") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Фильм")
                    }
                    Button(
                        onClick = { type = "series" },
                        colors = ButtonDefaults.buttonColors(containerColor = if (type == "series") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Сериал")
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Название") },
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

                        val finalStatus = if (status == "watched" && com.example.kadzakadrom.utils.isUpcomingRelease(year)) {
                            android.widget.Toast.makeText(
                                context,
                                "Фильм ещё не вышел! Статус изменён на «Буду смотреть».",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                            "want"
                        } else {
                            status
                        }

                        val movie = MovieEntity(
                            id = initialMovie?.id ?: trashedItem?.id ?: UUID.randomUUID().toString(),
                            title = trimmedTitle,
                            type = type,
                            status = finalStatus,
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

    if (showVoiceInputDialog) {
        VoiceInputDialog(
            promptText = if (activeVoiceField == "comment") "Произнесите комментарий..." else "Произнесите название...",
            onDismiss = { showVoiceInputDialog = false },
            onResult = { spoken ->
                if (activeVoiceField == "title") {
                    title = spoken
                } else if (activeVoiceField == "comment") {
                    comment = if (comment.isBlank()) spoken else "$comment $spoken"
                }
            }
        )
    }
}
