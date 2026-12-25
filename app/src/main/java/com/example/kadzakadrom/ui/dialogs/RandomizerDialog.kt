package com.example.kadzakadrom.ui.dialogs

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.kadzakadrom.data.local.MovieEntity
import com.example.kadzakadrom.data.remote.getSafePosterUrl
import com.example.kadzakadrom.ui.components.shimmerLoading
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RandomizerDialog(
    movies: List<MovieEntity>,
    onDismiss: () -> Unit,
    onSelectMovie: (MovieEntity) -> Unit
) {
    var selectedTypeFilter by remember { mutableStateOf("all") } // "all", "movie", "series"
    var selectedGenreFilter by remember { mutableStateOf("all") }
    var minRatingFilter by remember { mutableStateOf(0f) }

    val availableGenres = remember(movies) {
        val set = mutableSetOf<String>()
        movies.forEach { movie ->
            if (movie.genre.isNotBlank()) {
                movie.genre.split(",").forEach { g ->
                    val trimmed = g.trim()
                    if (trimmed.isNotBlank()) set.add(trimmed)
                }
            }
        }
        listOf("all") + set.sorted()
    }

    val filteredList = remember(movies, selectedTypeFilter, selectedGenreFilter, minRatingFilter) {
        movies.filter { movie ->
            val matchType = selectedTypeFilter == "all" || movie.type == selectedTypeFilter
            val matchGenre = selectedGenreFilter == "all" || movie.genre.contains(selectedGenreFilter, ignoreCase = true)
            val matchRating = movie.rating >= minRatingFilter
            matchType && matchGenre && matchRating
        }
    }

    var pickedMovie by remember { mutableStateOf<MovieEntity?>(null) }
    var isSpinning by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Casino,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Что посмотреть?",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Закрыть")
                    }
                }

                Text(
                    text = "Случайный выбор из списка «Буду смотреть» (${filteredList.size} доступно)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Фильтр типа
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedTypeFilter == "all",
                        onClick = { selectedTypeFilter = "all" },
                        label = { Text("Все") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = selectedTypeFilter == "movie",
                        onClick = { selectedTypeFilter = "movie" },
                        label = { Text("Фильмы") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = selectedTypeFilter == "series",
                        onClick = { selectedTypeFilter = "series" },
                        label = { Text("Сериалы") },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Кнопка Рулетки
                Button(
                    onClick = {
                        if (filteredList.isNotEmpty() && !isSpinning) {
                            scope.launch {
                                isSpinning = true
                                // Эффект «рулетки»: перебираем несколько случайных карточек с ускорением
                                val spinCount = 15
                                for (i in 0 until spinCount) {
                                    pickedMovie = filteredList.random()
                                    delay((50 + i * 20).toLong())
                                }
                                pickedMovie = filteredList.random()
                                isSpinning = false
                            }
                        }
                    },
                    enabled = filteredList.isNotEmpty() && !isSpinning,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.Casino, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (isSpinning) "Выбираем..." else "Испытать удачу!")
                }

                // Карточка выбитого фильма
                pickedMovie?.let { movie ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onDismiss()
                                onSelectMovie(movie)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val posterPath = movie.image.trim()
                            Box(
                                modifier = Modifier
                                    .size(60.dp, 90.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            ) {
                                if (posterPath.isNotBlank()) {
                                    AsyncImage(
                                        model = getSafePosterUrl(posterPath),
                                        contentDescription = movie.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(MaterialTheme.colorScheme.surface),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (movie.type == "series") Icons.Default.Tv else Icons.Default.Movie,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = movie.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "${movie.year} • ${if (movie.type == "series") "Сериал" else "Фильм"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (movie.rating > 0f) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(top = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Star,
                                            contentDescription = null,
                                            tint = Color(0xFFFFB800),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = String.format(java.util.Locale.US, "%.1f", movie.rating),
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
