package com.example.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

internal const val YOUTUBE_MOBILE_HOME_URL = "https://m.youtube.com/"
internal const val YOUTUBE_DESKTOP_HOME_URL = "https://www.youtube.com/"
internal const val YOUTUBE_EMBED_REFERER = "https://www.youtube.com/"

internal const val YOUTUBE_MOBILE_UA_FALLBACK =
    "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.6778.135 Mobile Safari/537.36"

internal const val YOUTUBE_DESKTOP_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

internal enum class YouTubePlaybackHealth {
    LOADING,
    VIDEO_OK,
    AUDIO_ONLY_BLANK,
    ERROR
}

internal fun Context.findHostActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

internal fun sanitizeYouTubeVideoId(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return ""
    if (Regex("^[A-Za-z0-9_-]{11}$").matches(trimmed)) return trimmed
    val parsed = runCatching { Uri.parse(trimmed) }.getOrNull()
    val rawHost = parsed?.host
    if (parsed != null && !rawHost.isNullOrBlank()) {
        val host = rawHost.lowercase()
        if (host.contains("youtu.be")) {
            val seg = parsed.lastPathSegment?.replace(Regex("[^A-Za-z0-9_-]"), "").orEmpty()
            if (seg.length >= 6) return seg
        }
        if (host.contains("youtube.com") || host.contains("youtube-nocookie.com")) {
            parsed.getQueryParameter("v")
                ?.replace(Regex("[^A-Za-z0-9_-]"), "")
                ?.takeIf { it.length >= 6 }
                ?.let { return it }
            val segs = parsed.pathSegments
            val idx = segs.indexOfFirst { it == "shorts" || it == "embed" || it == "live" }
            if (idx >= 0 && idx + 1 < segs.size) {
                val seg = segs[idx + 1].replace(Regex("[^A-Za-z0-9_-]"), "")
                if (seg.length >= 6) return seg
            }
        }
    }
    return trimmed.replace(Regex("[^A-Za-z0-9_-]"), "")
}

internal fun extractYouTubeVideoId(url: String): String? {
    val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return null
    val host = parsed.host?.lowercase().orEmpty()
    if (host.contains("youtu.be")) {
        return parsed.lastPathSegment?.replace(Regex("[^A-Za-z0-9_-]"), "")?.takeIf { it.length >= 6 }
    }
    if (host.contains("youtube.com") || host.contains("youtube-nocookie.com")) {
        parsed.getQueryParameter("v")
            ?.replace(Regex("[^A-Za-z0-9_-]"), "")
            ?.takeIf { it.length >= 6 }
            ?.let { return it }
        val segs = parsed.pathSegments
        val idx = segs.indexOfFirst { it == "shorts" || it == "embed" || it == "live" }
        if (idx >= 0 && idx + 1 < segs.size) {
            return segs[idx + 1].replace(Regex("[^A-Za-z0-9_-]"), "").takeIf { it.length >= 6 }
        }
    }
    return null
}

/**
 * Direct first-party embed URL (avoids nested cross-origin wrapper iframes and
 * youtube-nocookie origin mismatches that frequently cause black video / Error 153).
 */
internal fun buildYouTubeDirectEmbedUrl(videoId: String): String {
    val safeId = sanitizeYouTubeVideoId(videoId)
    if (safeId.isBlank()) return ""
    return "https://www.youtube.com/embed/$safeId" +
        "?autoplay=1&playsinline=1&rel=0&modestbranding=1&fs=1&enablejsapi=1&hl=id&iv_load_policy=3" +
        "&origin=https://www.youtube.com&widget_referrer=https://www.youtube.com/"
}

internal fun buildYouTubeMobileWatchUrl(videoId: String): String {
    val safeId = sanitizeYouTubeVideoId(videoId)
    if (safeId.isBlank()) return YOUTUBE_MOBILE_HOME_URL
    return "https://m.youtube.com/watch?v=$safeId&playsinline=1"
}

internal fun buildYouTubeDesktopWatchUrl(videoId: String): String {
    val safeId = sanitizeYouTubeVideoId(videoId)
    if (safeId.isBlank()) return YOUTUBE_DESKTOP_HOME_URL
    return "https://www.youtube.com/watch?v=$safeId"
}

/**
 * Small 1x1 black poster bitmap so Chromium never flashes a broken grey play icon
 * before the first decoded video frame paints.
 */
