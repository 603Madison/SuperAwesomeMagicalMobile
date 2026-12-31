// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrustLogicTest {
    private val home = HomeServer("nas.lan", 443, "pin")
    private val known = "aa:bb:cc:dd:ee:01"
    private val other = "aa:bb:cc:dd:ee:02"

    private fun decide(trust: NetworkTrust, bssid: String? = known, home: HomeResult = HomeResult.NOT_SET) =
        TrustLogic.decide(true, trust, bssid, home)

    @Test fun unmarkedIsNeverTrusted() {
        for (r in HomeResult.entries) {
            assertEquals(TrustState.NOT_TRUSTED, TrustLogic.decide(false, NetworkTrust(home = home), known, r))
        }
    }

    @Test fun plainTrustNeedsNoProof() = assertEquals(TrustState.TRUSTED, decide(NetworkTrust(), bssid = null))

    @Test fun pinnedRouter() {
        val t = NetworkTrust(pinRouters = true, routers = setOf(known))
        assertEquals(TrustState.TRUSTED, decide(t))
        assertEquals(TrustState.NEW_ROUTER, decide(t, other))
        assertEquals(TrustState.NEW_ROUTER, decide(t, null))
    }

    @Test fun homeCheckDecidesAlone() {
        val t = NetworkTrust(pinRouters = true, routers = setOf(known), home = home)
        assertEquals(TrustState.TRUSTED, decide(t, other, HomeResult.PASSED))
        assertEquals(TrustState.HOME_CHECK_FAILED, decide(t, known, HomeResult.FAILED))
        assertEquals(TrustState.CHECKING, decide(t, known, HomeResult.RUNNING))
        // A check that never started isn't a pass.
        assertEquals(TrustState.CHECKING, decide(t, known, HomeResult.NOT_SET))
    }

    @Test fun onlyRoamingToAKnownRouterKeepsTrustWhileChecking() {
        val t = NetworkTrust(home = home, routers = setOf(known))
        fun start(same: Boolean, before: TrustState, bssid: String?) = TrustLogic.homeStart(t, same, before, bssid)
        assertEquals(HomeResult.RUNNING_KNOWN_ROUTER, start(true, TrustState.TRUSTED, known))
        assertEquals(HomeResult.RUNNING, start(true, TrustState.TRUSTED, other))
        assertEquals(HomeResult.RUNNING, start(true, TrustState.TRUSTED, null))
        assertEquals(HomeResult.RUNNING, start(false, TrustState.TRUSTED, known))
        assertEquals(HomeResult.RUNNING, start(true, TrustState.HOME_CHECK_FAILED, known))
        assertEquals(HomeResult.NOT_SET, TrustLogic.homeStart(NetworkTrust(), true, TrustState.TRUSTED, known))
    }

    @Test fun unprovenStates() {
        assertFalse(TrustState.TRUSTED.unproven)
        assertFalse(TrustState.NOT_TRUSTED.unproven)
        assertTrue(TrustState.CHECKING.unproven && TrustState.NEW_ROUTER.unproven && TrustState.HOME_CHECK_FAILED.unproven)
    }

    @Test fun jsonRoundTrip() {
        val t = NetworkTrust(false, true, setOf(known, other), home, NetworkTrust.DNS_OFF, false)
        assertEquals(t, NetworkTrust.fromJson(t.toJson()))
        assertEquals(NetworkTrust(), NetworkTrust.fromJson(NetworkTrust().toJson()))
        assertEquals(NetworkTrust(), NetworkTrust.fromJson(null))
    }

    @Test fun routersAreCapped() {
        var t = NetworkTrust()
        for (i in 0..NetworkTrust.MAX_ROUTERS) t = t.withRouter("r$i")
        assertEquals(NetworkTrust.MAX_ROUTERS, t.routers.size)
        assertFalse("r0" in t.routers)
        assertEquals(t, t.withRouter("r5"))
    }

    @Test fun addresses() {
        assertEquals("192.168.1.10" to 443, HomeServer.parse(" 192.168.1.10 "))
        assertEquals("nas.lan" to 8443, HomeServer.parse("https://nas.lan:8443/login"))
        assertEquals("fd00::1" to 443, HomeServer.parse("fd00::1"))
        assertEquals("fd00::1" to 8443, HomeServer.parse("[fd00::1]:8443"))
        for (bad in listOf("", "nas.lan:", "nas.lan:0", "nas.lan:99999", "nas lan", "http://nas.lan", "[fd00::1]x")) {
            assertNull(bad, HomeServer.parse(bad))
        }
        for (s in listOf("nas.lan", "nas.lan:8443", "[fd00::1]:8443", "fd00::1")) {
            val (h, p) = HomeServer.parse(s)!!
            assertEquals(s, HomeServer(h, p, "").address)
        }
    }
}
