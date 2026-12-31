// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// The home screen (D85): greeting, a big Lexend clock, the date, and only the things that need
// you (next alarm, unread texts, missed calls, low battery), or "You're all caught up".
//
// Keys: OK opens the app list. Number keys start dialing. The soft keys and the D-pad open
// whatever's set in Settings (Messages, Contacts, Camera, Notifications by default). Call opens
// the dialer. Back does nothing here, so you can't "fall off" the home screen.
package org.superawesomemagical.flip.home

import org.superawesomemagical.flip.ui.*
import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.BatteryManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.CallLog
import android.provider.Telephony
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.format.DateFormat
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.TextView
import java.util.Calendar
import java.util.Locale

class HomeActivity : Activity() {
    private lateinit var sam: Sam
    private lateinit var apps: Apps
    private lateinit var greeting: TextView
    private lateinit var glance: LinearLayout
    private val main = Handler(Looper.getMainLooper())

    private val tick = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = refresh()
    }
    private val observer = object : ContentObserver(main) {
        override fun onChange(selfChange: Boolean) = refresh()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        apps = Apps(this)
    }

    override fun onResume() {
        super.onResume()
        typed = ""
        showRinging()
        Reminders.onRing = { showRinging() }
        build()  // cheap, and picks up any change made in Settings
        refresh()
        registerReceiver(tick, IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_BATTERY_LOW)
            addAction(Intent.ACTION_BATTERY_OKAY)
            addAction(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED)
        })
        if (has(Manifest.permission.READ_SMS)) contentResolver.registerContentObserver(Telephony.Sms.CONTENT_URI, true, observer)
        if (has(Manifest.permission.READ_CALL_LOG)) contentResolver.registerContentObserver(CallLog.Calls.CONTENT_URI, true, observer)
    }

    override fun onPause() {
        super.onPause()
        Reminders.onRing = null
        unregisterReceiver(tick)
        contentResolver.unregisterContentObserver(observer)
    }

    private fun build() {
        val prefs = Prefs(this)
        sam = prefs.background.sam(this, prefs)
        val p = sam.p
        val picture = prefs.background.view(this)
        window.statusBarColor = p.bg
        window.navigationBarColor = p.bg
        window.decorView.setBackgroundColor(p.bg)

        val timePattern = if (sam.prefs.use24h) "HH:mm" else "h:mm"
        val clock = TextClock(this).apply {
            format12Hour = timePattern
            format24Hour = timePattern
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 56f * sam.scale)
            typeface = Fonts.lexend(this@HomeActivity, 300)
            setTextColor(p.text)
            includeFontPadding = false
        }
        val datePattern = DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEMMMd")
        val date = TextClock(this).apply {
            format12Hour = datePattern
            format24Hour = datePattern
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 16f * sam.scale)
            typeface = Fonts.lexend(this@HomeActivity, 400)
            setTextColor(p.date)
            includeFontPadding = false
        }
        greeting = sam.text(15f, 400, p.quiet)
        glance = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(sam.dp(16), sam.dp(8), sam.dp(16), sam.dp(8))
            addView(View(context), LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(greeting)
            addView(clock, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = sam.dp(6) })
            addView(date, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = sam.dp(4) })
            addView(glance, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = sam.dp(16) })
            addView(View(context), LinearLayout.LayoutParams(MATCH_PARENT, 0, 1.4f))
        }
        val leftLabel = Targets.shortLabel(apps, sam.prefs.shortcut("soft_left"))
        val rightLabel = Targets.shortLabel(apps, sam.prefs.shortcut("soft_right"))
        val bar = softKeyBar(sam, leftLabel, "Apps", rightLabel)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            if (picture == null) setBackgroundColor(p.bg)
            addView(content, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(bar, LinearLayout.LayoutParams(MATCH_PARENT, sam.dp(30)))
        }
        setContentView(FrameLayout(this).apply {
            picture?.let { addView(it, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)) }
            addView(root, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        })
        // TCL feature phones: labels go in TCL's own bottom bar, and ours is hidden.
        if (TclMenuBar.label(this, leftLabel, "Apps", rightLabel)) bar.visibility = View.GONE
    }

    /** Greeting and glance lines: called on resume, every minute, and when texts/calls change. */
    private fun refresh() {
        if (!::glance.isInitialized) return
        val p = sam.p
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val hello = when (hour) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..21 -> "Good evening"
            else -> "Good night"
        }
        val name = sam.prefs.name.substringBefore(' ')
        greeting.text = SpannableStringBuilder(hello).apply {
            if (name.isNotEmpty()) {
                append(", ")
                val start = length
                append(name)
                setSpan(ForegroundColorSpan(p.name), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }

        glance.removeAllViews()
        val lines = mutableListOf<Pair<String, Int>>()
        Reminders(this).glance()?.let { lines += it to p.date }
        nextAlarm()?.let { lines += it to p.date }
        unreadTexts().takeIf { it > 0 }?.let { lines += (if (it == 1) "1 unread text" else "$it unread texts") to p.text }
        missedCalls().takeIf { it > 0 }?.let { lines += (if (it == 1) "1 missed call" else "$it missed calls") to p.text }
        lowBattery()?.let { lines += it to p.text }
        if (lines.isEmpty()) lines += "You're all caught up" to p.quiet
        for ((s, color) in lines) {
            glance.addView(sam.text(14f, 400, color).apply { text = s; gravity = Gravity.START },
                LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = sam.dp(4) })
        }
    }

    /** Brings up a ringing reminder if its pop-up hasn't been seen yet. */
    private fun showRinging() {
        val id = Reminders.unseen ?: return
        Reminders.unseen = null
        startActivity(RingActivity.intent(this, id))
    }

    private fun nextAlarm(): String? {
        val next = getSystemService(AlarmManager::class.java).nextAlarmClock ?: return null
        val inMs = next.triggerTime - System.currentTimeMillis()
        if (inMs < 0) return null
        val pattern = if (sam.prefs.use24h) "HH:mm" else "h:mm a"
        val time = DateFormat.format(pattern, next.triggerTime)
        return if (inMs < 20 * 60 * 60 * 1000L) "Alarm $time" else "Alarm ${DateFormat.format("EEE", next.triggerTime)} $time"
    }

    private fun has(permission: String) = checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    private fun unreadTexts(): Int {
        if (!has(Manifest.permission.READ_SMS)) return 0
        return try {
            contentResolver.query(Telephony.Sms.Inbox.CONTENT_URI, arrayOf("_id"), "read = 0", null, null)
                ?.use { it.count } ?: 0
        } catch (e: Exception) { 0 }
    }

    private fun missedCalls(): Int {
        if (!has(Manifest.permission.READ_CALL_LOG)) return 0
        return try {
            contentResolver.query(CallLog.Calls.CONTENT_URI, arrayOf("_id"),
                "${CallLog.Calls.TYPE} = ? AND ${CallLog.Calls.NEW} = 1",
                arrayOf(CallLog.Calls.MISSED_TYPE.toString()), null)?.use { it.count } ?: 0
        } catch (e: Exception) { 0 }
    }

    private fun lowBattery(): String? {
        val b = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
        val level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val plugged = b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        if (level < 0 || plugged) return null
        val pct = level * 100 / scale.coerceAtLeast(1)
        return if (pct <= 20) "Battery low: $pct%" else null
    }

    /** Digits typed here, until a dialer is on screen: fast typing mustn't lose any. */
    private var typed = ""

    private fun type(key: Char) {
        typed += key
        when (Targets.dialer(this, sam.prefs, typed)) {
            Targets.TYPE_MAIN -> Targets.dial(this, typed, main = true)
            Targets.TYPE_ASK -> Dialogs.list(this, homeSam(this), "Call from", listOf(
                Row("Main number", number = 1) { Targets.dial(this, typed, main = true) },
                Row("This phone", number = 2) { Targets.dial(this, typed, main = false) },
            )).setOnCancelListener { typed = "" }
            else -> Targets.dial(this, typed, main = false)
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val prefs = sam.prefs
        TaughtKeys.target(prefs, event)?.let { if (event.repeatCount == 0) Targets.open(this, apps, it); return true }
        Keys.dialChar(keyCode)?.let { if (event.repeatCount == 0) type(it); return true }
        when {
            Keys.isOk(keyCode) -> Targets.open(this, apps, Targets.MENU)
            Keys.isSoftLeft(keyCode) -> Targets.open(this, apps, prefs.shortcut("soft_left"))
            Keys.isSoftRight(keyCode) -> Targets.open(this, apps, prefs.shortcut("soft_right"))
            keyCode == KeyEvent.KEYCODE_DPAD_UP -> Targets.open(this, apps, prefs.shortcut("up"))
            keyCode == KeyEvent.KEYCODE_DPAD_DOWN -> Targets.open(this, apps, prefs.shortcut("down"))
            keyCode == KeyEvent.KEYCODE_DPAD_LEFT -> Targets.open(this, apps, prefs.shortcut("left"))
            keyCode == KeyEvent.KEYCODE_DPAD_RIGHT -> Targets.open(this, apps, prefs.shortcut("right"))
            keyCode == KeyEvent.KEYCODE_CALL -> Targets.open(this, apps, Targets.PHONE)
            keyCode == KeyEvent.KEYCODE_BACK -> Unit  // stay home
            else -> return super.onKeyDown(keyCode, event)
        }
        return true
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { /* the home screen is the bottom; Back does nothing */ }
}
