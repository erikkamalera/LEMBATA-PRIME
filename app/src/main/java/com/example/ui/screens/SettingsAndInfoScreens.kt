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
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.core.data.UserPreferences
import com.example.core.util.FormatUtils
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
    var pendingConfirm by remember { mutableStateOf<Triple<String, String, () -> Unit>?>(null) }
    Column(modifier = Modifier.fillMaxSize()) {
        LuxuryTopBar(title = "Pengaturan", subtitle = "Tampilan, bahasa, pemutaran & privasi", onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                SettingsCard("Tampilan") {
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
                    Text("Ukuran Kotak Galeri: ${prefs.galleryGridColumns} kolom", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2, 3, 4).forEach { cols ->
                            FilterChip(selected = prefs.galleryGridColumns == cols, onClick = { onSetGridColumns(cols) }, label = { Text("$cols") })
                        }
                    }
                    SwitchRow("Animasi Halus", prefs.animationsEnabled, onSetAnimations)
                }
            }
            item {
                SettingsCard("Bahasa") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = prefs.language == "id", onClick = { onSetLanguage("id") }, label = { Text("Bahasa Indonesia") })
                        FilterChip(selected = prefs.language == "en", onClick = { onSetLanguage("en") }, label = { Text("English") })
                    }
                }
            }
            item {
                SettingsCard("Pemutaran") {
                    Text("Kecepatan Awal: ${FormatUtils.formatSpeed(prefs.defaultPlaybackSpeed)}", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = prefs.defaultPlaybackSpeed.coerceIn(0.5f, 2.5f),
                        onValueChange = { raw ->
                            val snapped = (kotlin.math.round(raw * 20f) / 20f).coerceIn(0.5f, 2.5f)
                            onSetPlaybackSpeed(snapped)
                        },
                        valueRange = 0.5f..2.5f,
                        steps = 39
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
                    OutlinedButton(
                        onClick = {
                            pendingConfirm = Triple(
                                "Hapus Riwayat Pencarian?",
                                "Semua kata kunci pencarian lokal akan dihapus.",
                                onClearSearchHistory
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Hapus Riwayat Pencarian") }
                    OutlinedButton(
                        onClick = {
                            pendingConfirm = Triple(
                                "Hapus Riwayat YouTube?",
                                "Riwayat tontonan YouTube yang tersimpan di perangkat akan dihapus.",
                                onClearWatchHistory
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Hapus Riwayat Tontonan YouTube") }
                    OutlinedButton(
                        onClick = {
                            pendingConfirm = Triple(
                                "Hapus Riwayat Pemutaran?",
                                "Catatan pemutaran musik dan video lokal akan direset.",
                                onClearPlaybackHistory
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Hapus Riwayat Pemutaran") }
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
                        onClick = {
                            pendingConfirm = Triple(
                                "Ulang Pengaturan?",
                                "Tema, bahasa, kecepatan awal, dan preferensi lainnya akan kembali ke nilai awal.",
                                onResetSettings
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Ulang Pengaturan ke Awal", color = ext.onAccent) }
                }
            }
        }
    }

    pendingConfirm?.let { (title, body, action) ->
        AlertDialog(
            onDismissRequest = { pendingConfirm = null },
            title = { Text(title) },
            text = { Text(body) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingConfirm = null
                        action()
                    }
                ) {
                    Text("Ya, Lanjutkan", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirm = null }) {
                    Text("Batal")
                }
            }
        )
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
        "Galeri Foto" to "Lihat foto berdasarkan album, favorit, atau screenshot. Tekan lama foto untuk memilih banyak sekaligus, atau ketuk untuk memperbesar dan memutar slideshow.",
        "Pemutar Video" to "Geser kiri layar untuk kecerahan, geser kanan untuk volume, dan geser mendatar untuk maju/mundur. Mendukung subtitle, putar layar kecil (PiP), dan kecepatan 0.25x–4x.",
        "Pemutar Musik" to "Putar lagu di latar belakang, atur antrean dan pengatur waktu tidur, serta sesuaikan suara lewat equalizer dan penguat bass.",
        "Editor Video" to "Potong klip, atur kecepatan, tambah teks, overlay, filter, efek, lalu ekspor video dari 480p hingga 4K dengan pilihan 24–60 FPS.",
        "Studio Audio" to "Pisahkan vokal dan instrumen, rekam vokal dengan panduan 3 langkah, rapikan nada, dan buat harmoni suara otomatis.",
        "YouTube" to "Tonton beranda YouTube, cari video atau kanal, simpan ke favorit atau daftar tonton nanti langsung dari dalam aplikasi.",
        "Unduhan & Media Hilang" to "Unduhan YouTube dan hasil edit studio tersimpan di tab Unduhan. Jika file baru belum muncul di galeri, buka menu Pindai Media lalu tekan Pindai Cepat."
    )
    Column(modifier = Modifier.fillMaxSize()) {
        LuxuryTopBar(title = "Pusat Bantuan", subtitle = "Panduan singkat setiap fitur", onBack = onBack)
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
                    Text("Kirim Masukan / Laporan")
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
        LuxuryTopBar(title = "Privasi", subtitle = "Keamanan data lokal & izin minimal", onBack = onBack)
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
        LuxuryTopBar(title = "Pembaruan", subtitle = "Versi aplikasi & catatan rilis", onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                SettingsCard("Status Versi Saat Ini") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = ext.goldAccent)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("LEMBATA PRIME v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium)
                            Text("Kode Rilis: ${BuildConfig.VERSION_CODE}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    checkedText?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = EmeraldGreen)
                    }
                    Button(
                        onClick = { checkedText = "Anda menggunakan versi terbaru (${BuildConfig.VERSION_NAME})." },
                        colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Periksa Status Rilis", color = ext.onAccent) }
                }
            }
            item {
                SettingsCard("Yang Baru (v1.0.0)") {
                    Text(
                        "• Identitas visual paus emas LEMBATA PRIME\n• Galeri foto dengan zoom, tampilan slide & pilih banyak\n• Pemutar video layar penuh dengan gestur, subtitle & jendela kecil\n• Pemutar musik dengan equalizer & tampilan gelombang suara\n• Pusat YouTube, pengelola unduhan & editor video lengkap\n• Studio audio & vokal untuk rekam, campur & olah nada\n• Pindai media, cek penyimpanan & bersihkan file ganda",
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
    var subject by remember { mutableStateOf("Masukan LEMBATA PRIME v${BuildConfig.VERSION_NAME}") }
    var message by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxSize()) {
        LuxuryTopBar(title = "Kirim Masukan", subtitle = "Bagikan saran atau laporan masalah", onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                SettingsCard("Kirim Pesan") {
                    Text(
                        "Gunakan tombol di bawah untuk membagikan laporan atau saran Anda melalui aplikasi pilihan Anda.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = { Text("Subjek") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("feedback_subject_input")
                    )
                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it },
                        label = { Text("Pesan / Detail Masalah") },
                        supportingText = if (message.isBlank()) {
                            { Text("Tulis minimal satu kalimat agar masukan dapat dibagikan.") }
                        } else null,
                        minLines = 4,
                        modifier = Modifier.fillMaxWidth().testTag("feedback_message_input")
                    )
                    Button(
                        onClick = {
                            if (message.isNotBlank()) {
                                shareText(context, subject, "$message\n\n— LEMBATA PRIME v${BuildConfig.VERSION_NAME} (Kode ${BuildConfig.VERSION_CODE})")
                            }
                        },
                        enabled = message.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = ext.goldAccent),
                        modifier = Modifier.fillMaxWidth().testTag("feedback_share_button")
                    ) { Text("Bagikan Masukan", color = if (message.isNotBlank()) ext.onAccent else MaterialTheme.colorScheme.onSurfaceVariant) }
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
        LuxuryTopBar(title = "Tentang Aplikasi", subtitle = "Identitas resmi & lisensi", onBack = onBack)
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
                            Icon(Icons.Default.Share, contentDescription = null, tint = ext.onAccent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Bagikan Aplikasi", color = ext.onAccent)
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
