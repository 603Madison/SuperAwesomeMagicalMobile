// Copyright (C) 2026 SuperAwesomeMagicalAndroid
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import android.content.Context

/**
 * Which VPN each network uses. A rule is "none", "wg:<profile>" (a built-in WireGuard profile)
 * or "app:<package>" (any VPN app). Keys: [MOBILE] (any SIM), "mobile:<subscription id>" (one
 * SIM), [WIFI_DEFAULT], and "wifi:<network key>" for one saved Wi-Fi network (the key includes
 * the security type, so a look-alike open network with the same name doesn't match).
 */
object Rules {
    const val MOBILE = "mobile"
    const val WIFI_DEFAULT = "wifi_default"
    const val NONE = "none"
    private const val ENGINE = "engine_enabled"
    private const val KILL_SWITCH = "kill_switch"
    private const val MANAGED = "managed_always_on"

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

    fun hasOwnRule(context: Context, key: String) = prefs(context).contains(key)

    fun set(context: Context, key: String, rule: String?) {
        prefs(context).edit().apply { if (rule == null) remove(key) else putString(key, rule) }
            .apply()
    }

    /** Rules that use this profile go back to "no VPN" (when the profile is deleted). */
    fun forgetProfile(context: Context, profile: String) {
        val p = prefs(context)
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

    /** Whether the always-on VPN setting currently in force was set by us. */
    fun managed(context: Context) = prefs(context).getBoolean(MANAGED, false)
    fun setManaged(context: Context, on: Boolean) =
        prefs(context).edit().putBoolean(MANAGED, on).apply()
}
