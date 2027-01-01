package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.net.http.SslError
import android.widget.Toast
import kotlinx.coroutines.delay
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Hd
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.components.shareText
import com.example.ui.theme.LocalLembataColors


private fun cleanYtTitle(rawTitle: String?): String {
    val t = rawTitle?.replace(Regex("\\s*-\\s*YouTube\\s*$", RegexOption.IGNORE_CASE), "")?.trim().orEmpty()
    return if (t.isBlank() || t.equals("YouTube", true)) "Beranda YouTube" else t
}

private fun copyYtLink(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label disalin", Toast.LENGTH_SHORT).show()
}

/**
 * Clean, distraction-free full-screen m.youtube.com WebView browser with zero download features.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun YouTubeCleanWebBrowser(
    targetUrl: String,
    navToken: Int,
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
    onOpenSupportUs: () -> Unit,
    onOpenExternal: (String) -> Unit,
    configureWebView: (WebView) -> Unit,
    onSwitchToFeed: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val ext = LocalLembataColors.current
    val cleanHomeUrl = "https://m.youtube.com/"

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var pageProgress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var hasCommittedPage by remember { mutableStateOf(false) }
    var isTimedOut by remember { mutableStateOf(false) }
    var hasError by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("Periksa koneksi internet Anda lalu coba muat ulang beranda YouTube.") }
    var loadAttempt by remember { mutableIntStateOf(0) }
    var webViewMountKey by remember { mutableIntStateOf(0) }
    var redirectCount by remember { mutableIntStateOf(0) }
    var currentUrl by remember { mutableStateOf(targetUrl) }
    var currentPageTitle by remember { mutableStateOf("") }
    var lastLoadedToken by remember { mutableIntStateOf(-1) }
    var fullscreenView by remember { mutableStateOf<View?>(null) }
    var fullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    var isImmersive by remember { mutableStateOf(false) }
    var isDesktopMode by remember { mutableStateOf(false) }
    // Default ON: forces H.264 (avc1) over AV1/VP9 so YouTube Mobile video always renders visually
    var forceH264 by remember { mutableStateOf(true) }
    var showBlankVideoBanner by remember { mutableStateOf(false) }
    var isDisposed by remember { mutableStateOf(false) }
    var defaultMobileUserAgent by remember { mutableStateOf("") }
    var showSearchBar by remember { mutableStateOf(true) }
    var showMoreMenu by remember { mutableStateOf(false) }

    val latestDesktopMode by rememberUpdatedState(isDesktopMode)
    val latestForceH264 by rememberUpdatedState(forceH264)

    val activeVideoId = remember(currentUrl) { extractYouTubeVideoId(currentUrl) }
    val activeWatchUrl = remember(activeVideoId, currentUrl) {
        activeVideoId?.let { buildYouTubeDesktopWatchUrl(it) } ?: currentUrl
    }

    val exitHtmlFullscreen: () -> Unit = {
        fullscreenCallback?.onCustomViewHidden()
        fullscreenCallback = null
        fullscreenView = null
    }

    val navigateTo: (String) -> Unit = { url ->
        hasError = false
        isTimedOut = false
        showBlankVideoBanner = false
        isLoading = true
        hasCommittedPage = false
        redirectCount = 0
        pageProgress = 8
        loadAttempt++
        currentUrl = url
        val activeWv = webViewRef
        if (activeWv != null) {
            activeWv.onResume()
            activeWv.resumeTimers()
            activeWv.loadUrl(url)
        } else {
            webViewMountKey++
        }
    }

    BackHandler(enabled = fullscreenView != null || isImmersive || showSearchBar || canGoBack) {
        when {
            fullscreenView != null -> exitHtmlFullscreen()
            isImmersive -> isImmersive = false
            showSearchBar -> showSearchBar = false
            canGoBack -> webViewRef?.goBack()
        }
    }

    // Re-apply codec shim & video visibility fix on SPA route transitions
    LaunchedEffect(currentUrl, forceH264, webViewRef) {
        val wv = webViewRef ?: return@LaunchedEffect
        delay(500L)
        if (!isDisposed) injectYouTubeVideoFix(wv, forceH264, isEmbedPage = false)
        delay(1600L)
        if (!isDisposed) injectYouTubeVideoFix(wv, forceH264, isEmbedPage = false)
    }

    DisposableEffect(lifecycleOwner, webViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> webViewRef?.onPause()
                Lifecycle.Event.ON_RESUME -> {
                    if (!isDisposed) {
                        webViewRef?.onResume()
                        webViewRef?.resumeTimers()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            isDisposed = true
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { exitHtmlFullscreen() }
            runCatching {
                webViewRef?.let { wv ->
                    wv.stopLoading()
                    (wv.parent as? ViewGroup)?.removeView(wv)
                    wv.destroy()
                }
            }
        }
    }

    LaunchedEffect(navToken, targetUrl) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (lastLoadedToken != navToken) {
            lastLoadedToken = navToken
            navigateTo(targetUrl)
        }
    }

    // Non-blocking timeout hint if initial WebView page takes >14s (never blocks the WebView underneath)
    LaunchedEffect(loadAttempt, hasCommittedPage, hasError) {
        if (!hasCommittedPage && !hasError) {
            delay(14_000L)
            if (!hasCommittedPage && !hasError) {
                isLoading = false
                isTimedOut = true
            }
        }
    }

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Slim single-row browser bar (auto-hidden in immersive full-screen mode)
            AnimatedVisibility(visible = !isImmersive) {
                Column(modifier = Modifier.fillMaxWidth().background(Color(0xFF070C33))) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { webViewRef?.goBack() },
                            enabled = canGoBack,
                            modifier = Modifier.testTag("yt_web_back")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Kembali",
                                tint = if (canGoBack) Color.White else Color.White.copy(alpha = 0.28f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { webViewRef?.goForward() },
                            enabled = canGoForward,
                            modifier = Modifier.testTag("yt_web_forward")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Maju",
                                tint = if (canGoForward) Color.White else Color.White.copy(alpha = 0.28f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { navigateTo(cleanHomeUrl) },
                            modifier = Modifier.testTag("yt_web_home")
                        ) {
                            Icon(Icons.Default.Home, contentDescription = "Beranda YouTube", tint = YouTubeRed, modifier = Modifier.size(21.dp))
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { showSearchBar = !showSearchBar }
                                .padding(horizontal = 6.dp)
                        ) {
                            Text(
                                text = cleanYtTitle(currentPageTitle),
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when {
                                    isLoading && pageProgress in 1..99 -> "Memuat $pageProgress%..."
                                    isDesktopMode && forceH264 -> "youtube.com • H.264"
                                    isDesktopMode -> "www.youtube.com (Desktop)"
                                    forceH264 -> "m.youtube.com • H.264"
                                    else -> "m.youtube.com"
                                },
                                color = Color.White.copy(alpha = 0.55f),
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = { showSearchBar = !showSearchBar },
                            modifier = Modifier.testTag("yt_web_search_toggle")
                        ) {
                            Icon(
                                if (showSearchBar) Icons.Default.Close else Icons.Default.Search,
                                contentDescription = "Cari di YouTube",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                val cur = webViewRef?.url.orEmpty()
                                if (cur.isBlank() || cur == "about:blank") {
                                    navigateTo(cleanHomeUrl)
                                } else {
                                    hasError = false
                                    isTimedOut = false
                                    isLoading = true
                                    hasCommittedPage = false
                                    redirectCount = 0
                                    pageProgress = 8
                                    loadAttempt++
                                    webViewRef?.reload()
                                }
                            },
                            modifier = Modifier.testTag("yt_web_refresh")
                        ) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = "Segarkan YouTube",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { isImmersive = true },
                            modifier = Modifier.testTag("yt_web_immersive")
                        ) {
                            Icon(
                                Icons.Default.Fullscreen,
                                contentDescription = "Layar penuh",
                                tint = ext.goldAccent,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { showMoreMenu = true },
                                modifier = Modifier.testTag("yt_web_more")
                            ) {
                                Icon(Icons.Default.MoreVert, contentDescription = "Menu lainnya", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                            DropdownMenu(
                                expanded = showMoreMenu,
                                onDismissRequest = { showMoreMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Segarkan Halaman") },
                                    leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        val cur = webViewRef?.url.orEmpty()
                                        if (cur.isBlank() || cur == "about:blank") {
                                            navigateTo(cleanHomeUrl)
                                        } else {
                                            hasError = false
                                            isTimedOut = false
                                            isLoading = true
                                            hasCommittedPage = false
                                            redirectCount = 0
                                            pageProgress = 8
                                            loadAttempt++
                                            webViewRef?.reload()
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Salin Link") },
                                    leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        copyYtLink(context, "Link YouTube", activeWatchUrl)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Bagikan") },
                                    leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        shareText(context, cleanYtTitle(currentPageTitle), activeWatchUrl)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Buka di Aplikasi YouTube") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = YouTubeRed) },
                                    onClick = {
                                        showMoreMenu = false
                                        onOpenExternal(activeWatchUrl)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (forceH264) "Mode Video H.264: ON" else "Mode Video H.264: OFF") },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Hd,
                                            contentDescription = null,
                                            tint = if (forceH264) ext.goldAccent else Color.Gray
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        val nextH264 = !forceH264
                                        forceH264 = nextH264
                                        showBlankVideoBanner = false
                                        Toast.makeText(
                                            context,
                                            if (nextH264) "Kompatibilitas H.264 diaktifkan" else "Mode codec otomatis diaktifkan",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        val cur = webViewRef?.url?.takeIf { it.startsWith("http") } ?: currentUrl.ifBlank { cleanHomeUrl }
                                        navigateTo(cur)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (isDesktopMode) "Beralih ke Mode Mobile" else "Beralih ke Mode Desktop") },
                                    leadingIcon = {
                                        Icon(
                                            if (isDesktopMode) Icons.Default.PhoneAndroid else Icons.Default.DesktopWindows,
                                            contentDescription = null,
                                            tint = ext.goldAccent
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        val nextDesktop = !isDesktopMode
                                        isDesktopMode = nextDesktop
                                        webViewRef?.let { wv ->
                                            if (defaultMobileUserAgent.isBlank()) {
                                                defaultMobileUserAgent = wv.settings.userAgentString
                                            }
                                            wv.settings.userAgentString = if (nextDesktop) {
                                                YOUTUBE_DESKTOP_UA
                                            } else {
                                                defaultMobileUserAgent
                                            }
                                            wv.settings.useWideViewPort = true
                                            wv.settings.loadWithOverviewMode = true
                                            val target = if (nextDesktop) {
                                                currentUrl.replaceFirst(YOUTUBE_MOBILE_HOME_URL, YOUTUBE_DESKTOP_HOME_URL)
                                            } else {
                                                currentUrl.replaceFirst(YOUTUBE_DESKTOP_HOME_URL, YOUTUBE_MOBILE_HOME_URL)
                                            }.ifBlank { if (nextDesktop) YOUTUBE_DESKTOP_HOME_URL else cleanHomeUrl }
                                            navigateTo(target)
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Kembali ke Atas") },
                                    leadingIcon = { Icon(Icons.Default.VerticalAlignTop, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        webViewRef?.evaluateJavascript("window.scrollTo({top:0,behavior:'smooth'});", null)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Bersihkan Cache") },
                                    leadingIcon = { Icon(Icons.Default.DeleteSweep, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        webViewRef?.clearCache(true)
                                        Toast.makeText(context, "Cache WebView dibersihkan", Toast.LENGTH_SHORT).show()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Dukung Kami") },
                                    leadingIcon = { Icon(Icons.Default.VolunteerActivism, contentDescription = null, tint = ext.goldAccent) },
                                    onClick = {
                                        showMoreMenu = false
                                        onOpenSupportUs()
                                    }
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = showSearchBar) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = query,
                                    onValueChange = onQueryChange,
                                    placeholder = {
                                        Text(
                                            "Cari video atau channel YouTube...",
                                            fontSize = 13.sp,
                                            color = Color.White.copy(alpha = 0.55f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    trailingIcon = if (query.isNotBlank()) {
                                        {
                                            IconButton(onClick = { onQueryChange("") }) {
                                                Icon(
                                                    Icons.Default.Close,
                                                    contentDescription = "Hapus pencarian",
                                                    tint = Color.White.copy(alpha = 0.7f),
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
                                            onSubmitSearch(query)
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
                                    modifier = Modifier.weight(1f).testTag("yt_web_search_input")
                                )
                                Button(
                                    onClick = {
                                        keyboardController?.hide()
                                        onSubmitSearch(query)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed, contentColor = Color.White),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.height(50.dp).testTag("yt_web_search_go")
                                ) {
                                    Icon(Icons.Default.Search, contentDescription = "Cari")
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 10.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    "Beranda" to "",
                                    "Musik" to "musik indonesia terbaru",
                                    "Trending" to "trending indonesia",
                                    "Berita" to "berita terkini indonesia",
                                    "Tutorial" to "tutorial edit video android",
                                    "Shorts" to "shorts viral indonesia"
                                ).forEach { (label, qVal) ->
                                    Surface(
                                        onClick = {
                                            keyboardController?.hide()
                                            onQueryChange(qVal)
                                            onSubmitSearch(qVal)
                                        },
                                        color = if (query.equals(qVal, ignoreCase = true) && qVal.isNotBlank()) {
                                            YouTubeRed
                                        } else {
                                            Color.White.copy(alpha = 0.1f)
                                        },
                                        shape = RoundedCornerShape(99.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (isLoading && pageProgress in 1..99) {
                        LinearProgressIndicator(
                            progress = { pageProgress / 100f },
                            color = YouTubeRed,
                            trackColor = Color.White.copy(alpha = 0.08f),
                            modifier = Modifier.fillMaxWidth().height(2.5.dp)
                        )
                    }
                }
            }

            // Full-bleed mobile YouTube WebView canvas
            Box(modifier = Modifier.weight(1f).fillMaxWidth().background(Color.Black)) {
                key(webViewMountKey) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            configureWebView(this)
                            // Keep WebView background transparent so hardware hole-punch video layers remain visible
                            setBackgroundColor(android.graphics.Color.TRANSPARENT)
                            webChromeClient = object : WebChromeClient() {
                                override fun getDefaultVideoPoster(): Bitmap =
                                    createDefaultVideoPosterBitmap()

                                override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                                    val msg = consoleMessage?.message().orEmpty()
                                    if (msg.startsWith("YT_VIDEO_OK:")) {
                                        post {
                                            if (!isDisposed) showBlankVideoBanner = false
                                        }
                                        return true
                                    }
                                    if (msg.startsWith("YT_VIDEO_BLANK:")) {
                                        post {
                                            if (isDisposed) return@post
                                            if (!latestForceH264) {
                                                forceH264 = true
                                                Toast.makeText(
                                                    context,
                                                    "Beralih ke Mode Video H.264 agar gambar tampil...",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                                val cur = url?.takeIf { it.startsWith("http") } ?: currentUrl.ifBlank { cleanHomeUrl }
                                                navigateTo(cur)
                                            } else {
                                                showBlankVideoBanner = true
                                            }
                                        }
                                        return true
                                    }
                                    return super.onConsoleMessage(consoleMessage)
                                }

                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    pageProgress = newProgress
                                    if (newProgress >= 25) {
                                        hasCommittedPage = true
                                        isTimedOut = false
                                    }
                                    isLoading = newProgress < 100
                                }

                                override fun onReceivedTitle(view: WebView?, title: String?) {
                                    if (!title.isNullOrBlank()) {
                                        currentPageTitle = title
                                        if (!title.equals("about:blank", true)) {
                                            hasCommittedPage = true
                                            isTimedOut = false
                                        }
                                    }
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
                                    fullscreenView = null
                                    fullscreenCallback = null
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                    val url = request?.url?.toString().orEmpty()
                                    if (url.isBlank() || url == "about:blank") return false
                                    if (url.startsWith("http://") || url.startsWith("https://")) {
                                        // Redirect bare desktop youtube.com home/search once to mobile web (guarded against loops)
                                        val lower = url.lowercase()
                                        val isBareDesktopHome = lower == "https://www.youtube.com/" ||
                                            lower == "https://www.youtube.com" ||
                                            lower == "http://www.youtube.com/" ||
                                            lower == "http://youtube.com/"
                                        if (!latestDesktopMode && isBareDesktopHome && redirectCount < 1) {
                                            redirectCount++
                                            view?.loadUrl(cleanHomeUrl)
                                            return true
                                        }
                                        if (!latestDesktopMode && lower.startsWith("https://www.youtube.com/results") && redirectCount < 2) {
                                            redirectCount++
                                            view?.loadUrl(url.replaceFirst("https://www.youtube.com/", "https://m.youtube.com/"))
                                            return true
                                        }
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
                                        return true
                                    }
                                    return true
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    super.onPageStarted(view, url, favicon)
                                    injectYouTubeVideoFix(view, latestForceH264, isEmbedPage = false)
                                }

                                override fun onPageCommitVisible(view: WebView?, url: String?) {
                                    super.onPageCommitVisible(view, url)
                                    if (!url.isNullOrBlank() && url != "about:blank") {
                                        hasCommittedPage = true
                                        isTimedOut = false
                                        hasError = false
                                        currentUrl = url
                                    }
                                    injectYouTubeVideoFix(view, latestForceH264, isEmbedPage = false)
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    isLoading = false
                                    if (!url.isNullOrBlank() && url != "about:blank") {
                                        hasCommittedPage = true
                                        isTimedOut = false
                                        hasError = false
                                        currentUrl = url
                                    }
                                    injectYouTubeVideoFix(view, latestForceH264, isEmbedPage = false)
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                    val t = view?.title
                                    if (!t.isNullOrBlank() && !t.equals("about:blank", ignoreCase = true)) {
                                        currentPageTitle = t
                                    }
                                    runCatching { CookieManager.getInstance().flush() }
                                }

                                override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                                    super.doUpdateVisitedHistory(view, url, isReload)
                                    if (webViewRef !== view) return
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                    if (!url.isNullOrBlank() && url != "about:blank") {
                                        val prevVid = extractYouTubeVideoId(currentUrl)
                                        val nextVid = extractYouTubeVideoId(url)
                                        if (prevVid != nextVid) {
                                            showBlankVideoBanner = false
                                        }
                                        currentUrl = url
                                    }
                                    injectYouTubeVideoFix(view, latestForceH264, isEmbedPage = false)
                                }

                                override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                                    if (request?.isForMainFrame != true) return
                                    val code = error?.errorCode ?: 0
                                    val isHardNetworkError = code == ERROR_HOST_LOOKUP ||
                                        code == ERROR_CONNECT ||
                                        code == ERROR_TIMEOUT ||
                                        code == ERROR_IO ||
                                        code == ERROR_FAILED_SSL_HANDSHAKE ||
                                        code == ERROR_BAD_URL
                                    if (isHardNetworkError) {
                                        isLoading = false
                                        isTimedOut = false
                                        errorMessage = error?.description?.toString()
                                            ?.takeIf { it.isNotBlank() }
                                            ?: "Periksa koneksi internet Anda lalu coba muat ulang."
                                        hasError = true
                                    }
                                }

                                override fun onReceivedHttpError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    errorResponse: WebResourceResponse?
                                ) {
                                    if (request?.isForMainFrame != true) return
                                    val code = errorResponse?.statusCode ?: 0
                                    if (code >= 400 && !hasCommittedPage) {
                                        isLoading = false
                                        errorMessage = "Server YouTube merespons HTTP $code. Coba muat ulang atau buka aplikasi YouTube resmi."
                                        hasError = true
                                    }
                                }

                                override fun onReceivedSslError(
                                    view: WebView?,
                                    handler: SslErrorHandler?,
                                    error: SslError?
                                ) {
                                    handler?.cancel()
                                    if (!hasCommittedPage) {
                                        isLoading = false
                                        errorMessage = "Koneksi aman (SSL) ke YouTube gagal diverifikasi. Periksa tanggal perangkat atau jaringan."
                                        hasError = true
                                    }
                                }

                                override fun onRenderProcessGone(
                                    view: WebView?,
                                    detail: android.webkit.RenderProcessGoneDetail?
                                ): Boolean {
                                    if (webViewRef === view) {
                                        webViewRef = null
                                        isLoading = false
                                        errorMessage = "Mesin tampilan WebView berhenti sementara. Ketuk Muat Ulang untuk memulihkan."
                                        hasError = true
                                    }
                                    return true
                                }
                            }
                            webViewRef = this
                            lastLoadedToken = navToken
                            val initialUrl = currentUrl.takeIf { it.startsWith("http") } ?: targetUrl
                            loadUrl(initialUrl)
                        }
                    },
                    modifier = Modifier.fillMaxSize().testTag("yt_mobile_webview")
                )
                }

                // Live WebView stays visible immediately (no blocking full-screen loading overlay!).
                // Progress is shown via the slim LinearProgressIndicator at the top header.

                // Non-blocking fallback banner if initial load took >6s (keeps live WebView visible underneath!)
                if (isTimedOut && !hasError) {
                    Surface(
                        color = Color(0xEE10173A),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(12.dp)
                            .border(1.dp, YouTubeRed.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "WebView YouTube lambat merespons.",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                IconButton(
                                    onClick = { isTimedOut = false }
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Tutup", tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = { navigateTo(cleanHomeUrl) },
                                    colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed, contentColor = Color.White),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Muat Ulang", fontSize = 11.sp, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = onSwitchToFeed,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Feed & Cari", color = ext.goldAccent, fontSize = 11.sp, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { onOpenExternal(activeWatchUrl) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("App Resmi", color = Color.White, fontSize = 11.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                if (hasError) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF0A0D12))
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Default.WifiOff, contentDescription = null, tint = YouTubeRed, modifier = Modifier.size(48.dp))
                        Spacer(Modifier.height(12.dp))
                        Text("Gagal memuat halaman YouTube", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text(errorMessage, color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(18.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    val retryUrl = currentUrl.takeIf { it.startsWith("http") } ?: cleanHomeUrl
                                    navigateTo(retryUrl)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed, contentColor = Color.White)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Muat Ulang")
                            }
                            OutlinedButton(onClick = onSwitchToFeed) {
                                Text("Feed & Cari", color = ext.goldAccent)
                            }
                            OutlinedButton(onClick = { onOpenExternal(activeWatchUrl) }) {
                                Text("Buka Resmi", color = Color.White)
                            }
                        }
                    }
                }

                if (showBlankVideoBanner && !hasError) {
                    Surface(
                        color = Color(0xEE10173A),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(12.dp)
                            .border(1.dp, ext.goldAccent.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                            .testTag("yt_web_blank_banner")
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Gambar video belum tampil di WebView.",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { showBlankVideoBanner = false }) {
                                    Icon(Icons.Default.Close, contentDescription = "Tutup", tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = {
                                        forceH264 = true
                                        showBlankVideoBanner = false
                                        val cur = webViewRef?.url?.takeIf { it.startsWith("http") } ?: currentUrl.ifBlank { cleanHomeUrl }
                                        navigateTo(cur)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent, contentColor = ext.onAccent),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Muat H.264", fontSize = 11.sp, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { onOpenExternal(activeWatchUrl) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("App Resmi", color = Color.White, fontSize = 11.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating restore pill when immersive mode is active
        if (isImmersive && fullscreenView == null) {
            Surface(
                onClick = { isImmersive = false },
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(99.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .minimumInteractiveComponentSize()
                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(99.dp))
                    .testTag("yt_exit_immersive")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.FullscreenExit, contentDescription = "Tampilkan bilah atas", tint = Color.White, modifier = Modifier.size(18.dp))
                    Text("Tampilkan Bar", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // True edge-to-edge HTML5 fullscreen video dialog
        fullscreenView?.let { custom ->
            YouTubeFullscreenVideoDialog(
                customView = custom,
                onDismiss = exitHtmlFullscreen
            )
        }
    }
}
