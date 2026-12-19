package com.netspeed.tester.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class NetworkState(
    val type: String,
    val connected: Boolean,
    val internet: Boolean,
    val metered: Boolean,
    val downBps: Double?,
    val upBps: Double?
) {
    companion object {
        val NONE = NetworkState("No connection", false, false, false, null, null)
    }
}

class NetworkInfoProvider(context: Context) {
    private val cm = context.applicationContext.getSystemService(ConnectivityManager::class.java)

    fun snapshot(): NetworkState {
        val net = cm.activeNetwork ?: return NetworkState.NONE
        val caps = cm.getNetworkCapabilities(net) ?: return NetworkState.NONE
        val type = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile Data"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            else -> "Other"
        }
        val down = caps.linkDownstreamBandwidthKbps
        val up = caps.linkUpstreamBandwidthKbps
        return NetworkState(
            type = type,
            connected = true,
            internet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
            metered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
            downBps = if (down > 0) down * 1000.0 / 8.0 else null,
            upBps = if (up > 0) up * 1000.0 / 8.0 else null
        )
    }

    fun observe(): Flow<NetworkState> = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { trySend(snapshot()) }
            override fun onLost(network: Network) { trySend(NetworkState.NONE) }
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                trySend(snapshot())
            }
        }
        trySend(snapshot())
        try {
            cm.registerDefaultNetworkCallback(callback)
        } catch (e: Exception) {
            // keep the initial snapshot if registration fails
        }
        awaitClose {
            try { cm.unregisterNetworkCallback(callback) } catch (_: Exception) {}
        }
    }
}
