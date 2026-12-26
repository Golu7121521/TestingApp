package com.neonreel.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryDao {

    @Query("SELECT * FROM library_items WHERE isWatchlist = 1 ORDER BY updatedAt DESC")
    fun observeWatchlist(): Flow<List<LibraryEntity>>

    @Query("SELECT * FROM library_items WHERE isFavorite = 1 ORDER BY updatedAt DESC")
    fun observeFavorites(): Flow<List<LibraryEntity>>

    @Query("SELECT * FROM library_items WHERE id = :id AND mediaType = :mediaType LIMIT 1")
    fun observeItem(id: Int, mediaType: String): Flow<LibraryEntity?>

    @Query("SELECT * FROM library_items WHERE id = :id AND mediaType = :mediaType LIMIT 1")
    suspend fun getItem(id: Int, mediaType: String): LibraryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LibraryEntity)

    @Query("DELETE FROM library_items WHERE id = :id AND mediaType = :mediaType")
    suspend fun delete(id: Int, mediaType: String)
}
