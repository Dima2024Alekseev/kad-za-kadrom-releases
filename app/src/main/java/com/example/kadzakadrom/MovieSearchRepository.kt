package com.example.kadzakadrom

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit

class MovieSearchRepository(context: Context) {

    private val api: TmdbApi

    private val genreMap = mapOf(
        28 to "Боевик", 12 to "Приключения", 16 to "Мультфильм", 35 to "Комедия",
        80 to "Криминал", 99 to "Документальный", 18 to "Драма", 10751 to "Семейный",
        14 to "Фэнтези", 36 to "История", 27 to "Ужасы", 10402 to "Музыка",
        9648 to "Детектив", 10749 to "Мелодрама", 878 to "Фантастика", 10770 to "Телефильм",
        53 to "Триллер", 10752 to "Военный", 37 to "Вестерн",
        10759 to "Боевик и Приключения", 10762 to "Детский", 10763 to "Новости",
        10764 to "Реалити-шоу", 10765 to "Фантастика и Фэнтези", 10766 to "Мыльная опера",
        10767 to "Ток-шоу", 10768 to "Война и Политика"
    )

    init {
        val cacheSize = (10 * 1024 * 1024).toLong() // 10 MB HTTP cache
        val cacheDir = File(context.cacheDir, "http_cache_tmdb")
        val cache = Cache(cacheDir, cacheSize)

        val queryInterceptor = Interceptor { chain ->
            val originalRequest = chain.request()
            val newUrl = originalRequest.url.newBuilder()
                .addQueryParameter("api_key", BuildConfig.TMDB_API_KEY)
                .build()
            val requestWithHeaders = originalRequest.newBuilder()
                .url(newUrl)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 10)")
                .header("Accept", "application/json")
                .build()
            chain.proceed(requestWithHeaders)
        }

        val loggingInterceptor = HttpLoggingInterceptor { message ->
            Log.d("KAD_DEBUG_NET", message)
        }.apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }

        val okHttpClient = OkHttpClient.Builder()
            .cache(cache)
            .addInterceptor(queryInterceptor)
            .addInterceptor(loggingInterceptor)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()

        val retrofit = Retrofit.Builder()
            .baseUrl("https://api.themoviedb.org/3/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()

        api = retrofit.create(TmdbApi::class.java)
    }

    private fun buildPosterUrl(posterPath: String?): String {
        if (posterPath.isNullOrBlank()) return ""
        if (posterPath.startsWith("http://") || posterPath.startsWith("https://")) return posterPath
        return "https://image.tmdb.org/t/p/w500$posterPath"
    }

    suspend fun searchMovieOrSeries(query: String, selectedType: String = "movie"): List<CinemetaCandidate> = withContext(Dispatchers.IO) {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isBlank()) return@withContext emptyList()

        Log.d("KAD_DEBUG", "TMDB search query='$trimmedQuery', selectedType='$selectedType'")

        try {
            val response = if (selectedType == "series") {
                api.searchTv(query = trimmedQuery, language = "ru-RU")
            } else {
                api.searchMovies(query = trimmedQuery, language = "ru-RU")
            }
            val items = response.results ?: emptyList()
            val candidates = mutableListOf<CinemetaCandidate>()

            for (item in items) {
                val idStr = item.id.toString()
                if (idStr == "0") continue

                val title = item.displayTitle
                if (title.isBlank()) continue

                val type = if (item.mediaType == "tv" || selectedType == "series") "series" else "movie"
                val year = item.releaseYear
                val poster = buildPosterUrl(item.posterPath)
                val genreNames = item.genreIds?.mapNotNull { genreMap[it] } ?: emptyList()
                val rating = item.voteAverage
                val description = item.overview.orEmpty()

                candidates.add(
                    CinemetaCandidate(
                        id = idStr,
                        title = title,
                        type = type,
                        year = year,
                        poster = poster,
                        genre = genreNames.joinToString(", "),
                        rating = rating,
                        description = description
                    )
                )
            }

            if (candidates.size < 3) {
                try {
                    val multiResponse = api.searchMulti(query = trimmedQuery, language = "ru-RU")
                    val multiItems = multiResponse.results ?: emptyList()
                    for (item in multiItems) {
                        if (item.mediaType != "movie" && item.mediaType != "tv") continue
                        val idStr = item.id.toString()
                        if (candidates.any { it.id == idStr }) continue

                        val title = item.displayTitle
                        if (title.isBlank()) continue

                        val type = if (item.mediaType == "tv") "series" else "movie"
                        val year = item.releaseYear
                        val poster = buildPosterUrl(item.posterPath)
                        val genreNames = item.genreIds?.mapNotNull { genreMap[it] } ?: emptyList()
                        val rating = item.voteAverage
                        val description = item.overview.orEmpty()

                        candidates.add(
                            CinemetaCandidate(
                                id = idStr,
                                title = title,
                                type = type,
                                year = year,
                                poster = poster,
                                genre = genreNames.joinToString(", "),
                                rating = rating,
                                description = description
                            )
                        )
                    }
                } catch (e: Exception) {
                    Log.e("KAD_DEBUG", "TMDB multiSearch fallback error", e)
                }
            }

            val primary = candidates.filter { it.type == selectedType }
            val secondary = candidates.filter { it.type != selectedType }
            val result = (primary + secondary).take(8)
            Log.d("KAD_DEBUG", "TMDB search final candidates count: ${result.size}")
            result
        } catch (e: Exception) {
            Log.e("KAD_DEBUG", "TMDB search error for '$trimmedQuery'", e)
            emptyList()
        }
    }

    suspend fun fetchMovieDetails(filmId: String): CinemetaCandidate? = withContext(Dispatchers.IO) {
        val id = filmId.toIntOrNull() ?: return@withContext null
        Log.d("KAD_DEBUG", "TMDB fetchMovieDetails id='$id'")
        try {
            val details = try {
                api.getMovieDetails(id, language = "ru-RU")
            } catch (e: Exception) {
                api.getTvDetails(id, language = "ru-RU")
            }

            val title = details.displayTitle
            val year = details.releaseYear
            val poster = buildPosterUrl(details.posterPath)
            val genresList = details.genres?.mapNotNull { it.name } ?: emptyList()
            val rating = details.voteAverage
            val description = details.overview.orEmpty()

            CinemetaCandidate(
                id = filmId,
                title = title,
                type = if (details.name != null && details.title == null) "series" else "movie",
                year = year,
                poster = poster,
                genre = genresList.joinToString(", "),
                rating = rating,
                description = description
            )
        } catch (e: Exception) {
            Log.e("KAD_DEBUG", "TMDB fetchMovieDetails error", e)
            null
        }
    }
}

fun getSafePosterUrl(url: String): String {
    if (url.isBlank()) return ""
    if (url.startsWith("http://") || url.startsWith("https://") || url.startsWith("file://") || url.startsWith("content://")) return url
    return "https://image.tmdb.org/t/p/w500$url"
}
