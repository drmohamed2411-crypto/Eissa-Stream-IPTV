package com.novastream.iptv.data.repository

import com.novastream.iptv.data.local.AppDatabase
import com.novastream.iptv.data.local.FavoriteEntity
import com.novastream.iptv.data.local.SettingsDataStore
import com.novastream.iptv.data.local.WatchHistoryEntity
import com.novastream.iptv.data.local.XtreamAccountEntity
import com.novastream.iptv.data.remote.XtreamApiService
import com.novastream.iptv.data.remote.XtreamCategory
import com.novastream.iptv.data.remote.XtreamClient
import com.novastream.iptv.data.remote.XtreamEpgListing
import com.novastream.iptv.data.remote.XtreamLiveStream
import com.novastream.iptv.data.remote.XtreamSeries
import com.novastream.iptv.data.remote.XtreamSeriesInfoResponse
import com.novastream.iptv.data.remote.XtreamVodInfoResponse
import com.novastream.iptv.data.remote.XtreamVodStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class IptvRepository(
    private val db: AppDatabase,
    val settings: SettingsDataStore,
    private val api: XtreamApiService = XtreamClient.api
) {
    private val accountDao = db.accountDao()
    private val favoriteDao = db.favoriteDao()
    private val historyDao = db.watchHistoryDao()

    fun observeAccounts(): Flow<List<XtreamAccountEntity>> = accountDao.observeAll()
    fun observeActiveAccount(): Flow<XtreamAccountEntity?> = accountDao.observeActive()
    fun observeFavorites(accountId: Long): Flow<List<FavoriteEntity>> = favoriteDao.observeForAccount(accountId)
    fun observeWatchHistory(accountId: Long): Flow<List<WatchHistoryEntity>> = historyDao.observeForAccount(accountId)

    suspend fun addAndAuthenticateAccount(
        profileName: String,
        rawServerUrl: String,
        username: String,
        password: String
    ): Result<XtreamAccountEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUser = username.trim()
            val cleanPass = password.trim()
            var normalizedUrl = XtreamClient.normalizeServerUrl(rawServerUrl)
            require(normalizedUrl.isNotBlank()) { "Server URL is required" }

            var response = try {
                api.authenticate(XtreamClient.playerApiUrl(normalizedUrl), cleanUser, cleanPass)
            } catch (firstErr: Exception) {
                // Auto-try HTTPS if user entered HTTP (or vice versa) when no custom port is specified
                val altUrl = when {
                    normalizedUrl.startsWith("http://", ignoreCase = true) ->
                        "https://" + normalizedUrl.removePrefix("http://")
                    normalizedUrl.startsWith("https://", ignoreCase = true) ->
                        "http://" + normalizedUrl.removePrefix("https://")
                    else -> null
                }
                if (altUrl != null) {
                    try {
                        val altResp = api.authenticate(XtreamClient.playerApiUrl(altUrl), cleanUser, cleanPass)
                        normalizedUrl = altUrl
                        altResp
                    } catch (_: Exception) {
                        val msg = firstErr.message.orEmpty()
                        if (msg.contains("404")) {
                            throw IllegalStateException("HTTP 404 — تأكد من رابط السيرفر/البورت وصحة اسم المستخدم وكلمة المرور (اضغط 👁 للمراجعة)")
                        }
                        throw firstErr
                    }
                } else {
                    throw firstErr
                }
            }

            val userInfo = response.userInfo
                ?: throw IllegalStateException("Invalid response from Xtream server")
            if (userInfo.auth != 1) {
                throw IllegalStateException(userInfo.message ?: "بيانات الدخول غير صحيحة (راجع اسم المستخدم وكلمة المرور)")
            }

            val entity = XtreamAccountEntity(
                profileName = profileName.trim().ifBlank { cleanUser },
                serverUrl = normalizedUrl,
                username = cleanUser,
                password = cleanPass,
                status = userInfo.status ?: "Active",
                expDate = formatEpoch(userInfo.expDate),
                activeCons = userInfo.activeCons ?: "0",
                maxConnections = userInfo.maxConnections ?: "1",
                isActive = true
            )
            accountDao.clearActiveFlags()
            val newId = accountDao.insert(entity)
            entity.copy(id = newId)
        }
    }

    suspend fun refreshAccountStatus(account: XtreamAccountEntity): Result<XtreamAccountEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val response = api.authenticate(
                    XtreamClient.playerApiUrl(account.serverUrl),
                    account.username,
                    account.password
                )
                val info = response.userInfo ?: return@runCatching account
                val updated = account.copy(
                    status = info.status ?: account.status,
                    expDate = formatEpoch(info.expDate).ifBlank { account.expDate },
                    activeCons = info.activeCons ?: account.activeCons,
                    maxConnections = info.maxConnections ?: account.maxConnections
                )
                accountDao.update(updated)
                updated
            }
        }

    suspend fun switchAccount(accountId: Long) = withContext(Dispatchers.IO) {
        accountDao.setActiveAccount(accountId)
    }

    suspend fun deleteAccount(accountId: Long) = withContext(Dispatchers.IO) {
        favoriteDao.deleteForAccount(accountId)
        historyDao.deleteForAccount(accountId)
        accountDao.deleteById(accountId)
    }

    suspend fun fetchLiveCategories(account: XtreamAccountEntity): Result<List<XtreamCategory>> =
        withContext(Dispatchers.IO) {
            runCatching {
                api.getLiveCategories(
                    XtreamClient.playerApiUrl(account.serverUrl),
                    account.username,
                    account.password
                )
            }
        }

    suspend fun fetchLiveStreams(account: XtreamAccountEntity): Result<List<XtreamLiveStream>> =
        withContext(Dispatchers.IO) {
            runCatching {
                api.getLiveStreams(
                    XtreamClient.playerApiUrl(account.serverUrl),
                    account.username,
                    account.password
                )
            }
        }

    suspend fun fetchVodCategories(account: XtreamAccountEntity): Result<List<XtreamCategory>> =
        withContext(Dispatchers.IO) {
            runCatching {
                api.getVodCategories(
                    XtreamClient.playerApiUrl(account.serverUrl),
                    account.username,
                    account.password
                )
            }
        }

    suspend fun fetchVodStreams(account: XtreamAccountEntity): Result<List<XtreamVodStream>> =
        withContext(Dispatchers.IO) {
            runCatching {
                api.getVodStreams(
                    XtreamClient.playerApiUrl(account.serverUrl),
                    account.username,
                    account.password
                )
            }
        }

    suspend fun fetchVodInfo(account: XtreamAccountEntity, vodId: Int): Result<XtreamVodInfoResponse> =
        withContext(Dispatchers.IO) {
            runCatching {
                api.getVodInfo(
                    XtreamClient.playerApiUrl(account.serverUrl),
                    account.username,
                    account.password,
                    vodId = vodId
                )
            }
        }

    suspend fun fetchSeriesCategories(account: XtreamAccountEntity): Result<List<XtreamCategory>> =
        withContext(Dispatchers.IO) {
            runCatching {
                api.getSeriesCategories(
                    XtreamClient.playerApiUrl(account.serverUrl),
                    account.username,
                    account.password
                )
            }
        }

    suspend fun fetchSeries(account: XtreamAccountEntity): Result<List<XtreamSeries>> =
        withContext(Dispatchers.IO) {
            runCatching {
                api.getSeries(
                    XtreamClient.playerApiUrl(account.serverUrl),
                    account.username,
                    account.password
                )
            }
        }

    suspend fun fetchSeriesInfo(account: XtreamAccountEntity, seriesId: Int): Result<XtreamSeriesInfoResponse> =
        withContext(Dispatchers.IO) {
            runCatching {
                api.getSeriesInfo(
                    XtreamClient.playerApiUrl(account.serverUrl),
                    account.username,
                    account.password,
                    seriesId = seriesId
                )
            }
        }

    suspend fun fetchShortEpg(account: XtreamAccountEntity, streamId: Int): Result<List<XtreamEpgListing>> =
        withContext(Dispatchers.IO) {
            runCatching {
                api.getShortEpg(
                    XtreamClient.playerApiUrl(account.serverUrl),
                    account.username,
                    account.password,
                    streamId = streamId
                ).epgListings.orEmpty()
            }
        }

    suspend fun toggleFavorite(entity: FavoriteEntity): Boolean = withContext(Dispatchers.IO) {
        val exists = favoriteDao.isFavorite(entity.accountId, entity.itemId, entity.contentType)
        if (exists) {
            favoriteDao.remove(entity.accountId, entity.itemId, entity.contentType)
            false
        } else {
            favoriteDao.upsert(entity)
            true
        }
    }

    suspend fun saveWatchProgress(entry: WatchHistoryEntity) = withContext(Dispatchers.IO) {
        historyDao.upsert(entry)
    }

    suspend fun getWatchHistoryItem(accountId: Long, itemId: String, contentType: String): WatchHistoryEntity? =
        withContext(Dispatchers.IO) {
            historyDao.findItem(accountId, itemId, contentType)
        }

    suspend fun removeWatchHistoryItem(accountId: Long, itemId: String, contentType: String) =
        withContext(Dispatchers.IO) {
            historyDao.remove(accountId, itemId, contentType)
        }

    companion object {
        fun formatEpoch(rawEpoch: String?): String {
            val sec = rawEpoch?.toLongOrNull() ?: return "Unlimited"
            if (sec <= 0L) return "Unlimited"
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            return sdf.format(Date(sec * 1000L))
        }
    }
}
