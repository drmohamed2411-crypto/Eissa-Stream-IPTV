package com.novastream.iptv.data.remote

import com.google.gson.GsonBuilder
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.Url
import java.util.concurrent.TimeUnit

interface XtreamApiService {
    @GET
    suspend fun authenticate(
        @Url url: String,
        @Query("username") username: String,
        @Query("password") password: String
    ): XtreamAuthResponse

    @GET
    suspend fun getLiveCategories(
        @Url url: String,
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_live_categories"
    ): List<XtreamCategory>

    @GET
    suspend fun getLiveStreams(
        @Url url: String,
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_live_streams",
        @Query("category_id") categoryId: String? = null
    ): List<XtreamLiveStream>

    @GET
    suspend fun getVodCategories(
        @Url url: String,
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_vod_categories"
    ): List<XtreamCategory>

    @GET
    suspend fun getVodStreams(
        @Url url: String,
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_vod_streams",
        @Query("category_id") categoryId: String? = null
    ): List<XtreamVodStream>

    @GET
    suspend fun getVodInfo(
        @Url url: String,
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_vod_info",
        @Query("vod_id") vodId: Int
    ): XtreamVodInfoResponse

    @GET
    suspend fun getSeriesCategories(
        @Url url: String,
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_series_categories"
    ): List<XtreamCategory>

    @GET
    suspend fun getSeries(
        @Url url: String,
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_series",
        @Query("category_id") categoryId: String? = null
    ): List<XtreamSeries>

    @GET
    suspend fun getSeriesInfo(
        @Url url: String,
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_series_info",
        @Query("series_id") seriesId: Int
    ): XtreamSeriesInfoResponse

    @GET
    suspend fun getShortEpg(
        @Url url: String,
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_short_epg",
        @Query("stream_id") streamId: Int,
        @Query("limit") limit: Int = 6
    ): XtreamEpgResponse
}

object XtreamClient {
    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", "IPTVSmartersPlayer")
                    .header("Accept", "*/*")
                    .build()
                chain.proceed(req)
            }
            .build()
    }

    private val gson = GsonBuilder()
        .setLenient()
        .create()

    val api: XtreamApiService by lazy {
        Retrofit.Builder()
            .baseUrl("http://localhost/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(XtreamApiService::class.java)
    }

    fun normalizeServerUrl(raw: String): String {
        var cleaned = raw.trim().trimEnd('/')
        if (cleaned.isEmpty()) return ""
        if (!cleaned.startsWith("http://", ignoreCase = true) &&
            !cleaned.startsWith("https://", ignoreCase = true)
        ) {
            cleaned = "http://$cleaned"
        }
        if (cleaned.endsWith("/player_api.php", ignoreCase = true)) {
            cleaned = cleaned.dropLast("/player_api.php".length)
        }
        return cleaned.trimEnd('/')
    }

    fun playerApiUrl(serverUrl: String): String = "${normalizeServerUrl(serverUrl)}/player_api.php"

    fun buildLiveUrl(
        serverUrl: String,
        username: String,
        password: String,
        streamId: Int,
        format: String = "m3u8"
    ): String {
        val base = normalizeServerUrl(serverUrl)
        val ext = if (format.equals("ts", ignoreCase = true)) "ts" else "m3u8"
        return "$base/live/$username/$password/$streamId.$ext"
    }

    fun buildVodUrl(
        serverUrl: String,
        username: String,
        password: String,
        streamId: Int,
        extension: String?
    ): String {
        val base = normalizeServerUrl(serverUrl)
        val ext = extension?.takeIf { it.isNotBlank() } ?: "mp4"
        return "$base/movie/$username/$password/$streamId.$ext"
    }

    fun buildSeriesEpisodeUrl(
        serverUrl: String,
        username: String,
        password: String,
        episodeId: String,
        extension: String?
    ): String {
        val base = normalizeServerUrl(serverUrl)
        val ext = extension?.takeIf { it.isNotBlank() } ?: "mp4"
        return "$base/series/$username/$password/$episodeId.$ext"
    }
}
