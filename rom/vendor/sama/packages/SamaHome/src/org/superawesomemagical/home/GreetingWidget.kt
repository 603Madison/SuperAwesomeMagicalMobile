// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.home

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.os.UserManager
import android.provider.AlarmClock
import android.text.SpannableStringBuilder
import android.text.format.DateFormat
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.util.Log
import android.widget.RemoteViews
import java.util.Calendar

/**
 * The SAM greeting (D67): "Good morning, Sam" with the first name in purple, the date in blue
 * and the next alarm, like the greeting card on SuperAwesomeMagicalLinux's dashboard. The same
 * words and name rules as the lock screen greeting. Tapping it opens the alarms.
 */
class GreetingWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        update(context, manager, ids)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_LOCALE_CHANGED,
            AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED, ACTION_REFRESH -> updateAll(context)
        }
    }

    override fun onDisabled(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(refreshIntent(context))
    }

    companion object {
        private const val TAG = "SamaGreeting"
        private const val ACTION_REFRESH = "org.superawesomemagical.home.REFRESH_GREETING"
        /** Hours where the greeting changes: morning, afternoon, evening, night. */
        private val BOUNDARIES = intArrayOf(5, 12, 17, 21)

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, GreetingWidget::class.java))
            if (ids.isNotEmpty()) update(context, manager, ids)
        }

        private fun update(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val views = RemoteViews(context.packageName, R.layout.greeting_widget)
            views.setTextViewText(R.id.greeting, greeting(context))
            val alarm = nextAlarm(context)
            views.setTextViewText(R.id.alarm, alarm ?: "")
            views.setViewVisibility(R.id.alarm, if (alarm == null) android.view.View.GONE else android.view.View.VISIBLE)
            // OpenDyslexic is wide too: a short date leaves room for the alarm's time.
            val date = context.getString(
                if (alarm != null && isTallFont()) R.string.date_format_short else R.string.date_format)
            views.setCharSequence(R.id.date, "setFormat12Hour", date)
            views.setCharSequence(R.id.date, "setFormat24Hour", date)
            val reminder = showNextReminder(context, views)
            // Three lines of a tall font (OpenDyslexic) don't fit: the reminder matters more.
            views.setViewVisibility(R.id.date_row,
                if (reminder && isTallFont()) android.view.View.GONE else android.view.View.VISIBLE)
            openAlarmsOnTap(context, views)
            manager.updateAppWidget(ids, views)
            scheduleNextRefresh(context)
        }

        /** Lexend's lines are 1.25 times the text size, OpenDyslexic's 1.82 times. */
        private fun isTallFont(): Boolean {
            val metrics = Paint().apply { textSize = 100f }.fontMetrics
            return metrics.descent - metrics.ascent > 150f
        }

        /** "Good morning, Sam"; just "Good morning" without a name (or with the default "Owner"). */
        private fun greeting(context: Context): CharSequence {
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            val part = context.getString(when (hour) {
                in 5..11 -> R.string.greeting_morning
                in 12..16 -> R.string.greeting_afternoon
                in 17..20 -> R.string.greeting_evening
                else -> R.string.greeting_night
            })
            val name = firstName(context) ?: return part
            val text = SpannableStringBuilder(context.getString(R.string.greeting_with_name, part, name))
            val start = text.toString().lastIndexOf(name)
            if (start >= 0) {
                text.setSpan(ForegroundColorSpan(context.getColor(R.color.name)), start, start + name.length, 0)
                text.setSpan(StyleSpan(Typeface.BOLD), start, start + name.length, 0)
            }
            return text
        }

        private fun firstName(context: Context): String? {
            val name = try {
                context.getSystemService(UserManager::class.java)?.userName?.trim()
            } catch (e: SecurityException) {
                Log.w(TAG, "Can't read the user's name", e)
                null
            }
            if (name.isNullOrEmpty()) return null
            // Android's default name for the first user; not a name to greet anyone with.
            val owner = context.resources.getIdentifier("owner_name", "string", "android")
            if (owner != 0 && name == context.getString(owner)) return null
            return name.substringBefore(' ')
        }

        /**
         * The next reminder (D72) with a live countdown, for time blindness: "Take meds  in 24:59"
         * when it's due within 12 hours, or "Now: Take meds" while it's ringing. Returns whether there is one to show.
         */
        private fun showNextReminder(context: Context, views: RemoteViews): Boolean {
            val now = System.currentTimeMillis()
            val all = Reminders.all(context)
            val ringing = all.firstOrNull { it.nagging }
            val next = all.filter { !it.nagging && it.due > now }.minByOrNull { it.due }
            when {
                ringing != null -> {
                    views.setTextViewText(R.id.reminder,
                        context.getString(R.string.widget_reminder_now, ringing.text))
                    views.setViewVisibility(R.id.reminder_countdown, android.view.View.GONE)
                    views.setViewVisibility(R.id.reminder_row, android.view.View.VISIBLE)
                }
                next != null && next.due - now <= 12 * 60 * 60 * 1000L -> {
                    views.setTextViewText(R.id.reminder,
                        context.getString(R.string.widget_reminder_next, next.text))
                    val base = android.os.SystemClock.elapsedRealtime() + (next.due - now)
                    views.setChronometer(R.id.reminder_countdown, base, null, true)
                    views.setChronometerCountDown(R.id.reminder_countdown, true)
                    views.setViewVisibility(R.id.reminder_countdown, android.view.View.VISIBLE)
                    views.setViewVisibility(R.id.reminder_row, android.view.View.VISIBLE)
                }
                else -> {
                    views.setViewVisibility(R.id.reminder_row, android.view.View.GONE)
                    return false
                }
            }
            return true
        }

        /** "Next alarm 7:00 AM" when an alarm is set within the next day, else null. */
        private fun nextAlarm(context: Context): String? {
            val info = context.getSystemService(AlarmManager::class.java)?.nextAlarmClock ?: return null
            if (info.triggerTime - System.currentTimeMillis() > 24 * 60 * 60 * 1000L) return null
            val time = DateFormat.getTimeFormat(context).format(java.util.Date(info.triggerTime))
            val text = if (isTallFont()) R.string.next_alarm_short else R.string.next_alarm
            return context.getString(text, time)
        }

        private fun openAlarmsOnTap(context: Context, views: RemoteViews) {
            val alarms = Intent(AlarmClock.ACTION_SHOW_ALARMS)
            if (alarms.resolveActivity(context.packageManager) == null) return
            views.setOnClickPendingIntent(android.R.id.background, PendingIntent.getActivity(
                context, 0, alarms, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        }

        private fun refreshIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context, 0,
            Intent(context, GreetingWidget::class.java).setAction(ACTION_REFRESH),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        /** Wakes us (inexactly, without waking the phone) when the greeting should change next. */
        private fun scheduleNextRefresh(context: Context) {
            val now = Calendar.getInstance()
            val next = Calendar.getInstance().apply {
                set(Calendar.MINUTE, 0); set(Calendar.SECOND, 5); set(Calendar.MILLISECOND, 0)
                val hour = now.get(Calendar.HOUR_OF_DAY)
                val nextHour = BOUNDARIES.firstOrNull { it > hour }
                if (nextHour != null) {
                    set(Calendar.HOUR_OF_DAY, nextHour)
                } else {
                    add(Calendar.DAY_OF_YEAR, 1); set(Calendar.HOUR_OF_DAY, BOUNDARIES[0])
                }
            }
            context.getSystemService(AlarmManager::class.java)?.setWindow(
                AlarmManager.RTC, next.timeInMillis, 5 * 60 * 1000L, refreshIntent(context))
        }
    }
}
