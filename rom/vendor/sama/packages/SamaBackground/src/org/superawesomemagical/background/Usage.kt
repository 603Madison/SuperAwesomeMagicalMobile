// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.background

import android.app.AppOpsManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.hardware.SensorManager
import android.os.BatteryConsumer
import android.os.BatteryStats
import android.os.BatteryStatsManager
import android.os.BatteryUsageStats
import android.os.BatteryUsageStatsQuery
import android.os.Process
import android.os.ServiceManager
import android.os.UserHandle
import android.os.UserManager
import android.os.health.HealthStats
import android.os.health.SystemHealthManager
import android.os.health.UidHealthStats
import android.util.Log
import com.android.internal.app.IBatteryStats

/** Things an app shouldn't do unseen. */
enum class Private { MICROPHONE, SOUND_TRIGGER, CAMERA, LOCATION, ACTIVITY }

/** What one app, or one part of Android, did since the phone was last charged. */
class Usage(val uid: Int, val packages: List<String>) {
    /** Percent of a full battery, with the screen off. */
    var percent = 0.0
    var cpuMs = 0L
    /** Wakelock name to time. */
    var awake: Map<String, Long> = emptyMap()
    /** Sensor type to time. */
    var sensors: Map<String, Long> = emptyMap()
    var gpsMs = 0L
    var jobs = 0
    var syncs = 0
    var alarms = 0L
    var wifiScanMs = 0L
    var bluetoothScanMs = 0L
    var foregroundServiceMs = 0L
    var bytes = 0L
    /** When each was last used in the background. */
    var private: Map<Private, Long> = emptyMap()

    val awakeMs get() = awake.values.sum()
    val sensorMs get() = (sensors.values.maxOrNull() ?: 0L).coerceAtLeast(gpsMs)
    val isApp get() = UserHandle.isApp(uid)
    val matters get() = Plain.matters(percent, awakeMs, sensorMs, private.isNotEmpty())
    val isEmpty get() = percent < 0.005 && awakeMs < 1000 && sensorMs < 1000 && private.isEmpty() &&
        jobs == 0 && syncs == 0 && alarms == 0L && wifiScanMs < 1000 && bluetoothScanMs < 1000

    fun label(ctx: Context): CharSequence {
        val pm = ctx.packageManager
        if (!isApp) {
            val part = Plain.part(UserHandle.getAppId(uid))
            if (part != SystemPart.OTHER) return ctx.getString(part.title)
        }
        val user = UserHandle.getUserHandleForUid(uid)
        // Apps that share one number are counted together; the first by name stands for all.
        val first = packages.mapNotNull { name ->
            try {
                pm.getApplicationInfoAsUser(name, PackageManager.MATCH_ANY_USER, user.identifier).loadLabel(pm)
            } catch (_: PackageManager.NameNotFoundException) {
                null
            }
        }.minByOrNull { it.toString().lowercase() } ?: return when {
            isApp -> ctx.getString(R.string.removed_app)
            else -> ctx.getString(R.string.part_other)
        }
        return pm.getUserBadgedLabel(first, user)
    }

    fun icon(ctx: Context): Drawable? {
        val pm = ctx.packageManager
        val name = packages.firstOrNull().takeIf { isApp } ?: return ctx.getDrawable(R.drawable.ic_android)
        return try {
            val user = UserHandle.getUserHandleForUid(uid)
            pm.getUserBadgedIcon(pm.getApplicationInfoAsUser(name, PackageManager.MATCH_ANY_USER, user.identifier)
                .loadIcon(pm), user)
        } catch (_: PackageManager.NameNotFoundException) {
            pm.defaultActivityIcon
        }
    }
}

