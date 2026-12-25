package com.example.kadzakadrom.ui.main.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.kadzakadrom.ui.main.SortOption

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterChipsRow(
    activeType: String,
    selectedSort: SortOption,
    onTypeChange: (String) -> Unit,
    onSortChange: (SortOption) -> Unit
) {
    var showSortMenu by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        // Чипсы типа (Все / Фильмы / Сериалы) + Кнопка сортировки
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = activeType == "all",
                    onClick = { onTypeChange("all") },
                    label = { Text("Все") }
                )
                FilterChip(
                    selected = activeType == "movie",
                    onClick = { onTypeChange("movie") },
                    label = { Text("Фильмы") }
                )
                FilterChip(
                    selected = activeType == "series",
                    onClick = { onTypeChange("series") },
                    label = { Text("Сериалы") }
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Box {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(38.dp),
                    onClick = { showSortMenu = true }
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = Icons.Default.Sort,
                            contentDescription = "Сортировка",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = showSortMenu,
                    onDismissRequest = { showSortMenu = false }
                ) {
                    SortOption.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.title) },
                            onClick = {
                                onSortChange(option)
                                showSortMenu = false
                            },
                            leadingIcon = if (selectedSort == option) {
                                { Icon(Icons.Default.Check, contentDescription = null) }
                            } else null
                        )
                    }
                }
            }
        }
    }
}
