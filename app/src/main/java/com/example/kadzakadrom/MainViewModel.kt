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

    fun moveToTrash(id: String) {
        Log.d("KAD_DEBUG", "MainViewModel.moveToTrash -> id='$id'")
        viewModelScope.launch {
            repository.moveToTrash(id)
        }
    }

    fun restoreFromTrash(id: String) {
        Log.d("KAD_DEBUG", "MainViewModel.restoreFromTrash -> id='$id'")
        viewModelScope.launch {
            repository.restoreFromTrash(id)
        }
    }

    fun permanentDeleteMovie(id: String) {
        Log.d("KAD_DEBUG", "MainViewModel.permanentDeleteMovie -> id='$id'")
        viewModelScope.launch {
            repository.permanentDelete(id)
        }
    }

    fun emptyTrash() {
        Log.d("KAD_DEBUG", "MainViewModel.emptyTrash")
        viewModelScope.launch {
            repository.emptyTrash()
        }
    }

    suspend fun exportBackupJson(): String {
        return repository.exportToJson()
    }

    suspend fun importBackupJson(json: String): Boolean {
        return repository.importFromJson(json)
    }
}