/** Everything the main screen shows. */
class Overview(
    val all: List<Usage>,
    val screenOffMs: Long,
    val awakeMs: Long,
    /** Percent of a full battery lost while the screen was off, or null if Android didn't measure it. */
    val lostPercent: Double?,
) {
    /** What no single app or part accounts for: the phone simply being on. */
    val restPercent get() = lostPercent?.let { it - all.sumOf(Usage::percent) }?.takeIf { it >= 0.1 }

    companion object {
        private const val TAG = "SamaBackground"
        private const val CHUNK = 40

        private val WATCHED = mapOf(
            AppOpsManager.OPSTR_RECORD_AUDIO to Private.MICROPHONE,
            AppOpsManager.OPSTR_RECORD_AUDIO_HOTWORD to Private.SOUND_TRIGGER,
            AppOpsManager.OPSTR_RECEIVE_AMBIENT_TRIGGER_AUDIO to Private.SOUND_TRIGGER,
            AppOpsManager.OPSTR_CAMERA to Private.CAMERA,
            AppOpsManager.OPSTR_FINE_LOCATION to Private.LOCATION,
            AppOpsManager.OPSTR_COARSE_LOCATION to Private.LOCATION,
            AppOpsManager.OPSTR_ACTIVITY_RECOGNITION to Private.ACTIVITY,
        )

        /** Slow (up to a few seconds): Android first asks the radios for fresh numbers. */
        fun collect(ctx: Context): Overview {
            val query = BatteryUsageStatsQuery.Builder()
                .includeScreenStateData()
                .includePowerStateData()
                .includeProcessStateData()
                .setMaxStatsAgeMs(0)
                .build()
            ctx.getSystemService(BatteryStatsManager::class.java)!!.getBatteryUsageStats(query).use { stats ->
                return collect(ctx, stats)
            }
        }

        private fun collect(ctx: Context, stats: BatteryUsageStats): Overview {
            val users = visibleUsers(ctx)
            val found = HashMap<Int, Usage>()
            fun usage(rawUid: Int): Usage? {
                val uid = if (Process.isSdkSandboxUid(rawUid)) Process.getAppUidForSdkSandboxUid(rawUid) else rawUid
                if (uid < 0 || UserHandle.getUserId(uid) !in users) return null
                return found.getOrPut(uid) {
                    Usage(uid, ctx.packageManager.getPackagesForUid(uid)?.toList().orEmpty())
                }
            }

            val capacity = stats.batteryCapacity.takeIf { it > 0 }
            val screenOff = BatteryConsumer.Dimensions(BatteryConsumer.POWER_COMPONENT_ANY,
                BatteryConsumer.PROCESS_STATE_ANY, BatteryConsumer.SCREEN_STATE_OTHER, BatteryConsumer.POWER_STATE_BATTERY)
            val screenOffCpu = BatteryConsumer.Dimensions(BatteryConsumer.POWER_COMPONENT_CPU,
                BatteryConsumer.PROCESS_STATE_ANY, BatteryConsumer.SCREEN_STATE_OTHER, BatteryConsumer.POWER_STATE_BATTERY)
            for (consumer in stats.uidBatteryConsumers) {
                val u = usage(consumer.uid) ?: continue
                if (capacity != null) u.percent += consumer.getConsumedPower(screenOff) / capacity * 100
                u.cpuMs += consumer.getUsageDurationMillis(screenOffCpu)
            }
            // Apps that used no measurable battery can still have used a sensor or the microphone.
            for (user in users) {
                ctx.packageManager.getInstalledApplicationsAsUser(0, user).forEach { usage(it.uid) }
            }

            val awakeMs = addHealth(ctx, found)
            addPrivateUse(ctx, found, stats.statsStartTimestamp)

            val battery = IBatteryStats.Stub.asInterface(ServiceManager.getService(BatteryStats.SERVICE_NAME))
            val lost = battery.screenOffDischargeMah
            return Overview(
                all = found.values.filterNot { it.isEmpty }
                    .sortedWith(compareByDescending<Usage> { it.percent }.thenByDescending { it.awakeMs }),
                screenOffMs = battery.computeBatteryScreenOffRealtimeMs(),
                awakeMs = awakeMs,
                lostPercent = if (capacity != null && lost > 0) lost / capacity * 100 else null,
            )
        }

        /** You and your work profile. Not other people on the phone, and not a locked private space. */
        private fun visibleUsers(ctx: Context): Set<Int> {
            val um = ctx.getSystemService(UserManager::class.java)!!
            return um.getProfiles(UserHandle.myUserId())
                .filter { it.id == UserHandle.myUserId() || !it.isQuietModeEnabled }
                .map { it.id }.toSet()
        }

        /** Returns how long the phone was awake with its screen off, which every answer repeats. */
        private fun addHealth(ctx: Context, found: Map<Int, Usage>): Long {
            var awakeMs = 0L
            val sensorTypes = ctx.getSystemService(SensorManager::class.java)!!
                .getSensorList(android.hardware.Sensor.TYPE_ALL)
                .associate { it.handle.toString() to it.stringType }
            val health = ctx.getSystemService(SystemHealthManager::class.java)!!
            for (uids in found.keys.toList().chunked(CHUNK)) {
                val answers = try {
                    health.takeUidSnapshots(uids.toIntArray())
                } catch (e: RuntimeException) {
                    Log.w(TAG, "no details for ${uids.size} apps", e)
                    continue
                }
                uids.zip(answers.toList()).forEach { (uid, h) ->
                    if (h != null) {
                        fill(found.getValue(uid), h, sensorTypes)
                        val key = UidHealthStats.MEASUREMENT_UPTIME_SCREEN_OFF_BATTERY_MS
                        if (h.hasMeasurement(key)) awakeMs = maxOf(awakeMs, h.getMeasurement(key))
                    }
                }
            }
            return awakeMs
        }

        private fun fill(u: Usage, h: HealthStats, sensorTypes: Map<String, String>) {
            fun number(key: Int) = if (h.hasMeasurement(key)) h.getMeasurement(key) else 0L
            fun time(key: Int) = if (h.hasTimer(key)) h.getTimerTime(key) else 0L
            fun timers(key: Int) = if (h.hasTimers(key)) h.getTimers(key) else emptyMap()

            u.awake = timers(UidHealthStats.TIMERS_WAKELOCKS_PARTIAL).mapValues { it.value.time }.filterValues { it > 0 }
            val sensors = HashMap<String, Long>()
            for ((handle, timer) in timers(UidHealthStats.TIMERS_SENSORS)) {
                if (timer.time > 0) sensors.merge(sensorTypes[handle].orEmpty(), timer.time, Long::plus)
            }
            u.sensors = sensors
            u.gpsMs = time(UidHealthStats.TIMER_GPS_SENSOR)
            u.jobs = timers(UidHealthStats.TIMERS_JOBS).values.sumOf { it.count }
            u.syncs = timers(UidHealthStats.TIMERS_SYNCS).values.sumOf { it.count }
            if (h.hasStats(UidHealthStats.STATS_PACKAGES)) {
                val key = android.os.health.PackageHealthStats.MEASUREMENTS_WAKEUP_ALARMS_COUNT
                u.alarms = h.getStats(UidHealthStats.STATS_PACKAGES).values
                    .sumOf { p -> if (p.hasMeasurements(key)) p.getMeasurements(key).values.sum() else 0L }
            }
            u.wifiScanMs = time(UidHealthStats.TIMER_WIFI_SCAN)
            u.bluetoothScanMs = time(UidHealthStats.TIMER_BLUETOOTH_SCAN)
            u.foregroundServiceMs = time(UidHealthStats.TIMER_PROCESS_STATE_FOREGROUND_SERVICE_MS)
            u.bytes = number(UidHealthStats.MEASUREMENT_MOBILE_RX_BYTES) + number(UidHealthStats.MEASUREMENT_MOBILE_TX_BYTES) +
                number(UidHealthStats.MEASUREMENT_WIFI_RX_BYTES) + number(UidHealthStats.MEASUREMENT_WIFI_TX_BYTES)
        }

        private fun addPrivateUse(ctx: Context, found: Map<Int, Usage>, since: Long) {
            val ops = ctx.getSystemService(AppOpsManager::class.java)!!
            for (p in ops.getPackagesForOps(WATCHED.keys.toTypedArray())) {
                val u = found[p.uid] ?: continue
                val used = HashMap(u.private)
                for (op in p.ops) {
                    val kind = WATCHED[op.opStr] ?: continue
                    val at = op.getLastAccessBackgroundTime(AppOpsManager.OP_FLAGS_ALL)
                    if (at > 0 && at >= since) used.merge(kind, at, ::maxOf)
                }
                u.private = used
            }
        }
    }
}
