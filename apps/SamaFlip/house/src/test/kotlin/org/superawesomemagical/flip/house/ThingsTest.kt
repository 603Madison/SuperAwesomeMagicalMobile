// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
package org.superawesomemagical.flip.house

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThingsTest {
    private fun t(id: String, state: String, attrs: String = "{}") = Thing(id, state, JSONObject(attrs))

    @Test fun words() {
        for ((thing, want) in listOf(
            t("light.a", "on", """{"brightness":153}""") to "On · 60%",
            t("light.a", "on", """{"brightness":null}""") to "On",
            t("light.a", "off") to "Off",
            t("lock.a", "locked") to "Locked",
            t("cover.a", "open", """{"current_position":40}""") to "Open · 40%",
            t("cover.a", "open", """{"current_position":100}""") to "Open",
            t("climate.a", "heat", """{"hvac_action":"idle","current_temperature":68.4,"temperature":70}""") to "Idle · 68.4° now · set to 70°",
            t("climate.a", "off", """{"current_temperature":68}""") to "Off · 68° now",
            t("binary_sensor.a", "on", """{"device_class":"window"}""") to "Open",
            t("sensor.a", "71.96", """{"unit_of_measurement":"°F"}""") to "72°F",
            t("sensor.a", "1204", """{"unit_of_measurement":"W"}""") to "1204 W",
            t("person.a", "not_home") to "Away",
            t("lock.a", "unavailable") to "Not answering",
            t("scene.a", "unknown") to "Scene. OK starts it",
        )) assertEquals("${thing.id} ${thing.state}", want, Things.words(thing))
    }

    @Test fun okDoesWhatItLooksLike() {
        assertEquals("turn_off", Things.main(t("light.a", "on"))!!.service)
        assertEquals("turn_on", Things.main(t("light.a", "off"))!!.service)
        assertEquals("lock", Things.main(t("lock.a", "unlocked"))!!.service)
        assertEquals("press", Things.main(t("button.a", "unknown"))!!.service)
        assertNull(Things.main(t("sensor.a", "5")))
        assertNull(Things.main(t("light.a", "unavailable")))
    }

    @Test fun openingTheHouseAsksFirst() {
        assertNotNull(Things.main(t("lock.a", "locked"))!!.confirm)
        for (kind in listOf("garage", "gate", "door")) {
            val door = t("cover.a", "closed", """{"device_class":"$kind","supported_features":15}""")
            assertNotNull(Things.main(door)!!.confirm)
            Things.more(door).filter { it.service == "open_cover" || it.service == "set_cover_position" }.forEach { assertNotNull(it.label, it.confirm) }
        }
        assertNull(Things.main(t("cover.a", "closed", """{"device_class":"blind"}"""))!!.confirm)
        assertNull(Things.main(t("lock.a", "unlocked"))!!.confirm)
        val off = Things.more(t("alarm_control_panel.a", "armed_away", """{"code_format":"number"}""")).single()
        assertTrue(off.confirm != null && off.code)
    }

    @Test fun thermostatStaysInRange() {
        val more = Things.more(t("climate.a", "heat", """{"temperature":29,"max_temp":30,"min_temp":7,"target_temp_step":0.5,"hvac_modes":["off","heat","cool"]}"""))
        assertEquals(listOf("Warmer: 30°", "Cooler: 28°", "Cooler: 27°", "Turn off", "Mode: Cool"), more.map { it.label })
    }
}
