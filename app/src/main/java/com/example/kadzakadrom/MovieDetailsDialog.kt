package com.example.kadzakadrom

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun MovieDetailsDialog(
    movie: MovieEntity,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(movie.title) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Тип: ${if (movie.type == "movie") "Фильм" else "Сериал"}")
                Text("Статус: ${if (movie.status == "watched") "Просмотрено" else "Хочу посмотреть"}")
                if (movie.year.isNotBlank()) Text("Год: ${movie.year}")
                if (movie.genre.isNotBlank()) Text("Жанр: ${movie.genre}")
                if (movie.rating > 0) Text("Рейтинг: ⭐ ${movie.rating}/10")
                if (movie.comment.isNotBlank()) Text("Комментарий: ${movie.comment}")
            }
        },
        confirmButton = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = { onDelete(); onDismiss() }) {
                    Text("Удалить", color = MaterialTheme.colorScheme.error)
                }
                Row {
                    TextButton(onClick = { onEdit(); onDismiss() }) {
                        Text("Править")
                    }
                    Button(onClick = onDismiss) {
                        Text("Закрыть")
                    }
                }
            }
        }
    )
}
