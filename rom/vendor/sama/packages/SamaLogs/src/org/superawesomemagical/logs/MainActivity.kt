// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.logs

import android.content.Intent
import android.os.Bundle
import android.os.UserManager
import android.text.format.DateUtils
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity
import java.util.concurrent.Executors

class MainActivity : CollapsingToolbarBaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(com.android.settingslib.collapsingtoolbar.R.id.content_frame, MainFragment())
                .commit()
        }
    }
}

class MainFragment : PreferenceFragmentCompat() {
    private val background = Executors.newSingleThreadExecutor()

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        preferenceScreen = preferenceManager.createPreferenceScreen(requireContext())
    }

    override fun onResume() {
        super.onResume()
        val ctx = requireContext().applicationContext
        // Logs and crashes of every user on the phone, so only for its admin.
        if (!ctx.getSystemService(UserManager::class.java)!!.isAdminUser) {
            show(null)
            return
        }
        background.execute {
            val reports = Report.recent(ctx)
            activity?.runOnUiThread { if (isResumed) show(reports) }
        }
    }

    override fun onDestroy() {
        background.shutdown()
        super.onDestroy()
    }

    /** [reports] is null for people who may not see them. */
    private fun show(reports: List<Report>?) {
        val ctx = requireContext()
        val screen = preferenceScreen
        screen.removeAll()
        screen.addPreference(Preference(ctx).apply {
            title = getString(R.string.privacy_title)
            summary = getString(R.string.privacy_summary)
            isSelectable = false
        })
        if (reports != null) {
            screen.addPreference(Preference(ctx).apply {
                title = getString(R.string.log_title)
                summary = getString(R.string.log_summary)
                setOnPreferenceClickListener {
                    startActivity(Intent(ctx, LogActivity::class.java)); true
                }
            })
        }
        val recent = PreferenceCategory(ctx).apply { title = getString(R.string.recent_category) }
        screen.addPreference(recent)
        if (reports.isNullOrEmpty()) {
            recent.addPreference(Preference(ctx).apply {
                title = getString(if (reports == null) R.string.recent_other_user else R.string.recent_none)
                isSelectable = false
            })
            return
        }
        for (r in reports) {
            recent.addPreference(Preference(ctx).apply {
                title = r.appName(ctx)
                val ago = DateUtils.getRelativeTimeSpanString(r.time, System.currentTimeMillis(),
                    DateUtils.MINUTE_IN_MILLIS)
                summary = getString(if (r.anr) R.string.kind_anr else R.string.kind_crash, ago)
                setOnPreferenceClickListener {
                    ReportActivity.picked = r
                    startActivity(Intent(ctx, ReportActivity::class.java)
                        .putExtra(ReportActivity.EXTRA_TIME, r.time))
                    true
                }
            })
        }
    }
}
