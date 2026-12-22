package com.klip.app.feature.pairing.data

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import com.klip.app.feature.pairing.domain.LaptopAddress
import com.klip.app.feature.pairing.domain.LaptopFinder
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.net.Inet4Address
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.seconds

/** Finds the daemon's `_klip._tcp` mDNS advertisement. */
class NsdLaptopFinder(context: Context) : LaptopFinder {

    private val nsd = context.getSystemService(NsdManager::class.java)

    override suspend fun find(fingerprint: String): LaptopAddress? {
        val services = Channel<NsdServiceInfo>(Channel.UNLIMITED)
        val listener = object : NsdManager.DiscoveryListener {
            override fun onServiceFound(info: NsdServiceInfo) {
                services.trySend(info)
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                services.close()
            }

            override fun onDiscoveryStarted(serviceType: String) = Unit
            override fun onDiscoveryStopped(serviceType: String) = Unit
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            override fun onServiceLost(info: NsdServiceInfo) = Unit
        }
        nsd.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        try {
            return withTimeoutOrNull(TIMEOUT) {
                // One at a time: older Android rejects concurrent resolves.
                for (service in services) {
                    val info = resolve(service) ?: continue
                    if (info.attributes["fp"]?.decodeToString() != fingerprint) continue
                    val host = ipv4Of(info) ?: continue
                    return@withTimeoutOrNull LaptopAddress(host, info.port)
                }
                null
            }
        } finally {
            // Throws if discovery never started.
            runCatching { nsd.stopServiceDiscovery(listener) }
        }
    }

    @Suppress("DEPRECATION") // The replacement needs API 34.
    private suspend fun resolve(service: NsdServiceInfo): NsdServiceInfo? =
        suspendCancellableCoroutine { cont ->
            nsd.resolveService(service, object : NsdManager.ResolveListener {
                override fun onServiceResolved(info: NsdServiceInfo) = cont.resume(info)
                override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) =
                    cont.resume(null)
            })
        }

    /** Link-local IPv6 is not usable in a URL, so only IPv4 is taken. */
    @Suppress("DEPRECATION")
    private fun ipv4Of(info: NsdServiceInfo): String? = (info.host as? Inet4Address)?.hostAddress

    private companion object {
        const val SERVICE_TYPE = "_klip._tcp"
        val TIMEOUT = 5.seconds
    }
}
