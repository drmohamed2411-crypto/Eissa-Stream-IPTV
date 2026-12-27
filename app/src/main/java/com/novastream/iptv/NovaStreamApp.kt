package com.novastream.iptv

import android.app.Application
import android.graphics.Bitmap
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.novastream.iptv.data.local.AppDatabase
import com.novastream.iptv.data.local.SettingsDataStore
import com.novastream.iptv.data.repository.IptvRepository

class NovaStreamApp : Application(), ImageLoaderFactory {
    lateinit var repository: IptvRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val db = AppDatabase.getInstance(this)
        val settings = SettingsDataStore(this)
        repository = IptvRepository(db, settings)
    }

    /**
     * Memory-efficient Coil ImageLoader tuned for Android TV Boxes & large IPTV catalogs.
     * Uses RGB_565 (50% less RAM per poster) and fast disk/memory caching.
     */
    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .bitmapConfig(Bitmap.Config.RGB_565)
            .allowHardware(true)
            .crossfade(false)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(100L * 1024L * 1024L)
                    .build()
            }
            .respectCacheHeaders(false)
            .build()
    }
}
