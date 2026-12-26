// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// Reminders that keep coming back until you press Done (D72, on the flip: D85). Exact alarms, so
// they ring on time while the phone sleeps. Kept on the phone and set again after a restart.
package org.superawesomemagical.flip.home

import org.superawesomemagical.flip.ui.*
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

enum class Repeat(val label: String) { ONCE("Just once"), DAILY("Every day"), WEEKDAYS("Monday to Friday") }

/**
 * [due] is when it's meant for; [ringAt] is the next time it makes noise (later than [due] after a
 * snooze or while nagging). [minute] keeps a repeating one at the same clock time all year.
 */
data class Reminder(
    val id: Int, val text: String, val due: Long, val ringAt: Long, val minute: Int,
    val repeat: Repeat, val nagMinutes: Int, val ringing: Boolean,
) {
    fun json(): JSONObject = JSONObject().put("id", id).put("text", text).put("due", due).put("ringAt", ringAt)
        .put("minute", minute).put("repeat", repeat.name).put("nag", nagMinutes).put("ringing", ringing)

    companion object {
        fun from(o: JSONObject) = Reminder(o.getInt("id"), o.getString("text"), o.getLong("due"), o.getLong("ringAt"),
            o.getInt("minute"), Repeat.valueOf(o.getString("repeat")), o.getInt("nag"), o.getBoolean("ringing"))
    }
}

class Reminders(context: Context) {
    private val context = context.applicationContext
    private val sp = this.context.getSharedPreferences("reminders", Context.MODE_PRIVATE)
    private val alarms = this.context.getSystemService(AlarmManager::class.java)
    private val notes = this.context.getSystemService(NotificationManager::class.java)

    fun all(): List<Reminder> {
        val a = JSONArray(sp.getString("list", "[]"))
        return (0 until a.length()).map { Reminder.from(a.getJSONObject(it)) }.sortedBy { it.due }
    }

    fun get(id: Int) = all().firstOrNull { it.id == id }
    fun ringing() = all().firstOrNull { it.ringing }

    // commit, not apply: the process may be gone right after an alarm.
    private fun save(list: List<Reminder>) {
        sp.edit().putString("list", JSONArray().apply { list.forEach { put(it.json()) } }.toString()).commit()
    }

    private fun put(r: Reminder) { save(all().filter { it.id != r.id } + r); schedule(r) }

    fun add(text: String, due: Long, repeat: Repeat, nagMinutes: Int = 10) {
        val id = sp.getInt("nextId", 1)
        sp.edit().putInt("nextId", id + 1).commit()
        put(Reminder(id, text, due, due, minuteOf(due), repeat, nagMinutes, false))
    }

    fun change(r: Reminder, due: Long = r.due, repeat: Repeat = r.repeat, nagMinutes: Int = r.nagMinutes) {
        notes.cancel(r.id)
        put(r.copy(due = due, ringAt = due, minute = minuteOf(due), repeat = repeat, nagMinutes = nagMinutes, ringing = false))
    }

    fun delete(id: Int) {
        alarms.cancel(alarmIntent(id)); notes.cancel(id)
        save(all().filter { it.id != id })
    }

    /** Done: one-time ones go away; repeating ones move to their next day. */
    fun done(id: Int) {
        val r = get(id) ?: return
        notes.cancel(id)
        if (r.repeat == Repeat.ONCE) { delete(id); return }
        val next = next(r.minute, r.repeat, maxOf(System.currentTimeMillis(), r.due))
        put(r.copy(due = next, ringAt = next, ringing = false))
    }

    fun snooze(id: Int, minutes: Int = 10) {
        val r = get(id) ?: return
        notes.cancel(id)
        put(r.copy(ringAt = System.currentTimeMillis() + minutes * 60_000L, ringing = false))
    }

    /** It's time (or time to nag again). */
    fun ring(id: Int) {
        val r = get(id) ?: return
        if (r.ringAt > System.currentTimeMillis() + 1000) { schedule(r); return }  // an old alarm
        put(r.copy(ringAt = System.currentTimeMillis() + r.nagMinutes * 60_000L, ringing = true))
        notes.createNotificationChannel(NotificationChannel(CHANNEL, "Reminders", NotificationManager.IMPORTANCE_HIGH)
            .apply { enableVibration(true) })
        val open = PendingIntent.getActivity(context, id, RingActivity.intent(context, id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        // Cancel first: an update to a notification that's already up may stay silent.
        notes.cancel(id)
        notes.notify(id, Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_reminder)
            .setContentTitle(r.text)
            .setContentText("To finish it, go to the home screen")
            .setCategory(Notification.CATEGORY_REMINDER)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setContentIntent(open)
            .setFullScreenIntent(open, true)
            .build())
        unseen = id
        onRing?.invoke()
    }

    /** After a restart, an update or a clock change. Anything overdue rings straight away. */
    fun rescheduleAll() = all().forEach { schedule(it) }

    private fun schedule(r: Reminder) =
        alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, r.ringAt, alarmIntent(r.id))

    private fun alarmIntent(id: Int): PendingIntent = PendingIntent.getBroadcast(context, id,
        Intent(context, ReminderReceiver::class.java).setAction(ReminderReceiver.RING).putExtra("id", id),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    /** For the home screen: "Now: Take meds" or "Take meds in 25 min" (within 12 hours). */
    fun glance(): String? {
        ringing()?.let { return "Now: ${it.text}" }
        val now = System.currentTimeMillis()
        val r = all().minByOrNull { it.ringAt }?.takeIf { it.ringAt - now < 12 * 3_600_000L } ?: return null
        val min = ((r.ringAt - now + 59_999) / 60_000).coerceAtLeast(1)
        return "${r.text} in " + if (min < 60) "$min min" else "${min / 60} h" + if (min % 60 > 0) " ${min % 60} min" else ""
    }

    companion object {
        const val CHANNEL = "reminders"
        /** The last one that rang, until its screen has been seen: Home brings it up if not. */
        @Volatile var unseen: Int? = null
        /**
         * Set while the home screen is showing. With the screen on, Android only shows a banner,
         * and keys can't reach a banner, so Home opens the reminder itself. In other apps we leave
         * it at the banner: popping up over someone's typing would eat their key presses.
         */
        var onRing: (() -> Unit)? = null

        fun minuteOf(at: Long): Int = Calendar.getInstance().run { timeInMillis = at; get(Calendar.HOUR_OF_DAY) * 60 + get(Calendar.MINUTE) }

        /** The next time it's [minute] o'clock after [after], on a day [repeat] allows. */
        fun next(minute: Int, repeat: Repeat, after: Long): Long {
            val c = Calendar.getInstance().apply {
                timeInMillis = after
                set(Calendar.HOUR_OF_DAY, minute / 60); set(Calendar.MINUTE, minute % 60)
                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            fun weekend() = c.get(Calendar.DAY_OF_WEEK).let { it == Calendar.SATURDAY || it == Calendar.SUNDAY }
            while (c.timeInMillis <= after || (repeat == Repeat.WEEKDAYS && weekend())) c.add(Calendar.DAY_OF_YEAR, 1)
            return c.timeInMillis
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reminders = Reminders(context)
        if (intent.action == RING) reminders.ring(intent.getIntExtra("id", 0)) else reminders.rescheduleAll()
    }
    companion object { const val RING = "org.superawesomemagical.flip.home.RING" }
}
