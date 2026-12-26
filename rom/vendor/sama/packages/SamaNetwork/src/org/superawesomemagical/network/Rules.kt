// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import android.content.Context

/**
 * Which VPN each network uses. A rule is "none", "wg:<profile>" (a built-in WireGuard profile)
 * or "app:<package>" (any VPN app). Keys: [MOBILE] (any SIM), "mobile:<subscription id>" (one
 * SIM), [ROAMING], [WIFI_DEFAULT], and "wifi:<network key>" for one saved Wi-Fi network (the key
 * includes the security type, so a look-alike open network with the same name doesn't match).
 */
object Rules {
    const val MOBILE = "mobile"
    /** Any SIM while roaming. Not set: roaming follows the SIM's own rule. */
    const val ROAMING = "roaming"
    const val WIFI_DEFAULT = "wifi_default"
    const val NONE = "none"
    private const val ENGINE = "engine_enabled"
    private const val KILL_SWITCH = "kill_switch"
    private const val MANAGED = "managed_always_on"
    private const val PAUSED_NETWORK = "paused_network"
    private const val PAUSED_UNTIL = "paused_until"

    /** How long "Pause for 1 hour" lasts. */
    const val PAUSE_MILLIS = 60 * 60 * 1000L

    private fun prefs(context: Context) =
        context.createDeviceProtectedStorageContext().getSharedPreferences("rules", 0)

    fun wifiKey(networkKey: String) = "wifi:$networkKey"

    fun simKey(subscriptionId: Int) = "mobile:$subscriptionId"

    fun get(context: Context, key: String): String =
        prefs(context).getString(key, null) ?: NONE

    /**
     * A network's own rule if it has one; otherwise the rule for other Wi-Fi networks (Wi-Fi) or
     * for mobile data (a SIM).
     */
    fun forNetwork(context: Context, key: String): String =
        prefs(context).getString(key, null) ?: when {
            key.startsWith("wifi:") -> get(context, WIFI_DEFAULT)
            key.startsWith("mobile:") -> get(context, MOBILE)
            else -> NONE
        }

    /** The Wi-Fi networks that have their own rule. */
    fun wifiKeys(context: Context): Set<String> =
        prefs(context).all.keys.filter { it.startsWith("wifi:") }.toSet()

    fun hasOwnRule(context: Context, key: String) = prefs(context).contains(key)

    /**
     * Keeps one rule for a Wi-Fi network that was listed under several keys ([WifiNetworks]):
     * [key]'s own rule if it has one, otherwise the first of [others] that has one.
     */
    fun fold(context: Context, key: String, others: List<String>) {
        val p = prefs(context)
        val found = others.filter { p.contains(it) }
        if (found.isEmpty()) return
        p.edit().apply {
            if (!p.contains(key)) putString(key, p.getString(found.first(), NONE))
            found.forEach { remove(it) }
        }.apply()
    }

    fun set(context: Context, key: String, rule: String?) {
        prefs(context).edit().apply { if (rule == null) remove(key) else putString(key, rule) }
            .apply()
    }

    /** Rules that use this profile go back to "no VPN" (when the profile is deleted). */
    fun forgetProfile(context: Context, profile: String) {
        val p = prefs(context)
        // Having no VPN because its profile is gone doesn't make a network trusted (D92).
        wifiKeys(context).filter { p.getString(it, null) == "wg:$profile" && Trust.get(context, it).trusted == null }
            .forEach { key -> Trust.update(context, key) { it.copy(trusted = false) } }
        p.edit().apply {
            p.all.forEach { (k, v) -> if (v == "wg:$profile") putString(k, NONE) }
        }.apply()
    }

    fun engineEnabled(context: Context) = prefs(context).getBoolean(ENGINE, true)
    fun setEngineEnabled(context: Context, on: Boolean) =
        prefs(context).edit().putBoolean(ENGINE, on).apply()

    fun killSwitch(context: Context) = prefs(context).getBoolean(KILL_SWITCH, true)
    fun setKillSwitch(context: Context, on: Boolean) =
        prefs(context).edit().putBoolean(KILL_SWITCH, on).apply()

    /**
     * The VPN escape hatch: no VPN on one network (a rule key) until a time (wall clock). Other
     * networks keep their rules. Only one network is paused at a time.
     */
    fun pause(context: Context, key: String, until: Long) =
        prefs(context).edit().putString(PAUSED_NETWORK, key).putLong(PAUSED_UNTIL, until).apply()

    /**
     * When the pause on [key] ends, or null if it isn't paused (or the pause is over). An end more
     * than an hour away means the clock was set back since; that counts as over, not as longer.
     */
    fun pausedUntil(context: Context, key: String): Long? {
        val p = prefs(context)
        val until = p.getLong(PAUSED_UNTIL, 0)
        val left = until - System.currentTimeMillis()
        return if (p.getString(PAUSED_NETWORK, null) == key && left in 1..PAUSE_MILLIS) until else null
    }

    fun resume(context: Context) =
        prefs(context).edit().remove(PAUSED_NETWORK).remove(PAUSED_UNTIL).apply()

    /** Whether the always-on VPN setting currently in force was set by us. */
    fun managed(context: Context) = prefs(context).getBoolean(MANAGED, false)
    fun setManaged(context: Context, on: Boolean) =
        prefs(context).edit().putBoolean(MANAGED, on).apply()
}
