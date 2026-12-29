package com.example.kadzakadrom.ui.main

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.kadzakadrom.data.local.MovieEntity
import com.example.kadzakadrom.data.local.MovieRepository
import com.example.kadzakadrom.data.remote.MovieSearchRepository
import com.example.kadzakadrom.ui.dialogs.CinemetaCandidate
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.UUID

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MovieRepository(application)
    private val searchRepository = MovieSearchRepository(application)

    val activeStatus = MutableStateFlow("discover") // "discover", "watched", "want", "trash"
    val activeType = MutableStateFlow("all") // "all", "movie", "series"
    val searchQuery = MutableStateFlow("")

    val movies: StateFlow<List<MovieEntity>> = repository.allMoviesFlow
    val discoverMovies = MutableStateFlow<List<CinemetaCandidate>>(emptyList())
    val isDiscoverLoading = MutableStateFlow(false)
    val isDiscoverLoadingMore = MutableStateFlow(false)

    private var currentDiscoverPage = 1

    init {
        loadDiscoverItems("all")
    }

    fun loadDiscoverItems(type: String = activeType.value) {
        viewModelScope.launch {
            isDiscoverLoading.value = true
            discoverMovies.value = emptyList()
            try {
                // Выбираем случайные страницы TMDB (1..5) для разного порядка при каждом открытии
                val page1 = (1..5).random()
                var page2 = (1..5).random()
                if (page2 == page1) page2 = if (page1 < 5) page1 + 1 else 1

                val deferred1 = async { searchRepository.fetchPopularDiscoverPage(type, page1) }
                val deferred2 = async { searchRepository.fetchPopularDiscoverPage(type, page2) }

                val list1 = deferred1.await()
                val list2 = deferred2.await()

                val combined = (list1 + list2)
                    .distinctBy { "${it.type}_${it.id}" }
                    .shuffled()

                discoverMovies.value = combined
                currentDiscoverPage = maxOf(page1, page2)
            } catch (e: Exception) {
                Log.e("KAD_DEBUG", "Error loading discover items", e)
            } finally {
                isDiscoverLoading.value = false
            }
        }
    }

    fun loadNextDiscoverPage() {
        if (isDiscoverLoading.value || isDiscoverLoadingMore.value) return
        val nextPage = currentDiscoverPage + 1
        viewModelScope.launch {
            isDiscoverLoadingMore.value = true
            try {
                val newItems = searchRepository.fetchPopularDiscoverPage(activeType.value, nextPage)
                if (newItems.isNotEmpty()) {
                    val currentList = discoverMovies.value.toMutableList()
                    newItems.forEach { item ->
                        if (currentList.none { it.id == item.id && it.type == item.type }) {
                            currentList.add(item)
                        }
                    }
                    discoverMovies.value = currentList
                    currentDiscoverPage = nextPage
                }
            } catch (e: Exception) {
                Log.e("KAD_DEBUG", "Error loading next discover page $nextPage", e)
            } finally {
                isDiscoverLoadingMore.value = false
            }
        }
    }

    fun addCandidateToCollection(candidate: CinemetaCandidate, targetStatus: String) {
        viewModelScope.launch {
            val safeStatus = if (targetStatus == "watched" && com.example.kadzakadrom.utils.isUpcomingRelease(candidate.year)) {
                "want"
            } else {
                targetStatus
            }
            val cachedDetails = searchRepository.getCachedDetails(candidate.id)
            val entity = MovieEntity(
                id = candidate.id.ifBlank { UUID.randomUUID().toString() },
                title = candidate.title,
                type = candidate.type,
                status = safeStatus,
                rating = candidate.rating,
                comment = candidate.description.ifBlank { cachedDetails?.description.orEmpty() },
                image = candidate.poster,
                year = candidate.year,
                genre = candidate.genre,
                dateAdded = System.currentTimeMillis().toString(),
                isTrash = false,
                country = candidate.country.ifBlank { cachedDetails?.country.orEmpty() },
                seasonsInfo = candidate.seasonsInfo.ifBlank { cachedDetails?.seasonsInfo.orEmpty() },
                durationInfo = candidate.durationInfo.ifBlank { cachedDetails?.durationInfo.orEmpty() },
                ageRating = candidate.ageRating.ifBlank { cachedDetails?.ageRating.orEmpty() }
            )
            repository.saveMovie(entity)
        }
    }

    fun setStatus(status: String) {
        Log.d("KAD_DEBUG", "MainViewModel.setStatus -> '$status'")
        activeStatus.value = status
    }

    private var searchJob: Job? = null

    fun setType(type: String) {
        Log.d("KAD_DEBUG", "MainViewModel.setType -> '$type'")
        activeType.value = type
        if (activeStatus.value == "discover") {
            if (searchQuery.value.trim().length >= 2) {
                performDiscoverSearch(searchQuery.value)
            } else {
                loadDiscoverItems(type)
            }
        }
    }

    fun setSearchQuery(query: String) {
        Log.d("KAD_DEBUG", "MainViewModel.setSearchQuery -> '$query'")
        searchQuery.value = query
        if (activeStatus.value == "discover") {
            performDiscoverSearch(query)
        }
    }

    private fun performDiscoverSearch(query: String) {
        searchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            if (trimmed.isBlank()) {
                loadDiscoverItems(activeType.value)
            }
            return
        }

        searchJob = viewModelScope.launch {
            delay(350)
            isDiscoverLoading.value = true
            try {
                val results = searchRepository.searchMovieOrSeries(trimmed, activeType.value)
                discoverMovies.value = results
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Log.e("KAD_DEBUG", "Error performing discover search for '$trimmed'", e)
            } finally {
                isDiscoverLoading.value = false
            }
        }
    }

    suspend fun fetchCandidateDetails(id: String, type: String): CinemetaCandidate? {
        return searchRepository.fetchMovieDetails(id, type)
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
