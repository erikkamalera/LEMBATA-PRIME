package com.example.network

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

enum class VpnConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    ERROR
}

enum class VpnQueryStatus {
    DOH,
    CACHE,
    BLOCKED,
    FAILOVER,
    FAILED
}

data class VpnQueryLogEntry(
    val id: Long,
    val timestampMs: Long,
    val domain: String,
    val qType: String,
    val status: VpnQueryStatus,
    val latencyMs: Int,
    val serverName: String
)

data class VpnSettings(
    val adBlockEnabled: Boolean = true,
    val autoFailoverEnabled: Boolean = true,
    val cacheEnabled: Boolean = true,
    val logQueriesEnabled: Boolean = true,
    val excludedPackages: Set<String> = emptySet()
)

data class VpnServerOption(
    val id: String,
    val name: String,
    val regionLabel: String,
    val badge: String,
    val description: String,
    val primaryIpv4: String,
    val secondaryIpv4: String,
    val dohUrl: String,
    val isCustom: Boolean = false
)

data class VpnTelemetry(
    val selectedServerId: String = VpnServerCatalog.DEFAULT_SERVERS.first().id,
    val activeServerId: String? = null,
    val connectedSinceMs: Long = 0L,
    val queriesForwarded: Long = 0L,
    val cacheHits: Long = 0L,
    val blockedQueries: Long = 0L,
    val failoverQueries: Long = 0L,
    val failedQueries: Long = 0L,
    val bytesSent: Long = 0L,
    val bytesReceived: Long = 0L,
    val lastQueryLatencyMs: Int? = null,
    val latencySumMs: Long = 0L,
    val latencySamples: Long = 0L,
    val cachedEntriesCount: Int = 0,
    val networkLabel: String = "—",
    val serverLatenciesMs: Map<String, Int?> = emptyMap(),
    val isTestingLatency: Boolean = false,
    val statusMessage: String? = null
) {
    val averageLatencyMs: Int?
        get() = if (latencySamples > 0L) (latencySumMs / latencySamples).toInt().coerceAtLeast(1) else null

    val cacheHitRatePct: Int
        get() = if (queriesForwarded > 0L) ((cacheHits * 100L) / queriesForwarded).toInt().coerceIn(0, 100) else 0

    val totalQueries: Long
        get() = queriesForwarded + failedQueries
}

object VpnAdBlockList {
    /**
     * Curated lightweight suffix list for pure ad/telemetry/tracker domains.
     * Deliberately avoids login, CDN, video playback, or core social API domains.
     */
    val BLOCKED_SUFFIXES: Set<String> = setOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google.com",
        "adservice.google.co.id",
        "pagead2.googlesyndication.com",
        "google-analytics.com",
        "ssl.google-analytics.com",
        "analytics.google.com",
        "scorecardresearch.com",
        "taboola.com",
        "outbrain.com",
        "criteo.com",
        "criteo.net",
        "appsflyer.com",
        "adjust.com",
        "mopub.com",
        "unityads.unity3d.com",
        "applovin.com",
        "vungle.com",
        "popads.net",
        "popcash.net",
        "exoclick.com",
        "propellerads.com",
        "adcolony.com",
        "chartboost.com",
        "ironsrc.com",
        "adnxs.com",
        "rubiconproject.com",
        "pubmatic.com",
        "smartadserver.com",
        "amazon-adsystem.com",
        "advertising.com",
        "adform.net",
        "media.net",
        "yieldmo.com",
        "moatads.com",
        "quantserve.com",
        "zedo.com",
        "serving-sys.com",
        "crashlyticsreports-pa.googleapis.com",
        "app-measurement.com",
        "telemetry.microsoft.com",
        "vortex.data.microsoft.com",
        "events.data.microsoft.com",
        "admob.com",
        "googleads.g.doubleclick.net",
        "stats.g.doubleclick.net",
        "tpc.googlesyndication.com",
        "an.facebook.com",
        "tr.snapchat.com",
        "ads.tiktok.com",
        "analytics.tiktok.com",
        "log-va.tiktokv.com",
        "tracking.miui.com",
        "data.mistat.xiaomi.com"
    )

    fun isBlockedDomain(rawDomain: String): Boolean {
        val domain = rawDomain.trim().trimEnd('.').lowercase()
        if (domain.isBlank() || !domain.contains('.')) return false
        var candidate = domain
        while (candidate.isNotEmpty()) {
            if (candidate in BLOCKED_SUFFIXES) return true
            val dot = candidate.indexOf('.')
            if (dot < 0 || dot >= candidate.lastIndex) break
            candidate = candidate.substring(dot + 1)
        }
        return false
    }
}

