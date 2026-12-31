// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.background

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceGroup
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity
import java.util.concurrent.Executors

class MainActivity : CollapsingToolbarBaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) show(MainFragment())
    }
}

fun CollapsingToolbarBaseActivity.show(fragment: Fragment) {
    supportFragmentManager.beginTransaction()
        .replace(com.android.settingslib.collapsingtoolbar.R.id.content_frame, fragment)
        .commit()
}

/** Loads the numbers away from the screen's own thread, since that can take a few seconds. */
abstract class UsageFragment : PreferenceFragmentCompat() {
    private val background = Executors.newSingleThreadExecutor()

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        preferenceScreen = preferenceManager.createPreferenceScreen(requireContext())
    }

    override fun onResume() {
        super.onResume()
        if (preferenceScreen.preferenceCount == 0) note(preferenceScreen, getString(R.string.loading))
        val ctx = requireContext().applicationContext
        background.execute {
            val overview = try {
                Overview.collect(ctx)
            } catch (e: Exception) {
                Log.e("SamaBackground", "couldn't read the battery records", e)
                null
            }
            activity?.runOnUiThread {
                if (isResumed) {
                    preferenceScreen.removeAll()
                    if (overview == null) note(preferenceScreen, getString(R.string.failed)) else show(overview)
                }
            }
        }
    }

    override fun onDestroy() {
        background.shutdown()
        super.onDestroy()
    }

    abstract fun show(overview: Overview)

    protected fun category(name: Int) = PreferenceCategory(requireContext()).also {
        it.title = getString(name)
        preferenceScreen.addPreference(it)
    }

    protected fun note(where: PreferenceGroup, name: CharSequence, text: CharSequence? = null) =
        Preference(requireContext()).also {
            it.title = name
            it.summary = text
            it.isSelectable = false
            where.addPreference(it)
        }

    protected fun link(where: PreferenceGroup, name: CharSequence, text: CharSequence?, open: () -> Unit) =
        Preference(requireContext()).also {
            it.title = name
            it.summary = text
            it.setOnPreferenceClickListener {
                try {
                    open()
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(requireContext(), R.string.no_screen, Toast.LENGTH_LONG).show()
                }
                true
            }
            where.addPreference(it)
        }
}

class MainFragment : UsageFragment() {
    private var showSmall = false

    override fun show(overview: Overview) {
        val ctx = requireContext()
        note(preferenceScreen,
            when {
                overview.lostPercent != null -> getString(R.string.lost, percent(ctx, overview.lostPercent))
                // The rows are Android's estimates, which can be there before the battery reports a drop.
                overview.all.any { it.percent >= 0.1 } -> getString(R.string.lost_estimated)
                else -> getString(R.string.lost_unknown)
            },
            getString(R.string.since_charge, time(ctx, overview.screenOffMs), time(ctx, overview.awakeMs)))

        val (big, small) = overview.all.partition { it.matters }
        val (apps, parts) = (if (showSmall) overview.all else big).partition { it.isApp }
        val appList = category(R.string.apps)
        apps.forEach { row(appList, it) }
        if (apps.isEmpty()) note(appList, getString(R.string.apps_none))
        if (!showSmall && small.isNotEmpty()) {
            link(appList, resources.getQuantityString(R.plurals.show_small, small.size, small.size),
                getString(R.string.show_small_summary)) {
                showSmall = true
                preferenceScreen.removeAll()
                show(overview)
            }
        }

        val partList = category(R.string.android_itself)
        parts.forEach { row(partList, it) }
        overview.restPercent?.let {
            note(partList, getString(R.string.rest), getString(R.string.rest_summary, percent(ctx, it)))
        }
        if (partList.preferenceCount == 0) note(partList, getString(R.string.parts_none))

        sensors(overview)
        alwaysOn()
    }

