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

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import androidx.appcompat.app.AlertDialog
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceScreen
import androidx.preference.SwitchPreferenceCompat
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity
import org.superawesomemagical.wellbeing.AppRule
import org.superawesomemagical.wellbeing.FocusTile
import org.superawesomemagical.wellbeing.R
import org.superawesomemagical.wellbeing.RuleKind
import org.superawesomemagical.wellbeing.Wellbeing
import org.superawesomemagical.wellbeing.WellbeingEngine
import org.superawesomemagical.wellbeing.WellbeingStore

/** Where a page's list goes, below the title. */
internal val CONTENT = com.android.settingslib.collapsingtoolbar.R.id.content_frame

/** Wellbeing's home screen: the dashboard link, the managed apps, and the global settings. */
class MainActivity : CollapsingToolbarBaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Wellbeing.apply(this) // Puts things right if anything was missed.
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(CONTENT, MainFragment()).commit()
        }
    }
}

class MainFragment : PreferenceFragmentCompat() {
    private val store by lazy { WellbeingStore.get(requireContext()) }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        preferenceScreen = preferenceManager.createPreferenceScreen(requireContext())
    }

    override fun onResume() {
        super.onResume()
        rebuild()
    }

    private fun rebuild() {
        val ctx = requireContext()
        val screen: PreferenceScreen = preferenceScreen
        screen.removeAll()

        Preference(ctx).apply {
            title = getString(R.string.dashboard_title)
            summary = getString(R.string.dashboard_summary)
            setOnPreferenceClickListener {
                startActivity(Intent(ctx, DashboardActivity::class.java)); true
            }
            screen.addPreference(this)
        }

        PreferenceCategory(ctx).apply {
            title = getString(R.string.modes)
            screen.addPreference(this)
            addPreference(Preference(ctx).apply {
                title = getString(R.string.focus_title)
                summary = getString(R.string.focus_summary,
                    FocusTile.focusText(ctx, store.focusUntil()))
                setOnPreferenceClickListener { openRule(AppRule.FOCUS_ID); true }
            })
            addPreference(Preference(ctx).apply {
                title = getString(R.string.bedtime_title)
                val on = liveRule(AppRule.BEDTIME_ID)?.enabled == true
                summary = getString(R.string.bedtime_summary,
                    getString(if (on) R.string.state_on else R.string.state_off)) +
                    (pendingText(AppRule.BEDTIME_ID)?.let { "\n$it" } ?: "")
                setOnPreferenceClickListener { openRule(AppRule.BEDTIME_ID); true }
            })
        }

        PreferenceCategory(ctx).apply {
            title = getString(R.string.groups)
            screen.addPreference(this)
            val groups = store.groupIds()
            if (groups.isEmpty()) {
                addPreference(Preference(ctx).apply {
                    summary = getString(R.string.no_groups); isSelectable = false
                })
            }
            for (id in groups) {
                addPreference(Preference(ctx).apply {
                    // A group that's on its way out has no "displayed" rule.
                    title = (store.displayedRule(id) ?: store.allRules().first { it.packageName == id }).name
                    summary = ruleSummary(id)
                    setOnPreferenceClickListener { openRule(id); true }
                })
            }
            addPreference(Preference(ctx).apply {
                title = getString(R.string.add_group)
                setOnPreferenceClickListener {
                    AppPicker.askName(ctx, "") { openRule(AppRule.newGroupId(), it) }; true
                }
            })
        }

        PreferenceCategory(ctx).apply {
            title = getString(R.string.managed_apps)
            screen.addPreference(this)
            val managed = store.managedPackages().sorted()
            if (managed.isEmpty()) {
                addPreference(Preference(ctx).apply {
                    summary = getString(R.string.no_managed_apps); isSelectable = false
                })
            }
            for (pkg in managed) {
                addPreference(Preference(ctx).apply {
                    title = AppPicker.label(ctx, pkg)
                    summary = ruleSummary(pkg)
                    setOnPreferenceClickListener { openRule(pkg); true }
                })
            }
            addPreference(Preference(ctx).apply {
                title = getString(R.string.add_app)
                setOnPreferenceClickListener { pickApp(); true }
            })
        }

        PreferenceCategory(ctx).apply {
            title = getString(R.string.settings)
            screen.addPreference(this)
            addPreference(SwitchPreferenceCompat(ctx).apply {
                title = getString(R.string.friction_title)
                summary = getString(R.string.friction_summary)
                isChecked = store.frictionPrompts
                setOnPreferenceChangeListener { _, v -> store.setFrictionPrompts(v as Boolean); true }
            })
            addPreference(Preference(ctx).apply {
                title = getString(R.string.loosen_title)
                summary = getString(R.string.loosen_summary, store.loosenDelayHours)
                setOnPreferenceClickListener { editLoosenDelay(); true }
            })
            addPreference(Preference(ctx).apply {
                title = getString(if (store.hasPin()) R.string.pin_change else R.string.pin_set)
                summary = getString(R.string.pin_summary)
                setOnPreferenceClickListener { editPin(); true }
            })
        }
    }

    /** The rule that counts right now, not the edit that's still waiting. */
    private fun liveRule(id: String): AppRule? = store.allRules().firstOrNull { it.packageName == id }

    private fun pendingText(id: String): String? = store.pendingEffectiveAt(id)?.let {
        getString(if (store.displayedRule(id) == null) R.string.summary_removing
            else R.string.summary_pending, WellbeingEngine(requireContext()).timeText(it))
    }

    private fun ruleSummary(pkg: String): String {
        val r = liveRule(pkg) ?: return getString(R.string.summary_no_limits)
        val parts = ArrayList<String>()
        if (r.kind == RuleKind.GROUP) parts.add(getString(R.string.summary_apps, r.members.size))
        if (r.hasSchedule) parts.add(resources.getQuantityString(
            R.plurals.summary_scheduled, r.windows.size, r.windows.size))
        if (r.hasLimit) parts.add(getString(R.string.summary_limit, r.dailyLimitMinutes))
        if (parts.isEmpty()) parts.add(getString(R.string.summary_no_limits))
        return parts.joinToString(" · ") + (pendingText(pkg)?.let { "\n$it" } ?: "")
    }

    private fun openRule(pkg: String, name: String? = null) {
        startActivity(Intent(requireContext(), AppRuleActivity::class.java)
            .putExtra(AppRuleActivity.EXTRA_PACKAGE, pkg)
            .putExtra(AppRuleActivity.EXTRA_NAME, name))
    }

    private fun pickApp() {
        val ctx = requireContext()
        val apps = AppPicker.launchableApps(ctx).filterNot { store.managedPackages().contains(it.first) }
        val labels = apps.map { it.second }.toTypedArray()
        AlertDialog.Builder(ctx)
            .setTitle(R.string.add_app)
            .setItems(labels) { _, which -> openRule(apps[which].first) }
            .show()
    }

    private fun editLoosenDelay() {
        val ctx = requireContext()
        val values = intArrayOf(0, 1, 6, 12, 24, 48, 72)
        val labels = values.map {
            if (it == 0) getString(R.string.loosen_immediate) else getString(R.string.n_hours, it)
        }.toTypedArray()
        AlertDialog.Builder(ctx)
            .setTitle(R.string.loosen_title)
            .setItems(labels) { _, which ->
                val at = store.setLoosenDelayHours(values[which])
                if (at > org.superawesomemagical.wellbeing.TrustedClock.now() + 60_000L) {
                    android.widget.Toast.makeText(ctx, getString(R.string.loosening_delayed,
                        store.loosenDelayHours), android.widget.Toast.LENGTH_LONG).show()
                }
                rebuild()
            }
            .show()
    }

    /** Changing or removing the PIN needs the current one, so it can't be a quick way around it. */
    private fun editPin() {
        if (!store.hasPin()) return askNewPin()
        val ctx = requireContext()
        val current = EditText(ctx).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            hint = getString(R.string.pin_current_hint)
        }
        AlertDialog.Builder(ctx)
            .setTitle(R.string.pin_change)
            .setView(current)
            .setPositiveButton(R.string.next) { _, _ ->
                if (store.checkPin(current.text.toString())) askNewPin()
                else android.widget.Toast.makeText(ctx, store.pinLockedFor().let {
                    if (it > 0) getString(R.string.pin_locked, (it + 999) / 1000)
                    else getString(R.string.pin_wrong)
                }, android.widget.Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun askNewPin() {
        val ctx = requireContext()
        val input = EditText(ctx).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            hint = getString(R.string.pin_hint)
        }
        AlertDialog.Builder(ctx)
            .setTitle(if (store.hasPin()) R.string.pin_change else R.string.pin_set)
            .setMessage(R.string.pin_dialog_message)
            .setView(input)
            .setPositiveButton(R.string.save) { _, _ ->
                val pin = input.text.toString()
                if (pin.isEmpty()) return@setPositiveButton
                if (!WellbeingStore.isValidPin(pin)) {
                    android.widget.Toast.makeText(ctx, R.string.pin_too_short,
                        android.widget.Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                store.setPin(pin); rebuild()
            }
            .setNeutralButton(R.string.pin_clear) { _, _ -> store.setPin(null); rebuild() }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
}
