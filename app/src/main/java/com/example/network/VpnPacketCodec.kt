package com.example.network

import java.nio.ByteBuffer
import kotlin.math.min

/**
 * Pure-JVM IPv4/UDP DNS packet parser, builder, RFC 1071 checksum calculator,
 * domain/qtype extractor, local NXDOMAIN blocker, and DNS cache-key/TTL helper.
 */
object VpnPacketCodec {
    private const val IPV4_PROTO_UDP = 17
    private const val DNS_PORT = 53
    private const val UDP_HEADER_LEN = 8
    private const val IPV4_HEADER_LEN = 20

    data class ParsedDnsQuery(
        val srcIp: ByteArray,
        val dstIp: ByteArray,
        val srcPort: Int,
        val dstPort: Int,
        val dnsPayload: ByteArray,
        val identification: Int
    ) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is ParsedDnsQuery) return false
            return srcPort == other.srcPort &&
                dstPort == other.dstPort &&
                identification == other.identification &&
                srcIp.contentEquals(other.srcIp) &&
                dstIp.contentEquals(other.dstIp) &&
                dnsPayload.contentEquals(other.dnsPayload)
        }

        override fun hashCode(): Int {
            var result = srcIp.contentHashCode()
            result = 31 * result + dstIp.contentHashCode()
            result = 31 * result + srcPort
            result = 31 * result + dstPort
            result = 31 * result + dnsPayload.contentHashCode()
            result = 31 * result + identification
            return result
        }
    }

    data class DnsQuestionInfo(
        val domain: String,
        val qTypeCode: Int,
        val qTypeLabel: String,
        val questionEndOffset: Int
    )

    fun parseIpv4UdpDnsQuery(packet: ByteArray, length: Int): ParsedDnsQuery? {
        if (length < IPV4_HEADER_LEN + UDP_HEADER_LEN + 12) return null
        val version = (packet[0].toInt() ushr 4) and 0x0F
        if (version != 4) return null

        val ihl = (packet[0].toInt() and 0x0F) * 4
        if (ihl < IPV4_HEADER_LEN || length < ihl + UDP_HEADER_LEN + 12) return null

        val protocol = packet[9].toInt() and 0xFF
        if (protocol != IPV4_PROTO_UDP) return null

        val srcIp = packet.copyOfRange(12, 16)
        val dstIp = packet.copyOfRange(16, 20)

        val srcPort = readU16(packet, ihl)
        val dstPort = readU16(packet, ihl + 2)
        if (dstPort != DNS_PORT) return null

        val udpLen = readU16(packet, ihl + 4)
        if (udpLen < UDP_HEADER_LEN + 12) return null
        val payloadEnd = min(length, ihl + udpLen)
        val payloadStart = ihl + UDP_HEADER_LEN
        if (payloadEnd <= payloadStart) return null

        val dnsPayload = packet.copyOfRange(payloadStart, payloadEnd)
        val txId = readU16(dnsPayload, 0)
        return ParsedDnsQuery(
            srcIp = srcIp,
            dstIp = dstIp,
            srcPort = srcPort,
            dstPort = dstPort,
            dnsPayload = dnsPayload,
            identification = txId
        )
    }

    fun extractQuestionInfo(dnsQuery: ByteArray): DnsQuestionInfo? {
        if (dnsQuery.size < 17) return null
        val qdCount = readU16(dnsQuery, 4)
        if (qdCount < 1) return null
        val labels = ArrayList<String>(4)
        var idx = 12
        var guard = 0
        while (idx < dnsQuery.size && guard++ < 64) {
            val len = dnsQuery[idx].toInt() and 0xFF
            if (len == 0) {
                idx++
                break
            }
            if ((len and 0xC0) != 0) return null
            if (idx + 1 + len > dnsQuery.size) return null
            val sb = StringBuilder(len)
            for (k in 0 until len) {
                sb.append((dnsQuery[idx + 1 + k].toInt() and 0xFF).toChar())
            }
            labels.add(sb.toString())
            idx += 1 + len
        }
        if (labels.isEmpty() || idx + 4 > dnsQuery.size) return null
        val qType = readU16(dnsQuery, idx)
        val label = when (qType) {
            1 -> "A"
            28 -> "AAAA"
            5 -> "CNAME"
            15 -> "MX"
            16 -> "TXT"
            65 -> "HTTPS"
            64 -> "SVCB"
            12 -> "PTR"
            33 -> "SRV"
            else -> "T$qType"
        }
        return DnsQuestionInfo(
            domain = labels.joinToString(".").lowercase(),
            qTypeCode = qType,
            qTypeLabel = label,
            questionEndOffset = idx + 4
        )
    }

    /**
     * Synthesizes a valid RFC 1035 NXDOMAIN (RCODE=3) DNS response for locally blocked ad/tracker queries.
     */
    fun buildNxDomainResponse(dnsQuery: ByteArray): ByteArray? {
        if (dnsQuery.size < 17) return null
        // Only synthesize NXDOMAIN for standard queries (OPCODE == 0, QR == 0)
        val opcode = (dnsQuery[2].toInt() ushr 3) and 0x0F
        val qr = (dnsQuery[2].toInt() ushr 7) and 0x01
        if (qr != 0 || opcode != 0) return null
        val info = extractQuestionInfo(dnsQuery) ?: return null
        val endOffset = info.questionEndOffset.coerceAtMost(dnsQuery.size)
        val out = ByteArray(endOffset)
        System.arraycopy(dnsQuery, 0, out, 0, endOffset)
        // Flags: QR=1 (response), RD preserved, RA=1 (recursion available), RCODE=3 (NXDOMAIN)
        val origRd = dnsQuery[2].toInt() and 0x01
        out[2] = (0x80 or origRd).toByte()
        out[3] = 0x83.toByte()
        // QDCOUNT = 1, ANCOUNT = 0, NSCOUNT = 0, ARCOUNT = 0
        writeU16(out, 4, 1)
        writeU16(out, 6, 0)
        writeU16(out, 8, 0)
        writeU16(out, 10, 0)
        return out
    }

    /**
     * Returns true only if the DNS response is safe to store in the local TTL cache
     * (QR=1, TC=0, and RCODE is NOERROR (0) or NXDOMAIN (3)).
     */
    fun isCacheableDnsResponse(dnsResponse: ByteArray): Boolean {
        if (dnsResponse.size < 12) return false
        val flags0 = dnsResponse[2].toInt() and 0xFF
        val flags1 = dnsResponse[3].toInt() and 0xFF
        val qr = (flags0 ushr 7) and 0x01
        val tc = (flags0 ushr 1) and 0x01
        val rcode = flags1 and 0x0F
        return qr == 1 && tc == 0 && (rcode == 0 || rcode == 3)
    }

    /**
     * If a DoH response exceeds IPv4 UDP safe MTU (1500 - 20 IP - 8 UDP = 1472 bytes),
     * return a valid RFC 1035 truncated response (TC=1) so clients gracefully retry over TCP.
     */
    fun truncateForUdpMtu(dnsResponse: ByteArray, maxBytes: Int = 1472): ByteArray {
        if (dnsResponse.size <= maxBytes || dnsResponse.size < 12) return dnsResponse
        val info = extractQuestionInfo(dnsResponse)
        val cutEnd = info?.questionEndOffset?.coerceIn(12, maxBytes) ?: 12
        val out = ByteArray(cutEnd)
        System.arraycopy(dnsResponse, 0, out, 0, cutEnd)
        // Set TC=1 (bit 1 of byte 2) while preserving QR, OPCODE, AA, RD
        out[2] = ((out[2].toInt() and 0xFF) or 0x02).toByte()
        if (cutEnd > 12) {
            writeU16(out, 4, 1) // QDCOUNT = 1
        } else {
            writeU16(out, 4, 0)
        }
        writeU16(out, 6, 0) // ANCOUNT = 0
        writeU16(out, 8, 0) // NSCOUNT = 0
        writeU16(out, 10, 0) // ARCOUNT = 0
        return out
    }

    fun buildIpv4UdpDnsResponse(query: ParsedDnsQuery, dnsResponse: ByteArray): ByteArray {
        val udpLen = UDP_HEADER_LEN + dnsResponse.size
        val totalLen = IPV4_HEADER_LEN + udpLen
        val out = ByteArray(totalLen)

        // IPv4 header
        out[0] = 0x45.toByte() // Version 4, IHL 5 (20 bytes)
        out[1] = 0x00 // DSCP/ECN
        writeU16(out, 2, totalLen)
        writeU16(out, 4, (query.identification xor 0x5A3C) and 0xFFFF)
        writeU16(out, 6, 0x4000) // Don't Fragment
        out[8] = 64 // TTL
        out[9] = IPV4_PROTO_UDP.toByte()
        // Swap source and destination IP addresses
        System.arraycopy(query.dstIp, 0, out, 12, 4)
        System.arraycopy(query.srcIp, 0, out, 16, 4)
        val ipChecksum = computeHeaderChecksum(out, 0, IPV4_HEADER_LEN)
        writeU16(out, 10, ipChecksum)

        // UDP header (swap source and destination ports)
        writeU16(out, IPV4_HEADER_LEN, query.dstPort)
        writeU16(out, IPV4_HEADER_LEN + 2, query.srcPort)
        writeU16(out, IPV4_HEADER_LEN + 4, udpLen)
        System.arraycopy(dnsResponse, 0, out, IPV4_HEADER_LEN + UDP_HEADER_LEN, dnsResponse.size)
        val udpChecksum = computeUdpChecksum(out, IPV4_HEADER_LEN, udpLen)
        writeU16(out, IPV4_HEADER_LEN + 6, udpChecksum)

        return out
    }

    /**
     * Computes RFC 1071 16-bit one's complement checksum over the given byte slice.
     */
    fun computeHeaderChecksum(buf: ByteArray, offset: Int, length: Int): Int {
        var sum = 0L
        var i = offset
        val end = offset + length
        while (i + 1 < end) {
            sum += readU16(buf, i)
            i += 2
        }
        if (i < end) {
            sum += (buf[i].toInt() and 0xFF) shl 8
        }
        while ((sum ushr 16) != 0L) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }
        return sum.inv().toInt() and 0xFFFF
    }

    private fun computeUdpChecksum(packet: ByteArray, udpOffset: Int, udpLen: Int): Int {
        var sum = 0L
        var i = 12
        while (i < 20) {
            sum += readU16(packet, i)
            i += 2
        }
        sum += IPV4_PROTO_UDP
        sum += udpLen

        i = udpOffset
        val end = udpOffset + udpLen
        while (i + 1 < end) {
            sum += readU16(packet, i)
            i += 2
        }
        if (i < end) {
            sum += (packet[i].toInt() and 0xFF) shl 8
        }
        while ((sum ushr 16) != 0L) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }
        val res = sum.inv().toInt() and 0xFFFF
        return if (res == 0) 0xFFFF else res
    }

    fun extractCacheKey(dnsQuery: ByteArray): String? {
        if (dnsQuery.size < 17) return null
        val qdCount = readU16(dnsQuery, 4)
        if (qdCount != 1) return null
        var idx = 12
        var guard = 0
        while (idx < dnsQuery.size && guard++ < 64) {
            val labelLen = dnsQuery[idx].toInt() and 0xFF
            if (labelLen == 0) {
                idx++
                break
            }
            if ((labelLen and 0xC0) != 0) return null
            if (idx + 1 + labelLen > dnsQuery.size) return null
            idx += 1 + labelLen
        }
        if (idx + 4 > dnsQuery.size || idx <= 13) return null
        val nameEnd = idx - 1 // stop before trailing 0x00 root label for cleaner key
        val endIdx = idx + 4
        val sb = StringBuilder((endIdx - 12) * 2)
        // Lowercase ASCII domain characters inside labels for RFC 1035 / 0x20-case-insensitive hits
        for (k in 12 until endIdx) {
            var b = dnsQuery[k].toInt() and 0xFF
            if (k < nameEnd && b in 65..90) {
                b += 32
            }
            sb.append(HEX_CHARS[b ushr 4])
            sb.append(HEX_CHARS[b and 0x0F])
        }
        return sb.toString()
    }

    fun rewriteTransactionId(dnsResponse: ByteArray, newTxId: Int): ByteArray {
        if (dnsResponse.size < 2) return dnsResponse
        val copy = dnsResponse.copyOf()
        writeU16(copy, 0, newTxId)
        return copy
    }

    fun extractCacheTtlSeconds(dnsResponse: ByteArray): Long {
        if (dnsResponse.size < 12) return 60L
        val qdCount = readU16(dnsResponse, 4)
        val anCount = readU16(dnsResponse, 6)
        if (anCount <= 0) return 15L
        var idx = 12
        repeat(qdCount) {
            while (idx < dnsResponse.size) {
                val len = dnsResponse[idx].toInt() and 0xFF
                if (len == 0) {
                    idx++
                    break
                }
                if ((len and 0xC0) == 0xC0) {
                    idx += 2
                    break
                }
                idx += 1 + len
            }
            idx += 4
            if (idx > dnsResponse.size) return 60L
        }
        var minTtl = Long.MAX_VALUE
        repeat(anCount) {
            if (idx >= dnsResponse.size) return@repeat
            while (idx < dnsResponse.size) {
                val len = dnsResponse[idx].toInt() and 0xFF
                if (len == 0) {
                    idx++
                    break
                }
                if ((len and 0xC0) == 0xC0) {
                    idx += 2
                    break
                }
                idx += 1 + len
            }
            if (idx + 10 > dnsResponse.size) return@repeat
            val ttl = ByteBuffer.wrap(dnsResponse, idx + 4, 4).int.toLong() and 0xFFFFFFFFL
            val rdLen = readU16(dnsResponse, idx + 8)
            if (ttl in 1L..86400L && ttl < minTtl) {
                minTtl = ttl
            }
            idx += 10 + rdLen
        }
        return if (minTtl == Long.MAX_VALUE) 60L else minTtl.coerceIn(15L, 600L)
    }

    private fun readU16(buf: ByteArray, offset: Int): Int =
        ((buf[offset].toInt() and 0xFF) shl 8) or (buf[offset + 1].toInt() and 0xFF)

    private fun writeU16(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = ((value ushr 8) and 0xFF).toByte()
        buf[offset + 1] = (value and 0xFF).toByte()
    }

    private const val HEX_CHARS = "0123456789abcdef"
}
