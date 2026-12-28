package com.premiumott.app.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.premiumott.app.database.entity.AddonEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AddonDao {
    @Query("SELECT * FROM installed_addons ORDER BY installedAt ASC")
    fun observeAll(): Flow<List<AddonEntity>>

    @Query("SELECT * FROM installed_addons WHERE isEnabled = 1 ORDER BY installedAt ASC")
    suspend fun getEnabledAddons(): List<AddonEntity>

    @Query("SELECT * FROM installed_addons ORDER BY installedAt ASC")
    suspend fun getAllAddons(): List<AddonEntity>

    @Query("SELECT * FROM installed_addons WHERE manifestUrl = :url LIMIT 1")
    suspend fun findByUrl(url: String): AddonEntity?

    @Query("SELECT * FROM installed_addons WHERE addonId = :addonId LIMIT 1")
    suspend fun findByAddonId(addonId: String): AddonEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(addon: AddonEntity)

    @Query("UPDATE installed_addons SET isEnabled = :enabled WHERE manifestUrl = :url")
    suspend fun setEnabled(url: String, enabled: Boolean)

    @Query("DELETE FROM installed_addons WHERE manifestUrl = :url")
    suspend fun deleteByUrl(url: String)
}
