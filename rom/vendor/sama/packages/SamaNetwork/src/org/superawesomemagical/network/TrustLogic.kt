// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import org.json.JSONArray
import org.json.JSONObject

/** Whether the Wi-Fi network the phone is on counts as trusted right now (D92). */
enum class TrustState {
    /** Not marked as trusted, or it has no password. */
    NOT_TRUSTED,
    /** Marked as trusted; its home check hasn't answered yet, so it isn't trusted yet. */
    CHECKING,
    TRUSTED,
    /** Marked as trusted, but this access point hasn't been seen before. */
    NEW_ROUTER,
    /** Marked as trusted, but the home server didn't answer, or something else did. */
    HOME_CHECK_FAILED;

    /** Marked as trusted, but not proven: the network gets the ordinary Wi-Fi rule. */
    val unproven get() = this == CHECKING || this == NEW_ROUTER || this == HOME_CHECK_FAILED
}

/** Where a home check is up to. */
enum class HomeResult { NOT_SET, RUNNING, RUNNING_KNOWN_ROUTER, PASSED, FAILED }

/** The home check: a server on the network, and the fingerprint of its certificate's key. */
data class HomeServer(val host: String, val port: Int, val pin: String) {
    /** The address as people type it: the port only when it isn't the usual one. */
    val address: String get() = when {
        port == DEFAULT_PORT -> host
        ':' in host -> "[$host]:$port"
        else -> "$host:$port"
    }

    companion object {
        const val DEFAULT_PORT = 443

        /** Reads "192.168.1.10", "nas.lan:8443", "https://nas.lan/" or "[fd00::1]:443"; null if it's none of those. */
        fun parse(text: String): Pair<String, Int>? {
            val t = text.trim().removePrefix("https://").substringBefore('/')
            val host: String
            val port: String?
            when {
                t.startsWith("[") -> {
                    host = t.substring(1).substringBefore(']', "")
                    val rest = t.substringAfter(']', "")
                    if (rest.isNotEmpty() && !rest.startsWith(":")) return null
                    port = rest.removePrefix(":").ifEmpty { null }
                }
                t.count { it == ':' } > 1 -> { host = t; port = null } // a bare IPv6 address
                else -> {
                    host = t.substringBefore(':')
                    port = if (':' in t) t.substringAfter(':') else null
                }
            }
            if (host.isEmpty() || host.any { !(it.isLetterOrDigit() || it in ".-_:%") }) return null
            val p = if (port == null) DEFAULT_PORT else port.toIntOrNull() ?: return null
            return if (p in 1..65535) host to p else null
        }
    }
}

/**
 * What's remembered about one Wi-Fi network's trust.
 *
 * @property trusted the person's answer, or null if they never said (an exception from before
 *   D92 that skips the VPN counts as trusted)
 * @property pinRouters only trust it on access points in [routers]
 * @property routers access points (BSSIDs) known to be this network's
 * @property dns Private DNS while on it: null (leave it alone), [DNS_OFF], or a provider's name
 * @property killSwitch keep the kill switch on here, if this network uses a VPN
 */
data class NetworkTrust(
    val trusted: Boolean? = null,
    val pinRouters: Boolean = false,
    val routers: Set<String> = emptySet(),
    val home: HomeServer? = null,
    val dns: String? = null,
    val killSwitch: Boolean = true,
) {
    fun toJson(): String = JSONObject().apply {
        trusted?.let { put("trusted", it) }
        put("pin", pinRouters)
        put("routers", JSONArray(routers.toList()))
        home?.let { put("home", JSONObject().put("host", it.host).put("port", it.port).put("pin", it.pin)) }
        dns?.let { put("dns", it) }
        put("kill", killSwitch)
    }.toString()

    /** Remembers an access point, dropping the oldest when there are too many. */
    fun withRouter(bssid: String) =
        if (bssid in routers) this else copy(routers = (routers + bssid).toList().takeLast(MAX_ROUTERS).toSet())

    companion object {
        const val DNS_OFF = "off"
        const val MAX_ROUTERS = 64

        fun fromJson(text: String?): NetworkTrust {
            if (text == null) return NetworkTrust()
            val o = JSONObject(text)
            val routers = o.optJSONArray("routers") ?: JSONArray()
            return NetworkTrust(
                trusted = if (o.has("trusted")) o.getBoolean("trusted") else null,
                pinRouters = o.optBoolean("pin", false),
                routers = (0 until routers.length()).map { routers.getString(it) }.toSet(),
                home = o.optJSONObject("home")?.let {
                    HomeServer(it.getString("host"), it.getInt("port"), it.getString("pin"))
                },
                dns = if (o.has("dns")) o.getString("dns") else null,
                killSwitch = o.optBoolean("kill", true),
            )
        }
    }
}

/** The trust decisions, kept free of Android so they can be tested on their own. */
object TrustLogic {
    /**
     * @param marked the person marked it as trusted (never true for Wi-Fi without a password)
     * @param bssid the access point the phone is connected to, if Android says
     */
    fun decide(marked: Boolean, trust: NetworkTrust, bssid: String?, home: HomeResult): TrustState = when {
        !marked -> TrustState.NOT_TRUSTED
        // The home check is the strongest proof, so it alone decides when it's set up.
        trust.home != null -> when (home) {
            HomeResult.PASSED, HomeResult.RUNNING_KNOWN_ROUTER -> TrustState.TRUSTED
            HomeResult.FAILED -> TrustState.HOME_CHECK_FAILED
            HomeResult.RUNNING, HomeResult.NOT_SET -> TrustState.CHECKING
        }
        trust.pinRouters && (bssid == null || bssid !in trust.routers) -> TrustState.NEW_ROUTER
        else -> TrustState.TRUSTED
    }

    /**
     * How to start a home check. Moving between a mesh network's own access points keeps the
     * trust while the check runs again; anything else waits for the answer.
     */
    fun homeStart(trust: NetworkTrust, sameNetwork: Boolean, before: TrustState, bssid: String?) = when {
        trust.home == null -> HomeResult.NOT_SET
        sameNetwork && before == TrustState.TRUSTED && bssid != null && bssid in trust.routers ->
            HomeResult.RUNNING_KNOWN_ROUTER
        else -> HomeResult.RUNNING
    }
}
