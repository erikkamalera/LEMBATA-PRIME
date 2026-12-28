package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.database.MediaItemEntity
import com.example.core.database.PlaylistEntity
import com.example.core.util.FormatUtils
import com.example.media.MusicPlayerState
import com.example.ui.theme.LocalLembataColors

@Composable
fun LuxuryTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {}
) {
    val ext = LocalLembataColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            PremiumIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Kembali",
                onClick = onBack,
                tint = if (ext.isDark) Color.White else ext.goldAccent,
                accentColor = ext.electricBlue,
                modifier = Modifier.testTag("top_bar_back_button")
            )
            Spacer(Modifier.width(4.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (ext.isDark) Color(0xFFAEC0F0) else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        actions()
    }
}

@Composable
fun WhaleBrandHeader(modifier: Modifier = Modifier) {
    val ext = LocalLembataColors.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(ext.neonMagenta.copy(alpha = 0.45f), ext.electricBlue.copy(alpha = 0.2f), Color.Transparent)
                    )
                )
                .padding(2.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_launcher_whale),
                contentDescription = "LEMBATA PRIME emblem",
                modifier = Modifier
                    .size(39.dp)
                    .clip(CircleShape)
                    .border(
                        1.8.dp,
                        Brush.linearGradient(listOf(ext.champagne, ext.electricBlue, ext.neonMagenta)),
                        CircleShape
                    ),
                contentScale = ContentScale.Crop
            )
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = "LEMBATA PRIME",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp,
                    fontSize = 16.sp
                ),
                color = if (ext.isDark) Color.White else ext.goldAccent,
                maxLines = 1
            )
            Text(
                text = "Musik • Video • Studio",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.4.sp
                ),
                color = if (ext.isDark) Color(0xFFB5C7F7) else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun LuxuryEmptyState(
    icon: ImageVector,
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalLembataColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(ext.neonMagenta.copy(alpha = 0.28f), ext.electricBlue.copy(alpha = 0.14f), Color.Transparent)
                    )
                )
                .border(
                    1.5.dp,
                    Brush.linearGradient(listOf(ext.champagne, ext.neonMagenta)),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ext.champagne,
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            PremiumButton(
                text = actionLabel,
                onClick = onAction,
                tier = PremiumButtonTier.PRIMARY,
                accentColor = ext.goldAccent,
                contentColor = Color.White,
                cornerRadius = 99.dp,
                testTag = "empty_state_action_button"
            )
        }
    }
}

