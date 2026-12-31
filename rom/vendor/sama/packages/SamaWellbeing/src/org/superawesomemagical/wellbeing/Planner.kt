// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.wellbeing

import java.util.Calendar

enum class Reason { SCHEDULE, LIMIT, FOCUS, BEDTIME }

/** An app should be paused, because of [reason] in [rule]. */
data class Verdict(val rule: AppRule, val reason: Reason)

/**
 * Works out which apps should be paused. No Android in here, so it can be tested on a computer.
 *
 * [used] is each app's time on screen today in milliseconds. [focusUntil] is when Focus ends (0 if
 * it's off). [neverPause] are apps that groups, Focus and Bedtime leave alone (phone, texts, alarm).
 */
class Planner(
    private val rules: List<AppRule>,
    private val used: Map<String, Long>,
    private val focusUntil: Long,
    private val neverPause: Set<String>,
) {
    /** Every app that some rule is about. */
    fun apps(): Set<String> = rules.flatMap { it.apps }.toSet()

    /** Why [pkg] is paused at [now], or null. If several rules pause it, the strictest wins. */
    fun verdict(pkg: String, now: Long): Verdict? = verdict(rulesFor(pkg), used, now)

    private fun rulesFor(pkg: String) = rules.filter {
        pkg in it.apps && (it.kind == RuleKind.APP || pkg !in neverPause)
    }

    private fun verdict(rules: List<AppRule>, used: Map<String, Long>, now: Long): Verdict? {
        if (rules.isEmpty()) return null
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        return rules.mapNotNull { r -> reason(r, used, now, cal)?.let { Verdict(r, it) } }
            .minWithOrNull(compareBy({ it.rule.blockMode.ordinal }, {
                if (it.rule.blockMode == BlockMode.WAIT) -it.rule.waitSeconds else 0
            }))
    }

    private fun reason(rule: AppRule, used: Map<String, Long>, now: Long, cal: Calendar): Reason? {
        if (!rule.enabled) return null
        if (rule.kind == RuleKind.FOCUS) return if (focusUntil > now) Reason.FOCUS else null
        if (!rule.scheduleAllows(cal))
            return if (rule.kind == RuleKind.BEDTIME) Reason.BEDTIME else Reason.SCHEDULE
        if (rule.hasLimit && usedMillis(rule, used) >= rule.dailyLimitMinutes * 60_000L)
            return Reason.LIMIT
        return null
    }

    /** Milliseconds left of [rule]'s daily limit. */
    fun limitLeft(rule: AppRule): Long = rule.dailyLimitMinutes * 60_000L - usedMillis(rule, used)

    private fun usedMillis(rule: AppRule, used: Map<String, Long>) =
        rule.apps.sumOf { used[it] ?: 0L }

    /** The next time nothing pauses [pkg] (up to 8 days ahead), or null. */
    fun nextFree(pkg: String, now: Long): Long? {
        val mine = rulesFor(pkg)
        val midnight = nextMidnight(now)
        var t = floorMinute(now)
        repeat(DAYS_AHEAD * 24 * 60) {
            // Daily limits start over at midnight.
            if (verdict(mine, if (t < midnight) used else emptyMap(), t) == null) return t
            t += 60_000L
        }
        return null
    }

    /** The next time a schedule starts or stops pausing apps, or Focus ends. */
    fun nextChange(now: Long): Long? {
        val times = rules.filter { it.restricts && it.hasSchedule }.mapNotNull { boundary(it, now) }
        val focusEnd = listOf(focusUntil).filter { it > now && it != Long.MAX_VALUE }
        return (times + focusEnd).minOrNull()
    }

    private fun boundary(rule: AppRule, now: Long): Long? {
        val probe = Calendar.getInstance().apply { timeInMillis = now }
        val state = rule.scheduleAllows(probe)
        var t = floorMinute(now)
        repeat(DAYS_AHEAD * 24 * 60) {
            t += 60_000L
            probe.timeInMillis = t
            if (rule.scheduleAllows(probe) != state) return t
        }
        return null
    }

    companion object {
        private const val DAYS_AHEAD = 8

        private fun floorMinute(t: Long) = t - t % 60_000L

        fun nextMidnight(now: Long): Long = Calendar.getInstance().apply {
            timeInMillis = now
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
