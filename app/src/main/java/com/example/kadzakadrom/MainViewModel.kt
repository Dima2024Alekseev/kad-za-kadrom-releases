package com.example.kadzakadrom

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MovieRepository(application)

    val activeStatus = MutableStateFlow("watched") // "watched" or "want"
    val activeType = MutableStateFlow("all") // "all", "movie", "series"
    val searchQuery = MutableStateFlow("")

    val movies: StateFlow<List<MovieEntity>> = repository.allMoviesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredMovies: StateFlow<List<MovieEntity>> = combine(
        movies,
        activeStatus,
        activeType,
        searchQuery
    ) { allMovies, status, type, query ->
        allMovies.filter { movie ->
            val matchStatus = movie.status == status
            val matchType = type == "all" || movie.type == type
            val matchQuery = query.isBlank() || movie.title.contains(query, ignoreCase = true) || movie.genre.contains(query, ignoreCase = true)
            matchStatus && matchType && matchQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setStatus(status: String) {
        activeStatus.value = status
    }

    fun setType(type: String) {
        activeType.value = type
    }

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun addOrUpdateMovie(movie: MovieEntity) {
        viewModelScope.launch {
            repository.saveMovie(movie)
        }
    }

    fun deleteMovie(id: String) {
        viewModelScope.launch {
            repository.deleteMovie(id)
        }
    }

    suspend fun exportBackupJson(): String {
        return repository.exportToJson()
    }

    suspend fun importBackupJson(json: String): Boolean {
        return repository.importFromJson(json)
    }
}
