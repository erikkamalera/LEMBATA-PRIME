package com.example.ui.screens

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.core.data.YouTubeVideoUi
import com.example.core.database.YoutubeRecordEntity
import com.example.ui.YouTubeUiState
import com.example.ui.components.LuxuryEmptyState
import com.example.ui.components.LuxuryTopBar
import com.example.ui.components.shareText
import com.example.ui.theme.LocalLembataColors
import com.example.ui.theme.ObsidianBlack

val YouTubeRed = Color(0xFFFF0033)

@SuppressLint("SetJavaScriptEnabled")
private fun configureYouTubeWebView(webView: WebView) {
    val cookieManager = CookieManager.getInstance()
    cookieManager.setAcceptCookie(true)
    cookieManager.setAcceptThirdPartyCookies(webView, true)

    webView.setLayerType(View.LAYER_TYPE_HARDWARE, null)
    webView.keepScreenOn = true
    webView.isVerticalScrollBarEnabled = false
    webView.isHorizontalScrollBarEnabled = false

    webView.settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        @Suppress("DEPRECATION")
        databaseEnabled = true
        mediaPlaybackRequiresUserGesture = false
        javaScriptCanOpenWindowsAutomatically = false
        setSupportMultipleWindows(false)
        loadWithOverviewMode = true
        useWideViewPort = true
        cacheMode = WebSettings.LOAD_DEFAULT
        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        allowFileAccess = false
        allowContentAccess = false
        setSupportZoom(false)
        builtInZoomControls = false
        displayZoomControls = false
        // Remove "; wv" token so YouTube serves full modern HTML5 mobile player instead of restricted WebView fallback
        val defaultUa = userAgentString.orEmpty()
        if (defaultUa.contains("; wv")) {
            userAgentString = defaultUa
                .replace("; wv", "")
                .replace(Regex("Version/\\d+\\.\\d+\\s*"), "")
        }
    }
}

