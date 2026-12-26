// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.ai

import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreferenceCompat
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity

/** What the assistant may do on the phone. Everything is off until someone turns it on here. */
class ActionsActivity : CollapsingToolbarBaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(com.android.settingslib.collapsingtoolbar.R.id.content_frame, ActionsFragment())
                .commit()
        }
    }
}

class ActionsFragment : PreferenceFragmentCompat() {
    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        preferenceScreen = preferenceManager.createPreferenceScreen(requireContext())
        rebuild()
    }

    private fun rebuild() {
        val ctx = requireContext()
        preferenceScreen.removeAll()
        val on = Store.actionsOn(ctx)
        preferenceScreen.addPreference(SwitchPreferenceCompat(ctx).apply {
            setTitle(R.string.actions_switch)
            setSummary(R.string.actions_switch_what)
            isPersistent = false
            isChecked = on
            setOnPreferenceChangeListener { _, now ->
                Store.setActionsOn(ctx, now as Boolean)
                // Rebuilt after this tap is finished.
                listView.post { if (isAdded) rebuild() }
                true
            }
        })
        if (on) {
            preferenceScreen.addPreference(PreferenceCategory(ctx).apply { setTitle(R.string.actions_each) })
            for (action in Action.entries) preferenceScreen.addPreference(Preference(ctx).apply {
                setTitle(name(action))
                summary = getString(what(action)) + "\n\n" + getString(R.string.actions_now, getString(name(Store.picked(ctx, action))))
                isPersistent = false
                setOnPreferenceClickListener { pick(action); true }
            })
        }
        preferenceScreen.addPreference(PreferenceCategory(ctx).apply { setTitle(R.string.actions_good) })
        for ((title, text) in listOf(R.string.actions_never to R.string.actions_never_what,
            R.string.actions_told to R.string.actions_told_what, R.string.actions_model to R.string.actions_model_what)) {
            preferenceScreen.addPreference(Preference(ctx).apply {
                setTitle(title)
                setSummary(text)
                isPersistent = false
                isSelectable = false
            })
        }
    }

    private fun pick(action: Action) {
        val ctx = requireContext()
        AlertDialog.Builder(ctx)
            .setTitle(name(action))
            .setSingleChoiceItems(Mode.entries.map { getString(name(it)) }.toTypedArray(),
                Store.picked(ctx, action).ordinal) { dialog, which ->
                dialog.dismiss()
                Store.pick(ctx, action, Mode.entries[which])
                rebuild()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun name(mode: Mode) = when (mode) {
        Mode.OFF -> R.string.mode_off
        Mode.ASK -> R.string.mode_ask
        Mode.GO -> R.string.mode_go
    }

    private fun name(action: Action) = when (action) {
        Action.LIGHT -> R.string.light_name
        Action.TIMER -> R.string.timer_name
        Action.ALARM -> R.string.alarm_name
        Action.APP -> R.string.app_open_name
        Action.SETTINGS -> R.string.settings_name
        Action.MESSAGE -> R.string.message_name
        Action.VOLUME -> R.string.volume_name
        Action.STATUS -> R.string.status_name
    }

    private fun what(action: Action) = when (action) {
        Action.LIGHT -> R.string.light_what
        Action.TIMER -> R.string.timer_what
        Action.ALARM -> R.string.alarm_what
        Action.APP -> R.string.app_open_what
        Action.SETTINGS -> R.string.settings_what
        Action.MESSAGE -> R.string.message_what
        Action.VOLUME -> R.string.volume_what
        Action.STATUS -> R.string.status_what
    }
}
