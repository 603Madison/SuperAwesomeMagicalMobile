// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.ai

import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.text.format.DateUtils
import android.util.TypedValue
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity
import org.json.JSONObject

/** What was sent to the AI: which app, when, where to, and the exact text. */
class LogActivity : CollapsingToolbarBaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(com.android.settingslib.collapsingtoolbar.R.id.content_frame, LogFragment())
                .commit()
        }
    }
}

class LogFragment : PreferenceFragmentCompat() {
    /** Show only this app, or all when null. */
    private var only: String? = null

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        only = savedInstanceState?.getString("only")
        preferenceScreen = preferenceManager.createPreferenceScreen(requireContext())
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("only", only)
    }

    override fun onResume() {
        super.onResume()
        rebuild()
    }

    private fun rebuild() {
        val ctx = requireContext()
        preferenceScreen.removeAll()
        val all = SentLog.entries(ctx)
        if (all.isEmpty()) {
            row(getString(R.string.log_empty), getString(R.string.log_empty_what), null)
            return
        }
        val apps = all.map { it.app }.distinct()
        if (only !in apps) only = null
        if (apps.size > 1) {
            row(getString(R.string.log_filter), only?.let { nameOf(ctx, it) } ?: getString(R.string.log_all_apps)) {
                pickApp(apps)
            }
        }
        row(getString(R.string.log_clear), getString(R.string.log_clear_what), ::askClear)
        for (entry in all) {
            if (only != null && entry.app != only) continue
            val time = DateUtils.formatDateTime(ctx, entry.time,
                DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_ALL)
            row(nameOf(ctx, entry.app), time + "\n" +
                getString(R.string.log_to, entry.server, entry.model) + "\n" + when (entry.outcome) {
                    SentLog.Outcome.ANSWERED -> resources.getQuantityString(R.plurals.log_answered,
                        entry.replyLetters, entry.replyLetters)
                    SentLog.Outcome.FAILED -> getString(R.string.log_failed)
                    SentLog.Outcome.STOPPED -> getString(R.string.log_stopped)
                    SentLog.Outcome.WAITING -> getString(R.string.log_waiting)
                }) { show(entry) }
        }
    }

    private fun row(name: CharSequence, text: CharSequence, open: (() -> Unit)?) {
        preferenceScreen.addPreference(Preference(requireContext()).apply {
            title = name
            summary = text
            isPersistent = false
            isSelectable = open != null
            setOnPreferenceClickListener { open?.invoke(); true }
        })
    }

    private fun pickApp(apps: List<String>) {
        val ctx = requireContext()
        val names = listOf(getString(R.string.log_all_apps)) + apps.map { nameOf(ctx, it) }
        AlertDialog.Builder(ctx)
            .setTitle(R.string.log_filter)
            .setSingleChoiceItems(names.toTypedArray(), apps.indexOf(only) + 1) { dialog, which ->
                dialog.dismiss()
                only = if (which == 0) null else apps[which - 1]
                rebuild()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun askClear() {
        val ctx = requireContext()
        AlertDialog.Builder(ctx)
            .setTitle(R.string.log_clear)
            .setMessage(R.string.log_clear_ask)
            .setPositiveButton(R.string.log_clear_yes) { _, _ -> SentLog.clear(ctx); rebuild() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    /** The exact text, spread over lines so it can be read. Long ones come in parts. */
    private fun show(entry: SentLog.Entry) {
        val ctx = requireContext()
        val sent = SentLog.sent(ctx, entry.id) ?: return rebuild()
        val whole = try { JSONObject(sent).toString(2).replace("\\/", "/") } catch (_: Exception) { sent }
        var shown = 0
        val side = (24 * resources.displayMetrics.density).toInt()
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(side, side / 2, side, side / 2)
        }
        val more = Button(ctx, null, 0, R.style.PillButton).apply { setText(R.string.log_more) }
        fun next() {
            box.removeView(more)
            val part = whole.substring(shown, minOf(shown + PART, whole.length))
            shown += part.length
            box.addView(TextView(ctx).apply {
                text = part
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setTextIsSelectable(true)
            })
            if (shown < whole.length) box.addView(more)
        }
        more.setOnClickListener { next() }
        next()
        AlertDialog.Builder(ctx)
            .setTitle(getString(R.string.log_sent_to, entry.server))
            .setView(ScrollView(ctx).apply { addView(box) })
            .setPositiveButton(R.string.close, null)
            .show()
    }

    private fun nameOf(ctx: Context, app: String): String = try {
        val pm = ctx.packageManager
        if (app == ctx.packageName) getString(R.string.log_us) else pm.getApplicationInfo(app, 0).loadLabel(pm).toString()
    } catch (_: PackageManager.NameNotFoundException) {
        app // Uninstalled since.
    }

    companion object {
        private const val PART = 10_000
    }
}
