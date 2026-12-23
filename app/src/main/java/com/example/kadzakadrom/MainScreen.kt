package com.example.kadzakadrom

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import java.io.File
import java.net.URL
import android.app.Activity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel = viewModel(),
    isOffline: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    val movies by viewModel.filteredMovies.collectAsState()
    val activeStatus by viewModel.activeStatus.collectAsState()
    val activeType by viewModel.activeType.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()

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
            ModalDrawerSheet {
                Spacer(modifier = Modifier.height(16.dp))
                Text("Кадр за кадром", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 16.dp))
                Text("твоя личная киноистория", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp))
                Divider(modifier = Modifier.padding(vertical = 12.dp))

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

                Divider(modifier = Modifier.padding(vertical = 12.dp))
                Text("Настройки", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 16.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Биометрия при входе")
                    Switch(
                        checked = biometricEnabled,
                        onCheckedChange = { checked ->
                            biometricEnabled = checked
                            prefs.edit().putString("biometric_enabled", if (checked) "true" else "false").apply()
                        }
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Push-уведомления")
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

                Button(
                    onClick = {
                        scope.launch {
                            isCheckingUpdate = true
                            try {
                                val url = URL("https://raw.githubusercontent.com/Dima2024Alekseev/kad-za-kadrom-releases/main/version.json")
                                val connection = (url.openConnection() as java.net.HttpURLConnection).apply {
                                    connectTimeout = 5000
                                    readTimeout = 5000
                                }
                                val text = connection.inputStream.bufferedReader().use { it.readText() }
                                connection.disconnect()
                                val json = org.json.JSONObject(text)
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
                                e.printStackTrace()
                                android.widget.Toast.makeText(context, "Не удалось проверить обновления", android.widget.Toast.LENGTH_SHORT).show()
                            } finally {
                                isCheckingUpdate = false
                            }
                        }
                    },
                    enabled = !isCheckingUpdate,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    if (isCheckingUpdate) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary)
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
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                    TopAppBar(
                        title = { Text(if (activeStatus == "watched") "Просмотренное" else "Хочу посмотреть") },
                        navigationIcon = {
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                Icon(Icons.Default.Menu, contentDescription = "Меню")
                            }
                        }
                    )
                }
            },
            floatingActionButton = {
                FloatingActionButton(onClick = { showAddDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Добавить")
                }
            }
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(16.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.setSearchQuery(it) },
                    placeholder = { Text("Поиск...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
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
                        label = { Text("Все") }
                    )
                    FilterChip(
                        selected = activeType == "movie",
                        onClick = { viewModel.setType("movie") },
                        label = { Text("Фильмы") }
                    )
                    FilterChip(
                        selected = activeType == "series",
                        onClick = { viewModel.setType("series") },
                        label = { Text("Сериалы") }
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))

                if (movies.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Коллекция пуста", style = MaterialTheme.typography.bodyLarge)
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
            onSave = { viewModel.addOrUpdateMovie(it) }
        )
    }

    editingMovie?.let { movie ->
        AddEditMovieDialog(
            initialMovie = movie,
            onDismiss = { editingMovie = null },
            onSave = { viewModel.addOrUpdateMovie(it) }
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
