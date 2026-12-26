// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.servers

/** A Wi-Fi network nearby. [name] is only used here, to respect opt-outs. It's never sent. */
class Wifi(val mac: String, val name: String, val signal: Int, val frequency: Int)

/** A cell tower nearby. */
data class Cell(val radio: String, val country: Int, val network: Int, val area: Int, val id: Int, val signal: Int?)

/**
 * What gets sent to the location server (the "geolocate" format BeaconDB and Ichnaea share).
 * Kept apart from Android so it can be tested on the build machine.
 */
object Lookup {
    private const val MAX_WIFI = 20
    private const val MAX_CELLS = 6
    private val MAC = Regex("([0-9a-f]{2}:){5}[0-9a-f]{2}")

    /**
     * Leaves out networks that must not be used: hidden ones, ones whose owner opted out (_nomap),
     * and made-up addresses, which are mostly phone hotspots that move around with a person.
     */
    fun usable(all: List<Wifi>): List<Wifi> = all
        .filter { MAC.matches(it.mac.lowercase()) }
        .filter { it.name.isNotEmpty() && !it.name.lowercase().endsWith("_nomap") }
        .filter { it.mac.substring(0, 2).toInt(16) and 3 == 0 }
        .distinctBy { it.mac.lowercase() }
        .sortedByDescending { it.signal }
        .take(MAX_WIFI)

    /** The request, or null if there's too little to ask about. */
    fun body(wifi: List<Wifi>, cells: List<Cell>): String? {
        // One network alone is never sent: with the answer, it would say where that one device is.
        val networks = if (wifi.size >= 2) wifi else emptyList()
        if (networks.isEmpty() && cells.isEmpty()) return null
        val wifiPart = networks.joinToString(",") {
            """{"macAddress":"${it.mac.lowercase()}","signalStrength":${it.signal},"frequency":${it.frequency}}"""
        }
        val cellPart = cells.take(MAX_CELLS).joinToString(",") {
            val signal = if (it.signal == null) "" else ""","signalStrength":${it.signal}"""
            """{"radioType":"${it.radio}","mobileCountryCode":${it.country},"mobileNetworkCode":${it.network},""" +
                """"locationAreaCode":${it.area},"cellId":${it.id}$signal}"""
        }
        // Never guess from the internet address: that's often the wrong city, or the VPN's.
        return """{"considerIp":false,"fallbacks":{"ipf":false,"lacf":true},""" +
            """"wifiAccessPoints":[$wifiPart],"cellTowers":[$cellPart]}"""
    }

    /** What's nearby, to tell whether the phone has moved since the last answer. */
    fun surroundings(wifi: List<Wifi>, cells: List<Cell>): Set<String> =
        if (wifi.size >= 2) wifi.mapTo(HashSet()) { it.mac.lowercase() }
        else cells.mapTo(HashSet()) { "${it.radio}/${it.country}/${it.network}/${it.area}/${it.id}" }

    /** Mostly the same networks around: the last answer still holds, so the server isn't asked. */
    fun samePlace(before: Set<String>, now: Set<String>): Boolean {
        if (before.isEmpty() || now.isEmpty()) return false
        val both = before.count { it in now }
        return both * 10 >= (before.size + now.size - both) * 6
    }
}
