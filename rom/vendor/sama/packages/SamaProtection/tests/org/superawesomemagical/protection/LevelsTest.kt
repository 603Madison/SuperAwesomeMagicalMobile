// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.protection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class LevelsTest {
    private fun at(level: Level) = Item.entries.associateWith { it.at(level) }

    @Test fun eachLevelIsRecognised() {
        for (level in Level.entries) assertEquals(level, Levels.matching(at(level)))
    }

    @Test fun ownMixMatchesNothing() {
        assertNull(Levels.matching(at(Level.BALANCED) + (Item.RESTART to "24")))
    }

    @Test fun onlyRealChangesAreListed() {
        for (level in Level.entries) assertTrue(Levels.changes(at(level), level).isEmpty())
        val change = Levels.changes(at(Level.BALANCED), Level.RELAXED).single()
        assertEquals(Item.RESTART, change.item)
        assertEquals("72", change.from)
        assertEquals("0", change.to)
        assertEquals(Item.entries.size, Levels.changes(at(Level.BALANCED), Level.HARDENED).size)
    }

    @Test fun undoNoteComesBackTheSame() {
        val mix = at(Level.BALANCED) + (Item.WIFI to "420000")
        val changes = Levels.changes(mix, Level.HARDENED)
        assertEquals(Item.entries.size, changes.size)
        val after: Map<Knob, String> = mix + changes.associate { it.item to it.to }
        assertTrue(changes.all { after[it.item] == (it.item as Item).hardened })
        assertEquals(mix, after + Levels.read(Levels.write(changes)))
    }

    @Test fun damagedUndoNoteIsHarmless() {
        assertTrue(Levels.read(null).isEmpty())
        assertTrue(Levels.read("").isEmpty())
        assertTrue(Levels.read("WIFI,=5,NOPE=1,RESTART=soon").isEmpty())
        assertEquals(mapOf(Item.WIFI to "0"), Levels.read("RESTART=,WIFI=0"))
    }

   
    @Test fun valuesAreOnesTheirOwnScreensOffer() {
        val hours = setOf("0", "8", "12", "18", "24", "36", "48", "72")
        val times = setOf("0", "60000", "300000", "900000", "1800000", "3600000", "14400000")
        for (level in Level.entries) {
            assertTrue(Item.RESTART.at(level) in hours)
            assertTrue(Item.WIFI.at(level) in times)
            assertTrue(Item.BLUETOOTH.at(level) in times)
            assertTrue(Item.SCRAMBLE.at(level) in setOf("0", "1"))
            assertTrue(Item.SENSORS.at(level) in setOf("0", "1"))
        }
    }
}
