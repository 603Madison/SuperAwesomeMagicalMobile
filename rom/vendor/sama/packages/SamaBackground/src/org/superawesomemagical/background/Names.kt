// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.background

import android.content.Context
import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import java.text.NumberFormat

val SystemPart.title get() = when (this) {
    SystemPart.CORE -> R.string.part_core
    SystemPart.SYSTEM -> R.string.part_system
    SystemPart.PHONE -> R.string.part_phone
    SystemPart.BLUETOOTH -> R.string.part_bluetooth
    SystemPart.WIFI -> R.string.part_wifi
    SystemPart.NETWORK -> R.string.part_network
    SystemPart.SOUND -> R.string.part_sound
    SystemPart.MEDIA -> R.string.part_media
    SystemPart.CAMERA -> R.string.part_camera
    SystemPart.GPS -> R.string.part_gps
    SystemPart.NFC -> R.string.part_nfc
    SystemPart.SECURITY -> R.string.part_security
    SystemPart.SCREEN -> R.string.part_screen
    SystemPart.LOGS -> R.string.part_logs
    SystemPart.COMPUTER -> R.string.part_computer
    SystemPart.OTHER -> R.string.part_other
}

val Reason.title get() = when (this) {
    Reason.ALARM -> R.string.reason_alarm
    Reason.JOB -> R.string.reason_job
    Reason.SYNC -> R.string.reason_sync
    Reason.PUSH -> R.string.reason_push
    Reason.SOUND -> R.string.reason_sound
    Reason.LOCATION -> R.string.reason_location
    Reason.BLUETOOTH -> R.string.reason_bluetooth
    Reason.WIFI -> R.string.reason_wifi
    Reason.CALLS -> R.string.reason_calls
    Reason.NOTIFICATION -> R.string.reason_notification
    Reason.UPDATE -> R.string.reason_update
    Reason.DOWNLOAD -> R.string.reason_download
    Reason.SCREEN -> R.string.reason_screen
    Reason.OTHER -> R.string.reason_other
}

val SensorKind.title get() = when (this) {
    SensorKind.STEPS -> R.string.sensor_steps
    SensorKind.MOTION -> R.string.sensor_motion
    SensorKind.TURNING -> R.string.sensor_turning
    SensorKind.COMPASS -> R.string.sensor_compass
    SensorKind.LIGHT -> R.string.sensor_light
    SensorKind.NEAR -> R.string.sensor_near
    SensorKind.PRESSURE -> R.string.sensor_pressure
    SensorKind.WAKE_GESTURE -> R.string.sensor_wake_gesture
    SensorKind.HEART -> R.string.sensor_heart
    SensorKind.TEMPERATURE -> R.string.sensor_temperature
    SensorKind.HINGE -> R.string.sensor_hinge
    SensorKind.OTHER -> R.string.sensor_other
}

val Private.title get() = when (this) {
    Private.MICROPHONE -> R.string.private_microphone
    Private.SOUND_TRIGGER -> R.string.private_sound_trigger
    Private.CAMERA -> R.string.private_camera
    Private.LOCATION -> R.string.private_location
    Private.ACTIVITY -> R.string.private_activity
}

/** "3 hr 5 min", or "less than a minute". */
fun time(ctx: Context, ms: Long): String {
    val minutes = ms / 60_000
    if (minutes == 0L) return ctx.getString(R.string.under_a_minute)
    val parts = buildList {
        if (minutes >= 60) add(Measure(minutes / 60, MeasureUnit.HOUR))
        if (minutes % 60 > 0) add(Measure(minutes % 60, MeasureUnit.MINUTE))
    }
    return MeasureFormat.getInstance(ctx.resources.configuration.locales[0], MeasureFormat.FormatWidth.SHORT)
        .formatMeasures(*parts.toTypedArray())
}

/** "1.2%", or "less than 0.1%". */
fun percent(ctx: Context, value: Double): String {
    val format = NumberFormat.getPercentInstance(ctx.resources.configuration.locales[0])
        .apply { maximumFractionDigits = 1 }
    return if (value < 0.1) ctx.getString(R.string.less_than, format.format(0.001)) else format.format(value / 100)
}
