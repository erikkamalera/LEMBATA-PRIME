package com.example.ui.screens.aimusic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.media.ChordEvent
import com.example.media.LyricLine
import com.example.media.formatStudioTimecode
import com.example.ui.components.PremiumButton
import com.example.ui.components.PremiumButtonTier

@Composable
fun AiMusicLyricsTab(
    trackTitle: String,
    lyrics: List<LyricLine>,
    currentPositionMs: Long,
    onAddLine: (text: String, singerTag: String, startMs: Long) -> Unit,
    onStampLineNow: (lineId: Long) -> Unit,
    onDeleteLine: (lineId: Long) -> Unit,
    onJumpToMs: (Long) -> Unit,
    onImportLyrics: () -> Unit,
    onExportTxt: () -> Unit,
    onExportSrt: () -> Unit,
    chords: List<ChordEvent> = emptyList(),
    semitoneShift: Int = 0
) {
    var newLineText by remember { mutableStateOf("") }
    var singerTag by remember { mutableStateOf("") }
    var textSizeSp by remember { mutableFloatStateOf(20f) }
    var highContrast by remember { mutableStateOf(false) }
    var textColorPreset by remember { mutableStateOf("Teal") }
    var syncCursorIdx by remember { mutableIntStateOf(0) }

    val sorted = remember(lyrics) { lyrics.sortedBy { it.startMs } }
    val activeIdx = remember(sorted, currentPositionMs) {
        val idx = sorted.indexOfLast { currentPositionMs >= it.startMs }
        if (idx >= 0) idx else 0
    }
    val activeColor = when (textColorPreset) {
        "Gold" -> MoisesPalette.Gold
        "Putih" -> Color.White
        "Ungu" -> MoisesPalette.Vocals
        else -> MoisesPalette.Master
    }
    val activeChord = remember(chords, currentPositionMs) {
        chords.firstOrNull { currentPositionMs in it.startMs..it.endMs }
            ?: chords.firstOrNull { it.startMs >= currentPositionMs }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StudioInfoBanner(
            text = "Transkripsi suara otomatis (Speech-to-Text AI / Whisper) membutuhkan server cloud atau backend AI. Gunakan impor TXT/LRC/SRT & tombol 'Stem & Lanjut' untuk sinkronisasi lirik lokal yang presisi.",
            accent = MoisesPalette.Gold
        )

        // Chords-over-Lyrics Karaoke Stage
        Surface(
            color = if (highContrast) Color.Black else MoisesPalette.Surface,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, activeColor.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "LIRIK & AKOR • ${trackTitle.ifBlank { "Belum ada lagu" }}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MoisesPalette.Muted,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                    if (activeChord != null) {
                        Surface(
                            color = MoisesPalette.Vocals.copy(alpha = 0.24f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.border(1.dp, MoisesPalette.Vocals, RoundedCornerShape(8.dp))
                        ) {
                            Text(
                                text = activeChord.transposedLabel(semitoneShift),
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                if (sorted.isEmpty()) {
                    Text(
                        "Belum ada lirik. Impor file TXT/LRC/SRT atau tambahkan baris lirik di bawah.",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    val prev = sorted.getOrNull(activeIdx - 1)
                    val cur = sorted.getOrNull(activeIdx)
                    val next = sorted.getOrNull(activeIdx + 1)
                    if (prev != null) {
                        Text(prev.text, fontSize = (textSizeSp - 5).coerceAtLeast(12f).sp, color = Color.White.copy(alpha = 0.35f), textAlign = TextAlign.Center)
                    }
                    if (cur != null) {
                        if (cur.singerTag.isNotBlank()) {
                            Text(cur.singerTag, fontSize = 11.sp, color = MoisesPalette.Gold, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            cur.text,
                            fontSize = textSizeSp.sp,
                            fontWeight = FontWeight.Black,
                            color = activeColor,
                            textAlign = TextAlign.Center,
                            lineHeight = (textSizeSp + 6).sp
                        )
                    }
                    if (next != null) {
                        Text(next.text, fontSize = (textSizeSp - 4).coerceAtLeast(12f).sp, color = Color.White.copy(alpha = 0.55f), textAlign = TextAlign.Center)
                    }
                    // 1-Tap Sequential Auto-Sync Stamp Button
                    val targetSyncLine = sorted.getOrNull(syncCursorIdx.coerceIn(0, sorted.lastIndex))
                    if (targetSyncLine != null) {
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PremiumButton(
                                text = "Tandai & Lanjut #${syncCursorIdx.coerceIn(0, sorted.lastIndex) + 1} (${formatStudioTimecode(currentPositionMs)})",
                                onClick = {
                                    onStampLineNow(targetSyncLine.id)
                                    syncCursorIdx = (syncCursorIdx + 1).coerceAtMost(sorted.lastIndex)
                                },
                                tier = PremiumButtonTier.PRIMARY,
                                leadingIcon = Icons.Default.Schedule,
                                accentColor = MoisesPalette.Master,
                                contentColor = Color(0xFF041510),
                                fontSize = 11.5.sp,
                                cornerRadius = 12.dp,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f),
                                testTag = "ai_lyrics_stamp_next_btn"
                            )
                            if (syncCursorIdx > 0) {
                                PremiumButton(
                                    text = "Reset Awal",
                                    onClick = { syncCursorIdx = 0 },
                                    tier = PremiumButtonTier.SECONDARY,
                                    leadingIcon = Icons.Default.Refresh,
                                    accentColor = MoisesPalette.Gold,
                                    contentColor = MoisesPalette.Gold,
                                    fontSize = 11.sp,
                                    cornerRadius = 12.dp,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    testTag = "ai_lyrics_reset_cursor_btn"
                                )
                            }
                        }
                    }
                }
            }
        }

        // Appearance & import/export
        StudioCard(accent = AiStudioColors.Cyan) {
            StudioSectionHeader("Tampilan Karaoke & Ekspor Lirik", accent = AiStudioColors.Cyan)
            StudioLabeledSlider("Ukuran Teks Karaoke", "${textSizeSp.toInt()} sp", textSizeSp, 14f..32f, AiStudioColors.Cyan, { textSizeSp = it })
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Kontras Tinggi (Hitam Pekat)", color = Color.White, fontSize = 12.sp)
                Switch(checked = highContrast, onCheckedChange = { highContrast = it })
            }
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Teal", "Gold", "Putih", "Ungu").forEach { c ->
                    StudioPillButton(c, textColorPreset == c, MoisesPalette.Master) { textColorPreset = c }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PremiumButton(
                    text = "Impor Lirik",
                    onClick = onImportLyrics,
                    tier = PremiumButtonTier.SECONDARY,
                    leadingIcon = Icons.Default.UploadFile,
                    contentColor = Color.White,
                    fontSize = 11.sp,
                    cornerRadius = 12.dp,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f),
                    testTag = "ai_lyrics_import_btn"
                )
                PremiumButton(
                    text = "Unduh TXT",
                    onClick = onExportTxt,
                    enabled = sorted.isNotEmpty(),
                    tier = PremiumButtonTier.ACTION,
                    accentColor = AiStudioColors.Cyan,
                    contentColor = Color(0xFF040720),
                    fontSize = 11.sp,
                    cornerRadius = 12.dp,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f),
                    testTag = "ai_lyrics_export_txt_btn"
                )
                PremiumButton(
                    text = "Unduh SRT",
                    onClick = onExportSrt,
                    enabled = sorted.isNotEmpty(),
                    tier = PremiumButtonTier.PRIMARY,
                    leadingIcon = Icons.Default.Download,
                    accentColor = AiStudioColors.Magenta,
                    contentColor = Color.White,
                    fontSize = 11.sp,
                    cornerRadius = 12.dp,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f),
                    testTag = "ai_lyrics_export_srt_btn"
                )
            }
        }

        // Editor
        StudioCard(accent = AiStudioColors.Magenta) {
            StudioSectionHeader(
                title = "Editor Lirik & Penanda Waktu",
                subtitle = "Tambahkan baris lirik lalu ketuk ikon jam saat lagu berputar",
                accent = AiStudioColors.Magenta
            )
            OutlinedTextField(
                value = newLineText,
                onValueChange = { newLineText = it },
                label = { Text("Tulis baris lirik...") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = singerTag,
                    onValueChange = { singerTag = it },
                    label = { Text("Penyanyi (opsional)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                PremiumButton(
                    text = "Tambah",
                    onClick = {
                        if (newLineText.isNotBlank()) {
                            onAddLine(newLineText.trim(), singerTag.trim(), currentPositionMs)
                            newLineText = ""
                        }
                    },
                    tier = PremiumButtonTier.PRIMARY,
                    leadingIcon = Icons.Default.Add,
                    accentColor = AiStudioColors.Magenta,
                    contentColor = Color.White,
                    fontSize = 12.sp,
                    cornerRadius = 12.dp,
                    minHeight = 52.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    testTag = "ai_lyrics_add_btn"
                )
            }

            Spacer(Modifier.height(4.dp))
            sorted.forEachIndexed { idx, line ->
                val isCur = idx == activeIdx
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (isCur) AiStudioColors.Magenta.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.04f),
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { onJumpToMs(line.startMs) }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "${formatStudioTimecode(line.startMs)}${if (line.singerTag.isNotBlank()) " • ${line.singerTag}" else ""}",
                            fontSize = 10.sp,
                            color = if (isCur) AiStudioColors.Gold else AiStudioColors.Cyan
                        )
                        Text(line.text, color = Color.White, fontSize = 13.sp, fontWeight = if (isCur) FontWeight.Bold else FontWeight.Normal)
                    }
                    IconButton(onClick = { onStampLineNow(line.id) }) {
                        Icon(Icons.Default.Schedule, contentDescription = "Stem waktu sekarang", tint = AiStudioColors.Gold)
                    }
                    IconButton(onClick = { onDeleteLine(line.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Hapus baris", tint = AiStudioColors.Red)
                    }
                }
            }
        }
    }
}
