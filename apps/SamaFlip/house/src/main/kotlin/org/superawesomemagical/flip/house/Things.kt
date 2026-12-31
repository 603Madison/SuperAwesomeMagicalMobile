// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// What each kind of thing in Home Assistant says and does here: its state in words, what OK does, and
// what's in its options. No Android in this file, so it's tested on its own.
//
// Anything that opens the house up (unlocking, opening a garage or gate, turning an alarm off) asks
// first: a number key is easy to press by accident.
package org.superawesomemagical.flip.house

import org.json.JSONObject
import kotlin.math.roundToInt

/** One entity, as Home Assistant describes it. */
class Thing(val id: String, val state: String, val attrs: JSONObject = JSONObject()) {
    val domain = id.substringBefore('.')
    val name: String get() = attrs.optString("friendly_name").ifBlank { id.substringAfter('.').replace('_', ' ') }
    val deviceClass: String get() = attrs.optString("device_class")
    val missing get() = state == "unavailable" || state == "unknown" && domain !in Things.PRESS
    fun has(feature: Int) = attrs.optInt("supported_features") and feature != 0
}

/** Something to ask Home Assistant to do. */
class Act(
    val label: String,
    val service: String,
    val data: Map<String, Any> = emptyMap(),
    /** Ask this first. */
    val confirm: String? = null,
    /** Ask for the thing's code first. */
    val code: Boolean = false,
    /** What OK's little message says when it worked, for things whose state doesn't show it. */
    val done: String? = null,
)

object Things {
    /** Things that are only pressed: their state is when that last happened. */
    val PRESS = setOf("scene", "button", "input_button")

    /** Kinds, in the order they're offered: what they're called, and the domains in them. */
    val KINDS = linkedMapOf(
        "Lights" to setOf("light"),
        "Switches" to setOf("switch", "input_boolean", "siren"),
        "Locks" to setOf("lock"),
        "Doors, blinds and garage" to setOf("cover", "valve"),
        "Heating, cooling and fans" to setOf("climate", "fan", "humidifier", "water_heater"),
        "TVs and speakers" to setOf("media_player", "remote"),
        "Scenes and scripts" to setOf("scene", "script", "button", "input_button", "automation", "input_select", "select"),
        "Alarm" to setOf("alarm_control_panel"),
        "Vacuums and mowers" to setOf("vacuum", "lawn_mower"),
        "People and weather" to setOf("person", "weather", "sun"),
        "Sensors" to setOf("binary_sensor", "sensor"),
    )
    val SHOWN = KINDS.values.flatten().toSet()
    private val ON_OFF = setOf("light", "switch", "input_boolean", "siren", "fan", "humidifier", "remote")

    /** For the dot in front of its name: on, open, unlocked, playing. */
    fun isOn(t: Thing) = !t.missing && when (t.domain) {
        "lock" -> t.state != "locked"
        "cover", "valve" -> t.state != "closed"
        "media_player" -> t.state in setOf("playing", "on", "buffering")
        "climate", "water_heater" -> t.state != "off"
        "alarm_control_panel" -> t.state != "disarmed"
        "vacuum" -> t.state in setOf("cleaning", "returning")
        "lawn_mower" -> t.state in setOf("mowing", "returning")
        "person" -> t.state == "home"
        else -> t.state == "on"
    }

    fun words(t: Thing): String {
        if (t.state == "unavailable") return "Not answering"
        if (t.state == "unknown" && t.domain !in PRESS) return "Not known yet"
        val a = t.attrs
        return when (t.domain) {
            "light" -> if (t.state == "on") percent(a, "brightness", 255)?.let { "On · $it%" } ?: "On" else "Off"
            "fan" -> if (t.state == "on") percent(a, "percentage", 100)?.let { "On · $it%" } ?: "On" else "Off"
            "lock" -> plain(t.state)
            "cover", "valve" -> {
                val at = percent(a, "current_position", 100)
                if (t.state == "open" && at != null && at in 1..99) "Open · $at%" else plain(t.state)
            }
            "climate", "water_heater" -> {
                val doing = a.optString("hvac_action").ifBlank { t.state }
                val now = degrees(a, "current_temperature")
                val set = degrees(a, "temperature") ?: degrees(a, "target_temp_low")?.let { lo -> degrees(a, "target_temp_high")?.let { "$lo to $it" } }
                listOfNotNull(if (t.state == "off") "Off" else plain(doing), now?.let { "$it now" }, set?.takeIf { t.state != "off" }?.let { "set to $it" }).joinToString(" · ")
            }
            "media_player" -> listOfNotNull(plain(t.state), a.optString("media_title").takeIf { it.isNotBlank() && t.state != "off" }).joinToString(" · ")
            "scene" -> "Scene. OK starts it"
            "script" -> if (t.state == "on") "Running" else "OK starts it"
            "button", "input_button" -> "OK presses it"
            "automation" -> if (t.state == "on") "On. It runs by itself" else "Off"
            "person" -> if (t.state == "not_home") "Away" else plain(t.state)
            "weather" -> listOfNotNull(plain(t.state), degrees(a, "temperature")).joinToString(" · ")
            "sun" -> if (t.state == "above_horizon") "Up" else "Down"
            "binary_sensor" -> binary(t.deviceClass, t.state == "on")
            "sensor" -> sensor(t)
            else -> plain(t.state)
        }
    }

