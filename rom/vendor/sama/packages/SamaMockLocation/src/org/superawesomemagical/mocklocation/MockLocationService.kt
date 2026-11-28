/*
 * Copyright (C) 2026 SuperAwesomeMagicalMobile
 * SPDX-License-Identifier: Apache-2.0
 */

package org.superawesomemagical.mocklocation

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationManager
import android.location.provider.ProviderProperties
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.Log

/**
 * Feeds the chosen position to Android's GPS, network and fused location providers once a second
 * (a mock location that stops updating goes stale and apps drop it), until stopped. Runs as a
 * foreground service with a notification, so it's always visible that the location is fake.
 */
class MockLocationService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var lm: LocationManager
    private var target: LatLon? = null
    private var accuracy = 5f
    private val added = mutableListOf<String>()

    private val tick = object : Runnable {
        override fun run() {
            push()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        lm = getSystemService(LocationManager::class.java)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        val lat = intent?.getDoubleExtra(EXTRA_LAT, Double.NaN) ?: Double.NaN
        val lon = intent?.getDoubleExtra(EXTRA_LON, Double.NaN) ?: Double.NaN
        if (lat.isNaN() || lon.isNaN()) {
            stopSelf()
            return START_NOT_STICKY
        }
        target = LatLon(lat, lon)
        accuracy = intent?.getFloatExtra(EXTRA_ACCURACY, 5f) ?: 5f
        startForeground(NOTIFICATION_ID, notification(target!!), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        if (!addProviders()) {
            running = false
            stopSelf()
            return START_NOT_STICKY
        }
        running = true
        current = target
        handler.removeCallbacks(tick)
        handler.post(tick)
        return START_STICKY
    }

    /** False if Android refused: this app isn't the selected mock location app. */
    private fun addProviders(): Boolean {
        val props = ProviderProperties.Builder()
            .setHasAltitudeSupport(true)
            .setHasSpeedSupport(true)
            .setHasBearingSupport(true)
            .setPowerUsage(ProviderProperties.POWER_USAGE_LOW)
            .setAccuracy(ProviderProperties.ACCURACY_FINE)
            .build()
        for (name in PROVIDERS) {
            if (name in added) continue
            try {
                lm.addTestProvider(name, props)
                lm.setTestProviderEnabled(name, true)
                added += name
            } catch (e: SecurityException) {
                Log.w(TAG, "not the selected mock location app", e)
                removeProviders()
                return false
            } catch (e: IllegalArgumentException) {
                // A provider this phone doesn't have (e.g. no fused provider): skip it.
                Log.i(TAG, "skipping provider $name: ${e.message}")
            }
        }
        return added.isNotEmpty()
    }

    private fun push() {
        val t = target ?: return
        for (name in added) {
            val loc = Location(name).apply {
                latitude = t.lat
                longitude = t.lon
                this.accuracy = this@MockLocationService.accuracy
                altitude = 0.0
                speed = 0f
                bearing = 0f
                time = System.currentTimeMillis()
                elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
            }
            try {
                lm.setTestProviderLocation(name, loc)
            } catch (e: Exception) {
                Log.w(TAG, "setTestProviderLocation($name)", e)
            }
        }
    }

    private fun removeProviders() {
        for (name in added) {
            runCatching { lm.setTestProviderEnabled(name, false) }
            runCatching { lm.removeTestProvider(name) }
        }
        added.clear()
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        removeProviders()
        running = false
        current = null
        super.onDestroy()
    }

    private fun notification(t: LatLon): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.channel_name),
            NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1,
            Intent(this, MockLocationService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_mock_location)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(t.toString())
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, getString(R.string.stop), stop).build())
            .build()
    }

    companion object {
        private const val TAG = "SamaMockLocation"
        private const val CHANNEL = "mock_location"
        private const val NOTIFICATION_ID = 1
        const val ACTION_STOP = "org.superawesomemagical.mocklocation.STOP"
        const val EXTRA_LAT = "lat"
        const val EXTRA_LON = "lon"
        const val EXTRA_ACCURACY = "accuracy"
        val PROVIDERS = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER,
            LocationManager.FUSED_PROVIDER)

        /** Whether a mock location is being fed right now, and where (for the screen). */
        @Volatile var running = false
            private set
        @Volatile var current: LatLon? = null
            private set

        fun start(context: Context, where: LatLon, accuracy: Float) {
            context.startForegroundService(Intent(context, MockLocationService::class.java)
                .putExtra(EXTRA_LAT, where.lat).putExtra(EXTRA_LON, where.lon)
                .putExtra(EXTRA_ACCURACY, accuracy))
        }

        fun stop(context: Context) {
            context.startService(Intent(context, MockLocationService::class.java).setAction(ACTION_STOP))
        }
    }
}
