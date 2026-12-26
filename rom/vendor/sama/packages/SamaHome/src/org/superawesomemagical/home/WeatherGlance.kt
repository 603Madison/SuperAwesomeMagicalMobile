// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.home

import android.content.Context
import android.net.Uri
import android.util.Log
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * The weather on the lock screen when nothing is next (D102): "54°. Rain from 3 PM." SAM Weather
 * writes the text from its last forecast. It never says which place it's for.
 */
object WeatherGlance {
    private const val TAG = "WeatherGlance"
    /** SystemUI reads the same setting. */
    const val SETTING = "sama_lockscreen_weather"
    const val PACKAGE = "app.northvane.weather"
    private val URI: Uri = Uri.parse("content://app.northvane.weather.glance/now")
    private const val WAIT_SECONDS = 5L
    private const val LONGEST_TEXT = 120

    private val worker = Executors.newSingleThreadExecutor { Thread(it, "weather-glance") }

    /** The text, and the time after which it's too old to show. */
    class Glance(val text: String, val validUntil: Long)

    /** Null: SAM Weather isn't there, has no place or forecast yet, or takes too long. */
    fun read(context: Context): Glance? {
        // On its own thread, so a stuck weather app can't hold up the calendar and reminders.
        val job = worker.submit<Glance?> { ask(context) }
        return try {
            job.get(WAIT_SECONDS, TimeUnit.SECONDS)
        } catch (e: Exception) {
            job.cancel(true)
            Log.w(TAG, "No weather", e)
            null
        }
    }

    private fun ask(context: Context): Glance? {
        // Unstable: if SAM Weather crashes, this app must not go with it.
        val client = context.contentResolver.acquireUnstableContentProviderClient(URI)
            ?: return null
        return client.use {
            it.query(URI, null, null, null, null)?.use { c ->
                if (!c.moveToFirst()) return@use null
                val text = c.getString(c.getColumnIndexOrThrow("text")).orEmpty().trim()
                val until = c.getLong(c.getColumnIndexOrThrow("valid_until"))
                if (text.isEmpty()) null else Glance(text.take(LONGEST_TEXT), until)
            }
        }
    }
}