object VpnServerCatalog {
    val DEFAULT_SERVERS: List<VpnServerOption> = listOf(
        VpnServerOption(
            id = "cloudflare",
            name = "Cloudflare Warp DNS",
            regionLabel = "Global Anycast",
            badge = "Tercepat",
            description = "Resolusi DoH ultra-cepat & bebas pencatatan kueri",
            primaryIpv4 = "1.1.1.1",
            secondaryIpv4 = "1.0.0.1",
            dohUrl = "https://cloudflare-dns.com/dns-query"
        ),
        VpnServerOption(
            id = "google",
            name = "Google Public DNS",
            regionLabel = "Global Anycast",
            badge = "Stabil",
            description = "Rute global berkecepatan tinggi, optimal untuk streaming",
            primaryIpv4 = "8.8.8.8",
            secondaryIpv4 = "8.8.4.4",
            dohUrl = "https://dns.google/dns-query"
        ),
        VpnServerOption(
            id = "quad9",
            name = "Quad9 Security Shield",
            regionLabel = "Global • Swiss",
            badge = "Anti-Malware",
            description = "Blokir domain berbahaya, phishing & ancaman siber",
            primaryIpv4 = "9.9.9.9",
            secondaryIpv4 = "149.112.112.112",
            dohUrl = "https://dns.quad9.net/dns-query"
        ),
        VpnServerOption(
            id = "adguard",
            name = "AdGuard DNS Filter",
            regionLabel = "Global Anycast",
            badge = "Anti-Iklan",
            description = "Saring pelacak & iklan pada tingkat DNS terenkripsi",
            primaryIpv4 = "94.140.14.14",
            secondaryIpv4 = "94.140.15.15",
            dohUrl = "https://dns.adguard-dns.com/dns-query"
        ),
        VpnServerOption(
            id = "opendns",
            name = "Cisco OpenDNS",
            regionLabel = "Global Anycast",
            badge = "Enterprise",
            description = "Jaringan global berkeandalan tinggi dengan proteksi dasar",
            primaryIpv4 = "208.67.222.222",
            secondaryIpv4 = "208.67.220.220",
            dohUrl = "https://doh.opendns.com/dns-query"
        ),
        VpnServerOption(
            id = "mullvad",
            name = "Mullvad Privacy DNS",
            regionLabel = "Eropa • Swedia",
            badge = "Privasi Ketat",
            description = "Enkripsi DoH berfokus privasi tanpa log pengguna",
            primaryIpv4 = "194.242.2.2",
            secondaryIpv4 = "194.242.2.3",
            dohUrl = "https://dns.mullvad.net/dns-query"
        )
    )

    private val IPV4_REGEX = Regex(
        "^((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$"
    )

    fun isValidIpv4(value: String): Boolean = IPV4_REGEX.matches(value.trim())

    fun isValidDohUrl(value: String): Boolean {
        val trimmed = value.trim()
        if (!trimmed.startsWith("https://", ignoreCase = false) || trimmed.contains(" ")) return false
        return runCatching {
            val uri = URI(trimmed)
            val host = uri.host ?: return@runCatching false
            host.isNotBlank() && host.contains('.') && !host.startsWith('.') && !host.endsWith('.')
        }.getOrDefault(false)
    }

    fun pickFastestServer(
        servers: List<VpnServerOption>,
        latenciesMs: Map<String, Int?>
    ): VpnServerOption? {
        return servers
            .mapNotNull { server ->
                val ms = latenciesMs[server.id] ?: return@mapNotNull null
                if (ms > 0) server to ms else null
            }
            .minByOrNull { it.second }
            ?.first
    }

    fun pickBackupServer(primary: VpnServerOption): VpnServerOption {
        return if (primary.id == "cloudflare") {
            DEFAULT_SERVERS.first { it.id == "google" }
        } else {
            DEFAULT_SERVERS.first { it.id == "cloudflare" }
        }
    }
}

object VpnStateHolder {
    private const val PREFS_NAME = "lembata_vpn_prefs"
    private const val KEY_SELECTED_SERVER = "selected_server_id"
    private const val KEY_CUSTOM_SERVERS = "custom_servers_json"
    private const val KEY_ADBLOCK = "setting_adblock"
    private const val KEY_FAILOVER = "setting_failover"
    private const val KEY_CACHE = "setting_cache"
    private const val KEY_LOG_QUERIES = "setting_log_queries"
    private const val KEY_EXCLUDED_PACKAGES = "setting_excluded_packages"
    private const val MAX_QUERY_LOGS = 50

