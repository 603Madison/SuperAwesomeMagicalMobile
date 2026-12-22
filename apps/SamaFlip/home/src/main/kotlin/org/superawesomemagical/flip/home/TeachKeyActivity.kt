// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// "Teach a key" (D85): press the key, and it goes back to Settings, which asks what it opens.
package org.superawesomemagical.flip.home

import org.superawesomemagical.flip.ui.*
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.LinearLayout
import android.widget.TextView

class TeachKeyActivity : Activity() {
    private lateinit var message: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val sam = homeSam(this)
        window.statusBarColor = sam.p.bg
        message = sam.text(18f, 500).apply { text = "Press the key you want to set" }
        val hint = sam.text(13f, 400, sam.p.quiet).apply {
            text = if (TaughtKeys.helperOn(this@TeachKeyActivity)) "For example, the mail key."
                else "For example, the mail key. If the phone opens something else instead, " +
                    "turn on the key helper first (in SAM Home settings)."
        }
        val bar = softKeyBar(sam, "", "", "Cancel")
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(sam.p.bg)
            addView(sam.title("Teach a key").apply { setTextColor(sam.p.name) })
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(sam.dp(12), sam.dp(4), sam.dp(12), sam.dp(4))
                addView(message)
                addView(hint, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f).apply { topMargin = sam.dp(10) })
            }, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(bar, LinearLayout.LayoutParams(MATCH_PARENT, sam.dp(30)))
        })
        if (TclMenuBar.label(this, "", "", "Cancel")) bar.visibility = View.GONE
    }

    override fun onResume() { super.onResume(); KeyHelperService.teaching = ::learned }
    override fun onPause() { super.onPause(); KeyHelperService.teaching = null }

    private fun learned(event: KeyEvent) {
        setResult(RESULT_OK, Intent().putExtra(EXTRA_KEY, TaughtKeys.id(event)))
        finish()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        if (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN) return super.dispatchKeyEvent(event)
        // Act on release, so the screen underneath doesn't see half of the press.
        if (event.action == KeyEvent.ACTION_UP) when {
            code == KeyEvent.KEYCODE_BACK || Keys.isSoftRight(code) -> finish()
            // The OK press that opened this screen can end here; it isn't an answer.
            Keys.isOk(code) -> Unit
            TaughtKeys.isReserved(event) -> message.text = "That key already has a job. Try another one"
            else -> learned(event)
        }
        return true
    }

    companion object { const val EXTRA_KEY = "key" }
}