internal fun createDefaultVideoPosterBitmap(): Bitmap =
    Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).apply {
        eraseColor(AndroidColor.BLACK)
    }

/**
 * Builds the in-page JavaScript helper injected directly into youtube.com / m.youtube.com:
 * 1) Filters AV1 always (and VP9/VP8/WebM/HEVC in H.264 compatible mode) so YouTube's
 *    HTML5/DASH player negotiates universally hardware-decoded H.264 (avc1) + AAC/MP4,
 *    preventing the classic "audio plays, video black" Android WebView bug.
 * 2) Forces visible, inline, properly scaled <video> styling without GPU-breaking translateZ(0),
 *    and when [pinWatchPlayer] is true pins the m.youtube.com player edge-to-edge in 16:9 card view.
 * 3) Monitors videoWidth/videoHeight + inline error cards (resetting on SPA navigation) and reports
 *    YT_VIDEO_OK, YT_VIDEO_BLANK, or YT_PLAYER_ERROR.
 * 4) Exposes universal window.lpSeekBy / lpSetRate / lpSetMuted / lpSetLoop / lpPlay / lpAutoStart / lpToggleFullscreen helpers.
 */
internal fun buildYouTubeVideoFixScript(
    forceH264: Boolean,
    isEmbedPage: Boolean = false,
    pinWatchPlayer: Boolean = false
): String {
    val blockedPattern = if (forceH264) {
        "/av01|av1|vp09|vp9|vp8|webm|hev1|hvc1|hevc/i"
    } else {
        "/av01|av1/i"
    }
    val pageCss = when {
        isEmbedPage -> """
            html, body {
              margin: 0 !important;
              padding: 0 !important;
              width: 100% !important;
              height: 100% !important;
              background: #000 !important;
              overflow: hidden !important;
            }
            #player, .html5-video-player, .html5-video-container {
              width: 100% !important;
              height: 100% !important;
              background: #000 !important;
            }
            video, video.html5-main-video {
              display: block !important;
              visibility: visible !important;
              opacity: 1 !important;
              width: 100% !important;
              height: 100% !important;
              left: 0 !important;
              top: 0 !important;
              object-fit: contain !important;
              background: transparent !important;
            }
        """
        pinWatchPlayer -> """
            html, body {
              margin: 0 !important;
              padding: 0 !important;
              width: 100vw !important;
              height: 100vh !important;
              background: #000 !important;
              overflow: hidden !important;
            }
            ytm-mobile-topbar-renderer,
            ytm-pivot-bar-renderer,
            ytm-single-column-watch-next-results-renderer,
            ytm-engagement-panel-section-list-renderer,
            ytm-upsell-dialog-renderer,
            .ytm-upsell-dialog-renderer,
            ytm-mealbar-promo-renderer,
            .open-app-banner,
            ytm-promoted-sparkles-web-renderer,
            .watch-below-the-player,
            ytm-watch-metadata,
            ytm-item-section-renderer {
              display: none !important;
            }
            #player-container-id,
            .player-container {
              position: fixed !important;
              top: 0 !important;
              left: 0 !important;
              right: 0 !important;
              bottom: 0 !important;
              width: 100vw !important;
              height: 100vh !important;
              max-width: 100vw !important;
              max-height: 100vh !important;
              z-index: 2147483000 !important;
              margin: 0 !important;
              padding: 0 !important;
              background: #000 !important;
            }
            .html5-video-player,
            .html5-video-container {
              width: 100% !important;
              height: 100% !important;
              background: #000 !important;
            }
            video, video.html5-main-video {
              display: block !important;
              visibility: visible !important;
              opacity: 1 !important;
              width: 100% !important;
              height: 100% !important;
              left: 0 !important;
              top: 0 !important;
              object-fit: contain !important;
              background: transparent !important;
            }
        """
        else -> """
            #player-container-id, .player-container, .html5-video-player {
              background: #000 !important;
            }
            video, video.html5-main-video {
              display: block !important;
              visibility: visible !important;
              opacity: 1 !important;
              object-fit: contain !important;
              background: transparent !important;
            }
            ytm-upsell-dialog-renderer, .ytm-upsell-dialog-renderer,
            ytm-mealbar-promo-renderer,
            .open-app-banner, ytm-promoted-sparkles-web-renderer {
              display: none !important;
            }
        """
    }
    val sanitizedCss = pageCss.replace("\n", " ").replace("'", "\\'")
    val isEmbedLiteral = if (isEmbedPage) "true" else "false"
    return """
        (function() {
          var LP_FORCE_H264 = $forceH264;
          var LP_BLOCKED_CODEC = $blockedPattern;
          var LP_IS_EMBED = $isEmbedLiteral;

          // 1. Codec compatibility shim (applied once per document; re-updated when mode changes)
          window.__lpCodecBlocked = LP_BLOCKED_CODEC;
          window.__lpForceH264 = LP_FORCE_H264;
          window.__lpIsEmbed = LP_IS_EMBED;
          if (!window.__lpCodecShimInstalled) {
            window.__lpCodecShimInstalled = true;
            try {
              var origCanPlay = HTMLMediaElement.prototype.canPlayType;
              HTMLMediaElement.prototype.canPlayType = function(type) {
                if (typeof type === 'string' && window.__lpCodecBlocked.test(type)) {
                  return '';
                }
                return origCanPlay.call(this, type);
              };
            } catch (e) {}

            try {
              if (window.MediaSource && typeof window.MediaSource.isTypeSupported === 'function') {
                var origIsSupported = window.MediaSource.isTypeSupported.bind(window.MediaSource);
                window.MediaSource.isTypeSupported = function(mimeType) {
                  if (typeof mimeType === 'string' && window.__lpCodecBlocked.test(mimeType)) {
                    return false;
                  }
                  return origIsSupported(mimeType);
                };
              }
            } catch (e) {}

            try {
              if (navigator.mediaCapabilities && typeof navigator.mediaCapabilities.decodingInfo === 'function') {
                var origDecodingInfo = navigator.mediaCapabilities.decodingInfo.bind(navigator.mediaCapabilities);
                navigator.mediaCapabilities.decodingInfo = function(config) {
                  try {
                    var ct = config && config.video && config.video.contentType;
                    if (typeof ct === 'string' && window.__lpCodecBlocked.test(ct)) {
                      return Promise.resolve({ supported: false, smooth: false, powerEfficient: false });
                    }
                  } catch (inner) {}
                  return origDecodingInfo(config);
                };
              }
            } catch (e) {}
          }

          // 2. Ensure video elements stay inline, visible, and properly sized
          try {
            var styleId = 'lp-yt-video-fix-style';
            var st = document.getElementById(styleId);
            if (!st) {
              st = document.createElement('style');
              st.id = styleId;
              (document.head || document.documentElement).appendChild(st);
            }
            st.textContent = '$sanitizedCss';
          } catch (e) {}

          function getActiveVideo() {
            var vids = document.querySelectorAll('video');
            var best = null;
            for (var i = 0; i < vids.length; i++) {
              var v = vids[i];
              if (!v) continue;
              v.setAttribute('playsinline', '');
              v.setAttribute('webkit-playsinline', '');
              v.playsInline = true;
              if (!best || v.currentTime > best.currentTime || (!v.paused && best.paused)) {
                best = v;
              }
            }
            return best;
          }

          // 3. Universal player controls (works on youtube.com/embed & m.youtube.com/watch)
          window.lpLoopEnabled = !!window.lpLoopEnabled;
          window.lpSeekBy = function(sec) {
            try {
              var v = getActiveVideo();
              if (v) v.currentTime = Math.max(0, (v.currentTime || 0) + sec);
            } catch (e) {}
          };
          window.lpSetRate = function(rate) {
            try {
              var v = getActiveVideo();
              if (v) v.playbackRate = rate;
            } catch (e) {}
          };
          window.lpSetMuted = function(m) {
            try {
              var v = getActiveVideo();
              if (v) v.muted = !!m;
            } catch (e) {}
          };
          window.lpSetLoop = function(l) {
            window.lpLoopEnabled = !!l;
            try {
              var v = getActiveVideo();
              if (v) v.loop = !!l;
            } catch (e) {}
          };
          window.lpPlay = function() {
            try {
              var v = getActiveVideo();
              if (v && v.paused) {
                var p = v.play();
                if (p && typeof p.catch === 'function') p.catch(function() {});
              }
            } catch (e) {}
          };
          window.lpAutoStart = function() {
            try {
              var v = getActiveVideo();
              if (v && v.paused && !v.ended && (v.currentTime || 0) < 0.25) {
                var p = v.play();
                if (p && typeof p.catch === 'function') p.catch(function() {});
              }
            } catch (e) {}
          };
          window.lpToggleFullscreen = function() {
            try {
              if (document.fullscreenElement || document.webkitFullscreenElement) {
                if (document.exitFullscreen) document.exitFullscreen();
                else if (document.webkitExitFullscreen) document.webkitExitFullscreen();
                return;
              }
              var target = document.querySelector('#player-container-id, .html5-video-player') || getActiveVideo();
              if (target) {
                if (target.requestFullscreen) target.requestFullscreen();
                else if (target.webkitRequestFullscreen) target.webkitRequestFullscreen();
                else {
                  var v = getActiveVideo();
                  if (v && v.webkitEnterFullscreen) v.webkitEnterFullscreen();
                }
              }
            } catch (e) {}
          };

          function resetWatchdogForUrlIfNeeded() {
            var curHref = (window.location && window.location.href) ? String(window.location.href) : '';
            if (window.__lpLastHref !== curHref) {
              window.__lpLastHref = curHref;
              window.__lpBlankReported = false;
              window.__lpVideoOkReported = false;
              window.__lpErrReported = false;
            }
          }

          function checkInlinePlayerErrors() {
            try {
              if (window.__lpErrReported) return;
              var selectors = '.ytp-error-content-wrap-reason, .ytp-error-content-wrap-subreason, ytm-player-error-message-renderer, .player-error-container, #error-screen';
              var els = document.querySelectorAll(selectors);
              for (var i = 0; i < els.length; i++) {
                var el = els[i];
                if (!el) continue;
                var txt = (el.textContent || '').trim();
                var rect = el.getBoundingClientRect ? el.getBoundingClientRect() : null;
                var visible = !rect || (rect.width > 10 && rect.height > 10);
                if (txt.length > 0 && visible) {
                  var v = getActiveVideo();
                  var isPlayingOk = v && v.videoWidth > 0 && !v.paused;
                  if (!isPlayingOk) {
                    window.__lpErrReported = true;
                    console.error('YT_PLAYER_ERROR:EMBED_BLOCKED');
                    return;
                  }
                }
              }
            } catch (e) {}
          }

          resetWatchdogForUrlIfNeeded();

          // 4. Bind video lifecycle, blank-frame & inline-error watchdog once per window
          if (!window.__lpVideoWatchdogInstalled) {
            window.__lpVideoWatchdogInstalled = true;
            window.__lpLastHref = (window.location && window.location.href) ? String(window.location.href) : '';
            window.__lpBlankReported = false;
            window.__lpVideoOkReported = false;
            window.__lpErrReported = false;

            setInterval(function() {
              try {
                resetWatchdogForUrlIfNeeded();
                checkInlinePlayerErrors();
                var v = getActiveVideo();
                if (!v) return;
                if (!v.__lpBoundEvents) {
                  v.__lpBoundEvents = true;
                  v.addEventListener('ended', function() {
                    if (window.lpLoopEnabled) {
                      try { v.currentTime = 0; v.play(); } catch (err) {}
                    } else {
                      console.log('YT_PLAYER_ENDED');
                    }
                  });
                  v.addEventListener('error', function() {
                    var errCode = (v.error && v.error.code) ? v.error.code : 'MEDIA';
                    console.error('YT_PLAYER_ERROR:' + errCode);
                  });
                  v.addEventListener('playing', function() {
                    window.__lpBlankReported = false;
                    v.style.visibility = 'visible';
                    v.style.opacity = '1';
                    v.style.display = 'block';
                  });
                }
                if (v.loop !== window.lpLoopEnabled) {
                  v.loop = window.lpLoopEnabled;
                }
                var rect = v.getBoundingClientRect ? v.getBoundingClientRect() : null;
                var hasBox = !rect || (rect.width > 10 && rect.height > 10);
                if (v.videoWidth > 0 && v.videoHeight > 0 && hasBox) {
                  if (!window.__lpVideoOkReported) {
                    window.__lpVideoOkReported = true;
                    console.log('YT_VIDEO_OK:' + v.videoWidth + 'x' + v.videoHeight);
                  }
                } else if (!v.paused && v.readyState >= 2 && v.currentTime > 1.8 && v.videoWidth === 0) {
                  if (!window.__lpBlankReported) {
                    window.__lpBlankReported = true;
                    console.warn('YT_VIDEO_BLANK:' + (window.__lpForceH264 ? 'H264' : 'AUTO'));
                  }
                }
              } catch (e) {}
            }, 1000);
          }

          checkInlinePlayerErrors();
        })();
    """.trimIndent()
}

