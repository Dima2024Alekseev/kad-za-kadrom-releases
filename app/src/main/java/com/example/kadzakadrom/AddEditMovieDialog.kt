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
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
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
    val context = androidx.compose.ui.platform.LocalContext.current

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

    // Поиск выполняется только когда пользователь непосредственно печатает
    LaunchedEffect(title, userIsTyping, type) {
        if (!userIsTyping || title.trim().length < 2) {
            candidates = emptyList()
            return@LaunchedEffect
        }
        delay(350) // Debounce
        isSearching = true
        try {
            candidates = searchMovieOrSeries(title.trim(), type)
        } catch (e: Exception) {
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
                    label = { Text("Название (поиск в сети)") },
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
                    Text("Результаты поиска (нажмите для выбора):", style = MaterialTheme.typography.bodySmall)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        candidates.take(6).forEach { candidate ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        userIsTyping = false
                                        candidates = emptyList()

                                        // 1. Мгновенное автозаполнение из Кинопоиска в 0 мс!
                                        title = candidate.title
                                        type = candidate.type
                                        if (candidate.year.isNotBlank()) year = candidate.year
                                        if (candidate.genre.isNotBlank()) genre = candidate.genre
                                        if (candidate.poster.isNotBlank()) imageUri = getSafePosterUrl(candidate.poster)
                                        if (candidate.rating > 0f) rating = String.format(java.util.Locale.US, "%.1f", candidate.rating)
                                        if (candidate.description.isNotBlank()) comment = candidate.description

                                        // 2. В фоновом режиме подтягиваем полный русский синопсис и детали Кинопоиска
                                        scope.launch {
                                            isFetchingDetails = true
                                            try {
                                                val kpDetails = if (candidate.id.all { it.isDigit() }) fetchKinopoiskDetails(candidate.id) else null
                                                val details = kpDetails ?: fetchCinemetaDetails(candidate.type, candidate.id)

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
                                    if (candidate.poster.isNotBlank()) {
                                        var isCandidateImageLoading by remember(candidate.poster) { mutableStateOf(true) }
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp, 60.dp)
                                                .clip(MaterialTheme.shapes.extraSmall)
                                        ) {
                                            if (isCandidateImageLoading) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .shimmerLoading()
                                                )
                                            }
                                            AsyncImage(
                                                model = getSafePosterUrl(candidate.poster),
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                onLoading = { isCandidateImageLoading = true },
                                                onSuccess = { isCandidateImageLoading = false },
                                                onError = { isCandidateImageLoading = false },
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
            val context = androidx.compose.ui.platform.LocalContext.current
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

private suspend fun searchMovieOrSeries(query: String, selectedType: String = "movie"): List<CinemetaCandidate> {
    val kpResults = searchKinopoisk(query, selectedType)
    if (kpResults.isNotEmpty()) {
        return kpResults
    }
    return searchCinemeta(query, selectedType)
}

private suspend fun searchKinopoisk(query: String, selectedType: String = "movie"): List<CinemetaCandidate> = withContext(Dispatchers.IO) {
    val candidates = mutableListOf<CinemetaCandidate>()
    try {
        val encodedQuery = URLEncoder.encode(query.trim(), "UTF-8")
        val url = URL("https://kinopoiskapiunofficial.tech/api/v2.1/films/search-by-keyword?keyword=$encodedQuery")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 4000
            readTimeout = 4000
            setRequestProperty("X-API-KEY", "e30ffed0-76ab-4dd6-b41f-4c9da2b2735b")
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10)")
        }
        val responseCode = connection.responseCode
        if (responseCode in 200..299) {
            val text = connection.inputStream.bufferedReader().use { it.readText() }
            connection.disconnect()

            val json = JSONObject(text)
            val films = json.optJSONArray("films")
            if (films != null) {
                for (i in 0 until films.length()) {
                    val film = films.getJSONObject(i)
                    val filmId = film.optInt("filmId", 0).toString()
                    if (filmId == "0") continue

                    val nameRu = film.optString("nameRu", "").ifBlank { film.optString("nameEn", "") }
                    if (nameRu.isBlank()) continue

                    val rawType = film.optString("type", "FILM").uppercase()
                    val type = if (rawType.contains("SERIES") || rawType.contains("SHOW")) "series" else "movie"

                    val year = if (film.has("year") && film.optString("year").isNotBlank() && film.optString("year") != "null") film.optString("year") else ""
                    val posterUrl = film.optString("posterUrl", "").ifBlank { film.optString("posterUrlPreview", "") }
                    val safePoster = getSafePosterUrl(if (posterUrl.isNotBlank()) posterUrl else "https://st.kp.yandex.net/images/film_big/$filmId.jpg")

                    val genresArr = film.optJSONArray("genres")
                    val genresList = mutableListOf<String>()
                    if (genresArr != null) {
                        for (g in 0 until genresArr.length()) {
                            val gObj = genresArr.optJSONObject(g)
                            val gName = gObj?.optString("genre", "") ?: ""
                            if (gName.isNotBlank()) genresList.add(gName)
                        }
                    }
                    val ratingStr = film.optString("rating", "0").replace("%", "").trim()
                    val rating = ratingStr.toFloatOrNull() ?: 0f
                    val description = film.optString("description", "").ifBlank { film.optString("slogan", "") }

                    candidates.add(
                        CinemetaCandidate(
                            id = filmId,
                            title = nameRu,
                            type = type,
                            year = year,
                            poster = safePoster,
                            genre = genresList.joinToString(", "),
                            rating = rating,
                            description = description
                        )
                    )
                }
            }
        } else {
            connection.disconnect()
        }
    } catch (e: Exception) {
        Log.e("KAD_DEBUG", "searchKinopoisk error", e)
    }

    val primary = candidates.filter { it.type == selectedType }
    val secondary = candidates.filter { it.type != selectedType }
    (primary + secondary).take(6)
}

private suspend fun fetchKinopoiskDetails(filmId: String): CinemetaCandidate? = withContext(Dispatchers.IO) {
    if (filmId.isBlank() || !filmId.all { it.isDigit() }) return@withContext null
    try {
        val url = URL("https://kinopoiskapiunofficial.tech/api/v2.2/films/$filmId")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 4000
            readTimeout = 4000
            setRequestProperty("X-API-KEY", "e30ffed0-76ab-4dd6-b41f-4c9da2b2735b")
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10)")
        }
        val responseCode = connection.responseCode
        if (responseCode in 200..299) {
            val text = connection.inputStream.bufferedReader().use { it.readText() }
            connection.disconnect()

            val film = JSONObject(text)
            val nameRu = film.optString("nameRu", "").ifBlank { film.optString("nameOriginal", "") }
            val rawType = film.optString("type", "FILM").uppercase()
            val type = if (rawType.contains("SERIES") || rawType.contains("SHOW")) "series" else "movie"
            val year = if (film.has("year") && film.optString("year").isNotBlank() && film.optString("year") != "null") film.optString("year") else ""
            val posterUrl = film.optString("posterUrl", "").ifBlank { film.optString("posterUrlPreview", "") }
            val safePoster = getSafePosterUrl(if (posterUrl.isNotBlank()) posterUrl else "https://st.kp.yandex.net/images/film_big/$filmId.jpg")

            val genresArr = film.optJSONArray("genres")
            val genresList = mutableListOf<String>()
            if (genresArr != null) {
                for (g in 0 until genresArr.length()) {
                    val gObj = genresArr.optJSONObject(g)
                    val gName = gObj?.optString("genre", "") ?: ""
                    if (gName.isNotBlank()) genresList.add(gName)
                }
            }
            val rating = film.optDouble("ratingKinopoisk", 0.0).toFloat()
            val description = film.optString("description", "").ifBlank { film.optString("shortDescription", "").ifBlank { film.optString("slogan", "") } }

            CinemetaCandidate(
                id = filmId,
                title = nameRu,
                type = type,
                year = year,
                poster = safePoster,
                genre = genresList.joinToString(", "),
                rating = rating,
                description = description
            )
        } else {
            connection.disconnect()
            null
        }
    } catch (e: Exception) {
        Log.e("KAD_DEBUG", "fetchKinopoiskDetails error", e)
        null
    }
}