    private val _connectionState = MutableStateFlow(VpnConnectionState.DISCONNECTED)
    val connectionState: StateFlow<VpnConnectionState> = _connectionState.asStateFlow()

    private val _telemetry = MutableStateFlow(VpnTelemetry())
    val telemetry: StateFlow<VpnTelemetry> = _telemetry.asStateFlow()

    private val _settings = MutableStateFlow(VpnSettings())
    val settings: StateFlow<VpnSettings> = _settings.asStateFlow()

    private val _servers = MutableStateFlow(VpnServerCatalog.DEFAULT_SERVERS)
    val servers: StateFlow<List<VpnServerOption>> = _servers.asStateFlow()

    private val _queryLogs = MutableStateFlow<List<VpnQueryLogEntry>>(emptyList())
    val queryLogs: StateFlow<List<VpnQueryLogEntry>> = _queryLogs.asStateFlow()

    private val logIdCounter = AtomicLong(0L)
    private val loaded = AtomicBoolean(false)

    fun ensureLoaded(context: Context) {
        if (!loaded.compareAndSet(false, true)) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val custom = loadCustomServers(prefs.getString(KEY_CUSTOM_SERVERS, null))
        val combined = VpnServerCatalog.DEFAULT_SERVERS + custom
        _servers.value = combined
        val savedId = prefs.getString(KEY_SELECTED_SERVER, null)
        val validId = combined.firstOrNull { it.id == savedId }?.id ?: combined.first().id
        val excluded = prefs.getStringSet(KEY_EXCLUDED_PACKAGES, emptySet())?.toSet() ?: emptySet()
        _settings.value = VpnSettings(
            adBlockEnabled = prefs.getBoolean(KEY_ADBLOCK, true),
            autoFailoverEnabled = prefs.getBoolean(KEY_FAILOVER, true),
            cacheEnabled = prefs.getBoolean(KEY_CACHE, true),
            logQueriesEnabled = prefs.getBoolean(KEY_LOG_QUERIES, true),
            excludedPackages = excluded
        )
        _telemetry.update { it.copy(selectedServerId = validId) }
    }

    fun getSelectedServer(context: Context? = null): VpnServerOption {
        if (context != null) ensureLoaded(context)
        val list = _servers.value
        val selId = _telemetry.value.selectedServerId
        return list.firstOrNull { it.id == selId } ?: list.first()
    }

