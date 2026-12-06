// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import android.content.Context
import android.net.wifi.WifiConfiguration
import android.net.wifi.WifiManager
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject

/**
 * A free Wi-Fi spot (D79): a shop or restaurant's open Wi-Fi that the phone joins by itself and
 * signs in to by accepting the terms on its sign-in page ([PortalSignInService]), to save mobile
 * data. [ssids] are its network names; the same chain can use different names in different places.
 */
data class Spot(val id: String, val name: String, val ssids: List<String>, val builtIn: Boolean)

/**
 * The spots, which ones are on (all off to begin with), and the open networks we saved for them.
 *
 * Anyone can name a network "McDonalds Free WiFi", so a spot is only ever joined with the VPN rule
 * for Wi-Fi in force, and signing in never types anything (a page that asks for details stops it).
 */
object Spots {
    private const val TAG = "SamaSpots"
    private const val PREFS = "spots"
    private const val KEY_CUSTOM = "custom"
    private const val KEY_CONSENT = "consent"
    private const val KEY_ADDED = "added_ids" // network ids of the open networks we saved

    /** Known chains. McDonald's US Wi-Fi comes from AT&T and isn't always named the same. */
    val BUILT_IN = listOf(
        Spot("mcdonalds", "McDonald's",
            listOf("McDonalds Free WiFi", "McDonald's Free WiFi", "McDonalds Free Wi-Fi", "wayport_access"),
            builtIn = true),
    )

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun all(context: Context): List<Spot> = BUILT_IN + custom(context)

    private fun custom(context: Context): List<Spot> {
        val json = prefs(context).getString(KEY_CUSTOM, null) ?: return emptyList()
        val array = JSONArray(json)
        return (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            val names = o.getJSONArray("ssids")
            Spot(o.getString("id"), o.getString("name"),
                (0 until names.length()).map { names.getString(it) }, builtIn = false)
        }
    }

    private fun saveCustom(context: Context, spots: List<Spot>) {
        val array = JSONArray()
        spots.forEach { s ->
            array.put(JSONObject().put("id", s.id).put("name", s.name).put("ssids", JSONArray(s.ssids)))
        }
        prefs(context).edit().putString(KEY_CUSTOM, array.toString()).apply()
    }

    /** Adds a spot for one network name (the person picked it from the open networks nearby). */
    fun add(context: Context, ssid: String): Spot {
        all(context).firstOrNull { ssid in it.ssids }?.let { return it }
        val spot = Spot("ssid:$ssid", ssid, listOf(ssid), builtIn = false)
        saveCustom(context, custom(context) + spot)
        return spot
    }

    fun remove(context: Context, spot: Spot) {
        setEnabled(context, spot, false)
        saveCustom(context, custom(context).filterNot { it.id == spot.id })
    }

    fun enabled(context: Context, spot: Spot) = prefs(context).getBoolean("on:${spot.id}", false)

    fun setEnabled(context: Context, spot: Spot, on: Boolean) {
        prefs(context).edit().putBoolean("on:${spot.id}", on).apply()
        syncSavedNetworks(context)
    }

    /** True once the person agreed that spots accept terms for them (asked the first time). */
    fun consented(context: Context) = prefs(context).getBoolean(KEY_CONSENT, false)
    fun setConsented(context: Context) = prefs(context).edit().putBoolean(KEY_CONSENT, true).apply()

    /** The switched-on spot with this network name, if any. */
    fun forSsid(context: Context, ssid: String): Spot? =
        all(context).firstOrNull { ssid in it.ssids && enabled(context, it) }

    /** What happened the last time: shown under the spot's switch. */
    fun lastResult(context: Context, spot: Spot): String? = prefs(context).getString("result:${spot.id}", null)
    fun setLastResult(context: Context, spotId: String, text: String) =
        prefs(context).edit().putString("result:$spotId", text).apply()

    /**
     * Keeps one saved open network per name of each switched-on spot, so Android joins it when
     * it's in range, and removes the ones we saved for spots that are off. Networks the person
     * saved themselves are left alone.
     */
    @Suppress("DEPRECATION")
    fun syncSavedNetworks(context: Context) {
        val wifi = context.getSystemService(WifiManager::class.java) ?: return
        val p = prefs(context)
        val added = p.getStringSet(KEY_ADDED, emptySet())!!.mapNotNull { it.toIntOrNull() }.toMutableSet()
        val configs = wifi.configuredNetworks.orEmpty()
        val wanted = all(context).filter { enabled(context, it) }.flatMap { it.ssids }.toSet()

        // Saved networks we added that no switched-on spot wants any more (or that were forgotten).
        for (id in added.toList()) {
            val config = configs.firstOrNull { it.networkId == id }
            if (config == null) { added -= id; continue }
            if (config.SSID.trim('"') !in wanted) {
                wifi.removeNetwork(id)
                added -= id
                Log.i(TAG, "removed the saved network for ${config.SSID}")
            }
        }
        // Names that aren't saved as an open network yet.
        val savedOpen = configs.filter { isOpen(it) }.map { it.SSID.trim('"') }.toSet()
        for (ssid in wanted - savedOpen) {
            val config = WifiConfiguration().apply {
                SSID = "\"" + ssid + "\""
                setSecurityParams(WifiConfiguration.SECURITY_TYPE_OPEN)
            }
            val id = wifi.addNetwork(config)
            if (id >= 0) {
                wifi.enableNetwork(id, false)
                added += id
                Log.i(TAG, "saved an open network for $ssid")
            } else {
                Log.w(TAG, "couldn't save an open network for $ssid")
            }
        }
        p.edit().putStringSet(KEY_ADDED, added.map { it.toString() }.toSet()).apply()
    }

    @Suppress("DEPRECATION")
    private fun isOpen(c: WifiConfiguration): Boolean {
        val k = c.allowedKeyManagement
        return (k.isEmpty || k.get(WifiConfiguration.KeyMgmt.NONE) || k.get(WifiConfiguration.KeyMgmt.OWE)) &&
            c.wepKeys.orEmpty().all { it == null }
    }
}
