// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.ai

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.Settings
import android.provider.Telephony
import android.text.format.DateFormat
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Does what the AI asked for, once that's allowed. Texts for the AI are in English. */
object Phone {
    /** [shown] is for the person, [outcome] for the AI. */
    class Result(val shown: String, val outcome: Outcome)

    /** [question] says exactly what [run] will do. */
    class Plan(val question: String, val run: () -> Result)

    /** Throws [BadWish] if this phone can't do it. Changes nothing yet. */
    fun plan(on: Activity, wanted: Wanted): Plan = when (wanted) {
        is Wanted.Light -> Plan(on.getString(if (wanted.on) R.string.light_on_ask else R.string.light_off_ask)) {
            light(on, wanted.on)
        }
        is Wanted.Timer -> {
            val time = duration(wanted.seconds)
            Plan(named(on, on.getString(R.string.timer_ask, time), wanted.label)) {
                start(on, on.getString(R.string.timer_done, time), "The clock app was asked to start the timer.",
                    Intent(AlarmClock.ACTION_SET_TIMER)
                        .putExtra(AlarmClock.EXTRA_LENGTH, wanted.seconds)
                        .putExtra(AlarmClock.EXTRA_SKIP_UI, true).named(wanted.label))
            }
        }
        is Wanted.Alarm -> {
            val at = LocalTime.of(wanted.hour, wanted.minute).format(DateTimeFormatter.ofPattern(
                DateFormat.getBestDateTimePattern(Locale.getDefault(), if (DateFormat.is24HourFormat(on)) "Hm" else "hma")))
            Plan(named(on, on.getString(R.string.alarm_ask, at), wanted.label)) {
                start(on, on.getString(R.string.alarm_done, at), "The clock app was asked to set the alarm.",
                    Intent(AlarmClock.ACTION_SET_ALARM)
                        .putExtra(AlarmClock.EXTRA_HOUR, wanted.hour)
                        .putExtra(AlarmClock.EXTRA_MINUTES, wanted.minute)
                        .putExtra(AlarmClock.EXTRA_SKIP_UI, true).named(wanted.label))
            }
        }
        is Wanted.OpenApp -> openApp(on, wanted.name)
        is Wanted.OpenSettings -> Plan(on.getString(R.string.settings_ask, on.getString(pageName(wanted.page)))) {
            start(on, on.getString(R.string.opened, on.getString(pageName(wanted.page))), "The page is open.",
                Intent(pageAction(wanted.page)).setPackage("com.android.settings"))
        }
        is Wanted.Message -> Plan(if (wanted.to.isEmpty()) on.getString(R.string.message_ask, wanted.text)
            else on.getString(R.string.message_to_ask, wanted.to, wanted.text)) {
            start(on, on.getString(R.string.message_done),
                "The message is written, but not sent. The person decides whether to send it.",
                // Without a number, sharing the text makes the app ask who it's for.
                (if (wanted.to.isEmpty()) Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, wanted.text)
                else Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", wanted.to, null))
                    .putExtra("sms_body", wanted.text))
                    .setPackage(Telephony.Sms.getDefaultSmsPackage(on)))
        }
        is Wanted.Volume -> Plan(on.getString(R.string.volume_ask, wanted.percent)) {
            val audio = on.getSystemService(AudioManager::class.java)
            val most = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(wanted.percent * most / 100f), 0)
            // Android may stop earlier, to protect people's ears.
            val now = Math.round(audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f / most)
            Result(on.getString(R.string.volume_done, now), Outcome("The volume is now $now%.", false))
        }
        Wanted.Status -> Plan(on.getString(R.string.status_ask)) {
            Result(on.getString(R.string.status_done), Outcome(status(on), false))
        }
    }

    private fun light(on: Activity, wanted: Boolean): Result {
        val cameras = on.getSystemService(CameraManager::class.java)
        return try {
            val id = cameras.cameraIdList.firstOrNull {
                cameras.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return Result(on.getString(R.string.light_none), Outcome("This phone has no flashlight.", true))
            cameras.setTorchMode(id, wanted)
            Result(on.getString(if (wanted) R.string.light_on_done else R.string.light_off_done),
                Outcome(if (wanted) "The flashlight is on." else "The flashlight is off.", false))
        } catch (_: CameraAccessException) {
            Result(on.getString(R.string.light_busy), Outcome("The camera is being used, so the light can't change.", true))
        }
    }

    private fun openApp(on: Activity, name: String): Plan {
        val pm = on.packageManager
        val apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo to it.loadLabel(pm).toString() }
        val (app, label) = Action.findApp(apps.map { it.second }, name)?.let(apps::get)
            ?: throw BadWish("There's no app with that name, or more than one. Ask for its exact name.")
        return Plan(on.getString(R.string.app_ask, label)) {
            start(on, on.getString(R.string.opened, label), "The app is open.",
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                    .setClassName(app.packageName, app.name).addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED))
        }
    }

    private fun start(on: Activity, shown: String, told: String, intent: Intent): Result = try {
        on.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        Result(shown, Outcome(told, false))
    } catch (_: ActivityNotFoundException) {
        nothing(on)
    } catch (_: SecurityException) {
        nothing(on) // The app is there, but doesn't let others in.
    }

    private fun nothing(on: Activity) =
        Result(on.getString(R.string.act_no_app), Outcome("There's no app on this phone that can do this.", true))

    private fun Intent.named(label: String) = apply {
        if (label.isNotEmpty()) putExtra(AlarmClock.EXTRA_MESSAGE, label)
    }

    private fun named(on: Activity, question: String, label: String) =
        if (label.isEmpty()) question else question + "\n\n" + on.getString(R.string.named, label)

    private fun duration(seconds: Int): String {
        val parts = listOf(seconds / 3600 to MeasureUnit.HOUR, seconds / 60 % 60 to MeasureUnit.MINUTE,
            seconds % 60 to MeasureUnit.SECOND).filter { it.first > 0 }.map { Measure(it.first, it.second) }
        return MeasureFormat.getInstance(Locale.getDefault(), MeasureFormat.FormatWidth.WIDE)
            .formatMeasures(*parts.toTypedArray())
    }

    private fun status(on: Activity): String {
        val battery = on.getSystemService(BatteryManager::class.java)
        val now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy, HH:mm", Locale.ENGLISH))
        return "Now: $now. Battery: ${battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)}%, " +
            (if (battery.isCharging) "charging" else "not charging") + ". Ringer: " +
            when (on.getSystemService(AudioManager::class.java).ringerMode) {
                AudioManager.RINGER_MODE_SILENT -> "silent."
                AudioManager.RINGER_MODE_VIBRATE -> "vibrate only."
                else -> "on."
            }
    }

    private fun pageAction(page: String): String = when (page) {
        "wifi" -> Settings.ACTION_WIFI_SETTINGS
        "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
        "mobile_network" -> Settings.ACTION_NETWORK_OPERATOR_SETTINGS
        "display" -> Settings.ACTION_DISPLAY_SETTINGS
        "sound" -> Settings.ACTION_SOUND_SETTINGS
        "do_not_disturb" -> Settings.ACTION_ZEN_MODE_SETTINGS
        "battery" -> Intent.ACTION_POWER_USAGE_SUMMARY
        "apps" -> Settings.ACTION_APPLICATION_SETTINGS
        "notifications" -> Settings.ACTION_NOTIFICATION_SETTINGS
        "location" -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
        "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
        "date_and_time" -> Settings.ACTION_DATE_SETTINGS
        "storage" -> Settings.ACTION_INTERNAL_STORAGE_SETTINGS
        else -> Settings.ACTION_SETTINGS
    }

    private fun pageName(page: String): Int = when (page) {
        "wifi" -> R.string.page_wifi
        "bluetooth" -> R.string.page_bluetooth
        "mobile_network" -> R.string.page_mobile
        "display" -> R.string.page_display
        "sound" -> R.string.page_sound
        "do_not_disturb" -> R.string.page_dnd
        "battery" -> R.string.page_battery
        "apps" -> R.string.page_apps
        "notifications" -> R.string.page_notifications
        "location" -> R.string.page_location
        "accessibility" -> R.string.page_accessibility
        "date_and_time" -> R.string.page_date
        "storage" -> R.string.page_storage
        else -> R.string.page_main
    }
}
