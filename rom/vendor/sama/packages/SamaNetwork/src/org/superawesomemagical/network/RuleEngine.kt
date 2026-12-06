// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import android.app.AlarmManager
import android.content.ComponentName
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.TelephonyNetworkSpecifier
import android.net.VpnManager
import android.net.wifi.WifiInfo
import android.os.Handler
import android.os.HandlerThread
import android.os.UserHandle
import android.service.quicksettings.TileService
import android.telephony.SubscriptionManager
import android.util.Log

/**
 * Watches which network the phone is on (ignoring VPNs) and applies that network's rule: no VPN,
 * a built-in WireGuard profile, or a VPN app. It drives Android's own always-on VPN setting, so
 * the kill switch is the system's lockdown mode, and Settings > VPN shows what's in force.
 *
 * While a Wi-Fi network needs signing in (a hotel or café login page), VPN rules pause so the
 * login page can load, and come back by themselves once the network works.
 */
class RuleEngine(private val context: Context) {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)!!
    private val vpn = context.getSystemService(VpnManager::class.java)!!
    private val handler = Handler(HandlerThread("SamaNetworkRules").apply { start() }.looper)
    private val user = UserHandle.myUserId()

    /** The rule key of the network the phone is on ("mobile:3", "wifi:..."), or null. */
    @Volatile var networkKey: String? = null
        private set

    /** A name for that network to show people: a Wi-Fi name or a SIM's name. */
    @Volatile var networkLabel: String? = null
        private set

    /** The name of a Wi-Fi network waiting for its sign-in page, or null. */
    @Volatile var signInNetwork: String? = null
        private set

    /** A free Wi-Fi spot SAM Network is signing in to by itself (D79), or null. */
    @Volatile var spotSigningIn: String? = null
        private set

    /** Spot networks a sign-in was started for, so each connection is tried once. */
    private val spotTried = mutableSetOf<Network>()

    /** True while the WireGuard profile in use can't connect ([Tunnels.check]). */
    @Volatile var unreachable = false
        private set

    /** The WireGuard profile the current rule uses, or null. */
    @Volatile private var profile: String? = null

    private val healthCheck = Runnable { checkHealth() }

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

    // Wi-Fi networks, validated or not, to notice sign-in pages. The best network can be mobile
    // data while Wi-Fi is waiting for its login, so this is a separate watch.
    private val wifiCallback = object : ConnectivityManager.NetworkCallback(
        FLAG_INCLUDE_LOCATION_INFO) {
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            val signIn = if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)) {
                identify(caps).second
            } else {
                null
            }
            if (signIn != null) maybeSignInToSpot(network, caps)
            if (signIn != signInNetwork) {
                signInNetwork = signIn
                apply()
            }
        }

        override fun onLost(network: Network) {
            spotTried.remove(network)
            if (signInNetwork != null) {
                signInNetwork = null
                apply()
            }
        }
    }

    /** A switched-on free Wi-Fi spot showing its sign-in page: accept its terms for the person. */
    private fun maybeSignInToSpot(network: Network, caps: NetworkCapabilities) {
        val ssid = (caps.transportInfo as? WifiInfo)?.ssid?.trim('"') ?: return
        val spot = Spots.forSsid(context, ssid) ?: return
        if (!spotTried.add(network)) return
        spotSigningIn = spot.name
        Log.i(TAG, "signing in to the free Wi-Fi spot ${spot.name} ($ssid)")
        PortalSignInService.start(context, network, spot)
    }

    /** A spot sign-in finished ([SpotResultReceiver]); if it failed, the sign-in notice comes back. */
    fun spotSignInDone(ok: Boolean) = handler.post {
        spotSigningIn = null
        apply()
    }

    fun start() {
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .build()
        connectivity.registerBestMatchingNetworkCallback(request, callback, handler)
        val wifiRequest = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .build()
        connectivity.registerNetworkCallback(wifiRequest, wifiCallback, handler)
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
            val saved = info?.let { i -> WifiNetworks.saved(context).firstOrNull { it.networkId == i.networkId } }
            val name = saved?.name ?: (info?.ssid ?: "Wi-Fi").trim('"')
            (saved?.key ?: Rules.wifiKey(name)) to name
        }
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> {
            val subId = (caps.networkSpecifier as? TelephonyNetworkSpecifier)?.subscriptionId
            val sim = subId?.let { simName(it) }
            val label = sim?.let { context.getString(R.string.rule_mobile_sim, it) }
                ?: context.getString(R.string.rule_mobile)
            (subId?.let { Rules.simKey(it) } ?: Rules.MOBILE) to label
        }
        else -> null to null
    }

    /** The active SIMs as (subscription id, name). */
    fun sims(): List<Pair<Int, String>> =
        context.getSystemService(SubscriptionManager::class.java)
            ?.activeSubscriptionInfoList.orEmpty()
            .map { it.subscriptionId to (it.displayName?.toString() ?: it.carrierName?.toString() ?: "SIM") }

    private fun simName(subId: Int) = sims().firstOrNull { it.first == subId }?.second

    /** When the VPN pause on the current network ends, or null if it isn't paused. */
    fun pausedUntil(): Long? = networkKey?.let { Rules.pausedUntil(context, it) }

    /** The escape hatch: no VPN on the current network for an hour. It comes back by itself. */
    fun pauseHere() {
        val key = networkKey ?: return
        val until = System.currentTimeMillis() + PAUSE_MILLIS
        Rules.pause(context, key, until)
        context.getSystemService(AlarmManager::class.java)?.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP, until, VpnActionReceiver.pending(context, VpnActionReceiver.PAUSE_ENDED))
        apply()
    }

    fun resume() {
        Rules.resume(context)
        context.getSystemService(AlarmManager::class.java)
            ?.cancel(VpnActionReceiver.pending(context, VpnActionReceiver.PAUSE_ENDED))
        apply()
    }

    /** Starts the VPN again (WireGuard looks the server up again, too). */
    fun retry() = handler.post {
        Notices.hideUnreachable(context)
        unreachable = false
        apply()
    }

    /** Applies the current network's rule. Call after any rule or profile change. */
    fun apply() = handler.post {
        refreshTile()
        if (!Rules.engineEnabled(context)) return@post stopHealthChecks()
        val key = networkKey ?: return@post // no network: leave things as they are
        val pausedUntil = Rules.pausedUntil(context, key)
        if (pausedUntil != null) Notices.showPaused(context, networkLabel ?: "", pausedUntil)
        else Notices.hidePaused(context)
        val rule = if (pausedUntil != null) Rules.NONE else Rules.forNetwork(context, key)
        val lockdown = Rules.killSwitch(context)
        // A Wi-Fi login page: Android's sign-in app is exempt from the VPN and the kill switch
        // ([VpnExemptions]), so the page loads while protection stays on. Just tell the person.
        val signIn = signInNetwork
        if (signIn != null && rule != Rules.NONE && spotSigningIn == null) Notices.showSignIn(context, signIn)
        else Notices.hideSignIn(context)
        Log.i(TAG, "Network ${networkLabel ?: "?"}: rule $rule, kill switch $lockdown")
        when {
            rule.startsWith("wg:") && Profiles.exists(context, rule.removePrefix("wg:")) -> {
                profile = rule.removePrefix("wg:")
                setAlwaysOn(context.packageName, lockdown)
                Tunnels.up(context, rule.removePrefix("wg:")) {
                    refreshTile()
                    handler.post { startHealthChecks() }
                }
            }
            rule.startsWith("app:") -> {
                stopHealthChecks()
                Tunnels.down { refreshTile() }
                setAlwaysOn(rule.removePrefix("app:"), lockdown)
            }
            else -> {
                stopHealthChecks()
                Tunnels.down { refreshTile() }
                // Only undo an always-on VPN we set; one the person set themselves stays.
                if (Rules.managed(context)) setAlwaysOn(null, false)
            }
        }
    }

    private fun startHealthChecks() {
        handler.removeCallbacks(healthCheck)
        // It didn't even start; or it still can't connect and the notice should name this network.
        if (Tunnels.lastError != null) return setUnreachable(true, renotify = true)
        if (unreachable) setUnreachable(true, renotify = true)
        handler.postDelayed(healthCheck, FAST_CHECK_MILLIS)
    }

    private fun stopHealthChecks() {
        handler.removeCallbacks(healthCheck)
        profile = null
        setUnreachable(false)
    }

    private fun checkHealth() {
        if (Tunnels.current == null) return
        Tunnels.check { ok ->
            handler.post {
                if (ok != null) setUnreachable(!ok)
                handler.postDelayed(healthCheck, if (unreachable || ok == null) FAST_CHECK_MILLIS else SLOW_CHECK_MILLIS)
            }
        }
    }

    private fun setUnreachable(on: Boolean, renotify: Boolean = false) {
        if (on) {
            // Shown once, and again only when the network changed (renotify); a check that
            // still fails leaves it as it is.
            if (!unreachable || renotify) Notices.showUnreachable(context, profile ?: "", networkLabel ?: "")
        } else if (unreachable) {
            Notices.hideUnreachable(context)
        }
        if (on != unreachable) {
            unreachable = on
            Log.i(TAG, if (on) "VPN ${profile ?: "?"} isn't answering" else "VPN answers again")
            refreshTile()
        }
    }

    /** What Android's always-on VPN is set to right now: a package name, or null. */
    fun alwaysOnPackage(): String? = vpn.getAlwaysOnVpnPackageForUser(user)

    private fun setAlwaysOn(pkg: String?, lockdown: Boolean) {
        // [VpnExemptions] (Android Auto, the Wi-Fi sign-in app) may pass the kill switch.
        // Android ignores the list when lockdown is off.
        val allow = if (pkg != null && lockdown) VpnExemptions.PACKAGES else null
        if (vpn.getAlwaysOnVpnPackageForUser(user) == pkg &&
            vpn.isVpnLockdownEnabled(user) == lockdown &&
            vpn.getVpnLockdownAllowlist(user).orEmpty().toSet() == allow.orEmpty().toSet()) return
        if (!vpn.setAlwaysOnVpnPackageForUser(user, pkg, pkg != null && lockdown, allow)) {
            Log.w(TAG, "Android refused always-on VPN $pkg")
            return
        }
        Rules.setManaged(context, pkg != null)
    }

    private fun refreshTile() {
        TileService.requestListeningState(context, ComponentName(context, VpnTileService::class.java))
    }

    private companion object {
        const val TAG = "SamaRuleEngine"
        const val PAUSE_MILLIS = 60 * 60 * 1000L
        const val FAST_CHECK_MILLIS = 20_000L
        const val SLOW_CHECK_MILLIS = 60_000L
    }
}
