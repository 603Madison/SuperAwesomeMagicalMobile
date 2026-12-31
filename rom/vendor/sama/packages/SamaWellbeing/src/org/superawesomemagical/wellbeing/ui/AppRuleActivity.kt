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

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.text.format.DateFormat
import android.widget.EditText
import android.widget.TimePicker
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceScreen
import androidx.preference.SwitchPreferenceCompat
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity
import org.superawesomemagical.wellbeing.AppRule
import org.superawesomemagical.wellbeing.BlockMode
import org.superawesomemagical.wellbeing.EndFocusActivity
import org.superawesomemagical.wellbeing.FocusTile
import org.superawesomemagical.wellbeing.R
import org.superawesomemagical.wellbeing.RuleKind
import org.superawesomemagical.wellbeing.Wellbeing
import org.superawesomemagical.wellbeing.WellbeingEngine
import org.superawesomemagical.wellbeing.WellbeingStore
import org.superawesomemagical.wellbeing.Window
import java.util.Calendar

/** Edit the rule for one app, a group, Focus or Bedtime. */
class AppRuleActivity : CollapsingToolbarBaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pkg = intent.getStringExtra(EXTRA_PACKAGE) ?: run { finish(); return }
        title = when (AppRule.kindOf(pkg)) {
            RuleKind.APP -> AppPicker.label(this, pkg)
            RuleKind.GROUP -> getString(R.string.group_title)
            RuleKind.FOCUS -> getString(R.string.focus_title)
            RuleKind.BEDTIME -> getString(R.string.bedtime_title)
        }
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(CONTENT, AppRuleFragment.create(pkg, intent.getStringExtra(EXTRA_NAME))).commit()
        }
    }

    // The arrow at the top asks about unsaved changes too.
    override fun onNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }

    companion object {
        /** The rule's id: a package name, a group id, or one of the modes. */
        const val EXTRA_PACKAGE = "package"
        /** A new group's name. */
        const val EXTRA_NAME = "name"
    }
}

class AppRuleFragment : PreferenceFragmentCompat() {
    private val store by lazy { WellbeingStore.get(requireContext()) }
    private lateinit var pkg: String
    private lateinit var rule: AppRule
    /** The rule as last saved, to notice changes that aren't. */
    private lateinit var saved: AppRule
    private val kind get() = rule.kind

