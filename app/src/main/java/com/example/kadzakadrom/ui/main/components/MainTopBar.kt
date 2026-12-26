package com.example.kadzakadrom.ui.main.components

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.kadzakadrom.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainTopBar(
    isSelectionMode: Boolean,
    selectedCount: Int,
    activeStatus: String,
    themeMode: String,
    onOpenDrawer: () -> Unit,
    onCancelSelection: () -> Unit,
    onRestoreSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    onMoveSelectedToTrash: () -> Unit,
    onOpenRandomizer: () -> Unit,
    onRefresh: () -> Unit = {},
    onThemeModeChange: (String) -> Unit
) {
    val pageTitle = when (activeStatus) {
        "discover" -> "Главная"
        "watched" -> "Просмотрено"
        "want" -> "Буду смотреть"
        "trash" -> "Корзина"
        else -> "Кадр за кадром"
    }

    TopAppBar(
        title = {
            if (isSelectionMode) {
                Text("Выбрано: $selectedCount")
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.app_logo),
                        contentDescription = "Логотип",
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    AnimatedContent(
                        targetState = pageTitle,
                        transitionSpec = {
                            (fadeIn(animationSpec = tween(220)) + slideInVertically { height -> height / 2 })
                                .togetherWith(fadeOut(animationSpec = tween(180)) + slideOutVertically { height -> -height / 2 })
                        },
                        label = "topBarTitleTransition"
                    ) { targetTitle ->
                        Text(targetTitle, style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
        },
        navigationIcon = {
            if (isSelectionMode) {
                IconButton(onClick = onCancelSelection) {
                    Icon(Icons.Default.Close, contentDescription = "Отмена")
                }
            } else {
                IconButton(onClick = onOpenDrawer) {
                    Icon(Icons.Default.Menu, contentDescription = "Меню")
                }
            }
        },
        actions = {
            if (isSelectionMode) {
                if (activeStatus == "trash") {
                    IconButton(onClick = onRestoreSelected) {
                        Icon(Icons.Default.RestoreFromTrash, contentDescription = "Восстановить выбранные")
                    }
                    IconButton(onClick = onDeleteSelected) {
                        Icon(Icons.Default.Delete, contentDescription = "Удалить выбранные")
                    }
                } else {
                    IconButton(onClick = onMoveSelectedToTrash) {
                        Icon(Icons.Default.Delete, contentDescription = "В корзину")
                    }
                }
            } else {
                if (activeStatus == "discover") {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Default.Refresh, contentDescription = "Обновить подборку", tint = MaterialTheme.colorScheme.primary)
                    }
                }
                if (activeStatus == "want") {
                    IconButton(onClick = onOpenRandomizer) {
                        Icon(Icons.Default.Movie, contentDescription = "Рандомайзер", tint = MaterialTheme.colorScheme.primary)
                    }
                }
                IconButton(onClick = {
                    val nextTheme = when (themeMode) {
                        "light" -> "dark"
                        "dark" -> "system"
                        else -> "light"
                    }
                    onThemeModeChange(nextTheme)
                }) {
                    val icon = when (themeMode) {
                        "light" -> Icons.Default.LightMode
                        "dark" -> Icons.Default.DarkMode
                        else -> Icons.Default.Brightness4
                    }
                    Icon(icon, contentDescription = "Тема")
                }
            }
        }
    )
}