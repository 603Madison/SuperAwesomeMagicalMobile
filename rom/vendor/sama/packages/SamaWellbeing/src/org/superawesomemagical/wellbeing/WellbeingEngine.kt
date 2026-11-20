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

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.SuspendDialogInfo
import android.text.format.DateFormat
import android.util.Log
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * The decision-maker: given the saved rules and today's usage, it works out which managed apps
 * should be blocked right now, suspends or releases them, and schedules the next wake-up (a window
 * boundary, a pending loosening, or midnight). Daily limits also arrive as usage-observer
 * callbacks. Everything runs on the service's single thread.
 */
class WellbeingEngine(private val context: Context) {

    private val store = WellbeingStore.get(context)
    private val pm = context.packageManager
    private val usage = context.getSystemService(UsageStatsManager::class.java)
    private val alarms = context.getSystemService(AlarmManager::class.java)

    enum class Reason { SCHEDULE, LIMIT }

    /** Recompute every managed app's state and apply it. Call on every event. */
    fun apply() {
        val now = TrustedClock.now()
        store.promoteDuePending(now)
        store.clearExpiredAllowances(now)

        val usedToday = usageTodayMinutes()
        val toBlock = ArrayList<String>()
        val toRelease = ArrayList<String>()

        val managed = store.managedPackages()
        // Release anything we had suspended that is no longer managed (rule removed).
        for (pkg in store.suspendedSet() - managed) {
            if (releaseIfNeeded(pkg)) toRelease.add(pkg) else store.markReleased(pkg)
        }

        for (pkg in managed) {
            val rule = store.effectiveRule(pkg) ?: continue
            val reason = blockReason(rule, usedToday[pkg] ?: 0, now)
            if (reason != null && store.allowedUntil(pkg) <= now) {
                if (suspendIfNeeded(pkg, rule, reason, now)) toBlock.add(pkg)
            } else {
                if (releaseIfNeeded(pkg)) toRelease.add(pkg)
            }
        }
        if (toBlock.isNotEmpty()) Log.i(TAG, "blocked: $toBlock")
        if (toRelease.isNotEmpty()) Log.i(TAG, "released: $toRelease")

        registerLimitObservers(usedToday, now)
        scheduleNextWake(now)
    }

    /** Why [rule] should be blocked now, or null if it is allowed. */
    private fun blockReason(rule: AppRule, usedMin: Int, now: Long): Reason? {
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        if (!rule.scheduleAllows(cal)) return Reason.SCHEDULE
        if (rule.hasLimit && usedMin >= rule.dailyLimitMinutes) return Reason.LIMIT
        return null
    }

    // ---------------------------------------------------------------- suspend / release

    private val suspendedByUs = HashSet<String>()

    private fun suspendIfNeeded(pkg: String, rule: AppRule, reason: Reason, now: Long): Boolean {
        if (isSuspendedByUs(pkg)) return false
        val dialog = buildDialog(pkg, rule, reason, now) ?: return false
        return try {
            val failed = pm.setPackagesSuspended(arrayOf(pkg), true, null, null, dialog)
            val ok = failed == null || !failed.contains(pkg)
            if (ok) { suspendedByUs.add(pkg); store.markSuspended(pkg) }
            ok
        } catch (e: Exception) {
            Log.e(TAG, "suspend $pkg failed", e); false
        }
    }

    private fun releaseIfNeeded(pkg: String): Boolean {
        if (!isSuspendedByUs(pkg)) return false
        return try {
            pm.setPackagesSuspended(arrayOf(pkg), false, null, null, null as SuspendDialogInfo?)
            suspendedByUs.remove(pkg); store.markReleased(pkg); true
        } catch (e: Exception) {
            Log.e(TAG, "release $pkg failed", e); false
        }
    }

    private fun isSuspendedByUs(pkg: String): Boolean = try {
        // We are the only thing that suspends these managed apps, so any suspension is ours.
        pm.isPackageSuspended(pkg)
    } catch (e: PackageManager.NameNotFoundException) { false }

    private fun buildDialog(pkg: String, rule: AppRule, reason: Reason, now: Long): SuspendDialogInfo? {
        val label = appLabel(pkg)
        val message = when (reason) {
            Reason.SCHEDULE -> {
                val next = nextAllowed(rule, now)
                if (next != null) context.getString(R.string.block_schedule_until, label, timeText(next))
                else context.getString(R.string.block_schedule, label)
            }
            Reason.LIMIT ->
                context.getString(R.string.block_limit, label, rule.dailyLimitMinutes)
        }
        // Android formats the title and message again with String.format, so a "%" in an app's
        // name (e.g. "100% Focus") would break the dialog. Escape it.
        val b = SuspendDialogInfo.Builder()
            .setIcon(R.drawable.ic_wellbeing)
            .setTitle(context.getString(R.string.block_title, label).replace("%", "%%"))
            .setMessage(message.replace("%", "%%"))
        when (rule.blockMode) {
            BlockMode.HARD -> { /* no way in; default dismiss only */ }
            BlockMode.PIN ->
                b.setNeutralButtonText(context.getString(R.string.block_open_with_pin))
                    .setNeutralButtonAction(SuspendDialogInfo.BUTTON_ACTION_MORE_DETAILS)
            BlockMode.WAIT ->
                b.setNeutralButtonText(context.getString(R.string.block_open_after_wait))
                    .setNeutralButtonAction(SuspendDialogInfo.BUTTON_ACTION_MORE_DETAILS)
        }
        return b.build()
    }