private fun buildYouTubeEmbedHtml(videoId: String): String {
    val safeId = videoId.replace(Regex("[^A-Za-z0-9_-]"), "")
    return """
        <!DOCTYPE html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
          <style>
            html, body { margin: 0; padding: 0; background: #000; width: 100%; height: 100%; overflow: hidden; }
            iframe { width: 100%; height: 100%; border: 0; display: block; }
          </style>
        </head>
        <body>
          <iframe
            src="https://www.youtube-nocookie.com/embed/$safeId?autoplay=1&playsinline=1&rel=0&modestbranding=1&enablejsapi=1&origin=https://com.aistudio.lembataprime.xkvqwm"
            allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; fullscreen; web-share"
            allowfullscreen>
          </iframe>
        </body>
        </html>
    """.trimIndent()
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun OfficialYouTubePlayerCard(
    video: YouTubeVideoUi,
    isFavorite: Boolean,
    isWatchLater: Boolean,
    onToggleFavorite: () -> Unit,
    onToggleWatchLater: () -> Unit,
    onOpenDownloadOptions: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val ext = LocalLembataColors.current
    var isLoading by remember(video.id) { mutableStateOf(true) }
    var hasLoadError by remember(video.id) { mutableStateOf(false) }
    var webViewRef by remember(video.id) { mutableStateOf<WebView?>(null) }
    var loadedVideoId by remember(video.id) { mutableStateOf("") }
    var fullscreenView by remember { mutableStateOf<View?>(null) }
    var fullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    val openExternal: (String) -> Unit = { url ->
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    val exitFs: () -> Unit = {
        fullscreenCallback?.onCustomViewHidden()
        fullscreenCallback = null
        fullscreenView = null
    }

    DisposableEffect(lifecycleOwner, webViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    webViewRef?.onResume()
                    webViewRef?.resumeTimers()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    webViewRef?.onPause()
                    CookieManager.getInstance().flush()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(video.id) {
        onDispose {
            exitFs()
            CookieManager.getInstance().flush()
            webViewRef?.apply {
                stopLoading()
                loadUrl("about:blank")
                clearHistory()
                destroy()
            }
            webViewRef = null
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, ext.goldAccent.copy(alpha = 0.55f), RoundedCornerShape(20.dp)),
        color = ObsidianBlack,
        shape = RoundedCornerShape(20.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                if (hasLoadError) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Video tidak dapat diputar di embed atau dibatasi oleh pemilik video.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    hasLoadError = false
                                    isLoading = true
                                    loadedVideoId = video.id
                                    webViewRef?.loadDataWithBaseURL(
                                        "https://com.aistudio.lembataprime.xkvqwm",
                                        buildYouTubeEmbedHtml(video.id),
                                        "text/html",
                                        "utf-8",
                                        null
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent)
                            ) {
                                Text("Coba Lagi", color = ext.onAccent)
                            }
                            Button(
                                onClick = { openExternal("https://www.youtube.com/watch?v=${video.id}") },
                                colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                                Spacer(Modifier.width(6.dp))
                                Text("YouTube", color = Color.White)
                            }
                        }
                    }
                } else {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                configureYouTubeWebView(this)
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                        val url = request?.url?.toString().orEmpty()
                                        if (url.startsWith("http://") || url.startsWith("https://")) {
                                            return false
                                        }
                                        // Absorb automatic YouTube app-hijack intents so playback stays in-app
                                        return true
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        isLoading = false
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        error: WebResourceError?
                                    ) {
                                        if (request?.isForMainFrame == true && error?.errorCode != ERROR_UNSUPPORTED_SCHEME) {
                                            isLoading = false
                                            hasLoadError = true
                                        }
                                    }
                                }
                                webChromeClient = object : WebChromeClient() {
                                    override fun onPermissionRequest(request: PermissionRequest?) {
                                        if (request == null) return
                                        val protectedMedia = request.resources.filter {
                                            it == PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID
                                        }.toTypedArray()
                                        if (protectedMedia.isNotEmpty()) {
                                            request.grant(protectedMedia)
                                        } else {
                                            request.deny()
                                        }
                                    }

                                    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                        if (view == null) return
                                        if (fullscreenView != null) {
                                            callback?.onCustomViewHidden()
                                            return
                                        }
                                        fullscreenView = view
                                        fullscreenCallback = callback
                                    }

                                    override fun onHideCustomView() {
                                        fullscreenCallback = null
                                        fullscreenView = null
                                    }
                                }
                                loadedVideoId = video.id
                                loadDataWithBaseURL(
                                    "https://com.aistudio.lembataprime.xkvqwm",
                                    buildYouTubeEmbedHtml(video.id),
                                    "text/html",
                                    "utf-8",
                                    null
                                )
                                webViewRef = this
                            }
                        },
                        update = { web ->
                            // Only reload when video.id actually changes (prevents playback restarting on recomposition!)
                            if (loadedVideoId != video.id) {
                                loadedVideoId = video.id
                                isLoading = true
                                hasLoadError = false
                                web.loadDataWithBaseURL(
                                    "https://com.aistudio.lembataprime.xkvqwm",
                                    buildYouTubeEmbedHtml(video.id),
                                    "text/html",
                                    "utf-8",
                                    null
                                )
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                    if (isLoading) {
                        CircularProgressIndicator(color = ext.goldAccent, modifier = Modifier.size(34.dp))
                    }
                }
            }

            fullscreenView?.let { fsView ->
                Dialog(
                    onDismissRequest = exitFs,
                    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
                ) {
                    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                        AndroidView(
                            factory = { ctx ->
                                FrameLayout(ctx).apply {
                                    (fsView.parent as? ViewGroup)?.removeView(fsView)
                                    addView(
                                        fsView,
                                        FrameLayout.LayoutParams(
                                            FrameLayout.LayoutParams.MATCH_PARENT,
                                            FrameLayout.LayoutParams.MATCH_PARENT
                                        )
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            video.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            listOf(video.channelTitle, video.viewCountLabel.takeIf { it.isNotBlank() }?.let { "$it tayangan" })
                                .filterNotNull()
                                .joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1
                        )
                    }
                    IconButton(onClick = onClose, modifier = Modifier.testTag("yt_player_close")) {
                        Icon(Icons.Default.Close, contentDescription = "Close player", tint = Color.White)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Direct Offline / Download Options button right on playing video
                    Button(
                        onClick = onOpenDownloadOptions,
                        colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).testTag("yt_player_download_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, tint = ext.onAccent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Unduh / Offline", color = ext.onAccent, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                    IconButton(
                        onClick = {
                            copyToClipboard(context, "Link YouTube", "https://www.youtube.com/watch?v=${video.id}")
                        },
                        modifier = Modifier.testTag("yt_player_copy_link")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Salin link video", tint = ext.goldAccent)
                    }
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = ext.goldAccent
                        )
                    }
                    IconButton(onClick = onToggleWatchLater) {
                        Icon(
                            if (isWatchLater) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = "Watch later",
                            tint = Color.White
                        )
                    }
                    IconButton(onClick = {
                        shareText(context, video.title, "${video.title}\nhttps://www.youtube.com/watch?v=${video.id}")
                    }) {
                        Icon(Icons.Default.Share, contentDescription = "Share video", tint = Color.White)
                    }
                    IconButton(onClick = { openExternal("https://www.youtube.com/watch?v=${video.id}") }) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open in YouTube", tint = YouTubeRed)
                    }
                }
            }
        }
    }
}

