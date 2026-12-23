// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.protection

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity

class MainActivity : CollapsingToolbarBaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(com.android.settingslib.collapsingtoolbar.R.id.content_frame, LevelsFragment())
                .commit()
        }
    }
}

class LevelsFragment : PreferenceFragmentCompat() {
    private val store by lazy { Store(requireContext()) }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        preferenceScreen = preferenceManager.createPreferenceScreen(requireContext())
    }

    override fun onResume() {
        super.onResume()
        rebuild()
    }

    private fun rebuild() {
        val mayChange = store.mayChange()
        val now = store.now()
        val current = Levels.matching(now)
        preferenceScreen.removeAll()

        row(null, getString(if (mayChange) R.string.intro else R.string.admin_only))
        if (current == null) row(getString(R.string.own_mix), getString(R.string.own_mix_about))
        for (level in Level.entries) {
            val name = getString(Words.name(level))
            row(if (level == current) getString(R.string.chosen, name) else name,
                getString(Words.about(level)), mayChange) { ask(level) }
        }
        if (mayChange) {
            val undoable = store.undoable()
            if (undoable.isNotEmpty()) {
                row(getString(R.string.undo), getString(R.string.undo_about)) { askUndo() }
            }
        }
        row(getString(R.string.now_title), Item.entries.joinToString("\n") {
            getString(R.string.now_line, getString(Words.name(it)), Words.value(requireContext(), it, now.getValue(it)))
        })
        row(getString(R.string.more_title), getString(R.string.more_text))
    }

    private fun row(name: CharSequence?, text: CharSequence, enabled: Boolean = true, open: (() -> Unit)? = null) {
        preferenceScreen.addPreference(Preference(requireContext()).apply {
            title = name
            summary = text
            isPersistent = false
            isEnabled = enabled
            isSelectable = open != null
            setOnPreferenceClickListener { open?.invoke(); true }
        })
    }

    private fun ask(level: Level) {
        val changes = Levels.changes(store.now(), level)
        val name = getString(Words.name(level))
        if (changes.isEmpty()) {
            Toast.makeText(requireContext(), getString(R.string.already, name), Toast.LENGTH_LONG).show()
            return
        }
        confirm(getString(R.string.ask_title, name), changes, R.string.use_it) { store.choose(level) }
    }

    private fun askUndo() {
        val now = store.now()
        val changes = store.undoable().map { (item, old) -> Change(item, now[item] ?: item.usual, old) }
        if (changes.isEmpty()) rebuild() else confirm(getString(R.string.undo), changes, R.string.undo) { store.undo() }
    }

    private fun confirm(title: String, changes: List<Change>, button: Int, yes: () -> Unit) {
        AlertDialog.Builder(requireContext())
            .setTitle(title)
            .setMessage(getString(R.string.ask_text) + "\n\n" + Words.list(requireContext(), changes))
            .setPositiveButton(button) { _, _ ->
                yes()
                Toast.makeText(requireContext(), R.string.done, Toast.LENGTH_SHORT).show()
                rebuild()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