    private val askToSave = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            AlertDialog.Builder(requireContext())
                .setTitle(R.string.unsaved_title)
                .setPositiveButton(R.string.save) { _, _ -> save() }
                .setNegativeButton(R.string.unsaved_discard) { _, _ -> requireActivity().finish() }
                .show()
        }
    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        pkg = requireArguments().getString(ARG_PKG)!!
        // A rule that's being removed is still in force until its wait is over, so show it.
        saved = store.displayedRule(pkg) ?: store.allRules().firstOrNull { it.packageName == pkg }
            ?: AppRule.default(pkg)
            .copy(name = requireArguments().getString(ARG_NAME) ?: "")
        rule = saved
        requireActivity().onBackPressedDispatcher.addCallback(this, askToSave)
        preferenceScreen = preferenceManager.createPreferenceScreen(requireContext())
    }

    override fun onResume() {
        super.onResume()
        rebuild()
    }

    private fun rebuild() {
        val ctx = requireContext()
        val screen = preferenceScreen
        screen.removeAll()
        // A new group has a name already, so leaving would lose something.
        askToSave.isEnabled = rule != saved || (kind == RuleKind.GROUP && !store.hasRule(pkg))

        when (kind) {
            RuleKind.APP -> {}
            RuleKind.GROUP -> Preference(ctx).apply {
                title = getString(R.string.group_name)
                summary = rule.name
                setOnPreferenceClickListener { editName(); true }
                screen.addPreference(this)
            }
            RuleKind.FOCUS -> addFocusTop(screen)
            RuleKind.BEDTIME -> SwitchPreferenceCompat(ctx).apply {
                isPersistent = false
                title = getString(R.string.bedtime_use)
                summary = getString(R.string.bedtime_use_summary)
                isChecked = rule.enabled
                setOnPreferenceChangeListener { _, v ->
                    change(rule.copy(enabled = v as Boolean)); true
                }
                screen.addPreference(this)
            }
        }
        if (kind != RuleKind.APP) {
            Preference(ctx).apply {
                title = getString(R.string.paused_apps)
                summary = if (rule.members.isEmpty()) getString(R.string.paused_apps_none)
                else rule.members.map { AppPicker.label(ctx, it) }.sorted().joinToString(", ")
                setOnPreferenceClickListener { editMembers(); true }
                screen.addPreference(this)
            }
        }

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

        if (kind == RuleKind.FOCUS || kind == RuleKind.BEDTIME) addEffects(screen)

        // --- daily limit
        if (kind == RuleKind.APP || kind == RuleKind.GROUP) Preference(ctx).apply {
            title = getString(R.string.limit_title)
            summary = if (rule.hasLimit) getString(R.string.summary_limit, rule.dailyLimitMinutes)
            else getString(R.string.limit_none)
            setOnPreferenceClickListener { editLimit(); true }
            screen.addPreference(this)
        }

        // --- schedule
        if (kind != RuleKind.FOCUS) PreferenceCategory(ctx).apply {
            title = getString(if (kind == RuleKind.BEDTIME) R.string.bedtime_hours
                else R.string.allowed_times_title)
            screen.addPreference(this)
            if (rule.windows.isEmpty()) {
                addPreference(Preference(ctx).apply {
                    summary = getString(if (kind == RuleKind.BEDTIME) R.string.bedtime_hours_none
                        else R.string.allowed_times_none); isSelectable = false
                })
            }
            rule.windows.forEachIndexed { i, w ->
                addPreference(Preference(ctx).apply {
                    title = describeWindow(ctx, w)
                    setOnPreferenceClickListener { deleteWindow(i); true }
                })
            }
            addPreference(Preference(ctx).apply {
                title = getString(if (kind == RuleKind.BEDTIME) R.string.bedtime_hours_add
                    else R.string.add_allowed_time)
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
            if ((kind == RuleKind.APP || kind == RuleKind.GROUP) && store.hasRule(pkg)) {
                addPreference(Preference(ctx).apply {
                    title = getString(if (kind == RuleKind.GROUP) R.string.group_remove
                        else R.string.stop_managing)
                    setOnPreferenceClickListener { stopManaging(); true }
                })
            }
        }
    }

    private fun change(newRule: AppRule) {
        rule = newRule
        rebuild()
    }

    /** Start or end, and how long. */
    private fun addFocusTop(screen: PreferenceScreen) {
        val ctx = requireContext()
        val until = store.focusUntil()
        screen.addPreference(Preference(ctx).apply {
            title = getString(if (until != 0L) R.string.focus_end else R.string.focus_start)
            summary = if (until != 0L) FocusTile.focusText(ctx, until)
            else getString(R.string.focus_start_summary)
            setOnPreferenceClickListener {
                if (until != 0L) startActivity(Intent(ctx, EndFocusActivity::class.java))
                else startFocus()
                true
            }
        })
        screen.addPreference(Preference(ctx).apply {
            title = getString(R.string.focus_length)
            summary = lengthText(rule.lengthMinutes)
            setOnPreferenceClickListener { editLength(); true }
        })
    }

    private fun startFocus() {
        if (rule.members.isEmpty()) {
            Toast.makeText(requireContext(), R.string.focus_pick_apps, Toast.LENGTH_LONG).show()
            editMembers()
            return
        }
        store.setFocusRule(rule)
        saved = rule
        store.startFocus()
        Wellbeing.apply(requireContext())
        rebuild()
    }

    private fun lengthText(minutes: Int) =
        if (minutes == 0) getString(R.string.focus_no_end)
        else getString(R.string.usage_m, minutes)

    private fun editLength() {
        // "No way in" needs an end.
        val values = listOf(15, 25, 45, 60, 90, 120) +
            if (rule.blockMode == BlockMode.HARD) emptyList() else listOf(0)
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.focus_length)
            .setSingleChoiceItems(values.map { lengthText(it) }.toTypedArray(),
                values.indexOf(rule.lengthMinutes)) { d, which ->
                d.dismiss(); change(rule.copy(lengthMinutes = values[which]))
            }.show()
    }

    private fun addEffects(screen: PreferenceScreen) {
        val ctx = requireContext()
        screen.addPreference(SwitchPreferenceCompat(ctx).apply {
            isPersistent = false
            title = getString(R.string.quiet_title)
            summary = getString(R.string.quiet_summary)
            isChecked = rule.quiet
            setOnPreferenceChangeListener { _, v -> change(rule.copy(quiet = v as Boolean)); true }
        })
        screen.addPreference(SwitchPreferenceCompat(ctx).apply {
            isPersistent = false
            title = getString(R.string.gray_title)
            summary = getString(R.string.gray_summary)
            isChecked = rule.grayscale
            setOnPreferenceChangeListener { _, v ->
                change(rule.copy(grayscale = v as Boolean)); true
            }
        })
    }

    private fun editName() = AppPicker.askName(requireContext(), rule.name) {
        change(rule.copy(name = it))
    }

    private fun editMembers() {
        val ctx = requireContext()
        val never = WellbeingEngine(ctx).neverPause()
        val apps = AppPicker.launchableApps(ctx).filterNot { it.first in never }
        val picked = HashSet(rule.members)
        AlertDialog.Builder(ctx)
            .setTitle(R.string.paused_apps_pick)
            .setMultiChoiceItems(apps.map { it.second }.toTypedArray(),
                BooleanArray(apps.size) { apps[it].first in picked }) { _, which, on ->
                if (on) picked.add(apps[which].first) else picked.remove(apps[which].first)
            }
            .setPositiveButton(R.string.ok) { _, _ -> change(rule.copy(members = picked.toSet())) }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun editBlockMode() {
        val modes = BlockMode.entries.toTypedArray()
        val labels = modes.map { getString(blockModeLabel(it)) }.toTypedArray()
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.block_mode_title)
            .setSingleChoiceItems(labels, modes.indexOf(rule.blockMode)) { d, which ->
                d.dismiss()
                // Focus with no way in needs an end.
                val needsEnd = kind == RuleKind.FOCUS && modes[which] == BlockMode.HARD &&
                    rule.lengthMinutes == 0
                change(rule.copy(blockMode = modes[which],
                    lengthMinutes = if (needsEnd) 25 else rule.lengthMinutes))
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
            .setMessage(if (kind == RuleKind.GROUP) R.string.limit_message_group
                else R.string.limit_message)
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
        val checked = BooleanArray(7) { it < 5 || kind == RuleKind.BEDTIME } // else Mon–Fri
        AlertDialog.Builder(ctx)
            .setTitle(R.string.pick_days)
            .setMultiChoiceItems(dayLabels, checked) { _, which, isChecked -> checked[which] = isChecked }
            .setPositiveButton(R.string.next) { _, _ ->
                var mask = 0
                for (i in 0..6) if (checked[i]) mask = mask or (1 shl i)
                if (mask == 0) mask = Window.ALL_DAYS
                val bed = kind == RuleKind.BEDTIME
                pickTime(R.string.start_time, if (bed) 22 else 9) { startMin ->
                    pickTime(R.string.end_time, if (bed) 7 else 17) { endMin ->
                        rule = rule.copy(windows = rule.windows + Window(mask, startMin, endMin))
                        rebuild()
                    }
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    /** Android's own clock pop-up never shows a title, and two clocks in a row need one. */
    private fun pickTime(titleRes: Int, startHour: Int, onPicked: (Int) -> Unit) {
        val ctx = requireContext()
        val clock = TimePicker(ctx).apply {
            setIs24HourView(DateFormat.is24HourFormat(ctx))
            hour = startHour
            minute = 0
        }
        AlertDialog.Builder(ctx)
            .setTitle(titleRes)
            .setView(clock)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                clock.clearFocus()
                onPicked(clock.hour * 60 + clock.minute)
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun deleteWindow(index: Int) {
        AlertDialog.Builder(requireContext())
            .setTitle(if (kind == RuleKind.BEDTIME) R.string.bedtime_hours_remove
                else R.string.remove_allowed_time)
            .setPositiveButton(R.string.remove) { _, _ ->
                rule = rule.copy(windows = rule.windows.filterIndexed { i, _ -> i != index }); rebuild()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun save() {
        if (kind == RuleKind.FOCUS) {
            val ok = store.setFocusRule(rule)
            Toast.makeText(requireContext(),
                if (ok) R.string.saved else R.string.focus_locked, Toast.LENGTH_LONG).show()
            if (!ok) return
            Wellbeing.apply(requireContext())
            requireActivity().finish()
            return
        }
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
        private const val ARG_NAME = "name"
        fun create(pkg: String, name: String?) = AppRuleFragment().apply {
            arguments = Bundle().apply { putString(ARG_PKG, pkg); putString(ARG_NAME, name) }
        }
    }
}