private suspend fun translateToEnglish(text: String): String = withContext(Dispatchers.IO) {
    if (text.isBlank() || !text.any { it in 'а'..'я' || it in 'А'..'Я' }) return@withContext text
    try {
        val cleanText = text.take(200).replace("\n", " ").trim()
        val url = URL("https://translate.googleapis.com/translate_a/single?client=gtx&sl=ru&tl=en&dt=t&q=${URLEncoder.encode(cleanText, "UTF-8")}")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 4000
            readTimeout = 4000
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10)")
        }
        val textResponse = connection.inputStream.bufferedReader().use { it.readText() }
        connection.disconnect()

        val jsonArray = JSONArray(textResponse)
        val partsArray = jsonArray.optJSONArray(0) ?: return@withContext text
        val sb = StringBuilder()
        for (i in 0 until partsArray.length()) {
            val part = partsArray.optJSONArray(i)
            val chunk = part?.optString(0, "") ?: ""
            if (chunk.isNotBlank() && chunk != "null") sb.append(chunk)
        }
        val res = sb.toString().trim()
        if (res.isNotBlank()) res else text
    } catch (e: Exception) {
        text
    }
}

private suspend fun searchCinemeta(query: String, selectedType: String = "movie"): List<CinemetaCandidate> = withContext(Dispatchers.IO) {
    val enQuery = translateToEnglish(query)
    val searchQueries = listOfNotNull(
        query.trim(),
        enQuery.takeIf { it.isNotBlank() && !it.equals(query.trim(), ignoreCase = true) }
    ).distinct()

    val candidateMap = LinkedHashMap<String, CinemetaCandidate>()
    val kinds = if (selectedType == "series") listOf("series", "movie") else listOf("movie", "series")
    val endpoints = listOf("top", "imdbRating")

    coroutineScope {
        val deferredList = mutableListOf<Deferred<List<CinemetaCandidate>>>()
        for (searchWord in searchQueries) {
            for (kind in kinds) {
                for (endpoint in endpoints) {
                    deferredList.add(async {
                        fetchCatalogResults(kind, endpoint, searchWord)
                    })
                }
            }
        }
        val results = deferredList.awaitAll()
        for (list in results) {
            for (candidate in list) {
                if (!candidateMap.containsKey(candidate.id)) {
                    candidateMap[candidate.id] = candidate
                }
            }
        }
    }

    val allCandidates = candidateMap.values.toList()
    val primaryCandidates = allCandidates.filter { it.type == selectedType }
    val secondaryCandidates = allCandidates.filter { it.type != selectedType }
    val topCandidates = (primaryCandidates + secondaryCandidates).take(6)

    // Быстрый перевод русских названий для кандидатов и проверка постеров
    coroutineScope {
        topCandidates.map { candidate ->
            async {
                val ruName = try { findRussianTitle(candidate.id) ?: translateToRussian(candidate.title) } catch (e: Exception) { null }
                val kpPoster = try { fetchKinopoiskPoster(candidate.id, ruName ?: candidate.title) } catch (e: Exception) { null }
                val posterUrl = getSafePosterUrl(kpPoster ?: candidate.poster)
                candidate.copy(
                    title = if (!ruName.isNullOrBlank()) ruName else candidate.title,
                    poster = posterUrl
                )
            }
        }.awaitAll()
    }
}

