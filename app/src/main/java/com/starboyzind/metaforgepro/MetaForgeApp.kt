package com.starboyzind.metaforgepro

import android.app.Application
import androidx.room.Room
import com.starboyzind.metaforgepro.data.db.AppDatabase
import com.starboyzind.metaforgepro.security.AppPreferences
import com.starboyzind.metaforgepro.security.VaultStorageManager

class MetaForgeApp : Application() {

    lateinit var preferences: AppPreferences
        private set

    lateinit var database: AppDatabase
        private set

    lateinit var vaultStorage: VaultStorageManager
        private set

    override fun onCreate() {
        super.onCreate()
        preferences = AppPreferences(this)
        database = Room.databaseBuilder(
            applicationContext,
            AppDatabase::class.java,
            "metaforge_pro.db"
        ).fallbackToDestructiveMigration().build()
        vaultStorage = VaultStorageManager(this, database.vaultDao())
    }
}
