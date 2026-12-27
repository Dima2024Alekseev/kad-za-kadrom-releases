package com.example.kadzakadrom.ui.main

import android.app.Activity
import android.content.Intent
import android.util.Log
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import com.example.kadzakadrom.BuildConfig
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshContainer
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.kadzakadrom.R
import com.example.kadzakadrom.data.local.MovieEntity
import com.example.kadzakadrom.ui.components.DiscoverCardItem
import com.example.kadzakadrom.ui.components.DiscoverSkeletonCardItem
import com.example.kadzakadrom.ui.components.MovieCardItem
import com.example.kadzakadrom.ui.dialogs.AboutDialog
import com.example.kadzakadrom.ui.dialogs.AddEditMovieDialog
import com.example.kadzakadrom.ui.dialogs.CinemetaCandidate
import com.example.kadzakadrom.ui.dialogs.MovieDetailsDialog
import com.example.kadzakadrom.ui.dialogs.RandomizerDialog
import com.example.kadzakadrom.ui.dialogs.VoiceInputDialog
import com.example.kadzakadrom.ui.main.components.FilterChipsRow
import com.example.kadzakadrom.ui.main.components.MainTopBar
import com.example.kadzakadrom.ui.main.components.SettingsBottomSheet
import com.example.kadzakadrom.ui.main.components.StatsBottomSheet
import com.example.kadzakadrom.utils.UpdateBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

enum class SortOption(val title: String) {
    DEFAULT("По умолчанию"),
    RATING_DESC("По рейтингу"),
    TITLE_ASC("По названию"),
    YEAR_DESC("По году выхода"),
    DATE_DESC("Сначала новые")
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

    var selectedSort by remember { mutableStateOf(SortOption.DEFAULT) }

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
    val wantMovies = remember(allMovies) { allMovies.filter { it.status == "want" && !it.isTrash } }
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

    val discoverMovies by viewModel.discoverMovies.collectAsState()
    val isDiscoverLoading by viewModel.isDiscoverLoading.collectAsState()
    val isDiscoverLoadingMore by viewModel.isDiscoverLoadingMore.collectAsState()

    LaunchedEffect(activeType, activeStatus) {
        if (activeStatus == "discover") {
            viewModel.loadDiscoverItems(activeType)
        }
    }

    // При смене фильтров, типа, сортировки, статуса или текста поиска отматываем скролл строго наверх (0)
    LaunchedEffect(activeStatus, activeType, selectedSort, searchQuery) {
        gridState.scrollToItem(0)
    }

    // Гарантированный сброс скролла на 0 при завершении загрузки новой категории
    LaunchedEffect(isDiscoverLoading) {
        if (!isDiscoverLoading) {
            gridState.scrollToItem(0)
        }
    }

    val shouldLoadMore = remember(gridState) {
        derivedStateOf {
            val lastVisibleIndex = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val totalItems = gridState.layoutInfo.totalItemsCount
            lastVisibleIndex >= totalItems - 6 && totalItems > 0
        }
    }

    LaunchedEffect(shouldLoadMore.value, activeStatus) {
        if (shouldLoadMore.value && activeStatus == "discover") {
            viewModel.loadNextDiscoverPage()
        }
    }

    val filteredDiscoverMovies = remember(discoverMovies, activeType, searchQuery, selectedSort, allMovies) {
        val trimmedQuery = searchQuery.trim()
        val filtered = discoverMovies.filter { candidate ->
            // Исключаем из витрины «Популярное» фильмы и сериалы, уже добавленные в коллекцию
            val isAlreadyInCollection = allMovies.any { saved ->
                !saved.isTrash && (saved.id == candidate.id || saved.title.equals(candidate.title, ignoreCase = true))
            }
            if (isAlreadyInCollection) return@filter false

            val matchType = activeType == "all" || candidate.type == activeType
            val matchQuery = trimmedQuery.isBlank() ||
                    candidate.title.contains(trimmedQuery, ignoreCase = true) ||
                    candidate.genre.contains(trimmedQuery, ignoreCase = true)
            matchType && matchQuery
        }
        when (selectedSort) {
            SortOption.RATING_DESC -> filtered.sortedByDescending { it.rating }
            SortOption.TITLE_ASC -> filtered.sortedBy { it.title.lowercase() }
            SortOption.YEAR_DESC -> filtered.sortedByDescending { it.year.toIntOrNull() ?: 0 }
            else -> filtered
        }
    }