    /** What OK does right away, or null: then OK opens the options (or there's nothing to do). */
    fun main(t: Thing): Act? {
        if (t.state == "unavailable") return null
        val needsCode = t.attrs.optString("code_format").let { it.isNotBlank() && it != "null" }
        return when (t.domain) {
            // Not "toggle": what's on the screen can be a few seconds old, and OK should do what it looks like it does.
            in ON_OFF -> if (t.state == "on") Act("Turn off", "turn_off") else Act("Turn on", "turn_on")
            "lock" -> when (t.state) {
                "locked", "locking" -> Act("Unlock", "unlock", confirm = "Unlock ${t.name}?", code = needsCode)
                else -> Act("Lock", "lock", code = needsCode)
            }
            "cover" -> when (t.state) {
                "opening", "closing" -> Act("Stop", "stop_cover")
                "open" -> Act("Close", "close_cover")
                else -> Act("Open", "open_cover", confirm = opensHouse(t))
            }
            "valve" -> if (t.state == "open") Act("Close", "close_valve") else Act("Open", "open_valve", confirm = "Open ${t.name}?")
            "media_player" -> if (t.state == "off") Act("Turn on", "turn_on") else Act("Play or pause", "media_play_pause")
            "scene" -> Act("Start", "turn_on", done = "Started")
            "script" -> if (t.state == "on") Act("Stop", "turn_off") else Act("Start", "turn_on", done = "Started")
            "button", "input_button" -> Act("Press", "press", done = "Pressed")
            "vacuum" -> if (t.state == "cleaning") Act("Go home", "return_to_base") else Act("Start", "start")
            "lawn_mower" -> if (t.state == "mowing") Act("Go home", "dock") else Act("Start", "start_mowing")
            else -> null
        }
    }

    /** Everything else it can do. */
    fun more(t: Thing): List<Act> {
        if (t.state == "unavailable") return emptyList()
        val a = t.attrs
        return when (t.domain) {
            "light" -> {
                val modes = a.optJSONArray("supported_color_modes")
                val dims = modes == null || (0 until modes.length()).any { modes.optString(it) != "onoff" }
                if (dims) listOf(100, 75, 50, 25, 10).map { Act("$it% bright", "turn_on", mapOf("brightness_pct" to it)) } else emptyList()
            }
            "fan" -> if (a.has("percentage")) listOf(100, 66, 33).map { Act("$it% speed", "set_percentage", mapOf("percentage" to it)) } else emptyList()
            "lock" -> if (t.has(1)) listOf(Act("Open the door", "open", confirm = "Open ${t.name}?")) else emptyList()
            "cover" -> listOf(Act("Open", "open_cover", confirm = opensHouse(t)), Act("Stop", "stop_cover"), Act("Close", "close_cover")) +
                if (t.has(4)) listOf(75, 50, 25).map { Act("$it% open", "set_cover_position", mapOf("position" to it), confirm = opensHouse(t)) } else emptyList()
            "climate" -> climate(t)
            "media_player" -> listOf(Act("Louder", "volume_up"), Act("Quieter", "volume_down"), Act("Next", "media_next_track"),
                Act("Back", "media_previous_track"), Act("Turn off", "turn_off"))
            "vacuum" -> listOf(Act("Pause", "pause"), Act("Go home", "return_to_base"), Act("Where are you?", "locate"))
            "automation" -> listOf(Act("Run it now", "trigger", done = "Started"),
                if (t.state == "on") Act("Turn off", "turn_off") else Act("Turn on", "turn_on"))
            "alarm_control_panel" -> {
                val code = a.optString("code_format").let { it.isNotBlank() && it != "null" }
                val armCode = code && a.optBoolean("code_arm_required", true)
                if (t.state == "disarmed") listOfNotNull(
                    if (t.has(1)) Act("Arm: I'm home", "alarm_arm_home", code = armCode) else null,
                    if (t.has(2)) Act("Arm: everyone's out", "alarm_arm_away", code = armCode) else null,
                    if (t.has(4)) Act("Arm: night", "alarm_arm_night", code = armCode) else null)
                else listOf(Act("Turn the alarm off", "alarm_disarm", confirm = "Turn the alarm off?", code = code))
            }
            "select", "input_select" -> a.optJSONArray("options")?.let { o ->
                (0 until o.length()).map { Act(o.optString(it), "select_option", mapOf("option" to o.optString(it))) } } ?: emptyList()
            else -> emptyList()
        }
    }

