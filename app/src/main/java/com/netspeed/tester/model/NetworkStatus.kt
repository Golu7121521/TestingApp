package com.netspeed.tester.model

data class NetworkStatus(
    val connectionType: String = "Checking...",
    val isConnected: Boolean = false,
    val hasInternet: Boolean = false,
    val isMetered: Boolean = false,
    val linkDownstreamKbps: Int? = null,
    val linkUpstreamKbps: Int? = null
) {
    val statusLabel: String
        get() = when {
            !isConnected -> "Disconnected"
            hasInternet -> "Online"
            else -> "Connected (No Internet)"
        }
}
