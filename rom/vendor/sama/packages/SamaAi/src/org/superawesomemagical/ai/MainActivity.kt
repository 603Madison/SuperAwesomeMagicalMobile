// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.ai

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.text.InputType
import android.text.format.DateUtils
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity
import java.util.concurrent.Executors

/** Settings > System > AI: which AI answers, which apps may ask it, and what was sent. */
class MainActivity : CollapsingToolbarBaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(com.android.settingslib.collapsingtoolbar.R.id.content_frame, AiFragment())
                .commit()
        }
    }
}

class AiFragment : PreferenceFragmentCompat() {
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
        val saved = Store.saved(ctx)
        val now = Store.active(ctx)
        preferenceScreen.removeAll()

        group(R.string.group_provider)
        row(R.string.provider_title, getString(R.string.provider_what) + "\n\n" + when {
            now == null -> getString(R.string.provider_off)
            now.kind == Kind.ANTHROPIC -> getString(R.string.provider_anthropic)
            else -> getString(R.string.provider_own, Address.shown(now.base))
        }) { chooseProvider(saved) }
        if (now != null) {
            row(R.string.model_title, now.model.name.ifEmpty { now.model.id }) { changeModel(now) }
            row(R.string.try_title, getString(R.string.try_what), ::tryIt)
        }

        group(R.string.group_assistant)
        row(R.string.ask_title, getString(R.string.ask_what)) {
            startActivity(Intent(ctx, AskActivity::class.java))
        }
        val on = Action.entries.count { Store.mode(ctx, it) != Mode.OFF }
        row(R.string.actions_title, getString(R.string.actions_what) + "\n\n" +
            if (on == 0) getString(R.string.actions_off) else getString(R.string.actions_on, on, Action.entries.size)) {
            startActivity(Intent(ctx, ActionsActivity::class.java))
        }
        row(R.string.default_title, getString(R.string.default_what)) {
            open(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
        }
        row(R.string.power_title, getString(R.string.power_what)) {
            open(Intent("android.settings.ACTION_POWER_MENU_SETTINGS"))
        }
        row(R.string.instructions_title, Store.instructions(ctx), ::changeInstructions)

        group(R.string.group_apps)
        row(R.string.apps_title, getString(R.string.apps_what)) {
            open(Intent(Intent.ACTION_MANAGE_PERMISSION_APPS)
                .putExtra(Intent.EXTRA_PERMISSION_NAME, AiService.PERMISSION))
        }
        val last = SentLog.entries(ctx).firstOrNull()
        row(R.string.log_title, getString(R.string.log_what, SentLog.KEEP_DAYS) + "\n\n" +
            (last?.let { getString(R.string.log_last, DateUtils.getRelativeTimeSpanString(it.time)) }
                ?: getString(R.string.log_empty))) {
            startActivity(Intent(ctx, LogActivity::class.java))
        }
    }

    private fun group(name: Int) {
        preferenceScreen.addPreference(PreferenceCategory(requireContext()).apply { setTitle(name) })
    }

    private fun row(name: Int, text: CharSequence, open: () -> Unit) {
        preferenceScreen.addPreference(Preference(requireContext()).apply {
            setTitle(name)
            summary = text
            isPersistent = false
            setOnPreferenceClickListener { open(); true }
        })
    }

