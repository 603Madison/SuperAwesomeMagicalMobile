// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// Shown instead of an app that's resting or has a wait (Limits.kt). Says why, and when it opens.
package org.superawesomemagical.flip.home

import org.superawesomemagical.flip.ui.*
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent

class HeldActivity : Activity() {
    private lateinit var page: MessagePage
    private val main = Handler(Looper.getMainLooper())
    private var endsAt = 0L
    private var ready = false
    private val pkg get() = intent.getStringExtra(EXTRA_PKG).orEmpty()

    private val tick = object : Runnable {
        override fun run() {
            val left = (endsAt - SystemClock.elapsedRealtime() + 999) / 1000
            if (left > 0) { page.set(left.toString(), "Take a breath. You can open it after this."); main.postDelayed(this, 200) }
            else { ready = true; page.set("Ready", "Still want it? Press OK."); page.keys("", "Open", "Back") }
        }
    }

    override fun onResume() {
        super.onResume()
        page = MessagePage(this, homeSam(this), intent.getStringExtra(EXTRA_LABEL).orEmpty())
        val limit = Limits(this).current(pkg)
        ready = false
        if (limit.restsAt(Limits.minuteNow())) {
            page.set("Resting", "You can open it again at ${Times.show(limit.end, Prefs(this).use24h)}.")
            page.keys("", "", "Back")
        } else {
            page.keys("", "", "Back")
            endsAt = SystemClock.elapsedRealtime() + limit.waitSeconds * 1000L
            tick.run()
        }
    }

    // Leaving starts the wait again: it only counts while you're looking at it.
    override fun onPause() { super.onPause(); main.removeCallbacks(tick) }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent) }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when {
            Keys.isOk(keyCode) -> if (ready && event.repeatCount == 0) {
                @Suppress("DEPRECATION")
                try { intent.getParcelableExtra<Intent>(EXTRA_OPEN)?.let { startActivity(it) } }
                catch (e: ActivityNotFoundException) { Targets.toast(this, "That app isn't installed any more") }
                finish()
            }
            Keys.isSoftRight(keyCode) || keyCode == KeyEvent.KEYCODE_BACK -> finish()
            else -> return super.onKeyDown(keyCode, event)
        }
        return true
    }

    companion object {
        const val EXTRA_PKG = "pkg"
        const val EXTRA_LABEL = "label"
        const val EXTRA_OPEN = "open"
    }
}
