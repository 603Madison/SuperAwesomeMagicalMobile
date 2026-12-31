// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// What a shortcut key can open: a built-in action ("s:...") or any app ("a:<component>").
// Built-ins use Android's standard intents, so they open whatever app is the phone's default
// for that job (its own Phone and Contacts on a TCL flip, SAM Messages once it's the SMS app).
package org.superawesomemagical.flip.home

import org.superawesomemagical.flip.ui.*
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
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
    const val REMINDERS = "s:reminders"

    /** Built-ins in the order the picker lists them. */
    val BUILT_IN = listOf(MESSAGES, PHONE, CONTACTS, CAMERA, NOTIFICATIONS, MENU, REMINDERS, CALENDAR, MUSIC, BROWSER, SETTINGS)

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
        REMINDERS -> "Reminders"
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
    fun open(context: Context, apps: Apps, target: String): Boolean {
        if (target == NONE) return false
        if (target == NOTIFICATIONS) return openNotifications(context)
        if (target == MENU) {
            // Always the app list itself, not a screen left open on top of it (Reminders, Settings).
            return start(context, Intent(context, MenuActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK))
        }
        if (target == REMINDERS) return start(context, Intent(context, RemindersActivity::class.java))
        if (target.startsWith("a:")) {
            val app = apps.byKey(target.removePrefix("a:"))
            if (app == null) { toast(context, "That app isn't installed any more"); return false }
            apps.launch(app); return true
        }
        val intent = when (target) {
            MESSAGES -> messagesIntent(context)
            PHONE -> Intent(Intent.ACTION_DIAL)
            CONTACTS -> Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CONTACTS)
            CAMERA -> Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
            CALENDAR -> Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)
            MUSIC -> Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC)
            BROWSER -> Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER)
            SETTINGS -> Intent(android.provider.Settings.ACTION_SETTINGS)
            else -> null
        } ?: return false
        return start(context, Limits(context).gate(intent, null) ?: intent)
    }

    // What typing a number on the home screen opens.
    const val TYPE_AUTO = ""          // the main number if it's set up, else this phone
    const val TYPE_MAIN = "main"
    const val TYPE_PHONE = "phone"
    const val TYPE_ASK = "ask"

    /** "Main number" in SAM Messages (D108): only there while calls are shared between your phones. */
    private val MAIN_NUMBER = ComponentName("org.superawesomemagical.messages", "org.fossify.messages.bridge.BridgeDialActivity")

    /** From this version on, an emergency number typed there goes to the phone's own dialer at once. */
    private const val SAFE_VERSION = 41L

    fun canUseMain(context: Context): Boolean = try {
        // Not found while it's switched off.
        context.packageManager.getActivityInfo(MAIN_NUMBER, 0)
        context.packageManager.getPackageInfo(MAIN_NUMBER.packageName, 0).longVersionCode >= SAFE_VERSION
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    /** Which dialer typed [digits] go to; TYPE_ASK if you want to be asked. Codes like *#06# are for this phone. */
    fun dialer(context: Context, prefs: Prefs, digits: String): String = when {
        digits.any { it == '*' || it == '#' } || !canUseMain(context) -> TYPE_PHONE
        prefs.typing == TYPE_AUTO -> TYPE_MAIN
        else -> prefs.typing
    }

    /** Opens a dialer with what you typed so far, so pressing a number on home starts a call. */
    fun dial(context: Context, digits: String, main: Boolean) = start(context,
        if (main) Intent().setComponent(MAIN_NUMBER).putExtra("number", digits)
        else Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(digits))))

    private fun messagesIntent(context: Context): Intent {
        val pkg = Telephony.Sms.getDefaultSmsPackage(context)
        pkg?.let { context.packageManager.getLaunchIntentForPackage(it) }?.let { return it }
        return Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING)
    }

    private fun start(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) {
        toast(context, "No app on this phone can do that yet"); false
    } catch (e: SecurityException) {
        toast(context, "This phone won't let SAM Home open that"); false
    }

    /** The notification shade. Not a public API on Android 11, so it's tried carefully. */
    /** Our own list, which works with keys. Android's shade only if that can't open. */
    private fun openNotifications(context: Context): Boolean =
        start(context, Intent(context, NotificationsActivity::class.java)) || openShade(context)

    private fun openShade(context: Context): Boolean = try {
        @Suppress("WrongConstant")
        val sbm = context.getSystemService("statusbar")
        sbm!!.javaClass.getMethod("expandNotificationsPanel").invoke(sbm)
        true
    } catch (e: Exception) {
        toast(context, "This phone won't let SAM Home open notifications"); false
    }

    fun toast(context: Context, msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

}
