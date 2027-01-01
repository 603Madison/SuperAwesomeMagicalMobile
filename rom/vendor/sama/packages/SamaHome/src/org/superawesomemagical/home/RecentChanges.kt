// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.home

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.text.format.DateFormat
import android.text.format.DateUtils
import org.json.JSONArray
import org.json.JSONObject

/**
 * Reading and undoing the settings history (D70) that SettingsProvider keeps: plain-language
 * names and values for each change, and putting a setting back to what it was.
 */
object RecentChanges {
    private const val APN = "apn"

    data class Change(
        val time: Long, val table: String, val name: String,
        val old: String?, val new: String?, val pkg: String?, val id: String? = null,
    ) {
        /** Every setting can go back. An APN change only if the Settings app kept the old one. */
        val canUndo get() = table != APN || id != null
    }

    /** Newest first. Empty if the history can't be read. */
    fun load(context: Context): List<Change> = try {
        val result = context.contentResolver.call(
            Settings.AUTHORITY, "SAMA_GET_SETTINGS_HISTORY", null, null)
        val array = JSONArray(result?.getString("history") ?: "[]")
        (0 until array.length()).map { array.getJSONObject(it).toChange() }
            .filterNot { automatic(it) }.reversed()
    } catch (e: Exception) {
        android.util.Log.w("SamaRecentChanges", "Couldn't read the settings history", e)
        emptyList()
    }

    /** Private DNS that follows a trusted network (D92): it switches by itself, all day long. */
    private fun automatic(change: Change) =
        change.pkg == "org.superawesomemagical.network" && change.name.startsWith("private_dns_")

    private fun JSONObject.toChange() = Change(
        getLong("time"), getString("table"), getString("name"),
        if (isNull("old")) null else getString("old"),
        if (isNull("new")) null else getString("new"),
        if (isNull("package")) null else getString("package"),
        if (isNull("id")) null else getString("id"))

    /** Puts the change back and says whether that worked, possibly a moment later. */
    fun undo(context: Context, change: Change, done: (Boolean) -> Unit) {
        if (change.table == APN) undoApn(context, change, done)
        else done(undoSetting(context, change))
    }

