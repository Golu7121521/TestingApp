package com.netspeed.tester.engine

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.netspeed.tester.model.NetworkStatus
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

class NetworkMonitor(context: Context) {

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    fun observeNetworkStatus(): Flow<NetworkStatus> = callbackFlow {
        fun readCurrentStatus(): NetworkStatus {
            val activeNetwork = connectivityManager.activeNetwork
                ?: return NetworkStatus(
                    connectionType = "Offline",
                    isConnected = false,
                    hasInternet = false
                )
            val caps = connectivityManager.getNetworkCapabilities(activeNetwork)
                ?: return NetworkStatus(
                    connectionType = "Offline",
                    isConnected = false,
                    hasInternet = false
                )

            val connectionType = when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile Data"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
                else -> "Other Network"
            }

            val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            val isMetered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)

            val downKbps = caps.linkDownstreamBandwidthKbps.takeIf { it > 0 }
            val upKbps = caps.linkUpstreamBandwidthKbps.takeIf { it > 0 }

            return NetworkStatus(
                connectionType = connectionType,
                isConnected = true,
                hasInternet = hasInternet,
                isMetered = isMetered,
                linkDownstreamKbps = downKbps,
                linkUpstreamKbps = upKbps
            )
        }

        trySend(readCurrentStatus())

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(readCurrentStatus())
            }

            override fun onLost(network: Network) {
                trySend(readCurrentStatus())
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) {
                trySend(readCurrentStatus())
            }
        }

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        connectivityManager.registerNetworkCallback(request, callback)

        awaitClose {
            try {
                connectivityManager.unregisterNetworkCallback(callback)
            } catch (_: Exception) {
                // Already unregistered
            }
        }
    }.distinctUntilChanged()
}
