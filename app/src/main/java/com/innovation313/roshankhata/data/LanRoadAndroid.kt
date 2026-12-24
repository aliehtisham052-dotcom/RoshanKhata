package com.innovation313.roshankhata.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.Socket

/** The phone's half of [LanRoad]: which of its networks has the shop's computer as a neighbour. */
class LanRoadAndroid(context: Context) : LanRoad.Tie {
    private val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    /** The WiFi (or cable) networks that are not already the phone's way out. A hotspot of its own is none of them. */
    @Suppress("DEPRECATION")
    private fun others(): List<Network> {
        val c = cm ?: return emptyList()
        val usual = c.activeNetwork
        return c.allNetworks.filter { n ->
            val caps = c.getNetworkCapabilities(n)
            n != usual && caps != null && !caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
                (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
        }
    }

    override fun tie(s: Socket, host: String) {
        val to = InetAddress.getByName(host).address // an address in figures: no name is asked for
        others().firstOrNull { n ->
            cm?.getLinkProperties(n)?.linkAddresses.orEmpty().any { LanRoad.neighbour(to, it.address.address, it.prefixLength) }
        }?.bindSocket(s)
    }

    override fun tie(s: DatagramSocket) { others().firstOrNull()?.bindSocket(s) }
}
