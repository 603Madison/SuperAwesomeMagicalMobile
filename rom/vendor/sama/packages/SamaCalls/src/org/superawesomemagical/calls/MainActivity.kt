// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.calls

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceGroup
import androidx.preference.SwitchPreferenceCompat
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity

class MainActivity : CollapsingToolbarBaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) show(MainFragment())
    }
}

fun CollapsingToolbarBaseActivity.show(fragment: Fragment) {
    supportFragmentManager.beginTransaction()
        .replace(com.android.settingslib.collapsingtoolbar.R.id.content_frame, fragment)
        .commit()
}

/** A page of rows that is put together again whenever something changed. */
abstract class RowsFragment : PreferenceFragmentCompat() {
    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        preferenceScreen = preferenceManager.createPreferenceScreen(requireContext())
    }

    override fun onResume() {
        super.onResume()
        rebuild()
    }

    abstract fun rebuild()

    protected fun category(name: String) = PreferenceCategory(requireContext()).also {
        it.title = name
        it.isIconSpaceReserved = false
        preferenceScreen.addPreference(it)
    }

    protected fun PreferenceGroup.row(name: CharSequence?, text: CharSequence?, open: (() -> Unit)? = null) =
        addPreference(Preference(requireContext()).apply {
            title = name
            summary = text
            isPersistent = false
            isIconSpaceReserved = false
            isSelectable = open != null
            isSingleLineTitle = false
            setOnPreferenceClickListener { open?.invoke(); true }
        })

    protected fun PreferenceGroup.switch(name: String, text: String, on: Boolean, enabled: Boolean = true,
                                         changed: (Boolean) -> Unit) =
        addPreference(SwitchPreferenceCompat(requireContext()).apply {
            title = name
            summary = text
            isPersistent = false
            isIconSpaceReserved = false
            isSingleLineTitle = false
            isChecked = on
            isEnabled = enabled
            setOnPreferenceChangeListener { _, value ->
                changed(value as Boolean)
                listView.post { if (isAdded) rebuild() }
                true
            }
        })
}

class MainFragment : RowsFragment() {
    override fun rebuild() {
        val ctx = requireContext()
        val saved = Saved(ctx)
        val on = Screening.isOn(ctx)
        val available = Screening.isAvailable(ctx)
        val other = Screening.otherApp(ctx)
        preferenceScreen.removeAll()

        if (on && !Screening.hasPermissions(ctx)) {
            preferenceScreen.row(getString(R.string.no_permission_title), getString(R.string.no_permission_text)) {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", ctx.packageName, null)))
            }
        }
        val more = when {
            !available -> "\n\n" + getString(R.string.main_person_only)
            other != null -> "\n\n" + getString(R.string.other_app, other)
            else -> ""
        }
        preferenceScreen.switch(getString(R.string.switch_title), getString(R.string.switch_what) + more, on,
            enabled = available || on) { wanted ->
            if (wanted && other != null) askTakeOver(other) else turn(wanted)
        }

        category(getString(R.string.happens)).row(null, getString(R.string.happens_text))

        category(getString(R.string.rings)).run {
            switch(getString(R.string.called_title), getString(R.string.called_text), saved.ringIfCalled) {
                saved.ringIfCalled = it
            }
            switch(getString(R.string.twice_title), getString(R.string.twice_text), saved.ringIfTwice) {
                saved.ringIfTwice = it
            }
            row(null, getString(R.string.rings_text))
        }

        category(getString(R.string.texts)).run {
            row(null, getString(R.string.texts_note))
            saved.replies().forEachIndexed { i, text -> row(text, null) { edit(saved, i, text) } }
        }
    }

    private fun askTakeOver(other: String) {
        AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.take_over_title, other))
            .setMessage(getString(R.string.take_over_text, other))
            .setPositiveButton(R.string.take_over) { _, _ -> turn(true) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun turn(on: Boolean) {
        val app = requireContext().applicationContext
        Screening.set(app, on) { worked ->
            if (!worked) Toast.makeText(app, R.string.switch_failed, Toast.LENGTH_LONG).show()
            if (isResumed) rebuild()
        }
    }

    private fun edit(saved: Saved, index: Int, text: String) {
        val ctx = requireContext()
        val field = EditText(ctx).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or
                InputType.TYPE_TEXT_FLAG_AUTO_CORRECT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            setText(text)
            setSelection(text.length)
        }
        val side = (24 * resources.displayMetrics.density).toInt()
        AlertDialog.Builder(ctx)
            .setTitle(R.string.text_edit_title)
            .setMessage(R.string.text_edit_note)
            .setView(FrameLayout(ctx).apply { setPadding(side, 0, side, 0); addView(field) })
            .setPositiveButton(R.string.save) { _, _ ->
                saved.setReply(index, field.text.toString())
                if (isResumed) rebuild()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
