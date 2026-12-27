package com.novastream.iptv.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

object ContentType {
    const val LIVE = "LIVE"
    const val VOD = "VOD"
    const val SERIES = "SERIES"
}

@Entity(tableName = "accounts")
data class XtreamAccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileName: String,
    val serverUrl: String,
    val username: String,
    val password: String,
    val status: String = "Active",
    val expDate: String = "",
    val activeCons: String = "0",
    val maxConnections: String = "1",
    val isActive: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "favorites",
    primaryKeys = ["accountId", "itemId", "contentType"]
)
data class FavoriteEntity(
    val accountId: Long,
    val itemId: String,
    val contentType: String,
    val name: String,
    val iconUrl: String = "",
    val categoryId: String = "",
    val extraExtension: String = "",
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "watch_history",
    primaryKeys = ["accountId", "itemId", "contentType"]
)
data class WatchHistoryEntity(
    val accountId: Long,
    val itemId: String,
    val contentType: String,
    val title: String,
    val subtitle: String = "",
    val posterUrl: String = "",
    val streamUrl: String = "",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val seriesId: Int = 0,
    val seasonNumber: Int = 0,
    val episodeNumber: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun progressFraction(): Float {
        if (durationMs <= 0L) return 0f
        return (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    }
}
