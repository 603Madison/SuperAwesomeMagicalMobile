// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import android.content.Context
import android.net.wifi.WifiConfiguration
import android.net.wifi.WifiManager

/**
 * A saved Wi-Fi network. [key] is its rule key: the network's name and security type, so a
 * look-alike network with the same name but no password doesn't match (D26).
 */
data class SavedWifi(val networkId: Int, val key: String, val name: String, val open: Boolean)

object WifiNetworks {
    /**
     * Saved Wi-Fi networks, sorted by name, one entry each.
     *
     * Android saves most networks with two security types (WPA2 and WPA3, or open and OWE), and
     * its list shows a network once for each type, with the same network id. Those are folded back
     * into one network, keyed by the first of its keys in sort order. A rule saved under one of
     * the other keys (older versions listed both) moves to that key.
     */
    @Suppress("DEPRECATION")
    fun saved(context: Context): List<SavedWifi> {
        val configs = context.getSystemService(WifiManager::class.java)?.configuredNetworks.orEmpty()
        return configs.groupBy { it.networkId }.map { (id, group) ->
            val keys = group.map { Rules.wifiKey(it.key) }.distinct().sorted()
            Rules.fold(context, keys.first(), keys.drop(1))
            Trust.fold(context, keys.first(), keys.drop(1))
            SavedWifi(id, keys.first(), (group.first().SSID ?: "").trim('"'), group.none { hasPassword(it) })
        }.sortedBy { it.name.lowercase() }
    }

    @Suppress("DEPRECATION")
    private fun hasPassword(c: WifiConfiguration): Boolean {
        val k = c.allowedKeyManagement
        return k.get(WifiConfiguration.KeyMgmt.WPA_PSK) || k.get(WifiConfiguration.KeyMgmt.WPA_EAP) ||
            k.get(WifiConfiguration.KeyMgmt.IEEE8021X) || k.get(WifiConfiguration.KeyMgmt.SAE) ||
            k.get(WifiConfiguration.KeyMgmt.SUITE_B_192) || k.get(WifiConfiguration.KeyMgmt.WAPI_PSK) ||
            k.get(WifiConfiguration.KeyMgmt.WAPI_CERT) || c.wepKeys.orEmpty().any { it != null }
    }
}
