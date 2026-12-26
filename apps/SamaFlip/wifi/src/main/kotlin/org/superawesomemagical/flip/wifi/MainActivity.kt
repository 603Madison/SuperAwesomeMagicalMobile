// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// SAM Wi-Fi's one screen (D79, D85): the switch, what's missing, and the spots. OK changes a row.
package org.superawesomemagical.flip.wifi

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.widget.Toast
import org.superawesomemagical.flip.ui.Dialogs
import org.superawesomemagical.flip.ui.Keys
import org.superawesomemagical.flip.ui.ListScreen
import org.superawesomemagical.flip.ui.Row
import org.superawesomemagical.flip.ui.Sam

class MainActivity : Activity() {
    private lateinit var spots: Spots
    private lateinit var screen: ListScreen
    private val wifi by lazy { applicationContext.getSystemService(WifiManager::class.java) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        spots = Spots(this)
    }

    override fun onResume() {
        super.onResume()
        screen = ListScreen(this, Sam(this), "SAM Wi-Fi", "Add", "Change", "Exit")
        window.statusBarColor = screen.sam.p.bg
        screen.attach()
        show(keepPosition = false)
    }

    private fun allowed(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    private val namesAllowed get() = allowed(Manifest.permission.ACCESS_FINE_LOCATION) &&
        allowed(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
    private val locationOn get() = getSystemService(LocationManager::class.java).isLocationEnabled

    private fun show(keepPosition: Boolean = true) {
        val rows = mutableListOf<Row>()
        rows += Row("Join free Wi-Fi by itself", if (spots.on) "On" else "Off") {
            if (spots.on) { spots.setOn(false); show() } else askFirst()
        }
        if (spots.on && !namesAllowed) rows += Row("Allow location", "Android hides Wi-Fi names without it. Press OK") { askNames() }
        if (spots.on && !locationOn) rows += Row("Turn on Location", "Android hides Wi-Fi names while it's off. Press OK") {
            open(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
        }
        if (spots.on && !wifi.isWifiEnabled) rows += Row("Turn on Wi-Fi", "It's off now. Press OK") { open(Settings.ACTION_WIFI_SETTINGS) }
        rows += Row("Add a spot", "Pick from the open Wi-Fi nearby") { add() }
        for (spot in spots.all()) {
            val state = if (spots.skipped(spot)) "Skipped" else spots.result(spot) ?: if (spots.on) "On" else "Ready"
            rows += Row(spot.name, state) {
                if (spot.custom) options(spot) else { spots.setSkipped(spot, !spots.skipped(spot)); show() }
            }
        }
        rows += Row("About") { Dialogs.message(this, Sam(this), "SAM Wi-Fi",
            "Joins free Wi-Fi at the places on this list and accepts their terms for you. It never types anything.\n\n" +
            "OK on a place skips it or uses it again.\n\n" +
            "Names of spots come from the places' own pages, public lists and OpenStreetMap (© OpenStreetMap contributors).") }
        screen.show(rows, keepPosition)
    }

    /** Says plainly what it does, once, before it's ever on. */
    private fun askFirst() = Dialogs.message(this, Sam(this), "Join free Wi-Fi?",
        "When you're near one of these shops, the phone joins its Wi-Fi and accepts its terms for you.\n\n" +
        "Free Wi-Fi isn't private. Anyone can set up Wi-Fi with a shop's name. Secure websites and apps " +
        "(https) stay locked, but the Wi-Fi's owner can see which ones you use.\n\n" +
        "It never types anything about you. If a page asks for details, it stops.\n\n" +
        "Android calls Wi-Fi names \"location\", so it asks for that permission. This app doesn't look up where you are.",
        yes = "Turn on", no = "Not now") {
        if (!spots.setOn(true)) toast("Android didn't accept the list. Open Wi-Fi settings and allow SAM Wi-Fi.")
        show()
        if (!namesAllowed) askNames()
    }

    // Not requestPermissions: with keys alone, the highlight never reaches the buttons on Android
    // 11's own question, and OK just closes it. The settings page works. flip-setup allows this up
    // front, so it's rarely needed.
    private fun askNames() = Dialogs.message(this, Sam(this), "Allow location",
        "Android hides Wi-Fi names without it. On the next page, choose:\n\n" +
        "1. Permissions\n2. Location\n3. Allow all the time\n\nThen press Back until you're here again.",
        yes = "Open", no = "Not now") {
        try {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
        } catch (e: ActivityNotFoundException) { toast("Look for SAM Wi-Fi in the phone's settings, under Apps.") }
    }

    private fun add() {
        if (!namesAllowed) { askNames(); return }
        if (!locationOn) { toast("Turn on Location first. Android hides Wi-Fi names while it's off."); return }
        @Suppress("DEPRECATION") wifi.startScan()
        val known = spots.all().flatMap { it.ssids }.toSet()
        val open = wifi.scanResults.filter { !it.SSID.isNullOrBlank() && it.SSID !in known }
            .filterNot { Regex("WEP|WPA|RSN|SAE|EAP|PSK|OWE").containsMatchIn(it.capabilities) }
            .sortedByDescending { it.level }.map { it.SSID }.distinct()
        if (open.isEmpty()) { toast("No new open Wi-Fi nearby. Try again in a few seconds."); return }
        Dialogs.list(this, Sam(this), "Open Wi-Fi nearby", open.mapIndexed { i, ssid ->
            Row(ssid, number = (i + 1).takeIf { it <= 9 }) { spots.add(ssid); show() }
        })
    }

    private fun options(spot: Spot) = Dialogs.list(this, Sam(this), spot.name, listOf(
        Row(if (spots.skipped(spot)) "Use it" else "Skip it", number = 1) { spots.setSkipped(spot, !spots.skipped(spot)); show() },
        Row("Remove it", number = 2) { spots.remove(spot); show() },
    ))

    private fun open(action: String) =
        try { startActivity(Intent(action)) } catch (e: ActivityNotFoundException) { toast("Look for this in the phone's settings.") }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when {
            Keys.isSoftLeft(keyCode) -> add()
            Keys.isSoftRight(keyCode) || keyCode == KeyEvent.KEYCODE_BACK -> finish()
            else -> return super.onKeyDown(keyCode, event)
        }
        return true
    }
}
