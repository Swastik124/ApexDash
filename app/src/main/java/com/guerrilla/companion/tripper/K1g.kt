package com.guerrilla.companion.tripper

import java.io.ByteArrayOutputStream

/** K1G packet helpers. Byte layouts come from the community better-dash reverse-engineering (Apache-2.0). */
object K1g {
    const val REQUEST_AUTH = "0016000200000000020100054B314720000804000101"
    const val AUTH_KEY_PREFIX = "0095000200000000020100054B3147200008000080"
    const val ACK_L2 = "0016000200000000020100054B314720000611000155"  // frame-decoded ack
    const val ACK_K2 = "0016000200000000020100054B314720000612000155"
    const val ACK_R2 = "0016000200000000020100054B314720000680000105"
    const val ACK_T2 = "0016000200000000020100054B31472000068000010A"
    const val ACK_U2 = "0016000200000000020100054B314720000680000106"
    const val ACK_V2 = "0016000200000000020100054B314720000680000107"
    const val ACK_S2 = "0016000200000000020100054B314720000680000109"
    const val ACK_J2 = "0016000200000000020100054B314720000680000122"

    /** null = hostname announce slot. */
    val BURST: List<String?> = listOf(
        "0016000200000000020100054b314720000804000101", null,
        "0018000200000000020100054b31472002060600030e3334",
        "0016000200000000020100054b3147200305570001 55".replace(" ", ""),
        "0016000200000000020100054b3147200405560001aa",
        "0016000200000000020100054b3147200506050001aa",
        "0016000200000000020100054b31472006051700 01aa".replace(" ", ""),
        "001d000200000000020100054b314720080a020008aa55000000000000",
        "0044000a00000000020100054b3147200906080001ff060300015506040001a2060f0001aa0601000101054c000113052d00020000051b0001190521000132054d000132"
    )

    fun hex(s: String): ByteArray = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
    fun toHex(b: ByteArray) = b.joinToString("") { "%02X".format(it) }

    private fun indexOfMagic(b: ByteArray): Int {
        val m = byteArrayOf(0x4B, 0x31, 0x47, 0x20)
        for (i in 0..b.size - 4) if ((0..3).all { b[i + it] == m[it] }) return i
        return -1
    }

    /** Sets the rolling sequence byte (right after "K1G ") and the 2-byte total length. */
    fun patchSeq(pkt: ByteArray, seq: Int): ByteArray {
        val b = pkt.copyOf(); val k = indexOfMagic(b)
        require(k >= 0) { "K1G marker missing" }
        b[k + 4] = seq.toByte(); b[0] = (b.size shr 8).toByte(); b[1] = b.size.toByte()
        return b
    }

    fun hostnameAnnounce(host: String): ByteArray {
        val raw = host.toByteArray().take(200).toByteArray()
        val o = ByteArrayOutputStream()
        o.write(hex("0021000200000000020100054b314720"))
        o.write(byteArrayOf(0x01, 0x06, 0x0B, 0x00, (raw.size + 1).toByte()))
        o.write(raw); o.write(0)
        val b = o.toByteArray(); b[0] = (b.size shr 8).toByte(); b[1] = b.size.toByte(); return b
    }

    /** Status heartbeat: the captured idle status packet with the phone's real battery level patched in. */
    fun heartbeat(batteryPct: Int): ByteArray {
        val b = hex(BURST.last()!!)
        val m = byteArrayOf(0x06, 0x04, 0x00, 0x01)
        for (i in 0..b.size - 5) if ((0..3).all { b[i + it] == m[it] }) { b[i + 4] = (batteryPct.coerceIn(0, 100) + 100).toByte(); break }
        return b
    }

    data class Seg(val type: Int, val sub: Int, val payload: ByteArray)

    fun parse(d: ByteArray, n: Int): List<Seg> {
        if (n < 8) return emptyList()
        val count = ((d[2].toInt() and 0xFF) shl 8) or (d[3].toInt() and 0xFF)
        val out = ArrayList<Seg>(); var off = 8
        repeat(count) {
            if (off + 4 > n) return out
            val len = ((d[off + 2].toInt() and 0xFF) shl 8) or (d[off + 3].toInt() and 0xFF)
            val end = minOf(off + 4 + len, n)
            out.add(Seg(d[off].toInt() and 0xFF, d[off + 1].toInt() and 0xFF, d.copyOfRange(off + 4, end)))
            off = end
        }
        return out
    }
}
