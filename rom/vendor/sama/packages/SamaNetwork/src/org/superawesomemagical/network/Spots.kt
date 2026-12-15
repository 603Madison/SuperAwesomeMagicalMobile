// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import android.content.Context
import android.net.wifi.ScanResult
import android.net.wifi.WifiConfiguration
import android.net.wifi.WifiManager
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject

/**
 * A free Wi-Fi spot (D79): a shop or restaurant's open Wi-Fi that the phone joins by itself and
 * signs in to by accepting the terms on its sign-in page ([PortalSignInService]), to save mobile
 * data. [ssids] are its network names; the same chain can use different names in different places.
 * [anyOpen] marks a network found by "Also try other open Wi-Fi", not a known spot.
 */
data class Spot(
    val id: String,
    val name: String,
    val ssids: List<String>,
    val builtIn: Boolean,
    val anyOpen: Boolean = false,
    /** Whole-name patterns, for networks named per bus or store (e.g. "C&J-1802"). */
    val patterns: List<Regex> = emptyList(),
) {
    fun matches(ssid: String) = ssid in ssids || patterns.any { it.matches(ssid) }
}

/**
 * Free Wi-Fi spots, Passpoint-style (D79): one switch, "Join free Wi-Fi automatically" (off to begin
 * with), and from then on the phone joins the known spots in range and accepts their terms page
 * with nothing for the person to do. Each spot can be skipped. "Also try other open Wi-Fi" (off by
 * default) adds unknown open networks nearby, remembering the ones that didn't work.
 *
 * Anyone can name a network "McDonalds Free WiFi", so a spot is only ever joined with the VPN rule
 * for Wi-Fi in force, and signing in never types anything (a page that asks for details stops it).
 */
object Spots {
    private const val TAG = "SamaSpots"
    private const val PREFS = "spots"
    private const val KEY_AUTO = "auto"
    private const val KEY_ANY = "any_open"
    private const val KEY_CUSTOM = "custom"
    private const val KEY_CONSENT = "consent"
    private const val KEY_ADDED = "added_ids" // network ids of the open networks we saved
    private const val KEY_ANY_ADDED = "any_added" // JSON {networkId: {"ssid", "seen"}} for other open Wi-Fi
    private const val KEY_ANY_BAD = "any_bad" // other open Wi-Fi that didn't sign in: never tried again

    /** Other open Wi-Fi must be at least this strong to be tried (dBm). */
    private const val ANY_MIN_RSSI = -70
    /** Other open Wi-Fi we saved is forgotten once it hasn't been seen for this long. */
    private const val ANY_FORGET_MILLIS = 24 * 60 * 60 * 1000L

