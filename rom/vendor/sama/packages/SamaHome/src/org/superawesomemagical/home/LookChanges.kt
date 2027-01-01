// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.home

import android.content.Context
import android.provider.Settings

/**
 * Putting off visual changes (ROADMAP Phase 6, D103). When an update changes how the phone looks,
 * What's new has a switch for each change. With "Ask me first" on, new looks stay off after an
 * update until the person turns them on.
 */
object LookChanges {
    /**
     * One change you can see, with the Settings.Secure switch (1 or not set: on) that undoes it.
     * [onlyHere]: no other page has this switch, so What's new always shows it.
     */
    class Change(val id: String, val title: Int, val setting: String, val onlyHere: Boolean = false)

    /** Add a line whenever an update changes something people see without asking for it. */
    private val ALL = listOf(
        Change("next-up", R.string.look_change_next_up, NextUp.SETTING),
        Change("lock-screen-weather", R.string.look_change_weather, WeatherGlance.SETTING),
        // Read by SettingExplanations.java in Settings and LineageParts (D99).
        Change("explain-button", R.string.look_change_explain, "sama_explain_button", onlyHere = true),
        // Read by the home screen app, Launcher3 (D67).
        Change("home-look", R.string.look_change_home, "sama_home_look", onlyHere = true),
    )

    private const val KEY_KNOWN = "looks_known"
    private const val KEY_SHOWN = "looks_shown"
    private const val KEY_ASK_FIRST = "looks_ask_first"

    private fun prefs(context: Context) = WhatsNew.prefs(context)

    fun askFirst(context: Context) = prefs(context).getBoolean(KEY_ASK_FIRST, false)

    fun setAskFirst(context: Context, on: Boolean) =
        prefs(context).edit().putBoolean(KEY_ASK_FIRST, on).apply()

    /** Once per update. Returns how many looks are new. */
    fun afterUpdate(context: Context, newPhone: Boolean): Int {
        val prefs = prefs(context)
        val plan = LookPlan.afterUpdate(
            all = ALL.map { it.id },
            known = prefs.getStringSet(KEY_KNOWN, null).orEmpty(),
            alreadyChosen = ALL.filter {
                Settings.Secure.getString(context.contentResolver, it.setting) != null
            }.map { it.id }.toSet(),
            newPhone = newPhone,
            askFirst = askFirst(context))
        for (change in ALL) {
            if (change.id in plan.switchOff) NextUp.setOn(context, change.setting, false)
        }
        val edit = prefs.edit().putStringSet(KEY_KNOWN, ALL.map { it.id }.toSet())
        // An update without new looks keeps the last list, like the notes.
        if (plan.show.isNotEmpty()) edit.putStringSet(KEY_SHOWN, plan.show.toSet())
        edit.apply()
        return plan.show.size
    }

    /** The changes that came with the last update that had any, and those with no other page. */
    fun shown(context: Context): List<Change> {
        val ids = prefs(context).getStringSet(KEY_SHOWN, null).orEmpty()
        return ALL.filter { it.onlyHere || it.id in ids }
    }
}
