// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.ai

import android.content.Context
import android.content.SharedPreferences

/** The AI someone picked. */
data class Provider(val kind: Kind, val base: String, val key: String, val model: Model) {
    // The key must never end up in Android's log by accident.
    override fun toString() = "Provider($kind, ${model.id})"
}

/**
 * The settings. They're in this app's own storage, which no other app can read and which is
 * encrypted until the phone is unlocked after a restart. They're left out of backups.
 */
object Store {
    private fun prefs(ctx: Context): SharedPreferences =
        ctx.applicationContext.getSharedPreferences("provider", Context.MODE_PRIVATE)

    /** What was set up, even while it's turned off. */
    fun saved(ctx: Context): Provider? = prefs(ctx).run {
        val kind = Kind.entries.firstOrNull { it.name == getString("kind", null) } ?: return null
        Provider(kind, getString("base", null) ?: return null, getString("key", null).orEmpty(),
            Model(getString("model", null) ?: return null, getString("model_name", null).orEmpty(),
                getInt("model_max", 0)))
    }

    /** What may be used now: null while AI is off. */
    fun active(ctx: Context): Provider? = if (prefs(ctx).getBoolean("on", false)) saved(ctx) else null

    /** Saves and turns AI on. */
    fun save(ctx: Context, provider: Provider) {
        prefs(ctx).edit()
            .putString("kind", provider.kind.name)
            .putString("base", provider.base)
            .putString("key", provider.key)
            .putString("model", provider.model.id)
            .putString("model_name", provider.model.name)
            .putInt("model_max", provider.model.maxOutput)
            .putBoolean("on", true)
            .apply()
    }

    fun setOn(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean("on", on).apply()

    /** Turns AI off and forgets the server, the key and the model. */
    fun forget(ctx: Context) = prefs(ctx).edit()
        .remove("kind").remove("base").remove("key")
        .remove("model").remove("model_name").remove("model_max").remove("on")
        .apply()

    /** May the assistant do things on the phone at all? */
    fun actionsOn(ctx: Context) = prefs(ctx).getBoolean("actions", false)

    fun setActionsOn(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean("actions", on).apply()

    /** What was picked for one action, also while everything is off. */
    fun picked(ctx: Context, action: Action): Mode {
        val name = prefs(ctx).getString("action_" + action.id, null)
        return Mode.entries.firstOrNull { it.name == name } ?: Mode.ASK
    }

    fun pick(ctx: Context, action: Action, mode: Mode) =
        prefs(ctx).edit().putString("action_" + action.id, mode.name).apply()

    /** What goes for one action now. */
    fun mode(ctx: Context, action: Action) = if (actionsOn(ctx)) picked(ctx, action) else Mode.OFF

    /** How the assistant should answer. Goes along with every question asked in it. */
    fun instructions(ctx: Context): String =
        prefs(ctx).getString("instructions", null) ?: ctx.getString(R.string.instructions_default)

    /** Null goes back to ours. */
    fun setInstructions(ctx: Context, text: String?) =
        prefs(ctx).edit().putString("instructions", text).apply()
}
