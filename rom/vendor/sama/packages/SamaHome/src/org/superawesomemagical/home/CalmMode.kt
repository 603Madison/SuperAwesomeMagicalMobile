// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.home

import android.content.ContentResolver
import android.content.Context
import android.provider.Settings
import android.util.Log

/**
 * Calm mode (ROADMAP Phase 6, "one-tap low-stimulation mode"): grayscale, calmer motion (0.3x,
 * the SuperAwesomeMagicalLinux reduce-motion speed), no app badges, and no touch sounds or touch
 * vibration. Turning it off puts back exactly what was there before. Only Android's own
 * settings, so each piece can still be changed by hand meanwhile.
 */
object CalmMode {
    private const val TAG = "SamaCalmMode"
    private const val PREFS = "calm_mode"
    private const val KEY_ON = "on"

    private enum class Table { SECURE, GLOBAL, SYSTEM }

    /** Each setting and its calm value. */
    private data class Item(val table: Table, val key: String, val calm: String)

    private val ITEMS = listOf(
        Item(Table.SECURE, "accessibility_display_daltonizer_enabled", "1"),
        Item(Table.SECURE, "accessibility_display_daltonizer", "0"), // 0 = grayscale
        Item(Table.GLOBAL, Settings.Global.ANIMATOR_DURATION_SCALE, "0.3"),
        Item(Table.GLOBAL, Settings.Global.TRANSITION_ANIMATION_SCALE, "0.3"),
        Item(Table.GLOBAL, Settings.Global.WINDOW_ANIMATION_SCALE, "0.3"),
        Item(Table.SECURE, "notification_badging", "0"),
        Item(Table.SYSTEM, Settings.System.SOUND_EFFECTS_ENABLED, "0"),
        Item(Table.SYSTEM, Settings.System.HAPTIC_FEEDBACK_ENABLED, "0"),
    )

    private fun prefs(context: Context) = context.createDeviceProtectedStorageContext()
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isOn(context: Context) = prefs(context).getBoolean(KEY_ON, false)

    fun set(context: Context, on: Boolean) {
        if (on == isOn(context)) return
        val cr = context.contentResolver
        val saved = prefs(context).edit()
        for (item in ITEMS) {
            val savedKey = "before_" + item.table + "_" + item.key
            if (on) {
                // null (never set) is saved as a missing key, and put back as "unset" later.
                val before = get(cr, item)
                if (before == null) saved.remove(savedKey) else saved.putString(savedKey, before)
                put(cr, item, item.calm)
            } else {
                put(cr, item, prefs(context).getString(savedKey, null))
                saved.remove(savedKey)
            }
        }
        saved.putBoolean(KEY_ON, on).apply()
        Log.i(TAG, "Calm mode " + if (on) "on" else "off")
    }

    private fun get(cr: ContentResolver, item: Item): String? = when (item.table) {
        Table.SECURE -> Settings.Secure.getString(cr, item.key)
        Table.GLOBAL -> Settings.Global.getString(cr, item.key)
        Table.SYSTEM -> Settings.System.getString(cr, item.key)
    }

    private fun put(cr: ContentResolver, item: Item, value: String?) {
        try {
            when (item.table) {
                Table.SECURE -> Settings.Secure.putString(cr, item.key, value)
                Table.GLOBAL -> Settings.Global.putString(cr, item.key, value)
                Table.SYSTEM -> Settings.System.putString(cr, item.key, value)
            }
        } catch (e: RuntimeException) {
            Log.w(TAG, "Couldn't set ${item.key}", e)
        }
    }
}
