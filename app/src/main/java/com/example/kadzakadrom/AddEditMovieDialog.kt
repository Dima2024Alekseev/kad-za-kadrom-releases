package com.example.kadzakadrom

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.util.UUID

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

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { imageUri = it.toString() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialMovie == null) "Добавить в коллекцию" else "Редактировать") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Название") },
                    modifier = Modifier.fillMaxWidth()
                )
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
                Button(
                    onClick = { launcher.launch("image/*") },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (imageUri.isBlank()) "Выбрать постер" else "Постер выбран")
                }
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
