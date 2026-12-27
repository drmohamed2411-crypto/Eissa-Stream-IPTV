package com.novastream.iptv.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.novastream.iptv.NovaStreamApp
import com.novastream.iptv.data.local.AppLanguage
import com.novastream.iptv.data.local.AspectRatioMode
import com.novastream.iptv.data.local.ContentType
import com.novastream.iptv.data.local.FavoriteEntity
import com.novastream.iptv.data.local.UserSettings
import com.novastream.iptv.data.local.WatchHistoryEntity
import com.novastream.iptv.data.local.XtreamAccountEntity
import com.novastream.iptv.data.prayer.PrayerName
import com.novastream.iptv.data.prayer.PrayerSchedule
import com.novastream.iptv.data.prayer.PrayerTimesRepository
import com.novastream.iptv.data.remote.XtreamCategory
import com.novastream.iptv.data.remote.XtreamClient
import com.novastream.iptv.data.remote.XtreamEpgListing
import com.novastream.iptv.data.remote.XtreamLiveStream
import com.novastream.iptv.data.remote.XtreamSeries
import com.novastream.iptv.data.remote.XtreamSeriesInfoResponse
import com.novastream.iptv.data.remote.XtreamVodInfoResponse
import com.novastream.iptv.data.remote.XtreamVodStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

enum class MainSection {
    HOME, LIVE, MOVIES, SERIES, YOUTUBE, FAVORITES, ACCOUNTS, SETTINGS
}

data class ActivePlayback(
    val streamUrl: String,
    val title: String,
    val subtitle: String = "",
    val contentType: String,
    val itemId: String,
    val posterUrl: String = "",
    val startPositionMs: Long = 0L,
    val liveChannelIndex: Int = -1,
    val liveChannelList: List<XtreamLiveStream> = emptyList(),
    val seriesId: Int = 0,
    val seasonNumber: Int = 0,
    val episodeNumber: Int = 0
)

