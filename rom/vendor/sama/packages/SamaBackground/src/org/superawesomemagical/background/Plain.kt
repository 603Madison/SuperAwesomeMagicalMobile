// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

// Turns Android's internal names into things a person can recognize. No Android classes in here,
// so it can be tested on the build machine.
package org.superawesomemagical.background

/** Why something kept the phone awake. */
enum class Reason {
    ALARM, JOB, SYNC, PUSH, SOUND, LOCATION, BLUETOOTH, WIFI, CALLS, NOTIFICATION, UPDATE, DOWNLOAD, SCREEN, OTHER,
}

/** What a sensor is for. */
enum class SensorKind {
    STEPS, MOTION, TURNING, COMPASS, LIGHT, NEAR, PRESSURE, WAKE_GESTURE, HEART, TEMPERATURE, HINGE, OTHER,
}

/** Parts of Android that run under their own user number instead of being an app. */
enum class SystemPart {
    CORE, SYSTEM, PHONE, BLUETOOTH, WIFI, NETWORK, SOUND, MEDIA, CAMERA, GPS, NFC, SECURITY, SCREEN, LOGS, COMPUTER, OTHER,
}

object Plain {
    /** [tag] is a wakelock's name. App makers choose these freely, so this is a best guess. */
    fun reason(tag: String): Reason {
        val t = tag.lowercase()
        fun has(vararg words: String) = words.any { it in t }
        return when {
            t.startsWith("*alarm*") || t.startsWith("*walarm*") -> Reason.ALARM
            t.startsWith("*job*") || t.startsWith("*job.") || has("jobscheduler", "workmanager") -> Reason.JOB
            t.startsWith("*sync*") || has("syncmanager", "syncloop") -> Reason.SYNC
            t.startsWith("audio") || has("mediaplayer", "exoplayer", "playback", "audiotrack") -> Reason.SOUND
            has("gcm", "fcm", "firebase", "heartbeat", "mtalk", "unifiedpush", "ntfy", "pushservice") -> Reason.PUSH
            has("nlpwakelock", "nlpcollector", "locationmanager", "gnss", "gpslocation", "geofence") -> Reason.LOCATION
            has("bluetooth", "bt_", "btif", "bta_") -> Reason.BLUETOOTH
            has("wifi", "wlan") -> Reason.WIFI
            has("telephony", "telecom", "rilj", "ril_", "smsdispatcher", "inboundsms") ||
                t.startsWith("ims") -> Reason.CALLS
            has("notification") -> Reason.NOTIFICATION
            has("download") -> Reason.DOWNLOAD
            has("update_engine", "updater", "packageinstaller", "dexopt") -> Reason.UPDATE
            has("doze", "windowmanager", "display", "screen") -> Reason.SCREEN
            else -> Reason.OTHER
        }
    }

    /** [type] is a sensor type such as "android.sensor.step_counter". Makers add their own. */
    fun sensor(type: String): SensorKind {
        val t = type.lowercase().substringAfterLast(".sensor.")
        fun has(vararg words: String) = words.any { it in t }
        return when {
            has("step") -> SensorKind.STEPS
            has("wake_gesture", "glance", "pick_up", "pickup", "wrist_tilt", "double_tap", "double_touch",
                "single_tap", "lift") -> SensorKind.WAKE_GESTURE
            has("heart") -> SensorKind.HEART
            has("hinge") -> SensorKind.HINGE
            has("proximity", "offbody") -> SensorKind.NEAR
            has("temperature", "humidity", "moisture") -> SensorKind.TEMPERATURE
            has("pressure", "barometer") -> SensorKind.PRESSURE
            has("magnetic_field", "heading", "geomagnetic") || t == "orientation" -> SensorKind.COMPASS
            has("gyroscope", "rotation_vector", "head_tracker", "device_orientation") -> SensorKind.TURNING
            has("light", "brightness", "color") -> SensorKind.LIGHT
            has("accelerometer", "acceleration", "gravity", "motion", "tilt", "stationary") -> SensorKind.MOTION
            else -> SensorKind.OTHER
        }
    }

    /** [appId] is a number from Android's fixed list (android_filesystem_config.h), below 10000. */
    fun part(appId: Int): SystemPart = when (appId) {
        0 -> SystemPart.CORE
        1000 -> SystemPart.SYSTEM
        1001 -> SystemPart.PHONE
        1002 -> SystemPart.BLUETOOTH
        1003 -> SystemPart.SCREEN
        1010 -> SystemPart.WIFI
        1014, 1016, 1020, 1029, 1051, 1052, 1073 -> SystemPart.NETWORK
        1005, 1041 -> SystemPart.SOUND
        1013, 1019, 1031, 1040, 1046 -> SystemPart.MEDIA
        1006, 1047 -> SystemPart.CAMERA
        1021 -> SystemPart.GPS
        1027, 1068 -> SystemPart.NFC
        1017, 1076 -> SystemPart.SECURITY
        1007, 1036, 1066, 1067 -> SystemPart.LOGS
        2000 -> SystemPart.COMPUTER
        else -> SystemPart.OTHER
    }

    /** Adds up times by what they were for, longest first. */
    fun <K> grouped(times: Map<String, Long>, kind: (String) -> K): List<Pair<K, Long>> =
        times.entries.groupBy({ kind(it.key) }, { it.value })
            .map { (k, v) -> k to v.sum() }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }

    /**
     * Worth showing without being asked: a tenth of a percent of the battery, a minute of keeping
     * the phone awake or using a sensor, or using the microphone, camera or location at all.
     */
    fun matters(percent: Double, awakeMs: Long, sensorMs: Long, privateUse: Boolean) =
        percent >= 0.1 || awakeMs >= 60_000 || sensorMs >= 60_000 || privateUse
}
