package com.example.kadzakadrom

import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName

data class KinopoiskSearchResponse(
    @SerializedName("films") val films: List<KinopoiskFilmDto>? = emptyList(),
    @SerializedName("pagesCount") val pagesCount: Int = 1,
    @SerializedName("searchFilmsCountResult") val searchFilmsCountResult: Int = 0
)

data class KinopoiskFilmDto(
    @SerializedName("filmId") val filmIdRaw: JsonElement? = null,
    @SerializedName("nameRu") val nameRu: String? = null,
    @SerializedName("nameEn") val nameEn: String? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("year") val yearRaw: JsonElement? = null,
    @SerializedName("posterUrl") val posterUrl: String? = null,
    @SerializedName("posterUrlPreview") val posterUrlPreview: String? = null,
    @SerializedName("genres") val genres: List<KinopoiskGenreDto>? = null,
    @SerializedName("rating") val ratingRaw: JsonElement? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("slogan") val slogan: String? = null
) {
    val filmId: Int
        get() = try {
            filmIdRaw?.asInt ?: filmIdRaw?.asString?.toIntOrNull() ?: 0
        } catch (e: Exception) { 0 }

    val year: String
        get() = yearRaw?.asString ?: ""

    val rating: String
        get() = ratingRaw?.asString ?: ""
}

data class KinopoiskGenreDto(
    @SerializedName("genre") val genre: String? = null
)

data class KinopoiskFilmDetailsDto(
    @SerializedName("kinopoiskId") val kinopoiskIdRaw: JsonElement? = null,
    @SerializedName("filmId") val filmIdRaw: JsonElement? = null,
    @SerializedName("nameRu") val nameRu: String? = null,
    @SerializedName("nameEn") val nameEn: String? = null,
    @SerializedName("nameOriginal") val nameOriginal: String? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("year") val yearRaw: JsonElement? = null,
    @SerializedName("posterUrl") val posterUrl: String? = null,
    @SerializedName("posterUrlPreview") val posterUrlPreview: String? = null,
    @SerializedName("genres") val genres: List<KinopoiskGenreDto>? = null,
    @SerializedName("ratingKinopoisk") val ratingKinopoiskRaw: JsonElement? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("shortDescription") val shortDescription: String? = null,
    @SerializedName("slogan") val slogan: String? = null
) {
    val year: String
        get() = yearRaw?.asString ?: ""

    val ratingKinopoisk: Double?
        get() = try {
            ratingKinopoiskRaw?.asDouble ?: ratingKinopoiskRaw?.asString?.toDoubleOrNull()
        } catch (e: Exception) { null }
}
