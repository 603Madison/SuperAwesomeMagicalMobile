/*
 * Copyright (C) 2026 SuperAwesomeMagicalMobile
 * SPDX-License-Identifier: Apache-2.0
 */

package org.superawesomemagical.mocklocation

import java.net.URLDecoder

/** A latitude/longitude pair in degrees. */
data class LatLon(val lat: Double, val lon: Double) {
    val valid get() = lat in -90.0..90.0 && lon in -180.0..180.0 && !(lat == 0.0 && lon == 0.0)
    override fun toString() = "%.6f, %.6f".format(lat, lon)
}

/**
 * Finds coordinates in whatever people paste or share: "43.07, -70.76", "43.07 -70.76",
 * "geo:43.07,-70.76?z=15", "geo:0,0?q=43.07,-70.76(Label)", or a map link containing
 * "@43.07,-70.76", "q=43.07,-70.76", "ll=43.07,-70.76" or "mlat=43.07&mlon=-70.76".
 */
object Coordinates {
    private const val NUM = """[-+]?\d{1,3}(?:\.\d+)?"""
    private val PAIR = Regex("""($NUM)\s*[,\s]\s*($NUM)""")
    private val PATTERNS = listOf(
        Regex("""@($NUM),($NUM)"""),
        Regex("""[?&](?:q|query|ll|center|destination)=($NUM),\s*($NUM)"""),
        Regex("""geo:($NUM),($NUM)"""),
    )
    private val OSM_LAT = Regex("""[?&#]mlat=($NUM)""")
    private val OSM_LON = Regex("""[?&#]mlon=($NUM)""")

    fun parse(input: String): LatLon? {
        val text = runCatching { URLDecoder.decode(input.trim(), "UTF-8") }.getOrDefault(input.trim())
        // geo:0,0?q=lat,lon: the query holds the real place.
        PATTERNS[1].find(text)?.let { m -> toLatLon(m)?.let { return it } }
        for (p in PATTERNS) p.find(text)?.let { m -> toLatLon(m)?.let { return it } }
        val lat = OSM_LAT.find(text)?.groupValues?.get(1)?.toDoubleOrNull()
        val lon = OSM_LON.find(text)?.groupValues?.get(1)?.toDoubleOrNull()
        if (lat != null && lon != null) LatLon(lat, lon).takeIf { it.valid }?.let { return it }
        return PAIR.find(text)?.let { toLatLon(it) }
    }

    private fun toLatLon(m: MatchResult): LatLon? {
        val lat = m.groupValues[1].toDoubleOrNull() ?: return null
        val lon = m.groupValues[2].toDoubleOrNull() ?: return null
        return LatLon(lat, lon).takeIf { it.valid }
    }
}