internal fun resolvePreferredMobileUserAgent(rawUa: String?): String {
    val defaultUa = rawUa.orEmpty()
    val chromeMatch = Regex("Chrome/(\\d+)").find(defaultUa)
    val chromeMajor = chromeMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
    return if (defaultUa.isNotBlank() && chromeMajor >= 108) {
        defaultUa
            .replace("; wv", "")
            .replace(Regex("Version/\\d+\\.\\d+\\s*"), "")
            .trim()
    } else {
        YOUTUBE_MOBILE_UA_FALLBACK
    }
}

@SuppressLint("SetJavaScriptEnabled")
internal fun configureSharedYouTubeWebView(
    webView: WebView,
    desktopMode: Boolean = false
) {
    webView.layoutParams = ViewGroup.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT
    )

    runCatching {
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(webView, true)
    }

    // Keep default hardware-accelerated window pipeline (LAYER_TYPE_NONE).
    // Do NOT force LAYER_TYPE_SOFTWARE (breaks video) or LAYER_TYPE_HARDWARE (creates
    // blank offscreen FBO textures over MediaCodec overlays on many Android GPUs/emulators).
    webView.setLayerType(View.LAYER_TYPE_NONE, null)
    // Transparent WebView background avoids painting opaque black over behind-the-view
    // hole-punched video surfaces; the Compose container underneath supplies the black backdrop.
    webView.setBackgroundColor(AndroidColor.TRANSPARENT)
    webView.keepScreenOn = true
    webView.isVerticalScrollBarEnabled = false
    webView.isHorizontalScrollBarEnabled = false
    webView.overScrollMode = View.OVER_SCROLL_NEVER
    webView.isFocusable = true
    webView.isFocusableInTouchMode = true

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
        userAgentString = if (desktopMode) {
            YOUTUBE_DESKTOP_UA
        } else {
            resolvePreferredMobileUserAgent(userAgentString)
        }
        loadsImagesAutomatically = true
        blockNetworkImage = false
        textZoom = 100
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            safeBrowsingEnabled = true
        }
    }

    runCatching {
        webView.onResume()
        webView.resumeTimers()
    }
}

