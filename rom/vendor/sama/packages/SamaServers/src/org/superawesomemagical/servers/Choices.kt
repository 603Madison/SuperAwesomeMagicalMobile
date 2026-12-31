// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.servers

import android.content.ContentResolver
import android.content.Context
import android.provider.Settings

/** The choices, kept in Android's own global settings, where the parts that use them look. */
object Choices {
    const val BEACONDB = "https://api.beacondb.net/v1/geolocate"

    /** The location server's address. Missing or empty means network location is off. */
    const val LOCATION_SERVER = "sama_network_location_server"

    enum class Kind { OURS, YOURS, OFF }

    private fun resolver(context: Context): ContentResolver = context.contentResolver

    // ------------------------------------------------------------------ Network check

    fun check(context: Context): Kind = when {
        Settings.Global.getInt(resolver(context), Settings.Global.CAPTIVE_PORTAL_MODE,
            Settings.Global.CAPTIVE_PORTAL_MODE_PROMPT) == Settings.Global.CAPTIVE_PORTAL_MODE_IGNORE -> Kind.OFF
        checkServer(context) != null -> Kind.YOURS
        else -> Kind.OURS
    }

    /** Name and path, without http:// or https://. */
    fun checkServer(context: Context): String? =
        Settings.Global.getString(resolver(context), Settings.Global.CAPTIVE_PORTAL_HTTPS_URL)
            ?.takeIf { it.isNotEmpty() }?.removePrefix("https://")

    /** [server] as [Addresses.checkServer] returns it, or null for ours. */
    fun setCheck(context: Context, server: String?) {
        val global = resolver(context)
        Settings.Global.putString(global, Settings.Global.CAPTIVE_PORTAL_HTTPS_URL, server?.let { "https://$it" })
        Settings.Global.putString(global, Settings.Global.CAPTIVE_PORTAL_HTTP_URL, server?.let { "http://$it" })
        Settings.Global.putString(global, Settings.Global.CAPTIVE_PORTAL_MODE, null)
    }

    fun setCheckOff(context: Context) {
        Settings.Global.putInt(resolver(context), Settings.Global.CAPTIVE_PORTAL_MODE,
            Settings.Global.CAPTIVE_PORTAL_MODE_IGNORE)
    }

    // ------------------------------------------------------------------ Clock

    fun time(context: Context): Kind = when (timeServer(context)) {
        null -> Kind.OURS
        Addresses.TIME_OFF -> Kind.OFF
        else -> Kind.YOURS
    }

    fun timeServer(context: Context): String? =
        Settings.Global.getString(resolver(context), Settings.Global.NTP_SERVER)?.takeIf { it.isNotEmpty() }

    fun setTime(context: Context, server: String?) {
        Settings.Global.putString(resolver(context), Settings.Global.NTP_SERVER, server)
    }

    // ------------------------------------------------------------------ Network location

    fun location(context: Context): Kind = when (locationServer(context)) {
        null -> Kind.OFF
        BEACONDB -> Kind.OURS
        else -> Kind.YOURS
    }

    fun locationServer(context: Context): String? =
        Settings.Global.getString(resolver(context), LOCATION_SERVER)?.takeIf { it.startsWith("https://") }

    fun setLocation(context: Context, server: String?) {
        Settings.Global.putString(resolver(context), LOCATION_SERVER, server)
    }

    // ------------------------------------------------------------------ Phone updates

    /** Where the list of updates is, if it isn't ours (Updater patch, D93). */
    private const val UPDATE_SERVER = "sama_update_server"

    fun updates(context: Context): Kind = if (updateServer(context) == null) Kind.OURS else Kind.YOURS

    fun updateServer(context: Context): String? =
        Settings.Global.getString(resolver(context), UPDATE_SERVER)?.takeIf { it.startsWith("https://") }

    fun setUpdateServer(context: Context, server: String?) {
        Settings.Global.putString(resolver(context), UPDATE_SERVER, server)
    }

    // ------------------------------------------------------------------ A-GPS

    /** Android's own switch, in Settings > Location. Only shown here, never changed. */
    fun assistedGps(context: Context): Boolean =
        Settings.Global.getInt(resolver(context), Settings.Global.ASSISTED_GPS_ENABLED, 0) != 0
}
