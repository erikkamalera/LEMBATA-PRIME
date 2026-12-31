package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Headset
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.database.MediaItemEntity
import com.example.media.KaraokeTrackInfo
import com.example.media.VocalMixSettings
import com.example.ui.components.PremiumButton
import com.example.ui.components.PremiumButtonTier
import kotlin.math.roundToInt

private val VkPanel = Color(0xFF232A34)
private val VkCard = Color(0xFF1B212A)
private val VkAccent = Color(0xFFFF7A2F)
private val VkGreen = Color(0xFF47D16C)
private val VkCyan = Color(0xFF56D4DD)
private val VkPurple = Color(0xFFA97BFF)

@Composable
internal fun KaraokeSelectorCard(
    karaokeTrack: KaraokeTrackInfo?,
    isDecoding: Boolean,
    decodeProgress: Float,
    isRecording: Boolean,
    usingHeadset: Boolean,
    startPositionMs: Long,
    monitorVolume: Float,
    onOpenPicker: () -> Unit,
    onClearTrack: () -> Unit,
    onStartPositionChange: (Long) -> Unit,
    onMonitorVolumeChange: (Float) -> Unit
) {
    Surface(
        color = VkPanel,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (karaokeTrack != null) VkPurple.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.08f),
                shape = RoundedCornerShape(16.dp)
            )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(VkPurple.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.MusicNote, contentDescription = null, tint = VkPurple, modifier = Modifier.size(18.dp))
                    }
                    Column {
                        Text(
                            "AUDIO KARAOKE (OPSIONAL)",
                            color = VkPurple,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.6.sp
                        )
                        Text(
                            karaokeTrack?.title ?: "Pilih musik iringan / minus one",
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (karaokeTrack != null && !isRecording) {
                    IconButton(
                        onClick = onClearTrack,
                        modifier = Modifier.testTag("karaoke_clear_btn")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Hapus karaoke", tint = Color.White.copy(alpha = 0.7f))
                    }
                }
            }

            // Automatic Headset vs Speaker anti-bleed badge
            Surface(
                color = if (usingHeadset) VkGreen.copy(alpha = 0.14f) else VkCyan.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        if (usingHeadset) Icons.Default.Headset else Icons.Default.Speaker,
                        contentDescription = null,
                        tint = if (usingHeadset) VkGreen else VkCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        if (usingHeadset) {
                            "Headset terdeteksi • Audio stereo jernih & bebas bocor"
                        } else {
                            "Mode Speaker Anti-Bocor • Peredam gema aktif meredam musik"
                        },
                        color = if (usingHeadset) VkGreen else VkCyan,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (isDecoding) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinearProgressIndicator(
                        progress = { decodeProgress.coerceIn(0.05f, 1f) },
                        color = VkPurple,
                        trackColor = VkCard,
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                    )
                    Text(
                        "Menyiapkan audio karaoke 44.1 kHz... ${(decodeProgress * 100).roundToInt()}%",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 11.sp
                    )
                }
            } else if (karaokeTrack == null) {
                PremiumButton(
                    text = "Pilih Audio Karaoke",
                    onClick = onOpenPicker,
                    enabled = !isRecording,
                    tier = PremiumButtonTier.PRIMARY,
                    leadingIcon = Icons.Default.LibraryMusic,
                    accentColor = VkPurple,
                    contentColor = Color(0xFF0E081A),
                    fontSize = 13.sp,
                    cornerRadius = 12.dp,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "karaoke_pick_btn"
                )
            } else {
                // Waveform preview with start position indicator
                val maxDur = karaokeTrack.durationMs.coerceAtLeast(1000L)
                val startFrac = (startPositionMs.toFloat() / maxDur.toFloat()).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(VkCard)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val wf = karaokeTrack.waveform
                        if (wf.isNotEmpty()) {
                            val step = size.width / wf.size.toFloat()
                            val mid = size.height / 2f
                            wf.forEachIndexed { i, amp ->
                                val frac = i.toFloat() / wf.size
                                val x = i * step + step / 2f
                                val half = (amp * size.height * 0.46f).coerceAtLeast(2f)
                                drawLine(
                                    color = if (frac >= startFrac) VkPurple else Color.White.copy(alpha = 0.22f),
                                    start = Offset(x, mid - half),
                                    end = Offset(x, mid + half),
                                    strokeWidth = 2.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                            }
                            val markerX = startFrac * size.width
                            drawLine(
                                color = VkAccent,
                                start = Offset(markerX, 0f),
                                end = Offset(markerX, size.height),
                                strokeWidth = 2.dp.toPx()
                            )
                        }
                    }
                }

                // Start offset scrub slider
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Mulai dari Posisi", color = Color.White.copy(alpha = 0.78f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${formatKaraokeTime(startPositionMs)} / ${formatKaraokeTime(karaokeTrack.durationMs)}",
                            color = VkPurple,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Slider(
                        value = startPositionMs.toFloat().coerceIn(0f, maxDur.toFloat()),
                        onValueChange = { onStartPositionChange(it.toLong()) },
                        enabled = !isRecording,
                        valueRange = 0f..maxDur.toFloat(),
                        colors = SliderDefaults.colors(thumbColor = VkPurple, activeTrackColor = VkPurple),
                        modifier = Modifier.height(30.dp)
                    )
                }

                // Monitor volume slider
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Volume Musik Saat Rekam", color = Color.White.copy(alpha = 0.78f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Text("${(monitorVolume * 100).roundToInt()}%", color = VkCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = monitorVolume,
                        onValueChange = onMonitorVolumeChange,
                        valueRange = 0.1f..1.0f,
                        colors = SliderDefaults.colors(thumbColor = VkCyan, activeTrackColor = VkCyan),
                        modifier = Modifier.height(30.dp)
                    )
                }

                PremiumButton(
                    text = "Ganti Audio Karaoke",
                    onClick = onOpenPicker,
                    enabled = !isRecording,
                    tier = PremiumButtonTier.SECONDARY,
                    leadingIcon = Icons.Default.FolderOpen,
                    accentColor = VkPurple,
                    contentColor = Color.White,
                    fontSize = 12.sp,
                    cornerRadius = 10.dp,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "karaoke_change_btn"
                )
            }
        }
    }
}

