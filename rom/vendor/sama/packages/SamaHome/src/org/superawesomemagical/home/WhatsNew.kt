// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.home

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * "What's new" after an update (ROADMAP Phase 6, predictable updates, D71): once per update, a
 * quiet notification that opens a plain-language list of what changed. A new phone's first start
 * says nothing. A security-only update just says so, with the patch level.
 */
object WhatsNew {
    private const val PREFS = "whats_new"
    private const val KEY_BUILD = "build_time"
    private const val KEY_NOTES = "notes_id"
    private const val CHANNEL = "updates"
    private const val NOTIFICATION_ID = 1

    /** The notes in this build: their id (first line, "id: ...") and the text after it. */
    fun notes(context: Context): Pair<String, String> {
        val all = context.resources.openRawResource(R.raw.whats_new).bufferedReader().use { it.readText() }
        val first = all.substringBefore('\n')
        return if (first.startsWith("id:")) first.removePrefix("id:").trim() to all.substringAfter('\n').trim()
        else "" to all.trim()
    }

    /** "1 November 2026". */
    fun securityPatch(): String = try {
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(Build.VERSION.SECURITY_PATCH)
        SimpleDateFormat("d MMMM yyyy", Locale.getDefault()).format(date!!)
    } catch (e: Exception) {
        Build.VERSION.SECURITY_PATCH
    }

    fun hasNewNotes(context: Context): Boolean =
        notes(context).first != prefs(context).getString(KEY_NOTES, null)

    fun prefs(context: Context) = context.createDeviceProtectedStorageContext()
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** After each start: if this is a different build than last time, say so once. */
    fun checkAfterBoot(context: Context) {
        val prefs = prefs(context)
        val last = prefs.getLong(KEY_BUILD, 0L)
        if (last == Build.TIME) return
        prefs.edit().putLong(KEY_BUILD, Build.TIME).apply()
        // SAM Home's first start. On a new phone (its first boot) there's nothing "new" to tell.
        // On a phone that just got the first update with SAM Home, there is.
        val newPhone = last == 0L && android.provider.Settings.Global.getInt(
            context.contentResolver, android.provider.Settings.Global.BOOT_COUNT, 1) <= 1
        val newLooks = LookChanges.afterUpdate(context, newPhone)
        if (newPhone) {
            prefs.edit().putString(KEY_NOTES, notes(context).first).apply()
            return
        }
        notify(context, hasNewNotes(context) || newLooks > 0,
            newLooks > 0 && LookChanges.askFirst(context))
    }

    /** The notes were shown: a later security-only update won't repeat them. */
    fun markSeen(context: Context) {
        prefs(context).edit().putString(KEY_NOTES, notes(context).first).apply()
        context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
    }

    private fun notify(context: Context, newNotes: Boolean, looksWait: Boolean) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(
            CHANNEL, context.getString(R.string.whats_new_channel), NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(context, 0,
            Intent(context, WhatsNewActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val text = if (looksWait) context.getString(R.string.whats_new_looks_wait)
            else if (newNotes) context.getString(R.string.whats_new_notification_text)
            else context.getString(R.string.whats_new_security_only, securityPatch())
        nm.notify(NOTIFICATION_ID, Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_recent_changes)
            .setContentTitle(context.getString(R.string.whats_new_notification_title))
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build())
    }
}

/** After each start: What's new, and setting the reminders' alarms again. */
class WhatsNewBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        WhatsNew.checkAfterBoot(context)
        Reminders.rescheduleAll(context)
    }
}
