// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import android.content.Context
import android.net.wifi.WifiConfiguration
import android.net.wifi.WifiManager
import android.util.Log

/**
 * Wi-Fi addresses that follow trust (D92, off by default): a new random MAC address at every
 * connection on networks that aren't trusted, and a steady one on trusted networks.
 *
 * It only touches networks still set to Android's automatic choice, and remembers which ones, so
 * a privacy choice the person made for a network is never overwritten. The network in use is left
 * alone until the phone leaves it, because changing its address would drop the connection.
 */
object TrustedMac {
    private const val TAG = "SamaTrustedMac"
    private const val OURS = "ours"

    private fun prefs(context: Context) =
        context.createDeviceProtectedStorageContext().getSharedPreferences("trusted_mac", 0)

    @Suppress("DEPRECATION")
    @Synchronized
    fun sync(context: Context, inUse: String?) {
        val on = Trust.macFollows(context)
        val ours = prefs(context).getStringSet(OURS, emptySet())!!.toMutableSet()
        if (!on && ours.isEmpty()) return
        val wifi = context.getSystemService(WifiManager::class.java) ?: return
        val configs = wifi.configuredNetworks.orEmpty().groupBy { it.networkId }
        val before = ours.toSet()
        for (network in WifiNetworks.saved(context)) {
            val config = configs[network.networkId]?.firstOrNull() ?: continue
            val setting = config.macRandomizationSetting
            // Changed since, by the person: it's theirs now.
            if (setting != WifiConfiguration.RANDOMIZATION_ALWAYS) ours -= network.key
            if (network.key == inUse) continue
            val rotate = on && !Trust.marked(context, network.key, network.open)
            if (rotate && setting == WifiConfiguration.RANDOMIZATION_AUTO) {
                save(wifi, config, WifiConfiguration.RANDOMIZATION_ALWAYS)
                ours += network.key
            } else if (!rotate && network.key in ours) {
                save(wifi, config, WifiConfiguration.RANDOMIZATION_AUTO)
                ours -= network.key
            }
        }
        if (ours != before) {
            prefs(context).edit().putStringSet(OURS, ours).apply()
            Log.i(TAG, "${ours.size} networks get a new address each time")
        }
    }

    @Suppress("DEPRECATION")
    private fun save(wifi: WifiManager, config: WifiConfiguration, setting: Int) =
        wifi.save(WifiConfiguration(config).apply { macRandomizationSetting = setting }, null)
}
