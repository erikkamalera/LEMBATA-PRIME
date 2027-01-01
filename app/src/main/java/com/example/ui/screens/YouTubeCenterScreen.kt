package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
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
import androidx.compose.material.icons.filled.Hd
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
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.filled.History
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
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
@Composable
fun OfficialYouTubePlayerCard(
    video: YouTubeVideoUi,
    isFavorite: Boolean,
    isWatchLater: Boolean,
    onToggleFavorite: () -> Unit,
    onToggleWatchLater: () -> Unit,
    onOpenDownloadOptions: () -> Unit,
    onClose: () -> Unit,
    onPrevVideo: (() -> Unit)? = null,
    onNextVideo: (() -> Unit)? = null,
    nextVideoTitle: String? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val ext = LocalLembataColors.current
    val safeVideoId = remember(video.id) { sanitizeYouTubeVideoId(video.id) }
    val watchUrl = remember(safeVideoId) { buildYouTubeDesktopWatchUrl(safeVideoId) }
    val mobileWatchUrl = remember(safeVideoId) { buildYouTubeMobileWatchUrl(safeVideoId) }
    val directEmbedUrl = remember(safeVideoId) { buildYouTubeDirectEmbedUrl(safeVideoId) }

    var isLoading by remember(video.id) { mutableStateOf(true) }
    var hasLoadError by remember(video.id) { mutableStateOf(false) }
    var useMobileWatchMode by remember(video.id) { mutableStateOf(false) }
    // Default ON: blocks AV1/VP9 so YouTube negotiates universally hardware-decoded H.264 (fixes audio-only black video)
    var forceH264 by remember(video.id) { mutableStateOf(true) }
    var healthState by remember(video.id) { mutableStateOf(YouTubePlaybackHealth.LOADING) }
    var statusBadgeText by remember(video.id) { mutableStateOf<String?>(null) }
    var showBlankVideoBanner by remember(video.id) { mutableStateOf(false) }
    var playbackRate by remember(video.id) { mutableStateOf(1.0f) }
    var isLoopEnabled by remember(video.id) { mutableStateOf(false) }
    var autoNextEnabled by remember { mutableStateOf(true) }
    var isMuted by remember(video.id) { mutableStateOf(false) }
    var webViewRef by remember(video.id) { mutableStateOf<WebView?>(null) }
    var loadedKey by remember(video.id) { mutableStateOf("") }
    var isDisposed by remember(video.id) { mutableStateOf(false) }
    var reloadNonce by remember(video.id) { mutableIntStateOf(0) }
    var webViewMountKey by remember(video.id) { mutableIntStateOf(0) }
    var fullscreenView by remember { mutableStateOf<View?>(null) }
    var fullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    // Always keep fresh references for WebView callbacks to avoid stale closures
    val latestMobileMode by rememberUpdatedState(useMobileWatchMode)
    val latestForceH264 by rememberUpdatedState(forceH264)
    val latestLoopEnabled by rememberUpdatedState(isLoopEnabled)
    val latestIsMuted by rememberUpdatedState(isMuted)
    val latestAutoNextEnabled by rememberUpdatedState(autoNextEnabled)
    val latestOnNextVideo by rememberUpdatedState(onNextVideo)

    val loadIntoWebView: (WebView, Boolean, Boolean, Int) -> Unit = { web, mobileMode, h264Mode, nonce ->
        if (!isDisposed) {
            hasLoadError = false
            isLoading = true
            showBlankVideoBanner = false
            healthState = YouTubePlaybackHealth.LOADING
            loadedKey = "${safeVideoId}_${if (mobileMode) "web" else "embed"}_${if (h264Mode) "h264" else "auto"}_$nonce"
            if (safeVideoId.isBlank()) {
                isLoading = false
                hasLoadError = true
                healthState = YouTubePlaybackHealth.ERROR
            } else {
                runCatching {
                    web.onResume()
                    web.resumeTimers()
                    web.stopLoading()
                    if (mobileMode) {
                        web.loadUrl(mobileWatchUrl)
                    } else {
                        web.loadUrl(directEmbedUrl, mapOf("Referer" to YOUTUBE_EMBED_REFERER))
                    }
                }.onFailure {
                    isLoading = false
                    hasLoadError = true
                    healthState = YouTubePlaybackHealth.ERROR
                }
            }
        }
    }

    val openExternal: (String) -> Unit = { url ->
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    val exitFs: () -> Unit = {
        fullscreenCallback?.onCustomViewHidden()
        fullscreenCallback = null
        fullscreenView = null
    }

    // Re-inject video fix & SPA hook shortly after load / reload
    LaunchedEffect(video.id, useMobileWatchMode, forceH264, reloadNonce, webViewRef) {
        val web = webViewRef ?: return@LaunchedEffect
        delay(650L)
        if (!isDisposed && webViewRef === web) {
            injectYouTubeVideoFix(
                webView = web,
                forceH264 = forceH264,
                isEmbedPage = !useMobileWatchMode,
                pinWatchPlayer = useMobileWatchMode
            )
            web.evaluateJavascript(
                "window.lpSetLoop && window.lpSetLoop($latestLoopEnabled); window.lpSetMuted && window.lpSetMuted($latestIsMuted);",
                null
            )
        }
        delay(1500L)
        if (!isDisposed && webViewRef === web) {
            injectYouTubeVideoFix(
                webView = web,
                forceH264 = forceH264,
                isEmbedPage = !useMobileWatchMode,
                pinWatchPlayer = useMobileWatchMode
            )
            web.evaluateJavascript("window.lpAutoStart && window.lpAutoStart();", null)
        }
    }

    DisposableEffect(lifecycleOwner, webViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    if (!isDisposed) {
                        webViewRef?.onResume()
                        webViewRef?.resumeTimers()
                    }
                }
                Lifecycle.Event.ON_PAUSE -> {
                    webViewRef?.onPause()
                    runCatching { CookieManager.getInstance().flush() }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(video.id) {
        onDispose {
            isDisposed = true
            exitFs()
            runCatching { CookieManager.getInstance().flush() }
            webViewRef?.apply {
                stopLoading()
                loadUrl("about:blank")
                clearHistory()
                (parent as? ViewGroup)?.removeView(this)
                destroy()
            }
            webViewRef = null
        }
    }

    // Keep the WebView container UNCLIPPED (no RoundedCornerShape clip / alpha / offscreen layer
    // around the WebView itself) so hardware MediaCodec video overlays always composite properly.
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ObsidianBlack)
            .border(1.dp, ext.goldAccent.copy(alpha = 0.55f))
    ) {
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
                        "Video gagal dimuat. Coba Mode Web H.264 atau buka di aplikasi YouTube resmi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                forceH264 = true
                                useMobileWatchMode = true
                                statusBadgeText = "Mode Web H.264"
                                showBlankVideoBanner = false
                                isLoading = true
                                healthState = YouTubePlaybackHealth.LOADING
                                reloadNonce++
                                webViewMountKey++
                                hasLoadError = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent),
                            modifier = Modifier.testTag("yt_error_retry_web")
                        ) {
                            Text("Mode Web", color = ext.onAccent)
                        }
                        Button(
                            onClick = { openExternal(watchUrl) },
                            colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed),
                            modifier = Modifier.testTag("yt_error_open_youtube")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                            Spacer(Modifier.width(6.dp))
                            Text("YouTube", color = Color.White)
                        }
                    }
                }
            } else {
                key(video.id, webViewMountKey) {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                configureSharedYouTubeWebView(this, desktopMode = false)
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                        val url = request?.url?.toString().orEmpty()
                                        if (url.startsWith("http://") || url.startsWith("https://")) {
                                            return false
                                        }
                                        if (url.startsWith("intent://")) {
                                            runCatching {
                                                val parsed = Intent.parseUri(url, Intent.URI_INTENT_SCHEME)
                                                val fallback = parsed.getStringExtra("browser_fallback_url")
                                                if (!fallback.isNullOrBlank() && fallback.startsWith("http")) {
                                                    view?.loadUrl(fallback)
                                                }
                                            }
                                        }
                                        // Absorb automatic YouTube app-hijack intents so playback stays in-app
                                        return true
                                    }

                                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                        super.onPageStarted(view, url, favicon)
                                        if (webViewRef !== view) return
                                        injectYouTubeVideoFix(
                                            webView = view,
                                            forceH264 = latestForceH264,
                                            isEmbedPage = !latestMobileMode,
                                            pinWatchPlayer = latestMobileMode
                                        )
                                    }

                                    override fun onPageCommitVisible(view: WebView?, url: String?) {
                                        super.onPageCommitVisible(view, url)
                                        if (webViewRef !== view) return
                                        isLoading = false
                                        injectYouTubeVideoFix(
                                            webView = view,
                                            forceH264 = latestForceH264,
                                            isEmbedPage = !latestMobileMode,
                                            pinWatchPlayer = latestMobileMode
                                        )
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        if (webViewRef !== view) return
                                        isLoading = false
                                        injectYouTubeVideoFix(
                                            webView = view,
                                            forceH264 = latestForceH264,
                                            isEmbedPage = !latestMobileMode,
                                            pinWatchPlayer = latestMobileMode
                                        )
                                        view?.evaluateJavascript(
                                            "window.lpSetLoop && window.lpSetLoop($latestLoopEnabled); window.lpSetMuted && window.lpSetMuted($latestIsMuted); window.lpAutoStart && window.lpAutoStart();",
                                            null
                                        )
                                        runCatching { CookieManager.getInstance().flush() }
                                    }

                                    override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                                        super.doUpdateVisitedHistory(view, url, isReload)
                                        if (webViewRef !== view) return
                                        injectYouTubeVideoFix(
                                            webView = view,
                                            forceH264 = latestForceH264,
                                            isEmbedPage = !latestMobileMode,
                                            pinWatchPlayer = latestMobileMode
                                        )
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        error: WebResourceError?
                                    ) {
                                        if (webViewRef !== view) return
                                        if (request?.isForMainFrame == true && error?.errorCode != ERROR_UNSUPPORTED_SCHEME) {
                                            if (!latestMobileMode) {
                                                useMobileWatchMode = true
                                                statusBadgeText = "Mode Web aktif"
                                                reloadNonce++
                                                view?.let { loadIntoWebView(it, true, latestForceH264, reloadNonce) }
                                            } else {
                                                isLoading = false
                                                hasLoadError = true
                                                healthState = YouTubePlaybackHealth.ERROR
                                            }
                                        }
                                    }

                                    override fun onReceivedHttpError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        errorResponse: WebResourceResponse?
                                    ) {
                                        if (webViewRef !== view) return
                                        if (request?.isForMainFrame == true && (errorResponse?.statusCode ?: 0) >= 400) {
                                            if (!latestMobileMode) {
                                                useMobileWatchMode = true
                                                statusBadgeText = "Mode Web aktif"
                                                reloadNonce++
                                                view?.let { loadIntoWebView(it, true, latestForceH264, reloadNonce) }
                                            } else {
                                                isLoading = false
                                                hasLoadError = true
                                                healthState = YouTubePlaybackHealth.ERROR
                                            }
                                        }
                                    }

                                    override fun onRenderProcessGone(
                                        view: WebView?,
                                        detail: android.webkit.RenderProcessGoneDetail?
                                    ): Boolean {
                                        if (webViewRef === view) {
                                            webViewRef = null
                                            isLoading = false
                                            hasLoadError = true
                                            healthState = YouTubePlaybackHealth.ERROR
                                        }
                                        return true
                                    }
                                }
                                webChromeClient = object : WebChromeClient() {
                                    override fun getDefaultVideoPoster(): Bitmap =
                                        createDefaultVideoPosterBitmap()

                                    override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                                        val msg = consoleMessage?.message().orEmpty()
                                        if (msg.startsWith("YT_VIDEO_OK:")) {
                                            post {
                                                if (!isDisposed && webViewRef === this@apply) {
                                                    healthState = YouTubePlaybackHealth.VIDEO_OK
                                                    showBlankVideoBanner = false
                                                    isLoading = false
                                                }
                                            }
                                            return true
                                        }
                                        if (msg.startsWith("YT_VIDEO_BLANK:")) {
                                            post {
                                                if (isDisposed || webViewRef !== this@apply) return@post
                                                if (!latestForceH264) {
                                                    // Step 1: force H.264 codec and reload
                                                    forceH264 = true
                                                    statusBadgeText = "Beralih ke H.264"
                                                    reloadNonce++
                                                    loadIntoWebView(this@apply, latestMobileMode, true, reloadNonce)
                                                } else if (!latestMobileMode) {
                                                    // Step 2: switch to first-party m.youtube.com watch page with H.264
                                                    useMobileWatchMode = true
                                                    statusBadgeText = "Mode Web H.264"
                                                    reloadNonce++
                                                    loadIntoWebView(this@apply, true, true, reloadNonce)
                                                } else {
                                                    // Step 3: show non-blocking hint while keeping playback alive
                                                    healthState = YouTubePlaybackHealth.AUDIO_ONLY_BLANK
                                                    showBlankVideoBanner = true
                                                }
                                            }
                                            return true
                                        }
                                        if (msg.startsWith("YT_PLAYER_ERROR:") && !latestMobileMode) {
                                            post {
                                                if (!isDisposed && webViewRef === this@apply) {
                                                    useMobileWatchMode = true
                                                    statusBadgeText = "Mode Web aktif"
                                                    reloadNonce++
                                                    loadIntoWebView(this@apply, true, latestForceH264, reloadNonce)
                                                }
                                            }
                                            return true
                                        }
                                        if (msg == "YT_PLAYER_ENDED" && !latestLoopEnabled && latestAutoNextEnabled) {
                                            val nextAction = latestOnNextVideo
                                            if (nextAction != null) {
                                                post { if (!isDisposed) nextAction() }
                                                return true
                                            }
                                        }
                                        return super.onConsoleMessage(consoleMessage)
                                    }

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
                                webViewRef = this
                                loadIntoWebView(this, useMobileWatchMode, forceH264, reloadNonce)
                            }
                        },
                        update = { web ->
                            val expectedKey =
                                "${safeVideoId}_${if (useMobileWatchMode) "web" else "embed"}_${if (forceH264) "h264" else "auto"}_$reloadNonce"
                            if (!isDisposed && loadedKey != expectedKey) {
                                loadIntoWebView(web, useMobileWatchMode, forceH264, reloadNonce)
                            }
                        },
                        modifier = Modifier.fillMaxSize().testTag("yt_player_webview")
                    )
                }

                if (isLoading) {
                    CircularProgressIndicator(color = ext.goldAccent, modifier = Modifier.size(34.dp))
                }

                val activeBadge = statusBadgeText ?: if (healthState == YouTubePlaybackHealth.VIDEO_OK && forceH264) "H.264" else null
                if (!activeBadge.isNullOrBlank() && !isLoading) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(99.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .border(0.75.dp, ext.goldAccent.copy(alpha = 0.6f), RoundedCornerShape(99.dp))
                    ) {
                        Text(
                            activeBadge,
                            color = ext.goldAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                if (showBlankVideoBanner) {
                    Surface(
                        color = Color(0xEA0C1232),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(8.dp)
                            .border(1.dp, ext.goldAccent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                            .testTag("yt_blank_video_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Gambar video belum tampil di WebView.",
                                color = Color.White,
                                fontSize = 11.sp,
                                maxLines = 2,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    forceH264 = true
                                    reloadNonce++
                                    webViewRef?.let { loadIntoWebView(it, useMobileWatchMode, true, reloadNonce) }
                                },
                                modifier = Modifier.testTag("yt_blank_retry_btn")
                            ) {
                                Text("Muat Ulang", color = ext.goldAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { openExternal(watchUrl) },
                                colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("yt_blank_open_app_btn")
                            ) {
                                Text("YouTube", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        fullscreenView?.let { fsView ->
            YouTubeFullscreenVideoDialog(
                customView = fsView,
                onDismiss = exitFs
            )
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
                        listOfNotNull(
                            video.channelTitle.takeIf { it.isNotBlank() },
                            video.viewCountLabel.takeIf { it.isNotBlank() }?.let { "$it tayangan" },
                            if (forceH264) "H.264" else "Codec Auto"
                        ).joinToString(" • "),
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
            // Universal transport row (works in both Embed and Web Watch modes via window.lp* helpers)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onPrevVideo != null) {
                    IconButton(onClick = onPrevVideo, modifier = Modifier.testTag("yt_player_prev_btn")) {
                        Icon(Icons.Default.SkipPrevious, contentDescription = "Video sebelumnya", tint = Color.White)
                    }
                }
                IconButton(
                    onClick = { webViewRef?.evaluateJavascript("window.lpSeekBy && window.lpSeekBy(-10);", null) },
                    modifier = Modifier.testTag("yt_player_rewind_10")
                ) {
                    Icon(Icons.Default.Replay10, contentDescription = "Mundur 10 detik", tint = Color.White)
                }
                IconButton(
                    onClick = { webViewRef?.evaluateJavascript("window.lpSeekBy && window.lpSeekBy(10);", null) },
                    modifier = Modifier.testTag("yt_player_forward_10")
                ) {
                    Icon(Icons.Default.Forward10, contentDescription = "Maju 10 detik", tint = Color.White)
                }
                if (onNextVideo != null) {
                    IconButton(onClick = onNextVideo, modifier = Modifier.testTag("yt_player_next_btn")) {
                        Icon(Icons.Default.SkipNext, contentDescription = "Video berikutnya", tint = Color.White)
                    }
                }
                Surface(
                    onClick = {
                        val rates = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                        val nextRate = rates[(rates.indexOfFirst { kotlin.math.abs(it - playbackRate) < 0.05f } + 1) % rates.size]
                        playbackRate = nextRate
                        webViewRef?.evaluateJavascript("window.lpSetRate && window.lpSetRate($nextRate);", null)
                    },
                    color = if (playbackRate != 1.0f) ext.goldAccent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(99.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .border(1.dp, if (playbackRate != 1.0f) ext.goldAccent else Color.White.copy(alpha = 0.22f), RoundedCornerShape(99.dp))
                        .testTag("yt_player_speed_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Default.Speed, contentDescription = "Kecepatan putar", tint = if (playbackRate != 1.0f) ext.goldAccent else Color.White, modifier = Modifier.size(14.dp))
                        Text(
                            "${if (playbackRate == 1.0f || playbackRate == 2.0f) playbackRate.toInt() else playbackRate}×",
                            color = if (playbackRate != 1.0f) ext.goldAccent else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Surface(
                    onClick = {
                        isLoopEnabled = !isLoopEnabled
                        webViewRef?.evaluateJavascript("window.lpSetLoop && window.lpSetLoop($isLoopEnabled);", null)
                    },
                    color = if (isLoopEnabled) ext.goldAccent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(99.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .border(1.dp, if (isLoopEnabled) ext.goldAccent else Color.White.copy(alpha = 0.22f), RoundedCornerShape(99.dp))
                        .testTag("yt_player_loop_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Default.Repeat, contentDescription = "Ulangi video", tint = if (isLoopEnabled) ext.goldAccent else Color.White, modifier = Modifier.size(14.dp))
                        Text(
                            if (isLoopEnabled) "Ulang ON" else "Ulang",
                            color = if (isLoopEnabled) ext.goldAccent else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (onNextVideo != null) {
                    Surface(
                        onClick = { autoNextEnabled = !autoNextEnabled },
                        color = if (autoNextEnabled) ext.goldAccent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(99.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(1.dp, if (autoNextEnabled) ext.goldAccent else Color.White.copy(alpha = 0.22f), RoundedCornerShape(99.dp))
                            .testTag("yt_player_autonext_btn")
                    ) {
                        Text(
                            text = if (autoNextEnabled) "Auto ON" else "Auto OFF",
                            color = if (autoNextEnabled) ext.goldAccent else Color.White.copy(alpha = 0.78f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
                IconButton(
                    onClick = {
                        isMuted = !isMuted
                        webViewRef?.evaluateJavascript("window.lpSetMuted && window.lpSetMuted($isMuted);", null)
                    },
                    modifier = Modifier.testTag("yt_player_mute_btn")
                ) {
                    Icon(
                        if (isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                        contentDescription = if (isMuted) "Bunyikan" else "Bisukan",
                        tint = if (isMuted) YouTubeRed else Color.White
                    )
                }
                IconButton(
                    onClick = {
                        webViewRef?.evaluateJavascript("window.lpToggleFullscreen && window.lpToggleFullscreen();", null)
                    },
                    modifier = Modifier.testTag("yt_player_fullscreen_btn")
                ) {
                    Icon(
                        Icons.Default.Fullscreen,
                        contentDescription = "Layar penuh",
                        tint = ext.goldAccent
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            if (!nextVideoTitle.isNullOrBlank() && onNextVideo != null) {
                Surface(
                    onClick = onNextVideo,
                    color = Color.White.copy(alpha = 0.06f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .border(0.7.dp, ext.goldAccent.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                        .testTag("yt_player_upnext_strip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            "Berikutnya:",
                            color = ext.goldAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1
                        )
                        Text(
                            nextVideoTitle,
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            Icons.Default.SkipNext,
                            contentDescription = "Putar berikutnya",
                            tint = ext.goldAccent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = {
                        val nextH264 = !forceH264
                        forceH264 = nextH264
                        statusBadgeText = if (nextH264) "H.264 ON" else "Codec Auto"
                        reloadNonce++
                        webViewRef?.let { loadIntoWebView(it, useMobileWatchMode, nextH264, reloadNonce) }
                    },
                    color = if (forceH264) ext.goldAccent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(99.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .border(
                            1.dp,
                            if (forceH264) ext.goldAccent else Color.White.copy(alpha = 0.25f),
                            RoundedCornerShape(99.dp)
                        )
                        .testTag("yt_player_h264_toggle")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            Icons.Default.Hd,
                            contentDescription = "Kompatibilitas video H.264",
                            tint = if (forceH264) ext.goldAccent else Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            if (forceH264) "H.264 ON" else "Codec Auto",
                            color = if (forceH264) ext.goldAccent else Color.White,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1
                        )
                    }
                }
                Surface(
                    onClick = {
                        statusBadgeText = null
                        val nextMode = !useMobileWatchMode
                        useMobileWatchMode = nextMode
                        reloadNonce++
                        webViewRef?.let { loadIntoWebView(it, nextMode, forceH264, reloadNonce) }
                    },
                    color = if (useMobileWatchMode) ext.goldAccent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(99.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .border(
                            1.dp,
                            if (useMobileWatchMode) ext.goldAccent else Color.White.copy(alpha = 0.25f),
                            RoundedCornerShape(99.dp)
                        )
                        .testTag("yt_player_mode_toggle")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            if (useMobileWatchMode) Icons.Default.OndemandVideo else Icons.Default.Language,
                            contentDescription = null,
                            tint = if (useMobileWatchMode) ext.goldAccent else Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            if (useMobileWatchMode) "Mode Embed" else "Mode Web",
                            color = if (useMobileWatchMode) ext.goldAccent else Color.White,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1
                        )
                    }
                }
                Button(
                    onClick = { openExternal(watchUrl) },
                    colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("yt_player_open_official")
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("YouTube", color = Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
                IconButton(
                    onClick = onOpenDownloadOptions,
                    modifier = Modifier.testTag("yt_player_offline_options")
                ) {
                    Icon(Icons.Default.Download, contentDescription = "Opsi simpan luring resmi", tint = ext.goldAccent)
                }
                IconButton(
                    onClick = {
                        reloadNonce++
                        webViewRef?.let { loadIntoWebView(it, useMobileWatchMode, forceH264, reloadNonce) }
                    },
                    modifier = Modifier.testTag("yt_player_refresh")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Muat ulang video", tint = Color.White)
                }
                IconButton(
                    onClick = {
                        copyToClipboard(context, "Link YouTube", watchUrl)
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
                    shareText(context, video.title, "${video.title}\n$watchUrl")
                }) {
                    Icon(Icons.Default.Share, contentDescription = "Bagikan video", tint = Color.White)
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
    var activeLibraryTab by remember { mutableStateOf("Feed") } // Feed | Riwayat | Favorit | Nanti
    var offlineDialogVideo by remember { mutableStateOf<YouTubeVideoUi?>(null) }

    LaunchedEffect(Unit) {
        onPauseBackgroundMusic()
    }

    BackHandler(enabled = useNativeFeed && (state.activeVideo != null || activeLibraryTab != "Feed")) {
        if (state.activeVideo != null) {
            onSelectVideo(null)
        } else {
            activeLibraryTab = "Feed"
        }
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
                configureWebView = { configureSharedYouTubeWebView(it) },
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        } else {
            val recordToUi: (YoutubeRecordEntity) -> YouTubeVideoUi = { r ->
                YouTubeVideoUi(
                    id = r.videoId,
                    title = r.title,
                    channelTitle = r.channelTitle,
                    channelId = r.channelId,
                    thumbnailUrl = r.thumbnailUrl.ifBlank { "https://i.ytimg.com/vi/${r.videoId}/hqdefault.jpg" },
                    description = r.description,
                    publishedAt = r.publishedAt
                )
            }
            val showingSearchResults = state.query.isNotBlank() && state.results.isNotEmpty()
            val activeList = when (activeLibraryTab) {
                "Riwayat" -> watchHistory.map(recordToUi)
                "Favorit" -> favorites.map(recordToUi)
                "Nanti" -> watchLater.map(recordToUi)
                else -> when {
                    showingSearchResults -> state.results
                    state.trending.isNotEmpty() -> state.trending
                    state.results.isNotEmpty() -> state.results
                    else -> cachedHomeVideos
                }
            }
            val isLoadingNow = activeLibraryTab == "Feed" && state.isLoading
            val activeError = if (activeLibraryTab == "Feed") state.error else null
            val favIds = remember(favorites) { favorites.map { it.videoId }.toSet() }
            val wlIds = remember(watchLater) { watchLater.map { it.videoId }.toSet() }
            val activeIdx = remember(state.activeVideo?.id, activeList) {
                val id = state.activeVideo?.id ?: return@remember -1
                activeList.indexOfFirst { it.id == id && !it.isChannel }
            }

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
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val clipText = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
                            val pastedId = sanitizeYouTubeVideoId(clipText)
                            if (clipText.contains("youtu", ignoreCase = true) && pastedId.length >= 6) {
                                onPauseBackgroundMusic()
                                onSelectVideo(
                                    YouTubeVideoUi(
                                        id = pastedId,
                                        title = "Video YouTube ($pastedId)",
                                        channelTitle = "Diputar dari tautan",
                                        channelId = "",
                                        thumbnailUrl = "https://i.ytimg.com/vi/$pastedId/hqdefault.jpg",
                                        description = clipText,
                                        publishedAt = ""
                                    )
                                )
                                Toast.makeText(context, "Memutar tautan YouTube...", Toast.LENGTH_SHORT).show()
                            } else if (clipText.isNotBlank()) {
                                activeLibraryTab = "Feed"
                                selectedCategory = "Cari"
                                onQueryChange(clipText)
                                onSearch()
                            } else {
                                Toast.makeText(context, "Clipboard kosong", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.testTag("yt_feed_paste_link_btn")
                    ) {
                        Icon(Icons.Default.ContentPaste, contentDescription = "Tempel tautan YouTube", tint = Color.White)
                    }
                    IconButton(
                        onClick = {
                            activeLibraryTab = "Feed"
                            if (state.query.isNotBlank()) onSearch() else onRefreshTrending()
                        },
                        modifier = Modifier.testTag("yt_feed_refresh_btn")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Muat ulang feed", tint = ext.goldAccent)
                    }
                }

                // Library switcher tabs (Feed | Riwayat | Favorit | Nanti)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(
                        Triple("Feed", Icons.Default.OndemandVideo, 0),
                        Triple("Riwayat", Icons.Default.History, watchHistory.size),
                        Triple("Favorit", Icons.Default.Favorite, favorites.size),
                        Triple("Nanti", Icons.Default.Bookmark, watchLater.size)
                    ).forEach { (tab, icon, count) ->
                        val active = activeLibraryTab == tab
                        Surface(
                            onClick = { activeLibraryTab = tab },
                            color = if (active) ext.goldAccent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .border(
                                    1.dp,
                                    if (active) ext.goldAccent else Color.White.copy(alpha = 0.14f),
                                    RoundedCornerShape(10.dp)
                                )
                                .testTag("yt_tab_${tab.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(icon, contentDescription = null, tint = if (active) ext.goldAccent else Color.White.copy(alpha = 0.72f), modifier = Modifier.size(14.dp))
                                Text(
                                    text = if (count > 0) "$tab ($count)" else tab,
                                    color = if (active) ext.goldAccent else Color.White.copy(alpha = 0.85f),
                                    fontSize = 11.sp,
                                    fontWeight = if (active) FontWeight.Black else FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    if (activeLibraryTab == "Feed") {
                        Spacer(Modifier.width(4.dp))
                        listOf("video" to "Video", "channel" to "Channel").forEach { (tVal, tLbl) ->
                            val isSel = state.selectedType.equals(tVal, ignoreCase = true)
                            Surface(
                                onClick = {
                                    onTypeChange(tVal)
                                    if (state.query.isNotBlank()) onSearch()
                                },
                                color = if (isSel) YouTubeRed.copy(alpha = 0.25f) else Color.Transparent,
                                shape = RoundedCornerShape(99.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .border(1.dp, if (isSel) YouTubeRed else Color.White.copy(alpha = 0.18f), RoundedCornerShape(99.dp))
                            ) {
                                Text(
                                    text = tLbl,
                                    color = if (isSel) Color.White else Color.White.copy(alpha = 0.68f),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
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
                            shape = RoundedCornerShape(99.dp),
                            modifier = Modifier.minimumInteractiveComponentSize()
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
                    key(sel.id) {
                        Box(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                            OfficialYouTubePlayerCard(
                                video = sel,
                                isFavorite = sel.id in favIds,
                                isWatchLater = sel.id in wlIds,
                                onToggleFavorite = { onToggleFavorite(sel) },
                                onToggleWatchLater = { onToggleWatchLater(sel) },
                                onOpenDownloadOptions = { offlineDialogVideo = sel },
                                onClose = { onSelectVideo(null) },
                                onPrevVideo = if (activeIdx > 0) {
                                    {
                                        val prevV = activeList.getOrNull(activeIdx - 1)
                                        if (prevV != null && !prevV.isChannel) {
                                            onPauseBackgroundMusic()
                                            onSelectVideo(prevV)
                                        }
                                    }
                                } else null,
                                onNextVideo = if (activeIdx in 0 until activeList.lastIndex) {
                                    {
                                        val nextV = activeList.getOrNull(activeIdx + 1)
                                        if (nextV != null && !nextV.isChannel) {
                                            onPauseBackgroundMusic()
                                            onSelectVideo(nextV)
                                        }
                                    }
                                } else null,
                                nextVideoTitle = if (activeIdx in 0 until activeList.lastIndex) {
                                    activeList.getOrNull(activeIdx + 1)?.takeIf { !it.isChannel }?.title
                                } else null
                            )
                        }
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
                                    isPlayingNow = state.activeVideo?.id == video.id,
                                    onClick = {
                                        onPauseBackgroundMusic()
                                        if (video.isChannel) {
                                            useNativeFeed = false
                                            webTargetUrl = "https://m.youtube.com/channel/${Uri.encode(video.id)}"
                                            webNavToken++
                                        } else {
                                            onSelectVideo(video)
                                        }
                                    },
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
    isPlayingNow: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = LocalLembataColors.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(
                if (isPlayingNow) 1.6.dp else 1.dp,
                if (isPlayingNow) ext.goldAccent else ext.borderSubtle,
                RoundedCornerShape(18.dp)
            )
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
                    if (isPlayingNow) {
                        Surface(
                            color = ext.goldAccent,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                        ) {
                            Text(
                                text = "DIPUTAR",
                                color = Color(0xFF140D02),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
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
