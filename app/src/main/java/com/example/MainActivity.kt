package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.app.Activity
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.database.MediaType
import com.example.ui.MainViewModel
import com.example.ui.Routes
import com.example.ui.components.MiniMusicPlayerBar
import com.example.ui.components.WhaleBrandHeader
import com.example.ui.screens.AboutApplicationScreen
import com.example.ui.screens.AudioStudioScreen
import com.example.ui.screens.CleanupScreen
import com.example.ui.screens.CollectionsScreen
import com.example.ui.screens.DownloadManagerScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.FeedbackCenterScreen
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.HelpCenterScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.MediaEditorScreen
import com.example.ui.screens.MusicLibraryScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.PhotoViewerScreen
import com.example.ui.screens.PlaylistManagerScreen
import com.example.ui.screens.PrivacyCenterScreen
import com.example.ui.screens.RecentDownloadsScreen
import com.example.ui.screens.RecentMediaScreen
import com.example.ui.screens.ScannerScreen
import com.example.ui.screens.SettingsCenterScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.StorageAnalyzerScreen
import com.example.ui.screens.SupportUsScreen
import com.example.ui.screens.UniversalSearchScreen
import com.example.ui.screens.UpdateCenterScreen
import com.example.ui.screens.VideoLibraryScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.screens.VpnScreen
import com.example.ui.screens.YouTubeCenterScreen
import com.example.ui.theme.LembataPrimeTheme
import com.example.ui.theme.LocalLembataColors
import kotlinx.coroutines.launch

private data class NavTab(val route: String, val labelId: String, val labelEn: String, val icon: ImageVector)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.example.ai.configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            val vm: MainViewModel = viewModel()
            val prefs by vm.preferences.collectAsStateWithLifecycle()
            LembataPrimeTheme(themeMode = prefs.themeMode, accent = prefs.accent) {
                LembataPrimeRoot(vm)
            }
        }
    }
}

