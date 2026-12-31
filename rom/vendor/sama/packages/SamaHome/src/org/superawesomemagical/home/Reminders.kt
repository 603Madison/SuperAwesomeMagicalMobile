// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.home

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

/**
 * Reminders that keep nagging until they're done (ROADMAP Phase 6, help with time blindness,
 * D72). At the set time a notification rings, with Done and Snooze; ignored or swiped away, it
 * comes back every few minutes (the person's choice) until Done. Daily reminders then move to
 * tomorrow. Alarms survive restarts.
 */
object Reminders {
    data class Reminder(
        val id: Int,
        val text: String,
        /** When it next rings (epoch ms). */
        val due: Long,
        val nagMinutes: Int,
        val daily: Boolean,
        /** It has rung and isn't Done yet. */
        val nagging: Boolean = false,
    )

    private const val PREFS = "reminders"
    private const val KEY_LIST = "list"
    private const val CHANNEL = "reminders"
    const val ACTION_RING = "org.superawesomemagical.home.REMINDER_RING"
    const val ACTION_DONE = "org.superawesomemagical.home.REMINDER_DONE"
    const val ACTION_SNOOZE = "org.superawesomemagical.home.REMINDER_SNOOZE"
    const val ACTION_DISMISSED = "org.superawesomemagical.home.REMINDER_DISMISSED"
    const val EXTRA_ID = "id"
    const val SNOOZE_MINUTES = 10
    val NAG_CHOICES = intArrayOf(5, 10, 15, 30)

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun all(context: Context): List<Reminder> {
        val json = prefs(context).getString(KEY_LIST, "[]")
        return try {
            val array = JSONArray(json)
            (0 until array.length()).map {
                val o = array.getJSONObject(it)
                Reminder(o.getInt("id"), o.getString("text"), o.getLong("due"),
                    o.getInt("nag"), o.optBoolean("daily"), o.optBoolean("nagging"))
            }.sortedBy { it.due }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun save(context: Context, list: List<Reminder>) {
        val array = JSONArray()
        list.forEach {
            array.put(JSONObject().put("id", it.id).put("text", it.text).put("due", it.due)
                .put("nag", it.nagMinutes).put("daily", it.daily).put("nagging", it.nagging))
        }
        // commit(), not apply(): the widget reads the list straight after.
        prefs(context).edit().putString(KEY_LIST, array.toString()).commit()
        GreetingWidget.updateAll(context)
        NextUp.changed(context)
    }

    private fun get(context: Context, id: Int) = all(context).firstOrNull { it.id == id }

    private fun put(context: Context, reminder: Reminder) {
        save(context, all(context).filter { it.id != reminder.id } + reminder)
        schedule(context, reminder)
    }

    /** Today at hour:minute, or tomorrow if that's already past. */
    fun nextTime(hour: Int, minute: Int): Long {
        val c = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        if (c.timeInMillis <= System.currentTimeMillis()) c.add(Calendar.DAY_OF_YEAR, 1)
        return c.timeInMillis
    }

    fun add(context: Context, text: String, due: Long, nagMinutes: Int, daily: Boolean) {
        val id = (all(context).maxOfOrNull { it.id } ?: 0) + 1
        put(context, Reminder(id, text, due, nagMinutes, daily))
    }

    fun delete(context: Context, id: Int) {
        save(context, all(context).filter { it.id != id })
        alarmManager(context)?.cancel(ringIntent(context, id))
        context.getSystemService(NotificationManager::class.java)?.cancel(TAG, id)
    }

    /** Done: a daily reminder moves to the same time tomorrow; a one-off one is removed. */
    fun done(context: Context, id: Int) {
        val r = get(context, id) ?: return
        context.getSystemService(NotificationManager::class.java)?.cancel(TAG, id)
        if (r.daily) {
            val c = Calendar.getInstance().apply { timeInMillis = r.due }
            put(context, r.copy(due = nextTime(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE)),
                nagging = false))
        } else {
            delete(context, id)
        }
    }

    fun snooze(context: Context, id: Int, minutes: Int) {
        val r = get(context, id) ?: return
        context.getSystemService(NotificationManager::class.java)?.cancel(TAG, id)
        val at = System.currentTimeMillis() + minutes * 60_000L
        save(context, all(context).filter { it.id != id } + r)
        setAlarm(context, id, at)
    }

    /** It rang: show it, and come back after the nag interval unless it's Done first. */
    fun ring(context: Context, id: Int) {
        val r = get(context, id) ?: return
        save(context, all(context).filter { it.id != id } + r.copy(nagging = true))
        notify(context, r)
        setAlarm(context, id, System.currentTimeMillis() + r.nagMinutes * 60_000L)
    }

    /** After a restart: alarms are gone, so set them again (an overdue one rings now). */
    fun rescheduleAll(context: Context) {
        for (r in all(context)) {
            if (r.nagging || r.due <= System.currentTimeMillis()) ring(context, r.id)
            else schedule(context, r)
        }
    }

    private fun schedule(context: Context, r: Reminder) = setAlarm(context, r.id, r.due)

    private fun setAlarm(context: Context, id: Int, at: Long) {
        alarmManager(context)?.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, ringIntent(context, id))
    }

    private fun alarmManager(context: Context) = context.getSystemService(AlarmManager::class.java)

    private fun broadcast(context: Context, action: String, id: Int) = PendingIntent.getBroadcast(
        context, id * 10 + action.hashCode().mod(10),
        Intent(context, ReminderReceiver::class.java).setAction(action).putExtra(EXTRA_ID, id),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun ringIntent(context: Context, id: Int) = broadcast(context, ACTION_RING, id)

    private const val TAG = "reminder"

    private fun notify(context: Context, r: Reminder) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(
            CHANNEL, context.getString(R.string.reminders), NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(context, 0,
            Intent(context, RemindersActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val time = DateFormat.getTimeFormat(context).format(java.util.Date(r.due))
        val again = context.getString(R.string.reminder_again, r.nagMinutes)
        nm.notify(TAG, r.id, Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_reminders)
            .setContentTitle(r.text)
            .setContentText(context.getString(R.string.reminder_due, time) + " · " + again)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setContentIntent(open)
            .setDeleteIntent(broadcast(context, ACTION_DISMISSED, r.id))
            .addAction(Notification.Action.Builder(null, context.getString(R.string.reminder_done),
                broadcast(context, ACTION_DONE, r.id)).build())
            .addAction(Notification.Action.Builder(null,
                context.getString(R.string.reminder_snooze, SNOOZE_MINUTES),
                broadcast(context, ACTION_SNOOZE, r.id)).build())
            .build())
    }
}

/** Rings, Done, Snooze, and swipes (which just wait for the next nag). Also restarts. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(Reminders.EXTRA_ID, -1)
        when (intent.action) {
            Reminders.ACTION_RING -> Reminders.ring(context, id)
            Reminders.ACTION_DONE -> Reminders.done(context, id)
            Reminders.ACTION_SNOOZE -> Reminders.snooze(context, id, Reminders.SNOOZE_MINUTES)
            // Swiped away: not Done, so the alarm set when it rang brings it back.
            Reminders.ACTION_DISMISSED -> {}
        }
    }
}
