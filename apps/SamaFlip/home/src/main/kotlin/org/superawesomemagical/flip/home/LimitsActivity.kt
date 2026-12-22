// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// Sets app limits (Limits.kt). Without an app: the list of limited apps. With one: its limits.
package org.superawesomemagical.flip.home

import org.superawesomemagical.flip.ui.*
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent

class LimitsActivity : Activity() {
    private lateinit var limits: Limits
    private lateinit var screen: ListScreen
    private val pkg get() = intent.getStringExtra(EXTRA_PKG)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        limits = Limits(this)
    }

    override fun onResume() {
        super.onResume()
        val sam = homeSam(this)
        window.statusBarColor = sam.p.bg
        screen = ListScreen(this, sam, pkg?.let { limits.label(it) } ?: "App limits", "", "Select", "Back")
        screen.attach()
        reload(keepPosition = false)
    }

    private fun reload(keepPosition: Boolean = true) = screen.show(pkg?.let { edit(it) } ?: overview(), keepPosition)

    private fun overview(): List<Row> {
        val limited = limits.limited().sortedBy { limits.label(it).lowercase() }
        if (limited.isEmpty()) return listOf(Row("No limits set", "In the app list, press Options on an app, then Limits"))
        return limited.map { p -> Row(limits.label(p), limits.describe(limits.current(p))) { startActivity(intent(this, p)) } }
    }

    private fun edit(pkg: String): List<Row> {
        if (limits.isExempt(pkg)) return listOf(Row("This app can't be limited", "Calls, texts and phone settings always open"))
        val now = limits.current(pkg)
        val h24 = Prefs(this).use24h
        val rows = mutableListOf<Row>()
        rows += Row("Rest hours", if (now.hasRest) "${Times.show(now.start, h24)} to ${Times.show(now.end, h24)}" else "Off") {
            Dialogs.list(this, homeSam(this), "Rest hours", listOf(
                Row("Choose times", "SAM Home won't open it then", number = 1) {
                    Times.ask(this, "Rest starts at") { s -> Times.ask(this, "Rest ends at") { e ->
                        if (s == e) Targets.toast(this, "Start and end are the same, so nothing changed")
                        else save(pkg, now.copy(start = s, end = e))
                    } }
                },
                Row("Off", number = 2) { save(pkg, now.copy(start = 0, end = 0)) },
            ))
        }
        rows += Row("Wait before opening", if (now.waitSeconds == 0) "Off" else "${now.waitSeconds} seconds") {
            Dialogs.list(this, homeSam(this), "Wait before opening", listOf(0, 10, 30, 60).mapIndexed { i, s ->
                Row(if (s == 0) "Off" else "$s seconds", number = i + 1) { save(pkg, now.copy(waitSeconds = s)) }
            })
        }
        limits.pending(pkg)?.let { (next, at) ->
            rows += Row("Changes ${Times.showDay(at, h24)}", "To: ${limits.describe(next)}. Press OK to keep today's limits") {
                limits.cancelPending(pkg); reload()
            }
        }
        rows += Row("Good to know", "Stricter limits start now. Easier ones start a day later. " +
            "Apps can still be opened from a notification.")
        return rows
    }

    private fun save(pkg: String, l: Limit) {
        Targets.toast(this, if (limits.set(pkg, l)) "Saved" else "That's easier, so it starts tomorrow")
        reload()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (Keys.isSoftRight(keyCode) || keyCode == KeyEvent.KEYCODE_BACK) { finish(); return true }
        return super.onKeyDown(keyCode, event)
    }

    companion object {
        private const val EXTRA_PKG = "pkg"
        fun intent(context: Context, pkg: String?): Intent =
            Intent(context, LimitsActivity::class.java).apply { pkg?.let { putExtra(EXTRA_PKG, it) } }
    }
}
