/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.superawesomemagical.wellbeing.ui

import android.app.TimePickerDialog
import android.content.Context
import android.os.Bundle
import android.text.InputType
import android.text.format.DateFormat
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import org.superawesomemagical.wellbeing.AppRule
import org.superawesomemagical.wellbeing.BlockMode
import org.superawesomemagical.wellbeing.R
import org.superawesomemagical.wellbeing.Wellbeing
import org.superawesomemagical.wellbeing.WellbeingStore
import org.superawesomemagical.wellbeing.Window
import java.util.Calendar

/** Edit one app's schedule, daily limit and block mode. */
class AppRuleActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pkg = intent.getStringExtra(EXTRA_PACKAGE) ?: run { finish(); return }
        title = AppPicker.label(this, pkg)
        setContentView(R.layout.activity_fragment)
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.fragment_container, AppRuleFragment.create(pkg)).commit()
        }
    }

    companion object { const val EXTRA_PACKAGE = "package" }
}

class AppRuleFragment : PreferenceFragmentCompat() {
    private val store by lazy { WellbeingStore.get(requireContext()) }
    private lateinit var pkg: String
    private lateinit var rule: AppRule

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        pkg = requireArguments().getString(ARG_PKG)!!
        rule = store.displayedRule(pkg) ?: AppRule(pkg)
        preferenceScreen = preferenceManager.createPreferenceScreen(requireContext())
        rebuild()
    }

    private fun rebuild() {
        val ctx = requireContext()
        val screen = preferenceScreen
        screen.removeAll()

        // --- block mode
        Preference(ctx).apply {
            title = getString(R.string.block_mode_title)
            summary = getString(blockModeLabel(rule.blockMode))
            setOnPreferenceClickListener { editBlockMode(); true }
            screen.addPreference(this)
        }
        if (rule.blockMode == BlockMode.WAIT) {
            Preference(ctx).apply {
                title = getString(R.string.wait_time_title)
                summary = getString(R.string.n_seconds, rule.waitSeconds)
                setOnPreferenceClickListener { editWaitTime(); true }
                screen.addPreference(this)
            }
        }

        // --- daily limit
        Preference(ctx).apply {
            title = getString(R.string.limit_title)
            summary = if (rule.hasLimit) getString(R.string.summary_limit, rule.dailyLimitMinutes)
            else getString(R.string.limit_none)
            setOnPreferenceClickListener { editLimit(); true }
            screen.addPreference(this)
        }

        // --- schedule
        PreferenceCategory(ctx).apply {
            title = getString(R.string.allowed_times_title)
            screen.addPreference(this)
            if (rule.windows.isEmpty()) {
                addPreference(Preference(ctx).apply {
                    summary = getString(R.string.allowed_times_none); isSelectable = false
                })
            }
            rule.windows.forEachIndexed { i, w ->
                addPreference(Preference(ctx).apply {
                    title = describeWindow(ctx, w)
                    setOnPreferenceClickListener { deleteWindow(i); true }
                })
            }
            addPreference(Preference(ctx).apply {
                title = getString(R.string.add_allowed_time)
                setOnPreferenceClickListener { addWindow(); true }
            })
        }

        // --- actions
        PreferenceCategory(ctx).apply {
            screen.addPreference(this)
            addPreference(Preference(ctx).apply {
                title = getString(R.string.save)
                setOnPreferenceClickListener { save(); true }
            })
            if (store.managedPackages().contains(pkg)) {
                addPreference(Preference(ctx).apply {
                    title = getString(R.string.stop_managing)
                    setOnPreferenceClickListener { stopManaging(); true }
                })
            }
        }
    }

    private fun editBlockMode() {
        val modes = BlockMode.entries.toTypedArray()
        val labels = modes.map { getString(blockModeLabel(it)) }.toTypedArray()
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.block_mode_title)
            .setSingleChoiceItems(labels, modes.indexOf(rule.blockMode)) { d, which ->
                rule = rule.copy(blockMode = modes[which]); d.dismiss(); rebuild()
            }.show()
    }

    private fun editWaitTime() {
        val values = intArrayOf(30, 60, 120, 300)
        val labels = values.map { getString(R.string.n_seconds, it) }.toTypedArray()
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.wait_time_title)
            .setItems(labels) { _, which -> rule = rule.copy(waitSeconds = values[which]); rebuild() }
            .show()
    }

    private fun editLimit() {
        val ctx = requireContext()
        val input = EditText(ctx).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            if (rule.hasLimit) setText(rule.dailyLimitMinutes.toString())
            hint = getString(R.string.limit_hint)
        }
        AlertDialog.Builder(ctx)
            .setTitle(R.string.limit_title)
            .setMessage(R.string.limit_message)
            .setView(input)
            .setPositiveButton(R.string.save) { _, _ ->
                rule = rule.copy(dailyLimitMinutes = input.text.toString().toIntOrNull()?.coerceAtLeast(0) ?: 0)
                rebuild()
            }
            .setNeutralButton(R.string.limit_none) { _, _ ->
                rule = rule.copy(dailyLimitMinutes = 0); rebuild()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun addWindow() {
        val ctx = requireContext()
        val dayLabels = resources.getStringArray(R.array.weekdays)
        val checked = BooleanArray(7) { it < 5 } // default Mon–Fri
        AlertDialog.Builder(ctx)
            .setTitle(R.string.pick_days)
            .setMultiChoiceItems(dayLabels, checked) { _, which, isChecked -> checked[which] = isChecked }
            .setPositiveButton(R.string.next) { _, _ ->
                var mask = 0
                for (i in 0..6) if (checked[i]) mask = mask or (1 shl i)
                if (mask == 0) mask = Window.ALL_DAYS
                pickTime(R.string.start_time) { startMin ->
                    pickTime(R.string.end_time) { endMin ->
                        rule = rule.copy(windows = rule.windows + Window(mask, startMin, endMin))
                        rebuild()
                    }
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun pickTime(titleRes: Int, onPicked: (Int) -> Unit) {
        val now = Calendar.getInstance()
        TimePickerDialog(requireContext(), { _, h, m -> onPicked(h * 60 + m) },
            now.get(Calendar.HOUR_OF_DAY), 0, DateFormat.is24HourFormat(requireContext())).apply {
            setTitle(titleRes)
            show()
        }
    }

    private fun deleteWindow(index: Int) {
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.remove_allowed_time)
            .setPositiveButton(R.string.remove) { _, _ ->
                rule = rule.copy(windows = rule.windows.filterIndexed { i, _ -> i != index }); rebuild()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun save() {
        val at = store.setRule(rule)
        Wellbeing.apply(requireContext())
        if (at > org.superawesomemagical.wellbeing.TrustedClock.now() + 60_000L) {
            Toast.makeText(requireContext(),
                getString(R.string.loosening_delayed, store.loosenDelayHours), Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(requireContext(), R.string.saved, Toast.LENGTH_SHORT).show()
        }
        requireActivity().finish()
    }

    private fun stopManaging() {
        val at = store.removeRule(pkg)
        Wellbeing.apply(requireContext())
        val msg = if (at > org.superawesomemagical.wellbeing.TrustedClock.now() + 60_000L)
            getString(R.string.loosening_delayed, store.loosenDelayHours) else getString(R.string.saved)
        Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
        requireActivity().finish()
    }

    private fun describeWindow(ctx: Context, w: Window): String {
        val days = daysText(ctx, w.dayMask)
        return "$days · ${minuteText(ctx, w.startMinute)}–${minuteText(ctx, w.endMinute)}"
    }

    private fun daysText(ctx: Context, mask: Int): String {
        if (mask and Window.ALL_DAYS == Window.ALL_DAYS) return ctx.getString(R.string.every_day)
        val short = ctx.resources.getStringArray(R.array.weekdays_short)
        return (0..6).filter { (mask shr it) and 1 == 1 }.joinToString(" ") { short[it] }
    }

    private fun minuteText(ctx: Context, minute: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, minute / 60); set(Calendar.MINUTE, minute % 60)
        }
        val skeleton = if (DateFormat.is24HourFormat(ctx)) "Hm" else "hma"
        return DateFormat.format(
            DateFormat.getBestDateTimePattern(ctx.resources.configuration.locales[0], skeleton),
            cal).toString()
    }

    private fun blockModeLabel(m: BlockMode) = when (m) {
        BlockMode.HARD -> R.string.block_mode_hard
        BlockMode.PIN -> R.string.block_mode_pin
        BlockMode.WAIT -> R.string.block_mode_wait
    }

    companion object {
        private const val ARG_PKG = "pkg"
        fun create(pkg: String) = AppRuleFragment().apply {
            arguments = Bundle().apply { putString(ARG_PKG, pkg) }
        }
    }
}
