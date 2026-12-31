// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.calls

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RingTest {
    private val now = 1_800_000_000_000L
    private val minute = 60_000L
    private val day = 24 * 60 * minute
    private val stranger = Caller("+15551234567", afterEmergency = false, emergencyNumber = false,
        contact = false, outgoing = emptyList(), missed = emptyList())

    private fun rings(caller: Caller, called: Boolean = true, twice: Boolean = false) =
        Ring.rings(caller, Choice(called, twice), now) { a, b -> a.takeLast(10) == b.takeLast(10) }

    @Test fun `a stranger and a hidden number stay quiet`() {
        assertFalse(rings(stranger))
        assertFalse(rings(stranger.copy(number = null)))
        assertFalse(rings(stranger.copy(number = "")))
    }

    @Test fun `contacts and emergency numbers ring`() {
        assertTrue(rings(stranger.copy(contact = true)))
        assertTrue(rings(stranger.copy(emergencyNumber = true)))
    }

    @Test fun `whatever can't be found out rings`() {
        assertTrue(rings(stranger.copy(contact = null)))
        assertTrue(rings(stranger.copy(emergencyNumber = null)))
        assertTrue(rings(stranger.copy(afterEmergency = null)))
        assertTrue(rings(stranger.copy(outgoing = null)))
        assertTrue(rings(stranger.copy(missed = null)))
    }

    @Test fun `everything rings after an emergency call, hidden numbers too`() {
        for (number in listOf("+15551234567", null)) {
            assertTrue(rings(stranger.copy(number = number, afterEmergency = true), called = false))
            val help = Past("911", now - 23 * 60 * minute, emergencyNumber = true)
            assertTrue(rings(stranger.copy(number = number, outgoing = listOf(help)), called = false))
            assertFalse(rings(stranger.copy(number = number, outgoing = listOf(help.copy(time = now - 2 * day)))))
        }
    }

    @Test fun `a number you called rings for 30 days, unless switched off`() {
        val called = stranger.copy(outgoing = listOf(Past("5551234567", now - 29 * day)))
        assertTrue(rings(called))
        assertFalse(rings(called, called = false))
        assertFalse(rings(stranger.copy(outgoing = listOf(Past("5551234567", now - 31 * day)))))
        assertFalse(rings(stranger.copy(outgoing = listOf(Past("5550000000", now - day)))))
    }

    @Test fun `calling twice rings only when switched on`() {
        val again = stranger.copy(missed = listOf(Past("5551234567", now - 14 * minute)))
        assertFalse(rings(again))
        assertTrue(rings(again, twice = true))
        assertFalse(rings(stranger.copy(missed = listOf(Past("5551234567", now - 16 * minute))), twice = true))
        assertFalse(rings(stranger.copy(missed = listOf(Past("5550000000", now - minute))), twice = true))
    }

    @Test fun `only real numbers get a text`() {
        assertEquals("+1 (555) 123-4567", Ring.textable(" +1 (555) 123-4567 "))
        for (bad in listOf(null, "", "12", "a@b.c", "555123;ext=1", "555,1234567", "1".repeat(31)))
            assertNull(bad, Ring.textable(bad))
    }
}
