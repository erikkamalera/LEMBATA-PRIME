package com.example.network

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VpnPacketCodecTest {

    private fun buildSampleIpv4UdpDnsQuery(
        srcIp: ByteArray = byteArrayOf(10, (-41).toByte(), (-83).toByte(), 1),
        dstIp: ByteArray = byteArrayOf(1, 1, 1, 1),
        srcPort: Int = 54321,
        dstPort: Int = 53,
        txId: Int = 0x1234
    ): ByteArray {
        // Minimal DNS query for example.com (type A, class IN)
        val dns = byteArrayOf(
            ((txId ushr 8) and 0xFF).toByte(), (txId and 0xFF).toByte(),
            0x01, 0x00, // recursion desired
            0x00, 0x01, // QDCOUNT = 1
            0x00, 0x00, // ANCOUNT = 0
            0x00, 0x00, // NSCOUNT = 0
            0x00, 0x00, // ARCOUNT = 0
            7, 'e'.code.toByte(), 'x'.code.toByte(), 'a'.code.toByte(), 'm'.code.toByte(),
            'p'.code.toByte(), 'l'.code.toByte(), 'e'.code.toByte(),
            3, 'c'.code.toByte(), 'o'.code.toByte(), 'm'.code.toByte(),
            0,
            0x00, 0x01, // QTYPE = A
            0x00, 0x01  // QCLASS = IN
        )
        val udpLen = 8 + dns.size
        val totalLen = 20 + udpLen
        val packet = ByteArray(totalLen)
        packet[0] = 0x45
        packet[2] = ((totalLen ushr 8) and 0xFF).toByte()
        packet[3] = (totalLen and 0xFF).toByte()
        packet[8] = 64
        packet[9] = 17 // UDP
        System.arraycopy(srcIp, 0, packet, 12, 4)
        System.arraycopy(dstIp, 0, packet, 16, 4)
        packet[20] = ((srcPort ushr 8) and 0xFF).toByte()
        packet[21] = (srcPort and 0xFF).toByte()
        packet[22] = ((dstPort ushr 8) and 0xFF).toByte()
        packet[23] = (dstPort and 0xFF).toByte()
        packet[24] = ((udpLen ushr 8) and 0xFF).toByte()
        packet[25] = (udpLen and 0xFF).toByte()
        System.arraycopy(dns, 0, packet, 28, dns.size)
        return packet
    }

    @Test
    fun parsesValidDnsQueryAndRejectsNonDnsOrTruncated() {
        val valid = buildSampleIpv4UdpDnsQuery()
        val parsed = VpnPacketCodec.parseIpv4UdpDnsQuery(valid, valid.size)
        assertNotNull(parsed)
        assertEquals(54321, parsed!!.srcPort)
        assertEquals(53, parsed.dstPort)
        assertEquals(0x1234, parsed.identification)

        // Wrong port rejected
        val wrongPort = buildSampleIpv4UdpDnsQuery(dstPort = 443)
        assertNull(VpnPacketCodec.parseIpv4UdpDnsQuery(wrongPort, wrongPort.size))

        // Truncated packet rejected
        assertNull(VpnPacketCodec.parseIpv4UdpDnsQuery(valid, 24))

        // IPv6 header rejected cleanly
        val ipv6 = valid.copyOf().apply { this[0] = 0x60 }
        assertNull(VpnPacketCodec.parseIpv4UdpDnsQuery(ipv6, ipv6.size))
    }

    @Test
    fun buildsValidIpv4UdpResponseWithSwappedEndpointsAndZeroChecksumVerify() {
        val queryPacket = buildSampleIpv4UdpDnsQuery(txId = 0xABCD)
        val parsed = VpnPacketCodec.parseIpv4UdpDnsQuery(queryPacket, queryPacket.size)!!
        val fakeAnswer = parsed.dnsPayload.copyOf()
        fakeAnswer[2] = 0x81.toByte() // QR=1 response

        val response = VpnPacketCodec.buildIpv4UdpDnsResponse(parsed, fakeAnswer)
        assertEquals(20 + 8 + fakeAnswer.size, response.size)

        // Verify swapped source/destination IPs
        assertArrayEquals(parsed.dstIp, response.copyOfRange(12, 16))
        assertArrayEquals(parsed.srcIp, response.copyOfRange(16, 20))

        // Verify swapped ports
        val respSrcPort = ((response[20].toInt() and 0xFF) shl 8) or (response[21].toInt() and 0xFF)
        val respDstPort = ((response[22].toInt() and 0xFF) shl 8) or (response[23].toInt() and 0xFF)
        assertEquals(53, respSrcPort)
        assertEquals(54321, respDstPort)

        // RFC 1071 verification: checksum over header including its checksum field equals 0
        assertEquals(0, VpnPacketCodec.computeHeaderChecksum(response, 0, 20))
    }

    @Test
    fun extractsStableCacheKeyRewritesTxIdAndClampsTtl() {
        val q1 = VpnPacketCodec.parseIpv4UdpDnsQuery(buildSampleIpv4UdpDnsQuery(txId = 0x0011), buildSampleIpv4UdpDnsQuery().size)!!.dnsPayload
        val q2 = VpnPacketCodec.parseIpv4UdpDnsQuery(buildSampleIpv4UdpDnsQuery(txId = 0x99FF), buildSampleIpv4UdpDnsQuery().size)!!.dnsPayload
        val k1 = VpnPacketCodec.extractCacheKey(q1)
        val k2 = VpnPacketCodec.extractCacheKey(q2)
        assertNotNull(k1)
        assertEquals(k1, k2)

        val rewritten = VpnPacketCodec.rewriteTransactionId(q1, 0x4567)
        assertEquals(0x45, rewritten[0].toInt() and 0xFF)
        assertEquals(0x67, rewritten[1].toInt() and 0xFF)

        // Append answer RR with TTL=120s and compressed name pointer 0xC00C
        val answer = q1.copyOf(q1.size + 16)
        answer[6] = 0x00; answer[7] = 0x01 // ANCOUNT = 1
        var p = q1.size
        answer[p++] = 0xC0.toByte(); answer[p++] = 0x0C // pointer to question name
        answer[p++] = 0x00; answer[p++] = 0x01 // TYPE A
        answer[p++] = 0x00; answer[p++] = 0x01 // CLASS IN
        answer[p++] = 0x00; answer[p++] = 0x00; answer[p++] = 0x00; answer[p++] = 120 // TTL 120s
        answer[p++] = 0x00; answer[p++] = 0x04 // RDLENGTH 4
        answer[p++] = 93; answer[p++] = (-72).toByte(); answer[p++] = (-40).toByte(); answer[p] = 34
        assertEquals(120L, VpnPacketCodec.extractCacheTtlSeconds(answer))
    }

    @Test
    fun validatesCustomServerInputsAndPicksFastestReachableServer() {
        assertTrue(VpnServerCatalog.isValidIpv4("1.1.1.1"))
        assertTrue(VpnServerCatalog.isValidIpv4("194.242.2.2"))
        assertFalse(VpnServerCatalog.isValidIpv4("999.1.1.1"))
        assertFalse(VpnServerCatalog.isValidIpv4("abc.def.ghi.jkl"))

        assertTrue(VpnServerCatalog.isValidDohUrl("https://cloudflare-dns.com/dns-query"))
        assertFalse(VpnServerCatalog.isValidDohUrl("http://insecure.example/dns-query"))
        assertFalse(VpnServerCatalog.isValidDohUrl("https://"))

        val servers = VpnServerCatalog.DEFAULT_SERVERS
        assertTrue(servers.size >= 6)
        val latencies = mapOf(
            "cloudflare" to 38,
            "google" to 22,
            "quad9" to null,
            "adguard" to 55
        )
        assertEquals("google", VpnServerCatalog.pickFastestServer(servers, latencies)?.id)
        assertNull(VpnServerCatalog.pickFastestServer(servers, mapOf("cloudflare" to null)))
    }

    @Test
    fun extractsDomainAndQTypeBuildsValidNxDomainAndMatchesAdBlockList() {
        val raw = buildSampleIpv4UdpDnsQuery(txId = 0x3344)
        val dns = VpnPacketCodec.parseIpv4UdpDnsQuery(raw, raw.size)!!.dnsPayload
        val info = VpnPacketCodec.extractQuestionInfo(dns)
        assertNotNull(info)
        assertEquals("example.com", info!!.domain)
        assertEquals("A", info.qTypeLabel)

        val nx = VpnPacketCodec.buildNxDomainResponse(dns)
        assertNotNull(nx)
        assertEquals(0x33, nx!![0].toInt() and 0xFF)
        assertEquals(0x44, nx[1].toInt() and 0xFF)
        assertTrue("QR flag must be 1", (nx[2].toInt() and 0x80) != 0)
        assertEquals("RCODE must be 3 (NXDOMAIN)", 3, nx[3].toInt() and 0x0F)
        assertEquals("ANCOUNT must be 0", 0, ((nx[6].toInt() and 0xFF) shl 8) or (nx[7].toInt() and 0xFF))

        // Ad/tracker blocklist matches exact & subdomain suffixes without blocking safe sites
        assertTrue(VpnAdBlockList.isBlockedDomain("pagead2.googlesyndication.com"))
        assertTrue(VpnAdBlockList.isBlockedDomain("ads.doubleclick.net."))
        assertTrue(VpnAdBlockList.isBlockedDomain("google-analytics.com"))
        assertFalse(VpnAdBlockList.isBlockedDomain("youtube.com"))
        assertFalse(VpnAdBlockList.isBlockedDomain("googlevideo.com"))
        assertFalse(VpnAdBlockList.isBlockedDomain("cloudflare-dns.com"))

        // Backup server is always distinct
        val cf = VpnServerCatalog.DEFAULT_SERVERS.first { it.id == "cloudflare" }
        val gg = VpnServerCatalog.DEFAULT_SERVERS.first { it.id == "google" }
        assertEquals("google", VpnServerCatalog.pickBackupServer(cf).id)
        assertEquals("cloudflare", VpnServerCatalog.pickBackupServer(gg).id)
    }

    @Test
    fun enforcesCaseInsensitiveCacheKeysAndRejectsMalformedLabels() {
        val rawLower = buildSampleIpv4UdpDnsQuery(txId = 0x0011)
        val dnsLower = VpnPacketCodec.parseIpv4UdpDnsQuery(rawLower, rawLower.size)!!.dnsPayload
        val dnsUpper = dnsLower.copyOf().apply {
            // Convert "example.com" characters to uppercase inside DNS labels
            for (i in 13 until 20) this[i] = (this[i].toInt() - 32).toByte()
            for (i in 21 until 24) this[i] = (this[i].toInt() - 32).toByte()
        }
        assertEquals(VpnPacketCodec.extractCacheKey(dnsLower), VpnPacketCodec.extractCacheKey(dnsUpper))

        // Malformed oversized label length must return null safely instead of throwing
        val malformed = dnsLower.copyOf().apply { this[12] = 60 }
        assertNull(VpnPacketCodec.extractCacheKey(malformed))

        // Newly added tracker domains blocked while core social/auth endpoints stay unblocked
        assertTrue(VpnAdBlockList.isBlockedDomain("events.data.microsoft.com"))
        assertTrue(VpnAdBlockList.isBlockedDomain("sub.ads.tiktok.com"))
        assertTrue(VpnAdBlockList.isBlockedDomain("an.facebook.com"))
        assertFalse(VpnAdBlockList.isBlockedDomain("graph.facebook.com"))
        assertFalse(VpnAdBlockList.isBlockedDomain("accounts.google.com"))
    }

    @Test
    fun validatesCacheabilityTruncatesOversizedUdpAndRejectsNonStandardOpcodes() {
        val raw = buildSampleIpv4UdpDnsQuery(txId = 0x5566)
        val query = VpnPacketCodec.parseIpv4UdpDnsQuery(raw, raw.size)!!.dnsPayload

        // Queries themselves are not cacheable
        assertFalse(VpnPacketCodec.isCacheableDnsResponse(query))

        // NOERROR response is cacheable
        val noError = query.copyOf().apply {
            this[2] = 0x81.toByte()
            this[3] = 0x80.toByte()
        }
        assertTrue(VpnPacketCodec.isCacheableDnsResponse(noError))

        // NXDOMAIN response is cacheable with short negative TTL (15s)
        val nxDomain = VpnPacketCodec.buildNxDomainResponse(query)!!
        assertTrue(VpnPacketCodec.isCacheableDnsResponse(nxDomain))
        assertEquals(15L, VpnPacketCodec.extractCacheTtlSeconds(nxDomain))

        // SERVFAIL (RCODE=2), REFUSED (RCODE=5), and TC=1 responses are NOT cacheable
        val servFail = noError.copyOf().apply { this[3] = 0x82.toByte() }
        val refused = noError.copyOf().apply { this[3] = 0x85.toByte() }
        val truncated = noError.copyOf().apply { this[2] = 0x83.toByte() }
        assertFalse(VpnPacketCodec.isCacheableDnsResponse(servFail))
        assertFalse(VpnPacketCodec.isCacheableDnsResponse(refused))
        assertFalse(VpnPacketCodec.isCacheableDnsResponse(truncated))

        // Non-standard OPCODE query rejected by buildNxDomainResponse
        val weirdOpcode = query.copyOf().apply { this[2] = 0x20.toByte() } // OPCODE=4
        assertNull(VpnPacketCodec.buildNxDomainResponse(weirdOpcode))

        // Oversized DoH response (> 1472 bytes) gets truncated cleanly with TC=1 and 0 answers
        val oversized = noError.copyOf(1800)
        oversized[6] = 0x00; oversized[7] = 0x0A // ANCOUNT=10
        val mtuSafe = VpnPacketCodec.truncateForUdpMtu(oversized, 1472)
        assertTrue(mtuSafe.size <= 1472)
        assertTrue("TC flag must be set", (mtuSafe[2].toInt() and 0x02) != 0)
        assertEquals(0, ((mtuSafe[6].toInt() and 0xFF) shl 8) or (mtuSafe[7].toInt() and 0xFF))

        // Normal-sized response untouched
        assertEquals(noError.size, VpnPacketCodec.truncateForUdpMtu(noError, 1472).size)

        // DoH URL validator rejects trailing-dot/bare/space hosts
        assertFalse(VpnServerCatalog.isValidDohUrl("https://dns.google /dns-query"))
        assertFalse(VpnServerCatalog.isValidDohUrl("https://localhost"))
        assertFalse(VpnServerCatalog.isValidDohUrl("https://bad./dns-query"))
        assertTrue(VpnServerCatalog.isValidDohUrl("https://dns.quad9.net/dns-query"))
    }
}
