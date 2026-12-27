package com.example.kadzakadrom.data.remote

import android.content.Context
import android.util.Log
import com.example.kadzakadrom.BuildConfig
import com.example.kadzakadrom.ui.dialogs.CinemetaCandidate
import com.example.kadzakadrom.utils.CountryUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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

        val bypassDns = object : okhttp3.Dns {
            override fun lookup(hostname: String): List<java.net.InetAddress> {
                val systemAddresses = try {
                    okhttp3.Dns.SYSTEM.lookup(hostname)
                } catch (e: Exception) {
                    emptyList()
                }

                val validAddresses = systemAddresses.filter {
                    !it.isLoopbackAddress && it.hostAddress != "127.0.0.1" && it.hostAddress != "0.0.0.0"
                }

                if (validAddresses.isNotEmpty()) {
                    return validAddresses
                }

                Log.w("KAD_DEBUG", "System DNS returned loopback 127.0.0.1 for $hostname. Resolving via Cloudflare DoH (1.1.1.1)...")
                return try {
                    val url = java.net.URL("https://1.1.1.1/dns-query?name=$hostname&type=A")
                    val conn = (url.openConnection() as javax.net.ssl.HttpsURLConnection).apply {
                        connectTimeout = 4000
                        readTimeout = 4000
                        setRequestProperty("Accept", "application/dns-json")
                        setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10)")
                    }
                    val jsonText = conn.inputStream.bufferedReader().use { it.readText() }
                    conn.disconnect()
                    val json = org.json.JSONObject(jsonText)
                    val answers = json.optJSONArray("Answer")
                    val list = mutableListOf<java.net.InetAddress>()
                    if (answers != null) {
                        for (i in 0 until answers.length()) {
                            val data = answers.getJSONObject(i).optString("data", "")
                            if (data.isNotBlank() && data.matches(Regex("""\d+\.\d+\.\d+\.\d+"""))) {
                                list.add(java.net.InetAddress.getByName(data))
                            }
                        }
                    }
                    if (list.isNotEmpty()) list else systemAddresses
                } catch (e: Exception) {
                    Log.e("KAD_DEBUG", "DNS bypass lookup error for $hostname", e)
                    systemAddresses
                }
            }
        }

        val okHttpClient = OkHttpClient.Builder()
            .cache(cache)
            .dns(bypassDns)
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

    private fun resolveCountryFormatted(item: TmdbItemDto): String {
        val originCodes = item.originCountry?.map { it.uppercase().trim() }?.filter { it.isNotBlank() } ?: emptyList()
        if (originCodes.isNotEmpty()) {
            return CountryUtils.formatCountriesWithFlags(originCodes)
        }
        val lang = item.originalLanguage?.lowercase()?.trim().orEmpty()
        if (lang.isBlank()) return ""
        val fallbackIso = when (lang) {
            "en" -> "US"
            "ru" -> "RU"
            "ja" -> "JP"
            "ko" -> "KR"
            "zh" -> "CN"
            "fr" -> "FR"
            "de" -> "DE"
            "es" -> "ES"
            "it" -> "IT"
            else -> lang.uppercase()
        }
        return CountryUtils.formatCountriesWithFlags(listOf(fallbackIso))
    }

    private suspend fun executeSearchQuery(queryText: String, selectedType: String): List<CinemetaCandidate> {
        return try {
            val response = if (selectedType == "series") {
                api.searchTv(query = queryText, language = "ru-RU")
            } else if (selectedType == "movie") {
                api.searchMovies(query = queryText, language = "ru-RU")
            } else {
                api.searchMulti(query = queryText, language = "ru-RU")
            }
            val items = response.results ?: emptyList()
            val candidates = mutableListOf<CinemetaCandidate>()

            for (item in items) {
                val idStr = item.id.toString()
                if (idStr == "0" || candidates.any { it.id == idStr }) continue

                val title = item.displayTitle
                if (title.isBlank()) continue

                val type = if (item.mediaType == "tv" || (selectedType == "series" && item.mediaType == null)) "series" else "movie"
                val year = item.releaseYear
                val poster = buildPosterUrl(item.posterPath)
                val genreNames = item.genreIds?.mapNotNull { genreMap[it] } ?: emptyList()
                val rating = item.voteAverage
                val description = item.overview.orEmpty()
                val countryFormatted = resolveCountryFormatted(item)

                candidates.add(
                    CinemetaCandidate(
                        id = idStr,
                        title = title,
                        type = type,
                        year = year,
                        poster = poster,
                        genre = genreNames.joinToString(", "),
                        rating = rating,
                        description = description,
                        country = countryFormatted
                    )
                )
            }

            if (candidates.size < 5) {
                try {
                    val multiResponse = api.searchMulti(query = queryText, language = "ru-RU")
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
                        val countryFormatted = resolveCountryFormatted(item)

                        candidates.add(
                            CinemetaCandidate(
                                id = idStr,
                                title = title,
                                type = type,
                                year = year,
                                poster = poster,
                                genre = genreNames.joinToString(", "),
                                rating = rating,
                                description = description,
                                country = countryFormatted
                            )
                        )
                    }
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    Log.e("KAD_DEBUG", "TMDB multiSearch fallback error", e)
                }
            }

            candidates
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e("KAD_DEBUG", "TMDB executeSearchQuery error for '$queryText'", e)
            emptyList()
        }
    }

    suspend fun searchMovieOrSeries(query: String, selectedType: String = "movie"): List<CinemetaCandidate> = withContext(Dispatchers.IO) {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isBlank()) return@withContext emptyList()

        Log.d("KAD_DEBUG", "TMDB search query='$trimmedQuery', selectedType='$selectedType'")

        var candidates = executeSearchQuery(trimmedQuery, selectedType)

        // 1. Умный фоллбэк: замена 'ё' -> 'е' и типичных опечаток вроде 'воины' -> 'войны'
        if (candidates.isEmpty()) {
            val normalized = trimmedQuery
                .replace("ё", "е")
                .replace("Ё", "Е")
                .replace("воины", "войны")
                .replace("Воины", "Войны")
            if (normalized != trimmedQuery) {
                Log.d("KAD_DEBUG", "Retrying search with normalized query: '$normalized'")
                candidates = executeSearchQuery(normalized, selectedType)
            }
        }

        // 2. Если все еще пусто, пробуем поиск по первому ключевому слову длиннее 3 символов
        if (candidates.isEmpty() && trimmedQuery.contains(" ")) {
            val firstSignificantWord = trimmedQuery.split("\\s+".toRegex()).maxByOrNull { it.length }
            if (!firstSignificantWord.isNullOrBlank() && firstSignificantWord.length >= 4) {
                Log.d("KAD_DEBUG", "Retrying search with significant word: '$firstSignificantWord'")
                candidates = executeSearchQuery(firstSignificantWord, selectedType)
            }
        }

        val result = if (selectedType == "all") {
            candidates
        } else {
            val primary = candidates.filter { it.type == selectedType }
            val secondary = candidates.filter { it.type != selectedType }
            primary + secondary
        }

        val topResults = result.take(24)
        val enrichedResults = coroutineScope {
            topResults.map { candidate ->
                async {
                    try {
                        val details = fetchMovieDetails(candidate.id, candidate.type)
                        if (details != null && details.ageRating.isNotBlank()) {
                            candidate.copy(
                                ageRating = details.ageRating,
                                durationInfo = details.durationInfo.ifBlank { candidate.durationInfo },
                                country = details.country.ifBlank { candidate.country }
                            )
                        } else candidate
                    } catch (e: Exception) {
                        candidate
                    }
                }
            }.awaitAll()
        }

        Log.d("KAD_DEBUG", "TMDB search final candidates count: ${enrichedResults.size}")
        enrichedResults
    }

    private fun formatMovieRuntime(minutes: Int?): String {
        if (minutes == null || minutes <= 0) return ""
        val hours = minutes / 60
        val mins = minutes % 60
        return when {
            hours > 0 && mins > 0 -> "$hours ч $mins мин"
            hours > 0 -> "$hours ч"
            else -> "$mins мин"
        }
    }

    private fun formatSeriesEpisodeRuntime(episodeRunTime: List<Int>?, runtime: Int?): String {
        val times = episodeRunTime?.filter { it > 0 } ?: emptyList()
        if (times.isNotEmpty()) {
            val minTime = times.minOrNull() ?: 0
            val maxTime = times.maxOrNull() ?: 0
            return if (minTime == maxTime) {
                "$minTime мин"
            } else {
                "$minTime–$maxTime мин"
            }
        }
        if (runtime != null && runtime > 0) {
            return "$runtime мин"
        }
        return ""
    }

    private fun extractAgeRating(details: TmdbDetailsDto, isTvSeries: Boolean): String {
        if (isTvSeries) {
            val ratings = details.contentRatings?.results ?: emptyList()
            val ruRating = ratings.firstOrNull { it.iso.equals("RU", ignoreCase = true) }?.rating?.trim().orEmpty()
            if (ruRating.isNotBlank()) return formatAgeCert(ruRating)

            val usRating = ratings.firstOrNull { it.iso.equals("US", ignoreCase = true) }?.rating?.trim().orEmpty()
            if (usRating.isNotBlank()) return mapUsRatingToRu(usRating)

            val anyRating = ratings.firstOrNull { !it.rating.isNullOrBlank() }?.rating?.trim().orEmpty()
            if (anyRating.isNotBlank()) return formatAgeCert(anyRating)
        } else {
            val countries = details.releaseDates?.results ?: emptyList()
            val ruDates = countries.firstOrNull { it.iso.equals("RU", ignoreCase = true) }?.releaseDates ?: emptyList()
            val ruCert = ruDates.mapNotNull { it.certification?.trim() }.firstOrNull { it.isNotBlank() }.orEmpty()
            if (ruCert.isNotBlank()) return formatAgeCert(ruCert)

            val usDates = countries.firstOrNull { it.iso.equals("US", ignoreCase = true) }?.releaseDates ?: emptyList()
            val usCert = usDates.mapNotNull { it.certification?.trim() }.firstOrNull { it.isNotBlank() }.orEmpty()
            if (usCert.isNotBlank()) return mapUsRatingToRu(usCert)

            val anyCert = countries.flatMap { it.releaseDates ?: emptyList() }
                .mapNotNull { it.certification?.trim() }
                .firstOrNull { it.isNotBlank() }.orEmpty()
            if (anyCert.isNotBlank()) return formatAgeCert(anyCert)
        }
        return ""
    }

    private fun formatAgeCert(raw: String): String {
        val cleaned = raw.trim()
        return when {
            cleaned.endsWith("+") -> cleaned
            cleaned.matches(Regex("""\d+""")) -> "$cleaned+"
            else -> mapUsRatingToRu(cleaned)
        }
    }

    private fun mapUsRatingToRu(usCert: String): String {
        return when (usCert.uppercase()) {
            "R", "NC-17", "TV-MA", "18" -> "18+"
            "PG-13", "TV-14", "16" -> "16+"
            "PG", "TV-PG", "12" -> "12+"
            "G", "TV-G", "TV-Y", "TV-Y7", "6", "0" -> "6+"
            else -> usCert
        }
    }

    private val detailsCache = java.util.concurrent.ConcurrentHashMap<String, CinemetaCandidate>()

    fun getCachedDetails(filmId: String): CinemetaCandidate? {
        return detailsCache[filmId]
    }

    suspend fun fetchMovieDetails(filmId: String, type: String = "movie"): CinemetaCandidate? = withContext(Dispatchers.IO) {
        val cached = detailsCache[filmId]
        if (cached != null && cached.durationInfo.isNotBlank() && cached.country.isNotBlank()) {
            return@withContext cached
        }
        val id = filmId.toIntOrNull() ?: return@withContext null
        Log.d("KAD_DEBUG", "TMDB fetchMovieDetails id='$id', type='$type'")
        try {
            val details = if (type == "series") {
                try {
                    api.getTvDetails(id, language = "ru-RU")
                } catch (e: Exception) {
                    api.getMovieDetails(id, language = "ru-RU")
                }
            } else {
                try {
                    api.getMovieDetails(id, language = "ru-RU")
                } catch (e: Exception) {
                    api.getTvDetails(id, language = "ru-RU")
                }
            }

            val title = details.displayTitle
            val year = details.releaseYear
            val poster = buildPosterUrl(details.posterPath)
            val genresList = details.genres?.mapNotNull { it.name } ?: emptyList()
            val rating = details.voteAverage
            val description = details.overview.orEmpty()

            val isTvSeries = type == "series" || details.name != null
            val numSeasons = details.numberOfSeasons ?: details.seasons?.filter { it.seasonNumber > 0 }?.size ?: 0
            val numEpisodes = details.numberOfEpisodes ?: 0

            val seasonsFormatted = if (isTvSeries && numSeasons > 0) {
                if (numEpisodes > 0) {
                    "$numSeasons ${getSeasonsWord(numSeasons)} ($numEpisodes ${getEpisodesWord(numEpisodes)})"
                } else {
                    "$numSeasons ${getSeasonsWord(numSeasons)}"
                }
            } else ""

            val originCodes = details.productionCountries?.mapNotNull { it.iso?.uppercase()?.trim() }?.filter { it.isNotBlank() }
                ?.ifEmpty { details.originCountry?.map { it.uppercase().trim() } }
                ?: details.originCountry?.map { it.uppercase().trim() }
                ?: emptyList()
            val countryFormatted = CountryUtils.formatCountriesWithFlags(originCodes)

            val durationFormatted = if (isTvSeries) {
                formatSeriesEpisodeRuntime(details.episodeRunTime, details.runtime)
            } else {
                formatMovieRuntime(details.runtime)
            }

            val castList = details.credits?.cast
                ?.filter { !it.name.isNullOrBlank() || !it.originalName.isNullOrBlank() }
                ?.take(15)
                ?.map { castDto ->
                    ActorItem(
                        name = castDto.displayName,
                        character = castDto.character.orEmpty(),
                        profilePath = buildPosterUrl(castDto.profilePath)
                    )
                } ?: emptyList()

            val ageRatingFormatted = extractAgeRating(details, isTvSeries)

            val candidate = CinemetaCandidate(
                id = filmId,
                title = title,
                type = if (isTvSeries) "series" else "movie",
                year = year,
                poster = poster,
                genre = genresList.joinToString(", "),
                rating = rating,
                description = description,
                country = countryFormatted,
                seasonsInfo = seasonsFormatted,
                durationInfo = durationFormatted,
                castList = castList,
                ageRating = ageRatingFormatted
            )
            detailsCache[filmId] = candidate
            candidate
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e("KAD_DEBUG", "TMDB fetchMovieDetails error", e)
            null
        }
    }

    suspend fun fetchPopularDiscoverPage(selectedType: String = "all", page: Int = 1): List<CinemetaCandidate> = withContext(Dispatchers.IO) {
        Log.d("KAD_DEBUG", "fetchPopularDiscoverPage selectedType='$selectedType', page=$page")
        try {
            val moviesList = mutableListOf<CinemetaCandidate>()
            val seriesList = mutableListOf<CinemetaCandidate>()

            if (selectedType == "movie" || selectedType == "all") {
                try {
                    val res = api.getPopularMovies(language = "ru-RU", page = page)
                    val items = res.results ?: emptyList()
                    for (item in items) {
                        val lang = item.originalLanguage?.lowercase()?.trim().orEmpty()
                        if (lang.isNotBlank() && lang != "ru" && lang != "en") continue

                        val idStr = item.id.toString()
                        if (idStr == "0" || moviesList.any { it.id == idStr }) continue
                        val title = item.displayTitle
                        if (title.isBlank()) continue
                        val poster = buildPosterUrl(item.posterPath)
                        val genreNames = item.genreIds?.mapNotNull { genreMap[it] } ?: emptyList()
                        val countryFormatted = resolveCountryFormatted(item)

                        moviesList.add(
                            CinemetaCandidate(
                                id = idStr,
                                title = title,
                                type = "movie",
                                year = item.releaseYear,
                                poster = poster,
                                genre = genreNames.joinToString(", "),
                                rating = item.voteAverage,
                                description = item.overview.orEmpty(),
                                country = countryFormatted
                            )
                        )
                    }
                } catch (e: Exception) {
                    Log.e("KAD_DEBUG", "Error fetching popular movies page $page", e)
                }
            }

            if (selectedType == "series" || selectedType == "all") {
                try {
                    val res = api.getPopularTv(language = "ru-RU", page = page)
                    val items = res.results ?: emptyList()
                    for (item in items) {
                        val lang = item.originalLanguage?.lowercase()?.trim().orEmpty()
                        if (lang.isNotBlank() && lang != "ru" && lang != "en") continue

                        val idStr = item.id.toString()
                        if (idStr == "0" || seriesList.any { it.id == idStr }) continue
                        val title = item.displayTitle
                        if (title.isBlank()) continue
                        val poster = buildPosterUrl(item.posterPath)
                        val genreNames = item.genreIds?.mapNotNull { genreMap[it] } ?: emptyList()
                        val countryFormatted = resolveCountryFormatted(item)

                        seriesList.add(
                            CinemetaCandidate(
                                id = idStr,
                                title = title,
                                type = "series",
                                year = item.releaseYear,
                                poster = poster,
                                genre = genreNames.joinToString(", "),
                                rating = item.voteAverage,
                                description = item.overview.orEmpty(),
                                country = countryFormatted
                            )
                        )
                    }
                } catch (e: Exception) {
                    Log.e("KAD_DEBUG", "Error fetching popular tv page $page", e)
                }
            }

            val list = mutableListOf<CinemetaCandidate>()
            if (selectedType == "all") {
                val maxLen = maxOf(moviesList.size, seriesList.size)
                for (i in 0 until maxLen) {
                    if (i < moviesList.size) list.add(moviesList[i])
                    if (i < seriesList.size) list.add(seriesList[i])
                }
            } else if (selectedType == "movie") {
                list.addAll(moviesList)
            } else {
                list.addAll(seriesList)
            }

            val enrichedList = coroutineScope {
                list.map { candidate ->
                    async {
                        try {
                            val details = fetchMovieDetails(candidate.id, candidate.type)
                            if (details != null && details.ageRating.isNotBlank()) {
                                candidate.copy(
                                    ageRating = details.ageRating,
                                    durationInfo = details.durationInfo.ifBlank { candidate.durationInfo },
                                    country = details.country.ifBlank { candidate.country }
                                )
                            } else candidate
                        } catch (e: Exception) {
                            candidate
                        }
                    }
                }.awaitAll()
            }

            Log.d("KAD_DEBUG", "fetchPopularDiscoverPage result count=${enrichedList.size}")
            enrichedList
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e("KAD_DEBUG", "fetchPopularDiscoverPage error", e)
            emptyList()
        }
    }
}

fun getSeasonsWord(count: Int): String {
    val rem100 = count % 100
    val rem10 = count % 10
    if (rem100 in 11..19) return "сезонов"
    return when (rem10) {
        1 -> "сезон"
        2, 3, 4 -> "сезона"
        else -> "сезонов"
    }
}

fun getEpisodesWord(count: Int): String {
    val rem100 = count % 100
    val rem10 = count % 10
    if (rem100 in 11..19) return "серий"
    return when (rem10) {
        1 -> "серия"
        2, 3, 4 -> "серии"
        else -> "серий"
    }
}

fun getSafePosterUrl(url: String): String {
    if (url.isBlank()) return ""
    if (url.contains("wsrv.nl") || url.startsWith("file://") || url.startsWith("content://")) return url

    val targetUrl = if (!url.startsWith("http://") && !url.startsWith("https://")) {
        "https://image.tmdb.org/t/p/w500$url"
    } else {
        url
    }

    return try {
        "https://wsrv.nl/?url=${URLEncoder.encode(targetUrl, "UTF-8")}&output=webp"
    } catch (e: Exception) {
        targetUrl
    }
}
