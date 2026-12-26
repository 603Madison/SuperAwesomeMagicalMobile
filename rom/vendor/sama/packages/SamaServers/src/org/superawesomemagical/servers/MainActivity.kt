// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.servers

import android.content.Intent
import android.net.ConnectivityManager
import android.net.SntpClient
import android.os.Build
import android.os.Bundle
import android.os.SystemProperties
import android.os.UserManager
import android.provider.Settings
import android.text.InputType
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import org.json.JSONArray

class MainActivity : CollapsingToolbarBaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(com.android.settingslib.collapsingtoolbar.R.id.content_frame, ServersFragment())
                .commit()
        }
    }
}

class ServersFragment : PreferenceFragmentCompat() {
    private val background = Executors.newSingleThreadExecutor()

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        preferenceScreen = preferenceManager.createPreferenceScreen(requireContext())
    }

    override fun onResume() {
        super.onResume()
        rebuild()
    }

    override fun onDestroy() {
        background.shutdown()
        super.onDestroy()
    }

    private fun rebuild() {
        val ctx = requireContext()
        // These choices count for everyone who uses the phone, so only its main person changes them.
        val mayChange = ctx.getSystemService(UserManager::class.java)!!.isAdminUser
        preferenceScreen.removeAll()
        if (!mayChange) row(null, getString(R.string.admin_only))

        row(getString(R.string.check_title), getString(R.string.check_what) + "\n\n" + when (Choices.check(ctx)) {
            Choices.Kind.OURS -> getString(R.string.check_ours)
            Choices.Kind.YOURS -> getString(R.string.yours_now, Choices.checkServer(ctx))
            Choices.Kind.OFF -> getString(R.string.check_off)
        }, mayChange, ::chooseCheck)

        row(getString(R.string.time_title), getString(R.string.time_what) + "\n\n" + when (Choices.time(ctx)) {
            Choices.Kind.OURS -> getString(R.string.time_ours)
            Choices.Kind.YOURS -> getString(R.string.yours_now, Choices.timeServer(ctx))
            Choices.Kind.OFF -> getString(R.string.time_off)
        }, mayChange, ::chooseTime)

        val location = Choices.location(ctx)
        val status = when (LastAnswer.result.takeIf { location != Choices.Kind.OFF }) {
            LastAnswer.Result.FOUND -> "\n" + getString(R.string.location_found)
            LastAnswer.Result.UNKNOWN_PLACE -> "\n" + getString(R.string.location_unknown)
            LastAnswer.Result.NO_ANSWER -> "\n" + getString(R.string.location_no_answer)
            null -> ""
        }
        row(getString(R.string.location_title), getString(R.string.location_what) + "\n\n" + when (location) {
            Choices.Kind.OURS -> getString(R.string.location_beacondb)
            Choices.Kind.YOURS -> getString(R.string.yours_now, Choices.locationServer(ctx)?.removePrefix("https://"))
            Choices.Kind.OFF -> getString(R.string.location_off)
        } + status, mayChange, ::chooseLocation)

        row(getString(R.string.gps_title), getString(R.string.gps_what) + "\n\n" +
            getString(if (Choices.assistedGps(ctx)) R.string.gps_on else R.string.gps_off)) {
            startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
        }

        // The Pixel's GPS chip fetches these files by itself, and Android has no switch for it.
        if (Build.SOC_MANUFACTURER == "Google") row(getString(R.string.chip_title), getString(R.string.chip_what))
        row(getString(R.string.updates_title), getString(R.string.updates_what) + "\n\n" +
            (Choices.updateServer(ctx)?.let { getString(R.string.yours_now, it.removePrefix("https://")) }
                ?: getString(R.string.updates_ours)), mayChange, ::chooseUpdates)
    }

    private fun row(name: CharSequence?, text: CharSequence, enabled: Boolean = true, open: (() -> Unit)? = null) {
        preferenceScreen.addPreference(Preference(requireContext()).apply {
            title = name
            summary = text
            isPersistent = false
            isEnabled = enabled
            isSelectable = open != null
            setOnPreferenceClickListener { open?.invoke(); true }
        })
    }

    // ------------------------------------------------------------------ Choosing

    private fun chooseCheck() {
        val ctx = requireContext()
        choose(R.string.check_title, R.string.choice_ours, Choices.check(ctx),
            ours = { Choices.setCheck(ctx, null); saved(R.string.saved_next_network) },
            yours = {
                type(R.string.check_title, R.string.check_type, "check.example.com", Choices.checkServer(ctx),
                    Addresses::checkServer, ::testCheck) {
                    Choices.setCheck(ctx, it)
                    saved(R.string.saved_next_network)
                }
            },
            off = {
                confirm(R.string.check_off_title, R.string.check_off_text) {
                    Choices.setCheckOff(ctx)
                    saved(R.string.saved_next_network)
                }
            })
    }

    private fun chooseTime() {
        val ctx = requireContext()
        choose(R.string.time_title, R.string.choice_time_ours, Choices.time(ctx),
            ours = { Choices.setTime(ctx, null); saved() },
            yours = {
                val now = Choices.timeServer(ctx).takeIf { Choices.time(ctx) == Choices.Kind.YOURS }
                type(R.string.time_title, R.string.time_type, "time.example.com", now,
                    Addresses::timeServer, ::testTime) {
                    Choices.setTime(ctx, it)
                    saved()
                }
            },
            off = { Choices.setTime(ctx, Addresses.TIME_OFF); saved() })
    }

    private fun chooseLocation() {
        val ctx = requireContext()
        choose(R.string.location_title, R.string.choice_beacondb, Choices.location(ctx),
            ours = {
                confirm(R.string.location_ask_title, R.string.location_ask_text) {
                    Choices.setLocation(ctx, Choices.BEACONDB)
                    saved()
                }
            },
            yours = {
                val now = Choices.locationServer(ctx).takeIf { Choices.location(ctx) == Choices.Kind.YOURS }
                type(R.string.location_title, R.string.location_type, "https://location.example.com", now,
                    Addresses::locationServer, null) {
                    Choices.setLocation(ctx, it)
                    saved()
                }
            },
            off = { Choices.setLocation(ctx, null); saved() })
    }

    private fun chooseUpdates() {
        val ctx = requireContext()
        choose(R.string.updates_title, R.string.choice_ours, Choices.updates(ctx),
            ours = { Choices.setUpdateServer(ctx, null); saved() },
            yours = {
                type(R.string.updates_title, R.string.updates_type, "https://updates.example.com",
                    Choices.updateServer(ctx), Addresses::updateServer, ::testUpdates) {
                    Choices.setUpdateServer(ctx, it)
                    saved()
                }
            },
            off = null)
    }

    /** [off] is null when there's no such choice. */
    private fun choose(title: Int, oursName: Int, now: Choices.Kind,
            ours: () -> Unit, yours: () -> Unit, off: (() -> Unit)?) {
        val names = listOfNotNull(getString(oursName), getString(R.string.choice_yours),
            off?.let { getString(R.string.choice_off) }).toTypedArray()
        AlertDialog.Builder(requireContext())
            .setTitle(title)
            .setSingleChoiceItems(names, now.ordinal) { dialog, which ->
                dialog.dismiss()
                listOfNotNull(ours, yours, off)[which]()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun confirm(title: Int, text: Int, yes: () -> Unit) {
        AlertDialog.Builder(requireContext())
            .setTitle(title)
            .setMessage(text)
            .setPositiveButton(R.string.turn_it) { _, _ -> yes() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun type(title: Int, text: Int, example: String, now: String?,
            clean: (String) -> String?, test: ((String) -> Boolean)?, save: (String) -> Unit) {
        val ctx = requireContext()
        val field = EditText(ctx).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            hint = example
            isSingleLine = true
            setText(now.orEmpty())
        }
        val side = (24 * resources.displayMetrics.density).toInt()
        val dialog = AlertDialog.Builder(ctx)
            .setTitle(title)
            .setMessage(text)
            .setView(FrameLayout(ctx).apply { setPadding(side, 0, side, 0); addView(field) })
            .setPositiveButton(R.string.save, null)
            .setNegativeButton(android.R.string.cancel, null)
            .show()
        // Set here, so a typing mistake keeps the dialog open.
        val button = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        button.setOnClickListener {
            val address = clean(field.text.toString())
            if (address == null) {
                field.error = getString(R.string.not_an_address)
                return@setOnClickListener
            }
            if (test == null) {
                dialog.dismiss()
                save(address)
                return@setOnClickListener
            }
            button.isEnabled = false
            button.setText(R.string.trying)
            background.execute {
                val works = test(address)
                activity?.runOnUiThread {
                    if (!isAdded || !dialog.isShowing) return@runOnUiThread
                    dialog.dismiss()
                    if (works) save(address) else useAnyway(address, save)
                }
            }
        }
    }

    private fun useAnyway(address: String, save: (String) -> Unit) {
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.no_answer_title)
            .setMessage(getString(R.string.no_answer_text, address))
            .setPositiveButton(R.string.use_anyway) { _, _ -> save(address) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun saved(text: Int = R.string.saved) {
        Toast.makeText(requireContext(), text, Toast.LENGTH_LONG).show()
        rebuild()
    }

    // ------------------------------------------------------------------ Trying a server

    /** Android wants an empty "204" answer over both http and https. */
    private fun testCheck(server: String): Boolean = listOf("http", "https").all { scheme ->
        try {
            val connection = URL("$scheme://$server").openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = TRY_MS
                connection.readTimeout = TRY_MS
                connection.instanceFollowRedirects = false
                connection.useCaches = false
                connection.setRequestProperty("User-Agent", "Android")
                connection.responseCode == 204
            } finally {
                connection.disconnect()
            }
        } catch (_: Exception) {
            false
        }
    }

    /** The list has to be there without a redirect, as the Updater reads it. */
    private fun testUpdates(server: String): Boolean = try {
        val device = SystemProperties.get("ro.lineage.device")
        val connection = URL(server.replace(Addresses.DEVICE, device)).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TRY_MS
            connection.readTimeout = TRY_MS
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.responseCode == 200 &&
                JSONArray(connection.inputStream.use { it.readNBytes(MAX_LIST) }.decodeToString()).length() > 0
        } finally {
            connection.disconnect()
        }
    } catch (_: Exception) {
        false
    }

    private fun testTime(server: String): Boolean {
        val network = context?.getSystemService(ConnectivityManager::class.java)?.activeNetwork ?: return false
        return SntpClient().requestTime(server, SntpClient.STANDARD_NTP_PORT, TRY_MS, network)
    }

    companion object {
        private const val TRY_MS = 5_000
        private const val MAX_LIST = 256 * 1024
    }
}
