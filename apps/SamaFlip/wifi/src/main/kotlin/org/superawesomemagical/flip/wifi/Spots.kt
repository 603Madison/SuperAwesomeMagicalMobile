// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// Free Wi-Fi spots on the flip phone (D79, D85). Android 11 lets an app suggest networks: Android
// joins them when they're in range and forgets them if the app is uninstalled.
package org.superawesomemagical.flip.wifi

import android.content.Context
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSuggestion
import org.json.JSONArray

/** A shop or place with open Wi-Fi. [ssids]: its network names, which differ between branches. */
data class Spot(val id: String, val name: String, val ssids: List<String>, val custom: Boolean = false)

class Spots(context: Context) {
    private val context = context.applicationContext
    private val sp = this.context.getSharedPreferences("spots", Context.MODE_PRIVATE)
    private val wifi = this.context.getSystemService(WifiManager::class.java)

    /** The one switch, off until turned on. */
    val on get() = sp.getBoolean("on", false)

    fun all(): List<Spot> = custom() + BUILT_IN

    private fun custom(): List<Spot> {
        val a = JSONArray(sp.getString("custom", "[]"))
        return (0 until a.length()).map { a.getString(it) }.map { Spot("ssid:$it", it, listOf(it), custom = true) }
    }

    fun add(ssid: String) {
        if (all().any { ssid in it.ssids }) return
        sp.edit().putString("custom", JSONArray(custom().map { it.name } + ssid).toString()).commit()
        sync()
    }

    fun remove(spot: Spot) {
        sp.edit().putString("custom", JSONArray(custom().filter { it.id != spot.id }.map { it.name }).toString())
            .remove("result:${spot.id}").commit()
        sync()
    }

    fun skipped(spot: Spot) = sp.getBoolean("skip:${spot.id}", false)
    fun setSkipped(spot: Spot, skip: Boolean) { sp.edit().putBoolean("skip:${spot.id}", skip).commit(); sync() }

    /** The switched-on spot this network belongs to, if any. */
    fun forSsid(ssid: String): Spot? = if (!on) null else all().firstOrNull { ssid in it.ssids && !skipped(it) }

    fun result(spot: Spot): String? = sp.getString("result:${spot.id}", null)
    fun setResult(id: String, text: String) = sp.edit().putString("result:$id", text).apply()

    fun setOn(value: Boolean): Boolean { sp.edit().putBoolean("on", value).commit(); return sync() }

    /** Makes Android's list of suggestions match the switches. False if Android refused. */
    fun sync(): Boolean {
        val wanted = if (on) all().filterNot { skipped(it) }.flatMap { it.ssids }.toSet() else emptySet()
        val now = wifi.networkSuggestions
        val gone = now.filter { it.ssid !in wanted }
        if (gone.isNotEmpty()) wifi.removeNetworkSuggestions(gone)
        val new = (wanted - now.mapNotNull { it.ssid }.toSet()).map { WifiNetworkSuggestion.Builder().setSsid(it).build() }
        val ok = new.isEmpty() || wifi.addNetworkSuggestions(new) == WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS
        PortalWatch(context).arm()
        return ok
    }

    companion object {
        /**
         * The Pixel's list (SamaNetwork's Spots.kt has the reasons and sources); keep them in step.
         * Not here: C&J buses, whose names carry the bus number, because a suggestion needs the
         * exact name.
         */
        val BUILT_IN = listOf(
            // Food and coffee
            Spot("mcdonalds", "McDonald's",
                listOf("McDonalds Free WiFi", "McDonald's Free WiFi", "McDonalds Free Wi-Fi", "wayport_access")),
            Spot("starbucks", "Starbucks", listOf("Google Starbucks", "Starbucks WiFi")), // Google; OSM x3
            Spot("dunkin", "Dunkin'", // OSM (curly apostrophe), store listings
                listOf("Dunkin’ Donuts Guest", "Dunkin' Donuts Guest", "Dunkin Donuts Guest", "Dunkin Guest")),
            Spot("wendys", "Wendy's", listOf("Wendys_Hotspot")), // owner's saved network
            Spot("chickfila", "Chick-fil-A", listOf("CFA_Guest_WiFi", "Chick-fil-A WiFi")), // reports
            Spot("panera", "Panera Bread", listOf("PANERA")), // OSM (Boston)
            Spot("bww", "Buffalo Wild Wings", listOf("BWW-GUEST-WIFI")), // OSM
            Spot("caffenero", "Caffè Nero", listOf("Caffe Nero")), // OSM
            // Shops
            Spot("hannaford", "Hannaford", listOf("Hannaford Guest")), // OSM x2 (Nashua)
            Spot("starmarket", "Star Market", listOf("STAR_FREE_WIFI")), // OSM x2
            Spot("wholefoods", "Whole Foods Market", listOf("WholeFoodsMarket")), // OSM
            Spot("wegmans", "Wegmans", listOf("wegmans")), // OSM
            Spot("target", "Target", listOf("Target Guest Wi-Fi", "Target Guest WiFi")), // Target; OSM
            Spot("walmart", "Walmart", listOf("Walmart WiFi", "WalmartWiFi", "Walmart Wi-Fi")), // reports
            Spot("circlek", "Circle K", listOf("CK Guest")), // OSM
            Spot("rei", "REI", listOf("rei-guest")), // owner's saved network
            // Travel
            Spot("logan", "Boston Logan Airport", listOf("BOSWifi", "loganwifi")), // guides; OSM x2
            Spot("mht", "Manchester-Boston Airport", listOf("FlyManchester")), // guides
            Spot("amtrak", "Amtrak", listOf("Amtrak_WiFi")), // Amtrak's own page
            // Public and provider Wi-Fi
            Spot("att", "AT&T Wi-Fi", listOf("attwifi", "att-wifi")), // owner's saved networks
            Spot("breezeline", "Breezeline", listOf("Breezeline Free Wifi")), // owner's saved network
            Spot("wickedfree", "Wicked Free WiFi (Boston)", listOf("WickedFreeWiFi")), // city; OSM
            Spot("mgb", "Mass General Brigham", listOf("PHSPIAGUEST", "MGBguest", "mgbguest")), // MGB's page
        )
    }
}
