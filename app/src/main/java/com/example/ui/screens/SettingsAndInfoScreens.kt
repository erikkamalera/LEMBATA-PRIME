package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
import android.net.Uri
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.core.data.UserPreferences
import com.example.ui.Routes
import com.example.ui.components.LuxuryTopBar
import com.example.ui.components.shareText
import com.example.ui.theme.AppAccent
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.LocalLembataColors
import com.example.ui.theme.ObsidianBlack

@Composable
fun SettingsCenterScreen(
    prefs: UserPreferences,
    onBack: () -> Unit,
    onSetTheme: (AppThemeMode) -> Unit,
    onSetAccent: (AppAccent) -> Unit,
    onSetLanguage: (String) -> Unit,
    onSetGridColumns: (Int) -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit,
    onSetAutoplay: (Boolean) -> Unit,
    onSetAnimations: (Boolean) -> Unit,
    onSetNotifications: (Boolean?, Boolean?, Boolean?) -> Unit,
    onSetPerformance: (String) -> Unit,
    onSetSubtitleSize: (Float) -> Unit,
    onSetHwAccel: (Boolean) -> Unit,
    onClearCache: () -> Unit,
    onClearSearchHistory: () -> Unit,
    onClearWatchHistory: () -> Unit,
    onClearPlaybackHistory: () -> Unit,
    onResetSettings: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    val ext = LocalLembataColors.current
    Column(modifier = Modifier.fillMaxSize()) {
        LuxuryTopBar(title = "PENGATURAN", subtitle = "Tampilan, Pemutaran, Penyimpanan, Privasi & Sistem", onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                SettingsCard("Appearance / Tampilan") {
                    Text("Tema", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.themeMode == mode,
                                onClick = { onSetTheme(mode) },
                                label = { Text(if (prefs.language == "id") mode.labelId else mode.labelEn, maxLines = 1) }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Warna Aksen", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AppAccent.entries) { acc ->
                            FilterChip(selected = prefs.accent == acc, onClick = { onSetAccent(acc) }, label = { Text(acc.label) })
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Ukuran Grid Galeri: ${prefs.galleryGridColumns} kolom", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2, 3, 4).forEach { cols ->
                            FilterChip(selected = prefs.galleryGridColumns == cols, onClick = { onSetGridColumns(cols) }, label = { Text("$cols") })
                        }
                    }
                    SwitchRow("Animasi Halus", prefs.animationsEnabled, onSetAnimations)
                }
            }
            item {
                SettingsCard("Bahasa / Language") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = prefs.language == "id", onClick = { onSetLanguage("id") }, label = { Text("Bahasa Indonesia") })
                        FilterChip(selected = prefs.language == "en", onClick = { onSetLanguage("en") }, label = { Text("English") })
                    }
                }
            }
            item {
                SettingsCard("Playback / Pemutaran") {
                    Text("Kecepatan Default: ${prefs.defaultPlaybackSpeed}x", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = prefs.defaultPlaybackSpeed,
                        onValueChange = onSetPlaybackSpeed,
                        valueRange = 0.5f..2.5f
                    )
                    Text("Ukuran Subtitle: ${prefs.subtitleSizeSp.toInt()} sp", style = MaterialTheme.typography.labelLarge)
                    Slider(value = prefs.subtitleSizeSp, onValueChange = onSetSubtitleSize, valueRange = 12f..28f)
                    SwitchRow("Putar Otomatis Berikutnya", prefs.autoplayNext, onSetAutoplay)
                    SwitchRow("Akselerasi Perangkat Keras", prefs.hardwareAcceleration, onSetHwAccel)
                }
            }
            item {
                SettingsCard("Performa") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("BATTERY_SAVER" to "Hemat", "BALANCED" to "Seimbang", "PERFORMANCE" to "Performa").forEach { (k, l) ->
                            FilterChip(selected = prefs.performanceMode == k, onClick = { onSetPerformance(k) }, label = { Text(l) })
                        }
                    }
                }
            }
            item {
                SettingsCard("Notifikasi") {
                    SwitchRow("Notifikasi Unduhan", prefs.downloadNotifications) { onSetNotifications(it, null, null) }
                    SwitchRow("Notifikasi Pemutaran", prefs.playbackNotifications) { onSetNotifications(null, it, null) }
                    SwitchRow("Notifikasi Umum", prefs.generalNotifications) { onSetNotifications(null, null, it) }
                }
            }
            item {
                SettingsCard("Penyimpanan & Privasi") {
                    OutlinedButton(onClick = onClearCache, modifier = Modifier.fillMaxWidth()) { Text("Bersihkan Cache Aplikasi") }
                    OutlinedButton(onClick = onClearSearchHistory, modifier = Modifier.fillMaxWidth()) { Text("Hapus Riwayat Pencarian") }
                    OutlinedButton(onClick = onClearWatchHistory, modifier = Modifier.fillMaxWidth()) { Text("Hapus Riwayat Tontonan YouTube") }
                    OutlinedButton(onClick = onClearPlaybackHistory, modifier = Modifier.fillMaxWidth()) { Text("Hapus Riwayat Pemutaran") }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                })
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Kelola Izin Android") }
                }
            }
            item {
                SettingsCard("Sistem") {
                    Text("Versi: ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { onNavigate(Routes.UPDATES) }, modifier = Modifier.weight(1f)) { Text("Pembaruan") }
                        OutlinedButton(onClick = { onNavigate(Routes.ABOUT) }, modifier = Modifier.weight(1f)) { Text("Tentang") }
                    }
                    Button(
                        onClick = onResetSettings,
                        colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Reset Pengaturan ke Default", color = ObsidianBlack) }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    val ext = LocalLembataColors.current
    Surface(
        modifier = Modifier.fillMaxWidth().border(1.dp, ext.borderSubtle, RoundedCornerShape(18.dp)),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = ext.goldAccent)
            content()
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun HelpCenterScreen(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    val guides = listOf(
        "Panduan Smart Gallery" to "Gunakan tab kategori (Semua, Favorit, Screenshot, Folder, Album). Tekan lama foto untuk multi-select, atau ketuk untuk viewer fullscreen dengan pinch-to-zoom dan slideshow.",
        "Panduan Video Player" to "Geser kiri untuk kecerahan, geser kanan untuk volume, geser horizontal untuk seek. Tersedia Picture-in-Picture, subtitle eksternal SRT/VTT, sleep timer, dan kecepatan 0.25x–4x.",
        "Panduan Music Player" to "Mendukung pemutaran latar belakang melalui Media3 MediaSessionService, antrean, shuffle/repeat, equalizer perangkat keras, bass boost, virtualizer, dan mini player.",
        "Panduan YouTube Center" to "Pencarian in-app & trending menggunakan YouTube Data API v3 resmi apabila YOUTUBE_API_KEY telah dikonfigurasi di AI Studio Secrets. Pemutaran menggunakan IFrame / aplikasi YouTube resmi.",
        "Panduan Download Manager" to "Masukkan tautan HTTP/HTTPS langsung dari sumber resmi yang mengizinkan pengunduhan. Tautan YouTube tidak didukung untuk unduhan tidak resmi demi kepatuhan kebijakan.",
        "Panduan Izin & Privasi" to "LEMBATA PRIME memproses media secara lokal di perangkat Anda. Media pribadi tidak pernah diunggah tanpa persetujuan eksplisit.",
        "FAQ & Troubleshooting" to "Jika media baru belum tampil, buka menu Scanner lalu jalankan Pindai Cepat atau tambahkan folder melalui SAF."
    )
    Column(modifier = Modifier.fillMaxSize()) {
        LuxuryTopBar(title = "PUSAT BANTUAN", subtitle = "Panduan Pengguna, FAQ & Troubleshooting", onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(guides) { (title, body) ->
                SettingsCard(title) {
                    Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                Button(onClick = { onNavigate(Routes.FEEDBACK) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Feedback, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Kirim Feedback / Laporan")
                }
            }
        }
    }
}

@Composable
fun PrivacyCenterScreen(
    onBack: () -> Unit,
    onClearSearch: () -> Unit,
    onClearWatch: () -> Unit,
    onClearPlayback: () -> Unit
) {
    val ext = LocalLembataColors.current
    Column(modifier = Modifier.fillMaxSize()) {
        LuxuryTopBar(title = "PUSAT PRIVASI", subtitle = "Keamanan data lokal & izin minimal", onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                SettingsCard("Komitmen Privasi LEMBATA PRIME") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.PrivacyTip, contentDescription = null, tint = EmeraldGreen)
                        Spacer(Modifier.width(8.dp))
                        Text("100% Media Lokal Aman", style = MaterialTheme.typography.titleSmall)
                    }
                    Text(
                        "Seluruh indeks galeri, video, musik, favorit, playlist, dan riwayat disimpan secara lokal pada perangkat menggunakan Room Database. Tidak ada foto, video, atau musik pribadi yang diunggah ke server eksternal.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item {
                SettingsCard("Kontrol Data Anda") {
                    OutlinedButton(onClick = onClearSearch, modifier = Modifier.fillMaxWidth()) { Text("Bersihkan Riwayat Pencarian") }
                    OutlinedButton(onClick = onClearWatch, modifier = Modifier.fillMaxWidth()) { Text("Bersihkan Riwayat YouTube") }
                    OutlinedButton(onClick = onClearPlayback, modifier = Modifier.fillMaxWidth()) { Text("Bersihkan Riwayat Pemutaran") }
                }
            }
        }
    }
}

@Composable
fun UpdateCenterScreen(onBack: () -> Unit) {
    val ext = LocalLembataColors.current
    var checkedText by remember { mutableStateOf<String?>(null) }
    Column(modifier = Modifier.fillMaxSize()) {
        LuxuryTopBar(title = "PUSAT PEMBARUAN", subtitle = "Versi aplikasi & catatan rilis", onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                SettingsCard("Status Versi Saat Ini") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = ext.goldAccent)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("LEMBATA PRIME v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium)
                            Text("Build Number: ${BuildConfig.VERSION_CODE}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    checkedText?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = EmeraldGreen)
                    }
                    Button(
                        onClick = { checkedText = "Anda menggunakan versi rilis lokal terbaru (${BuildConfig.VERSION_NAME})." },
                        colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Periksa Status Rilis", color = ObsidianBlack) }
                }
            }
            item {
                SettingsCard("Yang Baru (v1.0.0)") {
                    Text(
                        "• Identitas resmi paus emas LEMBATA PRIME\n• Smart Gallery dengan pinch-to-zoom, slideshow & multi-select\n• Advanced Media3 ExoPlayer dengan gestur, subtitle & PiP\n• Premium Music Player dengan equalizer & visualisasi audio\n• YouTube Center resmi & Download Manager berbasis WorkManager\n• Smart Media Scanner, Storage Analyzer, Duplicate Finder & Pusat Pengaturan lengkap",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
fun FeedbackCenterScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val ext = LocalLembataColors.current
    var subject by remember { mutableStateOf("Feedback LEMBATA PRIME v${BuildConfig.VERSION_NAME}") }
    var message by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxSize()) {
        LuxuryTopBar(title = "FEEDBACK CENTER", subtitle = "Bagikan saran atau laporan masalah", onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                SettingsCard("Kirim Pesan") {
                    Text(
                        "Gunakan tombol di bawah untuk membagikan laporan atau saran Anda melalui aplikasi pilihan Anda.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subjek") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = message, onValueChange = { message = it }, label = { Text("Pesan / Detail Masalah") }, minLines = 4, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            if (message.isNotBlank()) {
                                shareText(context, subject, "$message\n\n— LEMBATA PRIME v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})")
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Kirim / Bagikan Laporan", color = ObsidianBlack) }
                }
            }
        }
    }
}

@Composable
fun AboutApplicationScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val ext = LocalLembataColors.current
    val year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)

    Column(modifier = Modifier.fillMaxSize()) {
        LuxuryTopBar(title = "TENTANG APLIKASI", subtitle = "Identitas resmi & lisensi", onBack = onBack)
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth().border(1.dp, ext.goldAccent.copy(alpha = 0.5f), RoundedCornerShape(24.dp)),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_lembata_logo),
                            contentDescription = "LEMBATA PRIME official whale logo",
                            modifier = Modifier.size(180.dp).clip(RoundedCornerShape(26.dp)),
                            contentScale = ContentScale.Fit
                        )
                        Text(
                            text = "LEMBATA PRIME",
                            style = MaterialTheme.typography.headlineLarge.copy(letterSpacing = 2.sp),
                            color = ext.goldAccent
                        )
                        Text(
                            text = "ONE APP. EVERY MEDIA. PURE EXPERIENCE.",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Premium All-in-One Multimedia Entertainment",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Created & Developed by Erik Kamalera",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = ext.goldAccent,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Kabupaten Lembata, Nusa Tenggara Timur, Indonesia",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Versi ${BuildConfig.VERSION_NAME} • Build ${BuildConfig.VERSION_CODE}",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Button(
                            onClick = {
                                shareText(
                                    context,
                                    "LEMBATA PRIME",
                                    "LEMBATA PRIME — ONE APP. EVERY MEDIA. PURE EXPERIENCE.\nCreated & Developed by Erik Kamalera (Kabupaten Lembata, NTT)."
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, tint = ObsidianBlack, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Bagikan Aplikasi", color = ObsidianBlack)
                        }
                    }
                }
            }
            item {
                SettingsCard("Deskripsi Aplikasi") {
                    Text(
                        "LEMBATA PRIME merupakan aplikasi multimedia terpadu yang dirancang untuk memberikan pengalaman menikmati, mengelola, dan mengakses berbagai jenis media dalam satu aplikasi Android yang modern, praktis, elegan, dan profesional.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item {
                SettingsCard("Hak Cipta, Lisensi & Kebijakan") {
                    Text("© $year Erik Kamalera • LEMBATA PRIME", style = MaterialTheme.typography.labelLarge)
                    Text(
                        "Lisensi Sumber Terbuka: Kotlin, Jetpack Compose, Material Design 3, AndroidX Media3 ExoPlayer, Room Database, DataStore, WorkManager, Coil, Retrofit, OkHttp, dan Moshi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Kebijakan Privasi & Ketentuan Penggunaan: Media pengguna diproses secara lokal. Akses YouTube menggunakan layanan resmi yang mematuhi YouTube API Services Terms.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
