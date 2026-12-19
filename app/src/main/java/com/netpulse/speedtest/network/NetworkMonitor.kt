package com.netpulse.speedtest.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

data class NetworkSnapshot(
    val isConnected: Boolean,
    val connectionType: String
)

class NetworkMonitor(context: Context) {

    private val connectivityManager =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    fun currentSnapshot(): NetworkSnapshot {
        val network = connectivityManager.activeNetwork
            ?: return NetworkSnapshot(isConnected = false, connectionType = "Offline")
        val caps = connectivityManager.getNetworkCapabilities(network)
            ?: return NetworkSnapshot(isConnected = false, connectionType = "Offline")

        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

        val type = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            else -> "Connected"
        }

        val isVpnActive = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        val displayType = if (isVpnActive && type != "VPN") "$type (VPN)" else type

        return NetworkSnapshot(
            isConnected = hasInternet || caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
            connectionType = if (hasInternet || caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                displayType
            } else {
                "Offline"
            }
        )
    }

    fun observeNetwork(): Flow<NetworkSnapshot> = callbackFlow {
        trySend(currentSnapshot())

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(currentSnapshot())
            }

            override fun onLost(network: Network) {
                trySend(currentSnapshot())
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) {
                trySend(currentSnapshot())
            }
        }

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        runCatching {
            connectivityManager.registerNetworkCallback(request, callback)
        }

        awaitClose {
            runCatching {
                connectivityManager.unregisterNetworkCallback(callback)
            }
        }
    }.distinctUntilChanged()
}
