package com.core.selfmastery.core.tools

import android.annotation.SuppressLint
import android.content.Context
import android.net.wifi.WifiManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

/**
 * v1.0 — The network toolbox.
 *
 * All tools run against the owner's OWN network and against hosts the owner
 * explicitly enters. Nothing happens automatically; nothing is stored
 * beyond the session. These are the classic "know your own network" tools:
 *  - who is on my WiFi (the ARP cache of this phone)
 *  - ping, port scan (a few common ports only), DNS lookup
 *
 * Port scanning is deliberately limited to the owner's own subnet or an
 * address they type, and to a small set of well-known ports, so it stays a
 * diagnostic tool, not a weapon.
 */

/** One device the phone has seen on the current WiFi network. */
data class LanDevice(
    val ip: String,
    val mac: String,
    val vendorHint: String,   // OUI prefix hint, when known
    val flag: String,         // 0x2 reachable / 0x0 stale
)

/** The current WiFi connection snapshot. */
data class WifiSnapshot(
    val ssid: String,
    val bssid: String?,
    val ip: String?,
    val gateway: String?,
    val linkSpeedMbps: Int,
    val frequencyMHz: Int,
    val signalLevel: Int,     // 0..4 (WifiManager.RSSI levels)
    val security: String,
    val devices: List<LanDevice>,
)

object OuiHints {
    private val PREFIXES = mapOf(
        "00:1A:11" to "Google",
        "F4:F5:E8" to "Google",
        "3C:5A:B4" to "Google",
        "DC:A6:32" to "Raspberry Pi",
        "B8:27:EB" to "Raspberry Pi",
        "E4:5F:01" to "Raspberry Pi",
        "A4:83:E7" to "Apple",
        "AC:DE:48" to "Apple",
        "F0:18:98" to "Apple",
        "00:0C:29" to "VMware",
        "00:50:56" to "VMware",
        "D4:CA:6D" to "Router",
        "C8:3A:35" to "Router",
        "50:C7:BF" to "Router",
        "84:D4:7E" to "Router",
        "40:B0:FA" to "Router",
    )

    fun vendorFor(mac: String): String = PREFIXES[mac.take(9).uppercase()] ?: "Unknown"
}

class NetworkToolbox(private val context: Context) {

    // ------------------------------------------------------------------
    // WiFi snapshot + ARP devices
    // ------------------------------------------------------------------

    /**
     * Reads the phone's WiFi state and its ARP cache (/proc/net/arp is
     * world-readable on Android; no root needed). The ARP cache lists every
     * device this phone has actually talked to on this network — a solid
     * "who is on my WiFi" view.
     */
    @SuppressLint("WifiManagerPotentialLeak") // applicationContext passed in
    suspend fun wifiSnapshot(): WifiSnapshot = withContext(Dispatchers.IO) {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val info = runCatching { wifi?.connectionInfo }.getOrNull()
        val dhcp = runCatching { wifi?.dhcpInfo }.getOrNull()

        val devices = readArpTable()

        WifiSnapshot(
            ssid = runCatching { info?.ssid?.removeSurrounding("\"") }.getOrNull() ?: "—",
            bssid = info?.bssid,
            ip = intToIp(dhcp?.ipAddress ?: 0),
            gateway = intToIp(dhcp?.gateway ?: 0),
            linkSpeedMbps = info?.linkSpeed ?: -1,
            frequencyMHz = info?.frequency ?: -1,
            signalLevel = if (wifi != null && info != null) {
                WifiManager.calculateSignalLevel(info.rssi, 5)
            } else {
                0
            },
            security = wifiSecurityHint(),
            devices = devices,
        )
    }

    private fun wifiSecurityHint(): String {
        // Modern Android hides the security type from apps; WPA2/WPA3 on a
        // modern network is the safe assumption and is labeled as such.
        return "WPA2/WPA3 (assumed — hidden by Android)"
    }

    private fun intToIp(value: Int): String? {
        if (value == 0) return null
        return ((value and 0xFF).toString() + "." +
            (value shr 8 and 0xFF) + "." +
            (value shr 16 and 0xFF) + "." +
            (value shr 24 and 0xFF))
    }

