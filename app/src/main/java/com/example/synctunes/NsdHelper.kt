package com.example.synctunes

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.Looper
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Collections

data class FoundDevice(val name: String, val address: String, val isSelf: Boolean)

/** Returns this phone's IPv4 addresses (non-loopback). */
fun localIpv4Addresses(): List<String> = try {
    Collections.list(NetworkInterface.getNetworkInterfaces())
        .flatMap { Collections.list(it.inetAddresses) }
        .filterIsInstance<Inet4Address>()
        .filter { !it.isLoopbackAddress }
        .mapNotNull { it.hostAddress }
} catch (e: Exception) {
    emptyList()
}

/**
 * Advertises this phone as a host and discovers other hosts on the local network
 * using mDNS / DNS-SD (Android NSD).
 */
class NsdHelper(
    context: Context,
    private val onDevicesChanged: (List<FoundDevice>) -> Unit,
    private val onScanState: (Boolean) -> Unit
) {
    companion object {
        const val SERVICE_TYPE = "_synctunes._tcp."
    }

    private val main = Handler(Looper.getMainLooper())
    private val nsd = context.applicationContext.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

    private val devices = LinkedHashMap<String, FoundDevice>()
    private val resolveQueue = ArrayDeque<NsdServiceInfo>()
    private var resolving = false
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    private var localIps: Set<String> = emptySet()

    fun startScan() {
        stopScan()
        localIps = (localIpv4Addresses() + "127.0.0.1").toSet()
        devices.clear()
        resolveQueue.clear()
        onDevicesChanged(emptyList())
        acquireMulticast()

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) {}
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                main.post { onScanState(false) }
            }
            override fun onServiceFound(info: NsdServiceInfo) {
                if (!info.serviceType.contains("synctunes")) return
                main.post { enqueueResolve(info) }
            }
            override fun onServiceLost(info: NsdServiceInfo) {}
        }

        discoveryListener = listener
        try {
            nsd.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
            onScanState(true)
        } catch (e: Exception) {
            onScanState(false)
        }
    }

    fun registerHost(servicePort: Int, name: String) {
        unregisterHost()
        val info = NsdServiceInfo().apply {
            serviceName = name
            serviceType = SERVICE_TYPE
            setPort(servicePort)
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {}
            override fun onRegistrationFailed(info: NsdServiceInfo, errorCode: Int) {}
            override fun onServiceUnregistered(info: NsdServiceInfo) {}
            override fun onUnregistrationFailed(info: NsdServiceInfo, errorCode: Int) {}
        }
        registrationListener = listener
        try {
            nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (_: Exception) {
        }
    }

    fun unregisterHost() {
        registrationListener?.let {
            try { nsd.unregisterService(it) } catch (_: Exception) {}
        }
        registrationListener = null
    }

    fun release() {
        stopScan()
        unregisterHost()
        multicastLock?.let { if (it.isHeld) it.release() }
        multicastLock = null
    }

    private fun stopScan() {
        discoveryListener?.let {
            try { nsd.stopServiceDiscovery(it) } catch (_: Exception) {}
        }
        discoveryListener = null
    }

    private fun acquireMulticast() {
        if (multicastLock == null) {
            multicastLock = wifi.createMulticastLock("synctunes-nsd").apply { setReferenceCounted(false) }
        }
        if (multicastLock?.isHeld == false) multicastLock?.acquire()
    }

    // NSD allows only one resolve at a time on many devices, so resolve sequentially.
    private fun enqueueResolve(info: NsdServiceInfo) {
        resolveQueue.addLast(info)
        resolveNext()
    }

    private fun resolveNext() {
        if (resolving) return
        val next = resolveQueue.removeFirstOrNull() ?: return
        resolving = true
        try {
            nsd.resolveService(next, object : NsdManager.ResolveListener {
                override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {
                    main.post { finishResolve() }
                }

                override fun onServiceResolved(info: NsdServiceInfo) {
                    val ip = (info.host as? Inet4Address)?.hostAddress
                    main.post {
                        if (ip != null) {
                            devices[ip] = FoundDevice(info.serviceName, ip, ip in localIps)
                            onDevicesChanged(devices.values.toList())
                        }
                        finishResolve()
                    }
                }
            })
        } catch (e: Exception) {
            finishResolve()
        }
    }

    private fun finishResolve() {
        resolving = false
        resolveNext()
    }
}
