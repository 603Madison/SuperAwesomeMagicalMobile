// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// Notifications as a list you can use with keys. One per row: the app and title, then the text.
// OK opens it, the left soft key shows its buttons (Answer, Mark as read…) and Dismiss, the last
// rows clear them all. Needs notification access for SAM Home (AlertsListener); without it, the
// list says how to turn it on.
package org.superawesomemagical.flip.home

import org.superawesomemagical.flip.ui.*
import android.app.Activity
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.service.notification.StatusBarNotification
import android.text.format.DateUtils
import android.view.KeyEvent

class NotificationsActivity : Activity() {
    private lateinit var screen: ListScreen
    private var shown: List<StatusBarNotification> = emptyList()
    private val listener = { runOnUiThread { if (!isFinishing) reload() } }

    override fun onResume() {
        super.onResume()
        val sam = homeSam(this)
        window.statusBarColor = sam.p.bg
        screen = ListScreen(this, sam, "Notifications", "Options", "Open", "Back")
        screen.attach()
        screen.list.setOnItemLongClickListener { _, _, pos, _ -> shown.getOrNull(pos)?.let { options(it) }; true }
        AlertsListener.listeners += listener
        reload(keepPosition = false)
    }

    override fun onPause() {
        AlertsListener.listeners -= listener
        super.onPause()
    }

    private fun reload(keepPosition: Boolean = true) {
        if (!AlertsListener.allowed(this)) {
            shown = emptyList()
            screen.show(listOf(
                Row("Turn on notification access", subtitle = "Find SAM Home in the list and turn it on. Then come back.") {
                    start(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                },
            ), keepPosition)
            return
        }
        shown = AlertsListener.showing()
        val rows = shown.mapIndexed { i, sbn ->
            Row(title(sbn), subtitle = text(sbn), number = if (i < 9) i + 1 else null) { open(sbn) }
        }.toMutableList()
        if (shown.isEmpty()) {
            rows += Row(if (AlertsListener.current == null) "Starting…" else "No notifications")
        } else if (shown.any { it.isClearable }) {
            rows += Row("Clear all", subtitle = "Ongoing ones, like a call, stay") {
                AlertsListener.dismissAll()
                reload()
            }
        }
        screen.show(rows, keepPosition)
    }

    private fun appName(sbn: StatusBarNotification): String = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(sbn.packageName, 0)).toString()
    } catch (_: PackageManager.NameNotFoundException) {
        sbn.packageName
    }

    private fun title(sbn: StatusBarNotification): String {
        val extras = sbn.notification.extras
        val title = extras.getCharSequence("android.title")?.toString()?.trim().orEmpty()
        val app = appName(sbn)
        return if (title.isEmpty() || title == app) app else "$app · $title"
    }

    private fun text(sbn: StatusBarNotification): String {
        val extras = sbn.notification.extras
        val text = (extras.getCharSequence("android.bigText") ?: extras.getCharSequence("android.text")
            ?: sbn.notification.tickerText)?.toString()?.trim().orEmpty()
        val time = DateUtils.getRelativeTimeSpanString(sbn.postTime, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)
        val short = if (text.length > 120) text.take(119) + "…" else text
        return if (short.isEmpty()) time.toString() else "$short\n$time"
    }

    /** Like tapping it: opens what it's about. */
    private fun open(sbn: StatusBarNotification) {
        val intent = sbn.notification.contentIntent
        if (intent == null) {
            Targets.toast(this, "This one has nothing to open")
            return
        }
        if (send(intent) && sbn.notification.flags and android.app.Notification.FLAG_AUTO_CANCEL != 0) {
            AlertsListener.dismiss(sbn)
        }
    }

    private fun options(sbn: StatusBarNotification) {
        val rows = mutableListOf<Row>()
        // Its own buttons. Ones that need typed text (a quick reply) are left out: open it to reply.
        sbn.notification.actions.orEmpty()
            .filter { it.actionIntent != null && it.remoteInputs.isNullOrEmpty() }
            .forEach { action -> rows += Row(action.title?.toString() ?: "Button") { send(action.actionIntent); reload() } }
        rows += Row("Open") { open(sbn) }
        if (sbn.isClearable) rows += Row("Dismiss") { AlertsListener.dismiss(sbn); reload() }
        rows += Row("App notification settings", subtitle = appName(sbn)) {
            start(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, sbn.packageName))
        }
        Dialogs.list(this, homeSam(this), title(sbn), rows)
    }

    private fun send(intent: PendingIntent): Boolean = try {
        intent.send()
        true
    } catch (_: PendingIntent.CanceledException) {
        Targets.toast(this, "That notification has expired")
        reload()
        false
    }

    private fun start(intent: Intent) = try {
        startActivity(intent)
    } catch (_: Exception) {
        Targets.toast(this, "This phone has no screen for that")
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        Keys.rowNumber(keyCode)?.let { if (screen.pickNumber(it)) return true }
        when {
            Keys.isSoftLeft(keyCode) -> {
                shown.getOrNull(screen.list.selectedItemPosition)?.let { options(it) }
                return true
            }
            Keys.isSoftRight(keyCode) || keyCode == KeyEvent.KEYCODE_BACK -> { finish(); return true }
        }
        return super.onKeyDown(keyCode, event)
    }
}
