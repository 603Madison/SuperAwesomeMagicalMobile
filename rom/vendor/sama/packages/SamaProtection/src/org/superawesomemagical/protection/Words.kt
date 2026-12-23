// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.protection

import android.content.Context

/** The settings and their values in plain words. */
object Words {
    fun name(level: Level): Int = when (level) {
        Level.RELAXED -> R.string.relaxed
        Level.BALANCED -> R.string.balanced
        Level.HARDENED -> R.string.hardened
    }

    fun about(level: Level): Int = when (level) {
        Level.RELAXED -> R.string.relaxed_about
        Level.BALANCED -> R.string.balanced_about
        Level.HARDENED -> R.string.hardened_about
    }

    fun name(item: Item): Int = when (item) {
        Item.RESTART -> R.string.restart
        Item.SCRAMBLE -> R.string.scramble
        Item.SENSORS -> R.string.sensors
        Item.WIFI -> R.string.wifi
        Item.BLUETOOTH -> R.string.bluetooth
    }

    fun value(context: Context, item: Item, value: String): String {
        val number = value.toLongOrNull() ?: return value
        return when (item) {
            Item.RESTART ->
                if (number <= 0) context.getString(R.string.never)
                else plural(context, R.plurals.hours, number)
            Item.WIFI, Item.BLUETOOTH ->
                if (number <= 0) context.getString(R.string.never)
                else plural(context, R.plurals.minutes, maxOf(1, number / 60_000))
            Item.SENSORS -> context.getString(if (number == 0L) R.string.blocked else R.string.allowed)
            Item.SCRAMBLE -> context.getString(if (number == 0L) R.string.off else R.string.on)
        }
    }

    /** One short block per setting: its name, then old → new. */
    fun list(context: Context, changes: List<Change>): String = changes.joinToString("\n\n") {
        context.getString(R.string.change, context.getString(name(it.item)),
            value(context, it.item, it.from), value(context, it.item, it.to))
    }

    private fun plural(context: Context, id: Int, number: Long) =
        context.resources.getQuantityString(id, number.toInt(), number.toInt())
}