    /** The Settings app puts APNs back itself: only it has the old one, password included. */
    private fun undoApn(context: Context, change: Change, done: (Boolean) -> Unit) {
        val intent = Intent().setClassName(
            "com.android.settings", "com.android.settings.network.apn.SamaApnUndoReceiver")
            .addFlags(Intent.FLAG_RECEIVER_FOREGROUND).putExtra("id", change.id)
        context.sendOrderedBroadcast(intent, null, object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) = done(resultCode == 1)
        }, null, 0, null, null)
    }

    private fun undoSetting(context: Context, change: Change): Boolean = try {
        val cr = context.contentResolver
        when (change.table) {
            "global" -> Settings.Global.putString(cr, change.name, change.old)
            "secure" -> Settings.Secure.putString(cr, change.name, change.old)
            else -> Settings.System.putString(cr, change.name, change.old)
        }
    } catch (e: RuntimeException) {
        android.util.Log.w("SamaRecentChanges", "Couldn't undo ${change.name}", e)
        false
    }

    /** "Mobile data speed limit". Per-SIM settings (mobile_data2) drop their number. */
    fun title(change: Change): String {
        if (change.table == APN) return "APN: " + change.name
        val base = change.name.trimEnd { it.isDigit() }.removeSuffix("_")
        return TITLES[change.name] ?: TITLES[base] ?: change.name.replace('_', ' ')
            .replaceFirstChar { it.uppercase() }
    }

    /** "Off → 1 Mbps". */
    fun describe(context: Context, change: Change) =
        if (change.table == APN) describeApn(change.old.orEmpty(), change.new.orEmpty())
        else value(context, change, change.old) + "  →  " + value(context, change, change.new)

    /** One line per thing that changed: "Port: 80  →  8080". */
    internal fun describeApn(old: String, new: String): String {
        val before = old.lines()
        val after = new.lines()
        if (before.size != after.size) return "$old  →  $new"
        return before.zip(after).joinToString("\n") { (a, b) ->
            val label = a.substringBefore(": ", "")
            if (label.isNotEmpty() && b.startsWith("$label: ")) "$a  →  ${b.removePrefix("$label: ")}"
            else "$a  →  $b"
        }
    }

    /** "3:12 PM · by Settings", or "Yesterday 9:40 AM · by Android System". */
    fun detail(context: Context, change: Change): String {
        val time = DateFormat.getTimeFormat(context).format(java.util.Date(change.time))
        val day = when {
            DateUtils.isToday(change.time) -> ""
            DateUtils.isToday(change.time + DateUtils.DAY_IN_MILLIS) -> "Yesterday "
            else -> DateFormat.getMediumDateFormat(context).format(java.util.Date(change.time)) + " "
        }
        return day + time + " · by " + appName(context, change.pkg)
    }

    private fun appName(context: Context, pkg: String?): String {
        if (pkg == null || pkg == "android") return "Android"
        return try {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (e: Exception) {
            pkg
        }
    }

    private fun value(context: Context, change: Change, raw: String?): String {
        if (raw == null) return "Default"
        val base = change.name.trimEnd { it.isDigit() }.removeSuffix("_")
        return when (base) {
            "sama_cellular_rate_limit_bytes_per_second" -> raw.toLongOrNull()?.let { speed(it) } ?: raw
            "private_dns_mode" -> when (raw) {
                "off" -> "Off"; "opportunistic" -> "Automatic"; "hostname" -> "Your provider"; else -> raw
            }
            "zen_mode" -> when (raw) {
                "0" -> "Off"; "1" -> "Priority only"; "2" -> "Total silence"; "3" -> "Alarms only"; else -> raw
            }
            "location_mode" -> if (raw == "0") "Off" else "On"
            "wifi_on" -> if (raw == "0") "Off" else "On"
            "accessibility_display_daltonizer" -> when (raw) {
                "0" -> "Grayscale"; "11" -> "Red-green"; "12" -> "Green-red"; "13" -> "Blue-yellow"; else -> raw
            }
            "screen_off_timeout" -> raw.toLongOrNull()?.let { duration(it) } ?: raw
            "font_scale", "window_animation_scale", "transition_animation_scale",
            "animator_duration_scale" -> raw.toFloatOrNull()?.let { "${it}×" } ?: raw
            "default_input_method" -> ComponentName.unflattenFromString(raw)?.let {
                appName(context, it.packageName)
            } ?: raw
            "stay_on_while_plugged_in" -> if (raw == "0") "Off" else "On"
            "sama_carrier_name", "private_dns_specifier", "preferred_network_mode" -> raw
            "sama_color_scheme" -> ColorSchemePreviews.ALL.firstOrNull { it.id == raw }?.label ?: raw
            else -> when (raw) { "0" -> "Off"; "1" -> "On"; else -> raw }
        }
    }

    private fun speed(bytesPerSecond: Long): String {
        if (bytesPerSecond < 0) return "Off"
        val kbps = bytesPerSecond * 8 / 1000.0
        return if (kbps >= 1000) {
            val mbps = kbps / 1000
            (if (mbps % 1.0 == 0.0) mbps.toLong().toString() else "%.1f".format(mbps)) + " Mbps"
        } else {
            "${kbps.toLong()} kbps"
        }
    }

    private fun duration(ms: Long): String {
        val seconds = ms / 1000
        return when {
            seconds >= 2_000_000 -> "Never"
            seconds < 60 -> "$seconds seconds"
            seconds < 3600 -> "${seconds / 60} minute" + if (seconds / 60 == 1L) "" else "s"
            else -> "${seconds / 3600} hour" + if (seconds / 3600 == 1L) "" else "s"
        }
    }

    private val TITLES = mapOf(
        "airplane_mode_on" to "Airplane mode",
        "wifi_on" to "Wi-Fi",
        "bluetooth_on" to "Bluetooth",
        "auto_time" to "Set time automatically",
        "auto_time_zone" to "Set time zone automatically",
        "adb_enabled" to "USB debugging",
        "adb_wifi_enabled" to "Wireless debugging",
        "development_settings_enabled" to "Developer options",
        "private_dns_mode" to "Private DNS",
        "private_dns_specifier" to "Private DNS provider",
        "zen_mode" to "Do Not Disturb",
        "low_power" to "Battery Saver",
        "stay_on_while_plugged_in" to "Stay awake while charging",
        "wifi_scan_always_enabled" to "Wi-Fi scanning",
        "ble_scan_always_enabled" to "Bluetooth scanning",
        "window_animation_scale" to "Window animation speed",
        "transition_animation_scale" to "Transition animation speed",
        "animator_duration_scale" to "Animation speed",
        "preferred_network_mode" to "Preferred network type",
        "sama_cellular_rate_limit_bytes_per_second" to "Mobile data speed limit",
        "mobile_data" to "Mobile data",
        "data_roaming" to "Roaming",
        "sama_carrier_name" to "Carrier name",
        "sama_satellite_as_terrestrial" to "Bypass satellite data restrictions",
        "location_mode" to "Location",
        "lock_screen_show_notifications" to "Notifications on the lock screen",
        "lock_screen_allow_private_notifications" to "Private notifications on the lock screen",
        "accessibility_display_daltonizer_enabled" to "Color correction",
        "accessibility_display_daltonizer" to "Color correction type",
        "accessibility_display_inversion_enabled" to "Color inversion",
        "notification_badging" to "App icon badges",
        "default_input_method" to "Keyboard",
        "doze_always_on" to "Always-on display",
        "screensaver_enabled" to "Screen saver",
        "sama_lockscreen_greeting" to "Lock screen greeting",
        "sama_lockscreen_next_up" to "Next up on the lock screen",
        "sama_secure_paste" to "Wait until I press Paste",
        "screen_off_timeout" to "Screen timeout",
        "font_scale" to "Text size",
        "accelerometer_rotation" to "Auto-rotate",
        "haptic_feedback_enabled" to "Touch vibration",
        "sound_effects_enabled" to "Touch sounds",
        "screen_brightness_mode" to "Adaptive brightness",
        "dtmf_tone" to "Dial pad tones",
        "lockscreen_sounds_enabled" to "Screen lock sound",
        "vibrate_when_ringing" to "Vibrate for calls",
        "sama_color_scheme" to "Color scheme",
    )
}
