// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// A reminder that's ringing, over the lock screen too: OK = Done, left soft key = Snooze.
// Closing it changes nothing: it comes back in a few minutes until you press Done.
package org.superawesomemagical.flip.home

import org.superawesomemagical.flip.ui.*
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent

class RingActivity : Activity() {
    private var shownAt = 0L
    private val id get() = intent.getIntExtra("id", 0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent) }

    override fun onResume() {
        super.onResume()
        val r = Reminders(this).get(id)?.takeIf { it.ringing } ?: run { finish(); return }
        shownAt = SystemClock.elapsedRealtime()
        if (Reminders.unseen == id) Reminders.unseen = null
        MessagePage(this, homeSam(this), "Reminder").apply {
            set(r.text, "${Times.showDay(r.due, Prefs(this@RingActivity).use24h)}. Comes back every ${r.nagMinutes} minutes until Done.")
            keys("Snooze", "Done", "Close")
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        // It can pop up mid-press: ignore keys for a moment, so a stray OK doesn't mean Done.
        if (SystemClock.elapsedRealtime() - shownAt < 700 || event.repeatCount > 0) return true
        when {
            Keys.isOk(keyCode) -> { Reminders(this).done(id); Targets.toast(this, "Done"); finish() }
            Keys.isSoftLeft(keyCode) -> { Reminders(this).snooze(id); Targets.toast(this, "Back in 10 minutes"); finish() }
            Keys.isSoftRight(keyCode) || keyCode == KeyEvent.KEYCODE_BACK -> finish()
            else -> return super.onKeyDown(keyCode, event)
        }
        return true
    }

    companion object {
        fun intent(context: Context, id: Int): Intent = Intent(context, RingActivity::class.java)
            .putExtra("id", id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
