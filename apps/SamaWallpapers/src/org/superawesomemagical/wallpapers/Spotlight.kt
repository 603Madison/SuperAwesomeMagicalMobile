/*
 * Copyright (C) 2026 SuperAwesomeMagicalMobile
 * SPDX-License-Identifier: Apache-2.0
 */

package org.superawesomemagical.wallpapers

import android.app.WallpaperManager
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.util.Log
import android.view.Display
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/** One wallpaper in the pack: its drawable and the collection it belongs to (its name's prefix). */
data class Wallpaper(val name: String, val resId: Int) {
    val collection: String get() = name.substringBefore('_')
}

/**
 * The pack and the daily spotlight (D66). Everything is offline: the wallpapers are this app's
 * own resources, listed in `partner_wallpapers` (the same list the system picker reads).
 */
object Spotlight {
    private const val TAG = "SamaWallpapers"
    private const val PREFS = "spotlight"
    private const val JOB_ID = 1

    const val TARGET_BOTH = 0
    const val TARGET_HOME = 1
    const val TARGET_LOCK = 2

    /** Collections in the order the app shows them. */
    val COLLECTION_ORDER = listOf("orbs", "gradient", "nature", "space", "art", "lineage")

    fun all(context: Context): List<Wallpaper> {
        val res = context.resources
        val names = res.getStringArray(R.array.partner_wallpapers)
        return names.mapNotNull { name ->
            val id = res.getIdentifier(name, "drawable", context.packageName)
            if (id == 0) null else Wallpaper(name, id)
        }
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(context: Context) = prefs(context).getBoolean("enabled", false)

    fun target(context: Context) = prefs(context).getInt("target", TARGET_BOTH)

    fun setTarget(context: Context, target: Int) =
        prefs(context).edit().putInt("target", target).apply()

    /** The collections the spotlight picks from; all of them until the person chooses. */
    fun collections(context: Context): Set<String> =
        prefs(context).getStringSet("collections", null) ?: all(context).map { it.collection }.toSet()

    fun setCollections(context: Context, collections: Set<String>) {
        // A new choice starts a new shuffle.
        prefs(context).edit().putStringSet("collections", collections).remove("seed")
            .putInt("position", 0).apply()
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("enabled", enabled).apply()
        val jobs = context.getSystemService(JobScheduler::class.java) ?: return
        if (enabled) {
            // Hourly is cheap: it only looks at the date. Persisted, so it survives a restart.
            jobs.schedule(
                JobInfo.Builder(JOB_ID, ComponentName(context, DailyWallpaperJob::class.java))
                    .setPeriodic(TimeUnit.HOURS.toMillis(1), TimeUnit.MINUTES.toMillis(30))
                    .setPersisted(true)
                    .build(),
            )
        } else {
            jobs.cancel(JOB_ID)
        }
    }

    /**
     * Sets the next wallpaper if today hasn't had one yet (or [force]). Every wallpaper in the
     * chosen collections shows once, in a shuffled order, before any repeats.
     *
     * @return whether a wallpaper was set.
     */
    fun changeIfNewDay(context: Context, force: Boolean = false): Boolean {
        val prefs = prefs(context)
        val today = LocalDate.now().toEpochDay()
        if (!force && (!isEnabled(context) || prefs.getLong("last_day", -1) == today)) return false
        val chosen = collections(context)
        val pool = all(context).filter { it.collection in chosen }.sortedBy { it.name }
        if (pool.isEmpty()) return false

        var seed = prefs.getLong("seed", 0L)
        var position = prefs.getInt("position", 0)
        if (seed == 0L || position >= pool.size) {
            seed = Random.nextLong().takeIf { it != 0L } ?: 1L
            position = 0
        }
        val order = pool.shuffled(Random(seed))
        val pick = order[position]
        if (!apply(context, pick, target(context))) return false
        prefs.edit().putLong("seed", seed).putInt("position", position + 1)
            .putLong("last_day", today).putString("current", pick.name).apply()
        Log.i(TAG, "Wallpaper of the day: ${pick.name}")
        return true
    }

    /** Sets [wallpaper], cropped to the middle of the screen's shape. */
    fun apply(context: Context, wallpaper: Wallpaper, target: Int): Boolean {
        val which = when (target) {
            TARGET_HOME -> WallpaperManager.FLAG_SYSTEM
            TARGET_LOCK -> WallpaperManager.FLAG_LOCK
            else -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
        }
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.resources.openRawResource(wallpaper.resId).use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            val crop = centerCrop(context, bounds.outWidth, bounds.outHeight)
            context.resources.openRawResource(wallpaper.resId).use {
                WallpaperManager.getInstance(context).setStream(it, crop, true, which)
            }
            true
        } catch (e: Exception) {
            Log.w(TAG, "Couldn't set ${wallpaper.name}", e)
            false
        }
    }

    /** The middle of the image in the screen's proportions (portrait), or null for all of it. */
    private fun centerCrop(context: Context, width: Int, height: Int): Rect? {
        if (width <= 0 || height <= 0) return null
        val display = context.getSystemService(DisplayManager::class.java)
            ?.getDisplay(Display.DEFAULT_DISPLAY) ?: return null
        val mode = display.mode
        val screenW = minOf(mode.physicalWidth, mode.physicalHeight).toFloat()
        val screenH = maxOf(mode.physicalWidth, mode.physicalHeight).toFloat()
        val aspect = screenW / screenH
        return if (width.toFloat() / height > aspect) {
            val w = (height * aspect).toInt()
            val left = (width - w) / 2
            Rect(left, 0, left + w, height)
        } else {
            val h = (width / aspect).toInt()
            val top = (height - h) / 2
            Rect(0, top, width, top + h)
        }
    }
}
