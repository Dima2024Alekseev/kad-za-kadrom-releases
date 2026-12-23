package com.example.kadzakadrom

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel = viewModel(),
    isOffline: Boolean = false,
    themeMode: String = "system",
    onThemeModeChange: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    val allMovies by viewModel.movies.collectAsState()
    val activeStatus by viewModel.activeStatus.collectAsState()
    val activeType by viewModel.activeType.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()

    val movies = remember(allMovies, activeStatus, activeType, searchQuery) {
        val result = allMovies.filter { movie ->
            val matchStatus = movie.status == activeStatus
            val matchType = activeType == "all" || movie.type == activeType
            val matchQuery = searchQuery.isBlank() ||
                    movie.title.contains(searchQuery, ignoreCase = true) ||
                    movie.genre.contains(searchQuery, ignoreCase = true)
            matchStatus && matchType && matchQuery
        }
        android.util.Log.d("KAD_DEBUG", "Filter result: totalAll=${allMovies.size}, filtered=${result.size}, activeStatus='$activeStatus', activeType='$activeType', query='$searchQuery'")
        result
    }

    var showAddDialog by remember { mutableStateOf(false) }
    var editingMovie by remember { mutableStateOf<MovieEntity?>(null) }
    var selectedMovieForDetails by remember { mutableStateOf<MovieEntity?>(null) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateDialogInfo by remember { mutableStateOf<org.json.JSONObject?>(null) }
    var upToDateDialog by remember { mutableStateOf(false) }

    val prefs = remember { context.getSharedPreferences("kad_za_kadrom", Context.MODE_PRIVATE) }
    var biometricEnabled by remember { mutableStateOf(prefs.getString("biometric_enabled", "false") == "true") }
    var pushEnabled by remember { mutableStateOf(prefs.getString("push_enabled", "true") == "true") }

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
                drawerContainerColor = MaterialTheme.colorScheme.surface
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
                        Text("твоя личная киноистория", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

                NavigationDrawerItem(
                    label = { Text("Просмотренное") },
                    selected = activeStatus == "watched",
                    onClick = { viewModel.setStatus("watched"); scope.launch { drawerState.close() } },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
                NavigationDrawerItem(
                    label = { Text("Хочу посмотреть") },
                    selected = activeStatus == "want",
                    onClick = { viewModel.setStatus("want"); scope.launch { drawerState.close() } },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))
                Text("Настройки", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 20.dp))
                Spacer(modifier = Modifier.height(8.dp))

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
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
                                label = { Text("📱 Авто", fontSize = 12.sp) },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = themeMode == "light",
                                onClick = { onThemeModeChange("light") },
                                label = { Text("☀️ Светлая", fontSize = 12.sp) },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = themeMode == "dark",
                                onClick = { onThemeModeChange("dark") },
                                label = { Text("🌙 Тёмная", fontSize = 12.sp) },
                                modifier = Modifier.weight(1f)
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
                                val json = withContext(Dispatchers.IO) {
                                    val url = URL("https://raw.githubusercontent.com/Dima2024Alekseev/kad-za-kadrom-releases/main/version.json")
                                    val connection = (url.openConnection() as java.net.HttpURLConnection).apply {
                                        connectTimeout = 5000
                                        readTimeout = 5000
                                        setRequestProperty("User-Agent", "KadZaKadrom/2.5")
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
                                if (serverCode > currentCode) {
                                    updateDialogInfo = json
                                } else {
                                    upToDateDialog = true
                                }
                            } catch (e: Exception) {
                                android.util.Log.e("KAD_DEBUG", "Update check error", e)
                                android.widget.Toast.makeText(context, "Не удалось проверить обновления: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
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
                    }
                    Text(if (isCheckingUpdate) "Проверка..." else "🔄 Проверить обновления")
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
            }
        }
    ) {
        Scaffold(
            topBar = {
                Column {
                    if (isOffline) {
                        Surface(
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Нет подключения к интернету",
                                color = MaterialTheme.colorScheme.onError,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(8.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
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
                                    if (activeStatus == "watched") "Просмотренное" else "Хочу посмотреть",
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
            },
            floatingActionButton = {
                LargeFloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Добавить", modifier = Modifier.size(28.dp))
                }
            }
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.setSearchQuery(it) },
                    placeholder = { Text("Поиск фильмов и сериалов...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = activeType == "all",
                        onClick = { viewModel.setType("all") },
                        label = { Text("🍿 Все") },
                        shape = RoundedCornerShape(20.dp)
                    )
                    FilterChip(
                        selected = activeType == "movie",
                        onClick = { viewModel.setType("movie") },
                        label = { Text("🎬 Фильмы") },
                        shape = RoundedCornerShape(20.dp)
                    )
                    FilterChip(
                        selected = activeType == "series",
                        onClick = { viewModel.setType("series") },
                        label = { Text("📺 Сериалы") },
                        shape = RoundedCornerShape(20.dp)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))

                if (movies.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("🎬", fontSize = 48.sp)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Коллекция пуста", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("Нажмите +, чтобы добавить первый фильм", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(movies, key = { it.id }) { movie ->
                            MovieCardItem(
                                movie = movie,
                                onClick = { selectedMovieForDetails = movie },
                                onStatusChange = {},
                                onDelete = { viewModel.deleteMovie(movie.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddEditMovieDialog(
            onDismiss = { showAddDialog = false },
            onSave = { movie ->
                viewModel.addOrUpdateMovie(movie)
                viewModel.setStatus(movie.status)
                viewModel.setType("all")
                viewModel.setSearchQuery("")
                android.widget.Toast.makeText(context, "Сохранено: ${movie.title}", android.widget.Toast.LENGTH_SHORT).show()
            }
        )
    }

    editingMovie?.let { movie ->
        AddEditMovieDialog(
            initialMovie = movie,
            onDismiss = { editingMovie = null },
            onSave = { updated ->
                viewModel.addOrUpdateMovie(updated)
                viewModel.setStatus(updated.status)
                viewModel.setType("all")
                viewModel.setSearchQuery("")
                android.widget.Toast.makeText(context, "Обновлено: ${updated.title}", android.widget.Toast.LENGTH_SHORT).show()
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
                viewModel.deleteMovie(movie.id)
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
                    updateDialogInfo = null
                    val updateBridge = UpdateBridge(context as Activity, android.webkit.WebView(context))
                    updateBridge.downloadAndInstall(apkUrl)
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
