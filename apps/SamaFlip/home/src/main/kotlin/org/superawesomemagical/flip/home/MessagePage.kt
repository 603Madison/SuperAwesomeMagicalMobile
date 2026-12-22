// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// A whole-screen message: a name, one big line, one small line, and the soft-key labels.
package org.superawesomemagical.flip.home

import org.superawesomemagical.flip.ui.*
import android.app.Activity
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout

class MessagePage(private val activity: Activity, private val sam: Sam, name: String) {
    private val big = sam.text(28f, 500).apply { gravity = Gravity.CENTER; maxLines = 4 }
    private val small = sam.text(15f, 400, sam.p.quiet).apply { gravity = Gravity.CENTER }
    private val root = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(sam.p.bg)
        addView(LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(sam.dp(16), sam.dp(8), sam.dp(16), sam.dp(8))
            addView(sam.text(16f, 500, sam.p.name).apply { text = name; gravity = Gravity.CENTER; maxLines = 2 })
            for (v in listOf(big, small)) addView(v, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = sam.dp(12) })
        }, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
    }
    private var bar: View? = null

    init {
        activity.window.statusBarColor = sam.p.bg
        activity.setContentView(root)
    }

    fun set(bigText: String, smallText: String) { big.text = bigText; small.text = smallText }

    fun keys(left: String, center: String, right: String) {
        bar?.let { root.removeView(it) }
        bar = if (TclMenuBar.label(activity, left, center, right)) null
            else softKeyBar(sam, left, center, right).also { root.addView(it, LinearLayout.LayoutParams(MATCH_PARENT, sam.dp(30))) }
    }
}