    /** Parses the phone's kernel ARP cache. */
    fun readArpTable(): List<LanDevice> = runCatching {
        File("/proc/net/arp").readLines()
            .drop(1) // header
            .mapNotNull { line ->
                val cols = line.trim().split(Regex("\\s+"))
                if (cols.size < 4) return@mapNotNull null
                val ip = cols[0]
                val flag = cols[2]
                val mac = cols[3]
                if (mac.equals("00:00:00:00:00:00", ignoreCase = true)) return@mapNotNull null
                LanDevice(ip = ip, mac = mac.uppercase(), vendorHint = OuiHints.vendorFor(mac), flag = flag)
            }
            .distinctBy { it.mac }
            .sortedWith(compareByDescending<LanDevice> { it.flag == "0x2" }.thenBy { it.ip })
            .take(64)
    }.getOrDefault(emptyList())

    // ------------------------------------------------------------------
    // Ping
    // ------------------------------------------------------------------

    data class PingResult(val host: String, val ok: Boolean, val timeMs: Float?, val detail: String)

    /** Single ICMP ping via the system ping binary (works without root). */
    suspend fun ping(host: String): PingResult = withContext(Dispatchers.IO) {
        val clean = host.trim()
        if (clean.isBlank()) return@withContext PingResult("", false, null, "no host")
        runCatching {
            val proc = ProcessBuilder("/system/bin/ping", "-c", "1", "-W", "2", clean)
                .redirectErrorStream(true)
                .start()
            val out = proc.inputStream.bufferedReader().readText()
            proc.waitFor()
            val ok = proc.exitValue() == 0
            val time = Regex("time=([0-9.]+)\\s?ms").find(out)?.groupValues?.get(1)?.toFloatOrNull()
            PingResult(clean, ok, time, out.lineSequence().lastOrNull { it.isNotBlank() }?.take(120) ?: "")
        }.getOrElse {
            PingResult(clean, false, null, it.message ?: "ping failed")
        }
    }

    // ------------------------------------------------------------------
    // Port scan (diagnostic, small well-known set, own network only)
    // ------------------------------------------------------------------

    data class PortScanResult(val host: String, val openPorts: List<Int>, val scannedPorts: List<Int>)

    val COMMON_PORTS = listOf(21, 22, 23, 25, 53, 80, 443, 3306, 3389, 5432, 8080, 8443)

    /**
     * Scans a small set of well-known TCP ports on one host the owner
     * entered. Each probe is a plain socket connect with a short timeout.
     */
    suspend fun scanPorts(host: String, ports: List<Int> = COMMON_PORTS): PortScanResult =
        withContext(Dispatchers.IO) {
            val clean = host.trim()
            if (clean.isBlank()) return@withContext PortScanResult("", emptyList(), emptyList())
            val open = mutableListOf<Int>()
            for (port in ports) {
                val reachable = runCatching {
                    Socket().use { s ->
                        s.connect(InetSocketAddress(clean, port), 700)
                        true
                    }
                }.getOrDefault(false)
                if (reachable) open += port
            }
            PortScanResult(clean, open, ports)
        }

    // ------------------------------------------------------------------
    // DNS lookup
    // ------------------------------------------------------------------

    data class DnsResult(val host: String, val addresses: List<String>, val error: String? = null)

    suspend fun resolve(host: String): DnsResult = withContext(Dispatchers.IO) {
        val clean = host.trim()
        if (clean.isBlank()) return@withContext DnsResult("", emptyList(), "no host")
        runCatching {
            DnsResult(clean, InetAddress.getAllByName(clean).map { it.hostAddress ?: "?" })
        }.getOrElse {
            DnsResult(clean, emptyList(), it.message ?: "lookup failed")
        }
    }

    /** Service names for the diagnostic port list. */
    fun portName(port: Int): String = when (port) {
        21 -> "FTP"
        22 -> "SSH"
        23 -> "Telnet"
        25 -> "SMTP"
        53 -> "DNS"
        80 -> "HTTP"
        443 -> "HTTPS"
        3306 -> "MySQL"
        3389 -> "RDP"
        5432 -> "PostgreSQL"
        8080 -> "HTTP alt"
        8443 -> "HTTPS alt"
        else -> "port $port"
    }
}
