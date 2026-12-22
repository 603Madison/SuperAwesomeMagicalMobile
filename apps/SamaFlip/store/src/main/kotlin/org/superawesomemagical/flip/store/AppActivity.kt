// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// One app's page in SAM Store (D85): what it is, and Install / Update / Open / Uninstall.
package org.superawesomemagical.flip.store

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.Html
import android.view.KeyEvent
import android.widget.ScrollView
import org.superawesomemagical.flip.ui.Keys
import org.superawesomemagical.flip.ui.ListScreen
import org.superawesomemagical.flip.ui.Row
import org.superawesomemagical.flip.ui.Sam
import org.superawesomemagical.flip.ui.TclMenuBar

class AppActivity : Activity() {
    private lateinit var screen: ListScreen
    private val app: StoreApp? get() = Catalog.apps.firstOrNull { it.packageName == intent.getStringExtra("pkg") }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Catalog.apps.isEmpty()) Catalog.loadCached(this)
    }

    override fun onResume() {
        super.onResume()
        val a = app ?: run { finish(); return }
        screen = ListScreen(this, Sam(this), a.name, "", "Select", "Back")
        window.statusBarColor = screen.sam.p.bg
        screen.attach()
        Installer.onChange = { show() }
        show(keepPosition = false)
    }

    override fun onPause() {
        super.onPause()
        Installer.onChange = null
    }

    private fun show(keepPosition: Boolean = true) {
        val a = app ?: return
        val installed = Catalog.installedVersion(this, a.packageName)
        val installedName = Catalog.installedName(this, a.packageName)
        val busy = Installer.status[a.packageName]
        val rows = mutableListOf<Row>()
        when {
            busy != null -> rows += Row(busy, "Please wait")
            installed == null -> rows += Row("Install", MainActivity.mb(a.size)) { Installer.install(this, a) }
            installed < a.versionCode -> rows += Row("Update to ${a.versionName}",
                "You have $installedName · ${MainActivity.mb(a.size)}") { Installer.install(this, a) }
        }
        if (installed != null && busy == null) {
            packageManager.getLaunchIntentForPackage(a.packageName)?.let { launch ->
                rows += Row("Open") { startActivity(launch) }
            }
        }
        if (a.summary.isNotEmpty()) rows += Row(a.summary)
        if (a.description.isNotEmpty()) rows += Row("Read more", "The developer's full description") { describe(a) }
        rows += Row("Version", if (installedName != null && installed == a.versionCode) "${a.versionName} (installed)"
            else "${a.versionName}" + (installedName?.let { " · you have $it" } ?: ""))
        if (!a.forKeypads) rows += Row("Made for touchscreens", "Parts of it may be hard to use with keys")
        if (a.license.isNotEmpty()) rows += Row("Licence", a.license)
        rows += Row("From", a.repo.name)
        if (installed != null && busy == null) {
            rows += Row("Uninstall", "The phone asks you to confirm") {
                startActivity(Intent(Intent.ACTION_DELETE, Uri.fromParts("package", a.packageName, null)))
            }
        }
        screen.show(rows, keepPosition)
    }

    /** The full description, scrolled with the D-pad. */
    private fun describe(a: StoreApp) {
        val sam = screen.sam
        val text = sam.text(14f).apply {
            text = Html.fromHtml(a.description, Html.FROM_HTML_MODE_COMPACT)
            setPadding(sam.dp(14), sam.dp(10), sam.dp(14), sam.dp(10))
        }
        val scroll = ScrollView(this).apply { addView(text); isFocusable = true }
        val dialog = AlertDialog.Builder(this, org.superawesomemagical.flip.ui.R.style.Theme_SamFlip_Dialog)
            .setView(scroll).create()
        dialog.setOnKeyListener { d, code, ev ->
            if (ev.action == KeyEvent.ACTION_UP && (Keys.isSoftRight(code) || Keys.isOk(code))) { d.dismiss(); true } else false
        }
        dialog.setOnShowListener { TclMenuBar.label(dialog, "", "Close", "Close"); scroll.requestFocus() }
        dialog.show()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (Keys.isSoftRight(keyCode) || keyCode == KeyEvent.KEYCODE_BACK) { finish(); return true }
        return super.onKeyDown(keyCode, event)
    }
}
