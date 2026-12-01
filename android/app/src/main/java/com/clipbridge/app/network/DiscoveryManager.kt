package com.clipbridge.app.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import com.clipbridge.app.data.DiscoveredDevice
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class DiscoveryManager(context: Context) {
    private val appContext = context.applicationContext
    private val nsdManager = appContext.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val devices = linkedMapOf<String, DiscoveredDevice>()
    private val lock = Any()
    private var executor: ExecutorService? = null
    private var listener: NsdManager.DiscoveryListener? = null
    private var multicastLock: WifiManager.MulticastLock? = null

    fun start(
        onUpdate: (List<DiscoveredDevice>) -> Unit,
        onError: (String) -> Unit,
    ) {
        stop()
        executor = Executors.newSingleThreadExecutor()
        acquireMulticastLock()
        val discoveryListener =
            object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(serviceType: String?) = Unit

                override fun onStartDiscoveryFailed(
                    serviceType: String?,
                    errorCode: Int,
                ) {
                    onError("Discovery failed to start ($errorCode)")
                }

                override fun onDiscoveryStopped(serviceType: String?) = Unit

                override fun onStopDiscoveryFailed(
                    serviceType: String?,
                    errorCode: Int,
                ) {
                    onError("Discovery failed to stop ($errorCode)")
                }

                override fun onServiceFound(service: NsdServiceInfo?) {
                    if (service == null) return
                    executor?.execute {
                        runCatching { nsdManager.resolveService(service, resolveListener(onUpdate, onError)) }
                            .onFailure { onError(it.message ?: "Resolve failed") }
                    }
                }

                override fun onServiceLost(service: NsdServiceInfo?) {
                    val key = service?.serviceName ?: return
                    val snapshot =
                        synchronized(lock) {
                            devices.remove(key)
                            devices.values.toList()
                        }
                    onUpdate(snapshot)
                }
            }
        listener = discoveryListener
        runCatching {
            nsdManager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, discoveryListener)
        }.onFailure { onError(it.message ?: "Discovery failed") }
    }

    fun stop() {
        listener?.let { current ->
            runCatching { nsdManager.stopServiceDiscovery(current) }
        }
        listener = null
        multicastLock?.let { current ->
            runCatching {
                if (current.isHeld) current.release()
            }
        }
        multicastLock = null
        executor?.shutdownNow()
        executor = null
        synchronized(lock) { devices.clear() }
    }

    private fun resolveListener(
        onUpdate: (List<DiscoveredDevice>) -> Unit,
        onError: (String) -> Unit,
    ): NsdManager.ResolveListener =
        object : NsdManager.ResolveListener {
            override fun onResolveFailed(
                service: NsdServiceInfo?,
                errorCode: Int,
            ) {
                onError("Could not resolve PC ($errorCode)")
            }

            override fun onServiceResolved(service: NsdServiceInfo?) {
                if (service == null) return
                val host = service.host?.hostAddress ?: return
                val properties = service.attributes
                val fingerprint = properties["fp"]?.decode() ?: return
                val name = properties["name"]?.decode() ?: service.serviceName
                val deviceId = properties["id"]?.decode() ?: service.serviceName
                val snapshot =
                    synchronized(lock) {
                        devices[service.serviceName] =
                            DiscoveredDevice(
                                key = service.serviceName,
                                name = name,
                                host = host,
                                port = service.port,
                                fingerprint = fingerprint,
                                deviceId = deviceId,
                            )
                        devices.values.toList()
                    }
                onUpdate(snapshot)
            }
        }

    private fun acquireMulticastLock() {
        val lock = wifiManager?.createMulticastLock("clipbridge-discovery") ?: return
        multicastLock = lock
        runCatching { lock.acquire() }
    }

    private fun ByteArray.decode(): String = String(this, Charsets.UTF_8)

    private companion object {
        const val SERVICE_TYPE = "_clipbridge._tcp."
    }
}
