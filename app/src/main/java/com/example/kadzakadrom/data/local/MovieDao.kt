package com.example.kadzakadrom.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MovieDao {

    @Query("SELECT * FROM movies ORDER BY dateAdded DESC")
    fun getAllMoviesFlow(): Flow<List<MovieEntity>>

    @Query("SELECT * FROM movies")
    suspend fun getAllMoviesSync(): List<MovieEntity>

    @Query("SELECT COUNT(*) FROM movies")
    suspend fun getCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(movie: MovieEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(movies: List<MovieEntity>)

    @Query("UPDATE movies SET isTrash = 1 WHERE id = :id")
    suspend fun moveToTrash(id: String)

    @Query("UPDATE movies SET isTrash = 0 WHERE id = :id")
    suspend fun restoreFromTrash(id: String)

    @Query("DELETE FROM movies WHERE id = :id")
    suspend fun permanentDelete(id: String)

    @Query("DELETE FROM movies WHERE isTrash = 1")
    suspend fun emptyTrash()

    @Query("DELETE FROM movies")
    suspend fun deleteAll()

    @Query("""
        SELECT * FROM movies 
        WHERE title LIKE '%' || :query || '%' 
           OR genre LIKE '%' || :query || '%' 
           OR comment LIKE '%' || :query || '%'
        ORDER BY dateAdded DESC
    """)
    fun searchMovies(query: String): Flow<List<MovieEntity>>
}
