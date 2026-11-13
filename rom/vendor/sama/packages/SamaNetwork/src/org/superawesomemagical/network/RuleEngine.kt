// Copyright (C) 2026 SuperAwesomeMagicalAndroid
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.VpnManager
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.HandlerThread
import android.os.UserHandle
import android.util.Log

/**
 * Watches which network the phone is on (ignoring VPNs) and applies that network's rule: no VPN,
 * a built-in WireGuard profile, or a VPN app. It drives Android's own always-on VPN setting, so
 * the kill switch is the system's lockdown mode, and Settings > VPN shows what's in force.
 */
class RuleEngine(private val context: Context) {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)!!
    private val wifi = context.getSystemService(WifiManager::class.java)!!
    private val vpn = context.getSystemService(VpnManager::class.java)!!
    private val handler = Handler(HandlerThread("SamaNetworkRules").apply { start() }.looper)
    private val user = UserHandle.myUserId()

    /** The rule key of the network the phone is on ("mobile", "wifi:..."), or null. */
    @Volatile var networkKey: String? = null
        private set

    /** A name for that network to show people: a Wi-Fi name or "Mobile data". */
    @Volatile var networkLabel: String? = null
        private set

    // FLAG_INCLUDE_LOCATION_INFO: without it Android hides the Wi-Fi network's name and id from
    // callbacks, so per-network rules couldn't match. NETWORK_SETTINGS lets us see them without
    // asking for location.
    private val callback = object : ConnectivityManager.NetworkCallback(
        FLAG_INCLUDE_LOCATION_INFO) {
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            onNetwork(caps)
        }

        override fun onLost(network: Network) = onNetwork(null)
    }

    fun start() {
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .build()
        connectivity.registerBestMatchingNetworkCallback(request, callback, handler)
    }

    private fun onNetwork(caps: NetworkCapabilities?) {
        val (key, label) = identify(caps)
        if (key == networkKey) return
        networkKey = key
        networkLabel = label
        apply()
    }

    private fun identify(caps: NetworkCapabilities?): Pair<String?, String?> = when {
        caps == null -> null to null
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> {
            val info = caps.transportInfo as? WifiInfo
            @Suppress("DEPRECATION")
            val config = info?.let { i -> wifi.configuredNetworks?.firstOrNull { it.networkId == i.networkId } }
            @Suppress("DEPRECATION")
            val name = (config?.SSID ?: info?.ssid ?: "Wi-Fi").trim('"')
            Rules.wifiKey(config?.key ?: name) to name
        }
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ->
            Rules.MOBILE to context.getString(R.string.rule_mobile)
        else -> null to null
    }

    /** Applies the current network's rule. Call after any rule or profile change. */
    fun apply() = handler.post {
        if (!Rules.engineEnabled(context)) return@post
        val key = networkKey ?: return@post // no network: leave things as they are
        val rule = Rules.forNetwork(context, key)
        val lockdown = Rules.killSwitch(context)
        Log.i(TAG, "Network ${networkLabel ?: "?"}: rule $rule, kill switch $lockdown")
        when {
            rule.startsWith("wg:") && Profiles.exists(context, rule.removePrefix("wg:")) -> {
                setAlwaysOn(context.packageName, lockdown)
                Tunnels.up(context, rule.removePrefix("wg:"))
            }
            rule.startsWith("app:") -> {
                Tunnels.down()
                setAlwaysOn(rule.removePrefix("app:"), lockdown)
            }
            else -> {
                Tunnels.down()
                // Only undo an always-on VPN we set; one the person set themselves stays.
                if (Rules.managed(context)) setAlwaysOn(null, false)
            }
        }
    }

    /** What Android's always-on VPN is set to right now: a package name, or null. */
    fun alwaysOnPackage(): String? = vpn.getAlwaysOnVpnPackageForUser(user)

    private fun setAlwaysOn(pkg: String?, lockdown: Boolean) {
        if (vpn.getAlwaysOnVpnPackageForUser(user) == pkg &&
            vpn.isVpnLockdownEnabled(user) == lockdown) return
        if (!vpn.setAlwaysOnVpnPackageForUser(user, pkg, pkg != null && lockdown, null)) {
            Log.w(TAG, "Android refused always-on VPN $pkg")
            return
        }
        Rules.setManaged(context, pkg != null)
    }

    private companion object {
        const val TAG = "SamaRuleEngine"
    }
}
