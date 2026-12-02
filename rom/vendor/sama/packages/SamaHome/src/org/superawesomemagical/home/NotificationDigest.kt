// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.home

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.text.format.DateFormat
import java.util.Calendar

/**
 * Notification digest (ROADMAP Phase 6, notification batching, D73): notifications from the apps
 * the person picks wait quietly (Android's own snooze) until the next delivery time, then arrive
 * together. Calls, alarms, reminders, navigation, ongoing notifications and full-screen ones are
 * never held. Notification access is granted only while the digest is on.
 */
object NotificationDigest {
    private const val PREFS = "digest"
    private const val KEY_ON = "on"
    private const val KEY_TIMES = "times" // minutes after midnight, comma-separated
    private const val KEY_APPS = "apps"
    private const val KEY_HELD = "held"
    private const val KEY_HELD_UNTIL = "held_until"
    private const val CHANNEL = "digest"
    private const val SUMMARY_ID = 1
    private const val SUMMARY_TAG = "digest"
    /** Right after a delivery time, nothing is held, so what was waiting can come through. */
    private const val GRACE_MS = 3 * 60_000L
    val DEFAULT_TIMES = listOf(9 * 60, 13 * 60, 18 * 60)

    private val NEVER_HELD = setOf(
        Notification.CATEGORY_CALL, Notification.CATEGORY_ALARM, Notification.CATEGORY_REMINDER,
        Notification.CATEGORY_NAVIGATION, Notification.CATEGORY_TRANSPORT,
        Notification.CATEGORY_STOPWATCH, Notification.CATEGORY_SYSTEM)

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isOn(context: Context) = prefs(context).getBoolean(KEY_ON, false)

    fun times(context: Context): List<Int> =
        prefs(context).getString(KEY_TIMES, null)?.split(',')?.mapNotNull { it.toIntOrNull() }?.sorted()
            ?: DEFAULT_TIMES

    fun setTimes(context: Context, times: List<Int>) =
        prefs(context).edit().putString(KEY_TIMES, times.distinct().sorted().joinToString(",")).apply()

    fun apps(context: Context): Set<String> = prefs(context).getStringSet(KEY_APPS, emptySet())!!

    fun setApp(context: Context, pkg: String, held: Boolean) {
        val apps = apps(context).toMutableSet()
        if (held) apps.add(pkg) else apps.remove(pkg)
        prefs(context).edit().putStringSet(KEY_APPS, apps).apply()
    }

    /** On: notification access for the listener. Off: access given back. */
    fun setOn(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_ON, on).apply()
        try {
            context.getSystemService(NotificationManager::class.java)?.setNotificationListenerAccessGranted(
                ComponentName(context, DigestListener::class.java), on, true)
        } catch (e: RuntimeException) {
            android.util.Log.w("SamaDigest", "Couldn't change notification access", e)
        }
    }

    /** The next delivery time from now (epoch ms). */
    fun nextDelivery(context: Context, now: Long = System.currentTimeMillis()): Long {
        val today = Calendar.getInstance().apply {
            timeInMillis = now; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val times = times(context).ifEmpty { DEFAULT_TIMES }
        for (day in 0..1) {
            for (t in times) {
                val at = today + day * 24 * 3600_000L + t * 60_000L
                if (at > now) return at
            }
        }
        return now + 24 * 3600_000L
    }

    /** Just after a delivery time: what was waiting is arriving now, so don't hold it again. */
    private fun inGrace(context: Context, now: Long): Boolean {
        val today = Calendar.getInstance().apply {
            timeInMillis = now; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return times(context).any { t -> now - (today + t * 60_000L) in 0 until GRACE_MS }
    }

    fun shouldHold(context: Context, sbn: StatusBarNotification): Boolean {
        if (!isOn(context) || sbn.packageName == context.packageName) return false
        if (sbn.packageName !in apps(context)) return false
        val n = sbn.notification
        if (sbn.isOngoing || n.flags and Notification.FLAG_FOREGROUND_SERVICE != 0) return false
        if (n.fullScreenIntent != null || n.category in NEVER_HELD) return false
        return !inGrace(context, System.currentTimeMillis())
    }

    /** One quiet line: "3 notifications waiting until 1:00 PM". It goes away at that time. */
    fun noteHeld(context: Context, until: Long) {
        val prefs = prefs(context)
        val count = if (prefs.getLong(KEY_HELD_UNTIL, 0L) == until) prefs.getInt(KEY_HELD, 0) + 1 else 1
        prefs.edit().putLong(KEY_HELD_UNTIL, until).putInt(KEY_HELD, count).apply()
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(
            CHANNEL, context.getString(R.string.digest), NotificationManager.IMPORTANCE_MIN))
        val time = DateFormat.getTimeFormat(context).format(java.util.Date(until))
        nm.notify(SUMMARY_TAG, SUMMARY_ID, Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_digest)
            .setContentTitle(context.resources.getQuantityString(R.plurals.digest_waiting, count, count, time))
            .setTimeoutAfter(until - System.currentTimeMillis())
            .setOnlyAlertOnce(true)
            .build())
    }
}

/** Holds notifications from the chosen apps until the next delivery time (D73). */
class DigestListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        try {
            if (!NotificationDigest.shouldHold(this, sbn)) return
            val until = NotificationDigest.nextDelivery(this)
            snoozeNotification(sbn.key, until - System.currentTimeMillis())
            NotificationDigest.noteHeld(this, until)
        } catch (e: RuntimeException) {
            android.util.Log.w("SamaDigest", "Couldn't hold a notification", e)
        }
    }
}
