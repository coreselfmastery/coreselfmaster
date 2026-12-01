package com.core.selfmastery.core.net

import java.nio.ByteBuffer

/**
 * Pure DNS packet parsing + forged blocked answers. No Android imports so the
 * logic is unit-testable on the JVM.
 *
 * The VPN service only routes DNS packets to itself (no `addRoute` calls), so
 * this small, careful parser is the whole "network stack" CORE needs.
 */
object DnsPackets {

    /** Reads the queried hostname from a raw DNS query packet, or null. */
    fun queryName(packet: ByteArray): String? = runCatching {
        if (packet.size < 17) return null // 12 header + min 5 question bytes
        // Header sanity: must look like a query over UDP (QR == 0).
        if (packet[2].toInt() and 0x80 != 0) return null
        val qdcount = ((packet[4].toInt() and 0xFF) shl 8) or (packet[5].toInt() and 0xFF)
        if (qdcount < 1) return null

        val sb = StringBuilder()
        var i = 12
        while (i < packet.size) {
            val len = packet[i].toInt() and 0xFF
            if (len == 0) break
            if (len and 0xC0 != 0) return null // compression pointer in a question — malformed
            i++
            if (i + len > packet.size) return null
            for (k in 0 until len) sb.append((packet[i + k].toInt() and 0xFF).toChar())
            sb.append('.')
            i += len
        }
        val name = sb.toString().trimEnd('.')
        if (name.isBlank()) null else name.lowercase()
    }.getOrNull()

    /**
     * Builds the answer for a blocked query: the question echoed with QR=1,
     * RCODE=0 and a single A record of 0.0.0.0 (connection dies instantly —
     * no ad pixel ever resolves). NXDOMAIN would be equally valid but some
     * apps retry aggressively; 0.0.0.0 fails fast.
     */
    fun blockedAnswer(query: ByteArray): ByteArray? = runCatching {
        if (query.size < 17) return null
        val qend = questionEnd(query) ?: return null
        val question = query.copyOfRange(12, qend)

        val out = ByteBuffer.allocate(12 + question.size + 16)
        // Header: id copied, flags 0x8180 (QR=1, RD=1, RA=1), counts.
        out.put(query, 0, 2)
        out.put(0x81.toByte()); out.put(0x80.toByte())
        out.putShort(1.toShort()) // QDCOUNT
        out.putShort(1.toShort()) // ANCOUNT
        out.putShort(0.toShort()) // NSCOUNT
        out.putShort(0.toShort()) // ARCOUNT
        out.put(question)
        // Answer: pointer to the name at offset 12, A, IN, TTL 60, 0.0.0.0.
        out.put(0xC0.toByte()); out.put(0x0C.toByte())
        out.putShort(1.toShort())  // TYPE A
        out.putShort(1.toShort())  // CLASS IN
        out.putInt(60)             // TTL
        out.putShort(4.toShort())  // RDLENGTH
        out.put(0); out.put(0); out.put(0); out.put(0)
        out.array()
    }.getOrNull()

    /** Index one past the end of the first question (name + type + class). */
    private fun questionEnd(packet: ByteArray): Int? {
        var i = 12
        while (i < packet.size) {
            val len = packet[i].toInt() and 0xFF
            if (len == 0) return (i + 5).takeIf { it <= packet.size }
            if (len and 0xC0 != 0) return null
            i += 1 + len
        }
        return null
    }
}

/** Pure IPv4/UDP packet surgery for replying on the TUN interface. */
object IpPackets {

    /** Returns (srcIp, dstIp, srcPort, dstPort, payloadStart) for a UDP/IPv4 packet, or null. */
    fun udpInfo(packet: ByteArray): UdpInfo? {
        if (packet.size < 28) return null
        val version = (packet[0].toInt() ushr 4) and 0xF
        if (version != 4) return null
        val ihl = (packet[0].toInt() and 0xF) * 4
        if (ihl < 20 || packet.size < ihl + 8) return null
        val protocol = packet[9].toInt() and 0xFF
        if (protocol != 17 /* UDP */) return null
        val src = four(packet, 12)
        val dst = four(packet, 16)
        val srcPort = readU16(packet, ihl)
        val dstPort = readU16(packet, ihl + 2)
        return UdpInfo(src, dst, srcPort, dstPort, ihl + 8)
    }

    data class UdpInfo(val srcIp: ByteArray, val dstIp: ByteArray, val srcPort: Int, val dstPort: Int, val payloadStart: Int)

    fun isDnsQuery(info: UdpInfo): Boolean =
        info.dstPort == 53 && info.srcPort != 53 && info.dstIp.size == 4

    /** Rewraps a DNS payload as an IPv4/UDP packet from [srcIp]:[srcPort] to [dstIp]:[dstPort]. */
    fun buildUdp(srcIp: ByteArray, srcPort: Int, dstIp: ByteArray, dstPort: Int, payload: ByteArray): ByteArray {
        val total = 20 + 8 + payload.size
        val out = ByteBuffer.allocate(total)
        // IPv4 header.
        out.put(0x45.toByte()) // version 4, IHL 5
        out.put(0)              // TOS
        out.putShort(total.toShort())
        out.putInt(0x0000FFFF)  // id 0, flags DF
        out.put(64.toByte())    // TTL
        out.put(17.toByte())    // UDP
        val checksumPos = out.position()
        out.putShort(0)         // checksum placeholder
        out.put(srcIp)
        out.put(dstIp)
        val ipChecksum = checksum(out.array(), 0, 20)
        out.putShort(checksumPos, ipChecksum.toShort())
        // UDP header (checksum 0 — legal for IPv4).
        out.putShort(srcPort.toShort())
        out.putShort(dstPort.toShort())
        out.putShort((8 + payload.size).toShort())
        out.putShort(0)
        out.put(payload)
        return out.array()
    }

    fun readU16(b: ByteArray, off: Int): Int = ((b[off].toInt() and 0xFF) shl 8) or (b[off + 1].toInt() and 0xFF)

    private fun four(b: ByteArray, off: Int) = byteArrayOf(b[off], b[off + 1], b[off + 2], b[off + 3])

    /** Standard 1's-complement checksum of a range. */
    fun checksum(bytes: ByteArray, from: Int, length: Int): Int {
        var sum = 0L
        var i = from
        var remaining = length
        while (remaining >= 2) {
            sum += ((bytes[i].toInt() and 0xFF) shl 8) or (bytes[i + 1].toInt() and 0xFF)
            i += 2
            remaining -= 2
        }
        if (remaining == 1) sum += (bytes[i].toInt() and 0xFF) shl 8
        while (sum shr 16 != 0L) sum = (sum and 0xFFFF) + (sum shr 16)
        return ((sum.toInt().inv()) and 0xFFFF)
    }
}
