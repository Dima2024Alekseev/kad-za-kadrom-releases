package com.example.kadzakadrom.ui.components

import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.kadzakadrom.data.local.MovieEntity
import com.example.kadzakadrom.data.remote.MovieSearchRepository
import com.example.kadzakadrom.data.remote.getSafePosterUrl
import com.example.kadzakadrom.utils.isUpcomingRelease

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MovieCardItem(
    movie: MovieEntity,
    activeTypeFilter: String = "all",
    isSelected: Boolean = false,
    isSelectionMode: Boolean = false,
    onMovieClick: () -> Unit,
    onMovieLongClick: () -> Unit,
    onToggleStatus: () -> Unit = {},
    onMoveToTrash: () -> Unit,
    onRestore: () -> Unit,
    onPermanentDelete: () -> Unit,
    onLoadingStateChange: (Boolean) -> Unit = {},
    onDelete: () -> Unit = {}
) {
    val context = LocalContext.current
    val searchRepository = remember(context) { MovieSearchRepository(context) }
    var ageRating by remember(movie.id, movie.ageRating) { mutableStateOf(movie.ageRating) }

    LaunchedEffect(movie.id) {
        if (ageRating.isBlank()) {
            try {
                val details = searchRepository.fetchMovieDetails(movie.id, movie.type)
                if (details != null && details.ageRating.isNotBlank()) {
                    ageRating = details.ageRating
                }
            } catch (e: Exception) {
                Log.e("KAD_DEBUG", "Error fetching age rating for movie card ${movie.id}", e)
            }
        }
    }

    var showMenu by remember { mutableStateOf(false) }
    var isImageLoading by remember { mutableStateOf(true) }
    var isSkeletonVisible by remember { mutableStateOf(true) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .combinedClickable(
                onClick = {
                    if (isSelectionMode) {
                        onMovieClick()
                    } else {
                        onMovieClick()
                    }
                },
                onLongClick = {
                    onMovieLongClick()
                }
            ),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.67f)
            ) {
                if (isSkeletonVisible) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                            .shimmerLoading()
                    )
                }

                val posterPath = movie.image.trim()
                var isImageError by remember(posterPath) { mutableStateOf(posterPath.isBlank()) }

                if (!isImageError && posterPath.isNotBlank()) {
                    AsyncImage(
                        model = getSafePosterUrl(posterPath),
                        contentDescription = movie.title,
                        contentScale = ContentScale.Crop,
                        onLoading = {
                            isImageLoading = true
                            onLoadingStateChange(true)
                        },
                        onSuccess = {
                            isImageLoading = false
                            isImageError = false
                            isSkeletonVisible = false
                            onLoadingStateChange(false)
                        },
                        onError = {
                            isImageLoading = false
                            isImageError = true
                            isSkeletonVisible = false
                            onLoadingStateChange(false)
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surface)
                            .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = if (movie.type == "series") Icons.Default.Tv else Icons.Default.Movie,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Нет постера",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        }
                    }
                }

                // Плавный стильный градиент снизу постера
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.2f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.65f)
                                )
                            )
                        )
                )

                // Галочка выделения при мультивыборе или быстрая кнопка смены статуса
                if (isSelectionMode) {
                    Box(
                        modifier = Modifier
                            .padding(8.dp)
                            .size(28.dp)
                            .background(
                                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.5f),
                                shape = CircleShape
                            )
                            .align(Alignment.TopEnd),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Выбрано",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else if (!movie.isTrash) {
                    val isUpcoming = isUpcomingRelease(movie.year)
                    val context = LocalContext.current
                    AnimatedActionButton(
                        onClick = {
                            if (isUpcoming && movie.status != "watched") {
                                android.widget.Toast.makeText(context, "Фильм ещё не вышел! Добавление только в «Буду смотреть».", android.widget.Toast.LENGTH_SHORT).show()
                            } else {
                                onToggleStatus()
                            }
                        },
                        isActive = movie.status == "watched",
                        icon = if (movie.status == "watched") Icons.Default.CheckCircle else Icons.Default.Check,
                        contentDescription = if (movie.status == "watched") "Просмотрено" else "Отметить просмотренным",
                        modifier = Modifier
                            .padding(6.dp)
                            .size(30.dp)
                            .align(Alignment.TopEnd)
                    )
                }

                // Бейджи типа (Фильм/Сериал) — только на вкладке «Все» — и «Скоро» для анонсов
                val showTypeBadge = activeTypeFilter == "all"
                val showUpcomingBadge = isUpcomingRelease(movie.year)

                if (showTypeBadge || showUpcomingBadge) {
                    Row(
                        modifier = Modifier
                            .padding(8.dp)
                            .align(Alignment.TopStart),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (showTypeBadge) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f)
                            ) {
                                Text(
                                    text = if (movie.type == "series") "Сериал" else "Фильм",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                        }

                        if (showUpcomingBadge) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFF7E57C2)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Schedule,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "Скоро",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                // Бейдж рейтинга внизу слева
                if (movie.rating > 0f) {
                    val ratingColor = when {
                        movie.rating >= 7.5f -> Color(0xFF2E7D32)
                        movie.rating >= 6.0f -> Color(0xFFE65100)
                        else -> Color(0xFFC62828)
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ratingColor,
                        modifier = Modifier
                            .padding(8.dp)
                            .align(Alignment.BottomStart)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = Color(0xFFFFD700),
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = String.format(java.util.Locale.US, "%.1f", movie.rating),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }
                }

                // Бейдж возрастного ценза внизу справа
                if (ageRating.isNotBlank()) {
                    val ageColor = when (ageRating) {
                        "18+" -> Color(0xFFC62828)
                        "16+" -> Color(0xFFE65100)
                        "12+" -> Color(0xFFF57C00)
                        else -> Color(0xFF2E7D32)
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ageColor,
                        modifier = Modifier
                            .padding(8.dp)
                            .align(Alignment.BottomEnd)
                    ) {
                        Text(
                            text = ageRating,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }

                // Вызываемое контекстное меню по долгому тапу
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false }
                ) {
                    if (movie.isTrash) {
                        DropdownMenuItem(
                            text = { Text("Восстановить") },
                            onClick = {
                                showMenu = false
                                onRestore()
                            },
                            leadingIcon = { Icon(Icons.Default.CheckCircle, contentDescription = null) }
                        )
                        DropdownMenuItem(
                            text = { Text("Удалить навсегда") },
                            onClick = {
                                showMenu = false
                                onPermanentDelete()
                            }
                        )
                    } else {
                        DropdownMenuItem(
                            text = { Text("В корзину") },
                            onClick = {
                                showMenu = false
                                onMoveToTrash()
                            }
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp)
            ) {
                Text(
                    text = movie.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val subtitleText = remember(movie.year, movie.genre) {
                    buildString {
                        if (movie.year.isNotBlank()) append(movie.year)
                        if (movie.year.isNotBlank() && movie.genre.isNotBlank()) append(" • ")
                        if (movie.genre.isNotBlank()) append(movie.genre)
                    }
                }

                if (subtitleText.isNotBlank()) {
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
    }
}