fun getSafePosterUrl(url: String): String {
    if (url.isBlank()) return ""
    if (url.contains("wsrv.nl") || url.contains("yandex.net") || url.startsWith("file://") || url.startsWith("content://")) return url

    val lower = url.lowercase()
    if (lower.contains("metahub.space") || lower.contains("media-amazon.com") || lower.contains("imdb.com") || lower.contains("tmdb.org") || lower.contains("strem.io")) {
        return try {
            "https://wsrv.nl/?url=${URLEncoder.encode(url, "UTF-8")}&output=webp"
        } catch (e: Exception) {
            url
        }
    }
    return url
}

private suspend fun fetchKinopoiskPoster(imdbId: String, title: String): String? = withContext(Dispatchers.IO) {
    if (imdbId.startsWith("tt")) {
        try {
            val query = "SELECT ?kpId WHERE { ?item wdt:P345 \"$imdbId\"; wdt:P2397 ?kpId. }"
            val url = URL("https://query.wikidata.org/sparql?format=json&query=${URLEncoder.encode(query, "UTF-8")}")
            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 3000
                readTimeout = 3000
                setRequestProperty("Accept", "application/sparql-results+json")
                setRequestProperty("User-Agent", "KadZaKadrom/3.3")
            }
            val text = connection.inputStream.bufferedReader().use { it.readText() }
            connection.disconnect()

            val json = JSONObject(text)
            val bindings = json.optJSONObject("results")?.optJSONArray("bindings")
            if (bindings != null && bindings.length() > 0) {
                val kpId = bindings.getJSONObject(0).optJSONObject("kpId")?.optString("value", "")
                if (!kpId.isNullOrBlank()) {
                    val kpPosterUrl = "https://st.kp.yandex.net/images/film_big/$kpId.jpg"
                    Log.d("KAD_DEBUG", "Found Kinopoisk poster by IMDb ID $imdbId: $kpPosterUrl")
                    return@withContext kpPosterUrl
                }
            }
        } catch (e: Exception) {
            Log.e("KAD_DEBUG", "Wikidata P2397 lookup error", e)
        }

        try {
            val url = URL("https://kinopoiskapiunofficial.tech/api/v2.2/films?imdbId=$imdbId")
            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 3000
                readTimeout = 3000
                setRequestProperty("X-API-KEY", "e30ffed0-76ab-4dd6-b41f-4c9da2b2735b")
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10)")
            }
            if (connection.responseCode in 200..299) {
                val text = connection.inputStream.bufferedReader().use { it.readText() }
                connection.disconnect()
                val json = JSONObject(text)
                val items = json.optJSONArray("items")
                if (items != null && items.length() > 0) {
                    val film = items.getJSONObject(0)
                    val posterUrl = film.optString("posterUrl", "").ifBlank { film.optString("posterUrlPreview", "") }
                    if (posterUrl.isNotBlank()) {
                        Log.d("KAD_DEBUG", "Found Kinopoisk poster from Unofficial API by IMDb ID: $posterUrl")
                        return@withContext posterUrl
                    }
                }
            } else {
                connection.disconnect()
            }
        } catch (e: Exception) {
            Log.e("KAD_DEBUG", "Kinopoisk Unofficial API by IMDb ID error", e)
        }
    }

    if (title.isNotBlank()) {
        try {
            val url = URL("https://kinopoiskapiunofficial.tech/api/v2.1/films/search-by-keyword?keyword=${URLEncoder.encode(title, "UTF-8")}")
            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 3000
                readTimeout = 3000
                setRequestProperty("X-API-KEY", "e30ffed0-76ab-4dd6-b41f-4c9da2b2735b")
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10)")
            }
            if (connection.responseCode in 200..299) {
                val text = connection.inputStream.bufferedReader().use { it.readText() }
                connection.disconnect()
                val json = JSONObject(text)
                val films = json.optJSONArray("films")
                if (films != null && films.length() > 0) {
                    val film = films.getJSONObject(0)
                    val posterUrl = film.optString("posterUrl", "").ifBlank { film.optString("posterUrlPreview", "") }
                    if (posterUrl.isNotBlank()) {
                        Log.d("KAD_DEBUG", "Found Kinopoisk poster from Unofficial API by keyword: $posterUrl")
                        return@withContext posterUrl
                    }
                }
            } else {
                connection.disconnect()
            }
        } catch (e: Exception) {
            Log.e("KAD_DEBUG", "Kinopoisk Unofficial API by keyword error", e)
        }
    }

    null
}

