package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.util.FormatUtils
import com.example.network.PrimeVpnService
import com.example.network.VpnConnectionState
import com.example.network.VpnLatencyTester
import com.example.network.VpnQueryStatus
import com.example.network.VpnServerCatalog
import com.example.network.VpnServerOption
import com.example.network.VpnStateHolder
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.LocalLembataColors
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun VpnScreen(
    isIndonesian: Boolean,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ext = LocalLembataColors.current

    val connState by VpnStateHolder.connectionState.collectAsStateWithLifecycle()
    val telemetry by VpnStateHolder.telemetry.collectAsStateWithLifecycle()
    val settings by VpnStateHolder.settings.collectAsStateWithLifecycle()
    val servers by VpnStateHolder.servers.collectAsStateWithLifecycle()
    val queryLogs by VpnStateHolder.queryLogs.collectAsStateWithLifecycle()

    var pendingServerId by remember { mutableStateOf<String?>(null) }
    var showAddCustomDialog by remember { mutableStateOf(false) }
    var showSplitDialog by remember { mutableStateOf(false) }
    var splitInitialExcluded by remember { mutableStateOf<Set<String>>(emptySet()) }
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Server, 1 = Proteksi, 2 = Log Live
    var logFilter by remember { mutableStateOf<VpnQueryStatus?>(null) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val logTimeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    BackHandler(onBack = onBack)

    LaunchedEffect(Unit) {
        VpnStateHolder.ensureLoaded(context)
        if (VpnStateHolder.telemetry.value.serverLatenciesMs.isEmpty()) {
            VpnStateHolder.setTestingLatency(true)
            val measured = VpnLatencyTester.benchmarkAll(VpnStateHolder.servers.value)
            VpnStateHolder.updateLatencies(measured)
        }
    }

    LaunchedEffect(connState) {
        while (connState == VpnConnectionState.CONNECTED) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val targetId = pendingServerId ?: telemetry.selectedServerId
        pendingServerId = null
        if (result.resultCode == Activity.RESULT_OK) {
            PrimeVpnService.connect(context, targetId)
        } else {
            onShowMessage(
                if (isIndonesian) "Izin VPN dibatalkan oleh pengguna."
                else "VPN permission was cancelled."
            )
        }
    }

    fun requestConnect(serverId: String) {
        val prepareIntent = runCatching { VpnService.prepare(context) }.getOrNull()
        if (prepareIntent != null) {
            pendingServerId = serverId
            vpnPermissionLauncher.launch(prepareIntent)
        } else {
            if (connState == VpnConnectionState.CONNECTED) {
                PrimeVpnService.switchServer(context, serverId)
            } else {
                PrimeVpnService.connect(context, serverId)
            }
        }
    }

    fun runLatencyBenchmark(autoPickFastest: Boolean) {
        if (telemetry.isTestingLatency) return
        scope.launch {
            VpnStateHolder.setTestingLatency(true)
            val currentList = servers
            val results = VpnLatencyTester.benchmarkAll(currentList)
            VpnStateHolder.updateLatencies(results)
            if (autoPickFastest) {
                val best = VpnServerCatalog.pickFastestServer(currentList, results)
                if (best != null) {
                    VpnStateHolder.selectServer(context, best.id)
                    if (connState == VpnConnectionState.CONNECTED) {
                        PrimeVpnService.switchServer(context, best.id)
                    }
                    val ms = results[best.id] ?: 0
                    onShowMessage(
                        if (isIndonesian) "Server tercepat dipilih: ${best.name} ($ms ms)"
                        else "Fastest server selected: ${best.name} ($ms ms)"
                    )
                } else {
                    onShowMessage(
                        if (isIndonesian) "Tidak ada server yang merespons. Periksa koneksi internet Anda."
                        else "No server responded. Check your internet connection."
                    )
                }
            }
        }
    }

    val selectedServer = remember(servers, telemetry.selectedServerId) {
        servers.firstOrNull { it.id == telemetry.selectedServerId } ?: servers.first()
    }
    val activeServer = remember(servers, telemetry.activeServerId, selectedServer) {
        servers.firstOrNull { it.id == telemetry.activeServerId } ?: selectedServer
    }

    val uptimeSeconds = if (connState == VpnConnectionState.CONNECTED && telemetry.connectedSinceMs > 0L) {
        ((nowMs - telemetry.connectedSinceMs) / 1000L).coerceAtLeast(0L)
    } else 0L

    val statusColor by animateColorAsState(
        targetValue = when (connState) {
            VpnConnectionState.CONNECTED -> EmeraldGreen
            VpnConnectionState.CONNECTING -> ElectricBlue
            VpnConnectionState.ERROR -> MaterialTheme.colorScheme.error
            VpnConnectionState.DISCONNECTED -> ext.goldAccent
        },
        animationSpec = tween(350),
        label = "vpn_status_color"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("vpn_back_button")) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = if (isIndonesian) "Kembali" else "Back",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isIndonesian) "VPN & DNS Cepat" else "VPN & Fast DNS",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isIndonesian) "DoH RFC 8484 • Failover & Split Tunneling"
                    else "DoH RFC 8484 • Failover & Split Tunneling",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = {
                    val intent = Intent(Settings.ACTION_VPN_SETTINGS).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    runCatching { context.startActivity(intent) }
                        .onFailure {
                            onShowMessage(
                                if (isIndonesian) "Pengaturan VPN sistem tidak tersedia di perangkat ini."
                                else "System VPN settings are unavailable on this device."
                            )
                        }
                },
                modifier = Modifier.testTag("vpn_system_settings_button")
            ) {
                Icon(
                    Icons.Default.Settings,
                    contentDescription = if (isIndonesian) "Pengaturan VPN Sistem" else "System VPN Settings",
                    tint = ext.goldAccent
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero Connection Card
            item {
                VpnHeroConnectionCard(
                    isIndonesian = isIndonesian,
                    connState = connState,
                    activeServer = activeServer,
                    statusColor = statusColor,
                    uptimeSeconds = uptimeSeconds,
                    networkLabel = telemetry.networkLabel,
                    averageLatencyMs = telemetry.averageLatencyMs,
                    statusMessage = telemetry.statusMessage,
                    onToggleConnect = {
                        when (connState) {
                            VpnConnectionState.CONNECTED,
                            VpnConnectionState.CONNECTING -> PrimeVpnService.disconnect(context)
                            VpnConnectionState.DISCONNECTED,
                            VpnConnectionState.ERROR -> requestConnect(selectedServer.id)
                        }
                    }
                )
            }

            // Live Telemetry Strip
            item {
                val shownLatency = telemetry.lastQueryLatencyMs
                    ?: telemetry.serverLatenciesMs[activeServer.id]
                val totalData = telemetry.bytesSent + telemetry.bytesReceived
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VpnStatCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.Speed,
                        label = if (isIndonesian) "Latensi" else "Latency",
                        value = if (shownLatency != null) "${shownLatency} ms" else "—",
                        accent = ElectricBlue
                    )
                    VpnStatCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.Shield,
                        label = if (isIndonesian) "Kueri" else "Queries",
                        value = telemetry.queriesForwarded.toString(),
                        accent = EmeraldGreen
                    )
                    VpnStatCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.Block,
                        label = if (isIndonesian) "Diblokir" else "Blocked",
                        value = telemetry.blockedQueries.toString(),
                        accent = Color(0xFFFF5C77)
                    )
                    VpnStatCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.Dns,
                        label = if (telemetry.queriesForwarded > 0L) "Cache" else (if (isIndonesian) "Data" else "Data"),
                        value = if (telemetry.queriesForwarded > 0L) "${telemetry.cacheHitRatePct}%" else FormatUtils.formatSize(totalData),
                        accent = NeonMagenta
                    )
                }
            }

            // Segmented Tabs: Server / Proteksi / Log Live
            item {
                val tabs = listOf(
                    0 to (if (isIndonesian) "Server (${servers.size})" else "Servers (${servers.size})"),
                    1 to (if (isIndonesian) "Proteksi" else "Protection"),
                    2 to (if (isIndonesian) "Log Live (${queryLogs.size})" else "Live Log (${queryLogs.size})")
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ext.borderSubtle, RoundedCornerShape(14.dp))
                        .padding(4.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        tabs.forEach { (idx, label) ->
                            val selected = activeTab == idx
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primary
                                        else Color.Transparent
                                    )
                                    .clickable { activeTab = idx }
                                    .testTag("vpn_tab_$idx"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 11.5.sp
                                    ),
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            when (activeTab) {
                0 -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { runLatencyBenchmark(autoPickFastest = true) },
                                enabled = !telemetry.isTestingLatency,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("vpn_pick_fastest_button")
                            ) {
                                if (telemetry.isTestingLatency) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isIndonesian) "Tercepat" else "Fastest",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp
                                )
                            }
                            OutlinedButton(
                                onClick = { runLatencyBenchmark(autoPickFastest = false) },
                                enabled = !telemetry.isTestingLatency,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("vpn_test_ping_button")
                            ) {
                                Icon(Icons.Default.Speed, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = if (isIndonesian) "Uji Ping" else "Test Ping",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontSize = 13.sp
                                )
                            }
                            OutlinedButton(
                                onClick = { showAddCustomDialog = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("vpn_add_custom_button")
                            ) {
                                Icon(
                                    Icons.Default.Add,
                                    contentDescription = if (isIndonesian) "Tambah server kustom" else "Add custom server",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    items(servers, key = { it.id }) { server ->
                        val isSelected = server.id == selectedServer.id
                        val isActive = connState == VpnConnectionState.CONNECTED && server.id == telemetry.activeServerId
                        val latencyMs = telemetry.serverLatenciesMs[server.id]
                        val hasLatencyKey = telemetry.serverLatenciesMs.containsKey(server.id)
                        VpnServerCard(
                            server = server,
                            isSelected = isSelected,
                            isActive = isActive,
                            isTesting = telemetry.isTestingLatency,
                            latencyMs = latencyMs,
                            hasLatencyKey = hasLatencyKey,
                            isIndonesian = isIndonesian,
                            onSelect = {
                                VpnStateHolder.selectServer(context, server.id)
                                if (connState == VpnConnectionState.CONNECTED && server.id != telemetry.activeServerId) {
                                    PrimeVpnService.switchServer(context, server.id)
                                }
                            },
                            onDeleteCustom = {
                                VpnStateHolder.deleteCustomServer(context, server.id)
                                onShowMessage(
                                    if (isIndonesian) "Server kustom dihapus." else "Custom server removed."
                                )
                            }
                        )
                    }
                }

                1 -> {
                    item {
                        VpnProtectionSummaryCard(
                            isIndonesian = isIndonesian,
                            settings = settings,
                            telemetry = telemetry,
                            onToggleAdBlock = { enabled ->
                                VpnStateHolder.updateSettings(context) { it.copy(adBlockEnabled = enabled) }
                            },
                            onToggleFailover = { enabled ->
                                VpnStateHolder.updateSettings(context) { it.copy(autoFailoverEnabled = enabled) }
                            },
                            onToggleCache = { enabled ->
                                VpnStateHolder.updateSettings(context) { it.copy(cacheEnabled = enabled) }
                                if (!enabled) PrimeVpnService.clearCache(context)
                            },
                            onClearCache = {
                                PrimeVpnService.clearCache(context)
                                onShowMessage(
                                    if (isIndonesian) "Cache DNS dibersihkan." else "DNS cache cleared."
                                )
                            },
                            onOpenSplitTunnel = {
                                splitInitialExcluded = settings.excludedPackages
                                showSplitDialog = true
                            },
                            onShowMessage = onShowMessage
                        )
                    }
                }

                else -> {
                    val filteredLogs = if (logFilter == null) queryLogs else queryLogs.filter { it.status == logFilter }
                    item {
                        VpnToggleCard(
                            icon = Icons.Default.History,
                            accent = ElectricBlue,
                            title = if (isIndonesian) "Catat Kueri Lokal (RAM)" else "Local Query Log (RAM)",
                            subtitle = if (isIndonesian) {
                                "Hanya disimpan sementara di memori & otomatis terhapus saat terputus"
                            } else {
                                "Stored temporarily in RAM only & automatically wiped on disconnect"
                            },
                            checked = settings.logQueriesEnabled,
                            testTag = "vpn_toggle_logs",
                            onCheckedChange = { enabled ->
                                VpnStateHolder.updateSettings(context) { it.copy(logQueriesEnabled = enabled) }
                            }
                        )
                    }
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val chips: List<Pair<VpnQueryStatus?, String>> = listOf(
                                null to (if (isIndonesian) "Semua (${queryLogs.size})" else "All (${queryLogs.size})"),
                                VpnQueryStatus.DOH to "DoH",
                                VpnQueryStatus.CACHE to "Cache",
                                VpnQueryStatus.BLOCKED to (if (isIndonesian) "Blokir" else "Blocked"),
                                VpnQueryStatus.FAILOVER to "Failover",
                                VpnQueryStatus.FAILED to (if (isIndonesian) "Gagal" else "Failed")
                            )
                            chips.forEach { (statusKey, chipLabel) ->
                                FilterChip(
                                    selected = logFilter == statusKey,
                                    onClick = { logFilter = statusKey },
                                    label = { Text(chipLabel, fontSize = 11.5.sp) },
                                    modifier = Modifier.testTag("vpn_log_filter_${statusKey?.name?.lowercase() ?: "all"}")
                                )
                            }
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isIndonesian) "Menampilkan ${filteredLogs.size} kueri (maks 50)" else "Showing ${filteredLogs.size} queries (max 50)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            OutlinedButton(
                                onClick = { VpnStateHolder.clearLogs() },
                                enabled = queryLogs.isNotEmpty(),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(48.dp).testTag("vpn_clear_logs_button")
                            ) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(if (isIndonesian) "Hapus" else "Clear", fontSize = 12.sp)
                            }
                        }
                    }
                    if (filteredLogs.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, ext.borderSubtle, RoundedCornerShape(16.dp))
                            ) {
                                Text(
                                    text = when {
                                        queryLogs.isNotEmpty() && logFilter != null -> {
                                            if (isIndonesian) "Tidak ada log untuk filter ini."
                                            else "No log entries match this filter."
                                        }
                                        connState == VpnConnectionState.CONNECTED -> {
                                            if (isIndonesian) "Menunggu lalu lintas kueri DNS..."
                                            else "Waiting for DNS query traffic..."
                                        }
                                        else -> {
                                            if (isIndonesian) "Aktifkan VPN & DNS Cepat untuk melihat log kueri terenkripsi secara langsung."
                                            else "Connect VPN & Fast DNS to inspect live encrypted DNS lookups."
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(18.dp)
                                )
                            }
                        }
                    } else {
                        items(filteredLogs, key = { it.id }) { entry ->
                            VpnQueryLogRow(
                                entry = entry,
                                isIndonesian = isIndonesian,
                                timeFormatter = logTimeFormatter
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showAddCustomDialog) {
        AddCustomDohServerDialog(
            isIndonesian = isIndonesian,
            onDismiss = { showAddCustomDialog = false },
            onSave = { name, primary, secondary, url ->
                val result = VpnStateHolder.addCustomServer(context, name, primary, secondary, url)
                result.onSuccess { created ->
                    showAddCustomDialog = false
                    onShowMessage(
                        if (isIndonesian) "Server '${created.name}' ditambahkan."
                        else "Server '${created.name}' added."
                    )
                    runLatencyBenchmark(autoPickFastest = false)
                }.onFailure { err ->
                    onShowMessage(err.localizedMessage ?: "Data server tidak valid.")
                }
            }
        )
    }

    if (showSplitDialog) {
        VpnSplitTunnelDialog(
            isIndonesian = isIndonesian,
            excludedPackages = settings.excludedPackages,
            onTogglePackage = { pkg -> VpnStateHolder.toggleExcludedPackage(context, pkg) },
            onClearAll = {
                VpnStateHolder.updateSettings(context) { it.copy(excludedPackages = emptySet()) }
            },
            onDismiss = {
                showSplitDialog = false
                val changed = settings.excludedPackages != splitInitialExcluded
                if (changed && connState == VpnConnectionState.CONNECTED) {
                    PrimeVpnService.reapplySettings(context)
                    onShowMessage(
                        if (isIndonesian) "Aturan Split Tunneling diterapkan."
                        else "Split Tunneling rules applied."
                    )
                }
            }
        )
    }
}

@Composable
private fun VpnHeroConnectionCard(
    isIndonesian: Boolean,
    connState: VpnConnectionState,
    activeServer: VpnServerOption,
    statusColor: Color,
    uptimeSeconds: Long,
    networkLabel: String,
    averageLatencyMs: Int?,
    statusMessage: String?,
    onToggleConnect: () -> Unit
) {
    val ext = LocalLembataColors.current
    val pulseTransition = rememberInfiniteTransition(label = "vpn_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "vpn_pulse_scale"
    )
    val isActive = connState == VpnConnectionState.CONNECTED || connState == VpnConnectionState.CONNECTING

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    colors = if (ext.isDark) {
                        listOf(Color(0xFF0E1B5C), Color(0xFF1A0F4E), Color(0xFF091447))
                    } else {
                        listOf(Color(0xFFEAF1FF), Color(0xFFF3ECFF), Color(0xFFE2EEFF))
                    }
                )
            )
            .border(
                width = 1.2.dp,
                brush = Brush.linearGradient(listOf(statusColor.copy(alpha = 0.8f), ElectricBlue.copy(alpha = 0.4f))),
                shape = RoundedCornerShape(26.dp)
            )
            .padding(vertical = 20.dp, horizontal = 18.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = statusColor.copy(alpha = 0.16f),
                modifier = Modifier.border(1.dp, statusColor.copy(alpha = 0.45f), RoundedCornerShape(99.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = when (connState) {
                            VpnConnectionState.CONNECTED -> {
                                val net = if (networkLabel != "—") " • $networkLabel" else ""
                                (if (isIndonesian) "TERLINDUNGI" else "PROTECTED") + net
                            }
                            VpnConnectionState.CONNECTING -> if (isIndonesian) "MENGHUBUNGKAN..." else "CONNECTING..."
                            VpnConnectionState.ERROR -> if (isIndonesian) "GAGAL TERHUBUNG" else "CONNECTION ERROR"
                            VpnConnectionState.DISCONNECTED -> if (isIndonesian) "TERPUTUS" else "DISCONNECTED"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        ),
                        color = statusColor
                    )
                }
            }

            Box(contentAlignment = Alignment.Center) {
                if (isActive) {
                    Box(
                        modifier = Modifier
                            .size(114.dp)
                            .scale(pulseScale)
                            .clip(CircleShape)
                            .background(statusColor.copy(alpha = 0.14f))
                    )
                }
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    statusColor.copy(alpha = 0.95f),
                                    if (connState == VpnConnectionState.CONNECTED) ElectricBlue else NeonPurple
                                )
                            )
                        )
                        .border(2.dp, Color.White.copy(alpha = 0.55f), CircleShape)
                        .clickable(onClick = onToggleConnect)
                        .testTag("vpn_connect_button"),
                    contentAlignment = Alignment.Center
                ) {
                    if (connState == VpnConnectionState.CONNECTING) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(36.dp),
                            color = Color.White,
                            strokeWidth = 3.5.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.PowerSettingsNew,
                            contentDescription = if (connState == VpnConnectionState.CONNECTED) {
                                if (isIndonesian) "Putuskan VPN" else "Disconnect VPN"
                            } else {
                                if (isIndonesian) "Hubungkan VPN" else "Connect VPN"
                            },
                            tint = Color.White,
                            modifier = Modifier.size(42.dp)
                        )
                    }
                }
            }

            Text(
                text = activeServer.name,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = when (connState) {
                    VpnConnectionState.CONNECTED -> {
                        val h = uptimeSeconds / 3600L
                        val m = (uptimeSeconds % 3600L) / 60L
                        val s = uptimeSeconds % 60L
                        val clock = if (h > 0L) "%02d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
                        val avg = if (averageLatencyMs != null) " • Avg ${averageLatencyMs}ms" else ""
                        "${activeServer.primaryIpv4} • TLS/DoH$avg • $clock"
                    }
                    else -> statusMessage ?: "${activeServer.regionLabel} • ${activeServer.primaryIpv4}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun VpnStatCard(
    modifier: Modifier,
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color
) {
    val ext = LocalLembataColors.current
    Surface(
        modifier = modifier
            .border(1.dp, ext.borderSubtle, RoundedCornerShape(14.dp)),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun VpnServerCard(
    server: VpnServerOption,
    isSelected: Boolean,
    isActive: Boolean,
    isTesting: Boolean,
    latencyMs: Int?,
    hasLatencyKey: Boolean,
    isIndonesian: Boolean,
    onSelect: () -> Unit,
    onDeleteCustom: () -> Unit
) {
    val ext = LocalLembataColors.current
    val borderColor = when {
        isActive -> EmeraldGreen
        isSelected -> MaterialTheme.colorScheme.primary
        else -> ext.borderSubtle
    }
    val pingColor = when {
        latencyMs == null -> MaterialTheme.colorScheme.onSurfaceVariant
        latencyMs < 70 -> EmeraldGreen
        latencyMs < 160 -> Color(0xFFFFB020)
        else -> MaterialTheme.colorScheme.error
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(if (isSelected || isActive) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onSelect)
            .testTag("vpn_server_${server.id}"),
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.linearGradient(
                            if (isActive) listOf(EmeraldGreen, ElectricBlue)
                            else listOf(ElectricBlue.copy(alpha = 0.85f), NeonPurple.copy(alpha = 0.85f))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when (server.id) {
                        "quad9" -> Icons.Default.Security
                        "adguard" -> Icons.Default.Shield
                        "mullvad" -> Icons.Default.VpnKey
                        else -> Icons.Default.Public
                    },
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = server.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = (if (isActive) EmeraldGreen else ElectricBlue).copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = if (isActive) (if (isIndonesian) "Aktif" else "Active") else server.badge,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (isActive) EmeraldGreen else ext.electricBlue,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            maxLines = 1
                        )
                    }
                }
                Text(
                    text = "${server.regionLabel} • ${server.primaryIpv4}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = server.description,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (isTesting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = pingColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = when {
                                latencyMs != null -> "$latencyMs ms"
                                hasLatencyKey -> "N/A"
                                else -> "—"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = pingColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (server.isCustom) {
                    IconButton(
                        onClick = onDeleteCustom,
                        modifier = Modifier.testTag("vpn_delete_custom_${server.id}")
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = if (isIndonesian) "Hapus server kustom" else "Delete custom server",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else if (isSelected) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = if (isIndonesian) "Terpilih" else "Selected",
                        tint = if (isActive) EmeraldGreen else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
