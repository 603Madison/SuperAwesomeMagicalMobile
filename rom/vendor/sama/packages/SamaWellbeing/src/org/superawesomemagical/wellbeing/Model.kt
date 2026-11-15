/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.superawesomemagical.wellbeing

import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

/** How a blocked app behaves when the user opens it outside its allowed time. */
enum class BlockMode {
    /** No way in until the next allowed window. */
    HARD,
    /** Can be opened anyway with the Wellbeing PIN. */
    PIN,
    /** Can be opened after waiting out a countdown. */
    WAIT;

    companion object {
        fun from(name: String?) = entries.firstOrNull { it.name == name } ?: HARD
    }
}

/**
 * An allowed window: on the days in [dayMask] (bit 0 = Monday … bit 6 = Sunday), the app may be
 * used from [startMinute] to [endMinute] (minutes since midnight). A window that wraps past
 * midnight (end <= start) runs into the next day.
 */
data class Window(val dayMask: Int, val startMinute: Int, val endMinute: Int) {

    /** Whether this window is open at [cal]. */
    fun contains(cal: Calendar): Boolean {
        // Calendar.MONDAY=2 … SUNDAY=1; map to bit 0..6 (Mon..Sun).
        val dow = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7 // Mon=0 … Sun=6
        val minute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        if (endMinute > startMinute) {
            return hasDay(dow) && minute >= startMinute && minute < endMinute
        }
        // Wraps midnight: open today from start, or yesterday's window still open.
        val prev = (dow + 6) % 7
        return (hasDay(dow) && minute >= startMinute) || (hasDay(prev) && minute < endMinute)
    }

    private fun hasDay(dow: Int) = (dayMask shr dow) and 1 == 1

    /** Rough weekly allowed minutes, for comparing how permissive two rules are. */
    fun weeklyMinutes(): Int {
        val span = if (endMinute > startMinute) endMinute - startMinute
        else (24 * 60 - startMinute) + endMinute
        return span * Integer.bitCount(dayMask and 0x7F)
    }

    fun toJson(): JSONObject = JSONObject()
        .put("d", dayMask).put("s", startMinute).put("e", endMinute)

    companion object {
        const val ALL_DAYS = 0x7F
        fun fromJson(o: JSONObject) = Window(o.getInt("d"), o.getInt("s"), o.getInt("e"))
    }
}

/**
 * A rule for one app. [windows] empty means "no schedule" (allowed any time, subject to a daily
 * limit). [dailyLimitMinutes] 0 means "no limit".
 */
data class AppRule(
    val packageName: String,
    val windows: List<Window> = emptyList(),
    val dailyLimitMinutes: Int = 0,
    val blockMode: BlockMode = BlockMode.HARD,
    val waitSeconds: Int = 60,
) {
    val hasSchedule get() = windows.isNotEmpty()
    val hasLimit get() = dailyLimitMinutes > 0

    /** Whether the schedule allows use at [cal] (true if there is no schedule). */
    fun scheduleAllows(cal: Calendar) = !hasSchedule || windows.any { it.contains(cal) }

    fun toJson(): JSONObject = JSONObject()
        .put("pkg", packageName)
        .put("windows", JSONArray().apply { windows.forEach { put(it.toJson()) } })
        .put("limit", dailyLimitMinutes)
        .put("block", blockMode.name)
        .put("wait", waitSeconds)

    /**
     * True if [other] would allow something this rule blocks (more time, wider schedule, or an
     * easier-to-bypass block mode). Used so loosening a rule can be delayed.
     */
    fun isLooserThan(other: AppRule): Boolean {
        val limitLooser = (dailyLimitMinutes == 0 && other.dailyLimitMinutes > 0) ||
            (dailyLimitMinutes > other.dailyLimitMinutes && other.dailyLimitMinutes > 0)
        val scheduleLooser = (!hasSchedule && other.hasSchedule) ||
            weeklyAllowed() > other.weeklyAllowed()
        val blockLooser = blockMode.ordinal > other.blockMode.ordinal // HARD<PIN<WAIT
        return limitLooser || scheduleLooser || blockLooser
    }

    private fun weeklyAllowed(): Int =
        if (!hasSchedule) Int.MAX_VALUE else windows.sumOf { it.weeklyMinutes() }

    companion object {
        fun fromJson(o: JSONObject) = AppRule(
            packageName = o.getString("pkg"),
            windows = o.optJSONArray("windows").toWindowList(),
            dailyLimitMinutes = o.optInt("limit", 0),
            blockMode = BlockMode.from(o.optString("block")),
            waitSeconds = o.optInt("wait", 60),
        )
    }
}

private fun JSONArray?.toWindowList(): List<Window> {
    if (this == null) return emptyList()
    return (0 until length()).map { Window.fromJson(getJSONObject(it)) }
}
