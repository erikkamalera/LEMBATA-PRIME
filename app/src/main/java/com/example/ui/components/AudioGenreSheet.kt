package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.media.AudioGenres
import com.example.ui.theme.LocalLembataColors

/**
 * Shared Pro Studio Equalizer & Music Genre Sheet used by BOTH NowPlayingScreen and VideoPlayerScreen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioGenreSheet(
    activeGenre: String,
    bassBoost: Int,
    virtualizer: Int,
    loudnessGain: Int = 0,
    volume: Float = 1f,
    speed: Float = 1f,
    pitch: Float = 1f,
    eqEnabled: Boolean = true,
    isPlaying: Boolean = true,
    bandFactors: List<Float> = AudioGenres.find(activeGenre).bandFactors,
    audioFxSupported: Boolean = true,
    onToggleEq: (Boolean) -> Unit = {},
    onSelectGenre: (String) -> Unit,
    onChangeBand: (Int, Float) -> Unit = { _, _ -> },
    onChangeBass: (Int) -> Unit,
    onChangeVirtualizer: (Int) -> Unit,
    onChangeLoudness: (Int) -> Unit = {},
    onChangeVolume: (Float) -> Unit = {},
    onChangeSpeed: (Float) -> Unit = {},
    onChangePitch: (Float) -> Unit = {},
    onDismiss: () -> Unit
) {
    val ext = LocalLembataColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StudioAudioConsole(
                title = "GENRE & EQUALIZER STUDIO",
                subtitle = AudioGenres.find(activeGenre).description,
                isPlaying = isPlaying,
                eqEnabled = eqEnabled,
                activeGenre = activeGenre,
                bandFactors = bandFactors,
                bassBoost = bassBoost,
                virtualizer = virtualizer,
                loudnessGain = loudnessGain,
                volume = volume,
                speed = speed,
                pitch = pitch,
                showTransport = false,
                onToggleEq = onToggleEq,
                onSelectGenre = onSelectGenre,
                onChangeBand = onChangeBand,
                onChangeBass = onChangeBass,
                onChangeVirtualizer = onChangeVirtualizer,
                onChangeLoudness = onChangeLoudness,
                onChangeVolume = onChangeVolume,
                onChangeSpeed = onChangeSpeed,
                onChangePitch = onChangePitch
            )
            if (!audioFxSupported) {
                Text(
                    "Catatan: efek EQ hardware aktif otomatis pada perangkat yang mendukung Android AudioFX.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent, contentColor = ext.onAccent),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Terapkan & Tutup", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
