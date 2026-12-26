package com.example.kadzakadrom.ui.dialogs

import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import com.example.kadzakadrom.utils.isUpcomingRelease
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.kadzakadrom.data.local.MovieEntity
import com.example.kadzakadrom.data.remote.MovieSearchRepository
import com.example.kadzakadrom.data.remote.getSafePosterUrl
import com.example.kadzakadrom.ui.components.shimmerLoading

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovieDetailsDialog(
    movie: MovieEntity,
    isDiscoverMode: Boolean = false,
    isInWatched: Boolean = false,
    isInWant: Boolean = false,
    onDismiss: () -> Unit,
    onEdit: () -> Unit = {},
    onMoveToTrash: () -> Unit = {},
    onAddToWatched: () -> Unit = {},
    onAddToWant: () -> Unit = {}
) {
    val context = LocalContext.current
    val searchRepository = remember(context) { MovieSearchRepository(context) }
    var liveCountry by remember(movie.id, movie.country) { mutableStateOf(movie.country) }
    var liveSeasonsInfo by remember(movie.id, movie.seasonsInfo) { mutableStateOf(movie.seasonsInfo) }

    var isDialogVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        isDialogVisible = true
    }

    val dialogScale by animateFloatAsState(
        targetValue = if (isDialogVisible) 1.0f else 0.85f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "dialogScale"
    )

    val dialogAlpha by animateFloatAsState(
        targetValue = if (isDialogVisible) 1.0f else 0.0f,
        animationSpec = tween(durationMillis = 240),
        label = "dialogAlpha"
    )

    val posterScale by animateFloatAsState(
        targetValue = if (isDialogVisible) 1.0f else 0.82f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "posterScale"
    )

    LaunchedEffect(movie.id) {
        if (liveCountry.isBlank() || (movie.type == "series" && liveSeasonsInfo.isBlank())) {
            try {
                val details = searchRepository.fetchMovieDetails(movie.id, movie.type)
                if (details != null) {
                    if (details.country.isNotBlank()) liveCountry = details.country
                    if (details.seasonsInfo.isNotBlank()) liveSeasonsInfo = details.seasonsInfo
                }
            } catch (e: Exception) {
                Log.e("KAD_DEBUG", "Error fetching country or seasons details", e)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.85f)
                .graphicsLayer {
                    scaleX = dialogScale
                    scaleY = dialogScale
                    alpha = dialogAlpha
                },
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    // Большой красивый постер или заглушка без обрезки
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        val posterPath = movie.image.trim()
                        var isImageLoading by remember { mutableStateOf(posterPath.isNotBlank()) }
                        var isImageError by remember(posterPath) { mutableStateOf(posterPath.isBlank()) }

                        if (isImageLoading) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .shimmerLoading()
                            )
                        }

                        if (!isImageError && posterPath.isNotBlank()) {
                            val safePosterUrl = getSafePosterUrl(posterPath)

                            // 1. Задний фоновый слой: размытый и затемненный постер
                            AsyncImage(
                                model = safePosterUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        alpha = 0.45f
                                    }
                                    .blur(20.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                            )

                            // Полупрозрачный затемняющий градиент для глубины
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Black.copy(alpha = 0.3f),
                                                Color.Black.copy(alpha = 0.5f)
                                            )
                                        )
                                    )
                            )

                            // 2. Передний слой: четкий постер в полном размере без обрезки
                            AsyncImage(
                                model = safePosterUrl,
                                contentDescription = movie.title,
                                contentScale = ContentScale.Fit,
                                onLoading = { isImageLoading = true },
                                onSuccess = {
                                    isImageLoading = false
                                    isImageError = false
                                },
                                onError = {
                                    isImageLoading = false
                                    isImageError = true
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = posterScale
                                        scaleY = posterScale
                                    }
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = if (movie.type == "series") Icons.Default.Tv else Icons.Default.Movie,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                        modifier = Modifier.size(64.dp)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        "Постер отсутствует",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // Кнопка закрытия поверх постера
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .padding(12.dp)
                                .align(Alignment.TopEnd)
                                .background(Color.Black.copy(alpha = 0.5f), shape = RoundedCornerShape(50))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Закрыть",
                                tint = Color.White
                            )
                        }
                    }

                    // Контент детализации
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = movie.title,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = if (movie.type == "series") "Сериал" else "Фильм",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }

                            if (movie.year.isNotBlank()) {
                                Text(
                                    text = movie.year,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (isUpcomingRelease(movie.year)) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFF7E57C2)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Schedule,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Анонс",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White
                                        )
                                    }
                                }
                            }

                            if (movie.rating > 0f) {
                                val ratingColor = when {
                                    movie.rating >= 7.5f -> Color(0xFF2E7D32)
                                    movie.rating >= 6.0f -> Color(0xFFE65100)
                                    else -> Color(0xFFC62828)
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = ratingColor
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Star,
                                            contentDescription = null,
                                            tint = Color(0xFFFFD700),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = String.format(java.util.Locale.US, "%.1f", movie.rating),
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }

                        if (movie.genre.isNotBlank()) {
                            Text(
                                text = "Жанр: ${movie.genre}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (liveCountry.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Public,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Страна: $liveCountry",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (movie.type == "series" && liveSeasonsInfo.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tv,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Сезоны: $liveSeasonsInfo",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        if (movie.comment.isNotBlank()) {
                            Divider(color = MaterialTheme.colorScheme.outlineVariant)
                            Text(
                                text = "Описание / Комментарий:",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = movie.comment,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Divider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Кнопки действий
                        if (isDiscoverMode) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val isUpcoming = isUpcomingRelease(movie.year)
                                Button(
                                    onClick = {
                                        if (!isUpcoming) {
                                            onAddToWatched()
                                            onDismiss()
                                        }
                                    },
                                    enabled = !isUpcoming,
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (isInWatched) Icons.Default.CheckCircle else Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (isUpcoming) "Ещё не вышел" else if (isInWatched) "В просмотренном" else "В «Просмотрено»",
                                        maxLines = 1,
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp)
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        onAddToWant()
                                        onDismiss()
                                    },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (isInWant) Icons.Default.CheckCircle else Icons.Default.Bookmark,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (isInWant) "В «Буду смотреть»" else "В «Буду смотреть»",
                                        maxLines = 1,
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp)
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val query = "${movie.title} ${movie.year}".trim()
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}"))
                                        context.startActivity(intent)
                                    },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Поиск в сети",
                                        maxLines = 1,
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp)
                                    )
                                }

                                Button(
                                    onClick = {
                                        onDismiss()
                                        onEdit()
                                    },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Редактировать",
                                        maxLines = 1,
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp)
                                    )
                                }
                            }

                            TextButton(
                                onClick = {
                                    onDismiss()
                                    onMoveToTrash()
                                },
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Переместить в корзину")
                            }
                        }
                    }
                }
            }
        }
    }
}
