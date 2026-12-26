// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.servers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class LookupTest {
    private fun wifi(mac: String, name: String = "home", signal: Int = -60) = Wifi(mac, name, signal, 2412)
    private val a = wifi("00:11:22:33:44:01")
    private val b = wifi("00:11:22:33:44:02")
    private val cell = Cell("lte", 1, 2, 3, 4, -90)

    @Test fun leavesOutNetworksThatMustNotBeUsed() {
        val kept = Lookup.usable(listOf(a, b, a,
            wifi("00:11:22:33:44:03", "cafe_nomap"),
            wifi("00:11:22:33:44:04", "Cafe_NOMAP"),
            wifi("00:11:22:33:44:05", ""),
            wifi("02:11:22:33:44:06"),
            wifi("01:11:22:33:44:07"),
            wifi("")))
        assertEquals(listOf(a.mac, b.mac), kept.map { it.mac })
    }

    @Test fun keepsTheStrongest() {
        val many = (1..40).map { wifi("00:11:22:33:44:%02x".format(it), signal = -it) }
        val kept = Lookup.usable(many.shuffled())
        assertEquals(20, kept.size)
        assertEquals(-1, kept.first().signal)
    }

    @Test fun neverSendsOneNetworkAloneOrAnyName() {
        assertNull(Lookup.body(listOf(a), emptyList()))
        assertNull(Lookup.body(emptyList(), emptyList()))
        assertFalse(Lookup.body(listOf(a), listOf(cell))!!.contains("macAddress"))
        assertFalse(Lookup.body(listOf(a, b), emptyList())!!.contains("home"))
    }

    @Test fun exactRequest() {
        assertEquals("""{"considerIp":false,"fallbacks":{"ipf":false,"lacf":true},"wifiAccessPoints":[""" +
            """{"macAddress":"00:11:22:33:44:01","signalStrength":-60,"frequency":2412},""" +
            """{"macAddress":"00:11:22:33:44:02","signalStrength":-60,"frequency":2412}],"cellTowers":[""" +
            """{"radioType":"lte","mobileCountryCode":1,"mobileNetworkCode":2,"locationAreaCode":3,""" +
            """"cellId":4,"signalStrength":-90}]}""", Lookup.body(listOf(a, b), listOf(cell)))
    }

    @Test fun samePlaceOrMoved() {
        val here = setOf("1", "2", "3", "4")
        assertTrue(Lookup.samePlace(here, here))
        assertTrue(Lookup.samePlace(here, setOf("1", "2", "3")))
        assertFalse(Lookup.samePlace(here, setOf("1", "2", "8", "9")))
        assertFalse(Lookup.samePlace(emptySet(), emptySet()))
    }

    @Test fun addresses() {
        assertEquals("time.example.com", Addresses.timeServer(" ntp://time.example.com/ "))
        assertEquals("192.168.1.4", Addresses.timeServer("192.168.1.4"))
        assertNull(Addresses.timeServer("off"))
        assertNull(Addresses.timeServer("a|b"))
        assertNull(Addresses.timeServer("time.example.com:123"))
        assertEquals("check.example.com/generate_204", Addresses.checkServer("https://check.example.com"))
        assertEquals("check.example.com/ok", Addresses.checkServer("http://check.example.com/ok"))
        assertNull(Addresses.checkServer("check.example.com:8080"))
        assertNull(Addresses.checkServer("two words"))
        assertEquals("https://l.example.com/v1/geolocate", Addresses.locationServer("l.example.com"))
        assertEquals("https://l.example.com:8443/x", Addresses.locationServer("https://l.example.com:8443/x"))
        assertNull(Addresses.locationServer("http://l.example.com"))
        assertNull(Addresses.locationServer("https://me:pw@l.example.com"))
        assertNull(Addresses.locationServer(""))
    }

    @Test fun updateServers() {
        assertEquals("https://ota.example.com/{device}.json", Addresses.updateServer("ota.example.com"))
        assertEquals("https://ota.example.com/a/{device}.json", Addresses.updateServer("https://ota.example.com/a/"))
        assertEquals("https://ota.example.com/panther.json", Addresses.updateServer("https://ota.example.com/panther.json"))
        assertEquals("https://ota.example.com/{device}/list.json",
            Addresses.updateServer("https://ota.example.com/{device}/list.json"))
        assertNull(Addresses.updateServer("http://ota.example.com"))
        assertNull(Addresses.updateServer("https://me:pw@ota.example.com"))
        assertNull(Addresses.updateServer(""))
    }
}
