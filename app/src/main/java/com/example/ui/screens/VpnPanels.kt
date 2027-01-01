package com.example.ui.screens

import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.network.VpnAdBlockList
import com.example.network.VpnQueryLogEntry
import com.example.network.VpnQueryStatus
import com.example.network.VpnServerCatalog
import com.example.network.VpnSettings
import com.example.network.VpnTelemetry
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.LocalLembataColors
import com.example.ui.theme.NeonMagenta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class InstalledAppRow(
    val packageName: String,
    val label: String
)

@Composable
internal fun VpnToggleCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val ext = LocalLembataColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ext.borderSubtle, RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 16.sp
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}

@Composable
internal fun VpnProtectionSummaryCard(
    isIndonesian: Boolean,
    settings: VpnSettings,
    telemetry: VpnTelemetry,
    onToggleAdBlock: (Boolean) -> Unit,
    onToggleFailover: (Boolean) -> Unit,
    onToggleCache: (Boolean) -> Unit,
    onClearCache: () -> Unit,
    onOpenSplitTunnel: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val ext = LocalLembataColors.current

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        VpnToggleCard(
            icon = Icons.Default.Block,
            accent = Color(0xFFFF5C77),
            title = if (isIndonesian) "Pemblokir Iklan & Pelacak" else "Ad & Tracker Blocker",
            subtitle = if (isIndonesian) {
                "${VpnAdBlockList.BLOCKED_SUFFIXES.size} domain pelacak lokal • ${telemetry.blockedQueries} diblokir sesi ini"
            } else {
                "${VpnAdBlockList.BLOCKED_SUFFIXES.size} local tracker domains • ${telemetry.blockedQueries} blocked this session"
            },
            checked = settings.adBlockEnabled,
            testTag = "vpn_toggle_adblock",
            onCheckedChange = onToggleAdBlock
        )
        VpnToggleCard(
            icon = Icons.Default.SwapHoriz,
            accent = ElectricBlue,
            title = if (isIndonesian) "Auto-Failover Cadangan" else "Backup Auto-Failover",
            subtitle = if (isIndonesian) {
                "Otomatis alihkan kueri ke Cloudflare/Google jika server gagal (${telemetry.failoverQueries} kali)"
            } else {
                "Automatically retry via Cloudflare/Google on resolver error (${telemetry.failoverQueries} times)"
            },
            checked = settings.autoFailoverEnabled,
            testTag = "vpn_toggle_failover",
            onCheckedChange = onToggleFailover
        )
        VpnToggleCard(
            icon = Icons.Default.Cached,
            accent = EmeraldGreen,
            title = if (isIndonesian) "Cache DNS Cepat (TTL)" else "Fast TTL DNS Cache",
            subtitle = if (isIndonesian) {
                "Jawab domain berulang dalam <1 ms • ${telemetry.cachedEntriesCount} entri (${telemetry.cacheHitRatePct}% hit)"
            } else {
                "Answer repeated lookups in <1 ms • ${telemetry.cachedEntriesCount} entries (${telemetry.cacheHitRatePct}% hit)"
            },
            checked = settings.cacheEnabled,
            testTag = "vpn_toggle_cache",
            onCheckedChange = onToggleCache
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onClearCache,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("vpn_clear_cache_button")
            ) {
                Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isIndonesian) "Bersihkan Cache" else "Clear Cache",
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = onOpenSplitTunnel,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("vpn_split_tunnel_button")
            ) {
                Icon(Icons.Default.Apps, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isIndonesian) {
                        "Split (${settings.excludedPackages.size})"
                    } else {
                        "Split (${settings.excludedPackages.size})"
                    },
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Honest Transparency & System VPN Card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ext.borderSubtle, RoundedCornerShape(18.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = null,
                        tint = ext.electricBlue,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isIndonesian) "Transparansi Kecepatan & Privasi" else "Speed & Privacy Note",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = if (isIndonesian) {
                        "Terowongan ini menggunakan Android VpnService asli untuk mengenkripsi DNS (DoH RFC 8484) dengan fallback GET otomatis, failover cadangan, dan refresh soket otomatis saat berpindah Wi-Fi/Seluler. Video, YouTube, dan unduhan tetap berjalan pada kecepatan penuh jaringan asli. Untuk mengganti IP publik atau lokasi negara, gunakan VPN eksternal di Pengaturan VPN Sistem."
                    } else {
                        "This tunnel uses real Android VpnService to encrypt DNS (DoH RFC 8484) with automatic GET fallback, backup failover, and instant socket refresh across Wi-Fi/Cellular switches. Video streaming, YouTube, and downloads stay at full native speed. To mask your public IP or change country, use an external provider in System VPN Settings."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp
                )
                OutlinedButton(
                    onClick = {
                        val intent = Intent(Settings.ACTION_VPN_SETTINGS).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        runCatching { context.startActivity(intent) }
                            .onFailure {
                                onShowMessage(
                                    if (isIndonesian) "Pengaturan VPN sistem tidak tersedia."
                                    else "System VPN settings unavailable."
                                )
                            }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("vpn_open_system_card_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isIndonesian) "Buka Pengaturan VPN Sistem Android"
                        else "Open Android System VPN Settings",
                        fontSize = 12.5.sp
                    )
                }
            }
        }
    }
}