data class AdhanAlertState(
    val prayerName: PrayerName,
    val timeString: String,
    val isTest: Boolean = false
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = (application as NovaStreamApp).repository

    val settings: StateFlow<UserSettings> = repo.settings.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings())

    val accounts: StateFlow<List<XtreamAccountEntity>> = repo.observeAccounts()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeAccount: StateFlow<XtreamAccountEntity?> = repo.observeActiveAccount()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val favorites: StateFlow<List<FavoriteEntity>> = activeAccount
        .flatMapLatest { acc -> if (acc != null) repo.observeFavorites(acc.id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val watchHistory: StateFlow<List<WatchHistoryEntity>> = activeAccount
        .flatMapLatest { acc -> if (acc != null) repo.observeWatchHistory(acc.id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // Navigation & section state
    private val _selectedSection = MutableStateFlow(MainSection.HOME)
    val selectedSection: StateFlow<MainSection> = _selectedSection.asStateFlow()

    // Content state
    private val _liveCategories = MutableStateFlow<List<XtreamCategory>>(emptyList())
    val liveCategories: StateFlow<List<XtreamCategory>> = _liveCategories.asStateFlow()

    private val _liveStreams = MutableStateFlow<List<XtreamLiveStream>>(emptyList())
    val liveStreams: StateFlow<List<XtreamLiveStream>> = _liveStreams.asStateFlow()

    private val _liveByCategory = MutableStateFlow<Map<String, List<XtreamLiveStream>>>(emptyMap())
    val liveByCategory: StateFlow<Map<String, List<XtreamLiveStream>>> = _liveByCategory.asStateFlow()

    private val _vodCategories = MutableStateFlow<List<XtreamCategory>>(emptyList())
    val vodCategories: StateFlow<List<XtreamCategory>> = _vodCategories.asStateFlow()

    private val _vodStreams = MutableStateFlow<List<XtreamVodStream>>(emptyList())
    val vodStreams: StateFlow<List<XtreamVodStream>> = _vodStreams.asStateFlow()

    private val _vodByCategory = MutableStateFlow<Map<String, List<XtreamVodStream>>>(emptyMap())
    val vodByCategory: StateFlow<Map<String, List<XtreamVodStream>>> = _vodByCategory.asStateFlow()

    private val _seriesCategories = MutableStateFlow<List<XtreamCategory>>(emptyList())
    val seriesCategories: StateFlow<List<XtreamCategory>> = _seriesCategories.asStateFlow()

    private val _seriesList = MutableStateFlow<List<XtreamSeries>>(emptyList())
    val seriesList: StateFlow<List<XtreamSeries>> = _seriesList.asStateFlow()

    private val _seriesByCategory = MutableStateFlow<Map<String, List<XtreamSeries>>>(emptyMap())
    val seriesByCategory: StateFlow<Map<String, List<XtreamSeries>>> = _seriesByCategory.asStateFlow()

    private val _isLoadingContent = MutableStateFlow(false)
    val isLoadingContent: StateFlow<Boolean> = _isLoadingContent.asStateFlow()

    private val _contentError = MutableStateFlow<String?>(null)
    val contentError: StateFlow<String?> = _contentError.asStateFlow()

    // EPG cache keyed by streamId
    private val _epgCache = MutableStateFlow<Map<Int, List<XtreamEpgListing>>>(emptyMap())
    val epgCache: StateFlow<Map<Int, List<XtreamEpgListing>>> = _epgCache.asStateFlow()

    private var epgFetchJob: Job? = null

    // Details selection
    private val _selectedVod = MutableStateFlow<XtreamVodStream?>(null)
    val selectedVod: StateFlow<XtreamVodStream?> = _selectedVod.asStateFlow()

    private val _selectedVodInfo = MutableStateFlow<XtreamVodInfoResponse?>(null)
    val selectedVodInfo: StateFlow<XtreamVodInfoResponse?> = _selectedVodInfo.asStateFlow()

    private val _selectedSeries = MutableStateFlow<XtreamSeries?>(null)
    val selectedSeries: StateFlow<XtreamSeries?> = _selectedSeries.asStateFlow()

    private val _selectedSeriesInfo = MutableStateFlow<XtreamSeriesInfoResponse?>(null)
    val selectedSeriesInfo: StateFlow<XtreamSeriesInfoResponse?> = _selectedSeriesInfo.asStateFlow()

    // Active fullscreen Media3 playback
    private val _activePlayback = MutableStateFlow<ActivePlayback?>(null)
    val activePlayback: StateFlow<ActivePlayback?> = _activePlayback.asStateFlow()

    // Parental PIN temporary unlock for current session
    private val _parentalUnlocked = MutableStateFlow(false)
    val parentalUnlocked: StateFlow<Boolean> = _parentalUnlocked.asStateFlow()

    // Prayer times & Adhan state
    private val _prayerSchedule = MutableStateFlow<PrayerSchedule?>(null)
    val prayerSchedule: StateFlow<PrayerSchedule?> = _prayerSchedule.asStateFlow()

    private val _activeAdhanAlert = MutableStateFlow<AdhanAlertState?>(null)
    val activeAdhanAlert: StateFlow<AdhanAlertState?> = _activeAdhanAlert.asStateFlow()

    // Signal to pause YouTube when Adhan triggers
    private val _youtubeForcePaused = MutableStateFlow(false)
    val youtubeForcePaused: StateFlow<Boolean> = _youtubeForcePaused.asStateFlow()

    private var lastLoadedAccountId: Long? = null
    private var lastTriggeredPrayerKey: String? = null

    init {
        // Auto-load content whenever active account changes
        viewModelScope.launch {
            activeAccount.collect { acc ->
                if (acc != null && acc.id != lastLoadedAccountId) {
                    lastLoadedAccountId = acc.id
                    loadAllContent(acc)
                } else if (acc == null) {
                    lastLoadedAccountId = null
                    clearContent()
                }
            }
        }

        // Auto-fetch prayer times when city/country/method changes
        viewModelScope.launch {
            settings.collect { s ->
                val current = _prayerSchedule.value
                if (current == null ||
                    !current.city.equals(s.prayerCity, ignoreCase = true) ||
                    !current.country.equals(s.prayerCountry, ignoreCase = true)
                ) {
                    fetchPrayerTimes(s.prayerCity, s.prayerCountry, s.prayerMethod)
                }
            }
        }

        // Background ticker checking every 15 seconds if Adhan time has arrived
        viewModelScope.launch {
            while (isActive) {
                checkPrayerTimeNow()
                delay(15_000L)
            }
        }
    }

    fun selectSection(section: MainSection) {
        _selectedSection.value = section
        _selectedVod.value = null
        _selectedSeries.value = null
    }

    private fun clearContent() {
        _liveCategories.value = emptyList()
        _liveStreams.value = emptyList()
        _liveByCategory.value = emptyMap()
        _vodCategories.value = emptyList()
        _vodStreams.value = emptyList()
        _vodByCategory.value = emptyMap()
        _seriesCategories.value = emptyList()
        _seriesList.value = emptyList()
        _seriesByCategory.value = emptyMap()
        _epgCache.value = emptyMap()
    }

    fun refreshAllContent() {
        val acc = activeAccount.value ?: return
        loadAllContent(acc)
    }

    private fun loadAllContent(account: XtreamAccountEntity) {
        viewModelScope.launch {
            _isLoadingContent.value = true
            _contentError.value = null
            try {
                // Fetch all 6 Xtream endpoints concurrently on IO dispatcher
                val liveCatsDeferred = async(Dispatchers.IO) { repo.fetchLiveCategories(account) }
                val liveStreamsDeferred = async(Dispatchers.IO) { repo.fetchLiveStreams(account) }
                val vodCatsDeferred = async(Dispatchers.IO) { repo.fetchVodCategories(account) }
                val vodStreamsDeferred = async(Dispatchers.IO) { repo.fetchVodStreams(account) }
                val seriesCatsDeferred = async(Dispatchers.IO) { repo.fetchSeriesCategories(account) }
                val seriesDeferred = async(Dispatchers.IO) { repo.fetchSeries(account) }

                val liveCatsRes = liveCatsDeferred.await()
                val liveStreamsRes = liveStreamsDeferred.await()
                val vodCatsRes = vodCatsDeferred.await()
                val vodStreamsRes = vodStreamsDeferred.await()
                val seriesCatsRes = seriesCatsDeferred.await()
                val seriesRes = seriesDeferred.await()

                val liveList = liveStreamsRes.getOrDefault(emptyList())
                val vodList = vodStreamsRes.getOrDefault(emptyList())
                val serList = seriesRes.getOrDefault(emptyList())

                // Pre-group by category on background Default dispatcher so category switching is 0ms O(1)
                val (liveGrouped, vodGrouped, seriesGrouped) = withContext(Dispatchers.Default) {
                    Triple(
                        liveList.groupBy { it.categoryId.orEmpty() },
                        vodList.groupBy { it.categoryId.orEmpty() },
                        serList.groupBy { it.categoryId.orEmpty() }
                    )
                }

                _liveCategories.value = liveCatsRes.getOrDefault(emptyList())
                _liveStreams.value = liveList
                _liveByCategory.value = liveGrouped
                _vodCategories.value = vodCatsRes.getOrDefault(emptyList())
                _vodStreams.value = vodList
                _vodByCategory.value = vodGrouped
                _seriesCategories.value = seriesCatsRes.getOrDefault(emptyList())
                _seriesList.value = serList
                _seriesByCategory.value = seriesGrouped

                if (liveStreamsRes.isFailure && vodStreamsRes.isFailure && seriesRes.isFailure) {
                    _contentError.value = liveStreamsRes.exceptionOrNull()?.message
                        ?: "Failed to load content from Xtream server"
                }
                repo.refreshAccountStatus(account)
            } catch (e: Exception) {
                _contentError.value = e.message ?: "Network error"
            } finally {
                _isLoadingContent.value = false
            }
        }
    }

    /**
     * Debounced EPG fetch so fast D-Pad scrolling through Live channels does not spam HTTP requests.
     */
    fun fetchEpgForChannel(streamId: Int, immediate: Boolean = false) {
        val acc = activeAccount.value ?: return
        if (_epgCache.value.containsKey(streamId)) return
        epgFetchJob?.cancel()
        epgFetchJob = viewModelScope.launch {
            if (!immediate) delay(350L)
            repo.fetchShortEpg(acc, streamId).onSuccess { list ->
                _epgCache.value = _epgCache.value + (streamId to list)
            }
        }
    }

    fun addAccount(
        profileName: String,
        serverUrl: String,
        username: String,
        password: String,
        onResult: (Result<XtreamAccountEntity>) -> Unit
    ) {
        viewModelScope.launch {
            val res = repo.addAndAuthenticateAccount(profileName, serverUrl, username, password)
            onResult(res)
        }
    }

    fun switchAccount(accountId: Long) {
        viewModelScope.launch {
            repo.switchAccount(accountId)
        }
    }

    fun deleteAccount(accountId: Long) {
        viewModelScope.launch {
            repo.deleteAccount(accountId)
        }
    }

    fun openVodDetails(vod: XtreamVodStream) {
        _selectedVod.value = vod
        _selectedVodInfo.value = null
        val acc = activeAccount.value ?: return
        viewModelScope.launch {
            repo.fetchVodInfo(acc, vod.streamId).onSuccess {
                _selectedVodInfo.value = it
            }
        }
    }

    fun closeVodDetails() {
        _selectedVod.value = null
        _selectedVodInfo.value = null
    }

    fun openSeriesDetails(series: XtreamSeries) {
        _selectedSeries.value = series
        _selectedSeriesInfo.value = null
        val acc = activeAccount.value ?: return
        viewModelScope.launch {
            repo.fetchSeriesInfo(acc, series.seriesId).onSuccess {
                _selectedSeriesInfo.value = it
            }
        }
    }

    fun closeSeriesDetails() {
        _selectedSeries.value = null
        _selectedSeriesInfo.value = null
    }

    fun playLiveChannel(channel: XtreamLiveStream, channelList: List<XtreamLiveStream>) {
        val acc = activeAccount.value ?: return
        val format = settings.value.liveStreamFormat
        val url = XtreamClient.buildLiveUrl(acc.serverUrl, acc.username, acc.password, channel.streamId, format)
        val idx = channelList.indexOfFirst { it.streamId == channel.streamId }
        fetchEpgForChannel(channel.streamId)
        _activePlayback.value = ActivePlayback(
            streamUrl = url,
            title = channel.name,
            subtitle = "LIVE",
            contentType = ContentType.LIVE,
            itemId = channel.streamId.toString(),
            posterUrl = channel.streamIcon.orEmpty(),
            liveChannelIndex = idx,
            liveChannelList = channelList
        )
        viewModelScope.launch {
            repo.saveWatchProgress(
                WatchHistoryEntity(
                    accountId = acc.id,
                    itemId = channel.streamId.toString(),
                    contentType = ContentType.LIVE,
                    title = channel.name,
                    subtitle = "LIVE",
                    posterUrl = channel.streamIcon.orEmpty(),
                    streamUrl = url
                )
            )
        }
    }

    fun playVod(vod: XtreamVodStream, startFromBeginning: Boolean = false) {
        val acc = activeAccount.value ?: return
        val url = XtreamClient.buildVodUrl(acc.serverUrl, acc.username, acc.password, vod.streamId, vod.containerExtension)
        viewModelScope.launch {
            val saved = if (startFromBeginning) null else repo.getWatchHistoryItem(acc.id, vod.streamId.toString(), ContentType.VOD)
            val resumeMs = if (saved != null && saved.positionMs > 2000L && saved.progressFraction() < 0.95f) {
                saved.positionMs
            } else 0L
            _activePlayback.value = ActivePlayback(
                streamUrl = url,
                title = vod.name,
                subtitle = vod.rating?.takeIf { it.isNotBlank() }?.let { "★ $it" }.orEmpty(),
                contentType = ContentType.VOD,
                itemId = vod.streamId.toString(),
                posterUrl = vod.streamIcon.orEmpty(),
                startPositionMs = resumeMs
            )
        }
    }

    fun playEpisode(
        series: XtreamSeries,
        seasonNumber: Int,
        episodeId: String,
        episodeNum: Int,
        episodeTitle: String,
        extension: String?,
        poster: String?,
        startFromBeginning: Boolean = false
    ) {
        val acc = activeAccount.value ?: return
        val url = XtreamClient.buildSeriesEpisodeUrl(acc.serverUrl, acc.username, acc.password, episodeId, extension)
        viewModelScope.launch {
            val saved = if (startFromBeginning) null else repo.getWatchHistoryItem(acc.id, episodeId, ContentType.SERIES)
            val resumeMs = if (saved != null && saved.positionMs > 2000L && saved.progressFraction() < 0.95f) {
                saved.positionMs
            } else 0L
            _activePlayback.value = ActivePlayback(
                streamUrl = url,
                title = "${series.name} - S${seasonNumber}E${episodeNum}",
                subtitle = episodeTitle,
                contentType = ContentType.SERIES,
                itemId = episodeId,
                posterUrl = poster ?: series.cover.orEmpty(),
                startPositionMs = resumeMs,
                seriesId = series.seriesId,
                seasonNumber = seasonNumber,
                episodeNumber = episodeNum
            )
        }
    }

    fun resumeHistoryItem(item: WatchHistoryEntity) {
        if (item.contentType == ContentType.LIVE) {
            val found = _liveStreams.value.firstOrNull { it.streamId.toString() == item.itemId }
            if (found != null) {
                playLiveChannel(found, _liveStreams.value)
                return
            }
        }
        _activePlayback.value = ActivePlayback(
            streamUrl = item.streamUrl,
            title = item.title,
            subtitle = item.subtitle,
            contentType = item.contentType,
            itemId = item.itemId,
            posterUrl = item.posterUrl,
            startPositionMs = if (item.contentType == ContentType.LIVE) 0L else item.positionMs,
            seriesId = item.seriesId,
            seasonNumber = item.seasonNumber,
            episodeNumber = item.episodeNumber
        )
    }

    fun savePlaybackProgress(playback: ActivePlayback, positionMs: Long, durationMs: Long) {
        val acc = activeAccount.value ?: return
        if (playback.contentType == ContentType.LIVE) return
        viewModelScope.launch {
            repo.saveWatchProgress(
                WatchHistoryEntity(
                    accountId = acc.id,
                    itemId = playback.itemId,
                    contentType = playback.contentType,
                    title = playback.title,
                    subtitle = playback.subtitle,
                    posterUrl = playback.posterUrl,
                    streamUrl = playback.streamUrl,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    seriesId = playback.seriesId,
                    seasonNumber = playback.seasonNumber,
                    episodeNumber = playback.episodeNumber
                )
            )
        }
    }

    fun closePlayer() {
        _activePlayback.value = null
    }

    fun toggleFavorite(
        itemId: String,
        contentType: String,
        name: String,
        iconUrl: String,
        categoryId: String = "",
        extraExtension: String = ""
    ) {
        val acc = activeAccount.value ?: return
        viewModelScope.launch {
            repo.toggleFavorite(
                FavoriteEntity(
                    accountId = acc.id,
                    itemId = itemId,
                    contentType = contentType,
                    name = name,
                    iconUrl = iconUrl,
                    categoryId = categoryId,
                    extraExtension = extraExtension
                )
            )
        }
    }

    fun isFavorite(itemId: String, contentType: String): Boolean {
        return favorites.value.any { it.itemId == itemId && it.contentType == contentType }
    }

    // Settings updates
    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { repo.settings.setLanguage(language) }
    }

    fun setLiveStreamFormat(format: String) {
        viewModelScope.launch { repo.settings.setLiveStreamFormat(format) }
    }

    fun setDefaultAspectRatio(mode: AspectRatioMode) {
        viewModelScope.launch { repo.settings.setDefaultAspectRatio(mode) }
    }

    fun setParentalControl(enabled: Boolean, pin: String) {
        viewModelScope.launch { repo.settings.setParentalControl(enabled, pin) }
        if (!enabled) _parentalUnlocked.value = false
    }

    fun toggleLockedCategory(categoryId: String) {
        viewModelScope.launch { repo.settings.toggleLockedCategory(categoryId) }
    }

    fun isCategoryLocked(categoryId: String, categoryName: String): Boolean {
        val s = settings.value
        if (!s.parentalEnabled || _parentalUnlocked.value) return false
        if (s.lockedCategoryIds.contains(categoryId)) return true
        val lower = categoryName.lowercase()
        return lower.contains("adult") || lower.contains("18+") || lower.contains("xxx") || lower.contains("for adults")
    }

    fun verifyParentalPin(pin: String): Boolean {
        val ok = pin == settings.value.parentalPin
        if (ok) _parentalUnlocked.value = true
        return ok
    }

    // Prayer Times & Auto-Adhan
    fun fetchPrayerTimes(city: String, country: String, method: Int) {
        viewModelScope.launch {
            PrayerTimesRepository.fetchTodaySchedule(city, country, method).onSuccess {
                _prayerSchedule.value = it
            }
        }
    }

    fun updateAdhanSettings(
        enabled: Boolean,
        closePlayer: Boolean,
        playAudio: Boolean,
        city: String,
        country: String,
        method: Int
    ) {
        viewModelScope.launch {
            repo.settings.setAdhanSettings(enabled, closePlayer, playAudio, city, country, method)
            fetchPrayerTimes(city, country, method)
        }
    }

    private fun checkPrayerTimeNow() {
        val s = settings.value
        if (!s.adhanEnabled) return
        val schedule = _prayerSchedule.value ?: return
        val now = Calendar.getInstance()
        val matched = schedule.matchingPrayerNow(now) ?: return
        val dayKey = "${now.get(Calendar.YEAR)}-${now.get(Calendar.DAY_OF_YEAR)}-${matched.key}"
        if (dayKey == lastTriggeredPrayerKey) return
        lastTriggeredPrayerKey = dayKey

        triggerAdhan(
            prayer = matched,
            timeString = schedule.times[matched].orEmpty(),
            isTest = false
        )
    }

    fun triggerTestAdhan() {
        val next = _prayerSchedule.value?.nextPrayer()?.first ?: PrayerName.MAGHRIB
        val time = _prayerSchedule.value?.times?.get(next) ?: "18:00"
        triggerAdhan(next, time, isTest = true)
    }

    private fun triggerAdhan(prayer: PrayerName, timeString: String, isTest: Boolean) {
        if (settings.value.adhanClosePlayer) {
            // Immediately close active IPTV playback and force-pause YouTube!
            _activePlayback.value = null
            _youtubeForcePaused.value = true
        }
        _activeAdhanAlert.value = AdhanAlertState(
            prayerName = prayer,
            timeString = timeString,
            isTest = isTest
        )
    }

    fun dismissAdhanAlert() {
        _activeAdhanAlert.value = null
        _youtubeForcePaused.value = false
    }
}
