// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// Lets SAM Home read the phone's notifications, so they can be shown as a list that works with keys
// (NotificationsActivity). Android's own pull-down shade can't be used without a touchscreen on some
// flip phones. Off until notification access is turned on: Settings, Apps, Special app access,
// Notification access, SAM Home (or flip-setup / adb: cmd notification allow_listener).
package org.superawesomemagical.flip.home

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class AlertsListener : NotificationListenerService() {
    override fun onListenerConnected() {
        current = this
        changed()
    }

    override fun onListenerDisconnected() {
        if (current === this) current = null
        changed()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) = changed()
    override fun onNotificationRemoved(sbn: StatusBarNotification) = changed()

    companion object {
        @Volatile
        var current: AlertsListener? = null
            private set

        /** Called on the main thread when the list may have changed. */
        val listeners = mutableSetOf<() -> Unit>()

        private fun changed() = listeners.toList().forEach { it() }

        /** Whether notification access is on for SAM Home. */
        fun allowed(context: Context): Boolean {
            val me = ComponentName(context, AlertsListener::class.java).flattenToString()
            val on = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
            return on.split(':').any { it.equals(me, ignoreCase = true) }
        }

        /** What's showing now, newest first, without the quiet ones that only keep a service running. */
        fun showing(): List<StatusBarNotification> {
            val listener = current ?: return emptyList()
            val all = try {
                listener.activeNotifications.orEmpty().toList()
            } catch (_: SecurityException) {
                emptyList()
            }
            // A group's summary repeats its children; show the children.
            val grouped = all.filter { !it.notification.isGroupSummary() }.map { it.groupKey }.toSet()
            return all
                .filter { !(it.notification.isGroupSummary() && it.groupKey in grouped) }
                .filter { it.notification.extras.getCharSequence("android.title") != null || it.notification.tickerText != null }
                .sortedByDescending { it.postTime }
        }

        private fun android.app.Notification.isGroupSummary() = flags and android.app.Notification.FLAG_GROUP_SUMMARY != 0

        fun dismiss(sbn: StatusBarNotification) = current?.cancelNotification(sbn.key)
        fun dismissAll() = current?.cancelAllNotifications()
    }
}