@Composable
fun YouTubeOfflineOptionsDialog(
    video: YouTubeVideoUi,
    onSaveWatchLater: () -> Unit,
    onOpenDownloadManager: () -> Unit,
    onRecordOffline: (Boolean) -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val ext = LocalLembataColors.current
    val openExternal: (String) -> Unit = { url ->
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Download, contentDescription = null, tint = ext.goldAccent)
                Spacer(Modifier.width(8.dp))
                Text("Unduh Video / Audio", style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    video.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "Sesuai Ketentuan Layanan YouTube, aplikasi pihak ketiga tidak diizinkan mengekstrak stream atau mengunduh video/audio YouTube secara tidak resmi. Pilih opsi resmi berikut:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Option 1: Video (Official YouTube Offline)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, YouTubeRed.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            onRecordOffline(false)
                            openExternal("https://www.youtube.com/watch?v=${video.id}")
                            onDismiss()
                        }
                        .testTag("yt_download_video_official"),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Videocam, contentDescription = null, tint = YouTubeRed)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Download Video (Offline Resmi)", style = MaterialTheme.typography.titleSmall)
                            Text("Simpan ke Unduhan & buka YouTube resmi untuk unduh offline.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                // Option 2: Audio Only (Official YouTube Music Offline)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ext.goldAccent.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            onRecordOffline(true)
                            openExternal("https://music.youtube.com/watch?v=${video.id}")
                            onDismiss()
                        }
                        .testTag("yt_download_audio_official"),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Audiotrack, contentDescription = null, tint = ext.goldAccent)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Audio Saja (YouTube Music)", style = MaterialTheme.typography.titleSmall)
                            Text("Simpan ke Unduhan & buka YouTube Music resmi untuk audio offline.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                OutlinedButton(
                    onClick = { onSaveWatchLater(); onDismiss() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Bookmark, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Simpan ke Tonton Nanti")
                }

                TextButton(
                    onClick = { onOpenDownloadManager(); onDismiss() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Buka Daftar Unduhan YouTube")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}

@Composable
fun YouTubeCenterScreen(
    state: YouTubeUiState,
    isApiKeyConfigured: Boolean,
    watchHistory: List<YoutubeRecordEntity>,
    favorites: List<YoutubeRecordEntity>,
    watchLater: List<YoutubeRecordEntity>,
    onQueryChange: (String) -> Unit,
    onTypeChange: (String) -> Unit,
    onSearch: () -> Unit,
    onRefreshTrending: () -> Unit,
    onSelectVideo: (YouTubeVideoUi?) -> Unit,
    onToggleFavorite: (YouTubeVideoUi) -> Unit,
    onToggleWatchLater: (YouTubeVideoUi) -> Unit,
    onOpenSupportUs: () -> Unit = {},
    onOpenDownloadManager: () -> Unit = {},
    onRecordOfflineDownload: (YouTubeVideoUi, Boolean) -> Unit = { _, _ -> },
    onPauseBackgroundMusic: () -> Unit = {}
) {
    val context = LocalContext.current
    val ext = LocalLembataColors.current
    var activeTab by remember { mutableStateOf("Jelajahi") }
    var downloadDialogVideo by remember { mutableStateOf<YouTubeVideoUi?>(null) }
    var forceWebMode by remember { mutableStateOf(false) }
    var webTargetUrl by remember { mutableStateOf("https://m.youtube.com/") }
    var webNavToken by remember { mutableIntStateOf(0) }

    val hasApiData = state.results.isNotEmpty() || state.trending.isNotEmpty()
    val useWebExplorer = forceWebMode || !isApiKeyConfigured || (state.error != null && !hasApiData)

    // Pause background ExoPlayer music when entering YouTube so audio focus never interrupts YouTube videos
    LaunchedEffect(Unit) {
        onPauseBackgroundMusic()
    }

    val openExternalYouTube: (String) -> Unit = { url ->
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    val isFullScreenWebMode = activeTab == "Jelajahi" && useWebExplorer

    if (isFullScreenWebMode) {
        // Full-screen edge-to-edge Mobile YouTube WebView (no wasted top chrome or banners)
        YouTubeOfficialWebExplorer(
            targetUrl = webTargetUrl,
            navToken = webNavToken,
            query = state.query,
            onQueryChange = onQueryChange,
            onSubmitSearch = { q ->
                val clean = q.trim()
                webTargetUrl = if (clean.isNotBlank()) {
                    "https://m.youtube.com/results?search_query=${Uri.encode(clean)}"
                } else {
                    "https://m.youtube.com/"
                }
                webNavToken++
            },
            canSwitchToCatalog = isApiKeyConfigured,
            onSwitchToCatalog = { forceWebMode = false },
            onSelectTab = { activeTab = it },
            onOpenSupportUs = onOpenSupportUs,
            onOpenDownloadManager = onOpenDownloadManager,
            onOpenExternal = openExternalYouTube,
            onRecordOfflineDownload = onRecordOfflineDownload,
            onOpenDownloadOptions = { vid -> downloadDialogVideo = vid },
            modifier = Modifier.fillMaxSize()
        )
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            LuxuryTopBar(
                title = "YOUTUBE CENTER",
                subtitle = "Integrasi Resmi • Sesuai Kebijakan YouTube",
                actions = {
                    IconButton(onClick = onOpenDownloadManager, modifier = Modifier.testTag("yt_open_downloads")) {
                        Icon(Icons.Default.Download, contentDescription = "Buka Daftar Unduhan", tint = ext.goldAccent)
                    }
                    IconButton(onClick = onOpenSupportUs, modifier = Modifier.testTag("yt_open_support_us")) {
                        Icon(Icons.Default.VolunteerActivism, contentDescription = "Dukung Kami", tint = ext.goldAccent)
                    }
                    IconButton(onClick = { openExternalYouTube("https://www.youtube.com") }) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open official YouTube", tint = YouTubeRed)
                    }
                }
            )

            state.activeVideo?.let { active ->
                OfficialYouTubePlayerCard(
                    video = active,
                    isFavorite = favorites.any { it.videoId == active.id },
                    isWatchLater = watchLater.any { it.videoId == active.id },
                    onToggleFavorite = { onToggleFavorite(active) },
                    onToggleWatchLater = { onToggleWatchLater(active) },
                    onOpenDownloadOptions = { downloadDialogVideo = active },
                    onClose = { onSelectVideo(null) },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            // Search box
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = onQueryChange,
                    placeholder = { Text("Cari video atau channel YouTube...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("youtube_search_input"),
                    shape = RoundedCornerShape(14.dp)
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        val q = state.query.trim()
                        if (!useWebExplorer) {
                            onSearch()
                        } else {
                            activeTab = "Jelajahi"
                            webTargetUrl = if (q.isNotBlank()) {
                                "https://m.youtube.com/results?search_query=${Uri.encode(q)}"
                            } else {
                                "https://m.youtube.com/"
                            }
                            webNavToken++
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent),
                    modifier = Modifier.height(52.dp).testTag("youtube_search_button")
                ) {
                    Icon(Icons.Default.Search, contentDescription = "Search YouTube", tint = ext.onAccent)
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(listOf("Jelajahi", "Riwayat", "Favorit", "Tonton Nanti")) { t ->
                    FilterChip(selected = activeTab == t, onClick = { activeTab = t }, label = { Text(t) })
                }
                if (activeTab == "Jelajahi" && !useWebExplorer) {
                    item {
                        FilterChip(
                            selected = state.selectedType == "channel",
                            onClick = { onTypeChange(if (state.selectedType == "video") "channel" else "video") },
                            label = { Text(if (state.selectedType == "channel") "Channel" else "Video") }
                        )
                    }
                }
                if (activeTab == "Jelajahi" && isApiKeyConfigured) {
                    item {
                        FilterChip(
                            selected = forceWebMode,
                            onClick = { forceWebMode = !forceWebMode },
                            label = { Text(if (forceWebMode) "Mode Katalog" else "Web YouTube") },
                            leadingIcon = {
                                Icon(
                                    if (forceWebMode) Icons.Default.OndemandVideo else Icons.Default.Language,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                }
            }

            // Dukung Kami CTA Banner
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .border(1.dp, ext.goldAccent.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenSupportUs),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.VolunteerActivism, contentDescription = null, tint = ext.goldAccent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("DUKUNG KAMI", style = MaterialTheme.typography.labelLarge, color = ext.goldAccent)
                        Text("Tonton & dukung kanal YouTube resmi kami.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("Buka →", style = MaterialTheme.typography.labelLarge, color = ext.goldAccent)
                }
            }

            when (activeTab) {
                "Riwayat" -> RecordList(watchHistory, onSelectVideo, onToggleFavorite, onToggleWatchLater, "Belum ada riwayat tontonan")
                "Favorit" -> RecordList(favorites, onSelectVideo, onToggleFavorite, onToggleWatchLater, "Belum ada favorit YouTube")
                "Tonton Nanti" -> RecordList(watchLater, onSelectVideo, onToggleFavorite, onToggleWatchLater, "Daftar Tonton Nanti kosong")
                else -> {
                    if (state.isLoading) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = ext.goldAccent)
                        }
                    } else {
                        val list = if (state.results.isNotEmpty()) state.results else state.trending
                        if (list.isEmpty()) {
                            LuxuryEmptyState(
                                Icons.Default.OndemandVideo,
                                "Cari atau muat Trending YouTube",
                                state.error ?: "Masukkan kata kunci di atas atau muat daftar video populer Indonesia.",
                                "Muat Trending",
                                onRefreshTrending
                            )
                        } else {
                            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(list, key = { it.id }) { vid ->
                                    val isFav = favorites.any { it.videoId == vid.id }
                                    val isWL = watchLater.any { it.videoId == vid.id }
                                    YouTubeVideoCard(
                                        video = vid,
                                        isFavorite = isFav,
                                        isWatchLater = isWL,
                                        onClick = {
                                            if (vid.isChannel) openExternalYouTube("https://www.youtube.com/channel/${vid.id}")
                                            else onSelectVideo(vid)
                                        },
                                        onToggleFavorite = { onToggleFavorite(vid) },
                                        onToggleWatchLater = { onToggleWatchLater(vid) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    downloadDialogVideo?.let { vid ->
        YouTubeOfflineOptionsDialog(
            video = vid,
            onSaveWatchLater = { onToggleWatchLater(vid) },
            onOpenDownloadManager = onOpenDownloadManager,
            onRecordOffline = { isAudio -> onRecordOfflineDownload(vid, isAudio) },
            onDismiss = { downloadDialogVideo = null }
        )
    }
}

@Composable
fun YouTubeVideoCard(
    video: YouTubeVideoUi,
    isFavorite: Boolean,
    isWatchLater: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleWatchLater: () -> Unit,
    showShareButton: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = LocalLembataColors.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, ext.borderSubtle, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column {
            if (video.thumbnailUrl.isNotBlank()) {
                Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
                    AsyncImage(
                        model = video.thumbnailUrl,
                        contentDescription = video.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Icon(
                        Icons.Default.PlayArrow,
                        contentDescription = "Play video",
                        tint = Color.White,
                        modifier = Modifier
                            .size(48.dp)
                            .align(Alignment.Center)
                            .background(ObsidianBlack.copy(alpha = 0.7f), RoundedCornerShape(50))
                            .padding(8.dp)
                    )
                    if (video.durationLabel.isNotBlank()) {
                        Text(
                            text = video.durationLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                                .background(ObsidianBlack.copy(alpha = 0.82f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Column(modifier = Modifier.padding(12.dp)) {
                Text(video.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (video.description.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(video.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        listOfNotNull(
                            video.publishedAt.takeIf { it.isNotBlank() },
                            video.viewCountLabel.takeIf { it.isNotBlank() }?.let { "$it tayangan" }
                        ).joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.goldAccent,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (showShareButton) {
                        IconButton(onClick = {
                            shareText(context, video.title, "${video.title}\nhttps://www.youtube.com/watch?v=${video.id}")
                        }) {
                            Icon(Icons.Default.Share, contentDescription = "Share video", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    }
                    IconButton(onClick = onToggleFavorite) {
                        Icon(if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, contentDescription = "Favorite", tint = ext.goldAccent, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onToggleWatchLater) {
                        Icon(if (isWatchLater) Icons.Default.Bookmark else Icons.Default.BookmarkBorder, contentDescription = "Watch later", tint = ext.goldAccent, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordList(
    records: List<YoutubeRecordEntity>,
    onSelectVideo: (YouTubeVideoUi) -> Unit,
    onToggleFavorite: (YouTubeVideoUi) -> Unit,
    onToggleWatchLater: (YouTubeVideoUi) -> Unit,
    emptyText: String
) {
    val ext = LocalLembataColors.current
    if (records.isEmpty()) {
        LuxuryEmptyState(Icons.Default.OndemandVideo, emptyText, "Video yang Anda simpan atau tonton akan muncul di sini.")
        return
    }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(records, key = { it.videoId }) { r ->
            val ui = YouTubeVideoUi(r.videoId, r.title, r.channelTitle, r.channelId, r.thumbnailUrl, r.description, r.publishedAt)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ext.borderSubtle, RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onSelectVideo(ui) },
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    AsyncImage(
                        model = r.thumbnailUrl,
                        contentDescription = r.title,
                        modifier = Modifier.width(104.dp).height(60.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(r.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(r.channelTitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { onToggleFavorite(ui) }) {
                        Icon(if (r.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, contentDescription = "Favorite", tint = ext.goldAccent)
                    }
                    IconButton(onClick = { onToggleWatchLater(ui) }) {
                        Icon(if (r.isWatchLater) Icons.Default.Bookmark else Icons.Default.BookmarkBorder, contentDescription = "Watch later")
                    }
                }
            }
        }
    }
}

private fun extractYouTubeVideoId(url: String): String? {
    val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return null
    val host = parsed.host?.lowercase().orEmpty()
    if (!host.contains("youtube.com") && !host.contains("youtu.be")) return null
    val candidate = when {
        host.contains("youtu.be") -> parsed.pathSegments.firstOrNull()
        parsed.path?.startsWith("/watch") == true -> parsed.getQueryParameter("v")
        parsed.path?.startsWith("/shorts/") == true -> parsed.pathSegments.getOrNull(1)
        parsed.path?.startsWith("/embed/") == true -> parsed.pathSegments.getOrNull(1)
        parsed.path?.startsWith("/live/") == true -> parsed.pathSegments.getOrNull(1)
        else -> null
    } ?: return null
    val cleaned = candidate.trim()
    return cleaned.takeIf { it.length == 11 && it.all { ch -> ch.isLetterOrDigit() || ch == '_' || ch == '-' } }
}

private fun cleanYouTubePageTitle(rawTitle: String?): String {
    val trimmed = rawTitle.orEmpty()
        .replace(" - YouTube", "", ignoreCase = true)
        .replace("YouTube", "", ignoreCase = true)
        .trim()
    return trimmed.ifBlank { "Video YouTube" }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Link video disalin!", Toast.LENGTH_SHORT).show()
}

private fun readFromClipboard(context: Context): String {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return ""
    val item = cm.primaryClip?.getItemAt(0) ?: return ""
    return item.coerceToText(context)?.toString()?.trim().orEmpty()
}

private fun isYouTubeHost(url: String): Boolean {
    val host = runCatching { Uri.parse(url).host?.lowercase().orEmpty() }.getOrDefault("")
    return host.contains("youtube.com") || host.contains("youtu.be")
}

private fun enqueueDirectMediaDownload(
    context: Context,
    rawUrl: String,
    isAudioMp3: Boolean
): Boolean {
    val parsed = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return false
    val scheme = parsed.scheme?.lowercase().orEmpty()
    if (scheme != "http" && scheme != "https") return false
    val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return false
    val extLabel = if (isAudioMp3) "mp3" else "mp4"
    val guessedName = URLUtil.guessFileName(
        rawUrl,
        null,
        if (isAudioMp3) "audio/mpeg" else "video/mp4"
    ).let { name ->
        if (name.endsWith(".$extLabel", ignoreCase = true)) name
        else "${name.substringBeforeLast('.')}.$extLabel"
    }
    val subDir = if (isAudioMp3) Environment.DIRECTORY_MUSIC else Environment.DIRECTORY_MOVIES
    return runCatching {
        val req = DownloadManager.Request(parsed)
            .setTitle(guessedName)
            .setDescription("LEMBATA PRIME • Unduhan $extLabel")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(true)
            .setDestinationInExternalPublicDir(subDir, "LEMBATA_EDIT/$guessedName")
        dm.enqueue(req)
        true
    }.getOrDefault(false)
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun YouTubeOfficialWebExplorer(
    targetUrl: String,
    navToken: Int,
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
    canSwitchToCatalog: Boolean,
    onSwitchToCatalog: () -> Unit,
    onSelectTab: (String) -> Unit,
    onOpenSupportUs: () -> Unit,
    onOpenDownloadManager: () -> Unit,
    onOpenExternal: (String) -> Unit,
    onRecordOfflineDownload: (YouTubeVideoUi, Boolean) -> Unit,
    onOpenDownloadOptions: (YouTubeVideoUi) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = LocalLembataColors.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var pageProgress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var hasError by remember { mutableStateOf(false) }
    var currentUrl by remember { mutableStateOf(targetUrl) }
    var currentPageTitle by remember { mutableStateOf("") }
    var lastLoadedToken by remember { mutableIntStateOf(-1) }
    var fullscreenView by remember { mutableStateOf<View?>(null) }
    var fullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    // Full-screen chrome controls
    var isImmersive by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showPastePanel by remember { mutableStateOf(false) }

    // 2 Paste columns for MP4 & MP3
    var mp4LinkInput by remember { mutableStateOf("") }
    var mp3LinkInput by remember { mutableStateOf("") }
    var pasteStatusMsg by remember { mutableStateOf<String?>(null) }

    val activeVideoId = remember(currentUrl) { extractYouTubeVideoId(currentUrl) }
    val activeWatchUrl = remember(activeVideoId, currentUrl) {
        activeVideoId?.let { "https://www.youtube.com/watch?v=$it" } ?: currentUrl
    }
    val activeVideoUi = remember(activeVideoId, currentPageTitle) {
        activeVideoId?.let { id ->
            YouTubeVideoUi(
                id = id,
                title = cleanYouTubePageTitle(currentPageTitle),
                channelTitle = "YouTube Mobile",
                channelId = "",
                thumbnailUrl = "https://i.ytimg.com/vi/$id/hqdefault.jpg",
                description = "Diputar melalui YouTube Mobile",
                publishedAt = ""
            )
        }
    }

    val handleLinkDownload: (String, Boolean) -> Unit = { raw, isMp3 ->
        val cleaned = raw.trim()
        when {
            cleaned.isBlank() -> {
                pasteStatusMsg = "Tempel link terlebih dahulu di kolom ${if (isMp3) "MP3" else "MP4"}."
            }
            !cleaned.startsWith("http://", true) && !cleaned.startsWith("https://", true) -> {
                pasteStatusMsg = "Link harus diawali dengan http:// atau https://"
            }
            isYouTubeHost(cleaned) -> {
                val ytId = extractYouTubeVideoId(cleaned)
                if (ytId != null) {
                    val title = if (ytId == activeVideoId) cleanYouTubePageTitle(currentPageTitle) else "Video YouTube ($ytId)"
                    val item = YouTubeVideoUi(
                        id = ytId,
                        title = title,
                        channelTitle = "YouTube",
                        channelId = "",
                        thumbnailUrl = "https://i.ytimg.com/vi/$ytId/hqdefault.jpg",
                        description = if (isMp3) "Audio (MP3) • Offline Resmi" else "Video (MP4) • Offline Resmi",
                        publishedAt = ""
                    )
                    onRecordOfflineDownload(item, isMp3)
                    pasteStatusMsg = "Tersimpan ke Unduhan. Sesuai kebijakan YouTube, ekstraksi stream langsung diblokir — membuka ${if (isMp3) "YouTube Music" else "YouTube"} resmi."
                    onOpenExternal(
                        if (isMp3) "https://music.youtube.com/watch?v=$ytId"
                        else "https://www.youtube.com/watch?v=$ytId"
                    )
                } else {
                    pasteStatusMsg = "Link YouTube tidak berisi ID video yang valid."
                }
            }
            else -> {
                val ok = enqueueDirectMediaDownload(context, cleaned, isMp3)
                pasteStatusMsg = if (ok) {
                    "Mengunduh file ${if (isMp3) "MP3 ke Music/LEMBATA_EDIT" else "MP4 ke Movies/LEMBATA_EDIT"}!"
                } else {
                    "Gagal memulai unduhan. Pastikan link berupa file media langsung."
                }
            }
        }
    }

    val exitFullscreen: () -> Unit = {
        fullscreenCallback?.onCustomViewHidden()
        fullscreenCallback = null
        fullscreenView = null
    }

    BackHandler(enabled = fullscreenView != null || isImmersive || canGoBack) {
        when {
            fullscreenView != null -> exitFullscreen()
            isImmersive -> isImmersive = false
            else -> webViewRef?.goBack()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, webViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    webViewRef?.onResume()
                    webViewRef?.resumeTimers()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    webViewRef?.onPause()
                    CookieManager.getInstance().flush()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(Unit) {
        onDispose {
            exitFullscreen()
            CookieManager.getInstance().flush()
            webViewRef?.apply {
                stopLoading()
                loadUrl("about:blank")
                clearHistory()
                destroy()
            }
            webViewRef = null
        }
    }

    Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Ultra-compact slim toolbar (hidden when immersive full-screen is active)
            AnimatedVisibility(visible = !isImmersive) {
                Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { webViewRef?.goBack() },
                            enabled = canGoBack,
                            modifier = Modifier.testTag("yt_web_back")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", modifier = Modifier.size(20.dp))
                        }
                        IconButton(
                            onClick = { webViewRef?.goForward() },
                            enabled = canGoForward,
                            modifier = Modifier.testTag("yt_web_forward")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Maju", modifier = Modifier.size(20.dp))
                        }
                        IconButton(
                            onClick = {
                                hasError = false
                                webViewRef?.loadUrl("https://m.youtube.com/")
                            },
                            modifier = Modifier.testTag("yt_web_home")
                        ) {
                            Icon(Icons.Default.Home, contentDescription = "Beranda YouTube", tint = ext.goldAccent, modifier = Modifier.size(20.dp))
                        }
                        Text(
                            text = if (activeVideoId != null) cleanYouTubePageTitle(currentPageTitle) else "YouTube",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(
                            onClick = { showSearchBar = !showSearchBar },
                            modifier = Modifier.testTag("yt_web_search_toggle")
                        ) {
                            Icon(Icons.Default.Search, contentDescription = "Cari video", tint = ext.goldAccent, modifier = Modifier.size(20.dp))
                        }
                        IconButton(
                            onClick = {
                                isImmersive = true
                                showSearchBar = false
                                showPastePanel = false
                            },
                            modifier = Modifier.testTag("yt_web_fullscreen")
                        ) {
                            Icon(Icons.Default.Fullscreen, contentDescription = "Layar penuh", modifier = Modifier.size(22.dp))
                        }
                        Box {
                            IconButton(
                                onClick = { showMoreMenu = true },
                                modifier = Modifier.testTag("yt_web_more_menu")
                            ) {
                                Icon(Icons.Default.MoreVert, contentDescription = "Menu lainnya", modifier = Modifier.size(20.dp))
                            }
                            DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Muat Ulang") },
                                    leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                                    onClick = { showMoreMenu = false; hasError = false; webViewRef?.reload() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Daftar Unduhan") },
                                    leadingIcon = { Icon(Icons.Default.Download, contentDescription = null, tint = ext.goldAccent) },
                                    onClick = { showMoreMenu = false; onOpenDownloadManager() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Riwayat") },
                                    onClick = { showMoreMenu = false; onSelectTab("Riwayat") }
                                )
                                DropdownMenuItem(
                                    text = { Text("Favorit") },
                                    onClick = { showMoreMenu = false; onSelectTab("Favorit") }
                                )
                                DropdownMenuItem(
                                    text = { Text("Tonton Nanti") },
                                    onClick = { showMoreMenu = false; onSelectTab("Tonton Nanti") }
                                )
                                DropdownMenuItem(
                                    text = { Text("Dukung Kami") },
                                    leadingIcon = { Icon(Icons.Default.VolunteerActivism, contentDescription = null, tint = ext.goldAccent) },
                                    onClick = { showMoreMenu = false; onOpenSupportUs() }
                                )
                                if (canSwitchToCatalog) {
                                    DropdownMenuItem(
                                        text = { Text("Mode Katalog API") },
                                        leadingIcon = { Icon(Icons.Default.OndemandVideo, contentDescription = null) },
                                        onClick = { showMoreMenu = false; onSwitchToCatalog() }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Buka di Aplikasi YouTube") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = YouTubeRed) },
                                    onClick = { showMoreMenu = false; onOpenExternal(activeWatchUrl) }
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = showSearchBar) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = query,
                                onValueChange = onQueryChange,
                                placeholder = { Text("Cari video YouTube...") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("youtube_search_input"),
                                shape = RoundedCornerShape(12.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    onSubmitSearch(query)
                                    showSearchBar = false
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent),
                                modifier = Modifier.height(50.dp).testTag("youtube_search_button")
                            ) {
                                Icon(Icons.Default.Search, contentDescription = "Cari", tint = ext.onAccent)
                            }
                        }
                    }
                }
            }

            if (isLoading && pageProgress in 1..99) {
                LinearProgressIndicator(
                    progress = { pageProgress / 100f },
                    modifier = Modifier.fillMaxWidth().height(3.dp),
                    color = ext.goldAccent,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                )
            }

            // Full-width, full-height edge-to-edge WebView
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            configureYouTubeWebView(this)
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                    val url = request?.url?.toString().orEmpty()
                                    if (url.startsWith("http://") || url.startsWith("https://")) {
                                        return false
                                    }
                                    // Silently block YouTube mobile app-hijack redirects (intent://, vnd.youtube://)
                                    // so video playback continues seamlessly in-app!
                                    return true
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                                    isLoading = true
                                    hasError = false
                                    if (!url.isNullOrBlank()) currentUrl = url
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    isLoading = false
                                    if (!url.isNullOrBlank()) currentUrl = url
                                    val t = view?.title.orEmpty()
                                    if (t.isNotBlank()) currentPageTitle = t
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                    CookieManager.getInstance().flush()
                                }

                                override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                                    if (!url.isNullOrBlank()) currentUrl = url
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?
                                ) {
                                    // Only show error page for real main-frame network failures (ignore transient/intent blocks)
                                    if (request?.isForMainFrame == true &&
                                        error?.errorCode != ERROR_UNSUPPORTED_SCHEME &&
                                        error?.errorCode != ERROR_UNKNOWN
                                    ) {
                                        isLoading = false
                                        hasError = true
                                    }
                                }
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    pageProgress = newProgress
                                }

                                override fun onReceivedTitle(view: WebView?, title: String?) {
                                    if (!title.isNullOrBlank()) currentPageTitle = title
                                }

                                override fun onPermissionRequest(request: PermissionRequest?) {
                                    if (request == null) return
                                    // Grant DRM protected media ID so YouTube adaptive streams don't stop after a few seconds
                                    val protectedMedia = request.resources.filter {
                                        it == PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID
                                    }.toTypedArray()
                                    if (protectedMedia.isNotEmpty()) {
                                        request.grant(protectedMedia)
                                    } else {
                                        request.deny()
                                    }
                                }

                                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                    if (view == null) return
                                    if (fullscreenView != null) {
                                        callback?.onCustomViewHidden()
                                        return
                                    }
                                    fullscreenView = view
                                    fullscreenCallback = callback
                                }

                                override fun onHideCustomView() {
                                    fullscreenCallback = null
                                    fullscreenView = null
                                }
                            }
                            lastLoadedToken = navToken
                            loadUrl(targetUrl)
                            webViewRef = this
                        }
                    },
                    update = { web ->
                        if (navToken != lastLoadedToken) {
                            lastLoadedToken = navToken
                            hasError = false
                            web.loadUrl(targetUrl)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                if (hasError) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.WifiOff, contentDescription = null, tint = ext.goldAccent, modifier = Modifier.size(44.dp))
                            Spacer(Modifier.height(12.dp))
                            Text("Tidak dapat memuat YouTube", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Periksa koneksi internet Anda lalu coba muat ulang.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = {
                                        hasError = false
                                        webViewRef?.loadUrl(currentUrl.ifBlank { targetUrl })
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent)
                                ) {
                                    Text("Coba Lagi", color = ext.onAccent)
                                }
                                OutlinedButton(onClick = { onOpenExternal(currentUrl.ifBlank { targetUrl }) }) {
                                    Text("Buka Aplikasi YouTube")
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Dock: Salin Link (when video active) + Collapsible 2-Column MP4/MP3 Paste Panel
            AnimatedVisibility(visible = !isImmersive) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 4.dp
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Compact single action row so WebView stays tall & full screen
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (activeVideoUi != null) {
                                Button(
                                    onClick = {
                                        copyToClipboard(context, "Link YouTube", activeWatchUrl)
                                        showPastePanel = true
                                        pasteStatusMsg = "Link video disalin! Tempel ke kolom MP4 atau MP3 di bawah."
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("yt_web_copy_link")
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, tint = ext.onAccent, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Salin Link", color = ext.onAccent, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .border(1.dp, ext.goldAccent.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { showPastePanel = !showPastePanel }
                                    .testTag("yt_web_toggle_paste_panel"),
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null, tint = ext.goldAccent, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (showPastePanel) "Tutup Kolom MP4 / MP3" else "Tempel Link MP4 / MP3",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(
                                        imageVector = if (showPastePanel) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                                        contentDescription = null,
                                        tint = ext.goldAccent
                                    )
                                }
                            }

                            if (activeVideoUi != null) {
                                IconButton(
                                    onClick = { onOpenDownloadOptions(activeVideoUi) },
                                    modifier = Modifier.testTag("yt_web_download_options")
                                ) {
                                    Icon(
                                        Icons.Default.BookmarkBorder,
                                        contentDescription = "Opsi offline resmi",
                                        tint = ext.goldAccent
                                    )
                                }
                            }
                        }

                        // Expandable 2-Column Paste Area (MP4 & MP3)
                        AnimatedVisibility(visible = showPastePanel) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // Column 1: MP4 (Video)
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .border(1.dp, YouTubeRed.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.Videocam, contentDescription = null, tint = YouTubeRed, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    "Download MP4",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = YouTubeRed,
                                                    maxLines = 1
                                                )
                                            }
                                            OutlinedTextField(
                                                value = mp4LinkInput,
                                                onValueChange = { mp4LinkInput = it },
                                                placeholder = { Text("Tempel link...", maxLines = 1) },
                                                singleLine = true,
                                                textStyle = MaterialTheme.typography.bodySmall,
                                                trailingIcon = {
                                                    IconButton(
                                                        onClick = {
                                                            val clip = readFromClipboard(context)
                                                            if (clip.isNotBlank()) mp4LinkInput = clip
                                                            else Toast.makeText(context, "Clipboard kosong", Toast.LENGTH_SHORT).show()
                                                        },
                                                        modifier = Modifier.testTag("yt_paste_mp4")
                                                    ) {
                                                        Icon(Icons.Default.ContentPaste, contentDescription = "Tempel link MP4", modifier = Modifier.size(18.dp))
                                                    }
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.fillMaxWidth().testTag("yt_input_mp4")
                                            )
                                            Button(
                                                onClick = { handleLinkDownload(mp4LinkInput, false) },
                                                colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(48.dp)
                                                    .testTag("yt_web_download_video")
                                            ) {
                                                Icon(Icons.Default.Download, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Unduh MP4", color = Color.White, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                            }
                                        }
                                    }

                                    // Column 2: MP3 (Audio)
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .border(1.dp, ext.goldAccent.copy(alpha = 0.55f), RoundedCornerShape(12.dp)),
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.Audiotrack, contentDescription = null, tint = ext.goldAccent, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    "Download MP3",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = ext.goldAccent,
                                                    maxLines = 1
                                                )
                                            }
                                            OutlinedTextField(
                                                value = mp3LinkInput,
                                                onValueChange = { mp3LinkInput = it },
                                                placeholder = { Text("Tempel link...", maxLines = 1) },
                                                singleLine = true,
                                                textStyle = MaterialTheme.typography.bodySmall,
                                                trailingIcon = {
                                                    IconButton(
                                                        onClick = {
                                                            val clip = readFromClipboard(context)
                                                            if (clip.isNotBlank()) mp3LinkInput = clip
                                                            else Toast.makeText(context, "Clipboard kosong", Toast.LENGTH_SHORT).show()
                                                        },
                                                        modifier = Modifier.testTag("yt_paste_mp3")
                                                    ) {
                                                        Icon(Icons.Default.ContentPaste, contentDescription = "Tempel link MP3", modifier = Modifier.size(18.dp))
                                                    }
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.fillMaxWidth().testTag("yt_input_mp3")
                                            )
                                            Button(
                                                onClick = { handleLinkDownload(mp3LinkInput, true) },
                                                colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(48.dp)
                                                    .testTag("yt_web_download_audio")
                                            ) {
                                                Icon(Icons.Default.Download, contentDescription = null, tint = ext.onAccent, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Unduh MP3", color = ext.onAccent, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                            }
                                        }
                                    }
                                }

                                Text(
                                    text = pasteStatusMsg
                                        ?: "Link media langsung diunduh ke folder LEMBATA_EDIT. Link YouTube disimpan ke Unduhan & dibuka melalui YouTube / YouTube Music resmi.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Floating exit-fullscreen button when in immersive mode
        if (isImmersive) {
            IconButton(
                onClick = { isImmersive = false },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .background(ObsidianBlack.copy(alpha = 0.65f), CircleShape)
                    .testTag("yt_web_exit_fullscreen")
            ) {
                Icon(Icons.Default.FullscreenExit, contentDescription = "Keluar layar penuh", tint = Color.White)
            }
        }
    }

    fullscreenView?.let { fsView ->
        Dialog(
            onDismissRequest = exitFullscreen,
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                AndroidView(
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            (fsView.parent as? ViewGroup)?.removeView(fsView)
                            addView(
                                fsView,
                                FrameLayout.LayoutParams(
                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                    FrameLayout.LayoutParams.MATCH_PARENT
                                )
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