internal fun injectYouTubeVideoFix(
    webView: WebView?,
    forceH264: Boolean,
    isEmbedPage: Boolean,
    pinWatchPlayer: Boolean = false
) {
    if (webView == null) return
    val script = buildYouTubeVideoFixScript(
        forceH264 = forceH264,
        isEmbedPage = isEmbedPage,
        pinWatchPlayer = pinWatchPlayer
    )
    runCatching { webView.evaluateJavascript(script, null) }
}

/**
 * True edge-to-edge fullscreen container for HTML5 <video> custom views.
 * Unlocks sensor orientation while active and safely restores the Activity's
 * previous orientation when closed.
 */
@Composable
internal fun YouTubeFullscreenVideoDialog(
    customView: View,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val activity = context.findHostActivity()
        val previousOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            activity?.requestedOrientation = previousOrientation
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler(onBack = onDismiss)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            AndroidView(
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        setBackgroundColor(AndroidColor.BLACK)
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        (customView.parent as? ViewGroup)?.removeView(customView)
                        addView(
                            customView,
                            FrameLayout.LayoutParams(
                                FrameLayout.LayoutParams.MATCH_PARENT,
                                FrameLayout.LayoutParams.MATCH_PARENT
                            )
                        )
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            Surface(
                onClick = onDismiss,
                color = Color.Black.copy(alpha = 0.62f),
                shape = RoundedCornerShape(99.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .safeDrawingPadding()
                    .padding(16.dp)
                    .minimumInteractiveComponentSize()
                    .border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(99.dp))
                    .testTag("yt_fullscreen_exit_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        Icons.Default.FullscreenExit,
                        contentDescription = "Keluar layar penuh",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        "Keluar",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
