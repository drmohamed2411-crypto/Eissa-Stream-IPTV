package com.novastream.iptv.data.remote

import android.util.Base64
import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName

data class XtreamAuthResponse(
    @SerializedName("user_info") val userInfo: XtreamUserInfo? = null,
    @SerializedName("server_info") val serverInfo: XtreamServerInfo? = null
)

data class XtreamUserInfo(
    val username: String? = null,
    val password: String? = null,
    val message: String? = null,
    val auth: Int? = null,
    val status: String? = null,
    @SerializedName("exp_date") val expDate: String? = null,
    @SerializedName("is_trial") val isTrial: String? = null,
    @SerializedName("active_cons") val activeCons: String? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("max_connections") val maxConnections: String? = null
)

data class XtreamServerInfo(
    val url: String? = null,
    val port: String? = null,
    @SerializedName("https_port") val httpsPort: String? = null,
    @SerializedName("server_protocol") val serverProtocol: String? = null,
    val timezone: String? = null
)

data class XtreamCategory(
    @SerializedName("category_id") val categoryId: String = "",
    @SerializedName("category_name") val categoryName: String = "",
    @SerializedName("parent_id") val parentId: Int = 0
)

data class XtreamLiveStream(
    val num: Int? = null,
    val name: String = "",
    @SerializedName("stream_type") val streamType: String? = null,
    @SerializedName("stream_id") val streamId: Int = 0,
    @SerializedName("stream_icon") val streamIcon: String? = null,
    @SerializedName("epg_channel_id") val epgChannelId: String? = null,
    val added: String? = null,
    @SerializedName("category_id") val categoryId: String? = null,
    @SerializedName("tv_archive") val tvArchive: Int? = null
)

data class XtreamVodStream(
    val num: Int? = null,
    val name: String = "",
    @SerializedName("stream_type") val streamType: String? = null,
    @SerializedName("stream_id") val streamId: Int = 0,
    @SerializedName("stream_icon") val streamIcon: String? = null,
    val rating: String? = null,
    @SerializedName("rating_5based") val rating5Based: JsonElement? = null,
    val added: String? = null,
    @SerializedName("category_id") val categoryId: String? = null,
    @SerializedName("container_extension") val containerExtension: String? = "mp4"
)

data class XtreamVodInfoResponse(
    val info: XtreamVodInfo? = null,
    @SerializedName("movie_data") val movieData: XtreamMovieData? = null
)

data class XtreamVodInfo(
    @SerializedName("movie_image") val movieImage: String? = null,
    @SerializedName("backdrop_path") val backdropPath: JsonElement? = null,
    val plot: String? = null,
    val cast: String? = null,
    val director: String? = null,
    val genre: String? = null,
    @SerializedName("releasedate") val releaseDate: String? = null,
    val duration: String? = null,
    val rating: String? = null,
    @SerializedName("youtube_trailer") val youtubeTrailer: String? = null
) {
    fun firstBackdrop(): String? {
        val el = backdropPath ?: return movieImage
        return when {
            el.isJsonArray && el.asJsonArray.size() > 0 -> el.asJsonArray[0]?.asString
            el.isJsonPrimitive -> el.asString
            else -> movieImage
        }
    }
}

data class XtreamMovieData(
    @SerializedName("stream_id") val streamId: Int? = null,
    val name: String? = null,
    @SerializedName("container_extension") val containerExtension: String? = null
)

data class XtreamSeries(
    val num: Int? = null,
    val name: String = "",
    @SerializedName("series_id") val seriesId: Int = 0,
    val cover: String? = null,
    val plot: String? = null,
    val cast: String? = null,
    val director: String? = null,
    val genre: String? = null,
    val releaseDate: String? = null,
    val rating: String? = null,
    @SerializedName("category_id") val categoryId: String? = null,
    @SerializedName("backdrop_path") val backdropPath: JsonElement? = null
) {
    fun firstBackdrop(): String? {
        val el = backdropPath ?: return cover
        return when {
            el.isJsonArray && el.asJsonArray.size() > 0 -> el.asJsonArray[0]?.asString
            el.isJsonPrimitive -> el.asString
            else -> cover
        }
    }
}

data class XtreamSeriesInfoResponse(
    val seasons: JsonElement? = null,
    val info: XtreamSeries? = null,
    val episodes: JsonElement? = null
) {
    /**
     * Parses Xtream's polymorphic `episodes` field safely (JSON object keyed by season number,
     * or empty array/null on some servers).
     */
    fun parsedEpisodesBySeason(gson: Gson = Gson()): Map<Int, List<XtreamEpisode>> {
        val el = episodes ?: return emptyMap()
        if (!el.isJsonObject) return emptyMap()
        val result = linkedMapOf<Int, List<XtreamEpisode>>()
        val obj = el.asJsonObject
        val sortedKeys = obj.keySet().sortedBy { it.toIntOrNull() ?: Int.MAX_VALUE }
        for (key in sortedKeys) {
            val seasonNum = key.toIntOrNull() ?: continue
            val arr = obj.get(key)
            if (arr != null && arr.isJsonArray) {
                val list = arr.asJsonArray.mapNotNull { item ->
                    runCatching { gson.fromJson(item, XtreamEpisode::class.java) }.getOrNull()
                }
                if (list.isNotEmpty()) {
                    result[seasonNum] = list
                }
            }
        }
        return result
    }
}

data class XtreamEpisode(
    val id: String = "",
    @SerializedName("episode_num") val episodeNum: Int = 0,
    val title: String = "",
    @SerializedName("container_extension") val containerExtension: String? = "mp4",
    val info: XtreamEpisodeInfo? = null,
    val season: Int? = null
)

data class XtreamEpisodeInfo(
    @SerializedName("movie_image") val movieImage: String? = null,
    val plot: String? = null,
    val duration: String? = null,
    val rating: JsonElement? = null
)

data class XtreamEpgResponse(
    @SerializedName("epg_listings") val epgListings: List<XtreamEpgListing>? = null
)

data class XtreamEpgListing(
    val id: String? = null,
    @SerializedName("epg_id") val epgId: String? = null,
    val title: String? = null,
    val lang: String? = null,
    val start: String? = null,
    val end: String? = null,
    val description: String? = null,
    @SerializedName("start_timestamp") val startTimestamp: String? = null,
    @SerializedName("stop_timestamp") val stopTimestamp: String? = null
) {
    fun decodedTitle(): String = decodeBase64Safe(title)
    fun decodedDescription(): String = decodeBase64Safe(description)

    fun startEpochSec(): Long = startTimestamp?.toLongOrNull() ?: 0L
    fun stopEpochSec(): Long = stopTimestamp?.toLongOrNull() ?: 0L

    fun progressFraction(nowEpochSec: Long = System.currentTimeMillis() / 1000L): Float {
        val s = startEpochSec()
        val e = stopEpochSec()
        if (s <= 0L || e <= s) return 0f
        return ((nowEpochSec - s).toFloat() / (e - s).toFloat()).coerceIn(0f, 1f)
    }

    companion object {
        fun decodeBase64Safe(raw: String?): String {
            if (raw.isNullOrBlank()) return ""
            return runCatching {
                val bytes = Base64.decode(raw, Base64.DEFAULT)
                val decoded = String(bytes, Charsets.UTF_8)
                if (decoded.any { it == '\uFFFD' }) raw else decoded
            }.getOrDefault(raw)
        }
    }
}
