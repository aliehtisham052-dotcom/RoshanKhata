package com.innovation313.roshankhata.data

import java.net.DatagramSocket
import java.net.Socket

/**
 * The road to a device on the shop's own WiFi (23 Dec 2026, BC-3013). A router with no internet (no package, a captive
 * page) is common in a shop, and the phone's mobile data is on: Android then sends everything by mobile data, the computer
 * two steps away was "not answering", and it asked whether both are on the same WiFi, which they were. The phone sets
 * [tie], which ties a socket for a neighbour's address to the WiFi itself; a computer needs none.
 */
object LanRoad {
    interface Tie { fun tie(s: Socket, host: String); fun tie(s: DatagramSocket) }

    @Volatile var tie: Tie? = null

    /** A socket for [host], on the network that has it as a neighbour. One that cannot be tied goes the usual way. */
    fun socket(host: String): Socket {
        val by = tie ?: return Socket()
        val s = Socket()
        return try { by.tie(s, host); s } catch (e: Exception) { runCatching { s.close() }; Socket() }
    }

    fun datagram(): DatagramSocket {
        val by = tie ?: return DatagramSocket()
        val s = DatagramSocket()
        return try { by.tie(s); s } catch (e: Exception) { runCatching { s.close() }; DatagramSocket() }
    }

    /** Whether [host] is a neighbour of a device that is [own] with [prefix] network bits. */
    fun neighbour(host: ByteArray, own: ByteArray, prefix: Int): Boolean {
        if (host.size != own.size || prefix <= 0 || prefix > own.size * 8) return false
        for (i in 0 until prefix) {
            val bit = 0x80 shr (i % 8)
            if ((host[i / 8].toInt() and bit) != (own[i / 8].toInt() and bit)) return false
        }
        return true
    }
}
