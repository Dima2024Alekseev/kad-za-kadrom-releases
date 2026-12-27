package com.example.kadzakadrom.ui.components

import android.util.Log
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.kadzakadrom.data.remote.MovieSearchRepository
import com.example.kadzakadrom.data.remote.getSafePosterUrl
import com.example.kadzakadrom.ui.dialogs.CinemetaCandidate
import com.example.kadzakadrom.utils.isUpcomingRelease
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AnimatedActionButton(
    onClick: () -> Unit,
    isActive: Boolean,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    inactiveColor: Color = Color.Black.copy(alpha = 0.6f),
    activeContentColor: Color = MaterialTheme.colorScheme.onPrimary,
    inactiveContentColor: Color = Color.White,
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    var isPressed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.82f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "buttonScale"
    )

    val bgColor by animateColorAsState(
        targetValue = if (isActive) activeColor else inactiveColor,
        animationSpec = tween(durationMillis = 280),
        label = "bgColor"
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(color = bgColor)
            .clickable {
                scope.launch {
                    isPressed = true
                    delay(120)
                    isPressed = false
                }
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = icon,
            transitionSpec = {
                (fadeIn(animationSpec = tween(200)) + scaleIn(initialScale = 0.6f, animationSpec = tween(200)))
                    .togetherWith(fadeOut(animationSpec = tween(140)) + scaleOut(targetScale = 0.6f, animationSpec = tween(140)))
            },
            label = "iconTransition"
        ) { targetIcon ->
            Icon(
                imageVector = targetIcon,
                contentDescription = contentDescription,
                tint = if (isActive) activeContentColor else inactiveContentColor,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun DiscoverCardItem(
    candidate: CinemetaCandidate,
    activeTypeFilter: String = "all",
    isInWatched: Boolean = false,
    isInWant: Boolean = false,
    onClick: () -> Unit,
    onAddToWatched: () -> Unit,
    onAddToWant: () -> Unit
) {
    val context = LocalContext.current
    val searchRepository = remember(context) { MovieSearchRepository(context) }
    var ageRating by remember(candidate.id, candidate.ageRating) { mutableStateOf(candidate.ageRating) }

    LaunchedEffect(candidate.id) {
        if (ageRating.isBlank()) {
            try {
                val details = searchRepository.fetchMovieDetails(candidate.id, candidate.type)
                if (details != null && details.ageRating.isNotBlank()) {
                    ageRating = details.ageRating
                }
            } catch (e: Exception) {
                Log.e("KAD_DEBUG", "Error fetching age rating for card ${candidate.id}", e)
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
            .clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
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
                            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                            .shimmerLoading()
                    )
                }

                val posterPath = candidate.poster.trim()
                var isImageError by remember(posterPath) { mutableStateOf(posterPath.isBlank()) }

                if (!isImageError && posterPath.isNotBlank()) {
                    AsyncImage(
                        model = getSafePosterUrl(posterPath),
                        contentDescription = candidate.title,
                        contentScale = ContentScale.Crop,
                        onLoading = { isImageLoading = true },
                        onSuccess = {
                            isImageLoading = false
                            isImageError = false
                            isSkeletonVisible = false
                        },
                        onError = {
                            isImageLoading = false
                            isImageError = true
                            isSkeletonVisible = false
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surface)
                            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = if (candidate.type == "series") Icons.Default.Tv else Icons.Default.Movie,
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

                // Быстрая анимационная кнопка «+ Добавить в коллекцию»
                Box(modifier = Modifier.align(Alignment.TopEnd)) {
                    AnimatedActionButton(
                        onClick = { showMenu = true },
                        isActive = isInWatched || isInWant,
                        icon = when {
                            isInWatched -> Icons.Default.CheckCircle
                            isInWant -> Icons.Default.Bookmark
                            else -> Icons.Default.Add
                        },
                        contentDescription = "Добавить в коллекцию",
                        modifier = Modifier
                            .padding(6.dp)
                            .size(32.dp)
                    )

                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        val isUpcoming = isUpcomingRelease(candidate.year)
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (isUpcoming) "Ещё не вышел (анонс)" else "В «Просмотрено»",
                                    color = if (isUpcoming) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f) else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            enabled = !isUpcoming,
                            onClick = {
                                showMenu = false
                                if (!isUpcoming) {
                                    onAddToWatched()
                                }
                            },
                            leadingIcon = {
                                AnimatedContent(targetState = isInWatched, label = "watchedCheck") { watched ->
                                    if (watched) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    } else {
                                        Icon(
                                            Icons.Default.Add,
                                            contentDescription = null,
                                            tint = if (isUpcoming) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f) else LocalContentColor.current
                                        )
                                    }
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("В «Буду смотреть»") },
                            onClick = {
                                showMenu = false
                                onAddToWant()
                            },
                            leadingIcon = {
                                AnimatedContent(targetState = isInWant, label = "wantCheck") { want ->
                                    if (want) {
                                        Icon(Icons.Default.Bookmark, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    } else {
                                        Icon(Icons.Default.Add, contentDescription = null)
                                    }
                                }
                            }
                        )
                    }
                }

                // Бейджи типа (Фильм/Сериал) — только на вкладке «Все» — и «Скоро» для анонсов
                val showTypeBadge = activeTypeFilter == "all"
                val showUpcomingBadge = isUpcomingRelease(candidate.year)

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
                                    text = if (candidate.type == "series") "Сериал" else "Фильм",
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
                if (candidate.rating > 0f) {
                    val ratingColor = when {
                        candidate.rating >= 7.5f -> Color(0xFF2E7D32)
                        candidate.rating >= 6.0f -> Color(0xFFE65100)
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
                                text = String.format(java.util.Locale.US, "%.1f", candidate.rating),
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
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp)
            ) {
                Text(
                    text = candidate.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val subtitleText = remember(candidate.year, candidate.genre) {
                    buildString {
                        if (candidate.year.isNotBlank()) append(candidate.year)
                        if (candidate.year.isNotBlank() && candidate.genre.isNotBlank()) append(" • ")
                        if (candidate.genre.isNotBlank()) append(candidate.genre)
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

@Composable
fun DiscoverSkeletonCardItem() {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.67f)
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .shimmerLoading()
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .height(16.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .shimmerLoading()
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.5f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .shimmerLoading()
                )
            }
        }
    }
}