private suspend fun fetchCatalogResults(kind: String, endpoint: String, query: String): List<CinemetaCandidate> = withContext(Dispatchers.IO) {
    val list = mutableListOf<CinemetaCandidate>()
    try {
        val url = URL("https://v3-cinemeta.strem.io/catalog/$kind/$endpoint/search=${URLEncoder.encode(query, "UTF-8")}.json")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 3000
            readTimeout = 3000
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10)")
        }
        val text = connection.inputStream.bufferedReader().use { it.readText() }
        connection.disconnect()

        val json = JSONObject(text)
        val metas = json.optJSONArray("metas") ?: return@withContext list
        for (i in 0 until metas.length()) {
            val meta = metas.getJSONObject(i)
            val id = meta.optString("id", "")
            if (id.isBlank()) continue

            val name = meta.optString("name", "")
            val year = if (meta.has("year") && meta.optString("year").isNotBlank()) meta.optString("year") else meta.optString("releaseInfo", "")
            val poster = meta.optString("poster", "")
            val genresArr = meta.optJSONArray("genres") ?: meta.optJSONArray("genre")
            val genresList = mutableListOf<String>()
            if (genresArr != null) {
                for (g in 0 until genresArr.length()) {
                    val gName = genresArr.optString(g, "")
                    if (gName.isNotBlank()) genresList.add(translateGenre(gName))
                }
            }
            val rating = meta.optDouble("imdbRating", 0.0).toFloat()
            val description = meta.optString("description", "").ifBlank { meta.optString("overview", "").ifBlank { meta.optString("synopsis", "") } }

            list.add(
                CinemetaCandidate(
                    id = id,
                    title = name,
                    type = kind,
                    year = year,
                    poster = poster,
                    genre = genresList.joinToString(", "),
                    rating = rating,
                    description = description
                )
            )
        }
    } catch (e: Exception) {
        // Игнорируем сетевые ошибки отдельных каталогов
    }
    list
}