@Composable
internal fun KaraokePickerDialog(
    audioTracks: List<MediaItemEntity>,
    onPickFromFile: () -> Unit,
    onSelectLibraryTrack: (MediaItemEntity) -> Unit,
    onDismiss: () -> Unit
) {
    // Prioritize exported stems / karaoke / instrumental tracks at the top
    val sortedTracks = audioTracks.sortedByDescending {
        val hay = "${it.displayName} ${it.album}".lowercase()
        hay.contains("karaoke") || hay.contains("minus") || hay.contains("inst") || hay.contains("stems")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VkPanel,
        title = {
            Text("Pilih Audio Karaoke", color = Color.White, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PremiumButton(
                    text = "Pilih File Audio dari HP",
                    onClick = onPickFromFile,
                    tier = PremiumButtonTier.PRIMARY,
                    leadingIcon = Icons.Default.FolderOpen,
                    accentColor = VkPurple,
                    contentColor = Color(0xFF0E081A),
                    fontSize = 12.5.sp,
                    cornerRadius = 12.dp,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "karaoke_pick_file_btn"
                )
                Text(
                    if (sortedTracks.isEmpty()) "Belum ada lagu di perpustakaan aplikasi."
                    else "Atau pilih dari perpustakaan lagu (${sortedTracks.size}):",
                    color = Color.White.copy(alpha = 0.68f),
                    fontSize = 11.5.sp
                )
                if (sortedTracks.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().height(220.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(sortedTracks, key = { it.uri }) { track ->
                            Surface(
                                color = VkCard,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectLibraryTrack(track) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.size(34.dp).clip(CircleShape).background(VkPurple.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.AudioFile, contentDescription = null, tint = VkPurple, modifier = Modifier.size(18.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            track.displayName,
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            formatKaraokeTime(track.durationMs),
                                            color = Color.White.copy(alpha = 0.56f),
                                            fontSize = 10.5.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup", color = Color.White.copy(alpha = 0.78f))
            }
        }
    )
}

@Composable
internal fun SaveVocalKaraokeDialog(
    hasKaraoke: Boolean,
    karaokeTitle: String?,
    takeNameInput: String,
    mixSettings: VocalMixSettings,
    isSaving: Boolean,
    onTakeNameChange: (String) -> Unit,
    onMixSettingsChange: (VocalMixSettings) -> Unit,
    onSaveBoth: () -> Unit,
    onSaveVocalOnly: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        containerColor = VkPanel,
        title = {
            Text(
                if (hasKaraoke) "Simpan Hasil Rekaman Karaoke" else "Simpan Rekaman Vokal",
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (hasKaraoke) {
                        "Akan menyimpan 2 file WAV di Music/LEMBATA_VOCALS/:\n• _Vokal.wav (vokal terpisah)\n• _Mix_Karaoke.wav (vokal menyatu dengan musik)"
                    } else {
                        "Tersimpan ke Music/LEMBATA_VOCALS/ dalam format WAV 44.1 kHz jernih."
                    },
                    color = Color.White.copy(alpha = 0.74f),
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp
                )
                if (hasKaraoke && !karaokeTitle.isNullOrBlank()) {
                    Text(
                        "Musik: $karaokeTitle",
                        color = VkPurple,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedTextField(
                    value = takeNameInput,
                    onValueChange = onTakeNameChange,
                    label = { Text("Nama dasar file rekaman") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("vocal_save_name_input")
                )
                if (hasKaraoke) {
                    Surface(color = VkCard, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Volume Vokal", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Text("${(mixSettings.vocalGain * 100).roundToInt()}%", color = VkGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Slider(
                                value = mixSettings.vocalGain,
                                onValueChange = { onMixSettingsChange(mixSettings.copy(vocalGain = it)) },
                                valueRange = 0.2f..2.0f,
                                colors = SliderDefaults.colors(thumbColor = VkGreen, activeTrackColor = VkGreen),
                                modifier = Modifier.height(28.dp)
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Volume Musik Karaoke", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Text("${(mixSettings.musicGain * 100).roundToInt()}%", color = VkPurple, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Slider(
                                value = mixSettings.musicGain,
                                onValueChange = { onMixSettingsChange(mixSettings.copy(musicGain = it)) },
                                valueRange = 0.0f..1.5f,
                                colors = SliderDefaults.colors(thumbColor = VkPurple, activeTrackColor = VkPurple),
                                modifier = Modifier.height(28.dp)
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Sinkronisasi Vokal", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Text("${mixSettings.vocalOffsetMs} ms", color = VkCyan, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                            }
                            Slider(
                                value = mixSettings.vocalOffsetMs.toFloat(),
                                onValueChange = { onMixSettingsChange(mixSettings.copy(vocalOffsetMs = it.roundToInt())) },
                                valueRange = -250f..250f,
                                colors = SliderDefaults.colors(thumbColor = VkCyan, activeTrackColor = VkCyan),
                                modifier = Modifier.height(28.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (hasKaraoke) {
                PremiumButton(
                    text = if (isSaving) "Menyimpan..." else "Simpan Keduanya",
                    onClick = onSaveBoth,
                    enabled = !isSaving && takeNameInput.isNotBlank(),
                    isLoading = isSaving,
                    tier = PremiumButtonTier.SUCCESS,
                    accentColor = VkGreen,
                    contentColor = Color(0xFF041410),
                    fontSize = 12.sp,
                    cornerRadius = 12.dp,
                    testTag = "vocal_save_both_btn"
                )
            } else {
                PremiumButton(
                    text = if (isSaving) "Menyimpan..." else "Simpan",
                    onClick = onSaveVocalOnly,
                    enabled = !isSaving && takeNameInput.isNotBlank(),
                    isLoading = isSaving,
                    tier = PremiumButtonTier.SUCCESS,
                    accentColor = VkGreen,
                    contentColor = Color(0xFF041410),
                    fontSize = 12.sp,
                    cornerRadius = 12.dp,
                    testTag = "vocal_save_only_btn"
                )
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (hasKaraoke) {
                    TextButton(
                        onClick = onSaveVocalOnly,
                        enabled = !isSaving && takeNameInput.isNotBlank()
                    ) {
                        Text("Hanya Vokal", color = VkCyan, fontWeight = FontWeight.Bold)
                    }
                }
                TextButton(onClick = onDismiss, enabled = !isSaving) {
                    Text("Batal", color = Color.White.copy(alpha = 0.72f))
                }
            }
        }
    )
}

internal fun formatKaraokeTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format(java.util.Locale.US, "%02d:%02d", min, sec)
}
