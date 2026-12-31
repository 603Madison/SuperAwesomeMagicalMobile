// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// The app list (D85). One app per row; the first nine have a number you can press to open them
// straight away. Left soft key (or holding OK) opens the app's options: move it, hide it, see its
// info or uninstall it. At the bottom: hidden apps and SAM Home settings.
package org.superawesomemagical.flip.home

import org.superawesomemagical.flip.ui.*
import android.app.Activity
import android.content.Intent
import android.content.pm.LauncherApps
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent

class MenuActivity : Activity() {
    private lateinit var apps: Apps
    private lateinit var screen: ListScreen
    private var entries: List<AppEntry> = emptyList()
    private var watcher: LauncherApps.Callback? = null
    private val hiddenMode get() = intent.getBooleanExtra(EXTRA_HIDDEN, false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        apps = Apps(this)
    }

    override fun onResume() {
        super.onResume()
        val sam = homeSam(this)
        window.statusBarColor = sam.p.bg
        screen = ListScreen(this, sam, if (hiddenMode) "Hidden apps" else "Apps", "Options", "Open", "Back")
        screen.attach()
        screen.list.setOnItemLongClickListener { _, _, pos, _ -> entries.getOrNull(pos)?.let { options(it) }; true }
        reload(keepPosition = false)
        watcher = apps.watch { runOnUiThread { reload() } }
    }

    override fun onPause() {
        super.onPause()
        watcher?.let { apps.unwatch(it) }
        watcher = null
    }

    private fun reload(keepPosition: Boolean = true, selectKey: String? = null) {
        entries = if (hiddenMode) apps.hidden() else apps.visible()
        val rows = entries.mapIndexed { i, app ->
            Row(app.label, icon = { app.icon() }, number = if (i < 9) i + 1 else null) { apps.launch(app) }
        }.toMutableList()
        if (!hiddenMode) {
            rows += Row("Reminders", subtitle = "They come back until you press Done") {
                startActivity(Intent(this, RemindersActivity::class.java))
            }
            rows += Row("Hidden apps", subtitle = "${apps.hidden().size} hidden") {
                startActivity(Intent(this, MenuActivity::class.java).putExtra(EXTRA_HIDDEN, true))
            }
            rows += Row("SAM Home settings", subtitle = "Name, clock, shortcut keys") {
                startActivity(Intent(this, SettingsActivity::class.java))
            }
        } else if (entries.isEmpty()) {
            rows += Row("No hidden apps", subtitle = "Hide an app from its options in the app list")
        }
        screen.show(rows, keepPosition)
        selectKey?.let { k -> entries.indexOfFirst { it.key == k }.takeIf { it >= 0 }?.let { screen.select(it) } }
    }

    private fun options(app: AppEntry) {
        val rows = mutableListOf<Row>()
        if (!hiddenMode) {
            rows += Row("Move up") { apps.move(app.key, -1); reload(selectKey = app.key) }
            rows += Row("Move down") { apps.move(app.key, +1); reload(selectKey = app.key) }
            rows += Row("Move to the top") { apps.move(app.key, Int.MIN_VALUE); reload(selectKey = app.key) }
            rows += Row("Hide from this list") { apps.setHidden(app.key, true); reload() }
        } else {
            rows += Row("Show in the app list") { apps.setHidden(app.key, false); reload() }
        }
        rows += Row("Limits", Limits(this).describe(Limits(this).current(app.component.packageName))) {
            startActivity(LimitsActivity.intent(this, app.component.packageName))
        }
        rows += Row("App info") {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", app.component.packageName, null)))
        }
        rows += Row("Uninstall", subtitle = "The phone asks you to confirm") {
            startActivity(Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.component.packageName, null)))
        }
        Dialogs.list(this, homeSam(this), app.label, rows)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        Keys.rowNumber(keyCode)?.let { if (screen.pickNumber(it)) return true }
        when {
            Keys.isSoftLeft(keyCode) -> {
                entries.getOrNull(screen.list.selectedItemPosition)?.let { options(it) }
                return true
            }
            Keys.isSoftRight(keyCode) || keyCode == KeyEvent.KEYCODE_BACK -> { finish(); return true }
        }
        return super.onKeyDown(keyCode, event)
    }

    companion object {
        const val EXTRA_HIDDEN = "hidden"
    }
}
