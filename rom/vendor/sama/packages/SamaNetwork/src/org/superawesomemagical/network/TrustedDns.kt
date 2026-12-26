// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import android.content.Context
import android.provider.Settings
import android.util.Log

/**
 * Private DNS that follows trust (D92). Android has one Private DNS setting for every network, so
 * this swaps it while the phone is on a trusted network and puts the person's own setting back
 * the moment it leaves. If they change Private DNS themselves in between, theirs stays.
 */
object TrustedDns {
    private const val TAG = "SamaTrustedDns"
    private const val MODE = "private_dns_mode"
    private const val HOST = "private_dns_specifier"

    private fun prefs(context: Context) =
        context.createDeviceProtectedStorageContext().getSharedPreferences("trusted_dns", 0)

    /** [want]: null (the person's own setting), [NetworkTrust.DNS_OFF], or a provider's name. */
    @Synchronized
    fun apply(context: Context, want: String?) {
        val p = prefs(context)
        val active = p.getString("active", null)
        if (active == want) return
        val cr = context.contentResolver
        val mode = Settings.Global.getString(cr, MODE)
        val host = Settings.Global.getString(cr, HOST)
        var ownMode = mode
        var ownHost = host
        if (active != null) {
            val untouched = if (active == NetworkTrust.DNS_OFF) mode == "off" else mode == "hostname" && host == active
            if (untouched) {
                ownMode = p.getString("own_mode", null)
                ownHost = p.getString("own_host", null)
            }
        }
        if (want == null) {
            write(context, ownMode, ownHost)
            p.edit().clear().commit()
        } else {
            // Saved first: if the phone dies halfway, the person's own setting still comes back.
            p.edit().putString("own_mode", ownMode).putString("own_host", ownHost)
                .putString("active", want).commit()
            if (want == NetworkTrust.DNS_OFF) write(context, "off", ownHost) else write(context, "hostname", want)
        }
        Log.i(TAG, "Private DNS: " + (if (want == null) "your own setting" else "the trusted network's"))
    }

    private fun write(context: Context, mode: String?, host: String?) {
        val cr = context.contentResolver
        // The name before the mode, so "hostname" never starts with the wrong provider.
        if (Settings.Global.getString(cr, HOST) != host) Settings.Global.putString(cr, HOST, host)
        if (Settings.Global.getString(cr, MODE) != mode) Settings.Global.putString(cr, MODE, mode)
    }
}