@Composable
fun MiniMusicPlayerBar(
    musicState: MusicPlayerState,
    onOpenPlayer: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val track = musicState.currentTrack ?: return
    val ext = LocalLembataColors.current
    val progress = if (musicState.durationMs > 0L) {
        (musicState.positionMs.toFloat() / musicState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 5.dp)
            .border(
                1.1.dp,
                Brush.horizontalGradient(
                    listOf(ext.neonMagenta.copy(alpha = 0.65f), ext.electricBlue.copy(alpha = 0.65f))
                ),
                RoundedCornerShape(26.dp)
            )
            .clip(RoundedCornerShape(26.dp))
            .clickable(onClick = onOpenPlayer)
            .testTag("mini_music_player_bar"),
        color = Color.Transparent,
        tonalElevation = 4.dp
    ) {
        Column(
            modifier = Modifier.background(
                if (ext.isDark) {
                    Brush.horizontalGradient(
                        listOf(Color(0xE81C165A), Color(0xE810246B), Color(0xE8171352))
                    )
                } else {
                    Brush.horizontalGradient(listOf(Color(0xF5EBF1FF), Color(0xF5F5F0FF)))
                }
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(ext.neonMagenta, ext.electricBlue))
                        )
                        .padding(2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0A1242)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (musicState.isPlaying) {
                            AudioVisualizerBars(barCount = 4, barColor = ext.champagne, maxHeight = 18.dp)
                        } else {
                            Icon(Icons.Default.MusicNote, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.displayName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (ext.isDark) Color.White else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist.ifBlank { "Unknown Artist" },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (ext.isDark) Color(0xFFB5C7F7) else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onTogglePlay, modifier = Modifier.testTag("mini_player_play_pause")) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .premiumGlassSurface(
                                cornerRadius = 18.dp,
                                accentColor = Color(0xFF126BFF),
                                glowEnabled = true,
                                isDark = ext.isDark
                            )
                            .background(
                                Brush.linearGradient(listOf(Color(0xFF28C3FF), Color(0xFF126BFF))),
                                CircleShape
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (musicState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (musicState.isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                IconButton(onClick = onNext, modifier = Modifier.testTag("mini_player_next")) {
                    Icon(
                        Icons.Default.SkipNext,
                        contentDescription = "Next track",
                        tint = if (ext.isDark) Color.White else MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = onClose, modifier = Modifier.testTag("mini_player_close")) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Close mini player",
                        tint = if (ext.isDark) Color(0xFFAEC0F0) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(Color.White.copy(alpha = 0.12f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(2.5.dp)
                        .background(
                            Brush.horizontalGradient(listOf(ext.neonMagenta, ext.electricBlue, ext.champagne))
                        )
                )
            }
        }
    }
}

@Composable
fun AudioVisualizerBars(
    barCount: Int = 12,
    barColor: Color,
    maxHeight: androidx.compose.ui.unit.Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "visualizer")
    val ext = LocalLembataColors.current
    Row(
        modifier = modifier.height(maxHeight),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        repeat(barCount) { idx ->
            val phase by transition.animateFloat(
                initialValue = 0.22f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 320 + (idx % 6) * 95, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "bar_$idx"
            )
            val ratio = if (barCount > 1) idx.toFloat() / (barCount - 1) else 0.5f
            val tint = when {
                barCount <= 5 -> barColor
                ratio < 0.35f -> ext.neonMagenta
                ratio < 0.7f -> ext.electricBlue
                else -> ext.champagne
            }
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(maxHeight * phase)
                    .clip(RoundedCornerShape(3.dp))
                    .background(
                        Brush.verticalGradient(listOf(tint, ext.neonPurple.copy(alpha = 0.7f)))
                    )
            )
        }
    }
}

@Composable
fun MediaInfoDialog(item: MediaItemEntity, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Informasi Media", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                InfoRow("Nama", item.displayName)
                InfoRow("Tipe", item.type)
                InfoRow("MIME", item.mimeType)
                InfoRow("Ukuran", FormatUtils.formatSize(item.sizeBytes))
                if (item.width > 0 && item.height > 0) InfoRow("Resolusi", "${item.width} × ${item.height} px")
                if (item.durationMs > 0) InfoRow("Durasi", FormatUtils.formatDuration(item.durationMs))
                if (item.artist.isNotBlank()) InfoRow("Artis", item.artist)
                if (item.album.isNotBlank()) InfoRow("Album", item.album)
                if (item.bucketName.isNotBlank()) InfoRow("Folder", item.bucketName)
                InfoRow("Ditambahkan", FormatUtils.formatDateTime(item.dateAdded))
                InfoRow("Diubah", FormatUtils.formatDateTime(item.dateModified))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(86.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun RenameMediaDialog(
    currentName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ubah Nama") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text("Nama baru") },
                modifier = Modifier.fillMaxWidth().testTag("rename_media_input")
            )
        },
        confirmButton = {
            PremiumButton(
                text = "Simpan",
                onClick = { if (name.isNotBlank()) onConfirm(name); onDismiss() },
                tier = PremiumButtonTier.PRIMARY,
                minHeight = 44.dp,
                testTag = "rename_confirm_button"
            )
        },
        dismissButton = {
            PremiumButton(
                text = "Batal",
                onClick = onDismiss,
                tier = PremiumButtonTier.SECONDARY,
                minHeight = 44.dp
            )
        }
    )
}

@Composable
fun ConfirmDeleteDialog(
    itemName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Konfirmasi Hapus") },
        text = { Text("Yakin ingin menghapus \"$itemName\"? Tindakan ini memerlukan persetujuan Anda dan tidak dapat dibatalkan.") },
        confirmButton = {
            PremiumButton(
                text = "Hapus",
                onClick = { onConfirm(); onDismiss() },
                tier = PremiumButtonTier.DANGER,
                accentColor = MaterialTheme.colorScheme.error,
                minHeight = 44.dp,
                testTag = "confirm_delete_button"
            )
        },
        dismissButton = {
            PremiumButton(
                text = "Batal",
                onClick = onDismiss,
                tier = PremiumButtonTier.SECONDARY,
                minHeight = 44.dp
            )
        }
    )
}

@Composable
fun AddToPlaylistDialog(
    playlists: List<PlaylistEntity>,
    onPick: (Long) -> Unit,
    onCreateNew: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambahkan ke Playlist") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                playlists.forEach { pl ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onPick(pl.id); onDismiss() },
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = pl.name,
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    label = { Text("Buat playlist baru") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            if (newName.isNotBlank()) {
                PremiumButton(
                    text = "Buat",
                    onClick = { onCreateNew(newName.trim()); newName = "" },
                    tier = PremiumButtonTier.PRIMARY,
                    minHeight = 44.dp
                )
            }
        },
        dismissButton = {
            PremiumButton(
                text = "Tutup",
                onClick = onDismiss,
                tier = PremiumButtonTier.SECONDARY,
                minHeight = 44.dp
            )
        }
    )
}

fun shareMedia(context: Context, item: MediaItemEntity) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = item.mimeType.ifBlank { "*/*" }
        putExtra(Intent.EXTRA_STREAM, Uri.parse(item.uri))
        putExtra(Intent.EXTRA_SUBJECT, item.displayName)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "Bagikan ${item.displayName}"))
    }
}

fun shareText(context: Context, subject: String, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, subject))
    }
}
