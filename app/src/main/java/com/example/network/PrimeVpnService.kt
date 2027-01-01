package com.example.network

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Base64
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.InetAddress
import java.net.Socket
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import javax.net.SocketFactory

/**
 * Real Android VpnService implementing a high-speed encrypted DNS-over-HTTPS (RFC 8484) tunnel with:
 * - Protected OkHttp TLS connection pooling (zero routing loop)
 * - Automatic POST -> GET DoH fallback & backup server failover
 * - Per-app split tunneling (addDisallowedApplication)
 * - Optional local RFC 1035 NXDOMAIN ad/tracker blocker
 * - TTL-aware in-memory LRU cache & instant Wi-Fi/Cellular socket refresh
 */
class PrimeVpnService : VpnService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeLock = Any()
    private val dnsCache = LinkedHashMap<String, CachedDnsEntry>(512, 0.75f, true)
    private val cacheLock = Any()
    private val concurrencyLimit = Semaphore(20)
    private val tunnelGeneration = AtomicLong(0L)

    @Volatile
    private var tunInterface: ParcelFileDescriptor? = null

    @Volatile
    private var activeServer: VpnServerOption? = null

    @Volatile
    private var primaryClient: OkHttpClient? = null

    @Volatile
    private var backupClient: OkHttpClient? = null

    @Volatile
    private var backupServer: VpnServerOption? = null

    private var readerJob: Job? = null
    private var networkCallbackRegistered = false

    private data class CachedDnsEntry(
        val responseBytes: ByteArray,
        val expiresAtMs: Long
    )

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            primaryClient?.connectionPool?.evictAll()
            backupClient?.connectionPool?.evictAll()
            refreshNetworkLabel()
        }

        override fun onLost(network: Network) {
            refreshNetworkLabel()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            val label = when {
                networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Seluler"
                networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                else -> "Online"
            }
            VpnStateHolder.setNetworkLabel(label)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        VpnStateHolder.ensureLoaded(this)
        return when (intent?.action) {
            ACTION_DISCONNECT -> {
                stopTunnel(message = "Terputus oleh pengguna.")
                stopSelf()
                START_NOT_STICKY
            }
            ACTION_CLEAR_CACHE -> {
                synchronized(cacheLock) { dnsCache.clear() }
                VpnStateHolder.setCachedEntriesCount(0)
                if (activeServer != null) START_STICKY else START_NOT_STICKY
            }
            ACTION_SWITCH_SERVER -> {
                val serverId = intent.getStringExtra(EXTRA_SERVER_ID)
                val target = VpnStateHolder.servers.value.firstOrNull { it.id == serverId }
                    ?: VpnStateHolder.getSelectedServer(this)
                VpnStateHolder.selectServer(this, target.id)
                startTunnel(target, preserveStats = true)
                START_STICKY
            }
            ACTION_REAPPLY_SETTINGS -> {
                val cur = activeServer ?: VpnStateHolder.getSelectedServer(this)
                if (tunInterface != null) {
                    startTunnel(cur, preserveStats = true)
                    START_STICKY
                } else {
                    START_NOT_STICKY
                }
            }
            else -> {
                val serverId = intent?.getStringExtra(EXTRA_SERVER_ID)
                val target = VpnStateHolder.servers.value.firstOrNull { it.id == serverId }
                    ?: VpnStateHolder.getSelectedServer(this)
                VpnStateHolder.selectServer(this, target.id)
                startTunnel(target, preserveStats = false)
                START_STICKY
            }
        }
    }

    override fun onRevoke() {
        stopTunnel(message = "Izin VPN dicabut oleh sistem.")
        stopSelf()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopTunnel(message = null)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startTunnel(server: VpnServerOption, preserveStats: Boolean) {
        tearDownTunOnly()
        VpnStateHolder.setState(
            VpnConnectionState.CONNECTING,
            activeServerId = server.id,
            message = "Menghubungkan ke ${server.name}..."
        )
        startForegroundNotification(server)

        try {
            val settings = VpnStateHolder.settings.value
            val builder = Builder()
                .setSession("LEMBATA Prime DoH (${server.name})")
                .setMtu(1500)
                .addAddress(TUN_IPV4, 32)
                .addDnsServer(server.primaryIpv4)
                .addRoute(server.primaryIpv4, 32)
                .setBlocking(true)

            if (server.secondaryIpv4 != server.primaryIpv4) {
                builder.addDnsServer(server.secondaryIpv4)
                builder.addRoute(server.secondaryIpv4, 32)
            }
            builder.allowBypass()

            // Apply per-app Split Tunneling (exclude selected user apps from VPN tunnel)
            settings.excludedPackages.forEach { pkg ->
                if (pkg.isNotBlank() && pkg != packageName) {
                    runCatching { builder.addDisallowedApplication(pkg) }
                }
            }

            val pfd = builder.establish()
                ?: throw IllegalStateException("Sistem tidak dapat membuka antarmuka TUN VPN.")

            tunInterface = pfd
            activeServer = server
            val backup = VpnServerCatalog.pickBackupServer(server)
            backupServer = backup
            synchronized(cacheLock) { dnsCache.clear() }
            VpnStateHolder.setCachedEntriesCount(0)
            primaryClient = buildProtectedDohClient(server)
            backupClient = buildProtectedDohClient(backup)

            registerNetworkMonitor()
            refreshNetworkLabel()

            if (!preserveStats) {
                VpnStateHolder.resetCounters(server.id)
            }
            VpnStateHolder.setState(
                VpnConnectionState.CONNECTED,
                activeServerId = server.id,
                message = "DNS terenkripsi aktif melalui ${server.name}"
            )
            updateNotification(server, "Terlindungi • DoH aktif (${backup.name} cadangan)")
            launchPacketForwarder(pfd, server, backup)
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to establish VPN tunnel", t)
            stopTunnel(message = t.localizedMessage ?: "Gagal mengaktifkan tunnel VPN.")
            stopSelf()
        }
    }

    private fun buildProtectedDohClient(server: VpnServerOption): OkHttpClient {
        val bootstrapIps = buildList {
            runCatching { InetAddress.getByName(server.primaryIpv4) }.getOrNull()?.let(::add)
            if (server.secondaryIpv4 != server.primaryIpv4) {
                runCatching { InetAddress.getByName(server.secondaryIpv4) }.getOrNull()?.let(::add)
            }
        }
        val directDns = object : Dns {
            override fun lookup(hostname: String): List<InetAddress> {
                if (bootstrapIps.isNotEmpty()) return bootstrapIps
                return Dns.SYSTEM.lookup(hostname)
            }
        }
        return OkHttpClient.Builder()
            .socketFactory(ProtectingSocketFactory(this))
            .dns(directDns)
            .connectionPool(ConnectionPool(6, 3, TimeUnit.MINUTES))
            .connectTimeout(3200, TimeUnit.MILLISECONDS)
            .readTimeout(3200, TimeUnit.MILLISECONDS)
            .writeTimeout(3200, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    private fun launchPacketForwarder(
        pfd: ParcelFileDescriptor,
        server: VpnServerOption,
        backup: VpnServerOption
    ) {
        val input = FileInputStream(pfd.fileDescriptor)
        val output = FileOutputStream(pfd.fileDescriptor)
        val sessionGen = tunnelGeneration.get()
        readerJob = serviceScope.launch(Dispatchers.IO) {
            val buffer = ByteArray(32767)
            try {
                while (isActive && tunInterface === pfd && tunnelGeneration.get() == sessionGen) {
                    val readLen = try {
                        input.read(buffer)
                    } catch (_: Throwable) {
                        break
                    }
                    if (readLen <= 0) continue
                    val query = VpnPacketCodec.parseIpv4UdpDnsQuery(buffer, readLen) ?: continue
                    val qInfo = VpnPacketCodec.extractQuestionInfo(query.dnsPayload)
                    val domain = qInfo?.domain.orEmpty()
                    val qType = qInfo?.qTypeLabel ?: "DNS"
                    val settings = VpnStateHolder.settings.value

                    // 1. Optional local ad/tracker NXDOMAIN blocker (0 ms!)
                    if (settings.adBlockEnabled && domain.isNotEmpty() && VpnAdBlockList.isBlockedDomain(domain)) {
                        val nx = VpnPacketCodec.buildNxDomainResponse(query.dnsPayload)
                        if (nx != null) {
                            val responsePacket = VpnPacketCodec.buildIpv4UdpDnsResponse(query, nx)
                            writePacket(output, responsePacket)
                            VpnStateHolder.recordQuery(
                                bytesOut = query.dnsPayload.size,
                                bytesIn = nx.size,
                                latencyMs = 0,
                                status = VpnQueryStatus.BLOCKED,
                                domain = domain,
                                qType = qType,
                                serverName = "Blokir Lokal",
                                cacheSize = currentCacheSize()
                            )
                            continue
                        }
                    }

                    // 2. Fast path: TTL-aware in-memory cache (<1 ms!)
                    val cacheKey = if (settings.cacheEnabled) VpnPacketCodec.extractCacheKey(query.dnsPayload) else null
                    val cached = if (cacheKey != null) readCache(cacheKey) else null
                    if (cached != null) {
                        val patched = VpnPacketCodec.rewriteTransactionId(cached, query.identification)
                        val responsePacket = VpnPacketCodec.buildIpv4UdpDnsResponse(query, patched)
                        writePacket(output, responsePacket)
                        VpnStateHolder.recordQuery(
                            bytesOut = query.dnsPayload.size,
                            bytesIn = patched.size,
                            latencyMs = 1,
                            status = VpnQueryStatus.CACHE,
                            domain = domain,
                            qType = qType,
                            serverName = "Cache RAM",
                            cacheSize = currentCacheSize()
                        )
                        continue
                    }

                    // 3. Encrypted RFC 8484 DoH lookup with POST->GET fallback & optional backup failover
                    val pClient = primaryClient ?: continue
                    val bClient = backupClient
                    launch {
                        concurrencyLimit.withPermit {
                            if (tunnelGeneration.get() != sessionGen) return@withPermit
                            val startNs = System.nanoTime()
                            var answerBytes = resolveViaDoh(pClient, server, query.dnsPayload)
                            var usedFailover = false
                            var usedServerName = server.name

                            if ((answerBytes == null || answerBytes.size < 12) &&
                                settings.autoFailoverEnabled &&
                                bClient != null &&
                                backup.id != server.id &&
                                tunnelGeneration.get() == sessionGen
                            ) {
                                answerBytes = resolveViaDoh(bClient, backup, query.dnsPayload)
                                if (answerBytes != null && answerBytes.size >= 12) {
                                    usedFailover = true
                                    usedServerName = backup.name
                                }
                            }

                            if (tunnelGeneration.get() != sessionGen || tunInterface !== pfd) {
                                return@withPermit
                            }

                            if (answerBytes != null && answerBytes.size >= 12) {
                                val rttMs = ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
                                if (cacheKey != null && settings.cacheEnabled && VpnPacketCodec.isCacheableDnsResponse(answerBytes)) {
                                    val ttlSec = VpnPacketCodec.extractCacheTtlSeconds(answerBytes)
                                    writeCache(cacheKey, answerBytes, ttlSec)
                                }
                                val patched = VpnPacketCodec.rewriteTransactionId(answerBytes, query.identification)
                                val mtuSafe = VpnPacketCodec.truncateForUdpMtu(patched, MAX_UDP_DNS_BYTES)
                                val responsePacket = VpnPacketCodec.buildIpv4UdpDnsResponse(query, mtuSafe)
                                writePacket(output, responsePacket)
                                VpnStateHolder.recordQuery(
                                    bytesOut = query.dnsPayload.size,
                                    bytesIn = mtuSafe.size,
                                    latencyMs = rttMs,
                                    status = if (usedFailover) VpnQueryStatus.FAILOVER else VpnQueryStatus.DOH,
                                    domain = domain,
                                    qType = qType,
                                    serverName = usedServerName,
                                    cacheSize = currentCacheSize()
                                )
                            } else {
                                VpnStateHolder.recordFailure(query.dnsPayload.size, domain, qType, server.name)
                            }
                        }
                    }
                }
            } finally {
                runCatching { input.close() }
                runCatching { output.close() }
            }
        }
    }

    private fun resolveViaDoh(
        client: OkHttpClient,
        server: VpnServerOption,
        dnsQuery: ByteArray
    ): ByteArray? {
        val postResult = runCatching {
            val req = Request.Builder()
                .url(server.dohUrl)
                .header("Accept", DNS_MESSAGE_MIME)
                .post(dnsQuery.toRequestBody(DNS_MESSAGE_MEDIA_TYPE))
                .build()
            client.newCall(req).execute().use { res ->
                when {
                    res.isSuccessful -> res.body?.bytes() to false
                    res.code in setOf(405, 415, 501) -> null to true // retry with RFC 8484 GET
                    else -> null to false
                }
            }
        }.getOrElse { null to false }

        if (postResult.first != null) return postResult.first
        if (!postResult.second) return null

        // RFC 8484 GET fallback (?dns=base64url without padding)
        return runCatching {
            val encoded = Base64.encodeToString(dnsQuery, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            val sep = if (server.dohUrl.contains("?")) "&" else "?"
            val req = Request.Builder()
                .url("${server.dohUrl}${sep}dns=$encoded")
                .header("Accept", DNS_MESSAGE_MIME)
                .get()
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use null
                res.body?.bytes()
            }
        }.getOrNull()
    }

    private fun writePacket(output: FileOutputStream, packet: ByteArray) {
        synchronized(writeLock) {
            runCatching { output.write(packet) }
        }
    }

    private fun currentCacheSize(): Int = synchronized(cacheLock) { dnsCache.size }

    private fun readCache(key: String): ByteArray? {
        val now = System.currentTimeMillis()
        synchronized(cacheLock) {
            val entry = dnsCache[key] ?: return null
            if (entry.expiresAtMs <= now) {
                dnsCache.remove(key)
                return null
            }
            return entry.responseBytes
        }
    }

    private fun writeCache(key: String, response: ByteArray, ttlSeconds: Long) {
        val expiresAt = System.currentTimeMillis() + ttlSeconds * 1000L
        synchronized(cacheLock) {
            dnsCache[key] = CachedDnsEntry(response.copyOf(), expiresAt)
            if (dnsCache.size > MAX_CACHE_ENTRIES) {
                val iter = dnsCache.entries.iterator()
                if (iter.hasNext()) {
                    iter.next()
                    iter.remove()
                }
            }
        }
    }

    private fun registerNetworkMonitor() {
        if (networkCallbackRegistered) return
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        runCatching {
            val req = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(req, networkCallback)
            networkCallbackRegistered = true
        }
    }

    private fun unregisterNetworkMonitor() {
        if (!networkCallbackRegistered) return
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        runCatching { cm.unregisterNetworkCallback(networkCallback) }
        networkCallbackRegistered = false
    }

    private fun refreshNetworkLabel() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val active = cm.activeNetwork
        val caps = if (active != null) cm.getNetworkCapabilities(active) else null
        val label = when {
            caps == null -> "Offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Seluler"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Online"
        }
        VpnStateHolder.setNetworkLabel(label)
    }

    private fun tearDownTunOnly() {
        tunnelGeneration.incrementAndGet()
        unregisterNetworkMonitor()
        readerJob?.cancel()
        readerJob = null
        val oldPfd = tunInterface
        tunInterface = null
        runCatching { oldPfd?.close() }
        val oldPrimary = primaryClient
        val oldBackup = backupClient
        primaryClient = null
        backupClient = null
        backupServer = null
        oldPrimary?.dispatcher?.executorService?.shutdown()
        oldPrimary?.connectionPool?.evictAll()
        oldBackup?.dispatcher?.executorService?.shutdown()
        oldBackup?.connectionPool?.evictAll()
    }

    private fun stopTunnel(message: String?) {
        tearDownTunOnly()
        activeServer = null
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        if (message != null || VpnStateHolder.connectionState.value != VpnConnectionState.DISCONNECTED) {
            VpnStateHolder.setState(VpnConnectionState.DISCONNECTED, message = message)
        }
    }

    private fun startForegroundNotification(server: VpnServerOption) {
        createNotificationChannel()
        val notification = buildNotification(server, "Menghubungkan terowongan DoH...")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(server: VpnServerOption, content: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.notify(NOTIFICATION_ID, buildNotification(server, content))
    }

    private fun buildNotification(server: VpnServerOption, content: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, PrimeVpnService::class.java).apply { action = ACTION_DISCONNECT },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("VPN & DNS Cepat • ${server.name}")
            .setContentText(content)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setSilent(true)
            .addAction(0, "Putuskan", stopIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "VPN & DNS Cepat",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Status aktif perlindungan DNS-over-HTTPS terenkripsi"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(ch)
            }
        }
    }

    private class ProtectingSocketFactory(
        private val vpnService: VpnService
    ) : SocketFactory() {
        private val delegate: SocketFactory = getDefault()

        private fun protectSocket(socket: Socket): Socket {
            vpnService.protect(socket)
            return socket
        }

        override fun createSocket(): Socket = protectSocket(delegate.createSocket())
        override fun createSocket(host: String?, port: Int): Socket =
            protectSocket(delegate.createSocket(host, port))
        override fun createSocket(host: String?, port: Int, localHost: InetAddress?, localPort: Int): Socket =
            protectSocket(delegate.createSocket(host, port, localHost, localPort))
        override fun createSocket(host: InetAddress?, port: Int): Socket =
            protectSocket(delegate.createSocket(host, port))
        override fun createSocket(address: InetAddress?, port: Int, localAddress: InetAddress?, localPort: Int): Socket =
            protectSocket(delegate.createSocket(address, port, localAddress, localPort))
    }

    companion object {
        private const val TAG = "PrimeVpnService"
        private const val CHANNEL_ID = "lembata_vpn_doh_channel"
        private const val NOTIFICATION_ID = 4108
        private const val TUN_IPV4 = "10.215.173.1"
        private const val MAX_CACHE_ENTRIES = 512
        private const val MAX_UDP_DNS_BYTES = 1472 // 1500 MTU - 20 IPv4 - 8 UDP
        private const val DNS_MESSAGE_MIME = "application/dns-message"
        private val DNS_MESSAGE_MEDIA_TYPE = DNS_MESSAGE_MIME.toMediaType()

        const val ACTION_CONNECT = "com.example.network.action.VPN_CONNECT"
        const val ACTION_DISCONNECT = "com.example.network.action.VPN_DISCONNECT"
        const val ACTION_SWITCH_SERVER = "com.example.network.action.VPN_SWITCH_SERVER"
        const val ACTION_CLEAR_CACHE = "com.example.network.action.VPN_CLEAR_CACHE"
        const val ACTION_REAPPLY_SETTINGS = "com.example.network.action.VPN_REAPPLY_SETTINGS"
        const val EXTRA_SERVER_ID = "extra_server_id"

        fun connect(context: Context, serverId: String) {
            sendAction(context, ACTION_CONNECT, serverId, foreground = true)
        }

        fun switchServer(context: Context, serverId: String) {
            sendAction(context, ACTION_SWITCH_SERVER, serverId, foreground = true)
        }

        fun reapplySettings(context: Context) {
            if (VpnStateHolder.connectionState.value == VpnConnectionState.CONNECTED) {
                sendAction(context, ACTION_REAPPLY_SETTINGS, null, foreground = true)
            }
        }

        fun clearCache(context: Context) {
            if (VpnStateHolder.connectionState.value == VpnConnectionState.CONNECTED) {
                sendAction(context, ACTION_CLEAR_CACHE, null, foreground = false)
            } else {
                VpnStateHolder.setCachedEntriesCount(0)
            }
        }

        fun disconnect(context: Context) {
            val state = VpnStateHolder.connectionState.value
            if (state == VpnConnectionState.CONNECTED || state == VpnConnectionState.CONNECTING) {
                sendAction(context, ACTION_DISCONNECT, null, foreground = false)
            } else {
                VpnStateHolder.setState(VpnConnectionState.DISCONNECTED)
            }
        }

        private fun sendAction(context: Context, action: String, serverId: String?, foreground: Boolean) {
            val intent = Intent(context, PrimeVpnService::class.java).apply {
                this.action = action
                if (serverId != null) putExtra(EXTRA_SERVER_ID, serverId)
            }
            runCatching {
                if (foreground && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }.onFailure { err ->
                Log.w(TAG, "Unable to dispatch VPN action $action", err)
                if (action == ACTION_DISCONNECT) {
                    VpnStateHolder.setState(VpnConnectionState.DISCONNECTED)
                }
            }
        }
    }
}
