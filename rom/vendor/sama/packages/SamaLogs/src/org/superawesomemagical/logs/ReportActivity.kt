// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.logs

import android.app.ApplicationErrorReport
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceViewHolder
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity

/** One problem: what happened, what may help, and the technical details if you want them. */
class ReportActivity : CollapsingToolbarBaseActivity() {
    var report: Report? = null
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        report = find(intent)
        super.onCreate(savedInstanceState)
        if (report == null) {
            finish()
            return
        }
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(com.android.settingslib.collapsingtoolbar.R.id.content_frame, ReportFragment())
                .commit()
        }
    }

    private fun find(intent: Intent): Report? {
        intent.getParcelableExtra(Intent.EXTRA_BUG_REPORT, ApplicationErrorReport::class.java)
            ?.let { return Report.from(it) }
        val time = intent.getLongExtra(EXTRA_TIME, -1)
        picked?.takeIf { it.time == time }?.let { return it }
        // Android closed this app in the background meanwhile: look it up again.
        return Report.recent(this).firstOrNull { it.time == time }
    }

    companion object {
        const val EXTRA_TIME = "time"

        /** The one tapped in the list. Kept here because a report can be too big for an intent. */
        var picked: Report? = null
    }
}

class ReportFragment : PreferenceFragmentCompat() {
    private val report get() = (requireActivity() as ReportActivity).report
    private var detailsShown = false

    private val saveTo = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val r = report
        if (uri != null && r != null) Sharing.save(requireContext(), uri, r.text(requireContext()))
    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        detailsShown = savedInstanceState?.getBoolean(KEY_SHOWN) ?: false
        preferenceScreen = preferenceManager.createPreferenceScreen(requireContext())
        report?.let { build(it) }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_SHOWN, detailsShown)
    }

    private fun build(r: Report) {
        val ctx = requireContext()
        val screen = preferenceScreen
        val (why, tip) = words(r.cause)

        screen.addPreference(LongTextPreference(ctx).apply {
            title = getString(if (r.anr) R.string.report_anr else R.string.report_crash, r.appName(ctx))
            summary = getString(why)
            isSelectable = false
        })

        val help = PreferenceCategory(ctx).apply { title = getString(R.string.try_category) }
        screen.addPreference(help)
        help.addPreference(LongTextPreference(ctx).apply {
            summary = getString(tip)
            isSelectable = false
        })
        if (r.packageName != null && r.packageName != "android") {
            help.addPreference(Preference(ctx).apply {
                title = getString(R.string.app_info)
                summary = getString(R.string.app_info_summary)
                setOnPreferenceClickListener {
                    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", r.packageName, null)))
                    true
                }
            })
        }

        val out = PreferenceCategory(ctx).apply { title = getString(R.string.share_category) }
        screen.addPreference(out)
        out.addPreference(LongTextPreference(ctx).apply {
            summary = getString(R.string.share_note)
            isSelectable = false
        })
        out.addPreference(action(R.string.copy) {
            ctx.getSystemService(ClipboardManager::class.java)!!
                .setPrimaryClip(ClipData.newPlainText(getString(R.string.report_title), r.text(ctx)))
            Toast.makeText(ctx, R.string.copied, Toast.LENGTH_SHORT).show()
        })
        out.addPreference(action(R.string.share) {
            Sharing.share(ctx, Sharing.fileName("report"), r.text(ctx))
        })
        out.addPreference(action(R.string.save) { saveTo.launch(Sharing.fileName("report")) })

        val developers = PreferenceCategory(ctx).apply { title = getString(R.string.details_category) }
        screen.addPreference(developers)
        val details = LongTextPreference(ctx, mono = true).apply {
            summary = r.text(ctx)
            isVisible = detailsShown
        }
        val toggle = Preference(ctx)
        fun label() {
            toggle.title = getString(if (detailsShown) R.string.details_hide else R.string.details_show)
        }
        label()
        toggle.setOnPreferenceClickListener {
            detailsShown = !detailsShown
            details.isVisible = detailsShown
            label()
            true
        }
        developers.addPreference(toggle)
        developers.addPreference(details)
    }

    private fun action(label: Int, run: () -> Unit) = Preference(requireContext()).apply {
        title = getString(label)
        setOnPreferenceClickListener { run(); true }
    }

    /** What happened, and what may help. */
    private fun words(cause: Cause): Pair<Int, Int> = when (cause) {
        Cause.BUG -> R.string.why_bug to R.string.try_bug
        Cause.MEMORY_FULL -> R.string.why_memory_full to R.string.try_memory_full
        Cause.MEMORY_BUG -> R.string.why_memory_bug to R.string.try_bug
        Cause.MEMORY_CAUGHT -> R.string.why_memory_caught to R.string.try_bug
        Cause.ABORT -> R.string.why_abort to R.string.try_bug
        Cause.BLOCKED_CALL -> R.string.why_blocked_call to R.string.try_bug
        Cause.PERMISSION -> R.string.why_permission to R.string.try_permission
        Cause.NETWORK -> R.string.why_network to R.string.try_network
        Cause.GOOGLE -> R.string.why_google to R.string.try_google
        Cause.STORAGE -> R.string.why_storage to R.string.try_storage
        Cause.DATABASE -> R.string.why_database to R.string.try_database
        Cause.MISSING_PART -> R.string.why_missing_part to R.string.try_missing_part
        Cause.RULES -> R.string.why_rules to R.string.try_bug
        Cause.ANR -> R.string.why_anr to R.string.try_anr
    }

    private companion object {
        const val KEY_SHOWN = "details_shown"
    }
}

/** A row that shows all of its text. Ordinary rows cut it off after ten lines. */
class LongTextPreference(ctx: Context, private val mono: Boolean = false) : Preference(ctx) {
    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        val text = holder.findViewById(android.R.id.summary) as? TextView ?: return
        text.maxLines = Int.MAX_VALUE
        // Rows are reused, so set these both ways.
        text.typeface = if (mono) Typeface.MONOSPACE else Typeface.DEFAULT
        text.setTextIsSelectable(mono)
    }
}
