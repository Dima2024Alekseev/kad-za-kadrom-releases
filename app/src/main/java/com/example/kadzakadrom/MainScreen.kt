package com.example.kadzakadrom

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import android.speech.RecognizerIntent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL

enum class SortOption(val title: String) {
    DATE_DESC("Сначала новые"),
    RATING_DESC("По рейтингу"),
    TITLE_ASC("По названию"),
    YEAR_DESC("По году выхода")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel = viewModel(),
    isOffline: Boolean = false,
    themeMode: String = "system",
    onThemeModeChange: (String) -> Unit = {},
    dynamicColorEnabled: Boolean = true,
    onDynamicColorChange: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    val allMovies by viewModel.movies.collectAsState()
    val activeStatus by viewModel.activeStatus.collectAsState()
    val activeType by viewModel.activeType.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()

    val gridState = rememberLazyGridState()

    LaunchedEffect(activeStatus, activeType) {
        gridState.scrollToItem(0)
    }

    var selectedSort by remember { mutableStateOf(SortOption.DATE_DESC) }
    var showSortMenu by remember { mutableStateOf(false) }

    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedMovieIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showEmptyTrashConfirmDialog by remember { mutableStateOf(false) }

    var isDownloadingUpdate by remember { mutableStateOf(false) }
    var updateDownloadProgress by remember { mutableStateOf(-1f) }
    var updateDownloadStatusText by remember { mutableStateOf("") }

    BackHandler(enabled = isSelectionMode) {
        isSelectionMode = false
        selectedMovieIds = emptySet()
    }

    val watchedCount = remember(allMovies) { allMovies.count { it.status == "watched" && !it.isTrash } }
    val wantCount = remember(allMovies) { allMovies.count { it.status == "want" && !it.isTrash } }
    val trashCount = remember(allMovies) { allMovies.count { it.isTrash } }

    val watchedMovies = remember(allMovies) { allMovies.filter { it.status == "watched" && !it.isTrash } }
    val ratedMovies = remember(watchedMovies) { watchedMovies.filter { it.rating > 0f } }

    val averageRating = remember(ratedMovies) {
        if (ratedMovies.isNotEmpty()) {
            String.format(java.util.Locale.US, "%.1f", ratedMovies.map { it.rating.toDouble() }.average())
        } else "—"
    }

    val topGenres = remember(watchedMovies) {
        watchedMovies
            .flatMap { it.genre.split(",", "/", ";", "•").map { g -> g.trim() }.filter { g -> g.isNotBlank() } }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(3)
            .map { it.key }
    }

    val ratingBrackets = remember(ratedMovies) {
        val total = ratedMovies.size.coerceAtLeast(1)
        val count910 = ratedMovies.count { it.rating >= 8.5f }
        val count78 = ratedMovies.count { it.rating >= 7.0f && it.rating < 8.5f }
        val count56 = ratedMovies.count { it.rating >= 5.0f && it.rating < 7.0f }
        val count14 = ratedMovies.count { it.rating < 5.0f }
        listOf(
            "8.5-10" to (count910.toFloat() / total),
            "7.0-8.4" to (count78.toFloat() / total),
            "5.0-6.9" to (count56.toFloat() / total),
            "< 5.0" to (count14.toFloat() / total)
        )
    }

    val currentStatusMovies = remember(allMovies, activeStatus) {
        if (activeStatus == "trash") {
            allMovies.filter { it.isTrash }
        } else {
            allMovies.filter { it.status == activeStatus && !it.isTrash }
        }
    }
    val allCount = currentStatusMovies.size
    val moviesCount = remember(currentStatusMovies) { currentStatusMovies.count { it.type == "movie" } }
    val seriesCount = remember(currentStatusMovies) { currentStatusMovies.count { it.type == "series" } }

    val movies = remember(allMovies, activeStatus, activeType, searchQuery, selectedSort) {
        val filtered = allMovies.filter { movie ->
            val matchStatus = if (activeStatus == "trash") movie.isTrash else (!movie.isTrash && movie.status == activeStatus)
            val matchType = activeType == "all" || movie.type == activeType
            val matchQuery = searchQuery.isBlank() ||
                    movie.title.contains(searchQuery, ignoreCase = true) ||
                    movie.genre.contains(searchQuery, ignoreCase = true)
            matchStatus && matchType && matchQuery
        }
        when (selectedSort) {
            SortOption.DATE_DESC -> filtered.sortedByDescending { it.dateAdded.toLongOrNull() ?: 0L }
            SortOption.RATING_DESC -> filtered.sortedByDescending { it.rating }
            SortOption.TITLE_ASC -> filtered.sortedBy { it.title.lowercase() }
            SortOption.YEAR_DESC -> filtered.sortedByDescending { it.year.toIntOrNull() ?: 0 }
        }
    }

