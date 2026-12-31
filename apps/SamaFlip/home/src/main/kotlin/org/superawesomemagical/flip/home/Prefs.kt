// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
package org.superawesomemagical.flip.home

import org.superawesomemagical.flip.ui.*
import android.content.Context

/** Everything the person can change, in one SharedPreferences file. */
class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("flip_home", Context.MODE_PRIVATE)

    var name: String
        get() = sp.getString("name", "") ?: ""
        set(v) = sp.edit().putString("name", v.trim()).apply()

    var use24h: Boolean
        get() = sp.getBoolean("use24h", false)
        set(v) = sp.edit().putBoolean("use24h", v).apply()

    var lightTheme: Boolean
        get() = sp.getBoolean("light", false)
        set(v) = sp.edit().putBoolean("light", v).apply()

    /** What typing a number on the home screen opens: a Targets.TYPE_ value. */
    var typing: String
        get() = sp.getString("typing", Targets.TYPE_AUTO) ?: Targets.TYPE_AUTO
        set(v) = sp.edit().putString("typing", v).apply()

    /** The picture behind the home screen. */
    var background: Background
        get() = Background.of(sp.getString("background", null))
        set(v) = sp.edit().putString("background", v.id).apply()

    var largeText: Boolean
        get() = sp.getBoolean("large", false)
        set(v) = sp.edit().putBoolean("large", v).apply()

    /** What a key does on the home screen: a Targets id ("s:..." or "a:<component>"), "" = nothing. */
    fun shortcut(key: String): String = sp.getString("key_$key", DEFAULT_SHORTCUTS[key] ?: "") ?: ""
    fun setShortcut(key: String, target: String) = sp.edit().putString("key_$key", target).apply()

    /** Extra keys that were taught (TaughtKeys ids). What they open is shortcut(id). */
    var taught: Set<String>
        get() = sp.getStringSet("taught", DEFAULT_TAUGHT)!!.toSet()
        set(v) = sp.edit().putStringSet("taught", v).apply()

    /** The app list's order, as flattened component names. Apps not in it go after, A to Z. */
    var order: List<String>
        get() = (sp.getString("order", "") ?: "").split('\n').filter { it.isNotEmpty() }
        set(v) = sp.edit().putString("order", v.joinToString("\n")).apply()

    var hidden: Set<String>
        get() = sp.getStringSet("hidden", emptySet())!!.toSet()
        set(v) = sp.edit().putStringSet("hidden", v).apply()

    companion object {
        /** The keys you can set in Settings, in the order they're listed. */
        val SHORTCUT_KEYS = listOf("soft_left", "soft_right", "up", "down", "left", "right")
        /** The standard mail key opens Messages without being taught. */
        val DEFAULT_TAUGHT = setOf("code:${android.view.KeyEvent.KEYCODE_ENVELOPE}")
        val DEFAULT_SHORTCUTS = mapOf(
            "soft_left" to Targets.MESSAGES,
            "soft_right" to Targets.CONTACTS,
            "up" to Targets.CAMERA,
            "down" to Targets.NOTIFICATIONS,
            "code:${android.view.KeyEvent.KEYCODE_ENVELOPE}" to Targets.MESSAGES,
            "left" to "",
            "right" to "",
        )
    }
}
