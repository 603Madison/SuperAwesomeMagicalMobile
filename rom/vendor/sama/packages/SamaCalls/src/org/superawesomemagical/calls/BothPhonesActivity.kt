// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.calls

import android.content.Intent
import android.os.Bundle
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity

/** The page for "Calls on both phones" (D108). */
class BothPhonesActivity : CollapsingToolbarBaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) show(BothPhonesFragment())
    }
}

class BothPhonesFragment : RowsFragment() {
    override fun rebuild() {
        val ctx = requireContext()
        val can = Bridge.canShare(ctx)
        preferenceScreen.removeAll()
        preferenceScreen.switch(getString(R.string.both_switch),
            getString(R.string.both_what) + if (can) "" else "\n\n" + getString(R.string.both_cannot),
            Bridge.isOn(ctx), enabled = can) { Bridge.set(ctx.applicationContext, it) }
        category(getString(R.string.both_setup)).run {
            row(null, getString(R.string.both_setup_text))
            row(getString(R.string.both_open_messages), null) {
                ctx.packageManager.getLaunchIntentForPackage("org.superawesomemagical.messages")
                    ?.let { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
        }
        category(getString(R.string.happens)).row(null, getString(R.string.both_happens_text))
        category(getString(R.string.both_emergency)).row(null, getString(R.string.both_emergency_text))
    }
}
