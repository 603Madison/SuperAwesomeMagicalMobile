// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.protection

import android.content.Context
import android.os.UserManager
import android.provider.Settings
import lineageos.providers.LineageSettings

/** Reads and changes the real settings. Nothing here runs in the background. */
class Store(private val context: Context) {
    private val resolver = context.contentResolver
    private val notes = context.getSharedPreferences("undo", Context.MODE_PRIVATE)

    /** Most of these count for everyone who uses the phone, so only its main person changes them. */
    fun mayChange(): Boolean = context.getSystemService(UserManager::class.java)!!.isAdminUser

    fun now(): Map<Item, String> = Item.entries.associateWith { it.now() }

    /** Changes the settings and remembers how they were, for [undo]. */
    fun choose(level: Level) {
        val changes = Levels.changes(now(), level)
        if (changes.isEmpty()) return
        notes.edit().putString(NOTE, Levels.write(changes)).commit()
        changes.forEach { it.item.set(it.to) }
    }

    /** The settings that [undo] would really change. Empty means there's nothing to undo. */
    fun undoable(): Map<Item, String> = Levels.read(notes.getString(NOTE, null)).filter { (item, old) -> item.now() != old }

    fun undo() {
        undoable().forEach { (item, old) -> item.set(old) }
        forget()
    }

    fun forget() {
        notes.edit().remove(NOTE).apply()
    }

    private fun Item.now(): String {
        val value = when (place) {
            Place.GLOBAL -> Settings.Global.getString(resolver, key)
            Place.SECURE -> Settings.Secure.getString(resolver, key)
            Place.LINEAGE_SYSTEM -> LineageSettings.System.getString(resolver, key)
        }
        return when (value) {
            null, "" -> balanced
            // Android's own on/off settings may also be written as words.
            "true" -> "1"
            "false" -> "0"
            else -> value
        }
    }

    private fun Item.set(value: String) {
        when (place) {
            Place.GLOBAL -> Settings.Global.putString(resolver, key, value)
            Place.SECURE -> Settings.Secure.putString(resolver, key, value)
            Place.LINEAGE_SYSTEM -> LineageSettings.System.putString(resolver, key, value)
        }
    }

    private companion object {
        const val NOTE = "before"
    }
}