    private fun climate(t: Thing): List<Act> {
        val a = t.attrs
        val set = a.optDouble("temperature")
        val step = a.optDouble("target_temp_step").takeIf { !it.isNaN() && it > 0 } ?: 1.0
        val lo = a.optDouble("min_temp"); val hi = a.optDouble("max_temp")
        // Whole degrees where it can: one press per half degree is a lot of pressing.
        val by = maxOf(step, 1.0)
        val temps = if (set.isNaN() || t.state == "off") emptyList() else listOf(1, 2, -1, -2).map { set + it * by }
            .filter { (lo.isNaN() || it >= lo) && (hi.isNaN() || it <= hi) }
            .map { Act((if (it > set) "Warmer: " else "Cooler: ") + number(it) + "°", "set_temperature", mapOf("temperature" to it)) }
        val modes = a.optJSONArray("hvac_modes")?.let { m -> (0 until m.length()).map { m.optString(it) } }.orEmpty().filter { it != t.state }
        return temps + modes.map { Act(if (it == "off") "Turn off" else "Mode: ${plain(it)}", "set_hvac_mode", mapOf("hvac_mode" to it)) }
    }

    /** Doors of the house ask first; blinds and curtains don't. */
    private fun opensHouse(t: Thing) = if (t.deviceClass in setOf("garage", "gate", "door")) "Open ${t.name}?" else null

    private fun binary(kind: String, on: Boolean) = when (kind) {
        "door", "garage_door", "opening", "window" -> if (on) "Open" else "Closed"
        "lock" -> if (on) "Unlocked" else "Locked"
        "motion", "occupancy", "presence", "moving" -> if (on) "Someone's there" else "Nobody"
        "moisture" -> if (on) "Wet" else "Dry"
        "smoke", "gas", "carbon_monoxide" -> if (on) "Detected!" else "All clear"
        "problem", "safety", "tamper" -> if (on) "Problem" else "OK"
        "battery" -> if (on) "Low" else "OK"
        "connectivity" -> if (on) "Connected" else "Disconnected"
        "plug", "power", "running" -> if (on) "Running" else "Not running"
        "battery_charging" -> if (on) "Charging" else "Not charging"
        else -> if (on) "On" else "Off"
    }

    private fun sensor(t: Thing): String {
        val unit = t.attrs.optString("unit_of_measurement")
        val n = t.state.toDoubleOrNull()
        val value = if (n != null) number(n) else if (t.deviceClass == "timestamp") t.state.take(16).replace('T', ' ') else plain(t.state)
        return if (unit.isBlank()) value else if (unit.startsWith("°") || unit == "%") value + unit else "$value $unit"
    }

    private fun percent(a: JSONObject, key: String, of: Int): Int? =
        a.optDouble(key).takeIf { !it.isNaN() }?.let { v -> (v * 100 / of).roundToInt().let { if (it == 0 && v > 0) 1 else it } }

    private fun degrees(a: JSONObject, key: String) = a.optDouble(key).takeIf { !it.isNaN() }?.let { number(it) + "°" }

    /** At most one decimal, and none when it's whole. */
    fun number(v: Double): String {
        val tenths = (v * 10).roundToInt()
        return if (tenths % 10 == 0) (tenths / 10).toString() else (tenths / 10.0).toString()
    }

    private fun plain(state: String) = state.replace('_', ' ').replaceFirstChar { it.uppercase() }
}
