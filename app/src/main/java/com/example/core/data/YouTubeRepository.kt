package com.example.core.data

import com.example.BuildConfig
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.logging.HttpLoggingInterceptor
import org.xmlpull.v1.XmlPullParser
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.io.IOException
import java.io.StringReader
import java.util.Locale
import java.util.concurrent.TimeUnit
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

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
    private val sanitizedApiKey: String
        get() = runCatching { BuildConfig.YOUTUBE_API_KEY }
            .getOrDefault("")
            .trim()
            .trim('"', '\'')

    val isApiKeyConfigured: Boolean
        get() {
            val k = sanitizedApiKey
            if (k.isBlank()) return false
            val upper = k.uppercase(Locale.US)
            return upper != "MY_YOUTUBE_API_KEY" &&
                upper != "MY_YOUTUBE_API_KEY_DEFAULT_VALUE" &&
                upper != "YOUR_API_KEY" &&
                upper != "NULL"
        }

    private val apiKey: String
        get() = sanitizedApiKey

    private val httpClient: OkHttpClient by lazy {
        val logger = HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC }
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor(logger)
            .build()
    }

    private val service: YouTubeApiService by lazy {
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        Retrofit.Builder()
            .baseUrl("https://www.googleapis.com/")
            .client(httpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(YouTubeApiService::class.java)
    }

    // Simple in-memory TTL cache to avoid wasting YouTube Data API quota
    private var cachedChannel: Pair<Long, YouTubeChannelUi>? = null
    private val cachedPages = mutableMapOf<String, Pair<Long, YouTubeVideoPage>>()
    private val cacheTtlMs = 10 * 60 * 1000L

    suspend fun search(query: String, type: String = "video"): Result<List<YouTubeVideoUi>> {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return getTrending("ID")
        if (isApiKeyConfigured) {
            val apiResult = runCatching {
                val response = service.search(query = cleanQuery, type = type, apiKey = apiKey)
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
            }
            if (apiResult.isSuccess && apiResult.getOrNull().orEmpty().isNotEmpty()) {
                return apiResult
            }
        }
        return searchFromWeb(cleanQuery, type)
    }

    suspend fun getTrending(regionCode: String = "ID"): Result<List<YouTubeVideoUi>> {
        if (isApiKeyConfigured) {
            val apiResult = runCatching {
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
            }
            if (apiResult.isSuccess && apiResult.getOrNull().orEmpty().isNotEmpty()) {
                return apiResult
            }
        }
        return fetchHomeFeedFromWeb(regionCode)
    }

    /**
     * Fetches real YouTube Home / Trending videos directly from public YouTube web pages
     * (ytInitialData) without requiring a Data API key.
     */
    suspend fun fetchHomeFeedFromWeb(regionCode: String = "ID"): Result<List<YouTubeVideoUi>> =
        withContext(Dispatchers.IO) {
            val candidates = listOf(
                "https://www.youtube.com/feed/trending?gl=$regionCode&hl=id",
                "https://www.youtube.com/?gl=$regionCode&hl=id",
                "https://www.youtube.com/results?search_query=populer+indonesia+terbaru&gl=$regionCode&hl=id"
            )
            var lastError: Throwable? = null
            for (url in candidates) {
                val attempt = runCatching {
                    val html = fetchYouTubeHtml(url)
                    val jsonStr = extractYtInitialDataJson(html)
                        ?: throw IOException("Struktur beranda YouTube tidak terbaca.")
                    parseYtInitialData(jsonStr, onlyChannels = false)
                }
                val list = attempt.getOrNull()
                if (!list.isNullOrEmpty()) {
                    return@withContext Result.success(list)
                }
                lastError = attempt.exceptionOrNull()
            }
            Result.failure(
                mapApiError(
                    lastError ?: IOException("Gagal memuat beranda YouTube. Periksa koneksi internet Anda.")
                )
            )
        }

    /**
     * Fetches real YouTube search results directly from public YouTube search HTML
     * (ytInitialData) without requiring a Data API key.
     */
    suspend fun searchFromWeb(query: String, type: String = "video"): Result<List<YouTubeVideoUi>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val encoded = java.net.URLEncoder.encode(query.trim(), "UTF-8")
                val spParam = if (type == "channel") "&sp=EgIQAg%253D%253D" else "&sp=EgIQAQ%253D%253D"
                val url = "https://www.youtube.com/results?search_query=$encoded$spParam&gl=ID&hl=id"
                val html = fetchYouTubeHtml(url)
                val jsonStr = extractYtInitialDataJson(html)
                    ?: throw IOException("Hasil pencarian YouTube tidak terbaca. Coba kata kunci lain.")
                val parsed = parseYtInitialData(jsonStr, onlyChannels = (type == "channel"))
                if (parsed.isEmpty()) {
                    // Fallback without strict type filter
                    val broader = parseYtInitialData(jsonStr, onlyChannels = false)
                    broader
                } else {
                    parsed
                }
            }.recoverCatching { throw mapApiError(it) }
        }

    private fun fetchYouTubeHtml(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header(
                "User-Agent",
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
            )
            .header("Accept-Language", "id-ID,id;q=0.9,en-US;q=0.8,en;q=0.7")
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Cookie", "CONSENT=YES+cb.20230531-04-p0.id+FX+908")
            .build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Server YouTube merespons HTTP ${response.code}.")
            }
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) throw IOException("Halaman YouTube kosong.")
            return body
        }
    }

    internal fun extractYtInitialDataJson(html: String): String? {
        val markers = listOf(
            "var ytInitialData = ",
            "window[\"ytInitialData\"] = ",
            "window['ytInitialData'] = ",
            "ytInitialData = "
        )
        for (marker in markers) {
            val idx = html.indexOf(marker)
            if (idx < 0) continue
            val start = html.indexOf('{', idx + marker.length)
            if (start < 0) continue
            val extracted = extractBalancedJsonObject(html, start)
            if (extracted != null) return extracted
        }
        return null
    }

    private fun extractBalancedJsonObject(src: String, startIdx: Int): String? {
        var depth = 0
        var inString = false
        var escaped = false
        for (i in startIdx until src.length) {
            val c = src[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (c == '\\') {
                    escaped = true
                } else if (c == '"') {
                    inString = false
                }
            } else {
                when (c) {
                    '"' -> inString = true
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) {
                            return src.substring(startIdx, i + 1)
                        }
                    }
                }
            }
        }
        return null
    }

    internal fun parseYtInitialData(jsonStr: String, onlyChannels: Boolean = false): List<YouTubeVideoUi> {
        val root = runCatching { JSONObject(jsonStr) }.getOrNull() ?: return emptyList()
        val results = mutableListOf<YouTubeVideoUi>()
        val seenIds = mutableSetOf<String>()

        fun readText(node: Any?): String {
            if (node == null) return ""
            if (node is String) return node
            if (node !is JSONObject) return ""
            node.optString("simpleText").takeIf { it.isNotBlank() }?.let { return it }
            val runs = node.optJSONArray("runs") ?: return ""
            val sb = StringBuilder()
            for (i in 0 until runs.length()) {
                val r = runs.optJSONObject(i) ?: continue
                sb.append(r.optString("text"))
            }
            return sb.toString().trim()
        }

        fun bestThumb(obj: JSONObject?, fallbackVideoId: String): String {
            val thumbs = obj?.optJSONArray("thumbnails")
            var best = ""
            if (thumbs != null) {
                for (i in thumbs.length() - 1 downTo 0) {
                    val u = thumbs.optJSONObject(i)?.optString("url").orEmpty()
                    if (u.isNotBlank()) {
                        best = if (u.startsWith("//")) "https:$u" else u
                        break
                    }
                }
            }
            return best.ifBlank {
                if (fallbackVideoId.isNotBlank()) "https://i.ytimg.com/vi/$fallbackVideoId/hqdefault.jpg" else ""
            }
        }

        fun parseVideoObj(v: JSONObject) {
            val id = v.optString("videoId").trim()
            if (id.length < 6 || !seenIds.add(id)) return
            val title = readText(v.opt("title")).trim()
            if (title.isBlank()) return
            val channelTitle = readText(v.opt("ownerText"))
                .ifBlank { readText(v.opt("longBylineText")) }
                .ifBlank { readText(v.opt("shortBylineText")) }
                .ifBlank { "YouTube" }
            val channelId = v.optJSONObject("ownerText")
                ?.optJSONArray("runs")?.optJSONObject(0)
                ?.optJSONObject("navigationEndpoint")
                ?.optJSONObject("browseEndpoint")
                ?.optString("browseId").orEmpty()
            val duration = readText(v.opt("lengthText"))
            val views = readText(v.opt("shortViewCountText"))
                .ifBlank { readText(v.opt("viewCountText")) }
                .replace("x ditonton", "")
                .replace("views", "")
                .replace("tayangan", "")
                .trim()
            val published = readText(v.opt("publishedTimeText"))
            val desc = readText(v.opt("descriptionSnippet"))
                .ifBlank {
                    v.optJSONArray("detailedMetadataSnippets")
                        ?.optJSONObject(0)
                        ?.opt("snippetText")?.let { readText(it) }.orEmpty()
                }
            results.add(
                YouTubeVideoUi(
                    id = id,
                    title = title,
                    channelTitle = channelTitle,
                    channelId = channelId,
                    thumbnailUrl = bestThumb(v.optJSONObject("thumbnail"), id),
                    description = desc,
                    publishedAt = published,
                    durationLabel = duration,
                    viewCountLabel = views,
                    isChannel = false
                )
            )
        }

        fun parseChannelObj(ch: JSONObject) {
            val id = ch.optString("channelId").trim()
            if (id.isBlank() || !seenIds.add(id)) return
            val title = readText(ch.opt("title")).trim()
            if (title.isBlank()) return
            val subs = readText(ch.opt("subscriberCountText"))
                .ifBlank { readText(ch.opt("videoCountText")) }
            val desc = readText(ch.opt("descriptionSnippet"))
            results.add(
                YouTubeVideoUi(
                    id = id,
                    title = title,
                    channelTitle = title,
                    channelId = id,
                    thumbnailUrl = bestThumb(ch.optJSONObject("thumbnail"), ""),
                    description = desc,
                    publishedAt = "",
                    durationLabel = "",
                    viewCountLabel = subs,
                    isChannel = true
                )
            )
        }

        fun walk(node: Any?, depth: Int) {
            if (node == null || depth > 22 || results.size >= 40) return
            when (node) {
                is JSONObject -> {
                    if (onlyChannels) {
                        node.optJSONObject("channelRenderer")?.let { parseChannelObj(it); return }
                    } else {
                        node.optJSONObject("videoRenderer")?.let { parseVideoObj(it); return }
                        node.optJSONObject("compactVideoRenderer")?.let { parseVideoObj(it); return }
                        node.optJSONObject("gridVideoRenderer")?.let { parseVideoObj(it); return }
                        node.optJSONObject("videoWithContextRenderer")?.let { parseVideoObj(it); return }
                    }
                    val keys = node.keys()
                    while (keys.hasNext() && results.size < 40) {
                        val k = keys.next()
                        walk(node.opt(k), depth + 1)
                    }
                }
                is JSONArray -> {
                    for (i in 0 until node.length()) {
                        if (results.size >= 40) break
                        walk(node.opt(i), depth + 1)
                    }
                }
            }
        }

        walk(root, 0)
        return results
    }

    suspend fun getChannelInfo(
        channelId: String = OFFICIAL_SUPPORT_CHANNEL_ID,
        forceRefresh: Boolean = false
    ): Result<YouTubeChannelUi> {
        if (!isApiKeyConfigured) {
            return Result.failure(IllegalStateException("Menampilkan kanal melalui feed resmi YouTube."))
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
            return getChannelVideosFromFeed(channelId = channelId, query = query, forceRefresh = forceRefresh)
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

    /**
     * Loads real, public latest videos directly from YouTube's official public Atom feed
     * for a channel without requiring a Data API key.
     */
    suspend fun getChannelVideosFromFeed(
        channelId: String = OFFICIAL_SUPPORT_CHANNEL_ID,
        query: String = "",
        forceRefresh: Boolean = false
    ): Result<YouTubeVideoPage> = withContext(Dispatchers.IO) {
        val cacheKey = "feed|$channelId"
        val now = System.currentTimeMillis()
        val cachedAll = if (!forceRefresh) cachedPages[cacheKey]?.takeIf { now - it.first < cacheTtlMs }?.second?.videos else null
        val loadedResult = if (cachedAll != null) {
            Result.success(cachedAll)
        } else {
            runCatching {
                val url = "https://www.youtube.com/feeds/videos.xml?channel_id=$channelId"
                val request = Request.Builder()
                    .url(url)
                    .header("Accept", "application/atom+xml, application/xml, text/xml")
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.6778.135 Mobile Safari/537.36")
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("Gagal memuat daftar video resmi (HTTP ${response.code}).")
                    }
                    val xml = response.body?.string().orEmpty()
                    if (xml.isBlank()) throw IOException("Feed kanal YouTube kosong.")
                    val parsed = parseChannelAtomFeed(xml, channelId)
                    cachedPages[cacheKey] = now to YouTubeVideoPage(videos = parsed, nextPageToken = null)
                    parsed
                }
            }.recoverCatching { throw mapApiError(it) }
        }
        loadedResult.map { videos ->
            val q = query.trim()
            val filtered = if (q.isBlank()) videos else videos.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.description.contains(q, ignoreCase = true) ||
                    it.channelTitle.contains(q, ignoreCase = true)
            }
            YouTubeVideoPage(videos = filtered, nextPageToken = null)
        }
    }

    fun loadCachedFeed(context: Context, channelId: String = OFFICIAL_SUPPORT_CHANNEL_ID): List<YouTubeVideoUi> {
        val prefs = context.getSharedPreferences("yt_home_feed_cache", Context.MODE_PRIVATE)
        val raw = prefs.getString("feed_$channelId", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val out = ArrayList<YouTubeVideoUi>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (id.isBlank()) continue
                out.add(
                    YouTubeVideoUi(
                        id = id,
                        title = o.optString("title"),
                        channelTitle = o.optString("channelTitle"),
                        channelId = o.optString("channelId", channelId),
                        thumbnailUrl = o.optString("thumbnailUrl"),
                        description = o.optString("description"),
                        publishedAt = o.optString("publishedAt"),
                        durationLabel = o.optString("durationLabel"),
                        viewCountLabel = o.optString("viewCountLabel"),
                        isChannel = false
                    )
                )
            }
            out
        }.getOrDefault(emptyList())
    }

    fun saveCachedFeed(context: Context, videos: List<YouTubeVideoUi>, channelId: String = OFFICIAL_SUPPORT_CHANNEL_ID) {
        if (videos.isEmpty()) return
        runCatching {
            val arr = JSONArray()
            videos.take(25).forEach { v ->
                arr.put(
                    JSONObject().apply {
                        put("id", v.id)
                        put("title", v.title)
                        put("channelTitle", v.channelTitle)
                        put("channelId", v.channelId)
                        put("thumbnailUrl", v.thumbnailUrl)
                        put("description", v.description)
                        put("publishedAt", v.publishedAt)
                        put("durationLabel", v.durationLabel)
                        put("viewCountLabel", v.viewCountLabel)
                    }
                )
            }
            context.getSharedPreferences("yt_home_feed_cache", Context.MODE_PRIVATE)
                .edit()
                .putString("feed_$channelId", arr.toString())
                .apply()
        }
    }

    internal fun parseChannelAtomFeed(xml: String, fallbackChannelId: String): List<YouTubeVideoUi> {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml))

        val items = mutableListOf<YouTubeVideoUi>()
        var inEntry = false
        var currentTag = ""
        var feedAuthor = ""
        var videoId = ""
        val titleBuf = StringBuilder()
        val descBuf = StringBuilder()
        var channelTitle = ""
        var channelId = fallbackChannelId
        var published = ""
        var thumbUrl = ""

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val name = parser.name ?: ""
                    currentTag = name
                    if (name == "entry") {
                        inEntry = true
                        videoId = ""
                        titleBuf.setLength(0)
                        descBuf.setLength(0)
                        channelTitle = feedAuthor
                        channelId = fallbackChannelId
                        published = ""
                        thumbUrl = ""
                    } else if (inEntry && name == "media:thumbnail") {
                        val u = parser.getAttributeValue(null, "url").orEmpty()
                        if (u.isNotBlank()) thumbUrl = u
                    }
                }
                XmlPullParser.TEXT -> {
                    val text = parser.text.orEmpty()
                    if (text.isNotEmpty()) {
                        val trimmed = text.trim()
                        if (!inEntry && currentTag == "name" && feedAuthor.isBlank() && trimmed.isNotEmpty()) {
                            feedAuthor = trimmed
                        } else if (inEntry) {
                            when (currentTag) {
                                "yt:videoId" -> if (trimmed.isNotEmpty()) videoId += trimmed
                                "yt:channelId" -> if (trimmed.isNotEmpty()) channelId = trimmed
                                "title" -> titleBuf.append(text)
                                "name" -> if (channelTitle.isBlank() && trimmed.isNotEmpty()) channelTitle = trimmed
                                "published" -> if (published.isBlank() && trimmed.isNotEmpty()) published = trimmed.take(10)
                                "media:description" -> descBuf.append(text)
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "entry" && inEntry) {
                        val cleanId = videoId.trim()
                        if (cleanId.isNotBlank()) {
                            items.add(
                                YouTubeVideoUi(
                                    id = cleanId,
                                    title = titleBuf.toString().trim().ifBlank { "Video YouTube" },
                                    channelTitle = channelTitle.ifBlank { feedAuthor.ifBlank { "Kanal Resmi" } },
                                    channelId = channelId,
                                    thumbnailUrl = thumbUrl.ifBlank { "https://i.ytimg.com/vi/$cleanId/hqdefault.jpg" },
                                    description = descBuf.toString().trim(),
                                    publishedAt = published,
                                    isChannel = false
                                )
                            )
                        }
                        inEntry = false
                    }
                    currentTag = ""
                }
            }
            eventType = parser.next()
        }
        return items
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
                403 -> IllegalStateException("Layanan YouTube Data API sementara dibatasi (HTTP 403). Beralih ke tampilan resmi YouTube.", err)
                400 -> IllegalStateException("Permintaan data YouTube tidak dapat diproses (HTTP 400). Beralih ke tampilan resmi YouTube.", err)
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
