package com.example.kadzakadrom

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MovieRepository(application)

    val activeStatus = MutableStateFlow("watched") // "watched" or "want"
    val activeType = MutableStateFlow("all") // "all", "movie", "series"
    val searchQuery = MutableStateFlow("")

    val movies: StateFlow<List<MovieEntity>> = repository.allMoviesFlow

    fun setStatus(status: String) {
        Log.d("KAD_DEBUG", "MainViewModel.setStatus -> '$status'")
        activeStatus.value = status
    }

    fun setType(type: String) {
        Log.d("KAD_DEBUG", "MainViewModel.setType -> '$type'")
        activeType.value = type
    }

    fun setSearchQuery(query: String) {
        Log.d("KAD_DEBUG", "MainViewModel.setSearchQuery -> '$query'")
        searchQuery.value = query
    }

    fun addOrUpdateMovie(movie: MovieEntity) {
        Log.d("KAD_DEBUG", "MainViewModel.addOrUpdateMovie -> title='${movie.title}', status='${movie.status}'")
        viewModelScope.launch {
            repository.saveMovie(movie)
        }
    }

    fun deleteMovie(id: String) {
        Log.d("KAD_DEBUG", "MainViewModel.deleteMovie -> id='$id'")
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
