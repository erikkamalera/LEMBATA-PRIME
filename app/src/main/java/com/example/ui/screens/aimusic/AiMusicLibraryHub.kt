package com.example.ui.screens.aimusic

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.database.MediaItemEntity
import com.example.media.AiStudioProject
import com.example.ui.components.PremiumButton
import com.example.ui.components.PremiumButtonTier
import com.example.media.MusicTheoryUtil
import com.example.media.SetlistItem
import com.example.media.formatStudioTimecode

/**
 * Song Library Hub matching modern mobile music-separation studio workflows:
 * Searchable song list, quick audio import, resume session banner, setlist & saved projects,
 * and 4-tab bottom navigation. Keeps LEMBATA PRIME branding cleanly.
 */
@Composable
internal fun AiMusicLibraryHub(
    audioTracks: List<MediaItemEntity>,
    activeUri: String,
    activeTitle: String,
    activeDurationMs: Long,
    activeKeyLabel: String,
    activeBpm: Float,
    semitoneShift: Int,
    hasStems: Boolean,
    projects: List<AiStudioProject>,
    setlist: List<SetlistItem>,
    onBack: () -> Unit,
    onResumeActiveTrack: () -> Unit,
    onSelectTrack: (MediaItemEntity) -> Unit,
    onOpenProject: (AiStudioProject) -> Unit,
    onSelectSetlistItem: (SetlistItem) -> Unit,
    onImportAudio: () -> Unit,
    onOpenPractice: () -> Unit,
    onOpenLiveMode: () -> Unit
) {
    BackHandler(onBack = onBack)

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("SEMUA") } // SEMUA, SETLIST, PROYEK

    val filteredTracks = remember(audioTracks, searchQuery) {
        if (searchQuery.isBlank()) audioTracks
        else audioTracks.filter { it.displayName.contains(searchQuery.trim(), ignoreCase = true) }
    }
    val filteredProjects = remember(projects, searchQuery) {
        if (searchQuery.isBlank()) projects
        else projects.filter {
            it.title.contains(searchQuery.trim(), ignoreCase = true) ||
                it.sourceTitle.contains(searchQuery.trim(), ignoreCase = true)
        }
    }
    val filteredSetlist = remember(setlist, searchQuery) {
        if (searchQuery.isBlank()) setlist
        else setlist.filter { it.title.contains(searchQuery.trim(), ignoreCase = true) }
    }

    val displayedKey = remember(activeKeyLabel, semitoneShift) {
        MusicTheoryUtil.transposeKeyLabel(activeKeyLabel, semitoneShift)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MoisesPalette.Bg)
            .statusBarsPadding()
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MoisesPalette.TopBar)
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("ai_library_back_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Lagu Saya",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1
                )
                Text(
                    text = "Studio Musik AI • ${audioTracks.size} lagu • ${setlist.size} daftar lagu",
                    color = MoisesPalette.Muted,
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }
            IconButton(
                onClick = onOpenLiveMode,
                modifier = Modifier.testTag("ai_library_live_btn")
            ) {
                Icon(Icons.Default.LiveTv, contentDescription = "Mode Panggung", tint = MoisesPalette.Master)
            }
            IconButton(
                onClick = onImportAudio,
                modifier = Modifier.testTag("ai_library_import_icon")
            ) {
                Icon(Icons.Default.UploadFile, contentDescription = "Impor Audio", tint = MoisesPalette.Bass)
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero Add / Import Audio Button
            item {
                Surface(
                    onClick = onImportAudio,
                    shape = RoundedCornerShape(18.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            MoisesPalette.Master.copy(alpha = 0.55f),
                            RoundedCornerShape(18.dp)
                        )
                        .testTag("ai_library_add_song_btn")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        MoisesPalette.Master.copy(alpha = 0.22f),
                                        MoisesPalette.Bass.copy(alpha = 0.14f),
                                        MoisesPalette.Surface
                                    )
                                )
                            )
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MoisesPalette.Master),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = "Tambah Lagu",
                                tint = Color(0xFF041510),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tambah Lagu / Impor Audio",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = "MP3, WAV, M4A, atau audio dari video (MP4/MOV)",
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            // Active Track Resume Card
            if (activeUri.isNotBlank()) {
                item {
                    Surface(
                        onClick = onResumeActiveTrack,
                        color = MoisesPalette.RowBg,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MoisesPalette.Vocals.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                            .testTag("ai_library_resume_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MoisesPalette.Vocals.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.GraphicEq,
                                    contentDescription = null,
                                    tint = MoisesPalette.Vocals,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "Lanjutkan Sesi Studio",
                                    color = MoisesPalette.Vocals,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = activeTitle.ifBlank { "Trek Aktif" },
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SmallMetaChip(
                                        text = if (displayedKey == "-") "Kunci —" else displayedKey,
                                        color = MoisesPalette.Master
                                    )
                                    SmallMetaChip(
                                        text = "${activeBpm.toInt()} BPM",
                                        color = MoisesPalette.Bass
                                    )
                                    if (hasStems) {
                                        SmallMetaChip(text = "Vokal & Musik Siap", color = MoisesPalette.Other)
                                    }
                                    if (activeDurationMs > 0L) {
                                        SmallMetaChip(text = formatStudioTimecode(activeDurationMs), color = MoisesPalette.Muted)
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MoisesPalette.Master),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Buka Pencampur", tint = Color(0xFF041510))
                            }
                        }
                    }
                }
            }

            // Search + Filter Chips
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Cari lagu, proyek, atau daftar lagu...", fontSize = 13.sp, color = MoisesPalette.Muted) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MoisesPalette.Muted) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Hapus pencarian", tint = MoisesPalette.Muted)
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MoisesPalette.Master,
                            unfocusedBorderColor = MoisesPalette.Hairline,
                            focusedContainerColor = MoisesPalette.Surface,
                            unfocusedContainerColor = MoisesPalette.Surface,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("ai_library_search_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StudioPillButton(
                            text = "Semua Lagu (${filteredTracks.size})",
                            selected = filterMode == "SEMUA",
                            accent = MoisesPalette.Master,
                            onClick = { filterMode = "SEMUA" }
                        )
                        StudioPillButton(
                            text = "Daftar Lagu (${filteredSetlist.size})",
                            selected = filterMode == "SETLIST",
                            accent = MoisesPalette.Gold,
                            onClick = { filterMode = "SETLIST" }
                        )
                        StudioPillButton(
                            text = "Proyek (${filteredProjects.size})",
                            selected = filterMode == "PROYEK",
                            accent = MoisesPalette.Bass,
                            onClick = { filterMode = "PROYEK" }
                        )
                    }
                }
            }

            // Setlist Strip (shown in SEMUA if available, or full list in SETLIST)
            if (filterMode == "SEMUA" && filteredSetlist.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "DAFTAR LAGU PANGGUNG",
                            color = MoisesPalette.Gold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            filteredSetlist.forEach { item ->
                                val k = MusicTheoryUtil.transposeKeyLabel(item.keyLabel, item.semitoneShift)
                                Surface(
                                    onClick = { onSelectSetlistItem(item) },
                                    color = MoisesPalette.Surface,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .width(170.dp)
                                        .border(1.dp, MoisesPalette.Gold.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, tint = MoisesPalette.Gold, modifier = Modifier.size(16.dp))
                                            Text(item.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Text(
                                            text = "$k • ${item.bpm.toInt()} BPM • ${item.speedPercent}%",
                                            color = MoisesPalette.Muted,
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (filterMode == "SETLIST") {
                if (filteredSetlist.isEmpty()) {
                    item {
                        EmptyHubCard(
                            title = "Belum ada lagu di Daftar Lagu",
                            subtitle = "Tambahkan lagu dari tab Latihan untuk persiapan panggung."
                        )
                    }
                } else {
                    items(filteredSetlist, key = { it.id }) { item ->
                        val k = MusicTheoryUtil.transposeKeyLabel(item.keyLabel, item.semitoneShift)
                        Surface(
                            onClick = { onSelectSetlistItem(item) },
                            color = MoisesPalette.Surface,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MoisesPalette.Hairline, RoundedCornerShape(14.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(MoisesPalette.Gold.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, tint = MoisesPalette.Gold)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        SmallMetaChip(k, MoisesPalette.Master)
                                        SmallMetaChip("${item.bpm.toInt()} BPM", MoisesPalette.Bass)
                                        SmallMetaChip("${item.speedPercent}%", MoisesPalette.Drums)
                                    }
                                }
                                Icon(Icons.Default.PlayArrow, contentDescription = "Buka", tint = MoisesPalette.Gold)
                            }
                        }
                    }
                }
            }

            if (filterMode == "PROYEK") {
                if (filteredProjects.isEmpty()) {
                    item {
                        EmptyHubCard(
                            title = "Belum ada proyek tersimpan",
                            subtitle = "Simpan pengaturan nada, tempo, dan jalur lagu Anda dari tab Proyek."
                        )
                    }
                } else {
                    items(filteredProjects, key = { it.id }) { p ->
                        val k = MusicTheoryUtil.transposeKeyLabel(p.keyLabel, p.semitoneShift)
                        Surface(
                            onClick = { onOpenProject(p) },
                            color = MoisesPalette.Surface,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MoisesPalette.Hairline, RoundedCornerShape(14.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(MoisesPalette.Bass.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        if (p.isFavorite) Icons.Default.Star else Icons.Default.LibraryMusic,
                                        contentDescription = null,
                                        tint = if (p.isFavorite) MoisesPalette.Gold else MoisesPalette.Bass
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(p.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${p.folder} • ${p.sourceTitle}", color = MoisesPalette.Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (k != "-") SmallMetaChip(k, MoisesPalette.Master)
                                        if (p.bpm > 0f) SmallMetaChip("${p.bpm.toInt()} BPM", MoisesPalette.Bass)
                                        if (p.speedPercent != 100) SmallMetaChip("${p.speedPercent}%", MoisesPalette.Drums)
                                    }
                                }
                                Icon(Icons.Default.PlayArrow, contentDescription = "Buka Proyek", tint = MoisesPalette.Master)
                            }
                        }
                    }
                }
            }

            // Song Collection List (SEMUA mode)
            if (filterMode == "SEMUA") {
                item {
                    Text(
                        text = "KOLEKSI AUDIO (${filteredTracks.size})",
                        color = MoisesPalette.Muted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                }

                if (filteredTracks.isEmpty()) {
                    item {
                        EmptyHubCard(
                            title = if (searchQuery.isBlank()) "Koleksi audio masih kosong" else "Lagu tidak ditemukan",
                            subtitle = if (searchQuery.isBlank()) {
                                "Ketuk tombol 'Tambah Lagu / Impor Audio' di atas untuk memulai pemisahan 4 jalur."
                            } else {
                                "Coba kata kunci pencarian lain."
                            },
                            actionLabel = if (searchQuery.isBlank()) "Impor Audio Sekarang" else null,
                            onAction = if (searchQuery.isBlank()) onImportAudio else null
                        )
                    }
                } else {
                    items(filteredTracks, key = { it.uri }) { item ->
                        val isActive = item.uri == activeUri
                        Surface(
                            onClick = { onSelectTrack(item) },
                            color = if (isActive) MoisesPalette.RowBg else MoisesPalette.Surface,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (isActive) MoisesPalette.Master.copy(alpha = 0.7f) else MoisesPalette.Hairline,
                                    RoundedCornerShape(14.dp)
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(11.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (isActive) MoisesPalette.Master.copy(alpha = 0.2f)
                                            else MoisesPalette.Vocals.copy(alpha = 0.14f)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isActive) Icons.Default.CheckCircle else Icons.Default.AudioFile,
                                        contentDescription = null,
                                        tint = if (isActive) MoisesPalette.Master else MoisesPalette.Vocals,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = item.displayName,
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = if (isActive) FontWeight.Black else FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (item.durationMs > 0L) {
                                            SmallMetaChip(formatStudioTimecode(item.durationMs), MoisesPalette.Bass)
                                        }
                                        val ext = item.displayName.substringAfterLast('.', "AUDIO").uppercase().take(4)
                                        SmallMetaChip(ext, MoisesPalette.Muted)
                                        if (isActive) {
                                            SmallMetaChip(if (hasStems) "Vokal & Musik" else "Aktif", MoisesPalette.Master)
                                        }
                                    }
                                }
                                Icon(
                                    Icons.Default.PlayArrow,
                                    contentDescription = "Buka lagu di Pencampur",
                                    tint = if (isActive) MoisesPalette.Master else MoisesPalette.Muted
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(10.dp)) }
        }

        // Bottom 4-Tab Library Nav Bar
        HorizontalDivider(color = MoisesPalette.Hairline, thickness = 0.8.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MoisesPalette.TopBar)
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LibraryBottomTab(
                icon = Icons.Default.LibraryMusic,
                label = "Lagu",
                selected = true,
                accent = MoisesPalette.Master,
                onClick = { scope.launch { listState.animateScrollToItem(0) } }
            )
            LibraryBottomTab(
                icon = Icons.Default.Tune,
                label = "Campur",
                selected = false,
                accent = MoisesPalette.Vocals,
                onClick = onResumeActiveTrack
            )
            LibraryBottomTab(
                icon = Icons.Default.MusicNote,
                label = "Latihan",
                selected = false,
                accent = MoisesPalette.Gold,
                onClick = onOpenPractice
            )
            LibraryBottomTab(
                icon = Icons.Default.LiveTv,
                label = "Panggung",
                selected = false,
                accent = MoisesPalette.Bass,
                onClick = onOpenLiveMode
            )
        }
    }
}

@Composable
private fun LibraryBottomTab(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accent.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = if (selected) accent else Color.White.copy(alpha = 0.72f),
            modifier = Modifier.size(20.dp)
        )
        Text(
            label,
            color = if (selected) accent else Color.White.copy(alpha = 0.65f),
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun SmallMetaChip(text: String, color: Color) {
    Surface(color = color.copy(alpha = 0.14f), shape = RoundedCornerShape(5.dp)) {
        Text(
            text = text,
            color = color,
            fontSize = 9.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
        )
    }
}

@Composable
private fun EmptyHubCard(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Surface(
        color = MoisesPalette.Surface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MoisesPalette.Hairline, RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.LibraryMusic, contentDescription = null, tint = MoisesPalette.Muted, modifier = Modifier.size(34.dp))
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = MoisesPalette.Muted, fontSize = 12.sp)
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(4.dp))
                PremiumButton(
                    text = actionLabel,
                    onClick = onAction,
                    tier = PremiumButtonTier.PRIMARY,
                    leadingIcon = Icons.Default.UploadFile,
                    accentColor = MoisesPalette.Master,
                    contentColor = Color(0xFF041510),
                    fontSize = 12.5.sp,
                    cornerRadius = 12.dp
                )
            }
        }
    }
}