    fun selectServer(context: Context, serverId: String) {
        ensureLoaded(context)
        if (_servers.value.none { it.id == serverId }) return
        _telemetry.update { it.copy(selectedServerId = serverId, statusMessage = null) }
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SELECTED_SERVER, serverId)
            .apply()
    }

    fun updateSettings(context: Context, transform: (VpnSettings) -> VpnSettings) {
        ensureLoaded(context)
        val next = transform(_settings.value)
        _settings.value = next
        if (!next.logQueriesEnabled) {
            _queryLogs.value = emptyList()
        }
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ADBLOCK, next.adBlockEnabled)
            .putBoolean(KEY_FAILOVER, next.autoFailoverEnabled)
            .putBoolean(KEY_CACHE, next.cacheEnabled)
            .putBoolean(KEY_LOG_QUERIES, next.logQueriesEnabled)
            .putStringSet(KEY_EXCLUDED_PACKAGES, next.excludedPackages)
            .apply()
    }

    fun toggleExcludedPackage(context: Context, pkgName: String) {
        updateSettings(context) { cur ->
            val updated = if (pkgName in cur.excludedPackages) {
                cur.excludedPackages - pkgName
            } else {
                cur.excludedPackages + pkgName
            }
            cur.copy(excludedPackages = updated)
        }
    }

    fun addCustomServer(
        context: Context,
        name: String,
        primaryIpv4: String,
        secondaryIpv4: String,
        dohUrl: String
    ): Result<VpnServerOption> {
        ensureLoaded(context)
        val cleanName = name.trim()
        val cleanPrimary = primaryIpv4.trim()
        val cleanSecondary = secondaryIpv4.trim().ifBlank { cleanPrimary }
        val cleanUrl = dohUrl.trim()
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Nama server tidak boleh kosong."))
        }
        if (!VpnServerCatalog.isValidIpv4(cleanPrimary)) {
            return Result.failure(IllegalArgumentException("IPv4 utama tidak valid (contoh: 1.1.1.2)."))
        }
        if (!VpnServerCatalog.isValidIpv4(cleanSecondary)) {
            return Result.failure(IllegalArgumentException("IPv4 sekunder tidak valid."))
        }
        if (!VpnServerCatalog.isValidDohUrl(cleanUrl)) {
            return Result.failure(IllegalArgumentException("URL DoH harus diawali https:// dan valid."))
        }
        val option = VpnServerOption(
            id = "custom_${System.currentTimeMillis()}",
            name = cleanName.take(36),
            regionLabel = "Custom DoH",
            badge = "Kustom",
            description = cleanUrl,
            primaryIpv4 = cleanPrimary,
            secondaryIpv4 = cleanSecondary,
            dohUrl = cleanUrl,
            isCustom = true
        )
        val updated = _servers.value + option
        _servers.value = updated
        persistCustomServers(context, updated.filter { it.isCustom })
        selectServer(context, option.id)
        return Result.success(option)
    }

    fun deleteCustomServer(context: Context, serverId: String) {
        ensureLoaded(context)
        val updated = _servers.value.filterNot { it.isCustom && it.id == serverId }
        _servers.value = updated
        persistCustomServers(context, updated.filter { it.isCustom })
        if (_telemetry.value.selectedServerId == serverId) {
            selectServer(context, VpnServerCatalog.DEFAULT_SERVERS.first().id)
        }
        _telemetry.update { it.copy(serverLatenciesMs = it.serverLatenciesMs - serverId) }
    }

    fun setState(state: VpnConnectionState, activeServerId: String? = null, message: String? = null) {
        _connectionState.value = state
        _telemetry.update { cur ->
            when (state) {
                VpnConnectionState.DISCONNECTED -> cur.copy(
                    activeServerId = null,
                    connectedSinceMs = 0L,
                    lastQueryLatencyMs = null,
                    cachedEntriesCount = 0,
                    networkLabel = "—",
                    statusMessage = message
                )
                VpnConnectionState.CONNECTING -> cur.copy(
                    activeServerId = activeServerId ?: cur.selectedServerId,
                    statusMessage = message
                )
                VpnConnectionState.CONNECTED -> cur.copy(
                    activeServerId = activeServerId ?: cur.selectedServerId,
                    connectedSinceMs = if (cur.connectedSinceMs > 0L) cur.connectedSinceMs else System.currentTimeMillis(),
                    statusMessage = message
                )
                VpnConnectionState.ERROR -> cur.copy(
                    activeServerId = null,
                    connectedSinceMs = 0L,
                    cachedEntriesCount = 0,
                    networkLabel = "—",
                    statusMessage = message
                )
            }
        }
        if (state == VpnConnectionState.DISCONNECTED) {
            _queryLogs.value = emptyList()
        }
    }

    fun resetCounters(activeServerId: String) {
        _telemetry.update {
            it.copy(
                activeServerId = activeServerId,
                connectedSinceMs = System.currentTimeMillis(),
                queriesForwarded = 0L,
                cacheHits = 0L,
                blockedQueries = 0L,
                failoverQueries = 0L,
                failedQueries = 0L,
                bytesSent = 0L,
                bytesReceived = 0L,
                lastQueryLatencyMs = null,
                latencySumMs = 0L,
                latencySamples = 0L,
                cachedEntriesCount = 0
            )
        }
        _queryLogs.value = emptyList()
    }

    fun recordQuery(
        bytesOut: Int,
        bytesIn: Int,
        latencyMs: Int,
        status: VpnQueryStatus,
        domain: String,
        qType: String,
        serverName: String,
        cacheSize: Int
    ) {
        val safeLatency = latencyMs.coerceAtLeast(0)
        _telemetry.update {
            val isNetworkLookup = status == VpnQueryStatus.DOH || status == VpnQueryStatus.FAILOVER
            it.copy(
                queriesForwarded = it.queriesForwarded + 1L,
                cacheHits = if (status == VpnQueryStatus.CACHE) it.cacheHits + 1L else it.cacheHits,
                blockedQueries = if (status == VpnQueryStatus.BLOCKED) it.blockedQueries + 1L else it.blockedQueries,
                failoverQueries = if (status == VpnQueryStatus.FAILOVER) it.failoverQueries + 1L else it.failoverQueries,
                bytesSent = it.bytesSent + bytesOut.coerceAtLeast(0),
                bytesReceived = it.bytesReceived + bytesIn.coerceAtLeast(0),
                lastQueryLatencyMs = if (safeLatency > 0) safeLatency else it.lastQueryLatencyMs,
                latencySumMs = if (isNetworkLookup && safeLatency > 0) it.latencySumMs + safeLatency else it.latencySumMs,
                latencySamples = if (isNetworkLookup && safeLatency > 0) it.latencySamples + 1L else it.latencySamples,
                cachedEntriesCount = cacheSize
            )
        }
        appendLog(domain, qType, status, safeLatency, serverName)
    }

    fun recordFailure(bytesOut: Int, domain: String, qType: String, serverName: String) {
        _telemetry.update {
            it.copy(
                failedQueries = it.failedQueries + 1L,
                bytesSent = it.bytesSent + bytesOut.coerceAtLeast(0)
            )
        }
        appendLog(domain, qType, VpnQueryStatus.FAILED, 0, serverName)
    }

    fun setCachedEntriesCount(count: Int) {
        _telemetry.update { it.copy(cachedEntriesCount = count.coerceAtLeast(0)) }
    }

    fun setNetworkLabel(label: String) {
        _telemetry.update { it.copy(networkLabel = label) }
    }

    fun clearLogs() {
        _queryLogs.value = emptyList()
    }

    private fun appendLog(
        domain: String,
        qType: String,
        status: VpnQueryStatus,
        latencyMs: Int,
        serverName: String
    ) {
        if (!_settings.value.logQueriesEnabled) return
        val entry = VpnQueryLogEntry(
            id = logIdCounter.incrementAndGet(),
            timestampMs = System.currentTimeMillis(),
            domain = domain.ifBlank { "unknown" },
            qType = qType,
            status = status,
            latencyMs = latencyMs,
            serverName = serverName
        )
        _queryLogs.update { cur ->
            val combined = ArrayList<VpnQueryLogEntry>(minOf(cur.size + 1, MAX_QUERY_LOGS))
            combined.add(entry)
            val copyCount = minOf(cur.size, MAX_QUERY_LOGS - 1)
            for (i in 0 until copyCount) combined.add(cur[i])
            combined
        }
    }

    fun setTestingLatency(testing: Boolean) {
        _telemetry.update { it.copy(isTestingLatency = testing) }
    }

    fun updateLatencies(results: Map<String, Int?>) {
        _telemetry.update { it.copy(serverLatenciesMs = results, isTestingLatency = false) }
    }

    private fun loadCustomServers(raw: String?): List<VpnServerOption> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val p = o.optString("primaryIpv4")
                    val u = o.optString("dohUrl")
                    if (!VpnServerCatalog.isValidIpv4(p) || !VpnServerCatalog.isValidDohUrl(u)) continue
                    add(
                        VpnServerOption(
                            id = o.optString("id", "custom_$i"),
                            name = o.optString("name", "Custom DoH"),
                            regionLabel = "Custom DoH",
                            badge = "Kustom",
                            description = u,
                            primaryIpv4 = p,
                            secondaryIpv4 = o.optString("secondaryIpv4").ifBlank { p },
                            dohUrl = u,
                            isCustom = true
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun persistCustomServers(context: Context, customs: List<VpnServerOption>) {
        val arr = JSONArray()
        customs.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("name", s.name)
                    put("primaryIpv4", s.primaryIpv4)
                    put("secondaryIpv4", s.secondaryIpv4)
                    put("dohUrl", s.dohUrl)
                }
            )
        }
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CUSTOM_SERVERS, arr.toString())
            .apply()
    }
}

object VpnLatencyTester {
    suspend fun measureTcpLatencyMs(ipv4: String, port: Int = 443, timeoutMs: Int = 1800): Int? =
        withContext(Dispatchers.IO) {
            // 2-sample fast measurement taking the lower stable RTT to avoid cold-start spikes.
            var best: Int? = null
            repeat(2) {
                val sample = runCatching {
                    val startNs = System.nanoTime()
                    Socket().use { socket ->
                        socket.connect(InetSocketAddress(InetAddress.getByName(ipv4), port), timeoutMs)
                    }
                    ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
                }.getOrNull()
                val curBest = best
                if (sample != null && (curBest == null || sample < curBest)) {
                    best = sample
                }
            }
            best
        }

    suspend fun benchmarkAll(servers: List<VpnServerOption>): Map<String, Int?> = coroutineScope {
        servers.map { server ->
            async(Dispatchers.IO) {
                val ms = measureTcpLatencyMs(server.primaryIpv4, 443, 1600)
                    ?: measureTcpLatencyMs(server.secondaryIpv4, 443, 1400)
                server.id to ms
            }
        }.awaitAll().toMap()
    }
}
