// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.home

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * Settings → System → Recent changes (D70): the settings changed lately, newest first, in plain
 * language, each with Undo. "You changed Mobile data speed limit at 3:12 PM. Undo?"
 */
class RecentChangesActivity : Activity() {
    private lateinit var list: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = getString(R.string.recent_changes)
        actionBar?.setDisplayHomeAsUpEnabled(true)
        list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = dp(20)
            setPadding(pad, dp(8), pad, pad)
        }
        setContentView(ScrollView(this).apply { addView(list) })
    }

    override fun onResume() {
        super.onResume()
        show()
    }

    override fun onNavigateUp(): Boolean {
        finish()
        return true
    }

    private fun show() {
        list.removeAllViews()
        list.addView(text(getString(R.string.recent_changes_intro), 15f, quiet = true).apply {
            setPadding(0, 0, 0, dp(12))
        })
        val changes = RecentChanges.load(this)
        if (changes.isEmpty()) {
            list.addView(text(getString(R.string.recent_changes_none), 16f))
            return
        }
        for (change in changes) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, dp(10), 0, dp(10))
            }
            row.addView(text(RecentChanges.title(change), 17f, bold = true))
            row.addView(text(RecentChanges.describe(this, change), 16f))
            row.addView(text(RecentChanges.detail(this, change), 14f, quiet = true))
            row.addView(Button(this, null, android.R.attr.borderlessButtonStyle).apply {
                text = getString(R.string.recent_changes_undo)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                setOnClickListener { confirmUndo(change) }
            })
            list.addView(row)
        }
    }

    private fun confirmUndo(change: RecentChanges.Change) {
        val title = RecentChanges.title(change)
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.recent_changes_undo_title, title))
            .setMessage(RecentChanges.describe(this, change.copy(old = change.new, new = change.old)))
            .setPositiveButton(R.string.recent_changes_undo) { _, _ ->
                val ok = RecentChanges.undo(this, change)
                Toast.makeText(this, if (ok) getString(R.string.recent_changes_undone, title)
                    else getString(R.string.recent_changes_undo_failed), Toast.LENGTH_SHORT).show()
                show()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun text(s: String, sp: Float, bold: Boolean = false, quiet: Boolean = false) =
        TextView(this).apply {
            text = s
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            if (quiet) alpha = 0.72f
        }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
