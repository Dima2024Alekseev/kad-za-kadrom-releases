package com.example.kadzakadrom

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class MovieRepository(context: Context) {
    private val file = File(context.filesDir, "movies.json")
    private val _moviesFlow = MutableStateFlow<List<MovieEntity>>(emptyList())
    val allMoviesFlow: Flow<List<MovieEntity>> = _moviesFlow.asStateFlow()

    init {
        loadFromFile()
    }

    private fun loadFromFile() {
        try {
            if (file.exists()) {
                val text = file.readText(Charsets.UTF_8)
                val list = Json.decodeFromString<List<MovieEntity>>(text)
                _moviesFlow.value = list
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun saveToFile(list: List<MovieEntity>) {
        try {
            val text = Json.encodeToString(list)
            file.writeText(text, Charsets.UTF_8)
            _moviesFlow.value = list
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun getAllMovies(): List<MovieEntity> = _moviesFlow.value

    suspend fun saveMovie(movie: MovieEntity) {
        val current = _moviesFlow.value.toMutableList()
        val index = current.indexOfFirst { it.id == movie.id }
        if (index != -1) {
            current[index] = movie
        } else {
            current.add(0, movie)
        }
        saveToFile(current)
    }

    suspend fun deleteMovie(id: String) {
        val current = _moviesFlow.value.filter { it.id != id }
        saveToFile(current)
    }

    suspend fun exportToJson(): String {
        return if (file.exists()) file.readText(Charsets.UTF_8) else "[]"
    }

    suspend fun importFromJson(jsonString: String): Boolean {
        return try {
            val list = Json.decodeFromString<List<MovieEntity>>(jsonString)
            saveToFile(list)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