    val movies = remember(allMovies, activeStatus, activeType, searchQuery, selectedSort) {
        val trimmedQuery = searchQuery.trim()
        val filtered = allMovies.filter { movie ->
            val matchStatus = if (activeStatus == "trash") movie.isTrash else (!movie.isTrash && movie.status == activeStatus)
            val matchType = activeType == "all" || movie.type == activeType
            val matchQuery = trimmedQuery.isBlank() ||
                    movie.title.contains(trimmedQuery, ignoreCase = true) ||
                    movie.genre.contains(trimmedQuery, ignoreCase = true)
            matchStatus && matchType && matchQuery
        }
        when (selectedSort) {
            SortOption.DEFAULT, SortOption.DATE_DESC -> filtered.sortedByDescending { it.dateAdded.toLongOrNull() ?: 0L }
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
    var availableUpdateUrl by remember { mutableStateOf<String?>(null) }
    var availableUpdateVersion by remember { mutableStateOf<String?>(null) }
    var showLatestVersionDialog by remember { mutableStateOf(false) }
    var showStatsSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showExportSuccessDialog by remember { mutableStateOf<String?>(null) }
    var showImportConfirmDialog by remember { mutableStateOf<String?>(null) }
    var showVoiceSearchDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            try {
                val jsonString = context.contentResolver.openInputStream(it)?.bufferedReader()?.use { reader -> reader.readText() }
                if (!jsonString.isNullOrBlank()) {
                    showImportConfirmDialog = jsonString
                } else {
                    android.widget.Toast.makeText(context, "Выбранный файл бэкапа пуст", android.widget.Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                android.widget.Toast.makeText(context, "Ошибка чтения файла бэкапа", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    val exportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let {
            try {
                showExportSuccessDialog?.let { jsonContent ->
                    context.contentResolver.openOutputStream(it)?.use { stream ->
                        stream.write(jsonContent.toByteArray(Charsets.UTF_8))
                    }
                    android.widget.Toast.makeText(context, "Файл бэкапа успешно сохранен!", android.widget.Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                android.widget.Toast.makeText(context, "Ошибка сохранения бэкапа", android.widget.Toast.LENGTH_SHORT).show()
            } finally {
                showExportSuccessDialog = null
            }
        }
    }

    suspend fun checkForUpdate(isManualCheck: Boolean = true) {
        if (!isOffline) {
            if (isManualCheck) isCheckingUpdate = true
            try {
                val result = withContext(Dispatchers.IO) {
                    val urls = listOf(
                        "https://raw.githubusercontent.com/Dima2024Alekseev/kad-za-kadrom-releases/main/version.json",
                        "https://raw.githubusercontent.com/ALEKS-ALEXAN/KadZaKadrom/main/version.json"
                    )
                    var foundResult: Triple<String, String, Boolean>? = null
                    for (urlStr in urls) {
                        try {
                            val url = URL(urlStr)
                            val connection = (url.openConnection() as HttpURLConnection).apply {
                                connectTimeout = 4000
                                readTimeout = 4000
                            }
                            if (connection.responseCode == 200) {
                                val text = connection.inputStream.bufferedReader().use { it.readText() }
                                val json = JSONObject(text)
                                val serverCode = json.optInt("versionCode", 0)
                                val apkUrl = json.optString("apkUrl", "")
                                val versionName = json.optString("versionName", "")
                                val currentCode = context.packageManager.getPackageInfo(context.packageName, 0).versionCode
                                val currentName = BuildConfig.VERSION_NAME

                                if ((serverCode > currentCode || (versionName.isNotBlank() && versionName != currentName && serverCode >= currentCode)) && apkUrl.isNotBlank()) {
                                    foundResult = Triple(apkUrl, versionName, true)
                                    break
                                }
                            }
                        } catch (e: Exception) {
                            Log.e("KAD_DEBUG", "Error checking update from $urlStr", e)
                        }
                    }
                    foundResult
                }
                if (result != null) {
                    availableUpdateUrl = result.first
                    availableUpdateVersion = result.second
                } else if (isManualCheck) {
                    showLatestVersionDialog = true
                }
            } finally {
                isCheckingUpdate = false
            }
        }
    }

    LaunchedEffect(Unit) {
        checkForUpdate(false)
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerShape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp),
                modifier = Modifier.width(310.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Шапка с брендингом
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.app_logo),
                                contentDescription = "Логотип",
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Кадр за кадром",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "Личный кинотрекер",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    // Заголовок секции: НАВИГАЦИЯ
                    Text(
                        text = "НАВИГАЦИЯ",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 2.dp)
                    )

                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Movie, contentDescription = null) },
                        label = { Text("Главная / Популярное") },
                        selected = activeStatus == "discover",
                        onClick = {
                            scope.launch { drawerState.close() }
                            viewModel.setStatus("discover")
                            viewModel.setType("all")
                        }
                    )

                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.CheckCircle, contentDescription = null) },
                        label = { Text("Просмотрено") },
                        badge = {
                            if (watchedCount > 0) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (activeStatus == "watched") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = watchedCount.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (activeStatus == "watched") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        },
                        selected = activeStatus == "watched",
                        onClick = {
                            scope.launch { drawerState.close() }
                            viewModel.setStatus("watched")
                            viewModel.setType("all")
                        }
                    )

                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Bookmark, contentDescription = null) },
                        label = { Text("Буду смотреть") },
                        badge = {
                            if (wantCount > 0) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (activeStatus == "want") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = wantCount.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (activeStatus == "want") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        },
                        selected = activeStatus == "want",
                        onClick = {
                            scope.launch { drawerState.close() }
                            viewModel.setStatus("want")
                            viewModel.setType("all")
                        }
                    )

                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Delete, contentDescription = null) },
                        label = { Text("Корзина") },
                        badge = {
                            if (trashCount > 0) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.errorContainer
                                ) {
                                    Text(
                                        text = trashCount.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        },
                        selected = activeStatus == "trash",
                        onClick = {
                            scope.launch { drawerState.close() }
                            viewModel.setStatus("trash")
                            viewModel.setType("all")
                        }
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    // Заголовок секции: ИНСТРУМЕНТЫ
                    Text(
                        text = "ИНСТРУМЕНТЫ & НАСТРОЙКИ",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.padding(start = 12.dp, bottom = 2.dp)
                    )

                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Equalizer, contentDescription = null) },
                        label = { Text("Статистика") },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            showStatsSheet = true
                        }
                    )

                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                        label = { Text("Настройки") },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            showSettingsSheet = true
                        }
                    )

                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                        label = { Text("Проверить обновления") },
                        selected = false,
                        onClick = {
                            scope.launch {
                                drawerState.close()
                                checkForUpdate()
                            }
                        }
                    )

                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Info, contentDescription = null) },
                        label = { Text("О приложении") },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            showAboutDialog = true
                        }
                    )

                    Spacer(modifier = Modifier.weight(1f))

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(top = 12.dp)
                    ) {
                        Text(
                            text = "Версия ${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    ) {
        Scaffold(
            topBar = {
                MainTopBar(
                    isSelectionMode = isSelectionMode,
                    selectedCount = selectedMovieIds.size,
                    activeStatus = activeStatus,
                    themeMode = themeMode,
                    onOpenDrawer = { scope.launch { drawerState.open() } },
                    onCancelSelection = {
                        isSelectionMode = false
                        selectedMovieIds = emptySet()
                    },
                    onRestoreSelected = {
                        selectedMovieIds.forEach { id -> viewModel.restoreFromTrash(id) }
                        isSelectionMode = false
                        selectedMovieIds = emptySet()
                    },
                    onDeleteSelected = { showDeleteConfirmDialog = true },
                    onMoveSelectedToTrash = {
                        selectedMovieIds.forEach { id -> viewModel.moveToTrash(id) }
                        isSelectionMode = false
                        selectedMovieIds = emptySet()
                    },
                    onOpenRandomizer = { showRandomizerDialog = true },
                    onRefresh = {
                        scope.launch {
                            gridState.scrollToItem(0)
                            viewModel.loadDiscoverItems(activeType)
                        }
                    },
                    onThemeModeChange = onThemeModeChange
                )
            }
        ) { paddingValues ->
            val pullToRefreshState = rememberPullToRefreshState()

            if (pullToRefreshState.isRefreshing) {
                LaunchedEffect(true) {
                    if (activeStatus == "discover") {
                        viewModel.loadDiscoverItems(activeType)
                        gridState.scrollToItem(0)
                    }
                    pullToRefreshState.endRefresh()
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .nestedScroll(pullToRefreshState.nestedScrollConnection)
            ) {
                val searchPlaceholderText = when (activeType) {
                    "movie" -> "Поиск фильмов..."
                    "series" -> "Поиск сериалов..."
                    else -> "Поиск фильмов и сериалов..."
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { viewModel.setSearchQuery(it) },
                        placeholder = {
                            AnimatedContent(
                                targetState = searchPlaceholderText,
                                transitionSpec = {
                                    (fadeIn(animationSpec = tween(200)) + slideInVertically { height -> height / 2 })
                                        .togetherWith(fadeOut(animationSpec = tween(150)) + slideOutVertically { height -> -height / 2 })
                                },
                                label = "searchPlaceholderTransition"
                            ) { placeholder ->
                                Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (searchQuery.isNotBlank()) {
                                    IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Очистить")
                                    }
                                }
                                IconButton(onClick = { showVoiceSearchDialog = true }) {
                                    Icon(Icons.Default.Mic, contentDescription = "Голосовой ввод", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        },
                        shape = CircleShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                            unfocusedBorderColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        singleLine = true
                    )

                    // Панель чипсов и фильтрации
                    FilterChipsRow(
                        activeType = activeType,
                        selectedSort = selectedSort,
                        onTypeChange = { type -> viewModel.setType(type) },
                        onSortChange = { sort -> selectedSort = sort }
                    )

                    if (activeStatus == "trash" && movies.isNotEmpty()) {
                        Button(
                            onClick = { showEmptyTrashConfirmDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Очистить корзину")
                        }
                    }

                    if (activeStatus == "discover") {
                        if (isDiscoverLoading && filteredDiscoverMovies.isEmpty()) {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                state = gridState,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(bottom = 80.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(8) {
                                    DiscoverSkeletonCardItem()
                                }
                            }
                        } else if (filteredDiscoverMovies.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (searchQuery.isNotBlank()) "Ничего не найдено по запросу «$searchQuery»" else "Список пуст",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                state = gridState,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(bottom = 80.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                itemsIndexed(filteredDiscoverMovies, key = { _, candidate -> "${candidate.type}_${candidate.id}" }) { index, candidate ->
                                    val isInWatched = watchedMovies.any { it.title.equals(candidate.title, ignoreCase = true) }
                                    val isInWant = wantMovies.any { it.title.equals(candidate.title, ignoreCase = true) }

                                    StaggeredCardEntrance(index = index) {
                                        DiscoverCardItem(
                                            candidate = candidate,
                                            activeTypeFilter = activeType,
                                            isInWatched = isInWatched,
                                            isInWant = isInWant,
                                            onClick = {
                                                scope.launch {
                                                    var entity = MovieEntity(
                                                        id = candidate.id,
                                                        title = candidate.title,
                                                        type = candidate.type,
                                                        status = if (isInWatched) "watched" else if (isInWant) "want" else "want",
                                                        rating = candidate.rating,
                                                        comment = candidate.description,
                                                        image = candidate.poster,
                                                        year = candidate.year,
                                                        genre = candidate.genre,
                                                        dateAdded = "",
                                                        isTrash = false,
                                                        country = candidate.country,
                                                        seasonsInfo = candidate.seasonsInfo,
                                                        durationInfo = candidate.durationInfo,
                                                        ageRating = candidate.ageRating
                                                    )

                                                    if (entity.country.isBlank() || entity.durationInfo.isBlank() || entity.ageRating.isBlank() || (entity.type == "series" && entity.seasonsInfo.isBlank())) {
                                                        try {
                                                            val details = viewModel.fetchCandidateDetails(entity.id, entity.type)
                                                            if (details != null) {
                                                                entity = entity.copy(
                                                                    country = details.country.ifBlank { entity.country },
                                                                    seasonsInfo = details.seasonsInfo.ifBlank { entity.seasonsInfo },
                                                                    durationInfo = details.durationInfo.ifBlank { entity.durationInfo },
                                                                    ageRating = details.ageRating.ifBlank { entity.ageRating },
                                                                    comment = details.description.ifBlank { entity.comment }
                                                                )
                                                            }
                                                        } catch (e: Exception) {
                                                            Log.e("KAD_DEBUG", "Error pre-fetching candidate details", e)
                                                        }
                                                    }
                                                    selectedMovieForDetails = entity
                                                }
                                            },
                                            onAddToWatched = {
                                                viewModel.addCandidateToCollection(candidate, "watched")
                                                android.widget.Toast.makeText(context, "Добавлено в «Просмотрено»: ${candidate.title}", android.widget.Toast.LENGTH_SHORT).show()
                                            },
                                            onAddToWant = {
                                                viewModel.addCandidateToCollection(candidate, "want")
                                                android.widget.Toast.makeText(context, "Добавлено в «Буду смотреть»: ${candidate.title}", android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        if (isDiscoverLoadingMore) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
                        }
                    } else if (movies.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (searchQuery.isNotBlank()) "Ничего не найдено по запросу «$searchQuery»" else "Список пуст",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            state = gridState,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(bottom = 80.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            itemsIndexed(movies, key = { _, movie -> movie.id }) { index, movie ->
                                StaggeredCardEntrance(index = index) {
                                    MovieCardItem(
                                        movie = movie,
                                        activeTypeFilter = activeType,
                                        isSelected = selectedMovieIds.contains(movie.id),
                                        isSelectionMode = isSelectionMode,
                                        onMovieClick = {
                                            if (isSelectionMode) {
                                                selectedMovieIds = if (selectedMovieIds.contains(movie.id)) {
                                                    selectedMovieIds - movie.id
                                                } else {
                                                    selectedMovieIds + movie.id
                                                }
                                                if (selectedMovieIds.isEmpty()) isSelectionMode = false
                                            } else {
                                                scope.launch {
                                                    var fullMovie = movie
                                                    if (fullMovie.country.isBlank() || (fullMovie.type == "series" && fullMovie.seasonsInfo.isBlank())) {
                                                        try {
                                                            val details = viewModel.fetchCandidateDetails(fullMovie.id, fullMovie.type)
                                                            if (details != null) {
                                                                fullMovie = fullMovie.copy(
                                                                    country = details.country.ifBlank { fullMovie.country },
                                                                    seasonsInfo = details.seasonsInfo.ifBlank { fullMovie.seasonsInfo },
                                                                    comment = details.description.ifBlank { fullMovie.comment }
                                                                )
                                                                viewModel.addOrUpdateMovie(fullMovie)
                                                            }
                                                        } catch (e: Exception) {
                                                            Log.e("KAD_DEBUG", "Error pre-fetching details for movie ${fullMovie.id}", e)
                                                        }
                                                    }
                                                    selectedMovieForDetails = fullMovie
                                                }
                                            }
                                        },
                                        onMovieLongClick = {
                                            if (!isSelectionMode) {
                                                isSelectionMode = true
                                                selectedMovieIds = setOf(movie.id)
                                            }
                                        },
                                        onToggleStatus = {
                                            val targetStatus = if (movie.status == "watched") "want" else "watched"
                                            viewModel.addOrUpdateMovie(
                                                movie.copy(
                                                    status = targetStatus,
                                                    dateAdded = System.currentTimeMillis().toString()
                                                )
                                            )
                                            val msg = if (targetStatus == "watched") "Перемещено в «Просмотрено»: ${movie.title}" else "Перемещено в «Буду смотреть»: ${movie.title}"
                                            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                                        },
                                        onMoveToTrash = { viewModel.moveToTrash(movie.id) },
                                        onRestore = { viewModel.restoreFromTrash(movie.id) },
                                        onPermanentDelete = { viewModel.permanentDeleteMovie(movie.id) }
                                    )
                                }
                            }
                        }
                    }
                }

                if (activeStatus == "discover") {
                    PullToRefreshContainer(
                        state = pullToRefreshState,
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                }
            }
        }
    }

    if (showStatsSheet) {
        StatsBottomSheet(
            watchedCount = watchedCount,
            wantCount = wantCount,
            trashCount = trashCount,
            averageRating = averageRating,
            topGenres = topGenres,
            ratingBrackets = ratingBrackets,
            onDismiss = { showStatsSheet = false }
        )
    }

    if (showSettingsSheet) {
        SettingsBottomSheet(
            themeMode = themeMode,
            dynamicColorEnabled = dynamicColorEnabled,
            onThemeModeChange = onThemeModeChange,
            onDynamicColorChange = onDynamicColorChange,
            onExportBackup = {
                scope.launch {
                    val json = viewModel.exportBackupJson()
                    showExportSuccessDialog = json
                }
            },
            onImportBackup = {
                filePickerLauncher.launch("application/json")
            },
            onDismiss = { showSettingsSheet = false }
        )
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
            movies = allMovies.filter { it.status == "want" && !it.isTrash },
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
        val isDiscover = activeStatus == "discover"
        val isInWatched = watchedMovies.any { it.title.equals(movie.title, ignoreCase = true) }
        val isInWant = wantMovies.any { it.title.equals(movie.title, ignoreCase = true) }

        MovieDetailsDialog(
            movie = movie,
            isDiscoverMode = isDiscover,
            isInWatched = isInWatched,
            isInWant = isInWant,
            onDismiss = { selectedMovieForDetails = null },
            onEdit = {
                editingMovie = movie
                selectedMovieForDetails = null
            },
            onMoveToTrash = {
                viewModel.moveToTrash(movie.id)
                selectedMovieForDetails = null
            },
            onAddToWatched = {
                val candidate = CinemetaCandidate(
                    id = movie.id,
                    title = movie.title,
                    type = movie.type,
                    year = movie.year,
                    poster = movie.image,
                    genre = movie.genre,
                    rating = movie.rating,
                    description = movie.comment,
                    country = movie.country,
                    seasonsInfo = movie.seasonsInfo
                )
                viewModel.addCandidateToCollection(candidate, "watched")
                android.widget.Toast.makeText(context, "Добавлено в «Просмотрено»: ${movie.title}", android.widget.Toast.LENGTH_SHORT).show()
                selectedMovieForDetails = null
            },
            onAddToWant = {
                val candidate = CinemetaCandidate(
                    id = movie.id,
                    title = movie.title,
                    type = movie.type,
                    year = movie.year,
                    poster = movie.image,
                    genre = movie.genre,
                    rating = movie.rating,
                    description = movie.comment,
                    country = movie.country,
                    seasonsInfo = movie.seasonsInfo
                )
                viewModel.addCandidateToCollection(candidate, "want")
                android.widget.Toast.makeText(context, "Добавлено в «Буду смотреть»: ${movie.title}", android.widget.Toast.LENGTH_SHORT).show()
                selectedMovieForDetails = null
            }
        )
    }

    showExportSuccessDialog?.let { jsonString ->
        AlertDialog(
            onDismissRequest = { showExportSuccessDialog = null },
            title = { Text("Резервная копия создана") },
            text = { Text("Выберите способ сохранения бэкапа в формате .json:") },
            confirmButton = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            val fileName = "kad_backup_${System.currentTimeMillis()}.json"
                            exportFileLauncher.launch(fileName)
                        },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Сохранить", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                    }

                    OutlinedButton(
                        onClick = {
                            try {
                                val file = File(context.cacheDir, "kad_backup.json")
                                file.writeText(jsonString)
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/json"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Поделиться файлом бэкапа"))
                            } catch (e: Exception) {
                                android.widget.Toast.makeText(context, "Ошибка отправки файла", android.widget.Toast.LENGTH_SHORT).show()
                            }
                            showExportSuccessDialog = null
                        },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Поделиться", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                    }

                    TextButton(
                        onClick = { showExportSuccessDialog = null },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Отмена", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                    }
                }
            },
            dismissButton = null
        )
    }

    showImportConfirmDialog?.let { jsonString ->
        AlertDialog(
            onDismissRequest = { showImportConfirmDialog = null },
            title = { Text("Восстановление из бэкапа") },
            text = { Text("Импортировать найденную коллекцию в вашу базу данных Room?") },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            val success = viewModel.importBackupJson(jsonString)
                            showImportConfirmDialog = null
                            val msg = if (success) "Коллекция успешно импортирована!" else "Неверный формат бэкапа"
                            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Text("Импортировать")
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportConfirmDialog = null }) {
                    Text("Отмена")
                }
            }
        )
    }

    if (showEmptyTrashConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showEmptyTrashConfirmDialog = false },
            title = { Text("Очистить корзину") },
            text = { Text("Вы действительно хотите безвозвратно удалить все элементы из корзины?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.emptyTrash()
                        showEmptyTrashConfirmDialog = false
                        android.widget.Toast.makeText(context, "Корзина очищена", android.widget.Toast.LENGTH_SHORT).show()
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

    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = { Text("Удаление выбранных") },
            text = { Text("Безвозвратно удалить выбранные элементы (${selectedMovieIds.size})?") },
            confirmButton = {
                Button(
                    onClick = {
                        selectedMovieIds.forEach { id -> viewModel.permanentDeleteMovie(id) }
                        isSelectionMode = false
                        selectedMovieIds = emptySet()
                        showDeleteConfirmDialog = false
                        android.widget.Toast.makeText(context, "Выбранные элементы удалены", android.widget.Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Удалить")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text("Отмена")
                }
            }
        )
    }

    if (showLatestVersionDialog) {
        AlertDialog(
            onDismissRequest = { showLatestVersionDialog = false },
            title = { Text("Актуальная версия") },
            text = { Text("У вас установлена последняя версия приложения!") },
            confirmButton = {
                Button(onClick = { showLatestVersionDialog = false }) {
                    Text("Отлично")
                }
            }
        )
    }

    availableUpdateUrl?.let { apkUrl ->
        AlertDialog(
            onDismissRequest = { availableUpdateUrl = null },
            title = { Text("Доступно обновление!") },
            text = {
                Text("Вышла новая версия ${availableUpdateVersion.orEmpty()}. Обновить приложение сейчас?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val activity = context as? Activity
                        if (activity != null) {
                            val updateBridge = UpdateBridge(activity)
                            updateBridge.downloadAndInstall(
                                apkUrl = apkUrl,
                                onStart = {
                                    isDownloadingUpdate = true
                                    updateDownloadProgress = 0f
                                    updateDownloadStatusText = "Начало скачивания..."
                                },
                                onProgress = { progressFraction, downloadedMb, totalMb ->
                                    isDownloadingUpdate = true
                                    updateDownloadProgress = progressFraction
                                    updateDownloadStatusText = String.format(java.util.Locale.US, "Скачано %.1f MB из %.1f MB", downloadedMb, totalMb)
                                },
                                onError = { errorMsg ->
                                    isDownloadingUpdate = false
                                    android.widget.Toast.makeText(context, errorMsg, android.widget.Toast.LENGTH_LONG).show()
                                }
                            )
                        }
                        availableUpdateUrl = null
                    }
                ) {
                    Text("Обновить")
                }
            },
            dismissButton = {
                TextButton(onClick = { availableUpdateUrl = null }) {
                    Text("Позже")
                }
            }
        )
    }

    if (isDownloadingUpdate) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Скачивание обновления") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = updateDownloadStatusText.ifBlank { "Загрузка установочного APK файла..." },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (updateDownloadProgress >= 0f) {
                        LinearProgressIndicator(
                            progress = { updateDownloadProgress },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = { }
        )
    }

    if (showVoiceSearchDialog) {
        VoiceInputDialog(
            promptText = "Произнесите название для поиска...",
            onDismiss = { showVoiceSearchDialog = false },
            onResult = { spoken ->
                viewModel.setSearchQuery(spoken)
            }
        )
    }

    if (showAboutDialog) {
        AboutDialog(
            versionName = BuildConfig.VERSION_NAME,
            onDismiss = { showAboutDialog = false }
        )
    }
}

@Composable
private fun StaggeredCardEntrance(
    index: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val delayMs = (index % 10) * 35

    var isVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        isVisible = true
    }

    val offsetY by animateFloatAsState(
        targetValue = if (isVisible) 0f else 36f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "staggerCardOffsetY_$index"
    )

    val alpha by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = tween(
            durationMillis = 260,
            delayMillis = delayMs,
            easing = LinearOutSlowInEasing
        ),
        label = "staggerCardAlpha_$index"
    )

    Box(
        modifier = modifier.graphicsLayer {
            translationY = offsetY
            this.alpha = alpha
        }
    ) {
        content()
    }
}
