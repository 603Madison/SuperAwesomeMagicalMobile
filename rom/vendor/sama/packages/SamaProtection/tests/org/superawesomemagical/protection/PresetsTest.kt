// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.protection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class PresetsTest {
    private val fresh: Map<Knob, String> = KNOBS.associateWith { it.usual }

    private fun Map<Knob, String>.with(changes: List<Change>) = this + changes.associate { it.item to it.to }

    @Test fun justMakeItWorkChangesNothingOnANewPhone() {
        assertTrue(Presets.changes(fresh, Preset.JUST_WORKS).isEmpty())
        assertTrue(Presets.changes(emptyMap(), Preset.JUST_WORKS).isEmpty())
    }

    @Test fun maxPrivacyIsHardenedPlusTwo() {
        val changed = Presets.changes(fresh, Preset.MAX_PRIVACY).map { it.item }.toSet()
        assertEquals(Item.entries.toSet<Knob>() + Extra.LOCATION + Extra.NOTIFICATIONS, changed)
    }

    @Test fun tinkererKeepsTheUsualProtection() {
        val changed = Presets.changes(fresh, Preset.TINKERER).map { it.item }
        assertEquals(listOf<Knob>(Extra.DEVELOPER, Extra.ADVANCED_RESTART), changed)
    }

    @Test fun droppingAPresetPutsEverythingBack() {
        for (preset in Preset.entries) {
            val changes = Presets.changes(fresh, preset)
            val after = fresh.with(changes)
            assertEquals(fresh, after + Presets.restore(after, preset, Levels.read(Levels.write(changes))))
        }
    }

    @Test fun droppingAPresetKeepsLaterChanges() {
        val changes = Presets.changes(fresh, Preset.MAX_PRIVACY)
        // The person turned location back on, and picked their own restart time.
        val later = fresh.with(changes) + mapOf(Extra.LOCATION to "3", Item.RESTART to "24")
        val restored = Presets.restore(later, Preset.MAX_PRIVACY, Levels.read(Levels.write(changes)))
        assertFalse(Extra.LOCATION in restored)
        assertFalse(Item.RESTART in restored)
        assertEquals("1", restored[Extra.NOTIFICATIONS])
    }

    @Test fun droppingTinkererTurnsDeveloperOptionsOff() {
        // Android always says "0" for developer options, even while they're on.
        val note = Levels.write(Presets.changes(fresh, Preset.TINKERER))
        assertEquals("0", Presets.restore(fresh, Preset.TINKERER, Levels.read(note))[Extra.DEVELOPER])
    }

    @Test fun namesAreUnique() {
        // The undo note finds settings by name.
        assertEquals(KNOBS.size, KNOBS.map { it.name }.toSet().size)
    }
}
