package com.example.ui.screens.aimusic

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.media.AiExportConfig
import com.example.media.AiStudioProject
import com.example.media.DevicePerformanceReport
import com.example.media.MusicTheoryUtil
import com.example.media.StudioPerfTier
import com.example.media.formatStudioTimecode
import com.example.ui.components.PremiumButton
import com.example.ui.components.PremiumButtonTier
import kotlin.math.roundToInt

@Composable
fun AiMusicProjectsTab(
    projects: List<AiStudioProject>,
    hasActiveTrack: Boolean,
    exportConfig: AiExportConfig,
    perfTier: StudioPerfTier,
    deviceReport: DevicePerformanceReport,
    onSaveCurrentProject: (title: String, folder: String) -> Unit,
    onOpenProject: (AiStudioProject) -> Unit,
    onToggleFavorite: (AiStudioProject) -> Unit,
    onDuplicateProject: (String) -> Unit,
    onDeleteProject: (String) -> Unit,
    onExportConfigChange: (AiExportConfig) -> Unit,
    onPerfTierChange: (StudioPerfTier) -> Unit,
    activeSnapshotHint: String = ""
) {
    var search by remember { mutableStateOf("") }
    var newTitle by remember { mutableStateOf("") }
    var newFolder by remember { mutableStateOf("Umum") }
    var filterFavOnly by remember { mutableStateOf(false) }

    val filtered = remember(projects, search, filterFavOnly) {
        projects.filter { p ->
            (!filterFavOnly || p.isFavorite) &&
                (search.isBlank() || p.title.contains(search, true) || p.folder.contains(search, true) || p.keyLabel.contains(search, true))
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Save current project
        StudioCard(accent = AiStudioColors.Cyan) {
            StudioSectionHeader(
                title = "Cloud Library & Manajemen Proyek (Lokal)",
                subtitle = "Simpan, cari, favoritkan, duplikasi & kelola proyek studio Anda di perangkat",
                accent = AiStudioColors.Cyan,
                badge = "${projects.size} Proyek"
            )
            if (activeSnapshotHint.isNotBlank()) {
                Text("Snapshot aktif: $activeSnapshotHint", color = MoisesPalette.Master, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            OutlinedTextField(
                value = newTitle,
                onValueChange = { newTitle = it },
                label = { Text("Judul proyek (opsional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newFolder,
                    onValueChange = { newFolder = it },
                    label = { Text("Folder / Kategori") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                PremiumButton(
                    text = "Simpan",
                    onClick = {
                        onSaveCurrentProject(newTitle.trim(), newFolder.trim().ifBlank { "Umum" })
                        newTitle = ""
                    },
                    enabled = hasActiveTrack,
                    tier = PremiumButtonTier.PRIMARY,
                    leadingIcon = Icons.Default.Save,
                    accentColor = AiStudioColors.Cyan,
                    contentColor = Color(0xFF040720),
                    fontSize = 12.5.sp,
                    cornerRadius = 12.dp,
                    minHeight = 52.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    testTag = "ai_save_project_btn"
                )
            }
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Cari proyek berdasarkan judul / folder / key") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            StudioPillButton("Tampilkan Favorit Saja", filterFavOnly, AiStudioColors.Gold) { filterFavOnly = !filterFavOnly }

            if (filtered.isEmpty()) {
                Text("Belum ada proyek yang cocok.", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
            } else {
                filtered.forEach { p ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(12.dp))
                            .clickable { onOpenProject(p) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, tint = AiStudioColors.Cyan)
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(p.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(
                                "${p.folder} • ${p.bpm.roundToInt()} BPM • ${MusicTheoryUtil.transposeKeyLabel(p.keyLabel, p.semitoneShift)} • ${p.speedPercent}% • ${formatStudioTimecode(p.durationMs)}",
                                color = AiStudioColors.Cyan,
                                fontSize = 11.sp
                            )
                        }
                        IconButton(onClick = { onToggleFavorite(p) }) {
                            Icon(
                                if (p.isFavorite) Icons.Default.Star else Icons.Outlined.StarOutline,
                                contentDescription = "Favorit",
                                tint = if (p.isFavorite) AiStudioColors.Gold else Color.White.copy(alpha = 0.5f)
                            )
                        }
                        IconButton(onClick = { onDuplicateProject(p.id) }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Duplikasi", tint = Color.White.copy(alpha = 0.78f))
                        }
                        IconButton(onClick = { onDeleteProject(p.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = AiStudioColors.Red)
                        }
                    }
                }
            }
        }

        // Import / Export Settings
        StudioCard(accent = AiStudioColors.Gold) {
            StudioSectionHeader(
                title = "Pengaturan Ekspor Audio",
                subtitle = "Format WAV PCM murni (tanpa lisensi paten codec MP3 eksternal)",
                accent = AiStudioColors.Gold
            )
            Text("Sample Rate", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(22050 to "22.05 kHz", 44100 to "44.1 kHz", 48000 to "48 kHz").forEach { (sr, lbl) ->
                    StudioPillButton(lbl, exportConfig.sampleRate == sr, AiStudioColors.Gold) { onExportConfigChange(exportConfig.copy(sampleRate = sr)) }
                }
            }
            Text("Bit Depth & Kanal", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StudioPillButton("16-bit", exportConfig.bitDepth == 16, AiStudioColors.Cyan) { onExportConfigChange(exportConfig.copy(bitDepth = 16)) }
                StudioPillButton("24-bit", exportConfig.bitDepth == 24, AiStudioColors.Cyan) { onExportConfigChange(exportConfig.copy(bitDepth = 24)) }
                StudioPillButton("Stereo", exportConfig.stereo, AiStudioColors.Green) { onExportConfigChange(exportConfig.copy(stereo = true)) }
                StudioPillButton("Mono", !exportConfig.stereo, AiStudioColors.Green) { onExportConfigChange(exportConfig.copy(stereo = false)) }
            }
        }

        // Device Performance Mode
        StudioCard(accent = AiStudioColors.Green) {
            StudioSectionHeader(
                title = "Kompatibilitas Android & Mode Performa",
                subtitle = "${deviceReport.manufacturerModel} • ${deviceReport.androidVersionLabel} • RAM ${deviceReport.ramGbLabel}",
                accent = AiStudioColors.Green,
                badge = perfTier.label
            )
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StudioPerfTier.entries.forEach { t ->
                    StudioPillButton("${t.label} (${t.subtitle})", perfTier == t, AiStudioColors.Green) { onPerfTierChange(t) }
                }
            }
            Text(deviceReport.statusHint, color = Color.White.copy(alpha = 0.72f), fontSize = 11.sp)
        }

        StudioInfoBanner(
            text = "Status Arsitektur Hybrid: Pemrosesan inti (4-stem STFT+HPSS, BPM/key/chord analyzer, pitch/tempo DSP, metronom, editor, enhancement, tuner, proyek lokal) berjalan 100% di perangkat. Sinkronisasi cloud lintas perangkat, model AI 8+ stem (Demucs/ONNX), transkripsi lirik Whisper otomatis, dan sistem akun/langganan membutuhkan integrasi backend cloud terpisah.",
            accent = AiStudioColors.Amber
        )
    }
}
