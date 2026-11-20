// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import android.widget.Toast
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity

class ProfileActivity : CollapsingToolbarBaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Profiles hold WireGuard private keys: keep them out of screenshots and the recents view.
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        val name = intent.getStringExtra(EXTRA_NAME) ?: return finish()
        title = name
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(com.android.settingslib.collapsingtoolbar.R.id.content_frame,
                    ProfileFragment().apply { arguments = Bundle().apply { putString(EXTRA_NAME, name) } })
                .commit()
        }
    }

    companion object {
        const val EXTRA_NAME = "name"
    }
}

class ProfileFragment : PreferenceFragmentCompat() {
    private val name get() = requireArguments().getString(ProfileActivity.EXTRA_NAME)!!

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        preferenceScreen = preferenceManager.createPreferenceScreen(requireContext())
    }

    override fun onResume() {
        super.onResume()
        rebuild()
    }

    private fun rebuild() {
        val ctx = requireContext()
        val text = Profiles.text(ctx, name) ?: return requireActivity().finish()
        val config = runCatching { Profiles.parse(text) }.getOrNull()
        val screen = preferenceScreen
        screen.removeAll()

        screen.addPreference(Preference(ctx).apply {
            title = getString(R.string.profile_config)
            summary = getString(R.string.profile_config_summary)
            setOnPreferenceClickListener { editConfig(text); true }
        })

        val mode = config?.let(Profiles::appsMode) ?: Profiles.AppsMode.ALL
        val apps = config?.let(Profiles::apps) ?: emptySet()
        val modes = Profiles.AppsMode.values()
        val modeLabels = arrayOf(getString(R.string.apps_all), getString(R.string.apps_only), getString(R.string.apps_except))
        screen.addPreference(Preference(ctx).apply {
            title = getString(R.string.profile_apps_mode)
            summary = modeLabels[mode.ordinal]
            setOnPreferenceClickListener {
                AlertDialog.Builder(ctx)
                    .setTitle(R.string.profile_apps_mode)
                    .setSingleChoiceItems(modeLabels, mode.ordinal) { d, which ->
                        saveApps(text, modes[which], apps)
                        d.dismiss()
                    }
                    .setNegativeButton(R.string.cancel, null)
                    .show()
                true
            }
        })
        if (mode != Profiles.AppsMode.ALL) {
            screen.addPreference(Preference(ctx).apply {
                title = getString(R.string.profile_apps)
                summary = if (apps.isEmpty()) getString(R.string.profile_apps_summary_none)
                    else getString(R.string.profile_apps_summary, apps.size)
                setOnPreferenceClickListener { pickApps(text, mode, apps); true }
            })
        }

        screen.addPreference(Preference(ctx).apply {
            title = getString(R.string.profile_delete)
            setOnPreferenceClickListener {
                AlertDialog.Builder(ctx)
                    .setMessage(getString(R.string.profile_delete_confirm, name))
                    .setPositiveButton(R.string.delete) { _, _ ->
                        Profiles.delete(ctx, name)
                        Rules.forgetProfile(ctx, name)
                        SamaNetworkApp.engine.apply()
                        requireActivity().finish()
                    }
                    .setNegativeButton(R.string.cancel, null)
                    .show()
                true
            }
        })
    }

    private fun editConfig(text: String) {
        val ctx = requireContext()
        val field = EditText(ctx).apply {
            setText(text)
            minLines = 8
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        }
        AlertDialog.Builder(ctx)
            .setTitle(R.string.profile_config)
            .setView(field)
            .setPositiveButton(R.string.save) { _, _ -> save(field.text.toString()) }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun pickApps(text: String, mode: Profiles.AppsMode, current: Set<String>) {
        val ctx = requireContext()
        val pm = ctx.packageManager
        val apps = pm.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .filter { it.first != ctx.packageName }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
        val checked = apps.map { it.first in current }.toBooleanArray()
        AlertDialog.Builder(ctx)
            .setTitle(R.string.profile_apps)
            .setMultiChoiceItems(apps.map { it.second }.toTypedArray(), checked) { _, i, on -> checked[i] = on }
            .setPositiveButton(R.string.save) { _, _ ->
                saveApps(text, mode, apps.filterIndexed { i, _ -> checked[i] }.map { it.first }.toSet())
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun saveApps(text: String, mode: Profiles.AppsMode, apps: Set<String>) =
        save(Profiles.withApps(text, mode, apps))

    private fun save(text: String) {
        val ctx = requireContext()
        val problem = Profiles.problem(text)
        if (problem != null) {
            Toast.makeText(ctx, getString(R.string.profile_config_invalid, problem), Toast.LENGTH_LONG).show()
            return
        }
        Profiles.save(ctx, name, text)
        // If this profile is in use, bring it up again with the new config.
        if (Tunnels.current == name) Tunnels.up(ctx, name)
        rebuild()
    }
}