@Composable
private fun LembataPrimeRoot(vm: MainViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }

    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val allMedia by vm.allMedia.collectAsStateWithLifecycle()
    val images by vm.images.collectAsStateWithLifecycle()
    val videos by vm.videos.collectAsStateWithLifecycle()
    val audioTracks by vm.audioTracks.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val continueWatching by vm.continueWatching.collectAsStateWithLifecycle()
    val recentlyPlayed by vm.recentlyPlayed.collectAsStateWithLifecycle()
    val mostPlayed by vm.mostPlayed.collectAsStateWithLifecycle()
    val recentlyAdded by vm.recentlyAdded.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val allPlaylistItems by vm.allPlaylistItems.collectAsStateWithLifecycle()
    val downloads by vm.downloads.collectAsStateWithLifecycle()
    val searchHistory by vm.searchHistory.collectAsStateWithLifecycle()
    val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
    val ytState by vm.youtubeState.collectAsStateWithLifecycle()
    val supportState by vm.supportChannelState.collectAsStateWithLifecycle()
    val ytHistory by vm.youtubeWatchHistory.collectAsStateWithLifecycle()
    val ytFavorites by vm.youtubeFavorites.collectAsStateWithLifecycle()
    val ytWatchLater by vm.youtubeWatchLater.collectAsStateWithLifecycle()
    val scanLogs by vm.scanLogs.collectAsStateWithLifecycle()
    val notifications by vm.notifications.collectAsStateWithLifecycle()
    val musicState by vm.musicState.collectAsStateWithLifecycle()
    val storageStats by vm.storageStats.collectAsStateWithLifecycle()
    val isScanning by vm.isScanning.collectAsStateWithLifecycle()
    val duplicates by vm.duplicates.collectAsStateWithLifecycle()
    val activeVideo by vm.activeVideo.collectAsStateWithLifecycle()
    val activeVideoQueue by vm.activeVideoQueue.collectAsStateWithLifecycle()
    val activeVideoShuffle by vm.activeVideoShuffle.collectAsStateWithLifecycle()
    val activePhotoList by vm.activePhotoList.collectAsStateWithLifecycle()
    val activePhotoIndex by vm.activePhotoIndex.collectAsStateWithLifecycle()
    val mixerInitialTrack by vm.mixerInitialTrack.collectAsStateWithLifecycle()
    val editorInitialMode by vm.editorInitialMode.collectAsStateWithLifecycle()
    val editorInitialMedia by vm.editorInitialMedia.collectAsStateWithLifecycle()
    val snackbarMessage by vm.snackbarMessage.collectAsStateWithLifecycle()

    var pendingFileOpRetry by remember { mutableStateOf<(() -> Unit)?>(null) }
    val intentSenderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            pendingFileOpRetry?.invoke()
        } else {
            vm.showMessage("Izin perubahan file dibatalkan oleh pengguna.")
        }
        pendingFileOpRetry = null
    }
    val launchPermissionRetry: (android.content.IntentSender, () -> Unit) -> Unit = { sender, retry ->
        pendingFileOpRetry = retry
        intentSenderLauncher.launch(IntentSenderRequest.Builder(sender).build())
    }

    var showSplash by remember { mutableStateOf(true) }
    var currentRoute by remember { mutableStateOf(Routes.HOME) }
    var backStack by remember { mutableStateOf(listOf<String>()) }

    val navigateTo: (String) -> Unit = { dest ->
        if (dest != currentRoute) {
            backStack = backStack + currentRoute
            currentRoute = dest
        }
    }
    val goBack: () -> Unit = {
        if (backStack.isNotEmpty()) {
            currentRoute = backStack.last()
            backStack = backStack.dropLast(1)
        } else {
            currentRoute = Routes.HOME
        }
    }

    val mediaPermissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO,
                Manifest.permission.POST_NOTIFICATIONS
            )
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    var hasMediaPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
            } else {
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val grantedAny = grants.entries.any { it.key != Manifest.permission.POST_NOTIFICATIONS && it.value }
        hasMediaPermission = grantedAny
        if (grantedAny) {
            vm.scanDeviceMedia(incremental = true)
        } else {
            vm.showMessage("Izin media ditolak. Anda tetap bisa memakai SAF Folder, YouTube Center, dan Download Manager.")
        }
    }

    LaunchedEffect(hasMediaPermission) {
        if (hasMediaPermission && allMedia.isEmpty()) {
            vm.scanDeviceMedia(incremental = true)
        }
    }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearMessage()
        }
    }

    if (showSplash) {
        SplashScreen(onFinished = { showSplash = false })
        return
    }

    val isIndonesian = prefs.language == "id"
    val mainTabs = remember {
        listOf(
            NavTab(Routes.HOME, "Beranda", "Home", Icons.Default.Home),
            NavTab(Routes.VIDEO, "Video", "Video", Icons.Default.VideoLibrary),
            NavTab(Routes.MUSIC, "Musik", "Music", Icons.Default.MusicNote),
            NavTab(Routes.YOUTUBE, "YouTube", "YouTube", Icons.Default.OndemandVideo),
            NavTab(Routes.DOWNLOADS, "Unduhan", "Downloads", Icons.Default.Download)
        )
    }
    val mainRouteSet = remember { mainTabs.map { it.route }.toSet() }
    val isFullScreenMedia = currentRoute == Routes.VIDEO_PLAYER || currentRoute == Routes.PHOTO_VIEWER || currentRoute == Routes.NOW_PLAYING

    if (currentRoute != Routes.HOME || drawerState.isOpen) {
        BackHandler {
            if (drawerState.isOpen) {
                scope.launch { drawerState.close() }
            } else {
                goBack()
            }
        }
    }

    val openAnyMedia: (com.example.core.database.MediaItemEntity) -> Unit = { item ->
        when (item.type) {
            MediaType.VIDEO -> {
                vm.openVideo(item, videos.ifEmpty { listOf(item) }, false)
                navigateTo(Routes.VIDEO_PLAYER)
            }
            MediaType.AUDIO -> {
                val list = audioTracks.ifEmpty { listOf(item) }
                val idx = list.indexOfFirst { it.uri == item.uri }.coerceAtLeast(0)
                vm.musicController.playQueue(list, idx)
                navigateTo(Routes.NOW_PLAYING)
            }
            else -> {
                val list = images.ifEmpty { listOf(item) }
                val idx = list.indexOfFirst { it.uri == item.uri }.coerceAtLeast(0)
                vm.openPhotoViewer(list, idx)
                navigateTo(Routes.PHOTO_VIEWER)
            }
        }
    }

    val ext = LocalLembataColors.current

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = !isFullScreenMedia,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = MaterialTheme.colorScheme.surface) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(vertical = 16.dp)
                ) {
                    WhaleBrandHeader(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = ext.borderSubtle)
                    val drawerSections = if (isIndonesian) {
                        listOf(
                            "Studio Kreatif" to listOf(
                                Triple("Editor Video", Icons.Default.ContentCut, Routes.MEDIA_EDITOR),
                                Triple("Studio Audio", Icons.Default.GraphicEq, Routes.AUDIO_STUDIO)
                            ),
                            "Koleksi & Galeri" to listOf(
                                Triple("Galeri Foto", Icons.Default.PhotoLibrary, Routes.GALLERY),
                                Triple("Favorit", Icons.Default.Favorite, Routes.FAVORITES),
                                Triple("Playlist Saya", Icons.AutoMirrored.Filled.QueueMusic, Routes.PLAYLISTS),
                                Triple("Semua Koleksi", Icons.Default.CollectionsBookmark, Routes.COLLECTIONS),
                                Triple("Riwayat Putar", Icons.Default.History, Routes.RECENT_OPENED),
                                Triple("Baru Diunduh", Icons.Default.Download, Routes.RECENT_DOWNLOADED)
                            ),
                            "Alat Perangkat" to listOf(
                                Triple("VPN & DNS Cepat", Icons.Default.VpnKey, Routes.VPN),
                                Triple("Pindai Media", Icons.Default.Radar, Routes.SCANNER),
                                Triple("Penyimpanan", Icons.Default.Storage, Routes.STORAGE),
                                Triple("Bersihkan Duplikat", Icons.Default.CleaningServices, Routes.CLEANUP),
                                Triple("Notifikasi", Icons.Default.Notifications, Routes.NOTIFICATIONS)
                            ),
                            "Pengaturan & Bantuan" to listOf(
                                Triple("Pengaturan", Icons.Default.Settings, Routes.SETTINGS),
                                Triple("Bantuan", Icons.AutoMirrored.Filled.HelpOutline, Routes.HELP),
                                Triple("Kirim Masukan", Icons.Default.Feedback, Routes.FEEDBACK),
                                Triple("Privasi", Icons.Default.PrivacyTip, Routes.PRIVACY),
                                Triple("Pembaruan", Icons.Default.SystemUpdate, Routes.UPDATES),
                                Triple("Dukung Kami", Icons.Default.VolunteerActivism, Routes.SUPPORT_US),
                                Triple("Tentang Aplikasi", Icons.Default.Info, Routes.ABOUT)
                            )
                        )
                    } else {
                        listOf(
                            "Creative Studio" to listOf(
                                Triple("Video Editor", Icons.Default.ContentCut, Routes.MEDIA_EDITOR),
                                Triple("Audio Studio", Icons.Default.GraphicEq, Routes.AUDIO_STUDIO)
                            ),
                            "Library & Gallery" to listOf(
                                Triple("Photo Gallery", Icons.Default.PhotoLibrary, Routes.GALLERY),
                                Triple("Favorites", Icons.Default.Favorite, Routes.FAVORITES),
                                Triple("My Playlists", Icons.AutoMirrored.Filled.QueueMusic, Routes.PLAYLISTS),
                                Triple("All Collections", Icons.Default.CollectionsBookmark, Routes.COLLECTIONS),
                                Triple("Recent History", Icons.Default.History, Routes.RECENT_OPENED),
                                Triple("Recent Downloads", Icons.Default.Download, Routes.RECENT_DOWNLOADED)
                            ),
                            "Device Tools" to listOf(
                                Triple("VPN & Fast DNS", Icons.Default.VpnKey, Routes.VPN),
                                Triple("Scan Media", Icons.Default.Radar, Routes.SCANNER),
                                Triple("Storage", Icons.Default.Storage, Routes.STORAGE),
                                Triple("Clean Duplicates", Icons.Default.CleaningServices, Routes.CLEANUP),
                                Triple("Notifications", Icons.Default.Notifications, Routes.NOTIFICATIONS)
                            ),
                            "Settings & Help" to listOf(
                                Triple("Settings", Icons.Default.Settings, Routes.SETTINGS),
                                Triple("Help", Icons.AutoMirrored.Filled.HelpOutline, Routes.HELP),
                                Triple("Send Feedback", Icons.Default.Feedback, Routes.FEEDBACK),
                                Triple("Privacy", Icons.Default.PrivacyTip, Routes.PRIVACY),
                                Triple("Updates", Icons.Default.SystemUpdate, Routes.UPDATES),
                                Triple("Support Us", Icons.Default.VolunteerActivism, Routes.SUPPORT_US),
                                Triple("About App", Icons.Default.Info, Routes.ABOUT)
                            )
                        )
                    }
                    drawerSections.forEachIndexed { sectionIndex, (sectionTitle, items) ->
                        if (sectionIndex > 0) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                color = ext.borderSubtle.copy(alpha = 0.65f)
                            )
                        }
                        Text(
                            text = sectionTitle,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)
                        )
                        items.forEach { (label, icon, route) ->
                            NavigationDrawerItem(
                                label = { Text(label) },
                                icon = { Icon(icon, contentDescription = null, tint = ext.goldAccent) },
                                selected = currentRoute == route,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    navigateTo(route)
                                },
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "Created & Developed by Erik Kamalera",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                }
            }
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            // Luminous cosmic royal-navy aura backdrop matching the Neon Glass reference theme
            if (!isFullScreenMedia) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            if (ext.isDark) {
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0xFF040720),
                                        Color(0xFF091347),
                                        Color(0xFF050826)
                                    )
                                )
                            } else {
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0xFFEAF1FF),
                                        Color(0xFFF3F6FF),
                                        Color(0xFFFFFFFF)
                                    )
                                )
                            }
                        )
                )
                if (ext.isDark) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(Color(0x52C026FF), Color.Transparent),
                                    center = androidx.compose.ui.geometry.Offset(140f, 240f),
                                    radius = 780f
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(Color(0x461677FF), Color.Transparent),
                                    center = androidx.compose.ui.geometry.Offset(920f, 680f),
                                    radius = 860f
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(Color(0x286B21FF), Color.Transparent),
                                    center = androidx.compose.ui.geometry.Offset(300f, 1850f),
                                    radius = 900f
                                )
                            )
                    )
                }
            }
            val useRail = maxWidth >= 840.dp && !isFullScreenMedia

            Scaffold(
                containerColor = if (isFullScreenMedia) MaterialTheme.colorScheme.background else Color.Transparent,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (!isFullScreenMedia) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (ext.isDark) {
                                        Brush.verticalGradient(
                                            listOf(Color(0x00060B28), Color(0xF5050A26), Color(0xFF040720))
                                        )
                                    } else {
                                        Brush.verticalGradient(
                                            listOf(Color(0x00FFFFFF), Color(0xF5F5F8FF), Color(0xFFFFFFFF))
                                        )
                                    }
                                )
                                .navigationBarsPadding()
                        ) {
                            if (musicState.currentTrack != null) {
                                MiniMusicPlayerBar(
                                    musicState = musicState,
                                    onOpenPlayer = { navigateTo(Routes.NOW_PLAYING) },
                                    onTogglePlay = { vm.musicController.togglePlayPause() },
                                    onNext = { vm.musicController.next() },
                                    onClose = { vm.musicController.stopAndClear() }
                                )
                            }
                            if (!useRail && currentRoute in mainRouteSet) {
                                HorizontalDivider(
                                    thickness = 0.85.dp,
                                    color = if (ext.isDark) Color(0xFF1F3478).copy(alpha = 0.72f) else ext.borderSubtle
                                )
                                NavigationBar(
                                    containerColor = if (ext.isDark) Color(0xF0050924) else MaterialTheme.colorScheme.surfaceContainerLow,
                                    tonalElevation = 0.dp
                                ) {
                                    mainTabs.forEach { tab ->
                                        val selected = currentRoute == tab.route
                                        val activeColor = if (tab.route == Routes.YOUTUBE) Color(0xFFFF334B) else Color(0xFF24B8FF)
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = {
                                                backStack = emptyList()
                                                currentRoute = tab.route
                                            },
                                            icon = { Icon(tab.icon, contentDescription = tab.labelEn) },
                                            label = {
                                                Text(
                                                    text = if (isIndonesian) tab.labelId else tab.labelEn,
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = activeColor,
                                                selectedTextColor = if (ext.isDark) activeColor else activeColor,
                                                unselectedIconColor = if (ext.isDark) Color(0xFF9FB2E6) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                unselectedTextColor = if (ext.isDark) Color(0xFF9FB2E6) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                indicatorColor = activeColor.copy(alpha = 0.18f)
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .then(if (!isFullScreenMedia) Modifier.statusBarsPadding() else Modifier)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = if (ext.isDark) Color(0xF0050924) else MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            mainTabs.forEach { tab ->
                                NavigationRailItem(
                                    selected = currentRoute == tab.route,
                                    onClick = {
                                        backStack = emptyList()
                                        currentRoute = tab.route
                                    },
                                    icon = { Icon(tab.icon, contentDescription = tab.labelEn) },
                                    label = { Text(if (isIndonesian) tab.labelId else tab.labelEn, maxLines = 1) }
                                )
                            }
                        }
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        when (currentRoute) {
                            Routes.HOME -> HomeDashboardScreen(
                                isIndonesian = isIndonesian,
                                imagesCount = images.size,
                                videosCount = videos.size,
                                audioCount = audioTracks.size,
                                favoritesCount = favorites.size,
                                unreadNotifications = notifications.count { !it.isRead },
                                storageStats = storageStats,
                                continueWatching = continueWatching,
                                recentlyPlayed = recentlyPlayed,
                                recentlyAdded = recentlyAdded,
                                downloads = downloads,
                                isScanning = isScanning,
                                hasMediaPermission = hasMediaPermission,
                                onRequestPermission = { permissionLauncher.launch(mediaPermissions) },
                                onScanNow = { vm.scanDeviceMedia(incremental = true) },
                                onOpenDrawer = { scope.launch { drawerState.open() } },
                                onNavigate = navigateTo,
                                onOpenVideo = { vid -> vm.openVideo(vid); navigateTo(Routes.VIDEO_PLAYER) },
                                onPlayAudio = { tr, list ->
                                    val idx = list.indexOfFirst { it.uri == tr.uri }.coerceAtLeast(0)
                                    vm.musicController.playQueue(list, idx)
                                    navigateTo(Routes.NOW_PLAYING)
                                },
                                onOpenPhoto = openAnyMedia
                            )
                            Routes.GALLERY -> GalleryScreen(
                                images = images,
                                gridColumns = prefs.galleryGridColumns,
                                onScanNow = { if (hasMediaPermission) vm.scanDeviceMedia() else permissionLauncher.launch(mediaPermissions) },
                                onOpenPhoto = { list, idx -> vm.openPhotoViewer(list, idx); navigateTo(Routes.PHOTO_VIEWER) },
                                onToggleFavorite = vm::toggleFavorite,
                                onDeleteItem = { vm.deleteMedia(context, it) },
                                onRenameItem = vm::renameMedia
                            )
                            Routes.PHOTO_VIEWER -> PhotoViewerScreen(
                                photos = activePhotoList,
                                initialIndex = activePhotoIndex,
                                playlists = playlists,
                                onBack = goBack,
                                onToggleFavorite = vm::toggleFavorite,
                                onRename = vm::renameMedia,
                                onDelete = { vm.deleteMedia(context, it) },
                                onAddToPlaylist = vm::addMediaToPlaylist,
                                onCreatePlaylist = { vm.createPlaylist(it, "Gallery") }
                            )
                            Routes.VIDEO -> VideoLibraryScreen(
                                videos = videos,
                                playlists = playlists,
                                onScanNow = { if (hasMediaPermission) vm.scanDeviceMedia() else permissionLauncher.launch(mediaPermissions) },
                                onOpenVideo = { vid, list, shuffle ->
                                    vm.openVideo(vid, list, shuffle)
                                    navigateTo(Routes.VIDEO_PLAYER)
                                },
                                onToggleFavorite = vm::toggleFavorite,
                                onRenameVideo = { item, newName ->
                                    vm.renameMediaSmart(context, item, newName, launchPermissionRetry)
                                },
                                onDeleteVideo = { item ->
                                    vm.deleteMediaSmart(context, item, launchPermissionRetry)
                                },
                                onAddToPlaylist = vm::addMediaToPlaylist,
                                onCreatePlaylist = { vm.createPlaylist(it, "Video") },
                                onOpenEditor = { mode, media ->
                                    vm.setEditorInitial(mode, media)
                                    navigateTo(Routes.MEDIA_EDITOR)
                                }
                            )
                            Routes.VIDEO_PLAYER -> activeVideo?.let { vid ->
                                VideoPlayerScreen(
                                    video = vid,
                                    videoQueue = activeVideoQueue,
                                    initialShuffle = activeVideoShuffle,
                                    playlists = playlists,
                                    initialSpeed = prefs.defaultPlaybackSpeed,
                                    initialGenre = prefs.equalizerPreset,
                                    initialBassBoost = prefs.bassBoostStrength,
                                    initialVirtualizer = prefs.virtualizerStrength,
                                    onSaveAudioProfile = vm::applyEq,
                                    onBack = goBack,
                                    onSavePosition = vm::saveVideoPosition,
                                    onToggleFavorite = vm::toggleFavorite,
                                    onAddToPlaylist = vm::addMediaToPlaylist,
                                    onCreatePlaylist = { vm.createPlaylist(it, "Video") },
                                    onOpenDualDeckMixer = { src ->
                                        vm.setMixerInitialTrack(src)
                                        navigateTo(Routes.AUDIO_STUDIO)
                                    },
                                    onOpenEditor = { src ->
                                        vm.setEditorInitial("TRIM_VIDEO", src)
                                        navigateTo(Routes.MEDIA_EDITOR)
                                    },
                                    onMixSaved = { _, fileName ->
                                        vm.scanDeviceMedia(incremental = true)
                                        vm.showMessage("Hasil mix tersimpan ($fileName). Audio video asli kembali semula.")
                                    },
                                    onShowMessage = vm::showMessage
                                )
                            } ?: goBack()
                            Routes.MUSIC -> MusicLibraryScreen(
                                tracks = audioTracks,
                                recentlyPlayed = recentlyPlayed,
                                mostPlayed = mostPlayed,
                                musicState = musicState,
                                eqPresets = vm.musicController.eqPresets,
                                playlists = playlists,
                                onScanNow = { if (hasMediaPermission) vm.scanDeviceMedia() else permissionLauncher.launch(mediaPermissions) },
                                onPlayQueue = { list, idx -> vm.musicController.playQueue(list, idx) },
                                onOpenNowPlaying = { navigateTo(Routes.NOW_PLAYING) },
                                onToggleFavorite = vm::toggleFavorite,
                                onApplyEq = vm::applyEq,
                                onAddToPlaylist = vm::addMediaToPlaylist,
                                onCreatePlaylist = { vm.createPlaylist(it, "Audio") },
                                onRenameTrack = { item, newName ->
                                    vm.renameMediaSmart(context, item, newName, launchPermissionRetry)
                                },
                                onDeleteTrack = { item ->
                                    vm.deleteMediaSmart(context, item, launchPermissionRetry)
                                },
                                onOpenMixer = { tr ->
                                    vm.setMixerInitialTrack(tr)
                                    navigateTo(Routes.AUDIO_STUDIO)
                                },
                                onOpenEditor = { mode, media ->
                                    vm.setEditorInitial(mode, media)
                                    navigateTo(Routes.MEDIA_EDITOR)
                                }
                            )
                            Routes.NOW_PLAYING -> NowPlayingScreen(
                                musicState = musicState,
                                eqPresets = vm.musicController.eqPresets,
                                onBack = goBack,
                                onTogglePlay = { vm.musicController.togglePlayPause() },
                                onSeek = { vm.musicController.seekTo(it) },
                                onNext = { vm.musicController.next() },
                                onPrevious = { vm.musicController.previous() },
                                onToggleShuffle = { vm.musicController.toggleShuffle() },
                                onCycleRepeat = { vm.musicController.cycleRepeatMode() },
                                onSetRepeatMode = { vm.musicController.setRepeatMode(it) },
                                onSetSpeed = vm::setPlaybackSpeed,
                                onSetSleepTimer = { vm.musicController.setSleepTimerMinutes(it) },
                                onToggleFavorite = vm::toggleFavorite,
                                onApplyEq = vm::applyEq,
                                onSelectGenre = vm::selectGenre,
                                onToggleEq = { vm.musicController.setEqEnabled(it) },
                                onChangeBand = { idx, f -> vm.musicController.setBandFactor(idx, f) },
                                onChangeLoudness = { vm.musicController.setLoudnessGain(it) },
                                onChangeVolume = { vm.musicController.setVolume(it) },
                                onChangePitch = { vm.musicController.setPitch(it) },
                                onToggleMute = vm::toggleMusicMute,
                                onToggleSkipSilence = vm::setMusicSkipSilence,
                                onRemoveFromQueue = { vm.musicController.removeFromQueue(it) },
                                onJumpToQueueIndex = { idx ->
                                    if (musicState.queue.isNotEmpty()) {
                                        vm.musicController.playQueue(musicState.queue, idx.coerceIn(musicState.queue.indices))
                                    }
                                },
                                onOpenMixer = { tr ->
                                    vm.setMixerInitialTrack(tr)
                                    navigateTo(Routes.AUDIO_STUDIO)
                                },
                                onOpenEditor = { tr ->
                                    vm.setEditorInitial("TRIM_AUDIO", tr)
                                    navigateTo(Routes.MEDIA_EDITOR)
                                },
                                onShowMessage = vm::showMessage
                            )
                            Routes.AUDIO_STUDIO -> AudioStudioScreen(
                                audioTracks = audioTracks,
                                initialTrack = mixerInitialTrack ?: musicState.currentTrack,
                                onBack = {
                                    vm.setMixerInitialTrack(null)
                                    goBack()
                                },
                                onPauseMainPlayer = {
                                    if (musicState.isPlaying) vm.musicController.togglePlayPause()
                                },
                                onPlayExportedAudio = { savedUri, fileName, album ->
                                    val tempEntity = com.example.core.database.MediaItemEntity(
                                        uri = savedUri,
                                        mediaStoreId = System.currentTimeMillis(),
                                        type = MediaType.AUDIO,
                                        displayName = fileName,
                                        mimeType = "audio/wav",
                                        artist = "LEMBATA PRIME Audio Studio",
                                        album = album
                                    )
                                    vm.musicController.playQueue(listOf(tempEntity), 0)
                                    navigateTo(Routes.NOW_PLAYING)
                                },
                                onMediaLibraryUpdated = {
                                    vm.scanDeviceMedia(incremental = true)
                                },
                                onShowMessage = vm::showMessage
                            )
                            Routes.MEDIA_EDITOR -> com.example.ui.screens.videoeditor.VideoEditorStudioScreen(
                                videos = videos,
                                audios = audioTracks,
                                initialMode = editorInitialMode,
                                initialMedia = editorInitialMedia,
                                onBack = {
                                    vm.setEditorInitial("TRIM_VIDEO", null)
                                    goBack()
                                },
                                onPauseMainPlayer = {
                                    if (musicState.isPlaying) vm.musicController.togglePlayPause()
                                },
                                onMediaSaved = { _, fileName, isVid ->
                                    vm.scanDeviceMedia(incremental = true)
                                    val folder = if (isVid) "Movies" else "Music"
                                    vm.showMessage("Tersimpan di $folder/LEMBATA_EDIT/$fileName • File asli tetap utuh.")
                                },
                                onPlayResult = { savedUri, fileName, isVid ->
                                    val tempEntity = com.example.core.database.MediaItemEntity(
                                        uri = savedUri,
                                        mediaStoreId = System.currentTimeMillis(),
                                        type = if (isVid) MediaType.VIDEO else MediaType.AUDIO,
                                        displayName = fileName,
                                        mimeType = if (isVid) "video/mp4" else "audio/wav",
                                        artist = "LEMBATA PRIME Video Editor",
                                        album = "LEMBATA EDIT"
                                    )
                                    if (isVid) {
                                        vm.openVideo(tempEntity, listOf(tempEntity), false)
                                        navigateTo(Routes.VIDEO_PLAYER)
                                    } else {
                                        vm.musicController.playQueue(listOf(tempEntity), 0)
                                        navigateTo(Routes.NOW_PLAYING)
                                    }
                                },
                                onShowMessage = vm::showMessage
                            )
                            Routes.YOUTUBE -> YouTubeCenterScreen(
                                state = ytState,
                                isApiKeyConfigured = vm.youtubeRepo.isApiKeyConfigured,
                                watchHistory = ytHistory,
                                favorites = ytFavorites,
                                watchLater = ytWatchLater,
                                onQueryChange = vm::updateYouTubeQuery,
                                onTypeChange = vm::setYouTubeSearchType,
                                onSearch = { vm.searchYouTube() },
                                onRefreshTrending = vm::loadYouTubeTrending,
                                onSelectVideo = vm::setActiveYouTubeVideo,
                                onToggleFavorite = vm::toggleYouTubeFavorite,
                                onToggleWatchLater = vm::toggleYouTubeWatchLater,
                                onOpenSupportUs = { navigateTo(Routes.SUPPORT_US) },
                                onOpenDownloadManager = { navigateTo(Routes.DOWNLOADS) },
                                onRecordOfflineDownload = vm::recordYouTubeOfflineEntry,
                                onPauseBackgroundMusic = {
                                    if (musicState.isPlaying) vm.musicController.togglePlayPause()
                                }
                            )
                            Routes.SUPPORT_US -> SupportUsScreen(
                                state = supportState,
                                isApiKeyConfigured = vm.youtubeRepo.isApiKeyConfigured,
                                favorites = ytFavorites,
                                watchLater = ytWatchLater,
                                onBack = goBack,
                                onInitialLoad = { vm.loadSupportChannel(forceRefresh = false) },
                                onRefresh = { vm.loadSupportChannel(forceRefresh = true) },
                                onQueryChange = vm::updateSupportQuery,
                                onSearch = { vm.loadSupportVideos(reset = true, forceRefresh = true) },
                                onOrderChange = vm::setSupportOrder,
                                onLoadMore = vm::loadMoreSupportVideos,
                                onSelectVideo = vm::setActiveSupportVideo,
                                onToggleFavorite = vm::toggleYouTubeFavorite,
                                onToggleWatchLater = vm::toggleYouTubeWatchLater,
                                onOpenDownloadManager = { navigateTo(Routes.DOWNLOADS) },
                                onRecordOfflineDownload = vm::recordYouTubeOfflineEntry
                            )
                            Routes.DOWNLOADS -> DownloadManagerScreen(
                                downloads = downloads,
                                storageStats = storageStats,
                                studioMedia = allMedia,
                                onOpenYouTube = {
                                    backStack = emptyList()
                                    currentRoute = Routes.YOUTUBE
                                },
                                onOpenStudioMedia = openAnyMedia,
                                onOpenEditor = {
                                    vm.setEditorInitial("TRIM_VIDEO", null)
                                    navigateTo(Routes.MEDIA_EDITOR)
                                },
                                onDelete = vm::removeDownload
                            )
                            Routes.SEARCH -> UniversalSearchScreen(
                                query = searchQuery,
                                allMedia = allMedia,
                                playlists = playlists,
                                downloads = downloads,
                                youtubeRecords = ytHistory,
                                history = searchHistory,
                                onBack = goBack,
                                onQueryChange = vm::setSearchQuery,
                                onSubmitQuery = { vm.recordSearchQuery(it) },
                                onClearHistory = vm::clearSearchHistory,
                                onOpenMedia = openAnyMedia,
                                onNavigate = navigateTo
                            )
                            Routes.COLLECTIONS -> CollectionsScreen(
                                allMedia = allMedia,
                                favoritesCount = favorites.size,
                                downloadsCount = downloads.size,
                                onBack = goBack,
                                onNavigate = navigateTo
                            )
                            Routes.FAVORITES -> FavoritesScreen(
                                favorites = favorites,
                                onBack = goBack,
                                onOpenMedia = openAnyMedia,
                                onToggleFavorite = vm::toggleFavorite
                            )
                            Routes.PLAYLISTS -> PlaylistManagerScreen(
                                playlists = playlists,
                                allPlaylistItems = allPlaylistItems,
                                allMedia = allMedia,
                                onBack = goBack,
                                onCreatePlaylist = { n, d, c -> vm.createPlaylist(n, d, c) },
                                onRenamePlaylist = vm::renamePlaylist,
                                onDeletePlaylist = vm::deletePlaylist,
                                onAddMultipleToPlaylist = vm::addMultipleToPlaylist,
                                onRemoveFromPlaylist = vm::removeMediaFromPlaylist,
                                onReorderItems = vm::reorderPlaylistItems,
                                onPlayAudioPlaylist = { list, idx, shuf ->
                                    if (list.isNotEmpty()) {
                                        vm.musicController.playQueue(list, idx.coerceIn(list.indices), shuf)
                                        navigateTo(Routes.NOW_PLAYING)
                                    }
                                },
                                onPlayVideoPlaylist = { list, idx, shuf ->
                                    if (list.isNotEmpty()) {
                                        val safeIdx = idx.coerceIn(list.indices)
                                        vm.openVideo(list[safeIdx], list, shuf)
                                        navigateTo(Routes.VIDEO_PLAYER)
                                    }
                                },
                                onOpenPhoto = { list, idx ->
                                    if (list.isNotEmpty()) {
                                        vm.openPhotoViewer(list, idx.coerceIn(list.indices))
                                        navigateTo(Routes.PHOTO_VIEWER)
                                    }
                                }
                            )
                            Routes.SCANNER -> ScannerScreen(
                                isScanning = isScanning,
                                logs = scanLogs,
                                onBack = goBack,
                                onIncrementalScan = { vm.scanDeviceMedia(true) },
                                onFullScan = { vm.scanDeviceMedia(false) },
                                onSafFolderPicked = vm::scanSafFolder
                            )
                            Routes.VPN -> VpnScreen(
                                isIndonesian = isIndonesian,
                                onBack = goBack,
                                onShowMessage = vm::showMessage
                            )
                            Routes.STORAGE -> StorageAnalyzerScreen(
                                stats = storageStats,
                                onBack = goBack,
                                onRefresh = vm::refreshStorageStats,
                                onClearCache = vm::clearAppCache
                            )
                            Routes.CLEANUP -> CleanupScreen(
                                duplicates = duplicates,
                                cacheBytes = storageStats.cacheBytes,
                                onBack = goBack,
                                onClearCache = vm::clearAppCache,
                                onDeleteItem = { vm.deleteMedia(context, it) }
                            )
                            Routes.NOTIFICATIONS -> NotificationsScreen(
                                notifications = notifications,
                                onBack = goBack,
                                onMarkAllRead = vm::markAllNotificationsRead,
                                onClearAll = vm::clearNotifications
                            )
                            Routes.RECENT_OPENED -> RecentMediaScreen(
                                items = recentlyPlayed,
                                onBack = goBack,
                                onOpenMedia = openAnyMedia
                            )
                            Routes.RECENT_DOWNLOADED -> RecentDownloadsScreen(
                                downloads = downloads,
                                onBack = goBack
                            )
                            Routes.SETTINGS -> SettingsCenterScreen(
                                prefs = prefs,
                                onBack = goBack,
                                onSetTheme = vm::setThemeMode,
                                onSetAccent = vm::setAccent,
                                onSetLanguage = vm::setLanguage,
                                onSetGridColumns = vm::setGridColumns,
                                onSetPlaybackSpeed = vm::setPlaybackSpeed,
                                onSetAutoplay = vm::setAutoplayNext,
                                onSetAnimations = vm::setAnimationsEnabled,
                                onSetNotifications = vm::setNotifications,
                                onSetPerformance = vm::setPerformanceMode,
                                onSetSubtitleSize = vm::setSubtitleSize,
                                onSetHwAccel = vm::setHardwareAcceleration,
                                onClearCache = vm::clearAppCache,
                                onClearSearchHistory = vm::clearSearchHistory,
                                onClearWatchHistory = vm::clearWatchHistory,
                                onClearPlaybackHistory = vm::clearPlaybackHistory,
                                onResetSettings = vm::resetSettings,
                                onNavigate = navigateTo
                            )
                            Routes.HELP -> HelpCenterScreen(onBack = goBack, onNavigate = navigateTo)
                            Routes.PRIVACY -> PrivacyCenterScreen(
                                onBack = goBack,
                                onClearSearch = vm::clearSearchHistory,
                                onClearWatch = vm::clearWatchHistory,
                                onClearPlayback = vm::clearPlaybackHistory
                            )
                            Routes.UPDATES -> UpdateCenterScreen(onBack = goBack)
                            Routes.FEEDBACK -> FeedbackCenterScreen(onBack = goBack)
                            Routes.ABOUT -> AboutApplicationScreen(onBack = goBack)
                        }
                    }
                }
            }
        }
    }
}
