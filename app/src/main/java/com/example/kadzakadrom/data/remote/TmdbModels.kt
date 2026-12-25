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
    @SerializedName("genres") val genres: List<TmdbGenreDto>? = emptyList()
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
