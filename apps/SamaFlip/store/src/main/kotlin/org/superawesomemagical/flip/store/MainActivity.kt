// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// SAM Store's list (D85): updates first, then apps made for keypads; apps made for touchscreens
// only if you turn them on. 1-9 open the first nine. Left soft key checks for updates.
package org.superawesomemagical.flip.store

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import org.superawesomemagical.flip.ui.Keys
import org.superawesomemagical.flip.ui.ListScreen
import org.superawesomemagical.flip.ui.Row
import org.superawesomemagical.flip.ui.Sam
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private lateinit var screen: ListScreen
    private val main = Handler(Looper.getMainLooper())
    private var refreshing = false

    private val prefs get() = getSharedPreferences("store", Context.MODE_PRIVATE)
    private var showTouchApps: Boolean
        get() = prefs.getBoolean("touch_apps", false)
        set(v) = prefs.edit().putBoolean("touch_apps", v).apply()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Catalog.loadCached(this)
        refresh()
    }

    override fun onResume() {
        super.onResume()
        screen = ListScreen(this, Sam(this), "SAM Store", "Refresh", "Open", "Exit")
        window.statusBarColor = screen.sam.p.bg
        screen.attach()
        Installer.onChange = { show() }
        show(keepPosition = false)
    }

    override fun onPause() {
        super.onPause()
        Installer.onChange = null
    }

    private fun refresh() {
        if (refreshing) return
        refreshing = true
        Executors.newSingleThreadExecutor().execute {
            Catalog.refresh(applicationContext)
            main.post { refreshing = false; if (::screen.isInitialized) show() }
        }
        if (::screen.isInitialized) show()
    }

    private fun show(keepPosition: Boolean = true) {
        val rows = mutableListOf<Row>()
        val apps = Catalog.apps.filter { it.forKeypads || showTouchApps }
        val updates = apps.filter { a -> Catalog.installedVersion(this, a.packageName)?.let { it < a.versionCode } == true }
        val rest = apps - updates.toSet()
        var n = 1
        fun row(app: StoreApp, isUpdate: Boolean) {
            val busy = Installer.status[app.packageName]
            val installed = Catalog.installedName(this, app.packageName)
            val line = when {
                busy != null -> busy
                isUpdate -> "Update: $installed → ${app.versionName}"
                installed != null -> "Installed · $installed"
                else -> "Not installed · ${mb(app.size)}"
            } + if (!app.forKeypads) " · made for touchscreens" else ""
            rows += Row(app.name, line, number = (n++).takeIf { it <= 9 }) { open(app) }
        }
        updates.forEach { row(it, true) }
        rest.forEach { row(it, false) }
        if (apps.isEmpty()) {
            rows += Row(if (refreshing) "Checking for apps…" else "No apps yet",
                if (refreshing) "This takes a few seconds" else "Press the left soft key to check again")
        } else if (refreshing) {
            rows += Row("Checking for updates…")
        }
        for (p in Catalog.problems) rows += Row("Couldn't check a source", "$p. Showing its last list.")
        rows += Row("Apps made for touchscreens", if (showTouchApps) "Shown. Press OK to hide them" else
            "Hidden: they're hard to use with keys. Press OK to show them") {
            showTouchApps = !showTouchApps; show()
        }
        rows += Row("Sources", Catalog.repos(this).joinToString(", ") { it.name.removePrefix("SuperAwesomeMagical") })
        screen.show(rows, keepPosition)
    }

    private fun open(app: StoreApp) =
        startActivity(Intent(this, AppActivity::class.java).putExtra("pkg", app.packageName))

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        Keys.rowNumber(keyCode)?.let { if (screen.pickNumber(it)) return true }
        when {
            Keys.isSoftLeft(keyCode) -> { refresh(); return true }
            Keys.isSoftRight(keyCode) || keyCode == KeyEvent.KEYCODE_BACK -> { finish(); return true }
        }
        return super.onKeyDown(keyCode, event)
    }

    companion object {
        fun mb(bytes: Long) = if (bytes < 1_000_000) "${(bytes / 1000).coerceAtLeast(1)} KB"
            else "%.1f MB".format(bytes / 1_000_000.0)
    }
}