    private fun row(where: PreferenceGroup, u: Usage) {
        val ctx = requireContext()
        val facts = buildList {
            if (u.percent >= 0.005) add(getString(R.string.fact_battery, percent(ctx, u.percent)))
            if (u.awakeMs >= 60_000) add(getString(R.string.fact_awake, time(ctx, u.awakeMs)))
            Plain.grouped(u.sensors, Plain::sensor).firstOrNull()?.takeIf { it.second >= 60_000 }
                ?.let { (kind, ms) -> add(getString(R.string.fact_sensor, getString(kind.title), time(ctx, ms))) }
            if (u.gpsMs >= 60_000) add(getString(R.string.fact_sensor, getString(R.string.gps), time(ctx, u.gpsMs)))
            u.private.keys.sorted().forEach { add(getString(it.title)) }
        }
        val text = if (facts.isEmpty()) getString(R.string.fact_little) else facts.joinToString(" · ")
        link(where, u.label(ctx), text) {
            startActivity(Intent(ctx, DetailActivity::class.java).putExtra(DetailActivity.EXTRA_UID, u.uid))
        }.icon = u.icon(ctx)
    }

    /** The same numbers the other way round: which sensor, then who used it. */
    private fun sensors(overview: Overview) {
        val ctx = requireContext()
        val list = category(R.string.sensors)
        val users = HashMap<Int, MutableList<Pair<Usage, Long>>>()
        for (u in overview.all) {
            Plain.grouped(u.sensors, Plain::sensor).forEach { (kind, ms) ->
                if (ms >= 1000) users.getOrPut(kind.title) { mutableListOf() }.add(u to ms)
            }
            if (u.gpsMs >= 1000) users.getOrPut(R.string.gps) { mutableListOf() }.add(u to u.gpsMs)
        }
        if (users.isEmpty()) note(list, getString(R.string.sensors_none))
        for ((name, who) in users.entries.sortedByDescending { e -> e.value.maxOf { it.second } }) {
            note(list, getString(name), who.sortedByDescending { it.second }.joinToString("\n") { (u, ms) ->
                getString(R.string.sensor_user, u.label(ctx), time(ctx, ms))
            })
        }
    }

    private fun alwaysOn() {
        val list = category(R.string.always_on)
        val r = requireContext().contentResolver
        fun global(key: String) = Settings.Global.getInt(r, key, 0) != 0
        fun secure(key: String, usual: Int) = Settings.Secure.getInt(r, key, usual) != 0
        fun feature(name: Int, on: Boolean, text: Int, action: String) =
            link(list, getString(name), getString(R.string.feature, getString(if (on) R.string.on else R.string.off),
                getString(text))) { startActivity(Intent(action)) }

        feature(R.string.wifi_scanning, global(Settings.Global.WIFI_SCAN_ALWAYS_AVAILABLE),
            R.string.wifi_scanning_summary, Settings.ACTION_LOCATION_SCANNING_SETTINGS)
        feature(R.string.bluetooth_scanning, global(Settings.Global.BLE_SCAN_ALWAYS_AVAILABLE),
            R.string.bluetooth_scanning_summary, Settings.ACTION_LOCATION_SCANNING_SETTINGS)
        val config = android.hardware.display.AmbientDisplayConfiguration(requireContext())
        val me = android.os.UserHandle.myUserId()
        if (config.alwaysOnAvailable()) {
            feature(R.string.always_on_display, config.alwaysOnEnabled(me),
                R.string.always_on_display_summary, LOCK_SCREEN_SETTINGS)
        }
        if (config.dozePickupSensorAvailable()) {
            feature(R.string.lift_to_wake, config.pickupGestureEnabled(me),
                R.string.lift_to_wake_summary, LOCK_SCREEN_SETTINGS)
        }
        feature(R.string.adaptive_connectivity, secure(Settings.Secure.ADAPTIVE_CONNECTIVITY_ENABLED, 1),
            R.string.adaptive_connectivity_summary, Settings.ACTION_WIRELESS_SETTINGS)
        val location = requireContext().getSystemService(android.location.LocationManager::class.java)!!
        feature(R.string.location, location.isLocationEnabled,
            R.string.location_summary, Settings.ACTION_LOCATION_SOURCE_SETTINGS)
    }

    private companion object {
        const val LOCK_SCREEN_SETTINGS = "android.settings.LOCK_SCREEN_SETTINGS"
    }
}