    var showAddDialog by remember { mutableStateOf(false) }
    var showRandomizerDialog by remember { mutableStateOf(false) }
    var editingMovie by remember { mutableStateOf<MovieEntity?>(null) }
    var selectedMovieForDetails by remember { mutableStateOf<MovieEntity?>(null) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateDialogInfo by remember { mutableStateOf<org.json.JSONObject?>(null) }
    var upToDateDialog by remember { mutableStateOf(false) }

    val checkForUpdate: suspend (Boolean) -> Unit = { isManual ->
        try {
            val json = withContext(Dispatchers.IO) {
                val timestamp = System.currentTimeMillis()
                val url = URL("https://raw.githubusercontent.com/Dima2024Alekseev/kad-za-kadrom-releases/main/version.json?t=$timestamp")
                val connection = (url.openConnection() as java.net.HttpURLConnection).apply {
                    useCaches = false
                    defaultUseCaches = false
                    connectTimeout = 5000
                    readTimeout = 5000
                    setRequestProperty("Cache-Control", "no-cache, no-store, must-revalidate")
                    setRequestProperty("Pragma", "no-cache")
                    setRequestProperty("User-Agent", "KadZaKadrom/3.3")
                }
                val text = connection.inputStream.bufferedReader().use { it.readText() }
                connection.disconnect()
                org.json.JSONObject(text)
            }

            val serverCode = json.optLong("versionCode", 0L)
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            val currentCode = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                info.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                info.versionCode.toLong()
            }

            android.util.Log.d("KAD_DEBUG", "checkForUpdate: serverCode=$serverCode, currentCode=$currentCode")

            if (serverCode > currentCode) {
                updateDialogInfo = json
            } else if (isManual) {
                upToDateDialog = true
            }
        } catch (e: Exception) {
            android.util.Log.e("KAD_DEBUG", "Update check error", e)
            if (isManual) {
                android.widget.Toast.makeText(context, "Не удалось проверить обновления: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                scope.launch {
                    checkForUpdate(false)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val prefs = remember { context.getSharedPreferences("kad_za_kadrom", Context.MODE_PRIVATE) }
    var biometricEnabled by remember { mutableStateOf(prefs.getString("biometric_enabled", "false") == "true") }
    var pushEnabled by remember { mutableStateOf(prefs.getString("push_enabled", "true") == "true") }

    LaunchedEffect(pushEnabled) {
        try {
            if (pushEnabled) {
                com.google.firebase.messaging.FirebaseMessaging.getInstance().subscribeToTopic("updates")
            } else {
                com.google.firebase.messaging.FirebaseMessaging.getInstance().unsubscribeFromTopic("updates")
            }
        } catch (e: Exception) {
            android.util.Log.e("KAD_DEBUG", "FCM topic subscription error", e)
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spokenText = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spokenText.isNullOrBlank()) {
                viewModel.setSearchQuery(spokenText)
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            scope.launch {
                try {
                    val inputStream = context.contentResolver.openInputStream(it)
                    val json = inputStream?.bufferedReader().use { reader -> reader?.readText() }
                    if (!json.isNullOrBlank()) {
                        val success = viewModel.importBackupJson(json)
                        if (success) {
                            android.widget.Toast.makeText(context, "Резервная копия успешно восстановлена!", android.widget.Toast.LENGTH_SHORT).show()
                        } else {
                            android.widget.Toast.makeText(context, "Ошибка импорта: неверный формат файла", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                    android.widget.Toast.makeText(context, "Ошибка импорта: " + e.message, android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .widthIn(max = 340.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.app_logo),
                        contentDescription = "Логотип",
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                    )
                    Column {
                        Text("Кадр за кадром", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("твой личная киноистория", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Блок расширенной статистики коллекции
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            "Статистика коллекции",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Основные показатели: Просмотрено, В планах, Средняя оценка
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("$watchedCount", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Text("Просмотрено", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Box(modifier = Modifier.height(28.dp).width(1.dp).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)))
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("$wantCount", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                                Text("В планах", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Box(modifier = Modifier.height(28.dp).width(1.dp).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)))
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Star, contentDescription = null, tint = androidx.compose.ui.graphics.Color(0xFFFFC107), modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text(averageRating, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                }
                                Text("Ср. оценка", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }

                        if (topGenres.isNotEmpty()) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Category, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Любимые жанры: ", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    topGenres.joinToString(", "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (ratedMovies.isNotEmpty()) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                            Text("Распределение оценок", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(6.dp))

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                ratingBrackets.forEach { (range, fraction) ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(range, style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(52.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        LinearProgressIndicator(
                                            progress = { fraction },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(3.dp)),
                                            color = MaterialTheme.colorScheme.primary,
                                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("${(fraction * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                NavigationDrawerItem(
                    label = { Text("Просмотренное") },
                    selected = activeStatus == "watched",
                    onClick = {
                        if (activeStatus == "watched") {
                            scope.launch { gridState.animateScrollToItem(0) }
                        } else {
                            viewModel.setStatus("watched")
                        }
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
                NavigationDrawerItem(
                    label = { Text("Хочу посмотреть") },
                    selected = activeStatus == "want",
                    onClick = {
                        if (activeStatus == "want") {
                            scope.launch { gridState.animateScrollToItem(0) }
                        } else {
                            viewModel.setStatus("want")
                        }
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
                NavigationDrawerItem(
                    label = { Text("Корзина ($trashCount)") },
                    selected = activeStatus == "trash",
                    icon = { Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    onClick = {
                        if (activeStatus == "trash") {
                            scope.launch { gridState.animateScrollToItem(0) }
                        } else {
                            viewModel.setStatus("trash")
                        }
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                Text("Настройки", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 20.dp))
                Spacer(modifier = Modifier.height(8.dp))

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            "Тема оформления",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = themeMode == "system",
                                onClick = { onThemeModeChange("system") },
                                leadingIcon = { Icon(Icons.Default.BrightnessAuto, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Авто", fontSize = 11.sp) },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = themeMode == "light",
                                onClick = { onThemeModeChange("light") },
                                leadingIcon = { Icon(Icons.Default.LightMode, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Светлая", fontSize = 11.sp) },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = themeMode == "dark",
                                onClick = { onThemeModeChange("dark") },
                                leadingIcon = { Icon(Icons.Default.DarkMode, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Тёмная", fontSize = 11.sp) },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        val supportsDynamicColor = remember { android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text("Динамические цвета", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    if (supportsDynamicColor) "Материальные цвета системы" else "Требуется Android 12+",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = dynamicColorEnabled && supportsDynamicColor,
                                enabled = supportsDynamicColor,
                                onCheckedChange = { checked ->
                                    onDynamicColorChange(checked)
                                }
                            )
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Биометрия при входе", style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = biometricEnabled,
                                onCheckedChange = { checked ->
                                    biometricEnabled = checked
                                    prefs.edit().putString("biometric_enabled", if (checked) "true" else "false").apply()
                                }
                            )
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Push-уведомления", style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = pushEnabled,
                                onCheckedChange = { checked ->
                                    pushEnabled = checked
                                    prefs.edit().putString("push_enabled", if (checked) "true" else "false").apply()
                                    if (checked) {
                                        com.google.firebase.messaging.FirebaseMessaging.getInstance().subscribeToTopic("updates")
                                    } else {
                                        com.google.firebase.messaging.FirebaseMessaging.getInstance().unsubscribeFromTopic("updates")
                                    }
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            isCheckingUpdate = true
                            try {
                                checkForUpdate(true)
                            } finally {
                                isCheckingUpdate = false
                            }
                        }
                    },
                    enabled = !isCheckingUpdate,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    if (isCheckingUpdate) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(if (isCheckingUpdate) "Проверка..." else "Проверить обновления")
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            scope.launch {
                                try {
                                    val json = viewModel.exportBackupJson()
                                    if (json.isBlank() || json == "[]") {
                                        android.widget.Toast.makeText(context, "Нет данных для экспорта", android.widget.Toast.LENGTH_SHORT).show()
                                        return@launch
                                    }
                                    val file = File(context.cacheDir, "backups").apply { mkdirs() }
                                    val backupFile = File(file, "kad-za-kadrom-backup.json")
                                    backupFile.writeText(json)
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", backupFile)
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/json"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Экспорт резервной копии"))
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                    android.widget.Toast.makeText(context, "Ошибка экспорта: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Экспорт")
                    }
                    Button(
                        onClick = { importLauncher.launch("application/json") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Импорт")
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    ) {
        Scaffold(
            topBar = {
                Column {
                    AnimatedVisibility(
                        visible = isOffline,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WifiOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(24.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Нет интернет-соединения",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Добавление фильмов и сериалов по сети недоступно. Проверьте ваше интернет-соединение.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.9f)
                                    )
                                }
                            }
                        }
                    }
                    if (isSelectionMode) {
                        TopAppBar(
                            title = {
                                Text(
                                    text = "Выбрано: ${selectedMovieIds.size}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            navigationIcon = {
                                IconButton(onClick = {
                                    isSelectionMode = false
                                    selectedMovieIds = emptySet()
                                }) {
                                    Icon(Icons.Default.Close, contentDescription = "Отмена")
                                }
                            },
                            actions = {
                                val currentIds = movies.map { it.id }.toSet()
                                val allSelected = currentIds.isNotEmpty() && selectedMovieIds.containsAll(currentIds)

                                TextButton(
                                    onClick = {
                                        selectedMovieIds = if (allSelected) {
                                            emptySet()
                                        } else {
                                            currentIds
                                        }
                                    }
                                ) {
                                    Text(
                                        text = if (allSelected) "Снять всё" else "Выбрать все",
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                if (activeStatus == "trash") {
                                    IconButton(
                                        onClick = {
                                            if (selectedMovieIds.isNotEmpty()) {
                                                val idsToRestore = selectedMovieIds.toList()
                                                idsToRestore.forEach { id -> viewModel.restoreFromTrash(id) }
                                                isSelectionMode = false
                                                selectedMovieIds = emptySet()
                                                android.widget.Toast.makeText(context, "Восстановлено: ${idsToRestore.size}", android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        enabled = selectedMovieIds.isNotEmpty()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.RestoreFromTrash,
                                            contentDescription = "Восстановить",
                                            tint = if (selectedMovieIds.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        if (selectedMovieIds.isNotEmpty()) {
                                            showDeleteConfirmDialog = true
                                        }
                                    },
                                    enabled = selectedMovieIds.isNotEmpty()
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Удалить выбранное",
                                        tint = if (selectedMovieIds.isNotEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        )
                    } else {
                        TopAppBar(
                            title = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.app_logo),
                                        contentDescription = "Логотип",
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                    )
                                    Text(
                                        "Кадр за кадром",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            },
                            navigationIcon = {
                                IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                    Icon(Icons.Default.Menu, contentDescription = "Меню")
                                }
                            }
                        )
                    }
                    TabRow(
                        selectedTabIndex = if (activeStatus == "watched") 0 else 1,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.primary,
                        indicator = { tabPositions ->
                            if (activeStatus != "trash" && tabPositions.isNotEmpty()) {
                                val index = if (activeStatus == "watched") 0 else 1
                                TabRowDefaults.SecondaryIndicator(
                                    modifier = Modifier.tabIndicatorOffset(tabPositions[index]),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        divider = { HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)) }
                    ) {
                        Tab(
                            selected = activeStatus == "watched",
                            onClick = {
                                if (activeStatus == "watched") {
                                    scope.launch { gridState.animateScrollToItem(0) }
                                } else {
                                    viewModel.setStatus("watched")
                                }
                            },
                            text = {
                                Text(
                                    "Просмотрено ($watchedCount)",
                                    fontWeight = if (activeStatus == "watched") FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            icon = {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                        Tab(
                            selected = activeStatus == "want",
                            onClick = {
                                if (activeStatus == "want") {
                                    scope.launch { gridState.animateScrollToItem(0) }
                                } else {
                                    viewModel.setStatus("want")
                                }
                            },
                            text = {
                                Text(
                                    "В планах ($wantCount)",
                                    fontWeight = if (activeStatus == "want") FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            icon = {
                                Icon(
                                    imageVector = Icons.Default.Bookmark,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                    }
                }
            }
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { viewModel.setSearchQuery(it) },
                        placeholder = { Text("Поиск фильмов...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (searchQuery.isNotBlank()) {
                                    IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Очистить")
                                    }
                                }
                                IconButton(onClick = {
                                    try {
                                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
                                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Скажите название фильма или сериала...")
                                        }
                                        speechLauncher.launch(intent)
                                    } catch (e: Exception) {
                                        android.widget.Toast.makeText(context, "Голосовой ввод недоступен на вашем устройстве", android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                }) {
                                    Icon(
                                        imageVector = Icons.Default.Mic,
                                        contentDescription = "Голосовой поиск",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState())
                        ) {
                            FilterChip(
                                selected = activeType == "all",
                                onClick = { viewModel.setType("all") },
                                leadingIcon = { Icon(Icons.Default.VideoLibrary, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                label = { Text("Все ($allCount)", fontSize = 11.sp, maxLines = 1) },
                                shape = RoundedCornerShape(20.dp)
                            )
                            FilterChip(
                                selected = activeType == "movie",
                                onClick = { viewModel.setType("movie") },
                                leadingIcon = { Icon(Icons.Default.Movie, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                label = { Text("Фильмы ($moviesCount)", fontSize = 11.sp, maxLines = 1) },
                                shape = RoundedCornerShape(20.dp)
                            )
                            FilterChip(
                                selected = activeType == "series",
                                onClick = { viewModel.setType("series") },
                                leadingIcon = { Icon(Icons.Default.Tv, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                label = { Text("Сериалы ($seriesCount)", fontSize = 11.sp, maxLines = 1) },
                                shape = RoundedCornerShape(20.dp)
                            )
                        }

                        Box {
                            IconButton(onClick = { showSortMenu = true }) {
                                Icon(
                                    imageVector = Icons.Default.Sort,
                                    contentDescription = "Сортировка",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false }
                            ) {
                                SortOption.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option.title) },
                                        leadingIcon = {
                                            if (option == selectedSort) {
                                                Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            }
                                        },
                                        onClick = {
                                            selectedSort = option
                                            showSortMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (activeStatus == "trash" && movies.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                    Text(
                                        "Корзина ($trashCount)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                TextButton(
                                    onClick = { showEmptyTrashConfirmDialog = true }
                                ) {
                                    Text("Очистить корзину", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    AnimatedContent(
                        targetState = movies.isEmpty(),
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "GridTransition"
                    ) { isEmpty ->
                        if (isEmpty) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(24.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                                        modifier = Modifier.size(84.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Movie,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(44.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text("Коллекция пуста", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        if (searchQuery.isNotBlank()) "Ничего не найдено по запросу \"$searchQuery\""
                                        else "Нажмите +, чтобы добавить первый фильм или сериал",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        } else {
                            val rowLoadingMap = remember { mutableStateMapOf<String, Boolean>() }

                            LazyVerticalGrid(
                                state = gridState,
                                columns = GridCells.Adaptive(minSize = 160.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(bottom = 85.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                itemsIndexed(movies, key = { _, movie -> movie.id }) { index, movie ->
                                    val isSelected = selectedMovieIds.contains(movie.id)
                                    val pairIndex = if (index % 2 == 0) index + 1 else index - 1
                                    val pairMovie = if (pairIndex in movies.indices) movies[pairIndex] else null

                                    val isSelfLoading = rowLoadingMap[movie.id] ?: (movie.image.isNotBlank())
                                    val isPairLoading = pairMovie?.let { rowLoadingMap[it.id] ?: (it.image.isNotBlank()) } ?: false
                                    val showRowSkeleton = isSelfLoading || isPairLoading

                                    MovieCardItem(
                                        movie = movie,
                                        isSelectionMode = isSelectionMode,
                                        isSelected = isSelected,
                                        showSkeleton = showRowSkeleton,
                                        onLoadingStateChange = { isLoading ->
                                            rowLoadingMap[movie.id] = isLoading
                                        },
                                        onClick = {
                                            if (isSelectionMode) {
                                                selectedMovieIds = if (isSelected) {
                                                    selectedMovieIds - movie.id
                                                } else {
                                                    selectedMovieIds + movie.id
                                                }
                                                if (selectedMovieIds.isEmpty()) {
                                                    isSelectionMode = false
                                                }
                                            } else {
                                                selectedMovieForDetails = movie
                                            }
                                        },
                                        onLongClick = {
                                            if (!isSelectionMode) {
                                                isSelectionMode = true
                                                selectedMovieIds = setOf(movie.id)
                                            } else {
                                                selectedMovieIds = if (isSelected) {
                                                    selectedMovieIds - movie.id
                                                } else {
                                                    selectedMovieIds + movie.id
                                                }
                                                if (selectedMovieIds.isEmpty()) {
                                                    isSelectionMode = false
                                                }
                                            }
                                        },
                                        onStatusChange = {
                                            val newStatus = if (movie.status == "watched") "want" else "watched"
                                            val updated = movie.copy(status = newStatus)
                                            viewModel.addOrUpdateMovie(updated)
                                            val msg = if (newStatus == "watched") "Перенесено в «Просмотренное»!" else "Перенесено в «Хочу посмотреть»!"
                                            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                                        },
                                        onDelete = {
                                            if (activeStatus == "trash") {
                                                viewModel.permanentDeleteMovie(movie.id)
                                                android.widget.Toast.makeText(context, "Удалено навсегда", android.widget.Toast.LENGTH_SHORT).show()
                                            } else {
                                                viewModel.moveToTrash(movie.id)
                                                android.widget.Toast.makeText(context, "Перенесено в Корзину", android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Плавающий навбар поверх сетки без прямоугольной подложки
                Surface(
                    shape = RoundedCornerShape(32.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        // Левая кнопка — сетка / меню (GridView)
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(
                                imageVector = Icons.Default.GridView,
                                contentDescription = "Меню",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        // Центральная выделенная плюс-кнопка (+)
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .size(48.dp)
                                .clickable { showAddDialog = true }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Добавить",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        // Правая кнопка — рулетка фильмов (Equalizer)
                        IconButton(onClick = { showRandomizerDialog = true }) {
                            Icon(
                                imageVector = Icons.Default.Equalizer,
                                contentDescription = "Рулетка фильмов",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddEditMovieDialog(
            defaultStatus = activeStatus,
            existingMovies = allMovies,
            isOffline = isOffline,
            onDismiss = { showAddDialog = false },
            onSave = { movie ->
                viewModel.addOrUpdateMovie(movie)
                viewModel.setStatus(movie.status)
                viewModel.setType("all")
                viewModel.setSearchQuery("")
            }
        )
    }

    if (showRandomizerDialog) {
        RandomizerDialog(
            movies = allMovies.filter { !it.isTrash },
            onDismiss = { showRandomizerDialog = false },
            onSelectMovie = { selected ->
                selectedMovieForDetails = selected
            }
        )
    }

    editingMovie?.let { movie ->
        AddEditMovieDialog(
            initialMovie = movie,
            defaultStatus = movie.status,
            existingMovies = allMovies,
            isOffline = isOffline,
            onDismiss = { editingMovie = null },
            onSave = { updated ->
                viewModel.addOrUpdateMovie(updated)
                viewModel.setStatus(updated.status)
                viewModel.setType("all")
                viewModel.setSearchQuery("")
            }
        )
    }

    selectedMovieForDetails?.let { movie ->
        MovieDetailsDialog(
            movie = movie,
            onDismiss = { selectedMovieForDetails = null },
            onEdit = {
                editingMovie = movie
            },
            onDelete = {
                if (movie.isTrash) {
                    viewModel.permanentDeleteMovie(movie.id)
                    android.widget.Toast.makeText(context, "Удалено навсегда", android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    viewModel.moveToTrash(movie.id)
                    android.widget.Toast.makeText(context, "Перенесено в Корзину", android.widget.Toast.LENGTH_SHORT).show()
                }
            },
            onRestore = {
                viewModel.restoreFromTrash(movie.id)
                android.widget.Toast.makeText(context, "Восстановлено из Корзины!", android.widget.Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (showDeleteConfirmDialog) {
        val count = selectedMovieIds.size
        val isTrashTab = activeStatus == "trash"
        val isAll = if (isTrashTab) count == movies.size else count == allMovies.size
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = { Text(if (isTrashTab) "Удалить навсегда?" else if (isAll) "Очистить коллекцию?" else "Переместить в Корзину?") },
            text = {
                Text(
                    if (isTrashTab) "Вы действительно хотите безвозвратно удалить выбранные элементы ($count шт.)? Это действие нельзя отменить."
                    else if (isAll) "Вы действительно хотите переместить всю коллекцию ($count шт.) в Корзину?"
                    else "Вы действительно хотите переместить выбранные элементы ($count шт.) в Корзину?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirmDialog = false
                        val idsToDelete = selectedMovieIds.toList()
                        scope.launch {
                            idsToDelete.forEach { id ->
                                if (isTrashTab) {
                                    viewModel.permanentDeleteMovie(id)
                                } else {
                                    viewModel.moveToTrash(id)
                                }
                            }
                            isSelectionMode = false
                            selectedMovieIds = emptySet()
                            val msg = if (isTrashTab) "Безвозвратно удалено: $count" else "Перенесено в Корзину: $count"
                            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(if (isTrashTab) "Удалить навсегда" else "В Корзину")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text("Отмена")
                }
            }
        )
    }

    if (showEmptyTrashConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showEmptyTrashConfirmDialog = false },
            title = { Text("Очистить корзину?") },
            text = { Text("Вы действительно хотите окончательно удалить все элементы из Корзины ($trashCount шт.)? Это действие нельзя отменить.") },
            confirmButton = {
                Button(
                    onClick = {
                        showEmptyTrashConfirmDialog = false
                        viewModel.emptyTrash()
                        android.widget.Toast.makeText(context, "Корзина очищена!", android.widget.Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Очистить")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyTrashConfirmDialog = false }) {
                    Text("Отмена")
                }
            }
        )
    }

    updateDialogInfo?.let { json ->
        val versionName = json.optString("versionName", "")
        val changelog = json.optString("changelog", "Доступно новое обновление.")
        val apkUrl = json.optString("apkUrl", "")
        AlertDialog(
            onDismissRequest = { updateDialogInfo = null },
            title = { Text("Доступно обновление v$versionName") },
            text = { Text(changelog) },
            confirmButton = {
                Button(onClick = {
                    val updateUrl = apkUrl
                    updateDialogInfo = null
                    val updateBridge = UpdateBridge(context as Activity)
                    updateBridge.downloadAndInstall(
                        apkUrl = updateUrl,
                        onStart = {
                            isDownloadingUpdate = true
                            updateDownloadProgress = 0f
                            updateDownloadStatusText = "Подготовка к скачиванию..."
                        },
                        onProgress = { fraction, downloadedMb, totalMb ->
                            isDownloadingUpdate = true
                            updateDownloadProgress = fraction
                            updateDownloadStatusText = if (totalMb > 0) {
                                val pct = (fraction * 100).toInt().coerceIn(0, 100)
                                String.format(java.util.Locale.US, "Загрузка: %.1f MB / %.1f MB (%d%%)", downloadedMb, totalMb, pct)
                            } else {
                                String.format(java.util.Locale.US, "Загружено: %.1f MB", downloadedMb)
                            }
                        },
                        onError = {
                            isDownloadingUpdate = false
                        }
                    )
                }) {
                    Text("Скачать и обновить")
                }
            },
            dismissButton = {
                TextButton(onClick = { updateDialogInfo = null }) {
                    Text("Позже")
                }
            }
        )
    }

    if (isDownloadingUpdate) {
        AlertDialog(
            onDismissRequest = { },
            properties = androidx.compose.ui.window.DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false
            ),
            title = { Text("Скачивание обновления") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (updateDownloadProgress >= 0f) {
                        LinearProgressIndicator(
                            progress = { updateDownloadProgress.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }

                    Text(
                        text = updateDownloadStatusText.ifBlank { "Скачивание файла установочного пакета..." },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )

                    Text(
                        text = "Пожалуйста, подождите. Установка начнется автоматически после завершения загрузки.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {}
        )
    }

    if (upToDateDialog) {
        AlertDialog(
            onDismissRequest = { upToDateDialog = false },
            title = { Text("Обновления не требуются") },
            text = { Text("У вас установлена самая последняя версия приложения.") },
            confirmButton = {
                Button(onClick = { upToDateDialog = false }) {
                    Text("ОК")
                }
            }
        )
    }
}