private suspend fun fetchCinemetaDetails(type: String, id: String): CinemetaCandidate? = withContext(Dispatchers.IO) {
    try {
        val url = URL("https://v3-cinemeta.strem.io/meta/$type/$id.json")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 4000
            readTimeout = 4000
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10)")
        }
        val text = connection.inputStream.bufferedReader().use { it.readText() }
        connection.disconnect()

        val json = JSONObject(text)
        val meta = json.optJSONObject("meta") ?: return@withContext null
        val name = meta.optString("name", "")
        val year = if (meta.has("year") && meta.optString("year").isNotBlank()) meta.optString("year") else meta.optString("releaseInfo", "")
        val poster = meta.optString("poster", "")
        val genresArr = meta.optJSONArray("genres") ?: meta.optJSONArray("genre")
        val genresList = mutableListOf<String>()
        if (genresArr != null) {
            for (g in 0 until genresArr.length()) {
                val gName = genresArr.optString(g, "")
                if (gName.isNotBlank()) genresList.add(translateGenre(gName))
            }
        }
        val rating = meta.optDouble("imdbRating", 0.0).toFloat()
        val description = meta.optString("description", "").ifBlank { meta.optString("overview", "").ifBlank { meta.optString("synopsis", "") } }

        CinemetaCandidate(
            id = id,
            title = name,
            type = type,
            year = year,
            poster = poster,
            genre = genresList.joinToString(", "),
            rating = rating,
            description = description
        )
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}

private suspend fun translateToRussian(text: String): String = withContext(Dispatchers.IO) {
    if (text.isBlank()) return@withContext ""
    try {
        val cleanText = text.take(1200).replace("\n", " ").trim()
        val url = URL("https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=ru&dt=t&q=${URLEncoder.encode(cleanText, "UTF-8")}")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 6000
            readTimeout = 6000
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36")
        }
        val responseCode = connection.responseCode
        if (responseCode !in 200..299) {
            Log.e("KAD_DEBUG", "Google Translate returned HTTP $responseCode")
            connection.disconnect()
            return@withContext text
        }
        val responseText = connection.inputStream.bufferedReader().use { it.readText() }
        connection.disconnect()

        val jsonArray = JSONArray(responseText)
        val partsArray = jsonArray.optJSONArray(0) ?: return@withContext text
        val sb = StringBuilder()
        for (i in 0 until partsArray.length()) {
            val part = partsArray.optJSONArray(i)
            if (part != null) {
                val translatedSentence = part.optString(0, "")
                if (translatedSentence.isNotBlank() && translatedSentence != "null") {
                    sb.append(translatedSentence)
                }
            }
        }
        val result = sb.toString().trim()
        Log.d("KAD_DEBUG", "Translated text to Russian: $result")
        if (result.isNotBlank()) result else text
    } catch (e: Exception) {
        Log.e("KAD_DEBUG", "Translation exception", e)
        text
    }
}

private suspend fun findRussianTitle(imdbId: String): String? = withContext(Dispatchers.IO) {
    if (imdbId.isBlank() || !imdbId.startsWith("tt")) return@withContext null
    try {
        val query = "SELECT ?label WHERE { ?item wdt:P345 \"$imdbId\"; rdfs:label ?label. FILTER(LANG(?label)=\"ru\") }"
        val url = URL("https://query.wikidata.org/sparql?format=json&query=${URLEncoder.encode(query, "UTF-8")}")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 4000
            readTimeout = 4000
            setRequestProperty("Accept", "application/sparql-results+json")
            setRequestProperty("User-Agent", "KadZaKadrom/2.5")
        }
        val text = connection.inputStream.bufferedReader().use { it.readText() }
        connection.disconnect()

        val json = JSONObject(text)
        val bindings = json.optJSONObject("results")?.optJSONArray("bindings") ?: return@withContext null
        if (bindings.length() > 0) {
            val ruName = bindings.getJSONObject(0).optJSONObject("label")?.optString("value", "")
            if (!ruName.isNullOrBlank()) return@withContext ruName
        }
        null
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}

private fun translateGenre(englishGenre: String): String {
    val map = mapOf(
        "Action" to "Боевик", "Adventure" to "Приключения", "Animation" to "Мультфильм",
        "Biography" to "Биография", "Comedy" to "Комедия", "Crime" to "Криминал",
        "Documentary" to "Документальный", "Drama" to "Драма", "Family" to "Семейный",
        "Fantasy" to "Фэнтези", "History" to "История", "Horror" to "Ужасы",
        "Music" to "Музыка", "Musical" to "Мюзикл", "Mystery" to "Детектив",
        "Romance" to "Мелодрама", "Sci-Fi" to "Фантастика", "Sport" to "Спорт",
        "Thriller" to "Триллер", "War" to "Военный", "Western" to "Вестерн"
    )
    return map[englishGenre] ?: englishGenre
}
