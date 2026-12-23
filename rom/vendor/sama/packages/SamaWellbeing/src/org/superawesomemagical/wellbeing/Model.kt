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

    fun toJson(): JSONObject = JSONObject()
        .put("d", dayMask).put("s", startMinute).put("e", endMinute)

    companion object {
        const val ALL_DAYS = 0x7F
        fun fromJson(o: JSONObject) = Window(o.getInt("d"), o.getInt("s"), o.getInt("e"))
    }
}

/** What a rule is about. The kind is in the rule's id, so ids can't be mixed up. */
enum class RuleKind { APP, GROUP, FOCUS, BEDTIME }

/**
 * A rule for one app, a group of apps, Focus or Bedtime.
 *
 * - App: [packageName] is the app. [windows] are its allowed times (none = any time), and
 *   [dailyLimitMinutes] its daily limit (0 = none).
 * - Group: the same, shared by all [members]. The limit counts their time added together.
 * - Focus: pauses [members] while Focus is on. It has no schedule; the store knows if it's on.
 * - Bedtime: pauses [members] during [windows]. Here the windows are *blocked* times.
 */
data class AppRule(
    val packageName: String,
    val windows: List<Window> = emptyList(),
    val dailyLimitMinutes: Int = 0,
    val blockMode: BlockMode = BlockMode.HARD,
    val waitSeconds: Int = 60,
    val name: String = "",
    val members: Set<String> = emptySet(),
    /** Only Bedtime uses this, so it can be switched off without losing its settings. */
    val enabled: Boolean = true,
    /** Focus and Bedtime: turn on Do Not Disturb. */
    val quiet: Boolean = false,
    /** Focus and Bedtime: turn the screen gray. */
    val grayscale: Boolean = false,
    /** Focus: how long it stays on (0 = until it's turned off). */
    val lengthMinutes: Int = 25,
) {
    val kind get() = kindOf(packageName)
    val hasSchedule get() = windows.isNotEmpty()
    val hasLimit get() = dailyLimitMinutes > 0

    /** The apps this rule pauses. */
    val apps: Set<String> get() = if (kind == RuleKind.APP) setOf(packageName) else members

    /** Whether this rule could ever pause anything. */
    val restricts get() = enabled && apps.isNotEmpty() && when (kind) {
        RuleKind.APP, RuleKind.GROUP -> hasSchedule || hasLimit
        RuleKind.FOCUS -> true
        RuleKind.BEDTIME -> hasSchedule
    }

    /** Whether the schedule allows use at [cal] (true if there is no schedule). */
    fun scheduleAllows(cal: Calendar) = when {
        !enabled || !hasSchedule -> true
        kind == RuleKind.BEDTIME -> windows.none { it.contains(cal) }
        else -> windows.any { it.contains(cal) }
    }

    fun toJson(): JSONObject = JSONObject()
        .put("pkg", packageName)
        .put("windows", JSONArray().apply { windows.forEach { put(it.toJson()) } })
        .put("limit", dailyLimitMinutes)
        .put("block", blockMode.name)
        .put("wait", waitSeconds)
        .apply {
            if (kind == RuleKind.APP) return@apply
            put("name", name)
            put("members", JSONArray().apply { members.sorted().forEach { put(it) } })
            put("enabled", enabled)
            put("quiet", quiet)
            put("gray", grayscale)
            put("length", lengthMinutes)
        }

    /**
     * True if this rule would allow something that [other] blocks (more time, a wider schedule,
     * fewer paused apps, or an easier way in). Used so loosening a rule can be delayed.
     */
    fun isLooserThan(other: AppRule): Boolean {
        if (!other.restricts) return false
        if (!restricts) return true
        if ((other.apps - apps).isNotEmpty()) return true
        val limitLooser = other.hasLimit &&
            (!hasLimit || dailyLimitMinutes > other.dailyLimitMinutes)
        // Any minute of the week this rule allows that the other doesn't. (Comparing totals
        // would let an allowed window be moved to "right now" without waiting.)
        val scheduleLooser = other.hasSchedule && when {
            !hasSchedule -> true
            kind == RuleKind.BEDTIME -> other.weekMinutes().hasBitsNotIn(weekMinutes())
            else -> weekMinutes().hasBitsNotIn(other.weekMinutes())
        }
        val blockLooser = blockMode.ordinal > other.blockMode.ordinal // HARD<PIN<WAIT
        val waitLooser = blockMode == BlockMode.WAIT && other.blockMode == BlockMode.WAIT &&
            waitSeconds < other.waitSeconds
        return limitLooser || scheduleLooser || blockLooser || waitLooser
    }

    /** The minutes of the week (Monday 00:00 = 0) this rule's schedule allows. */
    private fun weekMinutes(): java.util.BitSet {
        val week = 7 * 24 * 60
        val bits = java.util.BitSet(week)
        for (w in windows) for (day in 0..6) {
            if ((w.dayMask shr day) and 1 == 0) continue
            val start = day * 24 * 60 + w.startMinute
            val len = if (w.endMinute > w.startMinute) w.endMinute - w.startMinute
            else 24 * 60 - w.startMinute + w.endMinute
            for (m in start until start + len) bits.set(m % week)
        }
        return bits
    }

    private fun java.util.BitSet.hasBitsNotIn(other: java.util.BitSet): Boolean =
        (clone() as java.util.BitSet).also { it.andNot(other) }.isEmpty.not()

    companion object {
        fun fromJson(o: JSONObject) = AppRule(
            packageName = o.getString("pkg"),
            windows = o.optJSONArray("windows").toWindowList(),
            dailyLimitMinutes = o.optInt("limit", 0),
            blockMode = BlockMode.from(o.optString("block")),
            waitSeconds = o.optInt("wait", 60),
            name = o.optString("name", ""),
            members = o.optJSONArray("members")
                ?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() } ?: emptySet(),
            enabled = o.optBoolean("enabled", true),
            quiet = o.optBoolean("quiet", false),
            grayscale = o.optBoolean("gray", false),
            lengthMinutes = o.optInt("length", 25),
        )

        // A ":" can't be in a package name, so these never clash with an app.
        private const val GROUP_PREFIX = "group:"
        const val FOCUS_ID = "mode:focus"
        const val BEDTIME_ID = "mode:bedtime"

        fun kindOf(id: String) = when {
            id == FOCUS_ID -> RuleKind.FOCUS
            id == BEDTIME_ID -> RuleKind.BEDTIME
            id.startsWith(GROUP_PREFIX) -> RuleKind.GROUP
            else -> RuleKind.APP
        }

        fun newGroupId() = GROUP_PREFIX + java.util.UUID.randomUUID()

        /** What a rule starts out as, before the user has set anything. */
        fun default(id: String) = when (kindOf(id)) {
            RuleKind.APP -> AppRule(id)
            RuleKind.GROUP -> AppRule(id, blockMode = BlockMode.WAIT)
            RuleKind.FOCUS -> AppRule(id, blockMode = BlockMode.WAIT, waitSeconds = 30)
            RuleKind.BEDTIME -> AppRule(id, blockMode = BlockMode.WAIT, enabled = false,
                windows = listOf(Window(Window.ALL_DAYS, 22 * 60, 7 * 60)),
                quiet = true, grayscale = true)
        }
    }
}

private fun JSONArray?.toWindowList(): List<Window> {
    if (this == null) return emptyList()
    return (0 until length()).map { Window.fromJson(getJSONObject(it)) }
}
