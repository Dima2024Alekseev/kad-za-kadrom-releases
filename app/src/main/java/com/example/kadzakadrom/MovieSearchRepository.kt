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
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class MovieSearchRepository(context: Context) {

    private val api: KinopoiskApi

    init {
        val cacheSize = (10 * 1024 * 1024).toLong() // 10 MB HTTP cache
        val cacheDir = File(context.cacheDir, "http_cache_kinopoisk")
        val cache = Cache(cacheDir, cacheSize)

        val headerInterceptor = Interceptor { chain ->
            val originalRequest = chain.request()
            val requestWithHeaders = originalRequest.newBuilder()
                .header("X-API-KEY", BuildConfig.KINOPOISK_API_KEY)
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
            .addInterceptor(headerInterceptor)
            .addInterceptor(loggingInterceptor)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()

        val retrofit = Retrofit.Builder()
            .baseUrl("https://kinopoiskapiunofficial.tech/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()

        api = retrofit.create(KinopoiskApi::class.java)
    }

    suspend fun searchMovieOrSeries(query: String, selectedType: String = "movie"): List<CinemetaCandidate> = withContext(Dispatchers.IO) {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isBlank()) return@withContext emptyList()

        Log.d("KAD_DEBUG", "searchMovieOrSeries query='$trimmedQuery', selectedType='$selectedType', apiKeyLength=${BuildConfig.KINOPOISK_API_KEY.length}")

        try {
            val response = api.searchFilms(keyword = trimmedQuery)
            val films = response.films ?: emptyList()
            Log.d("KAD_DEBUG", "searchFilms returned ${films.size} items")
            val candidates = mutableListOf<CinemetaCandidate>()

            for (film in films) {
                val filmId = film.filmId.toString()
                if (filmId == "0") continue

                val nameRu = film.nameRu?.ifBlank { film.nameEn.orEmpty() } ?: film.nameEn.orEmpty()
                if (nameRu.isBlank()) continue

                val rawType = (film.type ?: "FILM").uppercase()
                val type = if (rawType.contains("SERIES") || rawType.contains("SHOW")) "series" else "movie"

                val rawYear = film.year.orEmpty()
                val year = if (rawYear.isNotBlank() && rawYear != "null") rawYear else ""

                val rawPoster = film.posterUrl?.ifBlank { film.posterUrlPreview.orEmpty() }
                    ?: "https://st.kp.yandex.net/images/film_big/$filmId.jpg"
                val safePoster = getSafePosterUrl(rawPoster)

                val genresList = film.genres?.mapNotNull { it.genre?.takeIf { g -> g.isNotBlank() } } ?: emptyList()

                val rawRatingStr = film.rating.orEmpty().replace("%", "").trim()
                var rating = rawRatingStr.toFloatOrNull() ?: 0f
                if (rating > 10f) rating /= 10f

                val description = film.description?.ifBlank { film.slogan.orEmpty() } ?: film.slogan.orEmpty()

                candidates.add(
                    CinemetaCandidate(
                        id = filmId,
                        title = nameRu,
                        type = type,
                        year = year,
                        poster = safePoster,
                        genre = genresList.joinToString(", "),
                        rating = rating,
                        description = description
                    )
                )
            }

            val primary = candidates.filter { it.type == selectedType }
            val secondary = candidates.filter { it.type != selectedType }
            val result = (primary + secondary).take(8)
            Log.d("KAD_DEBUG", "Final candidate list size: ${result.size}")
            result
        } catch (e: Exception) {
            Log.e("KAD_DEBUG", "Kinopoisk search error for '$trimmedQuery'", e)
            emptyList()
        }
    }

    suspend fun fetchMovieDetails(filmId: String): CinemetaCandidate? = withContext(Dispatchers.IO) {
        val id = filmId.toIntOrNull() ?: return@withContext null
        Log.d("KAD_DEBUG", "fetchMovieDetails filmId='$filmId'")
        try {
            val film = api.getFilmDetails(id)
            val nameRu = film.nameRu?.ifBlank { film.nameOriginal ?: film.nameEn.orEmpty() }
                ?: film.nameOriginal ?: film.nameEn.orEmpty()

            val rawType = (film.type ?: "FILM").uppercase()
            val type = if (rawType.contains("SERIES") || rawType.contains("SHOW")) "series" else "movie"

            val rawYear = film.year.orEmpty()
            val year = if (rawYear.isNotBlank() && rawYear != "null") rawYear else ""

            val rawPoster = film.posterUrl?.ifBlank { film.posterUrlPreview.orEmpty() }
                ?: "https://st.kp.yandex.net/images/film_big/$filmId.jpg"
            val safePoster = getSafePosterUrl(rawPoster)

            val genresList = film.genres?.mapNotNull { it.genre?.takeIf { g -> g.isNotBlank() } } ?: emptyList()

            val rating = film.ratingKinopoisk?.toFloat() ?: 0f

            val description = film.description?.ifBlank {
                film.shortDescription?.ifBlank { film.slogan.orEmpty() } ?: film.slogan.orEmpty()
            } ?: film.shortDescription?.ifBlank { film.slogan.orEmpty() } ?: film.slogan.orEmpty()

            CinemetaCandidate(
                id = filmId,
                title = nameRu,
                type = type,
                year = year,
                poster = safePoster,
                genre = genresList.joinToString(", "),
                rating = rating,
                description = description
            )
        } catch (e: Exception) {
            Log.e("KAD_DEBUG", "Kinopoisk fetchMovieDetails error", e)
            null
        }
    }
}

fun getSafePosterUrl(url: String): String {
    if (url.isBlank()) return ""
    if (url.contains("wsrv.nl") || url.contains("yandex.net") || url.startsWith("file://") || url.startsWith("content://")) return url

    val lower = url.lowercase()
    if (lower.contains("metahub.space") || lower.contains("media-amazon.com") || lower.contains("imdb.com") || lower.contains("tmdb.org") || lower.contains("strem.io")) {
        return try {
            "https://wsrv.nl/?url=${URLEncoder.encode(url, "UTF-8")}&output=webp"
        } catch (e: Exception) {
            url
        }
    }
    return url
}
