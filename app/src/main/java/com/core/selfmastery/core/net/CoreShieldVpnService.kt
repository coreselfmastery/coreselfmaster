package com.core.selfmastery.core.net

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import com.core.selfmastery.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicBoolean

/**
 * CORE SHIELD — the built-in VPN ad-blocker.
 *
 * How it works (and why it is honest about it):
 *  - It is a real Android VPNService, granted by the owner through the system
 *    VPN consent dialog. No third-party SDK.
 *  - It routes ONLY the phone's DNS traffic through the tunnel (no
 *    `addRoute`, so normal traffic leaves exactly as before). No bandwidth
 *    penalty, no proxy, no logging, no tracking.
 *  - Every DNS question for a known ad/tracker host (the same blocklist the
 *    in-app browser uses) is answered with 0.0.0.0 right on the device —
 *    ads and trackers stop resolving in EVERY app, not just CORE's browser.
 *  - Everything else is forwarded to Quad9 (9.9.9.9) and Cloudflare
 *    (1.1.1.1) over a protected socket (protected = outside the tunnel, so
 *    it cannot loop back).
 */
class CoreShieldVpnService : VpnService() {

    private var tun: ParcelFileDescriptor? = null
    private var loop: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopShield()
            return START_NOT_STICKY
        }
        startForegroundCompat()
        runShield()
        return START_STICKY
    }

    private fun startForegroundCompat() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 29) {
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_SHIELD,
                    "CORE Shield",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply { description = "The ad-blocking VPN service" },
            )
        }
        val open = PendingIntent.getActivity(
            this, 91, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopPi = PendingIntent.getService(
            this, 92,
            Intent(this, CoreShieldVpnService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(this, CHANNEL_SHIELD)
            .setSmallIcon(com.core.selfmastery.R.drawable.ic_stat_core)
            .setContentTitle("CORE Shield on")
            .setContentText("Ads and trackers blocked system-wide")
            .setOngoing(true)
            .setContentIntent(open)
            .addAction(0, "Stop", stopPi)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun runShield() {
        if (running.getAndSet(true)) return
        loop = scope.launch {
            var fd: ParcelFileDescriptor? = null
            try {
                fd = Builder()
                    .setSession("CORE Shield")
                    .addAddress(VPN_ADDRESS, 32)
                    .addDnsServer(VPN_DNS)
                    .setMtu(1500)
                    .setBlocking(true)
                    .establish() ?: return@launch
                tun = fd
                val input = FileInputStream(fd.fileDescriptor)
                val output = FileOutputStream(fd.fileDescriptor)
                val buf = ByteArray(32767)
                while (isActive) {
                    val n = input.read(buf)
                    if (n <= 0) continue
                    handlePacket(buf, n, output)
                }
            } catch (e: Exception) {
                // Tunnel closed or revoked — service stops quietly below.
            } finally {
                runCatching { fd?.close() }
                tun = null
                running.set(false)
                stopSelf()
            }
        }
    }

    /** One IPv4 packet from the TUN: DNS question → block or forward; other → drop. */
    private fun handlePacket(buf: ByteArray, n: Int, output: FileOutputStream) {
        val packet = buf.copyOf(n)
        val udp = IpPackets.udpInfo(packet) ?: return
        if (!IpPackets.isDnsQuery(udp)) return

        val dnsPayload = packet.copyOfRange(udp.payloadStart, packet.size)
        val name = DnsPackets.queryName(dnsPayload) ?: return
        val blocked = isBlockedHost(name)
        blockedCount.addAndGet(1) // only meaningful while the process lives; shown in Tools

        if (blocked) {
            val answer = DnsPackets.blockedAnswer(dnsPayload) ?: return
            val reply = IpPackets.buildUdp(
                srcIp = udp.dstIp, srcPort = udp.dstPort,
                dstIp = udp.srcIp, dstPort = udp.srcPort,
                payload = answer,
            )
            runCatching { output.write(reply) }
        } else {
            forward(dnsPayload, udp, output)
        }
    }

    /** Sends the question to a real resolver through a socket protected from the tunnel. */
    private fun forward(question: ByteArray, udp: IpPackets.UdpInfo, output: FileOutputStream) {
        var socket: DatagramSocket? = null
        try {
            socket = DatagramSocket()
            protect(socket) // route outside the tunnel — no loop
            socket.soTimeout = 4000
            val resolver = RESOLVERS[resolverIndex.getAndUpdate { (it + 1) % RESOLVERS.size }]
            socket.connect(InetSocketAddress(InetAddress.getByName(resolver), 53))
            socket.send(DatagramPacket(question, question.size))
            val answerBuf = ByteArray(4096)
            val answerPacket = DatagramPacket(answerBuf, answerBuf.size)
            socket.receive(answerPacket)
            val answer = answerBuf.copyOf(answerPacket.length)
            val reply = IpPackets.buildUdp(
                srcIp = udp.dstIp, srcPort = udp.dstPort,
                dstIp = udp.srcIp, dstPort = udp.srcPort,
                payload = answer,
            )
            runCatching { output.write(reply) }
        } catch (e: Exception) {
            // Dead resolver or timeout: drop silently; the app will retry.
        } finally {
            runCatching { socket?.close() }
        }
    }

    private fun stopShield() {
        scope.cancel()
        runCatching { tun?.close() }
        tun = null
        running.set(false)
        stopSelf()
    }

    override fun onRevoke() {
        // The owner revoked the VPN in system settings.
        stopShield()
    }

    override fun onDestroy() {
        runCatching { tun?.close() }
        running.set(false)
        super.onDestroy()
    }

    companion object {
        private const val ACTION_STOP = "com.core.selfmastery.shield.STOP"
        const val CHANNEL_SHIELD = "core_shield"
        private const val NOTIF_ID = 5100
        private const val VPN_ADDRESS = "10.111.0.2"
        private const val VPN_DNS = "10.111.0.1"
        private val RESOLVERS = listOf("9.9.9.9", "1.1.1.1")

        /** Process-lifetime counters (reset on app restart — never synced anywhere). */
        val running = AtomicBoolean(false)
        val blockedCount = java.util.concurrent.atomic.AtomicLong(0)
        private val resolverIndex = java.util.concurrent.atomic.AtomicInteger(0)

        fun start(context: Context) {
            val intent = Intent(context, CoreShieldVpnService::class.java)
            if (Build.VERSION.SDK_INT >= 26) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, CoreShieldVpnService::class.java).setAction(ACTION_STOP),
            )
        }

        /** True when the system VPN consent has been granted before. */
        fun prepared(context: Context): Boolean =
            VpnService.prepare(context) == null

        /** The block list — shared with the browser so one list rules both. */
        fun isBlockedHost(host: String): Boolean =
            com.core.selfmastery.feature.browser.AdBlockList.isHostBlocked(host)
    }
}
