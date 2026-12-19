package com.guerrilla.companion.tripper

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiNetworkSpecifier
import android.os.BatteryManager
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import java.math.BigInteger
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.security.KeyFactory
import java.security.SecureRandom
import java.security.spec.RSAPublicKeySpec
import java.util.concurrent.atomic.AtomicInteger
import javax.crypto.Cipher

enum class LinkState { IDLE, JOINING_WIFI, WAITING_FOR_DASH, AUTHENTICATING, CONNECTED, FAILED }

/** EXPERIMENTAL link test: join dash Wi-Fi, authenticate, keep the session alive. No video yet. */
class TripperLink(private val app: Application) {
    val state = MutableStateFlow(LinkState.IDLE)
    val log = MutableStateFlow(emptyList<String>())

    private val cm = app.getSystemService(ConnectivityManager::class.java)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var callback: ConnectivityManager.NetworkCallback? = null
    private var job: Job? = null
    private var socket: DatagramSocket? = null
    private val seq = AtomicInteger(0)

    private fun say(s: String) { log.value = (log.value + s).takeLast(200) }

    fun connect(ssid: String, pass: String, ip: String, port: Int) {
        disconnect(); log.value = emptyList(); state.value = LinkState.JOINING_WIFI
        say("Requesting Wi-Fi '$ssid'. Android will show a system prompt.")
        val spec = WifiNetworkSpecifier.Builder().setSsid(ssid).setWpa2Passphrase(pass).build()
        val req = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).setNetworkSpecifier(spec).build()
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { say("Wi-Fi joined."); startSession(network, ssid, ip, port) }
            override fun onUnavailable() { say("Could not join the dash Wi-Fi (not found, wrong password, or declined)."); state.value = LinkState.FAILED }
            override fun onLost(network: Network) { say("Wi-Fi lost."); job?.cancel(); state.value = LinkState.FAILED }
        }
        callback = cb
        cm.requestNetwork(req, cb, 30_000)
    }

    fun disconnect() {
        job?.cancel(); job = null
        try { socket?.close() } catch (e: Exception) { }
        socket = null
        callback?.let { try { cm.unregisterNetworkCallback(it) } catch (e: Exception) { } }
        callback = null
        if (state.value != LinkState.FAILED) state.value = LinkState.IDLE
    }

    private fun battery(): Int {
        val i: Intent? = app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val l = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1; val s = i?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        return if (l < 0 || s <= 0) 50 else l * 100 / s
    }

    private fun startSession(network: Network, ssid: String, ip: String, port: Int) {
        job?.cancel()
        job = scope.launch {
            try {
                val sock = DatagramSocket(null); socket = sock
                network.bindSocket(sock)
                sock.reuseAddress = true; sock.bind(InetSocketAddress(2002)); sock.soTimeout = 500
                val dest = InetSocketAddress(InetAddress.getByName(ip), port)
                seq.set(0)
                fun send(p: ByteArray) { val b = K1g.patchSeq(p, seq.getAndIncrement() and 0xFF); sock.send(DatagramPacket(b, b.size, dest)) }
                state.value = LinkState.WAITING_FOR_DASH
                say("Sending hello to $ip:$port (listening on UDP 2002).")
                for (h in K1g.BURST) { send(if (h == null) K1g.hostnameAnnounce("Android") else K1g.hex(h)); delay(60) }

                var mod: ByteArray? = null; var exp: ByteArray? = null; var keySent = false; var retries = 0
                val buf = ByteArray(2048); var lastBeat = 0L; val started = System.currentTimeMillis()
                while (isActive) {
                    val now = System.currentTimeMillis()
                    if (now - lastBeat >= 1000) { send(K1g.heartbeat(battery())); lastBeat = now }
                    if (state.value != LinkState.CONNECTED && now - started > 20_000) { say("Timed out waiting for the dash. Check Digital mode, port and password."); state.value = LinkState.FAILED; break }
                    val pkt = DatagramPacket(buf, buf.size)
                    try { sock.receive(pkt) } catch (e: java.net.SocketTimeoutException) { continue }
                    for (s in K1g.parse(buf, pkt.length)) {
                        when {
                            s.type == 0x07 && s.sub == 0x00 -> { mod = s.payload; say("Dash sent its public key (${s.payload.size} B).") }
                            s.type == 0x07 && s.sub == 0x03 -> { exp = s.payload; say("Dash sent exponent.") }
                            s.type == 0x07 && s.sub == 0x01 -> {
                                if (s.payload.firstOrNull()?.toInt() == 1) { say("Authenticated."); state.value = LinkState.CONNECTED }
                                else if (++retries <= 5) { say("Auth refused, retry $retries."); mod = null; exp = null; keySent = false; send(K1g.hex(K1g.REQUEST_AUTH)) }
                                else { say("Auth failed after retries."); state.value = LinkState.FAILED }
                            }
                            s.type == 0x09 -> ack(s)?.let { send(K1g.hex(it)) }
                            else -> say("RX ${"%02X".format(s.type)}.${"%02X".format(s.sub)} len=${s.payload.size}")
                        }
                    }
                    if (!keySent && mod != null && exp != null) {
                        keySent = true; state.value = LinkState.AUTHENTICATING
                        val key = ByteArray(32).also { SecureRandom().nextBytes(it) }
                        val pub = KeyFactory.getInstance("RSA").generatePublic(RSAPublicKeySpec(BigInteger(1, mod), BigInteger(1, exp)))
                        val ct = Cipher.getInstance("RSA/ECB/PKCS1Padding").run { init(Cipher.ENCRYPT_MODE, pub); doFinal(ssid.toByteArray() + key) }
                        if (ct.size != 128) { say("Unexpected key size ${ct.size}; stopping."); state.value = LinkState.FAILED; break }
                        send(K1g.hex(K1g.AUTH_KEY_PREFIX) + ct); say("Sent session key.")
                    }
                }
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) { say("Error: ${e.message}"); state.value = LinkState.FAILED }
        }
    }

    /** Acks the official app sends back for dash 09-segments. Returns hex to send, or null. */
    private fun ack(s: K1g.Seg): String? {
        val v = s.payload.firstOrNull()?.toInt()?.and(0xFF) ?: return null
        return when (s.sub) {
            0x06 -> if (v == 0x55) K1g.ACK_L2 else null
            0x04 -> if (v == 0x55) K1g.ACK_K2 else null
            0x0A -> if (v == 0x55) K1g.ACK_T2 else null
            0x00 -> when (v) { 0x06 -> K1g.ACK_U2; 0x07 -> K1g.ACK_V2; 0x09 -> K1g.ACK_S2; 0x05 -> K1g.ACK_R2; 0x0A -> K1g.ACK_T2; 0x22 -> K1g.ACK_J2; else -> null }
            else -> null
        }
    }
}
