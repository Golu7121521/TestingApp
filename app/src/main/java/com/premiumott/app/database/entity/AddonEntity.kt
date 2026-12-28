package com.premiumott.app.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "installed_addons")
data class AddonEntity(
    @PrimaryKey val manifestUrl: String,
    val addonId: String,
    val name: String,
    val version: String,
    val description: String,
    val logoUrl: String?,
    val resourcesJson: String,
    val typesJson: String,
    val manifestJson: String,
    val isEnabled: Boolean,
    val installedAt: Long
)
