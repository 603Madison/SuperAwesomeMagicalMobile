// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// Key test (D85): shows the code every key sends, so a new flip phone's soft keys can be added to
// Keys.kt. Press Back twice, or hold OK, to leave.
package org.superawesomemagical.flip.home

import org.superawesomemagical.flip.ui.*
import android.app.Activity
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.LinearLayout
import android.widget.TextView

class KeyTestActivity : Activity() {
    private lateinit var sam: Sam
    private lateinit var last: TextView
    private lateinit var history: TextView
    private val seen = ArrayDeque<String>()
    private var lastBack = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sam = homeSam(this)
        window.statusBarColor = sam.p.bg
        last = sam.text(18f, 500).apply { text = "Press any key" }
        history = sam.text(13f, 400, sam.p.quiet)
        val bar = softKeyBar(sam, "", "Hold OK: exit", "")
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(sam.p.bg)
            addView(sam.title("Key test").apply { setTextColor(sam.p.name) })
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(sam.dp(12), sam.dp(4), sam.dp(12), sam.dp(4))
                addView(last)
                addView(history, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f).apply { topMargin = sam.dp(10) })
            }, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(bar, LinearLayout.LayoutParams(MATCH_PARENT, sam.dp(30)))
        })
        if (TclMenuBar.label(this, "", "Hold OK: exit", "")) bar.visibility = android.view.View.GONE
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            val code = event.keyCode
            val name = KeyEvent.keyCodeToString(code).removePrefix("KEYCODE_")
            val role = when {
                Keys.isSoftLeft(code) -> " = left soft key"
                Keys.isSoftRight(code) -> " = right soft key"
                Keys.isOk(code) -> " = OK"
                else -> ""
            }
            if (event.repeatCount == 0) {
                last.text = "$name ($code)$role"
                seen.addFirst("$name ($code)$role")
                while (seen.size > 9) seen.removeLast()
                history.text = seen.drop(1).joinToString("\n")
            }
            if (Keys.isOk(code) && event.repeatCount >= 15) { finish(); return true }
            if (code == KeyEvent.KEYCODE_BACK && event.repeatCount == 0) {
                val now = SystemClock.uptimeMillis()
                if (now - lastBack < 1500) { finish(); return true }
                lastBack = now
            }
            // Let volume keys still change the volume.
            if (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN) return super.dispatchKeyEvent(event)
        }
        return true
    }
}
