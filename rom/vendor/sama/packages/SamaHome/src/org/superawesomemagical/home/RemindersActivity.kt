// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.home

import android.app.Activity
import android.app.AlertDialog
import android.app.TimePickerDialog
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.util.TypedValue
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import java.util.Calendar

/** Reminders (D72): add, see, finish and delete reminders that nag until they're done. */
class RemindersActivity : Activity() {
    private lateinit var list: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = getString(R.string.reminders)
        list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(20))
        }
        Screens.show(this, title, list)
    }

    override fun onResume() {
        super.onResume()
        show()
    }

    private fun show() {
        list.removeAllViews()
        list.addView(text(getString(R.string.reminders_intro), 15f, quiet = true))
        list.addView(Button(this).apply {
            text = getString(R.string.reminder_add)
            setOnClickListener { addDialog() }
        }, wrap())
        val reminders = Reminders.all(this)
        if (reminders.isEmpty()) list.addView(text(getString(R.string.reminders_none), 16f))
        for (r in reminders) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, dp(12), 0, dp(4))
            }
            row.addView(text(r.text, 17f, bold = true))
            row.addView(text(describe(r), 14f, quiet = true))
            val buttons = LinearLayout(this)
            if (r.nagging) buttons.addView(button(getString(R.string.reminder_done)) {
                Reminders.done(this, r.id); show()
            })
            buttons.addView(button(getString(R.string.reminder_delete)) {
                Reminders.delete(this, r.id); show()
            })
            row.addView(buttons)
            list.addView(row)
        }
    }

    /** "8:00 PM today · nags every 10 min · every day", or "Ringing now · ...". */
    private fun describe(r: Reminders.Reminder): String {
        val time = DateFormat.getTimeFormat(this).format(java.util.Date(r.due))
        val day = when {
            r.nagging -> getString(R.string.reminder_ringing)
            DateUtils.isToday(r.due) -> getString(R.string.reminder_today, time)
            else -> getString(R.string.reminder_tomorrow, time)
        }
        var s = day + " · " + getString(R.string.reminder_nags, r.nagMinutes)
        if (r.daily) s += " · " + getString(R.string.reminder_daily)
        return s
    }

    private fun addDialog() {
        val now = Calendar.getInstance()
        var hour = (now.get(Calendar.HOUR_OF_DAY) + 1) % 24
        var minute = 0
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), 0)
        }
        val what = EditText(this).apply {
            hint = getString(R.string.reminder_what)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        }
        form.addView(what)
        val timeButton = Button(this, null, android.R.attr.borderlessButtonStyle)
        fun showTime() {
            val c = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, minute) }
            timeButton.text = getString(R.string.reminder_at, DateFormat.getTimeFormat(this).format(c.time))
        }
        showTime()
        timeButton.setOnClickListener {
            TimePickerDialog(this, { _, h, m -> hour = h; minute = m; showTime() }, hour, minute,
                DateFormat.is24HourFormat(this)).show()
        }
        form.addView(timeButton, wrap())
        form.addView(text(getString(R.string.reminder_nag_question), 15f))
        // One under the other: side by side they don't fit.
        val nag = RadioGroup(this).apply { orientation = RadioGroup.VERTICAL }
        for (m in Reminders.NAG_CHOICES) {
            nag.addView(RadioButton(this).apply {
                id = m
                text = getString(R.string.reminder_minutes, m)
            }, RadioGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        nag.check(10)
        form.addView(nag)
        val daily = CheckBox(this).apply { text = getString(R.string.reminder_daily_question) }
        form.addView(daily)

        AlertDialog.Builder(this)
            .setTitle(R.string.reminder_add)
            .setView(ScrollView(this).apply { addView(form) })
            .setPositiveButton(R.string.reminder_save) { _, _ ->
                val label = what.text.toString().trim().ifEmpty { getString(R.string.reminder_default_text) }
                Reminders.add(this, label, Reminders.nextTime(hour, minute), nag.checkedRadioButtonId,
                    daily.isChecked)
                show()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun button(label: String, onClick: () -> Unit) =
        Button(this, null, android.R.attr.borderlessButtonStyle).apply {
            text = label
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

    private fun wrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
