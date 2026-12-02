package com.core.selfmastery

import com.core.selfmastery.core.net.DnsPackets
import com.core.selfmastery.core.net.IpPackets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The pure DNS/IPv4 packet surgery the CORE Shield VPN depends on.
 */
class DnsPacketsTest {

    /** Hand-built DNS query for a name (A IN). */
    private fun dnsQuery(name: String = "a.ads.example.com"): ByteArray {
        val qname = name.split(".").joinToString("") { label ->
            val prefix = "%02x".format(label.length)
            var body = ""
            label.forEach { body += "%02x".format(it.code) }
            prefix + body
        } + "00"
        val hex = "abcd" +      // id
            "0100" +            // flags: RD
            "0001" +            // QDCOUNT
            "0000" +            // ANCOUNT
            "0000" +            // NSCOUNT
            "0000" +            // ARCOUNT
            qname +
            "0001" +            // TYPE A
            "0001"              // CLASS IN
        return hexToBytes(hex)
    }

    private fun hexToBytes(hex: String): ByteArray =
        hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    @Test
    fun `reads the queried hostname`() {
        val name = DnsPackets.queryName(dnsQuery())
        assertEquals("a.ads.example.com", name)
    }

    @Test
    fun `rejects garbage`() {
        assertNull(DnsPackets.queryName(ByteArray(10)))
        assertNull(DnsPackets.queryName("not a dns packet at all".toByteArray()))
    }

    @Test
    fun `blocked answer is a valid refusal`() {
        val query = dnsQuery("doubleclick.net")
        val answer = DnsPackets.blockedAnswer(query)
        assertNotNull(answer)
        // QR bit set (it is a response).
        assertEquals(0x80, answer!![2].toInt() and 0x80)
        // ANCOUNT = 1.
        val ancount = ((answer[6].toInt() and 0xFF) shl 8) or (answer[7].toInt() and 0xFF)
        assertEquals(1, ancount)
        // Ends with the 0.0.0.0 A record rdata.
        assertEquals(0, answer[answer.size - 4].toInt())
        assertEquals(0, answer[answer.size - 1].toInt())
        // The question is echoed verbatim inside the answer.
        assertEquals(query.copyOfRange(12, 33).joinToString(), answer.copyOfRange(12, 33).joinToString())
    }

    @Test
    fun `udp info round trip`() {
        val payload = dnsQuery()
        val packet = IpPackets.buildUdp(
            srcIp = byteArrayOf(10, 111, 0, 2), srcPort = 44444,
            dstIp = byteArrayOf(10, 111, 0, 1), dstPort = 53,
            payload = payload,
        )
        val info = IpPackets.udpInfo(packet)
        assertNotNull(info)
        info!!
        assertEquals(53, info.dstPort)
        assertEquals(44444, info.srcPort)
        assertTrue(IpPackets.isDnsQuery(info))
        assertEquals(
            "a.ads.example.com",
            DnsPackets.queryName(packet.copyOfRange(info.payloadStart, packet.size)),
        )
    }

    @Test
    fun `udp info ignores non-dns and junk`() {
        assertNull(IpPackets.udpInfo(ByteArray(8)))
        val packet = IpPackets.buildUdp(
            srcIp = byteArrayOf(1, 1, 1, 1), srcPort = 53,
            dstIp = byteArrayOf(2, 2, 2, 2), dstPort = 80,
            payload = ByteArray(20),
        )
        val info = IpPackets.udpInfo(packet)
        assertNotNull(info)
        assertTrue(!IpPackets.isDnsQuery(info!!))
    }
}
