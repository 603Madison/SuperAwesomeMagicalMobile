// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// What a shortcut key can open: a built-in action ("s:...") or any app ("a:<component>").
// Built-ins use Android's standard intents, so they open whatever app is the phone's default
// for that job (its own Phone and Contacts on a TCL flip, SAM Messages once it's the SMS app).
package org.superawesomemagical.flip.home

import org.superawesomemagical.flip.ui.*
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.provider.Telephony
import android.widget.Toast

object Targets {
    const val NONE = ""
    const val MESSAGES = "s:messages"
    const val PHONE = "s:phone"
    const val CONTACTS = "s:contacts"
    const val CAMERA = "s:camera"
    const val NOTIFICATIONS = "s:notifications"
    const val MENU = "s:menu"
    const val CALENDAR = "s:calendar"
    const val MUSIC = "s:music"
    const val BROWSER = "s:browser"
    const val SETTINGS = "s:settings"

    /** Built-ins in the order the picker lists them. */
    val BUILT_IN = listOf(MESSAGES, PHONE, CONTACTS, CAMERA, NOTIFICATIONS, MENU, CALENDAR, MUSIC, BROWSER, SETTINGS)

    fun label(apps: Apps, target: String): String = when (target) {
        NONE -> "Nothing"
        MESSAGES -> "Messages"
        PHONE -> "Phone"
        CONTACTS -> "Contacts"
        CAMERA -> "Camera"
        NOTIFICATIONS -> "Notifications"
        MENU -> "App list"
        CALENDAR -> "Calendar"
        MUSIC -> "Music"
        BROWSER -> "Browser"
        SETTINGS -> "Phone settings"
        else -> if (target.startsWith("a:")) apps.byKey(target.removePrefix("a:"))?.label ?: "(app removed)" else "Nothing"
    }

    /** Short soft-key label (the bar is about 80dp per key). */
    fun shortLabel(apps: Apps, target: String): String = when (target) {
        NONE -> ""
        MENU -> "Apps"
        NOTIFICATIONS -> "Alerts"
        else -> label(apps, target).let { if (it.length > 10) it.take(9) + "…" else it }
    }

    /** Opens a target. Returns false (and says why) if nothing could open it. */
    fun open(activity: Activity, apps: Apps, target: String): Boolean {
        if (target == NONE) return false
        if (target == NOTIFICATIONS) return openNotifications(activity)
        if (target == MENU) { activity.startActivity(Intent(activity, MenuActivity::class.java)); return true }
        if (target.startsWith("a:")) {
            val app = apps.byKey(target.removePrefix("a:"))
            if (app == null) { toast(activity, "That app isn't installed any more"); return false }
            apps.launch(app); return true
        }
        val intent = when (target) {
            MESSAGES -> messagesIntent(activity)
            PHONE -> Intent(Intent.ACTION_DIAL)
            CONTACTS -> Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CONTACTS)
            CAMERA -> Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
            CALENDAR -> Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)
            MUSIC -> Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC)
            BROWSER -> Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER)
            SETTINGS -> Intent(android.provider.Settings.ACTION_SETTINGS)
            else -> null
        } ?: return false
        return start(activity, intent)
    }

    /** Opens the dialer with a first digit typed, so pressing a number on home starts a call. */
    fun dial(activity: Activity, digits: String) =
        start(activity, Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(digits))))

    private fun messagesIntent(activity: Activity): Intent {
        val pkg = Telephony.Sms.getDefaultSmsPackage(activity)
        pkg?.let { activity.packageManager.getLaunchIntentForPackage(it) }?.let { return it }
        return Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING)
    }

    private fun start(activity: Activity, intent: Intent): Boolean = try {
        activity.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) {
        toast(activity, "No app on this phone can do that yet"); false
    } catch (e: SecurityException) {
        toast(activity, "This phone won't let SAM Home open that"); false
    }

    /** The notification shade. Not a public API on Android 11, so it's tried carefully. */
    private fun openNotifications(activity: Activity): Boolean = try {
        @Suppress("WrongConstant")
        val sbm = activity.getSystemService("statusbar")
        sbm!!.javaClass.getMethod("expandNotificationsPanel").invoke(sbm)
        true
    } catch (e: Exception) {
        toast(activity, "This phone won't let SAM Home open notifications"); false
    }

    fun toast(activity: Activity, msg: String) = Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()

}
