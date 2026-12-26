package com.neonreel.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryDao {

    @Query("SELECT * FROM library_items WHERE isWatchlist = 1 ORDER BY updatedAt DESC")
    fun observeWatchlist(): Flow<List<LibraryItemEntity>>

    @Query("SELECT * FROM library_items WHERE isFavorite = 1 ORDER BY updatedAt DESC")
    fun observeFavorites(): Flow<List<LibraryItemEntity>>

    @Query("SELECT * FROM library_items WHERE tmdbId = :tmdbId AND mediaType = :mediaType LIMIT 1")
    fun observeItem(tmdbId: Int, mediaType: String): Flow<LibraryItemEntity?>

    @Query("SELECT * FROM library_items WHERE tmdbId = :tmdbId AND mediaType = :mediaType LIMIT 1")
    suspend fun getItem(tmdbId: Int, mediaType: String): LibraryItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: LibraryItemEntity)

    @Query("DELETE FROM library_items WHERE tmdbId = :tmdbId AND mediaType = :mediaType")
    suspend fun delete(tmdbId: Int, mediaType: String)
}