    private fun open(intent: Intent) {
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            toast(R.string.no_page)
        }
    }

    // ------------------------------------------------------------------ Picking a provider

    private fun chooseProvider(saved: Provider?) {
        val ctx = requireContext()
        val on = Store.active(ctx) != null
        val choices = mutableListOf<Pair<String, () -> Unit>>()
        if (saved != null && !on) {
            choices += getString(R.string.choice_again, Address.shown(saved.base)) to {
                Store.setOn(ctx, true)
                rebuild()
            }
        }
        choices += getString(R.string.choice_own) to { askOwn(saved?.takeIf { it.kind == Kind.OPENAI }) }
        choices += getString(R.string.choice_anthropic) to ::askAnthropic
        if (on) choices += getString(R.string.choice_off) to {
            Store.setOn(ctx, false)
            rebuild()
        }
        if (saved != null) choices += getString(R.string.choice_forget) to {
            Store.forget(ctx)
            toast(R.string.forgotten)
            rebuild()
        }
        AlertDialog.Builder(ctx)
            .setTitle(R.string.provider_title)
            .setItems(choices.map { it.first }.toTypedArray()) { _, which -> choices[which].second() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun askOwn(before: Provider?) {
        val address = field(R.string.address_hint, InputType.TYPE_TEXT_VARIATION_URI).apply {
            setText(before?.base.orEmpty())
        }
        val key = field(if (before?.key.isNullOrEmpty()) R.string.key_hint_optional else R.string.key_hint_kept,
            InputType.TYPE_TEXT_VARIATION_PASSWORD)
        form(R.string.choice_own, R.string.own_text, listOf(address, key)) { done ->
            val typed = address.text.toString()
            val base = Address.clean(typed)
            val cleanKey = Wire.cleanKey(key.text.toString())
            when {
                base == null -> address.error =
                    getString(if (Address.needsHttps(typed)) R.string.address_https else R.string.address_bad)
                cleanKey == null -> key.error = getString(R.string.key_bad)
                else -> {
                    // The saved key only ever goes back to the server it belongs to.
                    val same = before != null && Address.shown(before.base) == Address.shown(base) &&
                        before.base.substringBefore("://") == base.substringBefore("://")
                    done(Kind.OPENAI, base, if (cleanKey.isEmpty() && same) before!!.key else cleanKey)
                }
            }
        }
    }

    private fun askAnthropic() {
        val key = field(R.string.key_hint, InputType.TYPE_TEXT_VARIATION_PASSWORD)
        form(R.string.choice_anthropic, R.string.anthropic_text, listOf(key)) { done ->
            val clean = Wire.cleanKey(key.text.toString())
            if (clean.isNullOrEmpty()) key.error = getString(R.string.key_bad)
            else done(Kind.ANTHROPIC, Wire.ANTHROPIC, clean)
        }
    }

    private fun field(hintText: Int, variation: Int) = EditText(requireContext()).apply {
        setHint(hintText)
        isSingleLine = true
        val font = typeface
        // After isSingleLine, which would otherwise show a key's letters.
        inputType = InputType.TYPE_CLASS_TEXT or variation
        // A password field turns to a wide code font, which cuts the hint off.
        typeface = font
        importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
    }

    /** [check] looks at what was typed, and calls what it's given when that can be tried. */
    private fun form(title: Int, text: Int, fields: List<EditText>, check: ((Kind, String, String) -> Unit) -> Unit) {
        val ctx = requireContext()
        val side = (24 * resources.displayMetrics.density).toInt()
        val said = TextView(ctx).apply {
            visibility = View.GONE
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            setPadding(0, side / 2, 0, 0)
        }
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(side, side / 2, side, 0)
            for (f in fields) addView(f)
            addView(said)
        }
        val dialog = AlertDialog.Builder(ctx)
            .setTitle(title)
            .setMessage(text)
            .setView(box)
            .setPositiveButton(R.string.connect, null)
            .setNegativeButton(android.R.string.cancel, null)
            .show()
        val button = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        button.setOnClickListener {
            check { kind, base, key ->
                button.isEnabled = false
                button.setText(R.string.trying)
                said.visibility = View.GONE
                listModels(kind, base, key) { result ->
                    if (!dialog.isShowing) return@listModels
                    if (result is Client.Listed.Found) {
                        dialog.dismiss()
                        pickModel(Provider(kind, result.base, key, Model("", "")), result.models)
                    } else {
                        // Keep what was typed, so only the mistake needs fixing.
                        button.isEnabled = true
                        button.setText(R.string.connect)
                        said.text = problem(result, base)
                        said.visibility = View.VISIBLE
                    }
                }
            }
        }
    }

    private fun listModels(kind: Kind, base: String, key: String, then: (Client.Listed) -> Unit) {
        background.execute {
            val result = Client.models(kind, base, key)
            activity?.runOnUiThread { if (isAdded) then(result) }
        }
    }

    private fun problem(result: Client.Listed, base: String): String = getString(when (result) {
        Client.Listed.KeyRefused -> R.string.problem_key
        Client.Listed.NoConnection -> R.string.problem_connection
        else -> R.string.problem_not_ai
    }, Address.shown(base))

    private fun changeModel(now: Provider) {
        toast(R.string.getting_models)
        listModels(now.kind, now.base, now.key) { result ->
            if (result is Client.Listed.Found) pickModel(now.copy(base = result.base), result.models)
            else Toast.makeText(requireContext(), problem(result, now.base), Toast.LENGTH_LONG).show()
        }
    }

    /** AI only turns on here, once there's a model to answer. */
    private fun pickModel(provider: Provider, models: List<Model>) {
        val ctx = requireContext()
        AlertDialog.Builder(ctx)
            .setTitle(R.string.model_pick)
            .setSingleChoiceItems(models.map { it.name }.toTypedArray(),
                models.indexOfFirst { it.id == provider.model.id }) { dialog, which ->
                dialog.dismiss()
                Store.save(ctx, provider.copy(model = models[which]))
                toast(R.string.saved)
                rebuild()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    // ------------------------------------------------------------------ The rest

    private fun tryIt() {
        val ctx = requireContext()
        val answer = StringBuilder()
        val dialog = AlertDialog.Builder(ctx)
            .setTitle(R.string.try_title)
            .setMessage(R.string.waiting)
            .setPositiveButton(R.string.close, null)
            .show()
        fun show(text: String) = activity?.runOnUiThread { if (dialog.isShowing) dialog.setMessage(text) }
        val job = Engine.ask(ctx, Process.myUid(), ctx.packageName, null,
            listOf(Turn(false, getString(R.string.try_question))), object : Engine.Sink {
                override fun text(piece: String) { answer.append(piece) }
                override fun done(how: Int) { show(getString(R.string.try_works, answer.toString().take(500))) }
                override fun failed(kind: Int, message: String) { show(message) }
            })
        dialog.setOnDismissListener { job.stop(); if (isAdded) rebuild() }
    }

    private fun changeInstructions() {
        val ctx = requireContext()
        val side = (24 * resources.displayMetrics.density).toInt()
        val edit = EditText(ctx).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            maxLines = 8
            setText(Store.instructions(ctx))
        }
        AlertDialog.Builder(ctx)
            .setTitle(R.string.instructions_title)
            .setMessage(R.string.instructions_what)
            .setView(LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(side, 0, side, 0)
                addView(edit)
            })
            .setPositiveButton(R.string.save) { _, _ ->
                Store.setInstructions(ctx, edit.text.toString().trim())
                rebuild()
            }
            .setNeutralButton(R.string.instructions_reset) { _, _ ->
                Store.setInstructions(ctx, null)
                rebuild()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun toast(text: Int) = Toast.makeText(requireContext(), text, Toast.LENGTH_SHORT).show()
}