    /**
     * Known free Wi-Fi with a terms-only sign-in page (US names; they vary by store). Only names
     * with a source, checked 2026-12-15: the chain's or operator's own page, Google's announcement
     * (Starbucks), OpenStreetMap's internet_access:ssid tags (mappers who were there), or several
     * agreeing reports. Left out on purpose: one-off cafés and restaurants (add them with "Add a
     * spot"), hotels (their pages ask for a room number), chains whose page asks for a name or email
     * (Home Depot, Lowe's, Best Buy), and xfinitywifi (needs an Xfinity login, which spots never
     * type). Names are case-sensitive and exact, apostrophes included.
     */
    val BUILT_IN = listOf(
        // Food and coffee
        Spot("mcdonalds", "McDonald's",
            listOf("McDonalds Free WiFi", "McDonald's Free WiFi", "McDonalds Free Wi-Fi", "wayport_access"),
            builtIn = true),
        Spot("starbucks", "Starbucks", listOf("Google Starbucks", "Starbucks WiFi"), builtIn = true), // Google; OSM x3
        Spot("dunkin", "Dunkin'", // OSM (curly apostrophe), store listings
            listOf("Dunkin’ Donuts Guest", "Dunkin' Donuts Guest", "Dunkin Donuts Guest", "Dunkin Guest"),
            builtIn = true),
        Spot("wendys", "Wendy's", listOf("Wendys_Hotspot"), builtIn = true), // owner's saved network
        Spot("chickfila", "Chick-fil-A", listOf("CFA_Guest_WiFi", "Chick-fil-A WiFi"), builtIn = true), // reports
        Spot("panera", "Panera Bread", listOf("PANERA"), builtIn = true), // OSM (Boston)
        Spot("bww", "Buffalo Wild Wings", listOf("BWW-GUEST-WIFI"), builtIn = true), // OSM
        Spot("caffenero", "Caffè Nero", listOf("Caffe Nero"), builtIn = true), // OSM
        // Shops
        Spot("hannaford", "Hannaford", listOf("Hannaford Guest"), builtIn = true), // OSM x2 (Nashua)
        Spot("starmarket", "Star Market", listOf("STAR_FREE_WIFI"), builtIn = true), // OSM x2
        Spot("wholefoods", "Whole Foods Market", listOf("WholeFoodsMarket"), builtIn = true), // OSM
        Spot("wegmans", "Wegmans", listOf("wegmans"), builtIn = true), // OSM
        Spot("target", "Target", listOf("Target Guest Wi-Fi", "Target Guest WiFi"), builtIn = true), // Target; OSM
        Spot("walmart", "Walmart", listOf("Walmart WiFi", "WalmartWiFi", "Walmart Wi-Fi"), builtIn = true), // reports
        Spot("circlek", "Circle K", listOf("CK Guest"), builtIn = true), // OSM
        Spot("rei", "REI", listOf("rei-guest"), builtIn = true), // owner's saved network
        // Travel
        Spot("logan", "Boston Logan Airport", listOf("BOSWifi", "loganwifi"), builtIn = true), // guides; OSM x2
        Spot("mht", "Manchester-Boston Airport", listOf("FlyManchester"), builtIn = true), // guides
        Spot("amtrak", "Amtrak", listOf("Amtrak_WiFi"), builtIn = true), // Amtrak's own page
        Spot("cj", "C&J bus", emptyList(), builtIn = true, // C&J's FAQ: named by bus number
            patterns = listOf(Regex("C&J-?\\d{3,5}"), Regex("C&JBUS\\d{3,5}"))),
        // Public and provider Wi-Fi
        Spot("att", "AT&T Wi-Fi", listOf("attwifi", "att-wifi"), builtIn = true), // owner's saved networks
        Spot("breezeline", "Breezeline", listOf("Breezeline Free Wifi"), builtIn = true), // owner's saved network
        Spot("wickedfree", "Wicked Free WiFi (Boston)", listOf("WickedFreeWiFi"), builtIn = true), // city; OSM
        Spot("mgb", "Mass General Brigham", listOf("PHSPIAGUEST", "MGBguest", "mgbguest"), builtIn = true), // MGB's page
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
        all(context).firstOrNull { it.matches(ssid) }?.let { return it }
        val spot = Spot("ssid:$ssid", ssid, listOf(ssid), builtIn = false)
        saveCustom(context, custom(context) + spot)
        // Added on purpose: it may have failed as "other open Wi-Fi" before.
        prefs(context).edit().putStringSet(KEY_ANY_BAD, bad(context) - ssid).apply()
        syncSavedNetworks(context)
        return spot
    }

    fun remove(context: Context, spot: Spot) {
        prefs(context).edit().remove("skip:${spot.id}").apply()
        saveCustom(context, custom(context).filterNot { it.id == spot.id })
        syncSavedNetworks(context)
    }

    /** "Join free Wi-Fi automatically": the one switch (off by default). */
    fun auto(context: Context) = prefs(context).getBoolean(KEY_AUTO, false)

