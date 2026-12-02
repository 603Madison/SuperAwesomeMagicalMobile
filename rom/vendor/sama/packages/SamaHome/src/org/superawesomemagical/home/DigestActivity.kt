// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.home

import android.app.Activity
import android.app.TimePickerDialog
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.text.format.DateFormat
import android.util.TypedValue
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import java.util.Calendar

/** Settings → Notifications → Notification digest (D73): on/off, delivery times, and apps. */
class DigestActivity : Activity() {
    private lateinit var column: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = getString(R.string.digest)
        actionBar?.setDisplayHomeAsUpEnabled(true)
        column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(20))
        }
        setContentView(ScrollView(this).apply { addView(column) })
        show()
    }

    override fun onNavigateUp(): Boolean {
        finish()
        return true
    }

    private fun show() {
        column.removeAllViews()
        column.addView(text(getString(R.string.digest_intro), 15f, quiet = true))
        column.addView(Switch(this).apply {
            text = getString(R.string.digest_switch)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            isChecked = NotificationDigest.isOn(this@DigestActivity)
            setPadding(0, dp(12), 0, dp(12))
            setOnCheckedChangeListener { _, on -> NotificationDigest.setOn(this@DigestActivity, on); show() }
        })
        if (!NotificationDigest.isOn(this)) return

        column.addView(text(getString(R.string.digest_times), 17f, bold = true))
        val times = NotificationDigest.times(this)
        for (t in times) {
            val row = LinearLayout(this)
            row.addView(button(timeText(t)) { pickTime(t) })
            if (times.size > 1) row.addView(button(getString(R.string.digest_remove)) {
                NotificationDigest.setTimes(this, times - t); show()
            })
            column.addView(row)
        }
        if (times.size < 6) column.addView(button(getString(R.string.digest_add_time)) { pickTime(null) })

        column.addView(text(getString(R.string.digest_apps), 17f, bold = true).apply {
            setPadding(0, dp(16), 0, dp(4))
        })
        column.addView(text(getString(R.string.digest_apps_note), 14f, quiet = true))
        val held = NotificationDigest.apps(this)
        val pm = packageManager
        val apps = pm.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .distinctBy { it.first }
            .filter { it.first != packageName }
            .sortedBy { it.second.lowercase() }
        for ((pkg, label) in apps) {
            column.addView(CheckBox(this).apply {
                text = label
                isChecked = pkg in held
                setOnCheckedChangeListener { _, on -> NotificationDigest.setApp(this@DigestActivity, pkg, on) }
            })
        }
    }

    private fun pickTime(old: Int?) {
        val start = old ?: (12 * 60)
        TimePickerDialog(this, { _, h, m ->
            val times = NotificationDigest.times(this).toMutableList()
            if (old != null) times.remove(old)
            times.add(h * 60 + m)
            NotificationDigest.setTimes(this, times)
            show()
        }, start / 60, start % 60, DateFormat.is24HourFormat(this)).show()
    }

    private fun timeText(minutes: Int): String {
        val c = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, minutes / 60); set(Calendar.MINUTE, minutes % 60)
        }
        return DateFormat.getTimeFormat(this).format(c.time)
    }

    private fun button(label: String, onClick: () -> Unit) =
        Button(this, null, android.R.attr.borderlessButtonStyle).apply {
            text = label
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setOnClickListener { onClick() }
        }

    private fun text(s: String, sp: Float, bold: Boolean = false, quiet: Boolean = false) =
        TextView(this).apply {
            text = s
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            if (quiet) alpha = 0.72f
            setPadding(0, dp(4), 0, dp(4))
        }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
