package com.example.core.data

import com.example.BuildConfig
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.io.IOException
import java.util.Locale

const val OFFICIAL_SUPPORT_CHANNEL_ID = "UCBqI8BIKh6Q099XWNxSq_NA"
const val OFFICIAL_SUPPORT_CHANNEL_URL = "https://www.youtube.com/channel/$OFFICIAL_SUPPORT_CHANNEL_ID"

@JsonClass(generateAdapter = false)
data class YtSearchResponse(
    val nextPageToken: String? = null,
    val items: List<YtSearchItem> = emptyList()
)

@JsonClass(generateAdapter = false)
data class YtSearchItem(
    val id: YtItemId? = null,
    val snippet: YtSnippet? = null
)

@JsonClass(generateAdapter = false)
data class YtItemId(
    val kind: String? = null,
    val videoId: String? = null,
    val channelId: String? = null
)

@JsonClass(generateAdapter = false)
data class YtSnippet(
    val title: String = "",
    val description: String = "",
    val channelTitle: String = "",
    val channelId: String = "",
    val publishedAt: String = "",
    val thumbnails: YtThumbnails? = null
)

@JsonClass(generateAdapter = false)
data class YtThumbnails(
    val high: YtThumbnail? = null,
    val medium: YtThumbnail? = null,
    val default: YtThumbnail? = null
) {
    fun bestUrl(): String = high?.url ?: medium?.url ?: default?.url ?: ""
}

@JsonClass(generateAdapter = false)
data class YtThumbnail(val url: String = "")

@JsonClass(generateAdapter = false)
data class YtVideosResponse(
    val items: List<YtVideoItem> = emptyList()
)

@JsonClass(generateAdapter = false)
data class YtVideoItem(
    val id: String = "",
    val snippet: YtSnippet? = null,
    val contentDetails: YtContentDetails? = null,
    val statistics: YtStatistics? = null
)

@JsonClass(generateAdapter = false)
data class YtContentDetails(
    val duration: String? = null
)

@JsonClass(generateAdapter = false)
data class YtStatistics(
    val viewCount: String? = null,
    val subscriberCount: String? = null,
    val hiddenSubscriberCount: Boolean? = null,
    val videoCount: String? = null
)

@JsonClass(generateAdapter = false)
data class YtChannelsResponse(
    val items: List<YtChannelItem> = emptyList()
)

@JsonClass(generateAdapter = false)
data class YtChannelItem(
    val id: String = "",
    val snippet: YtSnippet? = null,
    val statistics: YtStatistics? = null,
    val brandingSettings: YtBrandingSettings? = null
)

@JsonClass(generateAdapter = false)
data class YtBrandingSettings(
    val image: YtBrandingImage? = null
)

@JsonClass(generateAdapter = false)
data class YtBrandingImage(
    val bannerExternalUrl: String? = null
)

interface YouTubeApiService {
    @GET("youtube/v3/search")
    suspend fun search(
        @Query("part") part: String = "snippet",
        @Query("q") query: String? = null,
        @Query("channelId") channelId: String? = null,
        @Query("order") order: String? = null,
        @Query("pageToken") pageToken: String? = null,
        @Query("type") type: String = "video",
        @Query("maxResults") maxResults: Int = 20,
        @Query("key") apiKey: String
    ): YtSearchResponse

    @GET("youtube/v3/videos")
    suspend fun trendingVideos(
        @Query("part") part: String = "snippet,contentDetails,statistics",
        @Query("chart") chart: String = "mostPopular",
        @Query("regionCode") regionCode: String = "ID",
        @Query("maxResults") maxResults: Int = 20,
        @Query("key") apiKey: String
    ): YtVideosResponse

    @GET("youtube/v3/videos")
    suspend fun videoDetails(
        @Query("part") part: String = "contentDetails,statistics",
        @Query("id") ids: String,
        @Query("key") apiKey: String
    ): YtVideosResponse

    @GET("youtube/v3/channels")
    suspend fun channelInfo(
        @Query("part") part: String = "snippet,statistics,brandingSettings",
        @Query("id") id: String,
        @Query("key") apiKey: String
    ): YtChannelsResponse
}

data class YouTubeVideoUi(
    val id: String,
    val title: String,
    val channelTitle: String,
    val channelId: String,
    val thumbnailUrl: String,
    val description: String,
    val publishedAt: String,
    val durationLabel: String = "",
    val viewCountLabel: String = "",
    val isChannel: Boolean = false
)

