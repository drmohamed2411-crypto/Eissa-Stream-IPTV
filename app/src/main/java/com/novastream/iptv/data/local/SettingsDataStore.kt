package com.novastream.iptv.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "novastream_settings")

enum class AppLanguage(val code: String) {
    ARABIC("ar"),
    ENGLISH("en")
}

enum class AspectRatioMode(val id: String) {
    FIT("fit"),
    FILL("fill"),
    ZOOM("zoom")
}

data class UserSettings(
    val language: AppLanguage = AppLanguage.ARABIC,
    val liveStreamFormat: String = "m3u8", // "m3u8" or "ts"
    val defaultAspectRatio: AspectRatioMode = AspectRatioMode.FIT,
    val parentalEnabled: Boolean = false,
    val parentalPin: String = "0000",
    val lockedCategoryIds: Set<String> = emptySet(),
    // Prayer Times / Adhan Settings
    val adhanEnabled: Boolean = true,
    val adhanClosePlayer: Boolean = true,
    val adhanPlayAudio: Boolean = true,
    val prayerCity: String = "Cairo",
    val prayerCountry: String = "Egypt",
    val prayerMethod: Int = 5 // 5 = Egyptian General Authority of Survey
)

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val LIVE_FORMAT = stringPreferencesKey("live_format")
        val ASPECT_RATIO = stringPreferencesKey("aspect_ratio")
        val PARENTAL_ENABLED = booleanPreferencesKey("parental_enabled")
        val PARENTAL_PIN = stringPreferencesKey("parental_pin")
        val LOCKED_CATEGORIES = stringSetPreferencesKey("locked_categories")
        val ADHAN_ENABLED = booleanPreferencesKey("adhan_enabled")
        val ADHAN_CLOSE_PLAYER = booleanPreferencesKey("adhan_close_player")
        val ADHAN_PLAY_AUDIO = booleanPreferencesKey("adhan_play_audio")
        val PRAYER_CITY = stringPreferencesKey("prayer_city")
        val PRAYER_COUNTRY = stringPreferencesKey("prayer_country")
        val PRAYER_METHOD = intPreferencesKey("prayer_method")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val langCode = prefs[Keys.LANGUAGE] ?: AppLanguage.ARABIC.code
        val aspectId = prefs[Keys.ASPECT_RATIO] ?: AspectRatioMode.FIT.id
        UserSettings(
            language = AppLanguage.entries.firstOrNull { it.code == langCode } ?: AppLanguage.ARABIC,
            liveStreamFormat = prefs[Keys.LIVE_FORMAT] ?: "m3u8",
            defaultAspectRatio = AspectRatioMode.entries.firstOrNull { it.id == aspectId } ?: AspectRatioMode.FIT,
            parentalEnabled = prefs[Keys.PARENTAL_ENABLED] ?: false,
            parentalPin = prefs[Keys.PARENTAL_PIN] ?: "0000",
            lockedCategoryIds = prefs[Keys.LOCKED_CATEGORIES] ?: emptySet(),
            adhanEnabled = prefs[Keys.ADHAN_ENABLED] ?: true,
            adhanClosePlayer = prefs[Keys.ADHAN_CLOSE_PLAYER] ?: true,
            adhanPlayAudio = prefs[Keys.ADHAN_PLAY_AUDIO] ?: true,
            prayerCity = prefs[Keys.PRAYER_CITY] ?: "Cairo",
            prayerCountry = prefs[Keys.PRAYER_COUNTRY] ?: "Egypt",
            prayerMethod = prefs[Keys.PRAYER_METHOD] ?: 5
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setLiveStreamFormat(format: String) {
        context.dataStore.edit { it[Keys.LIVE_FORMAT] = format }
    }

    suspend fun setDefaultAspectRatio(mode: AspectRatioMode) {
        context.dataStore.edit { it[Keys.ASPECT_RATIO] = mode.id }
    }

    suspend fun setParentalControl(enabled: Boolean, pin: String) {
        context.dataStore.edit {
            it[Keys.PARENTAL_ENABLED] = enabled
            it[Keys.PARENTAL_PIN] = pin
        }
    }

    suspend fun toggleLockedCategory(categoryId: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.LOCKED_CATEGORIES]?.toMutableSet() ?: mutableSetOf()
            if (current.contains(categoryId)) current.remove(categoryId) else current.add(categoryId)
            prefs[Keys.LOCKED_CATEGORIES] = current
        }
    }

    suspend fun setAdhanSettings(
        enabled: Boolean,
        closePlayer: Boolean,
        playAudio: Boolean,
        city: String,
        country: String,
        method: Int
    ) {
        context.dataStore.edit {
            it[Keys.ADHAN_ENABLED] = enabled
            it[Keys.ADHAN_CLOSE_PLAYER] = closePlayer
            it[Keys.ADHAN_PLAY_AUDIO] = playAudio
            it[Keys.PRAYER_CITY] = city.trim().ifBlank { "Cairo" }
            it[Keys.PRAYER_COUNTRY] = country.trim().ifBlank { "Egypt" }
            it[Keys.PRAYER_METHOD] = method
        }
    }
}
