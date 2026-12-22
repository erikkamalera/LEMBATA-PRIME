package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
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
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.components.shareText
import com.example.ui.theme.LocalLembataColors

private fun extractYtVideoId(url: String): String? {
    val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return null
    val host = parsed.host?.lowercase().orEmpty()
    if (host.contains("youtu.be")) {
        return parsed.lastPathSegment?.takeIf { it.length >= 6 }
    }
    if (host.contains("youtube.com")) {
        parsed.getQueryParameter("v")?.takeIf { it.length >= 6 }?.let { return it }
        val segs = parsed.pathSegments
        val idx = segs.indexOfFirst { it == "shorts" || it == "embed" || it == "live" }
        if (idx >= 0 && idx + 1 < segs.size) {
            return segs[idx + 1].takeIf { it.length >= 6 }
        }
    }
    return null
}

private fun cleanYtTitle(rawTitle: String?): String {
    val t = rawTitle?.replace(Regex("\\s*-\\s*YouTube\\s*$", RegexOption.IGNORE_CASE), "")?.trim().orEmpty()
    return if (t.isBlank() || t.equals("YouTube", true)) "YouTube Mobile" else t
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
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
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

    var isImmersive by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

    val activeVideoId = remember(currentUrl) { extractYtVideoId(currentUrl) }
    val activeWatchUrl = remember(activeVideoId, currentUrl) {
        activeVideoId?.let { "https://www.youtube.com/watch?v=$it" } ?: currentUrl
    }

    val exitHtmlFullscreen: () -> Unit = {
        fullscreenCallback?.onCustomViewHidden()
        fullscreenCallback = null
        fullscreenView = null
    }

    BackHandler(enabled = fullscreenView != null || isImmersive || showSearchBar || canGoBack) {
        when {
            fullscreenView != null -> exitHtmlFullscreen()
            isImmersive -> isImmersive = false
            showSearchBar -> showSearchBar = false
            canGoBack -> webViewRef?.goBack()
        }
    }

    DisposableEffect(lifecycleOwner, webViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> webViewRef?.onPause()
                Lifecycle.Event.ON_RESUME -> webViewRef?.onResume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { exitHtmlFullscreen() }
            runCatching {
                webViewRef?.stopLoading()
                webViewRef?.destroy()
            }
        }
    }

    LaunchedEffect(navToken, targetUrl) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (lastLoadedToken != navToken) {
            lastLoadedToken = navToken
            hasError = false
            isLoading = true
            wv.loadUrl(targetUrl)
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
                            onClick = {
                                hasError = false
                                isLoading = true
                                pageProgress = 10
                                webViewRef?.loadUrl("https://m.youtube.com/?app=m&persist_app=1")
                            },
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
                                text = if (isLoading && pageProgress in 1..99) "Memuat $pageProgress%..." else "m.youtube.com",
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
                                hasError = false
                                isLoading = true
                                pageProgress = 10
                                val cur = webViewRef?.url.orEmpty()
                                if (cur.isBlank() || cur == "about:blank") {
                                    webViewRef?.loadUrl("https://m.youtube.com/?app=m&persist_app=1")
                                } else {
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
                                        hasError = false
                                        isLoading = true
                                        webViewRef?.reload()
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = query,
                                onValueChange = onQueryChange,
                                placeholder = { Text("Cari video atau channel YouTube...", fontSize = 13.sp) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).testTag("yt_web_search_input")
                            )
                            Button(
                                onClick = {
                                    showSearchBar = false
                                    onSubmitSearch(query)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed, contentColor = Color.White),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(50.dp).testTag("yt_web_search_go")
                            ) {
                                Icon(Icons.Default.Search, contentDescription = "Cari")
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
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            configureWebView(this)
                            setBackgroundColor(android.graphics.Color.BLACK)
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    pageProgress = newProgress
                                    isLoading = newProgress < 100
                                }

                                override fun onReceivedTitle(view: WebView?, title: String?) {
                                    if (!title.isNullOrBlank()) currentPageTitle = title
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
                                        // Redirect bare desktop youtube.com home directly to mobile web home
                                        val lower = url.lowercase()
                                        if (lower == "https://www.youtube.com/" || lower == "https://www.youtube.com" ||
                                            lower == "http://www.youtube.com/" || lower == "http://youtube.com/"
                                        ) {
                                            view?.loadUrl("https://m.youtube.com/?app=m&persist_app=1")
                                            return true
                                        }
                                        return false
                                    }
                                    // Handle Android intent:// URIs by loading browser_fallback_url in-app instead of hijacking out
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
                                    // Absorb vnd.youtube:// / youtube:// / market:// app-redirect schemes so the WebView stays on YouTube
                                    return true
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    isLoading = false
                                    if (!url.isNullOrBlank() && url != "about:blank") {
                                        hasError = false
                                        currentUrl = url
                                    }
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                    val t = view?.title
                                    if (!t.isNullOrBlank() && !t.equals("about:blank", ignoreCase = true)) {
                                        currentPageTitle = t
                                    }
                                    CookieManager.getInstance().flush()
                                }

                                override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                                    super.doUpdateVisitedHistory(view, url, isReload)
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                    if (!url.isNullOrBlank() && url != "about:blank") currentUrl = url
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
                                        hasError = true
                                    }
                                }

                                override fun onRenderProcessGone(
                                    view: WebView?,
                                    detail: android.webkit.RenderProcessGoneDetail?
                                ): Boolean {
                                    isLoading = false
                                    hasError = true
                                    return true
                                }
                            }
                            webViewRef = this
                            lastLoadedToken = navToken
                            loadUrl(targetUrl)
                        }
                    },
                    modifier = Modifier.fillMaxSize().testTag("yt_mobile_webview")
                )

                if (isLoading && !hasError && pageProgress < 45) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xBB090C11)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            androidx.compose.material3.CircularProgressIndicator(
                                color = YouTubeRed,
                                strokeWidth = 2.8.dp,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                "Memuat Beranda YouTube...",
                                color = Color.White.copy(alpha = 0.85f),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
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
                        Text("Periksa koneksi internet Anda lalu coba muat ulang beranda YouTube.", color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(18.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    hasError = false
                                    isLoading = true
                                    pageProgress = 10
                                    webViewRef?.loadUrl("https://m.youtube.com/?app=m&persist_app=1")
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed, contentColor = Color.White)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Muat Ulang")
                            }
                            OutlinedButton(onClick = { onOpenExternal(activeWatchUrl) }) {
                                Text("Buka Resmi", color = Color.White)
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

        // Native HTML5 fullscreen video container
        fullscreenView?.let { custom ->
            AndroidView(
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        setBackgroundColor(android.graphics.Color.BLACK)
                        (custom.parent as? ViewGroup)?.removeView(custom)
                        addView(
                            custom,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
