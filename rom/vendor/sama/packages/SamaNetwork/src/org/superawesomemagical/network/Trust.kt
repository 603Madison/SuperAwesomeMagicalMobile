// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import android.content.Context

/**
 * Which Wi-Fi networks are trusted, and how each one proves it's the real one (D92). Kept next to
 * the VPN rules, under the same network keys. Wi-Fi without a password is never trusted.
 */
object Trust {
    private const val ASKED = "asked"
    private const val MAC_FOLLOWS = "mac_follows_trust"

    private fun prefs(context: Context) =
        context.createDeviceProtectedStorageContext().getSharedPreferences("trust", 0)

    private fun name(key: String) = "net:$key"

    fun get(context: Context, key: String): NetworkTrust = try {
        NetworkTrust.fromJson(prefs(context).getString(name(key), null))
    } catch (e: org.json.JSONException) {
        // Unreadable: not trusted, rather than trusted without its checks.
        NetworkTrust(trusted = false)
    }

    @Synchronized
    fun update(context: Context, key: String, change: (NetworkTrust) -> NetworkTrust) {
        prefs(context).edit().putString(name(key), change(get(context, key)).toJson()).apply()
    }

    /** Marked as trusted (it may still fail its checks: see [RuleEngine.trust]). */
    fun marked(context: Context, key: String, open: Boolean): Boolean {
        if (open || !key.startsWith("wifi:")) return false
        // Exceptions from before D92 that skip the VPN were for networks people trust.
        return get(context, key).trusted
            ?: (Rules.hasOwnRule(context, key) && Rules.get(context, key) == Rules.NONE)
    }

    /** Trusting a network turns the VPN off there, unless it already has its own rule. */
    fun setTrusted(context: Context, key: String, on: Boolean) {
        update(context, key) { it.copy(trusted = on) }
        if (on) {
            if (!Rules.hasOwnRule(context, key)) Rules.set(context, key, Rules.NONE)
        } else if (Rules.get(context, key) == Rules.NONE) {
            Rules.set(context, key, null)
        }
    }

    fun forget(context: Context, key: String) =
        prefs(context).edit().remove(name(key)).apply()

    /** Every network with anything remembered here. */
    fun keys(context: Context): Set<String> = prefs(context).all.keys
        .filter { it.startsWith("net:") }.map { it.removePrefix("net:") }.toSet()

    /** The same as [Rules.fold], for what's kept here. */
    fun fold(context: Context, key: String, others: List<String>) {
        val p = prefs(context)
        val found = others.map { name(it) }.filter { p.contains(it) }
        if (found.isEmpty()) return
        p.edit().apply {
            if (!p.contains(name(key))) putString(name(key), p.getString(found.first(), null))
            found.forEach { remove(it) }
        }.apply()
    }

    /** "Is this your home or work network?" is asked once for each network. */
    fun asked(context: Context, key: String) = key in prefs(context).getStringSet(ASKED, emptySet())!!

    fun setAsked(context: Context, key: String, asked: Boolean) {
        val now = prefs(context).getStringSet(ASKED, emptySet())!!
        prefs(context).edit().putStringSet(ASKED, if (asked) now + key else now - key).apply()
    }

    /** A new Wi-Fi address at each connection, on networks that aren't trusted. */
    fun macFollows(context: Context) = prefs(context).getBoolean(MAC_FOLLOWS, false)
    fun setMacFollows(context: Context, on: Boolean) =
        prefs(context).edit().putBoolean(MAC_FOLLOWS, on).apply()

    /**
     * Forgets the rules and trust of networks that are no longer saved. Otherwise a different
     * network with the same name, joined later, would be trusted without asking.
     */
    fun prune(context: Context, saved: List<SavedWifi>) {
        val known = saved.map { it.key }.toSet()
        for (key in keys(context) + Rules.wifiKeys(context)) {
            if (key in known) continue
            forget(context, key)
            setAsked(context, key, false)
            Rules.set(context, key, null)
        }
    }
}
