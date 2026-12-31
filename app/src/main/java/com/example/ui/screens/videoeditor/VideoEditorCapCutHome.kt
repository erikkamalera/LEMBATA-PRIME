package com.example.ui.screens.videoeditor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Title
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import androidx.compose.material3.ripple
import com.example.ui.components.premiumPressFx
import com.example.media.StudioDraftSummary
import com.example.media.formatStudioTimecode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class HomeQuickTool(
    val label: String,
    val icon: ImageVector,
    val accent: Color,
    val section: VideoStudioSection? = null,
    val openRenderEngine: Boolean = false
)

/**
 * CapCut-inspired mobile Project Hub screen for LEMBATA PRIME Video Editor Studio.
 * Provides a prominent "+ Proyek Baru" card, quick tools, active project resume card,
 * real saved drafts loaded from StudioEditorProjectStore, and 1-tap template launcher.
 */
@Composable
internal fun VideoEditorProjectHubScreen(
    activeState: VideoEditorStudioState,
    drafts: List<StudioDraftSummary>,
    onBack: () -> Unit,
    onCreateNewProject: () -> Unit,
    onResumeActiveEditor: () -> Unit,
    onOpenSection: (VideoStudioSection) -> Unit,
    onOpenFullRenderEngine: () -> Unit,
    onLoadDraft: (String) -> Unit,
    onDeleteDraft: (String) -> Unit,
    onRenameDraft: (id: String, newTitle: String) -> Unit = { _, _ -> },
    onDuplicateDraft: (String) -> Unit = {},
    onApplyTemplate: (VideoTemplateItem) -> Unit
) {
    BackHandler(onBack = onResumeActiveEditor)
    var draftQuery by remember { mutableStateOf("") }
    var draftSort by remember { mutableStateOf("TERBARU") } // TERBARU, NAMA, DURASI
    var renameTarget by remember { mutableStateOf<StudioDraftSummary?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<StudioDraftSummary?>(null) }
    var menuDraftId by remember { mutableStateOf<String?>(null) }
    val filteredDrafts = remember(drafts, draftQuery, draftSort) {
        val q = draftQuery.trim()
        val matched = if (q.isEmpty()) drafts else drafts.filter { it.title.contains(q, ignoreCase = true) }
        when (draftSort) {
            "NAMA" -> matched.sortedBy { it.title.lowercase(Locale.ROOT) }
            "DURASI" -> matched.sortedByDescending { it.durationMs }
            else -> matched.sortedByDescending { it.updatedAtMs }
        }
    }

    val quickTools = listOf(
        HomeQuickTool("Video AI", Icons.Default.AutoAwesome, Color(0xFFD83AFF), VideoStudioSection.AI_VIDEO),
        HomeQuickTool("Teks", Icons.Default.Title, CapCutPalette.TextTrack, VideoStudioSection.TEXT_LYRICS),
        HomeQuickTool("Audio", Icons.Default.MusicNote, CapCutPalette.AudioTrack, VideoStudioSection.AUDIO),
        HomeQuickTool("Efek", Icons.Default.AutoFixHigh, Color(0xFFFF6B8A), VideoStudioSection.EFFECTS),
        HomeQuickTool("Animasi", Icons.Default.Speed, CapCutPalette.Accent, VideoStudioSection.ANIMATION),
        HomeQuickTool("Kolase", Icons.Default.PhotoLibrary, Color(0xFF4C9BFF), VideoStudioSection.PHOTO),
        HomeQuickTool("Template", Icons.Default.GridView, Color(0xFFF5B942), VideoStudioSection.TEMPLATES),
        HomeQuickTool("Simpan MP4", Icons.Default.PlayArrow, Color(0xFF28E09B), openRenderEngine = true)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CapCutPalette.Bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("ve_home_back_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Studio Video",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = "LEMBATA PRIME • Editor Banyak Jalur",
                    color = CapCutPalette.Muted,
                    fontSize = 10.5.sp
                )
            }
            val editorInteraction = remember { MutableInteractionSource() }
            Surface(
                onClick = onResumeActiveEditor,
                interactionSource = editorInteraction,
                color = CapCutPalette.TrackBg,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .padding(end = 6.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .premiumPressFx(editorInteraction, RoundedCornerShape(10.dp), accentGlow = CapCutPalette.Accent)
                    .border(0.8.dp, CapCutPalette.Accent.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                    .testTag("ve_home_open_editor_btn")
            ) {
                Text(
                    text = "Buka Editor",
                    color = CapCutPalette.Accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Signature Hero "+ Proyek Baru" Banner
            val heroInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF00F2EA), Color(0xFF4BE6F7), Color(0xFFE9FFFF))
                        )
                    )
                    .premiumPressFx(heroInteraction, RoundedCornerShape(20.dp), accentGlow = CapCutPalette.Accent, isDark = false)
                    .border(1.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                    .clickable(
                        interactionSource = heroInteraction,
                        indication = ripple(color = CapCutPalette.AccentInk),
                        onClick = onCreateNewProject
                    )
                    .testTag("ve_home_new_project_btn"),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(CapCutPalette.AccentInk),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = "Buat proyek baru",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Text(
                        text = "Proyek Baru",
                        color = CapCutPalette.AccentInk,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        text = "Pilih video atau foto untuk mulai mengedit",
                        color = CapCutPalette.AccentInk.copy(alpha = 0.72f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Quick Tools Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                quickTools.forEach { tool ->
                    val toolInteraction = remember(tool.label) { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .width(66.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                interactionSource = toolInteraction,
                                indication = ripple(),
                                onClick = {
                                    if (tool.openRenderEngine) onOpenFullRenderEngine()
                                    else tool.section?.let(onOpenSection)
                                }
                            )
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(CapCutPalette.Surface)
                                .premiumPressFx(toolInteraction, RoundedCornerShape(14.dp), accentGlow = tool.accent)
                                .border(0.8.dp, tool.accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                tool.icon,
                                contentDescription = tool.label,
                                tint = tool.accent,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Text(
                            text = tool.label,
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Active Session Card
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Proyek Aktif",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                val resumeInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = onResumeActiveEditor,
                    interactionSource = resumeInteraction,
                    color = CapCutPalette.Surface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .premiumPressFx(resumeInteraction, RoundedCornerShape(16.dp), accentGlow = CapCutPalette.Accent)
                        .border(1.dp, CapCutPalette.Accent.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                        .testTag("ve_home_resume_card")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(CapCutPalette.TrackBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Movie, contentDescription = null, tint = CapCutPalette.Accent, modifier = Modifier.size(26.dp))
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = activeState.projectName,
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${activeState.clips.size} klip • ${activeState.ratio.label} • ${formatStudioTimecode(activeState.totalDurationMs)}",
                                color = CapCutPalette.Muted,
                                fontSize = 11.sp
                            )
                            Text(
                                text = "Filter: ${activeState.activeFilter} • ${activeState.texts.size} teks",
                                color = CapCutPalette.Accent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Surface(
                            color = CapCutPalette.Accent,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "Lanjut",
                                color = CapCutPalette.AccentInk,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            // Saved Drafts Section
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Draf Tersimpan (${drafts.size})",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Lokal Perangkat",
                        color = CapCutPalette.Muted,
                        fontSize = 10.5.sp
                    )
                }

                if (drafts.isEmpty()) {
                    Surface(
                        color = CapCutPalette.Surface,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, tint = CapCutPalette.Muted)
                            Text(
                                text = "Belum ada draf tersimpan. Gunakan tombol 'Simpan Draf' di menu Ekspor untuk menyimpan progres.",
                                color = CapCutPalette.Muted,
                                fontSize = 11.5.sp
                            )
                        }
                    }
                } else {
                    if (drafts.size >= 2) {
                        val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
                        OutlinedTextField(
                            value = draftQuery,
                            onValueChange = { draftQuery = it },
                            placeholder = { Text("Cari draf...", color = CapCutPalette.Muted, fontSize = 12.sp) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = CapCutPalette.Muted, modifier = Modifier.size(18.dp)) },
                            trailingIcon = if (draftQuery.isNotBlank()) {
                                {
                                    IconButton(
                                        onClick = { draftQuery = "" },
                                        modifier = Modifier.testTag("ve_home_draft_search_clear")
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Hapus pencarian draf", tint = CapCutPalette.Muted)
                                    }
                                }
                            } else null,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                cursorColor = CapCutPalette.Accent,
                                focusedBorderColor = CapCutPalette.Accent,
                                unfocusedBorderColor = CapCutPalette.Hairline,
                                focusedContainerColor = CapCutPalette.Surface,
                                unfocusedContainerColor = CapCutPalette.Surface
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("ve_home_draft_search")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("TERBARU" to "Terbaru", "NAMA" to "Nama", "DURASI" to "Durasi").forEach { (key, label) ->
                                val selected = draftSort == key
                                Surface(
                                    onClick = { draftSort = key },
                                    color = if (selected) CapCutPalette.Accent.copy(alpha = 0.18f) else CapCutPalette.Surface,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .border(0.8.dp, if (selected) CapCutPalette.Accent else CapCutPalette.Hairline, RoundedCornerShape(8.dp))
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) CapCutPalette.Accent else CapCutPalette.Muted,
                                        fontSize = 10.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                    filteredDrafts.forEach { draft ->
                        Surface(
                            onClick = { onLoadDraft(draft.id) },
                            color = CapCutPalette.Surface,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(0.8.dp, CapCutPalette.Hairline, RoundedCornerShape(14.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(CapCutPalette.TrackBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Movie, contentDescription = null, tint = Color.White.copy(alpha = 0.78f))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = draft.title.ifBlank { "Draf Tanpa Judul" },
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${draft.clipCount} klip • ${formatStudioTimecode(draft.durationMs)} • ${formatDraftDate(draft.updatedAtMs)}",
                                        color = CapCutPalette.Muted,
                                        fontSize = 10.5.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                                Box {
                                    IconButton(onClick = { menuDraftId = draft.id }) {
                                        Icon(
                                            Icons.Default.MoreVert,
                                            contentDescription = "Opsi draf",
                                            tint = CapCutPalette.Muted,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = menuDraftId == draft.id,
                                        onDismissRequest = { menuDraftId = null },
                                        containerColor = CapCutPalette.TrackBg
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Ubah Nama", color = Color.White) },
                                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, tint = CapCutPalette.Accent) },
                                            onClick = {
                                                menuDraftId = null
                                                renameTarget = draft
                                                renameInput = draft.title
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Salin Draf", color = Color.White) },
                                            leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null, tint = Color(0xFFF5B942)) },
                                            onClick = {
                                                menuDraftId = null
                                                onDuplicateDraft(draft.id)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Hapus", color = CapCutPalette.Danger) },
                                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = CapCutPalette.Danger) },
                                            onClick = {
                                                menuDraftId = null
                                                deleteTarget = draft
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (filteredDrafts.isEmpty() && draftQuery.isNotBlank()) {
                        Text(
                            text = "Tidak ada draf yang cocok dengan '$draftQuery'.",
                            color = CapCutPalette.Muted,
                            fontSize = 11.5.sp,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Template Strip
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Template Cepat",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Lihat semua",
                        color = CapCutPalette.Accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { onOpenSection(VideoStudioSection.TEMPLATES) }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VideoEditorCatalogs.TEMPLATES.take(6).forEach { tpl ->
                        val accent = Color(tpl.accentHex)
                        Surface(
                            onClick = { onApplyTemplate(tpl) },
                            color = CapCutPalette.Surface,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .widthIn(min = 146.dp, max = 166.dp)
                                .border(0.8.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                .testTag("ve_home_tpl_${tpl.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(11.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    color = accent.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = tpl.category,
                                        color = accent,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = tpl.title,
                                    color = Color.White,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = tpl.subtitle,
                                    color = CapCutPalette.Muted,
                                    fontSize = 10.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
        }

        HorizontalDivider(color = CapCutPalette.Hairline, thickness = 0.7.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CapCutPalette.Bg)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            HubNavTab(
                label = "Ubah",
                icon = Icons.Default.ContentCut,
                selected = true,
                testTag = "ve_home_tab_edit",
                onClick = onResumeActiveEditor
            )
            HubNavTab(
                label = "Template",
                icon = Icons.Default.GridView,
                selected = false,
                testTag = "ve_home_tab_templates",
                onClick = { onOpenSection(VideoStudioSection.TEMPLATES) }
            )
            HubNavTab(
                label = "Video AI",
                icon = Icons.Default.AutoAwesome,
                selected = false,
                testTag = "ve_home_tab_ai",
                onClick = { onOpenSection(VideoStudioSection.AI_VIDEO) }
            )
            HubNavTab(
                label = "Hasil Jadi",
                icon = Icons.Default.PlayArrow,
                selected = false,
                testTag = "ve_home_tab_export",
                onClick = onOpenFullRenderEngine
            )
        }
    }

    val target = renameTarget
    if (target != null) {
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = CapCutPalette.Surface,
            titleContentColor = Color.White,
            title = { Text("Ubah Nama Draf", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it.take(40) },
                    label = { Text("Nama draf", color = CapCutPalette.Muted) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        cursorColor = CapCutPalette.Accent,
                        focusedBorderColor = CapCutPalette.Accent,
                        unfocusedBorderColor = CapCutPalette.Hairline
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = renameInput.trim().isNotEmpty(),
                    onClick = {
                        val cleaned = renameInput.trim()
                        if (cleaned.isNotEmpty()) onRenameDraft(target.id, cleaned)
                        renameTarget = null
                    }
                ) {
                    Text(
                        "Simpan",
                        color = if (renameInput.trim().isNotEmpty()) CapCutPalette.Accent else CapCutPalette.Muted,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("Batal", color = CapCutPalette.Muted)
                }
            }
        )
    }

    val pendingDelete = deleteTarget
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = CapCutPalette.Surface,
            titleContentColor = Color.White,
            title = { Text("Hapus Draf?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Draf \"${pendingDelete.title}\" akan dihapus permanen.",
                    color = CapCutPalette.Muted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteTarget = null
                        onDeleteDraft(pendingDelete.id)
                    }
                ) {
                    Text("Hapus", color = CapCutPalette.Danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Batal", color = CapCutPalette.Muted)
                }
            }
        )
    }
}

@Composable
private fun HubNavTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String = "",
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .widthIn(min = 68.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) Color.White else CapCutPalette.Muted,
            modifier = Modifier.size(21.dp)
        )
        Text(
            text = label,
            color = if (selected) Color.White else CapCutPalette.Muted,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

private fun formatDraftDate(epochMs: Long): String = runCatching {
    SimpleDateFormat("dd MMM", Locale.forLanguageTag("id-ID")).format(Date(epochMs))
}.getOrDefault("-")
