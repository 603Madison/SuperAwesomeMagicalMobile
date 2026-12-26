// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.background

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlainTest {
    private fun reason(want: Reason, vararg tags: String) = tags.forEach { assertEquals(it, want, Plain.reason(it)) }
    private fun sensor(want: SensorKind, vararg types: String) = types.forEach { assertEquals(it, want, Plain.sensor(it)) }

    @Test fun androidsOwnTags() {
        reason(Reason.ALARM, "*alarm*", "*walarm*:com.example.TICK")
        reason(Reason.JOB, "*job*/com.example/.SyncService", "*job*/@androidx.work.systemjobscheduler@com.example/androidx.work.impl.background.systemjob.SystemJobService")
        reason(Reason.SYNC, "*sync*/com.android.calendar/com.example/account")
        reason(Reason.SOUND, "AudioMix", "AudioIn", "AudioOffload", "ExoPlayer:WakeLockManager")
        reason(Reason.CALLS, "RILJ", "GsmInboundSmsHandler", "SMSDispatcher", "ImsService")
    }

    @Test fun appTags() {
        reason(Reason.PUSH, "GCM_READ", "wake:com.google.firebase.iid", "ntfy:lock")
        reason(Reason.LOCATION, "NlpWakeLock", "GnssLocationProvider")
        reason(Reason.OTHER, "MyApp::Work", "", "claims-checker")
    }

    @Test fun sensors() {
        sensor(SensorKind.STEPS, "android.sensor.step_counter", "android.sensor.step_detector")
        sensor(SensorKind.MOTION, "android.sensor.accelerometer", "android.sensor.significant_motion", "android.sensor.tilt_detector")
        sensor(SensorKind.WAKE_GESTURE, "android.sensor.pick_up_gesture", "com.google.sensor.double_tap", "android.sensor.wrist_tilt_gesture")
        sensor(SensorKind.TURNING, "android.sensor.gyroscope", "android.sensor.game_rotation_vector", "android.sensor.device_orientation")
        sensor(SensorKind.COMPASS, "android.sensor.magnetic_field", "android.sensor.geomagnetic_rotation_vector", "android.sensor.orientation")
        sensor(SensorKind.TEMPERATURE, "android.sensor.ambient_temperature")
        sensor(SensorKind.LIGHT, "android.sensor.light")
        sensor(SensorKind.OTHER, "com.example.sensor.mystery", "")
    }

    @Test fun groupsAddUpAndSort() = assertEquals(
        listOf(Reason.JOB to 50L, Reason.ALARM to 10L),
        Plain.grouped(mapOf("*job*/a" to 20L, "*alarm*" to 10L, "*job*/b" to 30L, "GCM" to 0L), Plain::reason))

    @Test fun whatMatters() {
        assertFalse(Plain.matters(0.05, 59_000, 0, false))
        assertTrue(Plain.matters(0.1, 0, 0, false))
        assertTrue(Plain.matters(0.0, 60_000, 0, false))
        assertTrue(Plain.matters(0.0, 0, 60_000, false))
        assertTrue(Plain.matters(0.0, 0, 0, true))
    }
}
