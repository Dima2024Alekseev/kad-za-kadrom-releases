package com.example.kadzakadrom

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

data class CinemetaCandidate(
    val id: String,
    val title: String,
    val type: String,
    val year: String,
    val poster: String,
    val genre: String,
    val rating: Float
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditMovieDialog(
    initialMovie: MovieEntity? = null,
    onDismiss: () -> Unit,
    onSave: (MovieEntity) -> Unit
) {
    var title by remember { mutableStateOf(initialMovie?.title ?: "") }
    var type by remember { mutableStateOf(initialMovie?.type ?: "movie") }
    var status by remember { mutableStateOf(initialMovie?.status ?: "watched") }
    var rating by remember { mutableStateOf(initialMovie?.rating?.toString() ?: "0") }
    var comment by remember { mutableStateOf(initialMovie?.comment ?: "") }
    var year by remember { mutableStateOf(initialMovie?.year ?: "") }
    var genre by remember { mutableStateOf(initialMovie?.genre ?: "") }
    var imageUri by remember { mutableStateOf(initialMovie?.image ?: "") }

    var candidates by remember { mutableStateOf<List<CinemetaCandidate>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var skipSearch by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var searchJob: Job? = null

    // Автопоиск через Cinemeta при вводе названия
    LaunchedEffect(title) {
        if (initialMovie != null || title.length < 2 || skipSearch) {
            skipSearch = false
            return@LaunchedEffect
        }
        searchJob?.cancel()
        searchJob = scope.launch {
            delay(400) // Debounce
            isSearching = true
            try {
                candidates = searchCinemeta(title)
            } catch (e: Exception) {
                candidates = emptyList()
            } finally {
                isSearching = false
            }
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
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Название (поиск в сети)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                if (isSearching) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                if (candidates.isNotEmpty()) {
                    Text("Результаты поиска:", style = MaterialTheme.typography.bodySmall)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        candidates.take(5).forEach { candidate ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        skipSearch = true
                                        title = candidate.title
                                        type = candidate.type
                                        year = candidate.year
                                        genre = candidate.genre
                                        imageUri = candidate.poster
                                        rating = candidate.rating.toInt().toString()
                                        candidates = emptyList()
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (candidate.poster.isNotBlank()) {
                                        AsyncImage(
                                            model = candidate.poster,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.size(40.dp, 60.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(candidate.title, style = MaterialTheme.typography.bodyMedium)
                                        Text("${candidate.year} • ${candidate.genre}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { status = "watched" },
                        colors = ButtonDefaults.buttonColors(containerColor = if (status == "watched") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Просмотрено")
                    }
                    Button(
                        onClick = { status = "want" },
                        colors = ButtonDefaults.buttonColors(containerColor = if (status == "want") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Хочу")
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
                    label = { Text("Комментарий / Заметка") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        val movie = MovieEntity(
                            id = initialMovie?.id ?: UUID.randomUUID().toString(),
                            title = title,
                            type = type,
                            status = status,
                            rating = rating.toIntOrNull() ?: 0,
                            comment = comment,
                            image = imageUri,
                            year = year,
                            genre = genre,
                            dateAdded = initialMovie?.dateAdded ?: System.currentTimeMillis().toString()
                        )
                        onSave(movie)
                        onDismiss()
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

private suspend fun searchCinemeta(query: String): List<CinemetaCandidate> = withContext(Dispatchers.IO) {
    val results = mutableListOf<CinemetaCandidate>()
    val kinds = listOf("movie", "series")
    for (kind in kinds) {
        try {
            val url = URL("https://v3-cinemeta.strem.io/catalog/$kind/top/search=${URLEncoder.encode(query, "UTF-8")}.json")
            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 4000
                readTimeout = 4000
            }
            val text = connection.inputStream.bufferedReader().use { it.readText() }
            connection.disconnect()

            val json = JSONObject(text)
            val metas = json.optJSONArray("metas") ?: continue
            for (i in 0 until metas.length()) {
                val meta = metas.getJSONObject(i)
                val id = meta.optString("id", "")
                val name = meta.optString("name", "")
                val year = meta.optString("year", "")
                val poster = meta.optString("poster", "")
                val genresArr = meta.optJSONArray("genre")
                val genresList = mutableListOf<String>()
                if (genresArr != null) {
                    for (g in 0 until genresArr.length()) {
                        genresList.add(genresArr.optString(g, ""))
                    }
                }
                val rating = meta.optDouble("imdbRating", 0.0).toFloat()

                results.add(
                    CinemetaCandidate(
                        id = id,
                        title = name,
                        type = kind,
                        year = year,
                        poster = poster,
                        genre = genresList.joinToString(", "),
                        rating = rating
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
    results
}
