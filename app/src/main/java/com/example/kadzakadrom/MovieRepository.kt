package com.example.kadzakadrom

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class MovieRepository(context: Context) {
    private val file = File(context.filesDir, "movies.json")
    private val prefs = context.getSharedPreferences("kad_za_kadrom", Context.MODE_PRIVATE)

    private val jsonInstance = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    private val _moviesFlow = MutableStateFlow<List<MovieEntity>>(emptyList())
    val allMoviesFlow: StateFlow<List<MovieEntity>> = _moviesFlow.asStateFlow()

    init {
        loadFromFile()
    }

    private fun loadFromFile() {
        try {
            if (file.exists()) {
                val text = file.readText(Charsets.UTF_8)
                if (text.isNotBlank()) {
                    val list = jsonInstance.decodeFromString<List<MovieEntity>>(text)
                    Log.d("KAD_DEBUG", "loadFromFile success! Loaded ${list.size} movies from ${file.absolutePath}")
                    _moviesFlow.value = ArrayList(list)
                    return
                }
            }

            val legacyItemsJson = prefs.getString("items", "")
            if (!legacyItemsJson.isNullOrBlank()) {
                val legacyList = jsonInstance.decodeFromString<List<MovieEntity>>(legacyItemsJson)
                if (legacyList.isNotEmpty()) {
                    Log.d("KAD_DEBUG", "Migrating ${legacyList.size} legacy items from SharedPreferences")
                    saveToFile(legacyList)
                }
            }
        } catch (e: Exception) {
            Log.e("KAD_DEBUG", "loadFromFile ERROR", e)
        }
    }

    private fun saveToFile(list: List<MovieEntity>) {
        try {
            val newList = ArrayList(list)
            val text = jsonInstance.encodeToString(newList)
            file.writeText(text, Charsets.UTF_8)
            Log.d("KAD_DEBUG", "saveToFile SUCCESS! Total count=${newList.size}, bytes=${file.length()}")
            _moviesFlow.value = newList
        } catch (e: Exception) {
            Log.e("KAD_DEBUG", "saveToFile ERROR!", e)
        }
    }

    fun getAllMovies(): List<MovieEntity> = _moviesFlow.value

    suspend fun saveMovie(movie: MovieEntity) {
        Log.d("KAD_DEBUG", "MovieRepository.saveMovie: title='${movie.title}', id='${movie.id}', status='${movie.status}'")
        val current = _moviesFlow.value.toMutableList()
        val index = current.indexOfFirst { it.id == movie.id }
        if (index != -1) {
            current[index] = movie
        } else {
            current.add(0, movie)
        }
        saveToFile(current)
    }

    suspend fun moveToTrash(id: String) {
        Log.d("KAD_DEBUG", "MovieRepository.moveToTrash id='$id'")
        val current = _moviesFlow.value.toMutableList()
        val index = current.indexOfFirst { it.id == id }
        if (index != -1) {
            current[index] = current[index].copy(isTrash = true)
            saveToFile(current)
        }
    }

    suspend fun restoreFromTrash(id: String) {
        Log.d("KAD_DEBUG", "MovieRepository.restoreFromTrash id='$id'")
        val current = _moviesFlow.value.toMutableList()
        val index = current.indexOfFirst { it.id == id }
        if (index != -1) {
            current[index] = current[index].copy(isTrash = false)
            saveToFile(current)
        }
    }

    suspend fun permanentDelete(id: String) {
        Log.d("KAD_DEBUG", "MovieRepository.permanentDelete id='$id'")
        val current = _moviesFlow.value.filter { it.id != id }
        saveToFile(current)
    }

    suspend fun emptyTrash() {
        Log.d("KAD_DEBUG", "MovieRepository.emptyTrash")
        val current = _moviesFlow.value.filter { !it.isTrash }
        saveToFile(current)
    }

    suspend fun exportToJson(): String {
        return if (file.exists()) file.readText(Charsets.UTF_8) else jsonInstance.encodeToString(_moviesFlow.value)
    }

    suspend fun importFromJson(jsonString: String): Boolean {
        return try {
            val list = jsonInstance.decodeFromString<List<MovieEntity>>(jsonString)
            Log.d("KAD_DEBUG", "importFromJson success! Imported ${list.size} items")
            saveToFile(list)
            true
        } catch (e: Exception) {
            Log.e("KAD_DEBUG", "importFromJson ERROR", e)
            false
        }
    }
}
