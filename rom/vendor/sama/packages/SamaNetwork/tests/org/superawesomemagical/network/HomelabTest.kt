// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class HomelabTest {
    private val pin = "A".repeat(43) + "="

    private fun parse(inside: String, wireguard: Boolean = true) =
        HomelabProfile.parse("""{"sama_homelab": 1, $inside}""") { wireguard }

    @Test fun everything() {
        val p = parse("""
            "name": "Home",
            "vpn": {"name": "home", "wireguard": "[Interface]", "use_for": ["wifi", "mobile"]},
            "wifi": {"ssid": "Our house", "password": "correct horse", "private_dns": "off",
                     "home_check": {"server": "nas.lan:8443", "pin": "$pin"}},
            "private_dns": "dns.example.org", "network_check": "check.example.org",
            "time": "time.example.org", "location": "geo.example.org",
            "updates": "https://ota.example.org/list/",
            "calendar": "https://cloud.example.org/dav", "matrix": "https://matrix.example.org"
        """)
        assertEquals("Home", p.name)
        assertTrue(p.vpn!!.forWifi && p.vpn!!.forMobile)
        assertEquals(HomeServer("nas.lan", 8443, pin), p.wifi!!.home)
        assertEquals(NetworkTrust.DNS_OFF, p.wifi!!.dns)
        assertEquals("dns.example.org", p.privateDns)
        assertEquals("check.example.org/generate_204", p.networkCheck)
        assertEquals("time.example.org", p.time)
        assertEquals("https://geo.example.org/v1/geolocate", p.location)
        assertEquals("https://ota.example.org/list/{device}.json", p.updates)
        assertEquals(setOf(HomelabPart.CALENDAR, HomelabPart.MATRIX), p.byHand.keys)
        assertTrue(p.problems.isEmpty() && p.unknown.isEmpty())
    }

    @Test fun otherTextIsNotAProfile() {
        for (t in listOf("", "[Interface]", "{}", """{"sama_homelab": "1"}""", """{"sama_homelab": 0}""",
            """{"sama_homelab": 1""", """{"sama_homelab": 1, "a": """ + "[".repeat(30000))) {
            assertThrows(t.take(40), HomelabProfile.NotAProfile::class.java) { HomelabProfile.parse(t) { true } }
        }
        assertThrows(HomelabProfile.NewerVersion::class.java) {
            HomelabProfile.parse("""{"sama_homelab": 2}""") { true }
        }
    }

    @Test fun badPartsAreNamedAndTheRestStays() {
        val p = parse(""""vpn": {"wireguard": "x"}, "private_dns": "192.168.1.1", "time": "off",
            "location": "http://geo.example.org", "push": "https://ntfy.example.org"""", wireguard = false)
        assertNull(p.vpn)
        assertNull(p.privateDns)
        assertEquals(listOf(HomelabPart.VPN, HomelabPart.PRIVATE_DNS, HomelabPart.TIME, HomelabPart.LOCATION), p.problems)
        assertEquals("https://ntfy.example.org", p.byHand[HomelabPart.PUSH])
    }

    @Test fun brokenHomeCheckMeansNoTrust() {
        for (check in listOf("""{"server": "nas.lan"}""", """{"server": "nas.lan", "pin": "abc"}""",
            """{"server": "nas lan", "pin": "$pin"}""", "true")) {
            val p = parse(""""wifi": {"ssid": "Home", "home_check": $check}""")
            assertNull(check, p.wifi)
            assertTrue(HomelabPart.WIFI in p.problems && HomelabPart.HOME_CHECK in p.problems)
        }
        assertNotNull(parse(""""wifi": {"ssid": "Home"}""").wifi)
    }

    @Test fun vpnNamesCantBePaths() {
        assertNull(parse(""""vpn": {"name": "../x", "wireguard": "x"}""").vpn)
        assertNull(parse(""""vpn": {"name": "home", "wireguard": "x", "use_for": ["ethernet"]}""").vpn)
        assertFalse(parse(""""vpn": {"wireguard": "x"}""").vpn!!.forWifi)
    }

    @Test fun addressesCantHideTheirServer() {
        for (a in listOf("https://bank.example@evil.example/", "javascript:alert(1)", "https://a b", "file:///x")) {
            assertEquals(a, listOf(HomelabPart.BACKUP), parse(""""backup": "$a"""").problems)
        }
    }

    @Test fun shownTextIsCleaned() {
        assertEquals("Home sweet", parse(""""name": "Home\n‮ sweet"""").name)
        assertNull(parse(""""wifi": {"ssid": "Ho\nme"}""").wifi)
    }

    @Test fun unknownNamesAreReported() {
        assertEquals(listOf("fridge", "vpn.dns"),
            parse(""""fridge": 1, "vpn": {"wireguard": "x", "dns": "y"}""").unknown)
    }

    @Test fun secretsStayOutOfLogs() {
        val p = parse(""""vpn": {"wireguard": "KEY"}, "wifi": {"ssid": "Home", "password": "SECRETSECRET"}""")
        assertFalse("KEY" in p.toString() || "SECRET" in p.toString())
    }
}
