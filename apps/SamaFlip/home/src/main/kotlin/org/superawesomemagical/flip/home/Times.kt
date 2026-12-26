// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// Typing and showing times with number keys (D85): "7", "730" and "1930" all work, and it only
// asks AM or PM when it can't tell.
package org.superawesomemagical.flip.home

import org.superawesomemagical.flip.ui.*
import android.app.Activity
import java.util.Calendar

object Times {
    /** Minutes since midnight, or null if it isn't a time. */
    fun parse(typed: String): Int? {
        val d = typed.filter { it.isDigit() }
        if (d.isEmpty() || d.length > 4) return null
        val hour = (if (d.length <= 2) d else d.dropLast(2)).toInt()
        val minute = if (d.length <= 2) 0 else d.takeLast(2).toInt()
        return if (hour in 0..23 && minute in 0..59) hour * 60 + minute else null
    }

    /** With a 12-hour clock, 1:00 to 12:59 could be either half of the day. "07xx" is morning. */
    fun isAmbiguous(typed: String, minutes: Int, use24h: Boolean) =
        !use24h && minutes / 60 in 1..12 && !typed.trim().startsWith("0")

    fun withHalf(minutes: Int, pm: Boolean): Int = (minutes / 60 % 12 + if (pm) 12 else 0) * 60 + minutes % 60

    fun show(minutes: Int, use24h: Boolean): String {
        val h = minutes / 60; val m = minutes % 60
        return if (use24h) "%02d:%02d".format(h, m)
        else "%d:%02d %s".format(if (h % 12 == 0) 12 else h % 12, m, if (h < 12) "AM" else "PM")
    }

    /** "Today 3:00 PM", "Tomorrow 9:00 AM", "Thu 9:00 AM". */
    fun showDay(at: Long, use24h: Boolean, now: Long = System.currentTimeMillis()): String {
        val c = Calendar.getInstance().apply { timeInMillis = at }
        val time = show(c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE), use24h)
        val day = Calendar.getInstance().apply { timeInMillis = now }
        fun sameDay() = c.get(Calendar.YEAR) == day.get(Calendar.YEAR) && c.get(Calendar.DAY_OF_YEAR) == day.get(Calendar.DAY_OF_YEAR)
        if (sameDay()) return "Today $time"
        day.add(Calendar.DAY_OF_YEAR, 1)
        if (sameDay()) return "Tomorrow $time"
        return "${android.text.format.DateFormat.format("EEE d MMM", at)} $time"
    }

    fun ask(activity: Activity, title: String, onDone: (Int) -> Unit) {
        val prefs = Prefs(activity)
        val hint = if (prefs.use24h) "1930 for 19:30" else "730 for 7:30"
        Dialogs.input(activity, homeSam(activity), title, "", hint, number = true) { typed ->
            val t = parse(typed)
            when {
                t == null -> Targets.toast(activity, "That isn't a time. Type it like 730")
                isAmbiguous(typed, t, prefs.use24h) -> Dialogs.list(activity, homeSam(activity), "Morning or evening?", listOf(
                    Row("${show(withHalf(t, false), false)}", "Morning", number = 1) { onDone(withHalf(t, false)) },
                    Row("${show(withHalf(t, true), false)}", "Afternoon or evening", number = 2) { onDone(withHalf(t, true)) },
                ))
                else -> onDone(t)
            }
        }
    }
}
