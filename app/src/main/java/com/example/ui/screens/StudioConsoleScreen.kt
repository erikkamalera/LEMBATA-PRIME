package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.example.core.database.MediaItemEntity
import com.example.core.util.FormatUtils
import com.example.media.MusicPlayerState
import com.example.ui.components.LuxuryTopBar
import com.example.ui.components.StudioAudioConsole
import com.example.ui.theme.LocalLembataColors

/**
 * Dedicated Pro Studio Equalizer & DJ Audio Mixer Console screen.
 * Framed in the luminous Royal Pearl theme with the iconic machined dark console deck.
 */
@Composable
fun StudioConsoleScreen(
    musicState: MusicPlayerState,
    audioTracks: List<MediaItemEntity>,
    onBack: () -> Unit,
    onToggleEq: (Boolean) -> Unit,
    onSelectGenre: (String) -> Unit,
    onChangeBand: (Int, Float) -> Unit,
    onChangeBass: (Int) -> Unit,
    onChangeVirtualizer: (Int) -> Unit,
    onChangeLoudness: (Int) -> Unit,
    onChangeVolume: (Float) -> Unit,
    onChangeSpeed: (Float) -> Unit,
    onChangePitch: (Float) -> Unit,
    onPlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onRewind: () -> Unit,
    onForward: () -> Unit,
    onToggleShuffle: () -> Unit,
    onSetRepeatMode: (Int) -> Unit,
    onToggleSkipSilence: (Boolean) -> Unit,
    onSetSleepTimer: (Int) -> Unit,
    onPlayTrack: (List<MediaItemEntity>, Int) -> Unit,
    onOpenMixer: () -> Unit = {}
) {
    val ext = LocalLembataColors.current
    val track = musicState.currentTrack

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.0f))
    ) {
        LuxuryTopBar(
            title = "STUDIO EQ & MIXER",
            subtitle = track?.displayName ?: "Siap memutar audio & efek DSP",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, ext.goldAccent, RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenMixer),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.GraphicEq, contentDescription = null, tint = ext.goldAccent, modifier = Modifier.size(24.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Buka Audio Mixing Studio", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Text("Mix 2 lagu, EQ 5-band, Reverb & Export WAV Identik 100%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("MIX", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold), color = ext.goldAccent)
                    }
                }
            }
            item {
                StudioAudioConsole(
                    title = track?.displayName?.take(28) ?: "LEMBATA STUDIO EQ",
                    subtitle = "${musicState.eqPreset} • ${if (musicState.eqEnabled) "EQ ON" else "BYPASS"}",
                    isPlaying = musicState.isPlaying,
                    eqEnabled = musicState.eqEnabled,
                    activeGenre = musicState.eqPreset,
                    bandFactors = musicState.bandFactors,
                    bassBoost = musicState.bassBoost,
                    virtualizer = musicState.virtualizer,
                    loudnessGain = musicState.loudnessGain,
                    volume = musicState.volume,
                    speed = musicState.playbackSpeed,
                    pitch = musicState.pitch,
                    showTransport = true,
                    onToggleEq = onToggleEq,
                    onSelectGenre = onSelectGenre,
                    onChangeBand = onChangeBand,
                    onChangeBass = onChangeBass,
                    onChangeVirtualizer = onChangeVirtualizer,
                    onChangeLoudness = onChangeLoudness,
                    onChangeVolume = onChangeVolume,
                    onChangeSpeed = onChangeSpeed,
                    onChangePitch = onChangePitch,
                    onPlayPause = onPlayPause,
                    onPrev = onPrev,
                    onNext = onNext,
                    onRewind = onRewind,
                    onForward = onForward
                )
            }

            // Playback Mode & Pro Switches Card
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ext.borderSubtle, RoundedCornerShape(18.dp)),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = ext.goldAccent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Mode Putar & Kontrol Pro",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = musicState.shuffleEnabled,
                                    onClick = onToggleShuffle,
                                    label = { Text(if (musicState.shuffleEnabled) "Acak" else "Berurutan", maxLines = 1) },
                                    leadingIcon = { Icon(Icons.Default.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = musicState.repeatMode == Player.REPEAT_MODE_OFF,
                                    onClick = { onSetRepeatMode(Player.REPEAT_MODE_OFF) },
                                    label = { Text("Sekali → Lanjut", maxLines = 1) }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = musicState.repeatMode == Player.REPEAT_MODE_ONE,
                                    onClick = { onSetRepeatMode(Player.REPEAT_MODE_ONE) },
                                    label = { Text("Ulang 1", maxLines = 1) },
                                    leadingIcon = { Icon(Icons.Default.RepeatOne, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = musicState.repeatMode == Player.REPEAT_MODE_ALL,
                                    onClick = { onSetRepeatMode(Player.REPEAT_MODE_ALL) },
                                    label = { Text("Ulang Semua", maxLines = 1) },
                                    leadingIcon = { Icon(Icons.Default.Repeat, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = musicState.skipSilence,
                                    onClick = { onToggleSkipSilence(!musicState.skipSilence) },
                                    label = { Text("Lewati Jeda", maxLines = 1) }
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Bedtime, contentDescription = null, tint = ext.goldAccent, modifier = Modifier.size(16.dp))
                            Text("Sleep Timer:", style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.width(4.dp))
                            listOf(0 to "Off", 15 to "15m", 30 to "30m", 60 to "60m").forEach { (m, l) ->
                                FilterChip(
                                    selected = (m == 0 && musicState.sleepTimerRemainingSec == 0),
                                    onClick = { onSetSleepTimer(m) },
                                    label = { Text(l, maxLines = 1) }
                                )
                            }
                        }
                        if (musicState.sleepTimerRemainingSec > 0) {
                            Text(
                                "Sisa waktu tidur: ${FormatUtils.formatDuration(musicState.sleepTimerRemainingSec * 1000L)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.goldAccent
                            )
                        }
                    }
                }
            }

            // Quick Audio Track Selector right below the console
            if (audioTracks.isNotEmpty()) {
                item {
                    Text(
                        "Pilih Lagu Cepat (${audioTracks.size})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
                items(audioTracks.take(10), key = { it.uri }) { tr ->
                    val isCurrent = track?.uri == tr.uri
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .border(
                                1.dp,
                                if (isCurrent) ext.goldAccent else ext.borderSubtle,
                                RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                val idx = audioTracks.indexOfFirst { it.uri == tr.uri }.coerceAtLeast(0)
                                onPlayTrack(audioTracks, idx)
                            },
                        color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.MusicNote,
                                contentDescription = null,
                                tint = ext.goldAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tr.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${tr.artist.ifBlank { "Unknown" }} • ${FormatUtils.formatDuration(tr.durationMs)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
