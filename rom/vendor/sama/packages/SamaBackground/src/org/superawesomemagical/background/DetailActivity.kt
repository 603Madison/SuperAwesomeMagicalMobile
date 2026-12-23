// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.background

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.UserHandle
import android.provider.Settings
import android.text.format.DateUtils
import android.text.format.Formatter
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity

/** One app, or one part of Android. */
class DetailActivity : CollapsingToolbarBaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) show(DetailFragment())
    }

    companion object {
        const val EXTRA_UID = "uid"
    }
}

class DetailFragment : UsageFragment() {
    override fun show(overview: Overview) {
        val ctx = requireContext()
        val uid = requireActivity().intent.getIntExtra(DetailActivity.EXTRA_UID, -1)
        val u = overview.all.find { it.uid == uid } ?: Usage(uid, emptyList())
        requireActivity().title = u.label(ctx)
        note(preferenceScreen, getString(R.string.counting), getString(R.string.counting_summary))

        if (u.isApp && u.packages.isNotEmpty()) stop(u)

        val did = category(R.string.did)
        if (u.percent >= 0.005) {
            val text = if (u.cpuMs >= 60_000) getString(R.string.battery_summary, time(ctx, u.cpuMs)) else null
            note(did, getString(R.string.battery, percent(ctx, u.percent)), text)
        }
        for ((what, at) in u.private.entries.sortedBy { it.key }) {
            note(did, getString(what.title), getString(R.string.last_used,
                DateUtils.getRelativeTimeSpanString(at, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)))
        }
        if (u.foregroundServiceMs >= 60_000) {
            note(did, getString(R.string.foreground_service), time(ctx, u.foregroundServiceMs))
        }
        if (u.jobs > 0) note(did, getString(R.string.jobs), times(u.jobs.toLong()))
        if (u.syncs > 0) note(did, getString(R.string.syncs), times(u.syncs.toLong()))
        if (u.alarms > 0) note(did, getString(R.string.alarms), times(u.alarms))
        if (u.bytes >= 100_000) note(did, getString(R.string.network), Formatter.formatShortFileSize(ctx, u.bytes))
        if (u.wifiScanMs >= 1000) note(did, getString(R.string.wifi_scans), time(ctx, u.wifiScanMs))
        if (u.bluetoothScanMs >= 1000) note(did, getString(R.string.bluetooth_scans), time(ctx, u.bluetoothScanMs))
        if (did.preferenceCount == 0) note(did, getString(R.string.fact_little))

        val awake = Plain.grouped(u.awake, Plain::reason)
        if (awake.isNotEmpty()) {
            val list = category(R.string.kept_awake)
            awake.forEach { (why, ms) -> note(list, getString(why.title), time(ctx, ms)) }
        }
        val sensors = Plain.grouped(u.sensors, Plain::sensor)
        if (sensors.isNotEmpty() || u.gpsMs >= 1000) {
            val list = category(R.string.sensors)
            sensors.forEach { (kind, ms) -> note(list, getString(kind.title), time(ctx, ms)) }
            if (u.gpsMs >= 1000) note(list, getString(R.string.gps), time(ctx, u.gpsMs))
        }

        val list = category(R.string.for_tinkerers)
        note(list, getString(R.string.package_names), u.packages.ifEmpty { listOf("uid $uid") }.joinToString("\n"))
        val raw = (u.awake + u.sensors.filterKeys { it.isNotEmpty() }).entries.sortedByDescending { it.value }
        if (raw.isNotEmpty()) {
            note(list, getString(R.string.raw_names), raw.take(MAX_RAW).joinToString("\n") { (name, ms) ->
                getString(R.string.sensor_user, name, time(ctx, ms))
            })
        }
    }

    private fun times(n: Long) = resources.getQuantityString(R.plurals.times, n.toInt(), n.toInt())

    /** Settings knows which apps must not be restricted (your texting app, for one), so it decides. */
    private fun stop(u: Usage) {
        val list = category(R.string.stop)
        val app = Uri.fromParts("package", u.packages.first(), null)
        val user = UserHandle.getUserHandleForUid(u.uid)
        link(list, getString(R.string.stop_background), getString(R.string.stop_background_summary)) {
            requireActivity().startActivityAsUser(Intent(Settings.ACTION_VIEW_ADVANCED_POWER_USAGE_DETAIL, app), user)
        }
        link(list, getString(R.string.stop_permissions), getString(R.string.stop_permissions_summary)) {
            requireActivity().startActivityAsUser(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app), user)
        }
    }

    private companion object {
        const val MAX_RAW = 40
    }
}
