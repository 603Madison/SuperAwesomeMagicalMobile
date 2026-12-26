// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.home

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.util.TypedValue
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView

/** Settings → Display → Lock screen → Greeting and next up (D97). */
class NextUpActivity : Activity() {
    private lateinit var column: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = getString(R.string.next_up)
        column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(20))
        }
        Screens.show(this, title, column)
    }

    // Also after the permission question, and on the way back from another settings page.
    override fun onResume() {
        super.onResume()
        show()
    }

    private fun show() {
        column.removeAllViews()
        column.addView(switch(R.string.next_up_greeting_switch, NextUp.GREETING_SETTING))
        column.addView(text(R.string.next_up_greeting_note))
        column.addView(switch(R.string.next_up_switch, NextUp.SETTING))
        column.addView(text(R.string.next_up_note))
        if (NextUp.isOn(this, NextUp.SETTING)) showNextUpHelp()
        column.addView(switch(R.string.next_up_weather_switch, WeatherGlance.SETTING))
        column.addView(text(R.string.next_up_weather_note))
        if (NextUp.isOn(this, WeatherGlance.SETTING)) {
            packageManager.getLaunchIntentForPackage(WeatherGlance.PACKAGE)?.let { weather ->
                column.addView(button(R.string.next_up_open_weather) { open(weather) })
            }
        }
    }

    private fun showNextUpHelp() {
        if (!NextUp.mayReadCalendar(this)) {
            column.addView(text(R.string.next_up_no_calendar))
            column.addView(button(R.string.next_up_allow_calendar) { askForCalendar() })
        }
        if (!titlesShow()) {
            column.addView(text(R.string.next_up_titles_hidden))
            column.addView(button(R.string.next_up_lock_screen_settings) {
                open(Intent(Settings.ACTION_LOCKSCREEN_NOTIFICATIONS_SETTINGS))
            })
        }
    }

    /** The same rule as SystemUI's KeyguardSliceProvider. */
    private fun titlesShow() =
        Settings.Secure.getInt(contentResolver,
            Settings.Secure.LOCK_SCREEN_SHOW_NOTIFICATIONS, 1) != 0 &&
        Settings.Secure.getInt(contentResolver,
            Settings.Secure.LOCK_SCREEN_ALLOW_PRIVATE_NOTIFICATIONS, 0) != 0

    private fun askForCalendar() = requestPermissions(arrayOf(Manifest.permission.READ_CALENDAR), 1)

    override fun onRequestPermissionsResult(code: Int, permissions: Array<String>, results: IntArray) {
        super.onRequestPermissionsResult(code, permissions, results)
        if (results.isEmpty()) return
        if (NextUp.mayReadCalendar(this)) {
            NextUp.changed(this)
        } else if (!shouldShowRequestPermissionRationale(Manifest.permission.READ_CALENDAR)) {
            // Android won't ask again after two times "no", so App info is the only way.
            open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", packageName, null)))
        }
    }

    private fun open(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            // This build has no such page.
        }
    }

    private fun switch(label: Int, setting: String) = Switch(this).apply {
        setText(label)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
        isChecked = NextUp.isOn(this@NextUpActivity, setting)
        setPadding(0, dp(12), 0, dp(4))
        setOnCheckedChangeListener { _, on ->
            NextUp.setOn(this@NextUpActivity, setting, on)
            show()
        }
    }

    private fun button(label: Int, onClick: () -> Unit) =
        Screens.smallButton(this).apply {
            setText(label)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setOnClickListener { onClick() }
        }

    private fun text(s: Int) = TextView(this).apply {
        setText(s)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        alpha = 0.72f
        setPadding(0, dp(4), 0, dp(12))
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
