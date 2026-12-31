// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// SAM Home settings (D85). One list, each row says what it is and what it's set to now; OK changes
// it. Plain words, no nested menus deeper than one pop-up.
package org.superawesomemagical.flip.home

import org.superawesomemagical.flip.ui.*
import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent

class SettingsActivity : Activity() {
    private lateinit var apps: Apps
    private lateinit var screen: ListScreen

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        apps = Apps(this)
    }

    override fun onResume() {
        super.onResume()
        rebuild(keepPosition = false)
    }

    /** Rebuilds the whole screen, so theme and text-size changes show at once. */
    private fun rebuild(keepPosition: Boolean = true) {
        val pos = if (::screen.isInitialized) screen.list.selectedItemPosition else 0
        val sam = homeSam(this)
        window.statusBarColor = sam.p.bg
        screen = ListScreen(this, sam, "SAM Home settings", "", "Change", "Back")
        screen.attach()
        screen.show(rows(sam), keepPosition = false)
        if (keepPosition && pos > 0) screen.select(pos)
    }

    private fun rows(sam: Sam): List<Row> {
        val prefs = sam.prefs
        val rows = mutableListOf<Row>()
        rows += Row("Your name", prefs.name.ifEmpty { "Not set (for the greeting)" }) {
            Dialogs.input(this, homeSam(this), "Your name", prefs.name, "First name") { prefs.name = it; rebuild() }
        }
        rows += Row("Clock", if (prefs.use24h) "24-hour (15:45)" else "12-hour (3:45)") {
            prefs.use24h = !prefs.use24h; rebuild()
        }
        rows += Row("Theme", if (prefs.lightTheme) "Light" else "Dark") {
            prefs.lightTheme = !prefs.lightTheme; rebuild()
        }
        rows += Row("Home screen background", prefs.background.label) {
            val choices = Background.entries.map { b ->
                Row(b.label, icon = b.thumbnail(this)?.let { picture -> { picture } }) { prefs.background = b; rebuild() }
            }
            Dialogs.list(this, homeSam(this), "Home screen background", choices)
        }
        rows += Row("Text size", if (prefs.largeText) "Large" else "Normal") {
            prefs.largeText = !prefs.largeText; rebuild()
        }
        rows += Row("Typing a number", typingLabel(prefs)) {
            Dialogs.list(this, homeSam(this), "Typing a number opens", listOf(
                Row("Main number", "Calls from your main phone's number") { prefs.typing = Targets.TYPE_MAIN; rebuild() },
                Row("This phone", "The phone's own dialer") { prefs.typing = Targets.TYPE_PHONE; rebuild() },
                Row("Ask each time") { prefs.typing = Targets.TYPE_ASK; rebuild() },
            ))
        }
        for (key in Prefs.SHORTCUT_KEYS) {
            rows += Row(KEY_NAMES.getValue(key), Targets.label(apps, prefs.shortcut(key))) { pickTarget(key) }
        }
        for (id in prefs.taught.sorted()) {
            rows += Row(TaughtKeys.name(id), Targets.label(apps, prefs.shortcut(id))) { pickTarget(id) }
        }
        rows += Row("Teach a key", "Set another key, like the mail key") {
            @Suppress("DEPRECATION")
            startActivityForResult(Intent(this, TeachKeyActivity::class.java), TEACH)
        }
        rows += Row("Key helper", if (TaughtKeys.helperOn(this)) "On: taught keys work everywhere"
            else "Off: taught keys only work on the home screen") {
            try { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            catch (e: ActivityNotFoundException) {
                Targets.toast(this, "This phone has no accessibility setting. Use the setup script on a computer.")
            }
        }
        rows += Row("App limits", Limits(this).limited().size.let { if (it == 0) "None set" else "$it limited" }) {
            startActivity(LimitsActivity.intent(this, null))
        }
        rows += Row("Hidden apps", "${apps.hidden().size} hidden") {
            startActivity(Intent(this, MenuActivity::class.java).putExtra(MenuActivity.EXTRA_HIDDEN, true))
        }
        val missing = listOf(Manifest.permission.READ_SMS, Manifest.permission.READ_CALL_LOG)
            .filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) {
            rows += Row("Show unread texts and missed calls", "Off. Press OK to allow") {
                requestPermissions(missing.toTypedArray(), 1)
            }
        }
        rows += Row("Make SAM Home the home screen", "Opens the phone's home app setting") {
            try { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
            catch (e: ActivityNotFoundException) {
                Targets.toast(this, "This phone has no home setting. Use the setup script on a computer.")
            }
        }
        rows += Row("Key test", "See what each key sends") {
            startActivity(Intent(this, KeyTestActivity::class.java))
        }
        rows += Row("Phone settings") { Targets.open(this, apps, Targets.SETTINGS) }
        val version = packageManager.getPackageInfo(packageName, 0).versionName
        rows += Row("About", "SAM Home $version. Apache-2.0. Lexend font: SIL Open Font License.")
        return rows
    }

    private fun typingLabel(prefs: Prefs): String = when {
        prefs.typing == Targets.TYPE_PHONE -> "Opens this phone's dialer"
        !Targets.canUseMain(this) -> "Opens this phone's dialer. Main number needs \"Calls on both phones\" and the newest SAM Messages"
        prefs.typing == Targets.TYPE_ASK -> "Asks each time"
        else -> "Opens Main number"
    }

    /** The pop-up for a shortcut key: nothing, the built-ins, then every app. */
    private fun pickTarget(key: String) {
        val prefs = Prefs(this)
        val taught = key !in Prefs.SHORTCUT_KEYS
        val choose = { t: String ->
            prefs.setShortcut(key, t)
            if (taught) prefs.taught = prefs.taught + key
            rebuild()
        }
        val rows = mutableListOf(
            if (taught) Row("Leave it to the phone", "SAM Home forgets this key") { prefs.taught = prefs.taught - key; rebuild() }
            else Row("Nothing") { choose(Targets.NONE) },
        )
        Targets.BUILT_IN.forEach { t -> rows += Row(Targets.label(apps, t)) { choose(t) } }
        apps.visible().forEach { app -> rows += Row(app.label, icon = { app.icon() }) { choose("a:" + app.key) } }
        Dialogs.list(this, homeSam(this), KEY_NAMES[key] ?: TaughtKeys.name(key), rows)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val key = data?.getStringExtra(TeachKeyActivity.EXTRA_KEY) ?: return
        // After onResume has rebuilt the list, so the pop-up ends up on top of it.
        if (requestCode == TEACH) window.decorView.post { pickTarget(key) }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        rebuild()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (Keys.isSoftRight(keyCode) || keyCode == KeyEvent.KEYCODE_BACK) { finish(); return true }
        return super.onKeyDown(keyCode, event)
    }

    companion object {
        private const val TEACH = 2
        val KEY_NAMES = mapOf(
            "soft_left" to "Left soft key",
            "soft_right" to "Right soft key",
            "up" to "D-pad up",
            "down" to "D-pad down",
            "left" to "D-pad left",
            "right" to "D-pad right",
        )
    }
}