data class YouTubeChannelUi(
    val id: String,
    val title: String,
    val description: String,
    val avatarUrl: String,
    val bannerUrl: String,
    val subscriberCountLabel: String,
    val videoCountLabel: String
)

data class YouTubeVideoPage(
    val videos: List<YouTubeVideoUi>,
    val nextPageToken: String?
)

class YouTubeRepository {
    val isApiKeyConfigured: Boolean
        get() = runCatching {
            val k = BuildConfig.YOUTUBE_API_KEY
            k.isNotBlank() && k != "MY_YOUTUBE_API_KEY"
        }.getOrDefault(false)

    private val apiKey: String
        get() = runCatching { BuildConfig.YOUTUBE_API_KEY }.getOrDefault("")

    private val service: YouTubeApiService by lazy {
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val logger = HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC }
        val client = OkHttpClient.Builder().addInterceptor(logger).build()
        Retrofit.Builder()
            .baseUrl("https://www.googleapis.com/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(YouTubeApiService::class.java)
    }

    // Simple in-memory TTL cache to avoid wasting YouTube Data API quota
    private var cachedChannel: Pair<Long, YouTubeChannelUi>? = null
    private val cachedPages = mutableMapOf<String, Pair<Long, YouTubeVideoPage>>()
    private val cacheTtlMs = 10 * 60 * 1000L

    suspend fun search(query: String, type: String = "video"): Result<List<YouTubeVideoUi>> {
        if (!isApiKeyConfigured) {
            return Result.failure(IllegalStateException("YOUTUBE_API_KEY belum dikonfigurasi pada Secrets panel AI Studio."))
        }
        return runCatching {
            val response = service.search(query = query, type = type, apiKey = apiKey)
            val baseList = response.items.mapNotNull { item ->
                val s = item.snippet ?: return@mapNotNull null
                val isChannel = type == "channel"
                val id = if (isChannel) item.id?.channelId else item.id?.videoId
                if (id.isNullOrBlank()) return@mapNotNull null
                YouTubeVideoUi(
                    id = id,
                    title = s.title,
                    channelTitle = s.channelTitle,
                    channelId = s.channelId,
                    thumbnailUrl = s.thumbnails?.bestUrl().orEmpty(),
                    description = s.description,
                    publishedAt = s.publishedAt.take(10),
                    isChannel = isChannel
                )
            }
            if (type == "video" && baseList.isNotEmpty()) enrichVideos(baseList) else baseList
        }.recoverCatching { throw mapApiError(it) }
    }

    suspend fun getTrending(regionCode: String = "ID"): Result<List<YouTubeVideoUi>> {
        if (!isApiKeyConfigured) {
            return Result.failure(IllegalStateException("YOUTUBE_API_KEY belum dikonfigurasi."))
        }
        return runCatching {
            val response = service.trendingVideos(regionCode = regionCode, apiKey = apiKey)
            response.items.mapNotNull { item ->
                val s = item.snippet ?: return@mapNotNull null
                if (item.id.isBlank()) return@mapNotNull null
                YouTubeVideoUi(
                    id = item.id,
                    title = s.title,
                    channelTitle = s.channelTitle,
                    channelId = s.channelId,
                    thumbnailUrl = s.thumbnails?.bestUrl().orEmpty(),
                    description = s.description,
                    publishedAt = s.publishedAt.take(10),
                    durationLabel = formatIsoDuration(item.contentDetails?.duration),
                    viewCountLabel = formatCompactCount(item.statistics?.viewCount),
                    isChannel = false
                )
            }
        }.recoverCatching { throw mapApiError(it) }
    }

    suspend fun getChannelInfo(
        channelId: String = OFFICIAL_SUPPORT_CHANNEL_ID,
        forceRefresh: Boolean = false
    ): Result<YouTubeChannelUi> {
        if (!isApiKeyConfigured) {
            return Result.failure(IllegalStateException("YOUTUBE_API_KEY belum dikonfigurasi pada Secrets panel AI Studio."))
        }
        val now = System.currentTimeMillis()
        cachedChannel?.let { (ts, data) ->
            if (!forceRefresh && data.id == channelId && now - ts < cacheTtlMs) {
                return Result.success(data)
            }
        }
        return runCatching {
            val resp = service.channelInfo(id = channelId, apiKey = apiKey)
            val ch = resp.items.firstOrNull()
                ?: throw IllegalStateException("Kanal YouTube tidak ditemukan.")
            val s = ch.snippet
            val stats = ch.statistics
            val subText = if (stats?.hiddenSubscriberCount == true) {
                ""
            } else {
                formatCompactCount(stats?.subscriberCount)
            }
            val ui = YouTubeChannelUi(
                id = ch.id,
                title = s?.title.orEmpty(),
                description = s?.description.orEmpty(),
                avatarUrl = s?.thumbnails?.bestUrl().orEmpty(),
                bannerUrl = ch.brandingSettings?.image?.bannerExternalUrl.orEmpty(),
                subscriberCountLabel = subText,
                videoCountLabel = formatCompactCount(stats?.videoCount)
            )
            cachedChannel = now to ui
            ui
        }.recoverCatching { throw mapApiError(it) }
    }

