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
import android.app.usage.UsageEvents
import android.app.usage.UsageStats
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.SuspendDialogInfo
import android.provider.AlarmClock
import android.provider.Telephony
import android.telecom.TelecomManager
import android.text.format.DateFormat
import android.text.format.DateUtils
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

    /** Recompute every managed app's state and apply it. Call on every event. */
    fun apply() = synchronized(LOCK) {
        val now = TrustedClock.now()
        store.promoteDuePending(now)
        store.clearExpiredAllowances(now)

        val used = usageTodayMillis()
        val rules = store.allRules()
        val planner = Planner(rules, used, store.focusUntil(now), neverPause())
        val blocked = ArrayList<String>()
        val released = ArrayList<String>()

        val apps = planner.apps()
        if (!leftoversChecked) {
            leftoversChecked = true
            released.addAll(releaseLeftovers(apps + store.suspendedSet()))
        }
        // Release anything we paused that no rule is about any more.
        for (pkg in store.suspendedSet() - apps) {
            if (releaseIfNeeded(pkg)) released.add(pkg) else store.markReleased(pkg)
        }
        for (pkg in apps) {
            val verdict = planner.verdict(pkg, now)
            // "Open with PIN / after a wait" lets an app in for a few minutes, but not past a
            // rule with no way in.
            val letIn = store.allowedUntil(pkg) > now && verdict?.rule?.blockMode != BlockMode.HARD
            if (verdict != null && !letIn) {
                if (suspendIfNeeded(pkg, verdict, planner, now)) blocked.add(pkg)
            } else {
                if (releaseIfNeeded(pkg)) released.add(pkg)
            }
        }
        if (blocked.isNotEmpty()) Log.i(TAG, "blocked: $blocked")
        if (released.isNotEmpty()) Log.i(TAG, "released: $released")

        registerLimitObservers(rules, planner)
        scheduleNextWake(planner, apps, now)
        ModeEffects(context).apply(rules, store.isFocusOn(now), now)
        FocusTile.refresh(context)
    }

    /** Why [pkg] should be paused right now, or null. */
    fun verdict(pkg: String): Verdict? {
        val now = TrustedClock.now()
        return Planner(store.allRules(), usageTodayMillis(), store.focusUntil(now), neverPause())
            .verdict(pkg, now)
    }

    /**
     * Apps that groups, Focus and Bedtime never pause, even if picked: a paused app can't ring, so
     * this keeps calls, texts and alarms working.
     */
    fun neverPause(): Set<String> {
        val out = HashSet<String>()
        out.add(context.packageName)
        out.add("com.android.settings")
        out.add("com.android.phone")
        out.add("com.android.emergency")
        try {
            context.getSystemService(TelecomManager::class.java)?.let { t ->
                t.defaultDialerPackage?.let { out.add(it) }
                t.systemDialerPackage?.let { out.add(it) }
            }
            Telephony.Sms.getDefaultSmsPackage(context)?.let { out.add(it) }
        } catch (e: Exception) {
            Log.w(TAG, "default phone and texting apps not known yet", e)
        }
        // Every app that can handle these, so a second alarm app is safe too.
        for (i in listOf(Intent(AlarmClock.ACTION_SET_ALARM), Intent(AlarmClock.ACTION_SHOW_ALARMS),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))) {
            pm.queryIntentActivities(i, PackageManager.MATCH_DIRECT_BOOT_AWARE or
                PackageManager.MATCH_DIRECT_BOOT_UNAWARE)
                .mapNotNullTo(out) { it.activityInfo?.packageName }
        }
        return out
    }

    // ---------------------------------------------------------------- suspend / release

    private fun suspendIfNeeded(pkg: String, v: Verdict, planner: Planner, now: Long): Boolean {
        val message = message(pkg, v, planner, now)
        // What the dialog says; if that changes while the app is paused, it's paused again so the
        // dialog is right. (Pausing always sends a broadcast, so don't do it for nothing.)
        val text = v.rule.blockMode.name + "|" + message
        val already = isSuspendedByUs(pkg)
        if (already && store.suspendedText(pkg) == text) return false
        return try {
            val failed = pm.setPackagesSuspended(
                arrayOf(pkg), true, null, null, buildDialog(pkg, v.rule, message))
            val ok = failed == null || !failed.contains(pkg)
            if (ok) store.markSuspended(pkg, text)
            ok && !already
        } catch (e: Exception) {
            Log.e(TAG, "suspend $pkg failed", e); false
        }
    }

    private fun releaseIfNeeded(pkg: String): Boolean {
        if (!isSuspendedByUs(pkg)) return false
        return try {
            pm.setPackagesSuspended(arrayOf(pkg), false, null, null, null as SuspendDialogInfo?)
            store.markReleased(pkg); true
        } catch (e: Exception) {
            Log.e(TAG, "release $pkg failed", e); false
        }
    }

    /**
     * Release apps we paused but have no note of, which happens when this app's data was cleared.
     * Without this they'd stay paused forever. Only undoes our own pauses: Android keeps track of
     * who paused what.
     */
    private fun releaseLeftovers(known: Set<String>): List<String> {
        val left = pm.getInstalledPackages(0).map { it.packageName }
            .filter { it !in known && isSuspendedByUs(it) }
        if (left.isEmpty()) return left
        return try {
            pm.setPackagesSuspended(left.toTypedArray(), false, null, null,
                null as SuspendDialogInfo?)
            left
        } catch (e: Exception) {
            Log.e(TAG, "releasing leftovers failed", e); emptyList()
        }
    }

    private fun isSuspendedByUs(pkg: String): Boolean = try {
        // We are the only thing that suspends these managed apps, so any suspension is ours.
        pm.isPackageSuspended(pkg)
    } catch (e: PackageManager.NameNotFoundException) { false }

    private fun message(pkg: String, v: Verdict, planner: Planner, now: Long): String {
        val label = appLabel(pkg)
        val until = planner.nextFree(pkg, now)?.let { timeText(it) }
        return when (v.reason) {
            Reason.SCHEDULE ->
                if (until != null) context.getString(R.string.block_schedule_until, label, until)
                else context.getString(R.string.block_schedule, label)
            Reason.LIMIT ->
                context.getString(R.string.block_limit,
                    if (v.rule.kind == RuleKind.GROUP) v.rule.name else label,
                    v.rule.dailyLimitMinutes)
            Reason.FOCUS ->
                if (until != null) context.getString(R.string.block_focus_until, label, until)
                else context.getString(R.string.block_focus, label)
            Reason.BEDTIME ->
                if (until != null) context.getString(R.string.block_bedtime_until, label, until)
                else context.getString(R.string.block_bedtime, label)
        }
    }

    private fun buildDialog(pkg: String, rule: AppRule, message: String): SuspendDialogInfo {
        val label = appLabel(pkg)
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

    /** Milliseconds of foreground time per package since midnight. */
    private fun usageTodayMillis(): Map<String, Long> {
        val start = startOfToday()
        val now = System.currentTimeMillis()
        return try {
            usage.queryAndAggregateUsageStats(start, now)
                .mapValues { it.value.totalTimeInForeground + openFor(it.value, start, now) }
        } catch (e: Exception) {
            Log.e(TAG, "usage query failed", e); emptyMap()
        }
    }

    /**
     * How long an app that's on screen right now has been there. Android only adds a visit to its
     * total once it ends, so without this a limit would never stop the app you're in.
     */
    private fun openFor(stats: UsageStats, start: Long, now: Long): Long {
        val open = (0 until stats.mActivities.size()).any {
            stats.mActivities.valueAt(it) == UsageEvents.Event.ACTIVITY_RESUMED
        }
        return if (open) (now - maxOf(stats.lastTimeUsed, start)).coerceAtLeast(0L) else 0L
    }

    /** Whole minutes per package since midnight, for the dashboard. */
    fun usageTodayMinutes(): Map<String, Int> =
        usageTodayMillis().mapValues { (it.value / 60000L).toInt() }

    private fun registerLimitObservers(rules: List<AppRule>, planner: Planner) {
        var id = 1
        for (rule in rules) {
            if (!rule.hasLimit || rule.apps.isEmpty()) continue
            val left = planner.limitLeft(rule)
            try {
                usage.unregisterAppUsageObserver(id)
                // Android wants at least a minute.
                if (left > 0) usage.registerAppUsageObserver(id, rule.apps.toTypedArray(),
                    left.coerceAtLeast(60_000L), TimeUnit.MILLISECONDS, wakePending(REQ_LIMIT))
            } catch (e: Exception) {
                Log.e(TAG, "observer for ${rule.packageName} failed", e)
            }
            id++
        }
    }

    // ---------------------------------------------------------------- scheduling

    private fun scheduleNextWake(planner: Planner, apps: Set<String>, now: Long) {
        val candidates = arrayListOf(Planner.nextMidnight(now))
        store.nextPendingAt()?.let { candidates.add(it) }
        planner.nextChange(now)?.let { candidates.add(it) }
        apps.mapTo(candidates) { store.allowedUntil(it) }
        // Decisions use trusted (network) time; the alarm runs on the phone's clock.
        val at = TrustedClock.toWallClock(candidates.filter { it > now }.minOrNull() ?: return)
        try {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, wakePending(REQ_ALARM))
        } catch (e: Exception) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, wakePending(REQ_ALARM))
        }
    }

    // ---------------------------------------------------------------- helpers

    fun appLabel(pkg: String): String = try {
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) { pkg }

    fun timeText(millis: Long): String {
        val time = if (DateFormat.is24HourFormat(context)) "Hm" else "hma"
        // The weekday only helps when it isn't today.
        val skeleton = if (DateUtils.isToday(millis)) time else "E$time"
        return DateFormat.format(
            DateFormat.getBestDateTimePattern(context.resources.configuration.locales[0], skeleton),
            millis).toString()
    }

    private fun startOfToday(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun wakePending(req: Int): PendingIntent {
        val i = Intent(context, WellbeingReceiver::class.java).setAction(ACTION_WAKE)
        return PendingIntent.getBroadcast(
            context, req, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    companion object {
        /** Once each time this app starts is enough. */
        @Volatile private var leftoversChecked = false
        private const val TAG = "SamaWellbeing"
        const val ACTION_WAKE = "org.superawesomemagical.wellbeing.WAKE"
        /** Alarms, limits and the screens can all ask at once; one at a time. */
        private val LOCK = Any()
        private const val REQ_ALARM = 100
        private const val REQ_LIMIT = 200
    }
}
