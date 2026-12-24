package com.example.kadzakadrom

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface KinopoiskApi {
    @GET("api/v2.1/films/search-by-keyword")
    suspend fun searchFilms(
        @Query("keyword") keyword: String,
        @Query("page") page: Int = 1
    ): KinopoiskSearchResponse

    @GET("api/v2.2/films/{id}")
    suspend fun getFilmDetails(
        @Path("id") filmId: Int
    ): KinopoiskFilmDetailsDto
}
