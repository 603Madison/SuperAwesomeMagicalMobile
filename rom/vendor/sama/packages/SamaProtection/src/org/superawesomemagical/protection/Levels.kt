// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.protection

/** Where Android keeps a setting. */
enum class Place { GLOBAL, SECURE, LINEAGE_SYSTEM, LINEAGE_SECURE }

enum class Level { RELAXED, BALANCED, HARDENED }

/** One real Android setting. [usual] is the ROM's own default. */
sealed interface Knob {
    val name: String
    val place: Place
    val key: String
    val usual: String

    /** Android 17 tells every app except its own core that this is off, whatever it really is. */
    val unreadable: Boolean get() = false
}

/**
 * Every setting a level sets. Each one also has its own switch in Settings. Only settings that
 * really work in this ROM belong here. BALANCED is always the ROM's own default, so a phone nobody
 * has touched is at Balanced (LevelsTest checks what it can of that).
 */
enum class Item(
    override val place: Place, override val key: String,
    val relaxed: String, val balanced: String, val hardened: String,
) : Knob {
    /** Hours locked before the phone restarts itself. 0 = never. SamaAutoRebootService. */
    RESTART(Place.GLOBAL, "sama_auto_reboot_hours", "0", "72", "18"),
    /** LineageOS's switch. Fingerprint PIN follows it too. */
    SCRAMBLE(Place.LINEAGE_SYSTEM, "lockscreen_scramble_pin_layout", "0", "0", "1"),
    /** Whether newly installed apps may use the motion sensors. Installed apps stay as they are. */
    SENSORS(Place.SECURE, "auto_grant_OTHER_SENSORS_perm", "1", "1", "0"),
    /** Milliseconds without a network before Wi-Fi turns off. 0 = never. */
    WIFI(Place.GLOBAL, "wifi_off_timeout", "0", "0", "900000"),
    /** Milliseconds without a device before Bluetooth turns off. 0 = never. */
    BLUETOOTH(Place.GLOBAL, "bluetooth_off_timeout", "0", "0", "900000");

    override val usual get() = balanced

    fun at(level: Level): String = when (level) {
        Level.RELAXED -> relaxed
        Level.BALANCED -> balanced
        Level.HARDENED -> hardened
    }
}

class Change(val item: Knob, val from: String, val to: String)

object Levels {
    /** The level these values are exactly, or null for the person's own mix. */
    fun matching(now: Map<Item, String>): Level? =
        Level.entries.firstOrNull { level -> Item.entries.all { now[it] == it.at(level) } }

    /** What choosing [level] would change, and nothing else. */
    fun changes(now: Map<Item, String>, level: Level): List<Change> =
        Item.entries.mapNotNull { item ->
            val from = now[item] ?: item.balanced
            val to = item.at(level)
            if (from == to) null else Change(item, from, to)
        }

    // ------------------------------------------------------------------ The undo note

    /** "RESTART=72,WIFI=0": what the settings were before the last choice. */
    fun write(changes: List<Change>): String = changes.joinToString(",") { "${it.item.name}=${it.from}" }

    /** Only settings we know and whole numbers come back out, whatever is in the note. */
    fun read(note: String?): Map<Knob, String> = note.orEmpty().split(",").mapNotNull { part ->
        val item = KNOBS.firstOrNull { it.name == part.substringBefore("=") }
        val value = part.substringAfter("=", "").takeIf { it.toLongOrNull() != null }
        if (item == null || value == null) null else item to value
    }.toMap()
}
