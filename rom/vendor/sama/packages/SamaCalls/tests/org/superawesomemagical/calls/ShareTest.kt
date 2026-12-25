// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.calls

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareTest {
    private val call = Share.Facts("5551230000", emergency = false, afterEmergency = false, ordinary = true, otherCalls = 0)

    @Test fun anOrdinaryCallIsShared() {
        assertNull(Share.incoming(call))
        assertNull(Share.incoming(call.copy(number = null)))   // a hidden number may ring there too
        assertNull(Share.outgoing(call))
    }

    @Test fun emergencyCallsNeverAre() {
        assertEquals(Share.No.EMERGENCY, Share.incoming(call.copy(emergency = true)))
        assertEquals(Share.No.EMERGENCY, Share.incoming(call.copy(afterEmergency = true)))
        assertEquals(Share.No.EMERGENCY, Share.outgoing(call.copy(emergency = true, otherCalls = 1)))
    }

    @Test fun notBeingSureCountsAsAnEmergency() {
        assertEquals(Share.No.EMERGENCY, Share.incoming(call.copy(emergency = null)))
        assertEquals(Share.No.EMERGENCY, Share.incoming(call.copy(afterEmergency = null)))
        assertEquals(Share.No.EMERGENCY, Share.outgoing(call.copy(emergency = null)))
    }

    @Test fun oneCallAtATime() {
        assertEquals(Share.No.BUSY, Share.incoming(call.copy(otherCalls = 1)))
        assertEquals(Share.No.BUSY, Share.outgoing(call.copy(otherCalls = 1)))
        assertEquals(Share.No.UNSUITABLE, Share.incoming(call.copy(ordinary = false)))
    }

    @Test fun codesAreNotDialed() {
        listOf("+1 555-123-0000", "(555) 123.0000", "611").forEach { assertTrue(it, Share.isDialable(it)) }
        listOf(null, "", "+", "*#06#", "*72", "**21*555#", "555,,1", "555;1", "abc", "1+2").forEach {
            assertFalse("$it", Share.isDialable(it))
        }
    }

    @Test fun oldSoundIsSkipped() {
        assertEquals(0, Share.skip(0))
        assertEquals(0, Share.skip(Share.FRAME * 12))
        assertEquals(Share.FRAME * 17, Share.skip(Share.FRAME * 20))
        assertEquals(0, Share.skip(Share.FRAME * 20 + 1) % 2)
    }
}
