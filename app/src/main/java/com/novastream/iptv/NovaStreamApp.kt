package com.novastream.iptv

import android.app.Application
import com.novastream.iptv.data.local.AppDatabase
import com.novastream.iptv.data.local.SettingsDataStore
import com.novastream.iptv.data.repository.IptvRepository

class NovaStreamApp : Application() {
    lateinit var repository: IptvRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val db = AppDatabase.getInstance(this)
        val settings = SettingsDataStore(this)
        repository = IptvRepository(db, settings)
    }
}
