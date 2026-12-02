// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.home

import android.app.Activity
import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** What's new in this update (D71), in plain words, with the security patch level. */
class WhatsNewActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = getString(R.string.whats_new)
        actionBar?.setDisplayHomeAsUpEnabled(true)
        val pad = (20 * resources.displayMetrics.density).toInt()
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, pad)
        }
        column.addView(TextView(this).apply {
            text = getString(R.string.whats_new_patch, WhatsNew.securityPatch())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            alpha = 0.72f
            setPadding(0, 0, 0, pad / 2)
        })
        // Section headings are the lines without a bullet.
        for (line in WhatsNew.notes(this).second.lines()) {
            column.addView(TextView(this).apply {
                text = line
                val heading = line.isNotBlank() && !line.startsWith("•")
                setTextSize(TypedValue.COMPLEX_UNIT_SP, if (heading) 19f else 16f)
                if (heading) setTypeface(typeface, Typeface.BOLD)
                setPadding(0, if (heading) pad / 2 else 2, 0, 2)
                setLineSpacing(0f, 1.15f)
            })
        }
        setContentView(ScrollView(this).apply { addView(column) })
        WhatsNew.markSeen(this)
    }

    override fun onNavigateUp(): Boolean {
        finish()
        return true
    }
}
