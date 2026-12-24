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
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity
import org.superawesomemagical.wellbeing.R
import org.superawesomemagical.wellbeing.WellbeingEngine

/** Today's screen time per app, highest first. Tap one to limit it. Stays on the phone. */
class DashboardActivity : CollapsingToolbarBaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(CONTENT, DashboardFragment()).commit()
        }
    }
}

class DashboardFragment : PreferenceFragmentCompat() {
    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        val ctx = requireContext()
        val screen = preferenceManager.createPreferenceScreen(ctx)
        preferenceScreen = screen

        val usage = WellbeingEngine(ctx).usageTodayMinutes()
            .filterValues { it > 0 }
            .toList().sortedByDescending { it.second }

        if (usage.isEmpty()) {
            screen.addPreference(Preference(ctx).apply {
                summary = getString(R.string.dashboard_empty); isSelectable = false
            })
            return
        }
        // Tap an app to limit it. The home screen and other parts of the system can't be limited.
        val canLimit = AppPicker.launchableApps(ctx).map { it.first }.toSet()
        for ((pkg, minutes) in usage) {
            screen.addPreference(Preference(ctx).apply {
                title = AppPicker.label(ctx, pkg)
                summary = formatMinutes(ctx, minutes)
                isSelectable = pkg in canLimit
                setOnPreferenceClickListener {
                    startActivity(Intent(ctx, AppRuleActivity::class.java)
                        .putExtra(AppRuleActivity.EXTRA_PACKAGE, pkg))
                    true
                }
            })
        }
    }

    private fun formatMinutes(ctx: android.content.Context, minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return if (h > 0) ctx.getString(R.string.usage_h_m, h, m)
        else ctx.getString(R.string.usage_m, m)
    }
}
