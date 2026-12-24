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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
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
    LaunchedEffect(title, userIsTyping) {
        if (!userIsTyping || title.trim().length < 2) {
            candidates = emptyList()
            return@LaunchedEffect
        }
        delay(400) // Debounce
        isSearching = true
        try {
            candidates = searchCinemeta(title.trim(), type)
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
                                        scope.launch {
                                            isFetchingDetails = true
                                            val details = fetchCinemetaDetails(candidate.type, candidate.id) ?: candidate

                                            // Ищем русское название в Wikidata или переводим
                                            val ruTitle = findRussianTitle(candidate.id) ?: translateToRussian(details.title.ifBlank { candidate.title })
                                            title = ruTitle.ifBlank { details.title.ifBlank { candidate.title } }

                                            type = details.type
                                            year = details.year.ifBlank { candidate.year }
                                            genre = details.genre.ifBlank { candidate.genre }
                                            imageUri = details.poster.ifBlank { candidate.poster }
                                            rating = if (details.rating > 0f) String.format(java.util.Locale.US, "%.1f", details.rating) else "0"

                                            // Переводим описание на русский
                                            val rawDescription = details.description
                                            if (rawDescription.isNotBlank()) {
                                                comment = translateToRussian(rawDescription)
                                            }

                                            isFetchingDetails = false
                                        }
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
                        val isDuplicate = existingMovies.any { existing ->
                            existing.id != targetId &&
                            existing.title.trim().equals(trimmedTitle, ignoreCase = true) &&
                            existing.type == type
                        }

                        if (isDuplicate) {
                            val kindText = if (type == "series") "Сериал" else "Фильм"
                            android.widget.Toast.makeText(
                                context,
                                "$kindText «$trimmedTitle» уже добавлен в коллекцию",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                            return@Button
                        }

                        val movie = MovieEntity(
                            id = initialMovie?.id ?: UUID.randomUUID().toString(),
                            title = trimmedTitle,
                            type = type,
                            status = status,
                            rating = rating.replace(',', '.').toFloatOrNull() ?: 0f,
                            comment = comment,
                            image = imageUri,
                            year = year,
                            genre = genre,
                            dateAdded = initialMovie?.dateAdded ?: System.currentTimeMillis().toString()
                        )
                        Log.d("KAD_DEBUG", "Created MovieEntity: $movie")
                        onSave(movie)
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

private suspend fun searchCinemeta(query: String, selectedType: String = "movie"): List<CinemetaCandidate> = withContext(Dispatchers.IO) {
    val movieResults = mutableListOf<CinemetaCandidate>()
    val seriesResults = mutableListOf<CinemetaCandidate>()

    val kinds = if (selectedType == "series") listOf("series", "movie") else listOf("movie", "series")
    for (kind in kinds) {
        try {
            val url = URL("https://v3-cinemeta.strem.io/catalog/$kind/top/search=${URLEncoder.encode(query, "UTF-8")}.json")
            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 4000
                readTimeout = 4000
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10)")
            }
            val text = connection.inputStream.bufferedReader().use { it.readText() }
            connection.disconnect()

            val json = JSONObject(text)
            val metas = json.optJSONArray("metas") ?: continue
            for (i in 0 until metas.length()) {
                val meta = metas.getJSONObject(i)
                val id = meta.optString("id", "")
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

                val candidate = CinemetaCandidate(
                    id = id,
                    title = name,
                    type = kind,
                    year = year,
                    poster = poster,
                    genre = genresList.joinToString(", "),
                    rating = rating
                )
                if (kind == "series") seriesResults.add(candidate) else movieResults.add(candidate)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    val combined = mutableListOf<CinemetaCandidate>()
    val primaryList = if (selectedType == "series") seriesResults else movieResults
    val secondaryList = if (selectedType == "series") movieResults else seriesResults

    val maxSize = maxOf(primaryList.size, secondaryList.size)
    for (i in 0 until maxSize) {
        if (i < primaryList.size) combined.add(primaryList[i])
        if (i < secondaryList.size) combined.add(secondaryList[i])
    }

    val topCandidates = combined.take(6)

    // Параллельный перевод/поиск русских названий для всех топ кандидатов
    coroutineScope {
        topCandidates.map { candidate ->
            async {
                val ruName = findRussianTitle(candidate.id) ?: translateToRussian(candidate.title)
                if (ruName.isNotBlank()) {
                    candidate.copy(title = ruName)
                } else {
                    candidate
                }
            }
        }.awaitAll()
    }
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
        val description = meta.optString("description", "")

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
        val url = URL("https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=ru&dt=t&q=${URLEncoder.encode(text, "UTF-8")}")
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
        val result = sb.toString()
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
