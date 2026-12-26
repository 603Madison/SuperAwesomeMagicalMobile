// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// The reminders list (D85). New reminder: type what, pick when, pick how often.
package org.superawesomemagical.flip.home

import org.superawesomemagical.flip.ui.*
import android.app.Activity
import android.os.Bundle
import android.view.KeyEvent

class RemindersActivity : Activity() {
    private lateinit var reminders: Reminders
    private lateinit var screen: ListScreen

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        reminders = Reminders(this)
    }

    override fun onResume() {
        super.onResume()
        val sam = homeSam(this)
        window.statusBarColor = sam.p.bg
        screen = ListScreen(this, sam, "Reminders", "New", "Select", "Back")
        screen.attach()
        reload(keepPosition = false)
    }

    private fun reload(keepPosition: Boolean = true) {
        val h24 = Prefs(this).use24h
        val rows = mutableListOf(Row("New reminder") { create() })
        for (r in reminders.all()) {
            val whenText = if (r.ringing) "Now" else Times.showDay(r.ringAt, h24)
            rows += Row(r.text, if (r.repeat == Repeat.ONCE) whenText else "$whenText, ${r.repeat.label.lowercase()}") { options(r) }
        }
        screen.show(rows, keepPosition)
    }

    private fun create() = Dialogs.input(this, homeSam(this), "Remind me to", "", "Take meds") { text ->
        if (text.isNotBlank()) pickWhen { due -> pickRepeat { repeat ->
            reminders.add(text.trim(), if (repeat == Repeat.WEEKDAYS) Reminders.next(Reminders.minuteOf(due), repeat, due - 60_000) else due, repeat)
            Targets.toast(this, "Saved"); reload()
        } }
    }

    private fun pickWhen(onDone: (Long) -> Unit) {
        val now = System.currentTimeMillis()
        val soon = listOf(10 to "In 10 minutes", 30 to "In 30 minutes", 60 to "In 1 hour", 120 to "In 2 hours")
        val rows = soon.mapIndexed { i, (min, label) -> Row(label, number = i + 1) { onDone(now + min * 60_000L) } }.toMutableList()
        rows += Row("At a time", "The next time the clock says it", number = 5) {
            Times.ask(this, "What time?") { t -> onDone(Reminders.next(t, Repeat.ONCE, System.currentTimeMillis())) }
        }
        rows += Row("Tomorrow at a time", number = 6) {
            Times.ask(this, "What time tomorrow?") { t ->
                val midnight = Reminders.next(0, Repeat.ONCE, System.currentTimeMillis())
                onDone(Reminders.next(t, Repeat.ONCE, midnight - 1))
            }
        }
        Dialogs.list(this, homeSam(this), "When?", rows)
    }

    private fun pickRepeat(onDone: (Repeat) -> Unit) {
        Dialogs.list(this, homeSam(this), "How often?", Repeat.values().mapIndexed { i, r -> Row(r.label, number = i + 1) { onDone(r) } })
    }

    private fun options(r: Reminder) {
        val rows = mutableListOf<Row>()
        if (r.ringing || r.repeat != Repeat.ONCE) rows += Row(if (r.ringing) "Done" else "Skip to the next one") { reminders.done(r.id); reload() }
        if (r.ringing) rows += Row("Snooze 10 minutes") { reminders.snooze(r.id); reload() }
        rows += Row("Change the time") { pickWhen { reminders.change(r, due = it); reload() } }
        rows += Row("How often", r.repeat.label) { pickRepeat { reminders.change(r, repeat = it); reload() } }
        rows += Row("If I ignore it", "Comes back every ${r.nagMinutes} minutes") {
            Dialogs.list(this, homeSam(this), "Come back every", listOf(5, 10, 15, 30).mapIndexed { i, m ->
                Row("$m minutes", number = i + 1) { reminders.change(r, nagMinutes = m); reload() }
            })
        }
        rows += Row("Delete") { reminders.delete(r.id); reload() }
        Dialogs.list(this, homeSam(this), r.text, rows)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when {
            Keys.isSoftLeft(keyCode) -> create()
            Keys.isSoftRight(keyCode) || keyCode == KeyEvent.KEYCODE_BACK -> finish()
            else -> return super.onKeyDown(keyCode, event)
        }
        return true
    }
}
