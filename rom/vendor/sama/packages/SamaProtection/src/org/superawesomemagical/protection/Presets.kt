// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.protection

/**
 * Settings that only a setup preset sets, on top of a protection level. Each one has its own switch
 * in Settings. Location here is the ordinary location switch: emergency calls don't depend on it.
 */
enum class Extra(
    override val place: Place, override val key: String,
    override val usual: String, val privacy: String, val tinkerer: String,
) : Knob {
    /** 0 = off, 3 = on. */
    LOCATION(Place.SECURE, "location_mode", "3", "0", "3"),
    /** Whether the lock screen shows what notifications say. */
    NOTIFICATIONS(Place.SECURE, "lock_screen_allow_private_notifications", "1", "0", "1"),
    /** Only shows the Developer options menu. USB debugging has its own switch and stays off. */
    DEVELOPER(Place.GLOBAL, "development_settings_enabled", "0", "0", "1") {
        override val unreadable get() = true
    },
    /** LineageOS's "Advanced restart": recovery and bootloader in the power menu. */
    ADVANCED_RESTART(Place.LINEAGE_SECURE, "advanced_reboot", "0", "0", "1"),
}

/** Everything this app can change. */
val KNOBS: List<Knob> = Item.entries + Extra.entries

/** "How do you want to use this phone?" in the setup wizard. [fewer]: the wizard asks less. */
enum class Preset(val level: Level, val fewer: Boolean) {
    JUST_WORKS(Level.BALANCED, true),
    MAX_PRIVACY(Level.HARDENED, false),
    TINKERER(Level.BALANCED, false);

    fun at(knob: Knob): String = when (knob) {
        is Item -> knob.at(level)
        is Extra -> when (this) {
            JUST_WORKS -> knob.usual
            MAX_PRIVACY -> knob.privacy
            TINKERER -> knob.tinkerer
        }
    }
}

object Presets {
    /** What choosing [preset] would change, and nothing else. */
    fun changes(now: Map<Knob, String>, preset: Preset): List<Change> = KNOBS.mapNotNull { knob ->
        val from = now[knob] ?: knob.usual
        val to = preset.at(knob)
        if (from == to) null else Change(knob, from, to)
    }

    /**
     * What to put back when [preset] is dropped: only settings that are still as it left them, or
     * that we can't check.
     */
    fun restore(now: Map<Knob, String>, preset: Preset, before: Map<Knob, String>): Map<Knob, String> =
        before.filter { (knob, _) -> knob.unreadable || now[knob] == preset.at(knob) }
}
