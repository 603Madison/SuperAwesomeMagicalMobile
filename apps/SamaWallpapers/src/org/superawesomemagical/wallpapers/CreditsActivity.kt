/*
 * Copyright (C) 2026 SuperAwesomeMagicalMobile
 * SPDX-License-Identifier: Apache-2.0
 */

package org.superawesomemagical.wallpapers

import android.os.Bundle
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/** Who made each wallpaper and its licence (CREDITS.txt, written by build/build-wallpapers). */
class CreditsActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (24 * resources.displayMetrics.density).toInt()
        val text = TextView(this)
        text.setPadding(pad, pad, pad, pad)
        text.textSize = 15f
        text.setTextIsSelectable(true)
        text.text = assets.open("CREDITS.txt").bufferedReader().use { it.readText() }
        val scroll = ScrollView(this)
        scroll.fitsSystemWindows = true
        scroll.addView(text)
        setContentView(scroll)
    }
}
