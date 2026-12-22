// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// App limits (D85, after D49): rest hours, and a short wait before an app opens. This phone's
// system won't let us pause apps the way the main phone does, so it's SAM Home that holds them
// back. An app opened some other way (a notification, the phone's own menus) isn't held.
//
// Same rules as Wellbeing on the main phone: a stricter limit starts now, an easier one starts a
// day later, and calls and texts are never held.
package org.superawesomemagical.flip.home

import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.telecom.TelecomManager

/** Rest from [start] to [end] (minutes since midnight; equal = no rest hours), and a wait. */
data class Limit(val start: Int = 0, val end: Int = 0, val waitSeconds: Int = 0) {
    val hasRest get() = start != end
    val isNone get() = !hasRest && waitSeconds == 0

    fun restsAt(minute: Int): Boolean = when {
        !hasRest -> false
        start < end -> minute in start until end
        else -> minute >= start || minute < end   // over midnight
    }

    /** Does this allow anything [old] held back? */
    fun looserThan(old: Limit) =
        waitSeconds < old.waitSeconds || (0 until 24 * 60).any { old.restsAt(it) && !restsAt(it) }
}

class Limits(private val context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("limits", Context.MODE_PRIVATE)

    private fun read(key: String): Limit? = sp.getString(key, null)?.split(',')?.mapNotNull { it.toIntOrNull() }
        ?.takeIf { it.size == 3 }?.let { Limit(it[0], it[1], it[2]) }
    private fun write(l: Limit) = "${l.start},${l.end},${l.waitSeconds}"

    /** The limit in force now. A waiting change takes over once its day is up. */
    fun current(pkg: String): Limit {
        val due = sp.getLong("at:$pkg", 0)
        if (due != 0L && System.currentTimeMillis() >= due) apply(pkg, read("next:$pkg") ?: Limit())
        return read("now:$pkg") ?: Limit()
    }

    /** An easier limit that hasn't started yet, and when it will. */
    fun pending(pkg: String): Pair<Limit, Long>? {
        current(pkg)
        val due = sp.getLong("at:$pkg", 0)
        return if (due == 0L) null else (read("next:$pkg") ?: Limit()) to due
    }

    private fun apply(pkg: String, l: Limit) {
        sp.edit().remove("next:$pkg").remove("at:$pkg").apply {
            if (l.isNone) remove("now:$pkg") else putString("now:$pkg", write(l))
        }.apply()
    }

    /** Returns true if it started now, false if it starts in a day. */
    fun set(pkg: String, l: Limit): Boolean {
        if (!l.looserThan(current(pkg))) { apply(pkg, l); return true }
        sp.edit().putString("next:$pkg", write(l)).putLong("at:$pkg", System.currentTimeMillis() + DELAY_MS).apply()
        return false
    }

    fun cancelPending(pkg: String) = sp.edit().remove("next:$pkg").remove("at:$pkg").apply()

    fun limited(): Set<String> = sp.all.keys.filter { it.startsWith("now:") }.map { it.removePrefix("now:") }
        .filter { !current(it).isNone }.toSet()

    /** Calls, texts, contacts and the phone's settings are never held. */
    fun isExempt(pkg: String): Boolean {
        if (pkg == context.packageName || pkg == "com.android.settings") return true
        if (pkg == Telephony.Sms.getDefaultSmsPackage(context)) return true
        if (pkg == context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage) return true
        val pm = context.packageManager
        return listOf(Intent(Intent.ACTION_DIAL),
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CONTACTS))
            .any { pm.resolveActivity(it, 0)?.activityInfo?.packageName == pkg }
    }

    /** What to show instead of opening [intent], or null to open it. */
    fun gate(intent: Intent, label: String?): Intent? {
        val pkg = intent.component?.packageName
            ?: context.packageManager.resolveActivity(intent, 0)?.activityInfo?.packageName ?: return null
        val limit = current(pkg)
        if (limit.isNone || isExempt(pkg)) return null
        if (!limit.restsAt(minuteNow()) && limit.waitSeconds == 0) return null
        return Intent(context, HeldActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(HeldActivity.EXTRA_PKG, pkg)
            .putExtra(HeldActivity.EXTRA_LABEL, label ?: label(pkg))
            .putExtra(HeldActivity.EXTRA_OPEN, intent)
    }

    fun label(pkg: String): String = try {
        context.packageManager.run { getApplicationLabel(getApplicationInfo(pkg, 0)).toString() }
    } catch (e: android.content.pm.PackageManager.NameNotFoundException) { pkg }

    fun describe(l: Limit): String {
        val h24 = Prefs(context).use24h
        val parts = listOfNotNull(
            if (l.hasRest) "Rests ${Times.show(l.start, h24)} to ${Times.show(l.end, h24)}" else null,
            if (l.waitSeconds > 0) "${l.waitSeconds} second wait" else null,
        )
        return if (parts.isEmpty()) "No limits" else parts.joinToString(", ")
    }

    companion object {
        const val DELAY_MS = 24 * 60 * 60 * 1000L
        fun minuteNow(): Int = java.util.Calendar.getInstance().let {
            it.get(java.util.Calendar.HOUR_OF_DAY) * 60 + it.get(java.util.Calendar.MINUTE)
        }
    }
}
