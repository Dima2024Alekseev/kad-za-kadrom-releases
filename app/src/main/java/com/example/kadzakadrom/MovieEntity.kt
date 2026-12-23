package com.example.kadzakadrom

import kotlinx.serialization.Serializable

@Serializable
data class MovieEntity(
    val id: String,
    val title: String,
    val type: String,
    val status: String,
    val rating: Int,
    val comment: String,
    val image: String,
    val year: String,
    val genre: String,
    val dateAdded: String
)
