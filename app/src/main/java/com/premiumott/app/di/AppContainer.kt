package com.premiumott.app.di

import android.content.Context
import com.premiumott.app.addons.AddonClient
import com.premiumott.app.data.repository.AddonRepositoryImpl
import com.premiumott.app.data.repository.CatalogRepositoryImpl
import com.premiumott.app.data.repository.LibraryRepositoryImpl
import com.premiumott.app.data.repository.StreamingRepositoryImpl
import com.premiumott.app.database.AppDatabase
import com.premiumott.app.domain.repository.AddonRepository
import com.premiumott.app.domain.repository.CatalogRepository
import com.premiumott.app.domain.repository.LibraryRepository
import com.premiumott.app.domain.repository.StreamingRepository
import com.premiumott.app.settings.SettingsDataStore

class AppContainer(val context: Context) {
    val database: AppDatabase by lazy { AppDatabase.build(context) }
    val addonClient: AddonClient by lazy { AddonClient() }
    val settingsDataStore: SettingsDataStore by lazy { SettingsDataStore(context) }

    val addonRepository: AddonRepository by lazy {
        AddonRepositoryImpl(
            addonDao = database.addonDao(),
            addonClient = addonClient,
            settingsDataStore = settingsDataStore
        )
    }

    val catalogRepository: CatalogRepository by lazy {
        CatalogRepositoryImpl(
            addonDao = database.addonDao(),
            addonClient = addonClient
        )
    }

    val streamingRepository: StreamingRepository by lazy {
        StreamingRepositoryImpl(
            addonDao = database.addonDao(),
            addonClient = addonClient
        )
    }

    val libraryRepository: LibraryRepository by lazy {
        LibraryRepositoryImpl(
            libraryDao = database.libraryDao(),
            watchHistoryDao = database.watchHistoryDao(),
            searchHistoryDao = database.searchHistoryDao()
        )
    }
}
