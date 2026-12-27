package com.example.kadzakadrom.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "movies")
data class MovieEntity(
    @PrimaryKey val id: String,
    val title: String,
    val type: String,
    val status: String,
    val rating: Float,
    val comment: String,
    val image: String,
    val year: String,
    val genre: String,
    val dateAdded: String,
    val isTrash: Boolean = false,
    val country: String = "",
    val seasonsInfo: String = "",
    val durationInfo: String = "",
    val ageRating: String = ""
)
