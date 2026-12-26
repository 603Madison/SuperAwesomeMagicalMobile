// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.wellbeing

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/** Runs on a computer: no Android needed. */
class PlannerTest {
    private val min = 60_000L
    private val group = AppRule("group:1", members = setOf("a", "b"), dailyLimitMinutes = 30,
        blockMode = BlockMode.WAIT)
    private val focus = AppRule(AppRule.FOCUS_ID, members = setOf("a", "phone"),
        blockMode = BlockMode.WAIT)
    private val bedtime = AppRule(AppRule.BEDTIME_ID, members = setOf("a"),
        windows = listOf(Window(Window.ALL_DAYS, 22 * 60, 7 * 60)), blockMode = BlockMode.PIN)

    /** A time on Wednesday 2026-12-16 (or [day] days later). */
    private fun at(h: Int, m: Int = 0, day: Int = 0) = Calendar.getInstance().apply {
        clear(); set(2026, Calendar.DECEMBER, 16 + day, h, m)
    }.timeInMillis

    private fun planner(vararg r: AppRule, used: Map<String, Long> = emptyMap(), focus: Long = 0) =
        Planner(r.toList(), used, focus, setOf("phone"))

    @Test fun groupLimitCountsAllItsApps() {
        val under = planner(group, used = mapOf("a" to 10 * min, "b" to 19 * min))
        assertNull(under.verdict("a", at(12)))
        assertEquals(min, under.limitLeft(group))
        val over = planner(group, used = mapOf("a" to 10 * min, "b" to 20 * min))
        assertEquals(Reason.LIMIT, over.verdict("a", at(12))?.reason)
        assertEquals(Reason.LIMIT, over.verdict("b", at(12))?.reason)
        assertNull(over.verdict("c", at(12)))
        assertEquals(at(0, day = 1), over.nextFree("a", at(12)))
    }

    @Test fun focusPausesOnlyWhileOn() {
        assertNull(planner(focus).verdict("a", at(12)))
        val on = planner(focus, focus = at(12, 25))
        assertEquals(Reason.FOCUS, on.verdict("a", at(12))?.reason)
        assertNull(on.verdict("a", at(12, 25)))
        assertEquals(at(12, 25), on.nextChange(at(12)))
        assertEquals(at(12, 25), on.nextFree("a", at(12)))
        assertNull(planner(focus, focus = Long.MAX_VALUE).nextChange(at(12)))
        assertNull(planner(focus, focus = Long.MAX_VALUE).nextFree("a", at(12)))
    }

    @Test fun modesNeverPausePhone() {
        assertNull(planner(focus, focus = at(13)).verdict("phone", at(12)))
        // A rule the user made for that one app still counts.
        val own = AppRule("phone", windows = listOf(Window(Window.ALL_DAYS, 0, 60)))
        assertEquals(Reason.SCHEDULE, planner(own).verdict("phone", at(12))?.reason)
    }

    @Test fun bedtimeWindowIsBlockedTime() {
        val p = planner(bedtime)
        assertNull(p.verdict("a", at(21, 59)))
        assertEquals(Reason.BEDTIME, p.verdict("a", at(22))?.reason)
        assertEquals(Reason.BEDTIME, p.verdict("a", at(6, 59))?.reason)
        assertNull(p.verdict("a", at(7)))
        assertEquals(at(22), p.nextChange(at(12)))
        assertEquals(at(7, day = 1), p.nextFree("a", at(23)))
        assertNull(planner(bedtime.copy(enabled = false)).verdict("a", at(23)))
    }

    @Test fun strictestRuleWins() {
        val hard = AppRule("a", windows = listOf(Window(Window.ALL_DAYS, 9 * 60, 10 * 60)))
        val p = planner(focus, bedtime, hard, focus = at(23, 30))
        assertEquals(hard, p.verdict("a", at(23))?.rule)
        // Free only once every rule lets it: bedtime ends at 7, its own hours start at 9.
        assertEquals(at(9, day = 1), p.nextFree("a", at(23)))
        val long = group.copy(waitSeconds = 300)
        val q = planner(focus, long, used = mapOf("a" to 60 * min), focus = at(13))
        assertEquals(long, q.verdict("a", at(12))?.rule)
    }

    @Test fun loosening() {
        assertTrue(group.copy(members = setOf("a")).isLooserThan(group))
        assertFalse(group.copy(members = setOf("a", "b", "c")).isLooserThan(group))
        assertTrue(group.copy(dailyLimitMinutes = 31).isLooserThan(group))
        assertFalse(group.copy(dailyLimitMinutes = 29, name = "x").isLooserThan(group))
        // Bedtime: shorter is looser, longer is stricter.
        fun hours(s: Int, e: Int) = bedtime.copy(windows = listOf(Window(Window.ALL_DAYS, s, e)))
        assertTrue(hours(23 * 60, 7 * 60).isLooserThan(bedtime))
        assertFalse(hours(21 * 60, 8 * 60).isLooserThan(bedtime))
        assertTrue(bedtime.copy(enabled = false).isLooserThan(bedtime))
        assertFalse(bedtime.isLooserThan(bedtime.copy(enabled = false)))
        assertFalse(bedtime.copy(quiet = true, grayscale = true).isLooserThan(bedtime))
        // Apps: as before.
        val app = AppRule("a", windows = listOf(Window(Window.ALL_DAYS, 60, 120)))
        assertTrue(app.copy(windows = listOf(Window(Window.ALL_DAYS, 90, 150))).isLooserThan(app))
        assertFalse(app.copy(windows = listOf(Window(Window.ALL_DAYS, 60, 90))).isLooserThan(app))
        assertTrue(AppRule("a").isLooserThan(app))
        assertTrue(app.copy(blockMode = BlockMode.WAIT).isLooserThan(app))
        // Swapping a limit for a schedule drops the limit.
        assertTrue(app.isLooserThan(AppRule("a", dailyLimitMinutes = 5)))
    }

    @Test fun savedAndLoaded() {
        for (r in listOf(group.copy(name = "Social \"x\""), focus.copy(lengthMinutes = 0),
            bedtime.copy(enabled = false, quiet = true), AppRule("a", dailyLimitMinutes = 5))) {
            assertEquals(r, AppRule.fromJson(JSONObject(r.toJson().toString())))
        }
        // A file from before groups existed.
        val old = AppRule.fromJson(JSONObject(
            """{"pkg":"a","windows":[{"d":127,"s":60,"e":120}],"limit":5,"block":"PIN","wait":60}"""))
        assertEquals(AppRule("a", listOf(Window(127, 60, 120)), 5, BlockMode.PIN), old)
    }
}
