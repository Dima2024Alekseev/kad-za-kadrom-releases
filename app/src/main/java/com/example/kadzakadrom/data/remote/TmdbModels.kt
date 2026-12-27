package com.example.kadzakadrom.data.remote

import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName

data class TmdbSearchResponse(
    @SerializedName("page") val page: Int = 1,
    @SerializedName("results") val results: List<TmdbItemDto>? = emptyList(),
    @SerializedName("total_pages") val totalPages: Int = 1,
    @SerializedName("total_results") val totalResults: Int = 0
)

data class TmdbItemDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("title") val title: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("original_title") val originalTitle: String? = null,
    @SerializedName("original_name") val originalName: String? = null,
    @SerializedName("media_type") val mediaType: String? = null,
    @SerializedName("release_date") val releaseDate: String? = null,
    @SerializedName("first_air_date") val firstAirDate: String? = null,
    @SerializedName("poster_path") val posterPath: String? = null,
    @SerializedName("vote_average") val voteAverageRaw: JsonElement? = null,
    @SerializedName("overview") val overview: String? = null,
    @SerializedName("original_language") val originalLanguage: String? = null,
    @SerializedName("origin_country") val originCountry: List<String>? = emptyList(),
    @SerializedName("genre_ids") val genreIds: List<Int>? = emptyList()
) {
    val voteAverage: Float
        get() = try {
            voteAverageRaw?.asFloat ?: voteAverageRaw?.asString?.toFloatOrNull() ?: 0f
        } catch (_: Exception) { 0f }

    val displayTitle: String
        get() = title?.ifBlank { name.orEmpty() }
            ?: name?.ifBlank { originalTitle.orEmpty() }
            ?: originalTitle?.ifBlank { originalName.orEmpty() }
            ?: originalName.orEmpty()

    val releaseYear: String
        get() {
            val dateStr = releaseDate?.ifBlank { firstAirDate.orEmpty() } ?: firstAirDate.orEmpty()
            return if (dateStr.length >= 4) dateStr.take(4) else ""
        }
}

data class TmdbDetailsDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("title") val title: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("original_title") val originalTitle: String? = null,
    @SerializedName("original_name") val originalName: String? = null,
    @SerializedName("release_date") val releaseDate: String? = null,
    @SerializedName("first_air_date") val firstAirDate: String? = null,
    @SerializedName("poster_path") val posterPath: String? = null,
    @SerializedName("vote_average") val voteAverageRaw: JsonElement? = null,
    @SerializedName("overview") val overview: String? = null,
    @SerializedName("number_of_seasons") val numberOfSeasons: Int? = null,
    @SerializedName("number_of_episodes") val numberOfEpisodes: Int? = null,
    @SerializedName("runtime") val runtime: Int? = null,
    @SerializedName("episode_run_time") val episodeRunTime: List<Int>? = emptyList(),
    @SerializedName("seasons") val seasons: List<TmdbSeasonDto>? = emptyList(),
    @SerializedName("origin_country") val originCountry: List<String>? = emptyList(),
    @SerializedName("production_countries") val productionCountries: List<TmdbCountryDto>? = emptyList(),
    @SerializedName("genres") val genres: List<TmdbGenreDto>? = emptyList(),
    @SerializedName("credits") val credits: TmdbCreditsDto? = null,
    @SerializedName("release_dates") val releaseDates: TmdbReleaseDatesResultDto? = null,
    @SerializedName("content_ratings") val contentRatings: TmdbContentRatingsResultDto? = null
) {
    val voteAverage: Float
        get() = try {
            voteAverageRaw?.asFloat ?: voteAverageRaw?.asString?.toFloatOrNull() ?: 0f
        } catch (_: Exception) { 0f }

    val displayTitle: String
        get() = title?.ifBlank { name.orEmpty() }
            ?: name?.ifBlank { originalTitle.orEmpty() }
            ?: originalTitle?.ifBlank { originalName.orEmpty() }
            ?: originalName.orEmpty()

    val releaseYear: String
        get() {
            val dateStr = releaseDate?.ifBlank { firstAirDate.orEmpty() } ?: firstAirDate.orEmpty()
            return if (dateStr.length >= 4) dateStr.take(4) else ""
        }
}

data class TmdbGenreDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("name") val name: String? = null
)

data class TmdbCountryDto(
    @SerializedName("iso_3166_1") val iso: String? = null,
    @SerializedName("name") val name: String? = null
)

data class TmdbSeasonDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("name") val name: String? = null,
    @SerializedName("season_number") val seasonNumber: Int = 0,
    @SerializedName("episode_count") val episodeCount: Int = 0,
    @SerializedName("air_date") val airDate: String? = null,
    @SerializedName("poster_path") val posterPath: String? = null,
    @SerializedName("overview") val overview: String? = null
) {
    val airYear: String
        get() {
            val dateStr = airDate.orEmpty()
            return if (dateStr.length >= 4) dateStr.take(4) else ""
        }
}

data class ActorItem(
    val name: String,
    val character: String = "",
    val profilePath: String = ""
)

data class TmdbCreditsDto(
    @SerializedName("cast") val cast: List<TmdbCastDto>? = emptyList()
)

data class TmdbCastDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("name") val name: String? = null,
    @SerializedName("original_name") val originalName: String? = null,
    @SerializedName("character") val character: String? = null,
    @SerializedName("profile_path") val profilePath: String? = null
) {
    val displayName: String
        get() = name?.ifBlank { originalName.orEmpty() } ?: originalName.orEmpty()
}

data class TmdbReleaseDatesResultDto(
    @SerializedName("results") val results: List<TmdbReleaseDateCountryDto>? = emptyList()
)

data class TmdbReleaseDateCountryDto(
    @SerializedName("iso_3166_1") val iso: String? = null,
    @SerializedName("release_dates") val releaseDates: List<TmdbReleaseDateItemDto>? = emptyList()
)

data class TmdbReleaseDateItemDto(
    @SerializedName("certification") val certification: String? = null
)

data class TmdbContentRatingsResultDto(
    @SerializedName("results") val results: List<TmdbContentRatingItemDto>? = emptyList()
)

data class TmdbContentRatingItemDto(
    @SerializedName("iso_3166_1") val iso: String? = null,
    @SerializedName("rating") val rating: String? = null
)