    // ---------------------------------------------------------------- usage

    /** Minutes of foreground time per package since midnight. Also powers the dashboard. */
    fun usageTodayMinutes(): Map<String, Int> {
        val start = startOfToday()
        val now = System.currentTimeMillis()
        return try {
            usage.queryAndAggregateUsageStats(start, now)
                .mapValues { (it.value.totalTimeInForeground / 60000L).toInt() }
        } catch (e: Exception) {
            Log.e(TAG, "usage query failed", e); emptyMap()
        }
    }

    private fun registerLimitObservers(usedToday: Map<String, Int>, now: Long) {
        var id = 1
        for (pkg in store.managedPackages()) {
            val rule = store.effectiveRule(pkg) ?: continue
            if (!rule.hasLimit) continue
            val remaining = rule.dailyLimitMinutes - (usedToday[pkg] ?: 0)
            try {
                usage.unregisterAppUsageObserver(id)
                if (remaining > 0 && store.allowedUntil(pkg) <= now) {
                    usage.registerAppUsageObserver(
                        id, arrayOf(pkg), remaining.toLong(), TimeUnit.MINUTES, wakePending(REQ_LIMIT))
                }
            } catch (e: Exception) {
                Log.e(TAG, "observer $pkg failed", e)
            }
            id++
        }
    }

    // ---------------------------------------------------------------- scheduling

    private fun scheduleNextWake(now: Long) {
        val candidates = ArrayList<Long>()
        candidates.add(nextMidnight(now))
        store.nextPendingAt()?.let { candidates.add(it) }
        for (pkg in store.managedPackages()) {
            val rule = store.effectiveRule(pkg) ?: continue
            nextBoundary(rule, now)?.let { candidates.add(it) }
            if (store.allowedUntil(pkg) > now) candidates.add(store.allowedUntil(pkg))
        }
        // Decisions use trusted (network) time; the alarm runs on the phone's clock.
        val at = TrustedClock.toWallClock(candidates.filter { it > now }.minOrNull() ?: return)
        try {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, wakePending(REQ_ALARM))
        } catch (e: Exception) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, wakePending(REQ_ALARM))
        }
    }

    /** The next time this rule's allowed/blocked state flips, scanning the next 8 days. */
    private fun nextBoundary(rule: AppRule, now: Long): Long? {
        if (!rule.hasSchedule) return null
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        var state = rule.scheduleAllows(cal)
        // Step minute by minute is wasteful; step to each window edge within 8 days instead.
        var t = now
        val end = now + 8L * 24 * 3600_000L
        val probe = Calendar.getInstance()
        while (t < end) {
            t += 60_000L
            probe.timeInMillis = t
            val s = rule.scheduleAllows(probe)
            if (s != state) return t
            state = s
        }
        return null
    }

    private fun nextAllowed(rule: AppRule, now: Long): Long? {
        if (!rule.hasSchedule) return null
        val probe = Calendar.getInstance()
        var t = now
        val end = now + 8L * 24 * 3600_000L
        while (t < end) {
            probe.timeInMillis = t
            if (rule.scheduleAllows(probe)) return t
            t += 60_000L
        }
        return null
    }

    // ---------------------------------------------------------------- helpers

    fun appLabel(pkg: String): String = try {
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) { pkg }

    private fun timeText(millis: Long): String {
        val skeleton = if (DateFormat.is24HourFormat(context)) "EHm" else "Ehma"
        return DateFormat.format(
            DateFormat.getBestDateTimePattern(context.resources.configuration.locales[0], skeleton),
            millis).toString()
    }

    private fun startOfToday(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun nextMidnight(now: Long): Long = Calendar.getInstance().apply {
        timeInMillis = now
        add(Calendar.DAY_OF_YEAR, 1)
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun wakePending(req: Int): PendingIntent {
        val i = Intent(context, WellbeingReceiver::class.java).setAction(ACTION_WAKE)
        return PendingIntent.getBroadcast(
            context, req, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    companion object {
        private const val TAG = "SamaWellbeing"
        const val ACTION_WAKE = "org.superawesomemagical.wellbeing.WAKE"
        private const val REQ_ALARM = 100
        private const val REQ_LIMIT = 200
    }
}
