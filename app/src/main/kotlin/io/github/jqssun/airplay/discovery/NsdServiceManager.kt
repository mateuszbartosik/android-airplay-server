package io.github.jqssun.airplay.discovery

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.util.Log
import java.text.Normalizer

data class MdnsService(val name: String, val type: String, val port: Int, val txt: Map<String, String>)

class NsdServiceManager(
    private val ctx: Context,
    // surfaces registration results in the in-app log, not only logcat
    private val onLog: (String) -> Unit = {},
) {

    private val nsdManager = ctx.getSystemService(Context.NSD_SERVICE) as NsdManager
    private var multicastLock: WifiManager.MulticastLock? = null
    private val registrations = mutableListOf<NsdManager.RegistrationListener>()

    fun acquireMulticastLock() {
        val wifi = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        multicastLock = wifi.createMulticastLock("airplay_mdns").apply {
            setReferenceCounted(false)
            acquire()
        }
    }

    fun register(services: List<MdnsService>) = services.forEach(::_register)

    private fun _register(s: MdnsService, retried: Boolean = false) {
        val info = NsdServiceInfo().apply {
            serviceName = s.name
            serviceType = s.type
            port = s.port
            s.txt.forEach { (k, v) -> setAttribute(k, v) }
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {
                Log.i(TAG, "${s.type} registered: ${info.serviceName}")
                onLog("mDNS ${s.type} registered as \"${info.serviceName}\"")
            }
            override fun onRegistrationFailed(info: NsdServiceInfo, code: Int) {
                Log.e(TAG, "${s.type} registration failed: $code")
                onLog("mDNS ${s.type} registration failed (code $code) for \"${s.name}\"")
                // some mDNS stacks reject non-ASCII names; try once more with accents stripped
                val ascii = _asciiName(s.name)
                if (!retried && ascii != s.name) {
                    onLog("mDNS ${s.type} retrying as \"$ascii\"")
                    _register(s.copy(name = ascii), retried = true)
                }
            }
            override fun onServiceUnregistered(info: NsdServiceInfo) {
                Log.i(TAG, "${s.type} unregistered")
            }
            override fun onUnregistrationFailed(info: NsdServiceInfo, code: Int) {
                Log.e(TAG, "${s.type} unregister failed: $code")
            }
        }
        nsdManager.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        synchronized(registrations) { registrations += listener }
    }

    fun release() {
        val current = synchronized(registrations) { registrations.toList().also { registrations.clear() } }
        current.forEach {
            try { nsdManager.unregisterService(it) } catch (_: Exception) {}
        }
        multicastLock?.release()
        multicastLock = null
    }

    private fun _asciiName(name: String): String =
        Normalizer.normalize(name.replace('ł', 'l').replace('Ł', 'L'), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace(Regex("[^\\x20-\\x7E]"), "")
            .ifBlank { "AirPlay" }

    companion object {
        private const val TAG = "NsdServiceManager"
    }
}
