package com.kodraliu.localrock.shared.debug

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import androidx.core.content.ContextCompat
import com.kodraliu.localrock.shared.protocol.appContextOrNull

private const val TAG = "env"

internal actual fun startPlatformWatch(): () -> Unit {
    if (!DebugLog.enabled) return {}
    val ctx = appContextOrNull() ?: return {}
    val stops = mutableListOf<() -> Unit>()
    runCatching { stops += watchNetworks(ctx) }.onFailure { DebugLog.w(TAG) { "network watch failed ${it.debugBrief()}" } }
    runCatching { stops += watchAudio(ctx) }.onFailure { DebugLog.w(TAG) { "audio watch failed ${it.debugBrief()}" } }
    return { stops.forEach { runCatching(it) } }
}

private fun transports(c: NetworkCapabilities): String = listOf(
    NetworkCapabilities.TRANSPORT_WIFI to "wifi", NetworkCapabilities.TRANSPORT_CELLULAR to "cell",
    NetworkCapabilities.TRANSPORT_VPN to "vpn", NetworkCapabilities.TRANSPORT_ETHERNET to "eth",
    NetworkCapabilities.TRANSPORT_BLUETOOTH to "bt",
).filter { c.hasTransport(it.first) }.joinToString("+") { it.second }.ifEmpty { "none" }

private fun describe(c: NetworkCapabilities): String =
    "transports=${transports(c)} metered=${!c.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)} " +
        "validated=${c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)} " +
        "notVpn=${c.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)} down=${c.linkDownstreamBandwidthKbps}kbps"

private fun describe(p: LinkProperties): String {
    val mtu = if (Build.VERSION.SDK_INT >= 29) " mtu=${p.mtu}" else ""
    return "iface=${p.interfaceName}$mtu addrs=${p.linkAddresses.size} dns=${p.dnsServers.size} routes=${p.routes.size}"
}

private fun watchNetworks(ctx: Context): () -> Unit {
    val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return {}
    fun callback(label: String) = object : ConnectivityManager.NetworkCallback() {
        private val last = HashMap<Long, String>()
        override fun onAvailable(network: Network) { DebugLog.i(TAG) { "$label net=$network available" } }
        override fun onLost(network: Network) {
            last.remove(network.networkHandle)
            DebugLog.i(TAG) { "$label net=$network lost" }
        }
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            val text = describe(caps)
            // Signal-strength churn fires this often; log only real changes.
            if (last.put(network.networkHandle, text) != text) DebugLog.i(TAG) { "$label net=$network caps $text" }
        }
        override fun onLinkPropertiesChanged(network: Network, props: LinkProperties) {
            DebugLog.i(TAG) { "$label net=$network link ${describe(props)}" }
        }
    }
    val dflt = callback("default")
    val all = callback("any")
    cm.registerDefaultNetworkCallback(dflt)
    cm.registerNetworkCallback(NetworkRequest.Builder().build(), all)
    DebugLog.i(TAG) { "network watch on active=${cm.activeNetwork}" }
    return {
        cm.unregisterNetworkCallback(dflt)
        cm.unregisterNetworkCallback(all)
    }
}

private fun deviceName(d: AudioDeviceInfo?): String = d?.let { "type=${it.type} id=${it.id}" } ?: "none"

private fun watchAudio(ctx: Context): () -> Unit {
    val audio = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return {}
    val devices = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) {
            DebugLog.i(TAG) { "audio devices added ${added.joinToString { deviceName(it) }}" }
        }
        override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) {
            DebugLog.i(TAG) { "audio devices removed ${removed.joinToString { deviceName(it) }}" }
        }
    }
    audio.registerAudioDeviceCallback(devices, null)
    var modeListener: AudioManager.OnModeChangedListener? = null
    var deviceListener: AudioManager.OnCommunicationDeviceChangedListener? = null
    if (Build.VERSION.SDK_INT >= 31) {
        val executor = ContextCompat.getMainExecutor(ctx)
        modeListener = AudioManager.OnModeChangedListener { mode -> DebugLog.i(TAG) { "audio mode now $mode" } }
        deviceListener = AudioManager.OnCommunicationDeviceChangedListener { d ->
            DebugLog.i(TAG) { "communication device now ${deviceName(d)}" }
        }
        audio.addOnModeChangedListener(executor, modeListener)
        audio.addOnCommunicationDeviceChangedListener(executor, deviceListener)
    }
    DebugLog.i(TAG) { "audio watch on mode=${audio.mode} speaker=${@Suppress("DEPRECATION") audio.isSpeakerphoneOn}" }
    return {
        audio.unregisterAudioDeviceCallback(devices)
        if (Build.VERSION.SDK_INT >= 31) {
            modeListener?.let { audio.removeOnModeChangedListener(it) }
            deviceListener?.let { audio.removeOnCommunicationDeviceChangedListener(it) }
        }
    }
}
