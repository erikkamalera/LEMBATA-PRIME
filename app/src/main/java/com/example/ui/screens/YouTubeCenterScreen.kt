package com.example.ui.screens

import android.annotation.SuppressLint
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.sp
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
    runCatching {
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(webView, true)
    }

    // Use default hardware-accelerated compositor (explicit LAYER_TYPE_HARDWARE creates blank offscreen textures on many GPUs/emulators)
    webView.setLayerType(View.LAYER_TYPE_NONE, null)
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
        allowContentAccess = true
        setSupportZoom(false)
        builtInZoomControls = false
        displayZoomControls = false
        // Use a clean modern Android Chrome Mobile UA without "; wv" so YouTube serves the full home feed & HTML5 player
        val defaultUa = userAgentString.orEmpty()
        val chromeMatch = Regex("Chrome/(\\d+)").find(defaultUa)
        val chromeMajor = chromeMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        userAgentString = if (defaultUa.isNotBlank() && chromeMajor >= 108) {
            defaultUa
                .replace("; wv", "")
                .replace(Regex("Version/\\d+\\.\\d+\\s*"), "")
                .trim()
        } else {
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.6778.135 Mobile Safari/537.36"
        }
        loadsImagesAutomatically = true
        blockNetworkImage = false
        textZoom = 100
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            safeBrowsingEnabled = true
        }
    }
    webView.overScrollMode = View.OVER_SCROLL_NEVER
    webView.isFocusable = true
    webView.isFocusableInTouchMode = true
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
            src="https://www.youtube.com/embed/$safeId?autoplay=1&playsinline=1&rel=0&modestbranding=1"
            referrerpolicy="strict-origin-when-cross-origin"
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
                                        "https://www.youtube.com",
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
                                    "https://www.youtube.com",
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
                                    "https://www.youtube.com",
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
                        Icon(Icons.Default.Close, contentDescription = "Tutup pemutar", tint = Color.White)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { openExternal("https://www.youtube.com/watch?v=${video.id}") },
                        colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).testTag("yt_player_open_official")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Buka di YouTube", color = Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1)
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
                            contentDescription = "Favorit",
                            tint = ext.goldAccent
                        )
                    }
                    IconButton(onClick = onToggleWatchLater) {
                        Icon(
                            if (isWatchLater) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = "Tonton nanti",
                            tint = Color.White
                        )
                    }
                    IconButton(onClick = {
                        shareText(context, video.title, "${video.title}\nhttps://www.youtube.com/watch?v=${video.id}")
                    }) {
                        Icon(Icons.Default.Share, contentDescription = "Bagikan video", tint = Color.White)
                    }
                    IconButton(onClick = { openExternal("https://www.youtube.com/watch?v=${video.id}") }) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Buka di YouTube", tint = YouTubeRed)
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
                            Text("Unduh Video (Luring Resmi)", style = MaterialTheme.typography.titleSmall)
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
    val keyboardController = LocalSoftwareKeyboardController.current
    val ext = LocalLembataColors.current
    val homeUrl = "https://m.youtube.com/"
    var webTargetUrl by remember { mutableStateOf(homeUrl) }
    var webNavToken by remember { mutableIntStateOf(0) }
    val ytRepo = remember(context) {
        (context.applicationContext as? com.example.LembataPrimeApp)?.youtubeRepository
            ?: com.example.core.data.YouTubeRepository()
    }
    // Default to native Feed & Cari (works with or without API key) with 1-tap switch to live m.youtube.com WebView
    var useNativeFeed by remember { mutableStateOf(true) }
    var cachedHomeVideos by remember {
        mutableStateOf(ytRepo.loadCachedFeed(context, channelId = "HOME_GLOBAL_ID"))
    }
    var selectedCategory by remember { mutableStateOf("Beranda") }
    var offlineDialogVideo by remember { mutableStateOf<YouTubeVideoUi?>(null) }

    LaunchedEffect(Unit) {
        onPauseBackgroundMusic()
    }

    LaunchedEffect(useNativeFeed) {
        if (!useNativeFeed) return@LaunchedEffect
        if (state.trending.isEmpty() && state.results.isEmpty() && !state.isLoading) {
            onRefreshTrending()
        }
    }

    LaunchedEffect(state.trending) {
        if (state.trending.isNotEmpty()) {
            cachedHomeVideos = state.trending
            ytRepo.saveCachedFeed(context, state.trending, channelId = "HOME_GLOBAL_ID")
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFF060A28))) {
        // Slim dual-mode switcher: Feed & Cari (instant real YouTube home/search) <-> Web YouTube (m.youtube.com)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF050826))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = useNativeFeed,
                onClick = { useNativeFeed = true },
                label = { Text("Feed & Cari", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = {
                    Icon(
                        Icons.Default.OndemandVideo,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier.weight(1f).testTag("yt_mode_native_feed")
            )
            FilterChip(
                selected = !useNativeFeed,
                onClick = {
                    useNativeFeed = false
                    val clean = state.query.trim()
                    webTargetUrl = if (clean.isNotBlank()) {
                        "https://m.youtube.com/results?search_query=${Uri.encode(clean)}"
                    } else {
                        homeUrl
                    }
                    webNavToken++
                },
                label = { Text("Web YouTube", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = {
                    Icon(
                        Icons.Default.Language,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier.weight(1f).testTag("yt_mode_webview")
            )
        }

        if (!useNativeFeed) {
            YouTubeCleanWebBrowser(
                targetUrl = webTargetUrl,
                navToken = webNavToken,
                query = state.query,
                onQueryChange = onQueryChange,
                onSubmitSearch = { q ->
                    val clean = q.trim()
                    onQueryChange(clean)
                    webTargetUrl = if (clean.isNotBlank()) {
                        "https://m.youtube.com/results?search_query=${Uri.encode(clean)}"
                    } else {
                        homeUrl
                    }
                    webNavToken++
                },
                onOpenSupportUs = onOpenSupportUs,
                onSwitchToFeed = {
                    useNativeFeed = true
                    if (state.query.isNotBlank()) onSearch() else if (state.trending.isEmpty()) onRefreshTrending()
                },
                onOpenExternal = { url ->
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                },
                configureWebView = ::configureYouTubeWebView,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        } else {
            val showingSearchResults = state.query.isNotBlank() && state.results.isNotEmpty()
            val activeList = when {
                showingSearchResults -> state.results
                state.trending.isNotEmpty() -> state.trending
                state.results.isNotEmpty() -> state.results
                else -> cachedHomeVideos
            }
            val isLoadingNow = state.isLoading
            val activeError = state.error
            val favIds = remember(favorites) { favorites.map { it.videoId }.toSet() }
            val wlIds = remember(watchLater) { watchLater.map { it.videoId }.toSet() }

            Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                // High-contrast YouTube Search Bar with IME Search + Clear button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = onQueryChange,
                        placeholder = {
                            Text(
                                "Cari video atau channel YouTube...",
                                color = Color.White.copy(alpha = 0.55f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        trailingIcon = if (state.query.isNotBlank()) {
                            {
                                IconButton(
                                    onClick = {
                                        onQueryChange("")
                                        selectedCategory = "Beranda"
                                        if (state.trending.isEmpty()) onRefreshTrending()
                                    }
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Hapus kata kunci",
                                        tint = Color.White.copy(alpha = 0.72f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        } else null,
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                keyboardController?.hide()
                                if (state.query.isNotBlank()) {
                                    selectedCategory = "Cari"
                                    onSearch()
                                } else {
                                    selectedCategory = "Beranda"
                                    onRefreshTrending()
                                }
                            }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            cursorColor = YouTubeRed,
                            focusedBorderColor = YouTubeRed,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                            focusedContainerColor = Color(0xFF0E1442),
                            unfocusedContainerColor = Color(0xFF0E1442)
                        ),
                        modifier = Modifier.weight(1f).testTag("yt_feed_search_input")
                    )
                    Button(
                        onClick = {
                            keyboardController?.hide()
                            if (state.query.isNotBlank()) {
                                selectedCategory = "Cari"
                                onSearch()
                            } else {
                                selectedCategory = "Beranda"
                                onRefreshTrending()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed, contentColor = Color.White),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(50.dp).testTag("yt_feed_search_btn")
                    ) {
                        Icon(Icons.Default.Search, contentDescription = "Cari")
                    }
                    IconButton(
                        onClick = {
                            if (state.query.isNotBlank()) onSearch() else onRefreshTrending()
                        },
                        modifier = Modifier.testTag("yt_feed_refresh_btn")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Muat ulang feed", tint = ext.goldAccent)
                    }
                }

                // Category chips for instant YouTube Home browsing & Video/Channel toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(
                        "Beranda" to "",
                        "Trending" to "trending indonesia terbaru",
                        "Musik" to "musik indonesia terbaru",
                        "Berita" to "berita terkini indonesia",
                        "Tutorial" to "tutorial editing video android",
                        "Karaoke" to "karaoke lagu indonesia",
                        "Gaming" to "gaming indonesia terbaru"
                    ).forEach { (label, queryVal) ->
                        val active = selectedCategory == label
                        Surface(
                            onClick = {
                                keyboardController?.hide()
                                selectedCategory = label
                                onQueryChange(queryVal)
                                if (queryVal.isBlank()) {
                                    onTypeChange("video")
                                    onRefreshTrending()
                                } else {
                                    onTypeChange("video")
                                    onSearch()
                                }
                            },
                            color = if (active) YouTubeRed else Color.White.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(99.dp)
                        ) {
                            Text(
                                text = label,
                                color = Color.White,
                                fontSize = 11.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                if (isLoadingNow && activeList.isNotEmpty()) {
                    LinearProgressIndicator(
                        color = YouTubeRed,
                        trackColor = Color.White.copy(alpha = 0.1f),
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(2.5.dp)
                    )
                }

                state.activeVideo?.let { sel ->
                    Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                        OfficialYouTubePlayerCard(
                            video = sel,
                            isFavorite = sel.id in favIds,
                            isWatchLater = sel.id in wlIds,
                            onToggleFavorite = { onToggleFavorite(sel) },
                            onToggleWatchLater = { onToggleWatchLater(sel) },
                            onOpenDownloadOptions = { offlineDialogVideo = sel },
                            onClose = { onSelectVideo(null) }
                        )
                    }
                }

                when {
                    isLoadingNow && activeList.isEmpty() -> {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(color = YouTubeRed)
                                Text(
                                    if (state.query.isNotBlank()) "Mencari '${state.query}' di YouTube..."
                                    else "Memuat Beranda YouTube...",
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                    activeError != null && activeList.isEmpty() -> {
                        Column(
                            modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.WifiOff, contentDescription = null, tint = YouTubeRed, modifier = Modifier.size(44.dp))
                            Spacer(Modifier.height(10.dp))
                            Text(activeError, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { if (state.query.isNotBlank()) onSearch() else onRefreshTrending() },
                                    colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed, contentColor = Color.White)
                                ) {
                                    Text("Coba Lagi")
                                }
                                OutlinedButton(onClick = {
                                    useNativeFeed = false
                                    val clean = state.query.trim()
                                    webTargetUrl = if (clean.isNotBlank()) {
                                        "https://m.youtube.com/results?search_query=${Uri.encode(clean)}"
                                    } else homeUrl
                                    webNavToken++
                                }) {
                                    Text("Web YouTube", color = ext.goldAccent)
                                }
                                OutlinedButton(onClick = {
                                    runCatching {
                                        val target = if (state.query.isNotBlank()) {
                                            "https://www.youtube.com/results?search_query=${Uri.encode(state.query.trim())}"
                                        } else "https://www.youtube.com/"
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
                                    }
                                }) {
                                    Text("App Resmi", color = Color.White)
                                }
                            }
                        }
                    }
                    activeList.isEmpty() -> {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            LuxuryEmptyState(
                                icon = Icons.Default.OndemandVideo,
                                title = "Tidak ada video ditemukan",
                                description = "Coba kata kunci lain, muat ulang beranda, atau buka Web YouTube langsung.",
                                actionLabel = "Muat Ulang",
                                onAction = {
                                    if (state.query.isNotBlank()) onSearch() else onRefreshTrending()
                                }
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth().testTag("yt_native_feed_list"),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (state.query.isNotBlank() && showingSearchResults) {
                                item(key = "yt_search_header") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Hasil pencarian: \"${state.query.trim()}\" (${activeList.size})",
                                            color = Color.White.copy(alpha = 0.85f),
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(onClick = {
                                            onQueryChange("")
                                            selectedCategory = "Beranda"
                                            if (state.trending.isEmpty()) onRefreshTrending()
                                        }) {
                                            Text("Beranda", color = ext.goldAccent)
                                        }
                                    }
                                }
                            }
                            items(activeList, key = { it.id }) { video ->
                                YouTubeVideoCard(
                                    video = video,
                                    isFavorite = video.id in favIds,
                                    isWatchLater = video.id in wlIds,
                                    onClick = { onSelectVideo(video) },
                                    onToggleFavorite = { onToggleFavorite(video) },
                                    onToggleWatchLater = { onToggleWatchLater(video) },
                                    showShareButton = true
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    offlineDialogVideo?.let { video ->
        YouTubeOfflineOptionsDialog(
            video = video,
            onSaveWatchLater = { onToggleWatchLater(video) },
            onOpenDownloadManager = onOpenDownloadManager,
            onRecordOffline = { audioOnly -> onRecordOfflineDownload(video, audioOnly) },
            onDismiss = { offlineDialogVideo = null }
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
                        contentDescription = "Putar video",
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
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(YouTubeRed.copy(alpha = 0.2f))
                            .border(1.dp, YouTubeRed.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = video.channelTitle.trim().firstOrNull()?.uppercase() ?: "Y",
                            color = YouTubeRed,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            video.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        val meta = listOfNotNull(
                            video.channelTitle.takeIf { it.isNotBlank() },
                            video.viewCountLabel.takeIf { it.isNotBlank() }?.let { "$it tayangan" },
                            video.publishedAt.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                        if (meta.isNotBlank()) {
                            Text(
                                meta,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (video.description.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        video.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    if (showShareButton) {
                        IconButton(onClick = {
                            shareText(context, video.title, "${video.title}\nhttps://www.youtube.com/watch?v=${video.id}")
                        }) {
                            Icon(Icons.Default.Share, contentDescription = "Bagikan video", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    }
                    IconButton(onClick = onToggleFavorite) {
                        Icon(if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, contentDescription = "Favorit", tint = ext.goldAccent, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onToggleWatchLater) {
                        Icon(if (isWatchLater) Icons.Default.Bookmark else Icons.Default.BookmarkBorder, contentDescription = "Tonton nanti", tint = ext.goldAccent, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager ?: return
    cm.setPrimaryClip(android.content.ClipData.newPlainText(label, text))
    android.widget.Toast.makeText(context, "$label disalin", android.widget.Toast.LENGTH_SHORT).show()
}