@Composable
internal fun VpnQueryLogRow(
    entry: VpnQueryLogEntry,
    isIndonesian: Boolean,
    timeFormatter: SimpleDateFormat
) {
    val ext = LocalLembataColors.current
    val (badgeLabel, badgeColor) = when (entry.status) {
        VpnQueryStatus.DOH -> "DoH" to ElectricBlue
        VpnQueryStatus.CACHE -> "Cache" to EmeraldGreen
        VpnQueryStatus.BLOCKED -> (if (isIndonesian) "Blokir" else "Blocked") to Color(0xFFFF5C77)
        VpnQueryStatus.FAILOVER -> "Failover" to NeonMagenta
        VpnQueryStatus.FAILED -> (if (isIndonesian) "Gagal" else "Failed") to MaterialTheme.colorScheme.error
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ext.borderSubtle, RoundedCornerShape(12.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = badgeColor.copy(alpha = 0.16f)
            ) {
                Text(
                    text = entry.qType,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.5.sp),
                    color = badgeColor,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.domain,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${timeFormatter.format(Date(entry.timestampMs))} • ${entry.serverName}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = badgeLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                    color = badgeColor
                )
                Text(
                    text = if (entry.status == VpnQueryStatus.FAILED) "—" else "${entry.latencyMs} ms",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun VpnSplitTunnelDialog(
    isIndonesian: Boolean,
    excludedPackages: Set<String>,
    onTogglePackage: (String) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var installedApps by remember { mutableStateOf<List<InstalledAppRow>>(emptyList()) }
    var isLoadingApps by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val pm = context.packageManager
                val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                val resolved = pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
                resolved
                    .mapNotNull { info ->
                        val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                        if (pkg == context.packageName) return@mapNotNull null
                        val label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg)
                        InstalledAppRow(pkg, label)
                    }
                    .distinctBy { it.packageName }
                    .sortedBy { it.label.lowercase() }
            }.getOrDefault(emptyList())
        }
        installedApps = loaded
        isLoadingApps = false
    }

    val filtered = remember(installedApps, search) {
        if (search.isBlank()) installedApps
        else installedApps.filter {
            it.label.contains(search, ignoreCase = true) ||
                it.packageName.contains(search, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isIndonesian) "Split Tunneling (Kecualikan Aplikasi)" else "Split Tunneling (Exclude Apps)",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isIndonesian) {
                        "Aplikasi yang dicentang akan melewati terowongan VPN/DoH secara langsung."
                    } else {
                        "Checked apps bypass the VPN/DoH tunnel directly."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text(if (isIndonesian) "Cari aplikasi..." else "Search apps...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("vpn_split_search_input")
                )
                when {
                    isLoadingApps -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = if (isIndonesian) "Memuat daftar aplikasi..." else "Loading apps...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    filtered.isEmpty() -> {
                        Text(
                            text = if (isIndonesian) "Tidak ada aplikasi ditemukan." else "No apps found.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(filtered, key = { it.packageName }) { app ->
                                val isExcluded = app.packageName in excludedPackages
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onTogglePackage(app.packageName) }
                                        .padding(horizontal = 6.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isExcluded) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                        contentDescription = if (isExcluded) {
                                            if (isIndonesian) "Dikecualikan" else "Excluded"
                                        } else {
                                            if (isIndonesian) "Dilindungi" else "Protected"
                                        },
                                        tint = if (isExcluded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = app.label,
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = app.packageName,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = if (excludedPackages.isNotEmpty()) {
            {
                TextButton(
                    onClick = onClearAll,
                    modifier = Modifier.testTag("vpn_split_clear_all_button")
                ) {
                    Text(if (isIndonesian) "Reset (${excludedPackages.size})" else "Reset (${excludedPackages.size})")
                }
            }
        } else null,
        confirmButton = {
            Button(onClick = onDismiss, modifier = Modifier.testTag("vpn_split_done_button")) {
                Text(if (isIndonesian) "Selesai" else "Done")
            }
        }
    )
}

@Composable
internal fun AddCustomDohServerDialog(
    isIndonesian: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var primaryIp by remember { mutableStateOf("") }
    var secondaryIp by remember { mutableStateOf("") }
    var dohUrl by remember { mutableStateOf("https://") }
    var inlineError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isIndonesian) "Tambah Server DoH Kustom" else "Add Custom DoH Server",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        inlineError = null
                    },
                    label = { Text(if (isIndonesian) "Nama Server" else "Server Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("vpn_custom_name_input")
                )
                OutlinedTextField(
                    value = primaryIp,
                    onValueChange = {
                        primaryIp = it
                        inlineError = null
                    },
                    label = { Text(if (isIndonesian) "IPv4 Utama (contoh: 1.1.1.2)" else "Primary IPv4 (e.g. 1.1.1.2)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("vpn_custom_ip1_input")
                )
                OutlinedTextField(
                    value = secondaryIp,
                    onValueChange = {
                        secondaryIp = it
                        inlineError = null
                    },
                    label = { Text(if (isIndonesian) "IPv4 Sekunder (opsional)" else "Secondary IPv4 (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("vpn_custom_ip2_input")
                )
                OutlinedTextField(
                    value = dohUrl,
                    onValueChange = {
                        dohUrl = it
                        inlineError = null
                    },
                    label = { Text("URL DoH (https://...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("vpn_custom_url_input")
                )
                inlineError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("vpn_custom_error_text")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim()
                    val cleanIp1 = primaryIp.trim()
                    val cleanIp2 = secondaryIp.trim().ifBlank { cleanIp1 }
                    val cleanUrl = dohUrl.trim()
                    inlineError = when {
                        cleanName.isBlank() -> if (isIndonesian) "Nama server wajib diisi." else "Server name is required."
                        !VpnServerCatalog.isValidIpv4(cleanIp1) -> if (isIndonesian) "Format IPv4 utama tidak valid." else "Invalid primary IPv4 address."
                        !VpnServerCatalog.isValidIpv4(cleanIp2) -> if (isIndonesian) "Format IPv4 sekunder tidak valid." else "Invalid secondary IPv4 address."
                        !VpnServerCatalog.isValidDohUrl(cleanUrl) -> if (isIndonesian) "URL DoH harus diawali https:// dan valid." else "DoH URL must be a valid https:// address."
                        else -> null
                    }
                    if (inlineError == null) {
                        onSave(cleanName, cleanIp1, cleanIp2, cleanUrl)
                    }
                },
                modifier = Modifier.testTag("vpn_custom_save_button")
            ) {
                Text(if (isIndonesian) "Simpan" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isIndonesian) "Batal" else "Cancel")
            }
        }
    )
}
