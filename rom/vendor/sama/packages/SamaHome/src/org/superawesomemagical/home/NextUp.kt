// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.home

import android.Manifest
import android.content.BroadcastReceiver
import android.content.ContentProvider
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.CalendarContract
import android.provider.CalendarContract.Instances
import android.provider.Settings
import android.util.Log

/**
 * "Next up" on the lock screen (D97): the next day's calendar events and reminders. SystemUI reads
 * them through [NextUpProvider], picks the one worth showing and draws the line; only the system
 * may ask. Nothing is stored and nothing leaves the phone.
 */
object NextUp {
    private const val TAG = "NextUp"
    /** SystemUI reads the same setting. */
    const val SETTING = "sama_lockscreen_next_up"
    const val GREETING_SETTING = "sama_lockscreen_greeting"
    val URI: Uri = Uri.parse("content://org.superawesomemagical.home.nextup/items")
    val COLUMNS = arrayOf("title", "start", "end", "kind")
    // The kinds, as in SystemUI's SamaNextUp.
    private const val EVENT = 0
    private const val REMINDER = 1
    private const val WEATHER = 2
    private const val AHEAD_MS = 24 * 60 * 60_000L

    fun isOn(context: Context, setting: String) =
        Settings.Secure.getInt(context.contentResolver, setting, 1) != 0

    fun setOn(context: Context, setting: String, on: Boolean) {
        Settings.Secure.putInt(context.contentResolver, setting, if (on) 1 else 0)
        changed(context)
    }

    fun mayReadCalendar(context: Context) =
        context.checkSelfPermission(Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    /** Tells the lock screen to look again. */
    fun changed(context: Context) = context.contentResolver.notifyChange(URI, null)

    fun rows(context: Context): Cursor {
        val rows = MatrixCursor(COLUMNS)
        val now = System.currentTimeMillis()
        if (isOn(context, SETTING)) addNext(context, now, rows)
        if (isOn(context, WeatherGlance.SETTING)) {
            WeatherGlance.read(context)?.let {
                rows.addRow(arrayOf<Any>(it.text, now, it.validUntil, WEATHER))
            }
        }
        return rows
    }

    private fun addNext(context: Context, now: Long, rows: MatrixCursor) {
        // One that has rung already shows as a notification.
        for (r in Reminders.all(context)) {
            if (!r.nagging && r.due > now && r.due <= now + AHEAD_MS) {
                rows.addRow(arrayOf<Any>(r.text, r.due, r.due, REMINDER))
            }
        }
        if (mayReadCalendar(context)) {
            try {
                addEvents(context, now, rows)
            } catch (e: Exception) {
                // No calendar storage, or it's busy: reminders still work.
                Log.w(TAG, "Could not read the calendar", e)
            }
        }
    }

    private fun addEvents(context: Context, now: Long, rows: MatrixCursor) {
        val uri = Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, now)
            ContentUris.appendId(it, now + AHEAD_MS)
        }.build()
        val columns = arrayOf(Instances.TITLE, Instances.BEGIN, Instances.END,
            Instances.ACCESS_LEVEL, Instances.STATUS, Instances.SELF_ATTENDEE_STATUS)
        context.contentResolver.query(uri, columns,
            "${Instances.ALL_DAY} = 0 AND ${Instances.VISIBLE} = 1", null,
            "${Instances.BEGIN} ASC")?.use { c ->
            while (c.moveToNext()) {
                // Checked here, not in the query: both can be empty.
                if (!c.isNull(4) && c.getInt(4) == Instances.STATUS_CANCELED) continue
                if (c.getInt(5) == CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED) continue
                val access = c.getInt(3)
                val private = access == Instances.ACCESS_PRIVATE ||
                    access == Instances.ACCESS_CONFIDENTIAL
                rows.addRow(arrayOf<Any>(
                    if (private) "" else c.getString(0).orEmpty(), c.getLong(1), c.getLong(2),
                    EVENT))
            }
        }
    }
}

/** Read-only, and only for the system (see the manifest). */
class NextUpProvider : ContentProvider() {
    override fun onCreate() = true

    override fun query(uri: Uri, projection: Array<String>?, selection: String?,
            selectionArgs: Array<String>?, sortOrder: String?): Cursor = NextUp.rows(context!!)

    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?,
            selectionArgs: Array<String>?) = 0
}

/** An event was added, moved or removed. */
class CalendarChangedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_PROVIDER_CHANGED) NextUp.changed(context)
    }
}