    suspend fun getChannelVideos(
        channelId: String = OFFICIAL_SUPPORT_CHANNEL_ID,
        query: String = "",
        order: String = "date",
        pageToken: String? = null,
        maxResults: Int = 15,
        forceRefresh: Boolean = false
    ): Result<YouTubeVideoPage> {
        if (!isApiKeyConfigured) {
            return Result.failure(IllegalStateException("YOUTUBE_API_KEY belum dikonfigurasi pada Secrets panel AI Studio."))
        }
        val cacheKey = "$channelId|$order|${query.trim()}|${pageToken.orEmpty()}"
        val now = System.currentTimeMillis()
        if (!forceRefresh && pageToken == null) {
            cachedPages[cacheKey]?.let { (ts, page) ->
                if (now - ts < cacheTtlMs) return Result.success(page)
            }
        }
        return runCatching {
            val resp = service.search(
                channelId = channelId,
                query = query.trim().ifBlank { null },
                order = order,
                pageToken = pageToken,
                type = "video",
                maxResults = maxResults,
                apiKey = apiKey
            )
            val baseList = resp.items.mapNotNull { item ->
                val s = item.snippet ?: return@mapNotNull null
                val vid = item.id?.videoId ?: return@mapNotNull null
                YouTubeVideoUi(
                    id = vid,
                    title = s.title,
                    channelTitle = s.channelTitle,
                    channelId = s.channelId,
                    thumbnailUrl = s.thumbnails?.bestUrl().orEmpty(),
                    description = s.description,
                    publishedAt = s.publishedAt.take(10),
                    isChannel = false
                )
            }
            val enriched = if (baseList.isNotEmpty()) enrichVideos(baseList) else baseList
            val page = YouTubeVideoPage(videos = enriched, nextPageToken = resp.nextPageToken)
            if (pageToken == null) cachedPages[cacheKey] = now to page
            page
        }.recoverCatching { throw mapApiError(it) }
    }

    private suspend fun enrichVideos(list: List<YouTubeVideoUi>): List<YouTubeVideoUi> {
        val ids = list.joinToString(",") { it.id }
        val detailsMap = runCatching {
            service.videoDetails(ids = ids, apiKey = apiKey).items.associateBy { it.id }
        }.getOrDefault(emptyMap())
        return list.map { v ->
            val d = detailsMap[v.id]
            v.copy(
                durationLabel = formatIsoDuration(d?.contentDetails?.duration),
                viewCountLabel = formatCompactCount(d?.statistics?.viewCount)
            )
        }
    }

    private fun mapApiError(err: Throwable): Throwable {
        return when (err) {
            is IOException -> IOException("Tidak ada koneksi internet atau jaringan bermasalah. Periksa koneksi Anda lalu coba lagi.", err)
            is HttpException -> when (err.code()) {
                403 -> IllegalStateException("Kuota YouTube Data API tercapai atau API Key tidak diizinkan (HTTP 403).", err)
                400 -> IllegalStateException("Permintaan YouTube API tidak valid (HTTP 400).", err)
                else -> IllegalStateException("Gagal memuat data YouTube (HTTP ${err.code()}).", err)
            }
            else -> err
        }
    }

    private fun formatIsoDuration(iso: String?): String {
        if (iso.isNullOrBlank()) return ""
        val regex = Regex("""PT(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?""")
        val m = regex.matchEntire(iso) ?: return ""
        val h = m.groupValues[1].toIntOrNull() ?: 0
        val min = m.groupValues[2].toIntOrNull() ?: 0
        val s = m.groupValues[3].toIntOrNull() ?: 0
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, min, s)
        else String.format(Locale.US, "%02d:%02d", min, s)
    }

    private fun formatCompactCount(raw: String?): String {
        val n = raw?.toLongOrNull() ?: return ""
        return when {
            n >= 1_000_000L -> String.format(Locale.US, "%.1f jt", n / 1_000_000.0)
            n >= 1_000L -> String.format(Locale.US, "%.1f rb", n / 1_000.0)
            else -> n.toString()
        }
    }
}
