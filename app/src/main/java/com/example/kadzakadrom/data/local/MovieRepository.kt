package com.example.kadzakadrom.data.local

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class MovieRepository(context: Context) {

    private val database = AppDatabase.getDatabase(context)
    private val movieDao = database.movieDao()
    private val repositoryScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val legacyFile = File(context.filesDir, "movies.json")
    private val prefs = context.getSharedPreferences("kad_za_kadrom", Context.MODE_PRIVATE)

    private val jsonInstance = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    val allMoviesFlow: StateFlow<List<MovieEntity>> = movieDao.getAllMoviesFlow()
        .stateIn(
            scope = repositoryScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList()
        )

    init {
        migrateLegacyDataIfNeeded()
    }

    private fun migrateLegacyDataIfNeeded() {
        repositoryScope.launch {
            try {
                val currentCount = movieDao.getCount()
                if (currentCount > 0) {
                    Log.d("KAD_DEBUG", "Room Database already initialized with $currentCount items.")
                    return@launch
                }

                // 1. Проверяем legacy файл movies.json
                if (legacyFile.exists()) {
                    val text = legacyFile.readText(Charsets.UTF_8)
                    if (text.isNotBlank()) {
                        val legacyList = jsonInstance.decodeFromString<List<MovieEntity>>(text)
                        if (legacyList.isNotEmpty()) {
                            movieDao.insertAll(legacyList)
                            Log.d("KAD_DEBUG", "Migrated ${legacyList.size} movies from movies.json into Room Database!")
                            return@launch
                        }
                    }
                }

                // 2. Проверяем устаревший SharedPreferences "items"
                val legacyItemsJson = prefs.getString("items", "")
                if (!legacyItemsJson.isNullOrBlank()) {
                    val legacyList = jsonInstance.decodeFromString<List<MovieEntity>>(legacyItemsJson)
                    if (legacyList.isNotEmpty()) {
                        movieDao.insertAll(legacyList)
                        Log.d("KAD_DEBUG", "Migrated ${legacyList.size} legacy items from SharedPreferences into Room Database!")
                    }
                }
            } catch (e: Exception) {
                Log.e("KAD_DEBUG", "Error migrating legacy data to Room Database", e)
            }
        }
    }

    fun getAllMovies(): List<MovieEntity> = allMoviesFlow.value

    suspend fun saveMovie(movie: MovieEntity) = withContext(Dispatchers.IO) {
        Log.d("KAD_DEBUG", "MovieRepository.saveMovie Room: title='${movie.title}', id='${movie.id}', status='${movie.status}'")
        movieDao.insertOrUpdate(movie)
    }

    suspend fun moveToTrash(id: String) = withContext(Dispatchers.IO) {
        Log.d("KAD_DEBUG", "MovieRepository.moveToTrash Room id='$id'")
        movieDao.moveToTrash(id)
    }

    suspend fun restoreFromTrash(id: String) = withContext(Dispatchers.IO) {
        Log.d("KAD_DEBUG", "MovieRepository.restoreFromTrash Room id='$id'")
        movieDao.restoreFromTrash(id)
    }

    suspend fun permanentDelete(id: String) = withContext(Dispatchers.IO) {
        Log.d("KAD_DEBUG", "MovieRepository.permanentDelete Room id='$id'")
        movieDao.permanentDelete(id)
    }

    suspend fun emptyTrash() = withContext(Dispatchers.IO) {
        Log.d("KAD_DEBUG", "MovieRepository.emptyTrash Room")
        movieDao.emptyTrash()
    }

    suspend fun exportToJson(): String = withContext(Dispatchers.IO) {
        val movies = movieDao.getAllMoviesSync()
        return@withContext jsonInstance.encodeToString(movies)
    }

    suspend fun importFromJson(jsonString: String): Boolean = withContext(Dispatchers.IO) {
        return@withContext try {
            val list = jsonInstance.decodeFromString<List<MovieEntity>>(jsonString)
            Log.d("KAD_DEBUG", "importFromJson success! Importing ${list.size} items into Room")
            movieDao.insertAll(list)
            true
        } catch (e: Exception) {
            Log.e("KAD_DEBUG", "importFromJson ERROR", e)
            false
        }
    }
}