    fun setAuto(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO, on).apply()
        syncSavedNetworks(context)
    }

    /** "Also try other open Wi-Fi" (off by default; only while [auto] is on). */
    fun anyOpen(context: Context) = prefs(context).getBoolean(KEY_ANY, false)

    fun setAnyOpen(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_ANY, on).apply()
        syncSavedNetworks(context)
    }

    /** A spot the person switched off on its own ("skip"); every spot is on with the main switch. */
    fun skipped(context: Context, spot: Spot) = prefs(context).getBoolean("skip:${spot.id}", false)

    fun setSkipped(context: Context, spot: Spot, skip: Boolean) {
        prefs(context).edit().putBoolean("skip:${spot.id}", skip).apply()
        syncSavedNetworks(context)
    }

    fun enabled(context: Context, spot: Spot) = auto(context) && !skipped(context, spot)

    /** True once the person agreed that spots accept terms for them (asked at the first switch-on). */
    fun consented(context: Context) = prefs(context).getBoolean(KEY_CONSENT, false)
    fun setConsented(context: Context) = prefs(context).edit().putBoolean(KEY_CONSENT, true).apply()

    /**
     * The spot to sign in to on this network: a switched-on known spot, or, with "Also try other
     * open Wi-Fi" on, an open network we joined for that (never one the person saved themselves,
     * and never one that failed before).
     */
    fun forSsid(context: Context, ssid: String): Spot? {
        all(context).firstOrNull { it.matches(ssid) && enabled(context, it) }?.let { return it }
        if (!auto(context) || !anyOpen(context) || ssid in bad(context)) return null
        if (anyAdded(context).values.none { it.optString("ssid") == ssid && !it.optBoolean("pattern") }) return null
        return Spot("any:$ssid", ssid, listOf(ssid), builtIn = false, anyOpen = true)
    }

    /** What happened the last time: shown under the spot's switch. */
    fun lastResult(context: Context, spot: Spot): String? = prefs(context).getString("result:${spot.id}", null)
    fun setLastResult(context: Context, spotId: String, text: String) =
        prefs(context).edit().putString("result:$spotId", text).apply()

    // ------------------------------------------------------------------ other open Wi-Fi

    private fun bad(context: Context): Set<String> = prefs(context).getStringSet(KEY_ANY_BAD, emptySet())!!

    private fun anyAdded(context: Context): MutableMap<Int, JSONObject> {
        val json = prefs(context).getString(KEY_ANY_ADDED, null) ?: return mutableMapOf()
        val o = JSONObject(json)
        return o.keys().asSequence().mapNotNull { k -> k.toIntOrNull()?.let { it to o.getJSONObject(k) } }
            .toMap().toMutableMap()
    }

    private fun saveAnyAdded(context: Context, map: Map<Int, JSONObject>) {
        val o = JSONObject()
        map.forEach { (id, v) -> o.put(id.toString(), v) }
        prefs(context).edit().putString(KEY_ANY_ADDED, o.toString()).apply()
    }

    /**
     * Other open Wi-Fi didn't sign in (the page asks for details, or no button): forget the network
     * we saved for it and never try that name again, so the phone goes back to mobile data.
     */
    @Suppress("DEPRECATION")
    fun anyOpenFailed(context: Context, ssid: String) {
        prefs(context).edit().putStringSet(KEY_ANY_BAD, bad(context) + ssid).apply()
        val wifi = context.getSystemService(WifiManager::class.java) ?: return
        val map = anyAdded(context)
        map.entries.filter { it.value.optString("ssid") == ssid }.forEach { (id, _) ->
            wifi.removeNetwork(id)
            map.remove(id)
        }
        saveAnyAdded(context, map)
        Log.i(TAG, "other open Wi-Fi $ssid didn't sign in; won't try it again")
    }

    /**
     * New Wi-Fi scan results: with "Also try other open Wi-Fi" on and no Wi-Fi in use, saves the
     * strongest unknown open network nearby so Android joins it (its sign-in page is then handled
     * like a spot's). Forgets the ones we saved that haven't been seen for a day.
     */
    @Suppress("DEPRECATION")
    fun onScanResults(context: Context) {
        val wifi = context.getSystemService(WifiManager::class.java) ?: return
        val results = wifi.scanResults.orEmpty()
        val now = System.currentTimeMillis()
        val map = anyAdded(context)
        // Refresh "last seen", and forget what's been gone a day (or everything, with the switch off).
        val visible = results.mapNotNull { it.SSID }.toSet()
        var changed = false
        for ((id, v) in map.entries.toList()) {
            val ssid = v.optString("ssid")
            if (ssid in visible) { v.put("seen", now); changed = true }
            val stale = now - v.optLong("seen") > ANY_FORGET_MILLIS
            val keepWithoutAny = v.optBoolean("pattern")
            if (!auto(context) || (!anyOpen(context) && !keepWithoutAny) || stale) {
                wifi.removeNetwork(id)
                map.remove(id)
                changed = true
            }
        }
        // A switched-on spot named by pattern (a bus number): save the one in range, like a spot.
        if (auto(context)) {
            val saved = wifi.configuredNetworks.orEmpty().map { it.SSID.trim('"') }.toSet()
            val patterned = all(context).filter { it.patterns.isNotEmpty() && enabled(context, it) }
            for (r in results) {
                val ssid = r.SSID ?: continue
                if (!isOpen(r) || ssid in saved || patterned.none { it.matches(ssid) }) continue
                if (map.values.any { it.optString("ssid") == ssid }) continue
                val config = WifiConfiguration().apply {
                    SSID = "\"" + ssid + "\""
                    setSecurityParams(WifiConfiguration.SECURITY_TYPE_OPEN)
                }
                val id = wifi.addNetwork(config)
                if (id >= 0) {
                    wifi.enableNetwork(id, false)
                    map[id] = JSONObject().put("ssid", ssid).put("seen", now).put("pattern", true)
                    changed = true
                    Log.i(TAG, "saved a spot network named by pattern: $ssid")
                }
            }
        }
        if (auto(context) && anyOpen(context) && wifi.connectionInfo?.networkId == -1) {
            val known = all(context).flatMap { it.ssids }.toSet()
            val savedNow = wifi.configuredNetworks.orEmpty().map { it.SSID.trim('"') }.toSet()
            val candidate = results
                .filter { isOpen(it) && !it.SSID.isNullOrBlank() && it.level >= ANY_MIN_RSSI }
                .filter { it.SSID !in known && it.SSID !in savedNow && it.SSID !in bad(context) }
                .filter { r -> all(context).none { it.matches(r.SSID) } }
                .maxByOrNull { it.level }
            if (candidate != null) {
                val config = WifiConfiguration().apply {
                    SSID = "\"" + candidate.SSID + "\""
                    setSecurityParams(WifiConfiguration.SECURITY_TYPE_OPEN)
                }
                val id = wifi.addNetwork(config)
                if (id >= 0) {
                    wifi.enableNetwork(id, false)
                    map[id] = JSONObject().put("ssid", candidate.SSID).put("seen", now)
                    changed = true
                    Log.i(TAG, "trying other open Wi-Fi ${candidate.SSID}")
                }
            }
        }
        if (changed) saveAnyAdded(context, map)
    }

    /** No password: plain open networks (not "enhanced open", which Android handles itself). */
    private fun isOpen(r: ScanResult): Boolean {
        val c = r.capabilities ?: return false
        return !Regex("WEP|WPA|RSN|SAE|EAP|PSK|OWE").containsMatchIn(c)
    }

    // ------------------------------------------------------------------ saved networks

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
        val savedOpen = configs.filter { isOpenConfig(it) }.map { it.SSID.trim('"') }.toSet()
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
        // Networks saved from scans (patterns, other open Wi-Fi): keep them in step with the switches.
        onScanResults(context)
    }

    @Suppress("DEPRECATION")
    private fun isOpenConfig(c: WifiConfiguration): Boolean {
        val k = c.allowedKeyManagement
        return (k.isEmpty || k.get(WifiConfiguration.KeyMgmt.NONE) || k.get(WifiConfiguration.KeyMgmt.OWE)) &&
            c.wepKeys.orEmpty().all { it == null }
    }
}
