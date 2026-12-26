// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.Toast
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreferenceCompat
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity

/** One saved Wi-Fi network: whether it's trusted, how it proves it's the real one, and its VPN (D92). */
class NetworkActivity : CollapsingToolbarBaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val networkKey = intent.getStringExtra(EXTRA_KEY) ?: return finish()
        title = intent.getStringExtra(EXTRA_NAME)
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(com.android.settingslib.collapsingtoolbar.R.id.content_frame,
                    NetworkFragment().apply { arguments = Bundle().apply { putString(EXTRA_KEY, networkKey) } })
                .commit()
        }
    }

    companion object {
        const val EXTRA_KEY = "key"
        const val EXTRA_NAME = "name"

        fun intent(context: Context, network: SavedWifi): Intent =
            Intent(context, NetworkActivity::class.java)
                .putExtra(EXTRA_KEY, network.key).putExtra(EXTRA_NAME, network.name)
    }
}

class NetworkFragment : PreferenceFragmentCompat() {
    // Not "key": inside a Preference that name means the preference's own key.
    private val networkKey get() = requireArguments().getString(NetworkActivity.EXTRA_KEY)!!
    private val engine get() = SamaNetworkApp.engine
    private var status: Preference? = null

    /** The home check answers a moment later: keep the status line in step. */
    private val watcher = Runnable { activity?.runOnUiThread { if (isResumed) showStatus() } }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        preferenceScreen = preferenceManager.createPreferenceScreen(requireContext())
    }

    override fun onResume() {
        super.onResume()
        engine.watchers += watcher
        rebuild()
    }

    override fun onPause() {
        engine.watchers -= watcher
        super.onPause()
    }

    private val here get() = engine.networkKey == networkKey

    private fun showStatus() {
        status?.summary = getString(if (here) TrustText.long(engine.trust) else R.string.trust_state_away)
    }

    private fun changed() {
        engine.trustChanged()
        rebuild()
    }

    private fun rebuild() {
        val ctx = requireContext()
        // Forgotten in Settings meanwhile.
        val network = WifiNetworks.saved(ctx).firstOrNull { it.key == networkKey } ?: return requireActivity().finish()
        val marked = Trust.marked(ctx, networkKey, network.open)
        val trust = Trust.get(ctx, networkKey)
        val screen = preferenceScreen
        screen.removeAll()

        status = Preference(ctx).apply {
            title = getString(R.string.status_title)
            isSelectable = false
        }
        screen.addPreference(status!!)
        showStatus()

        screen.addPreference(SwitchPreferenceCompat(ctx).apply {
            title = getString(R.string.trust_title)
            summary = getString(R.string.trust_summary)
            isPersistent = false
            isChecked = marked
            setOnPreferenceChangeListener { _, on ->
                Trust.setTrusted(ctx, networkKey, on as Boolean)
                changed()
                true
            }
        })

        val rule = Rules.forNetwork(ctx, networkKey)
        screen.addPreference(Preference(ctx).apply {
            title = getString(R.string.trust_vpn_title)
            summary = if (Rules.hasOwnRule(ctx, networkKey)) RuleChoices.label(ctx, rule)
            else getString(R.string.trust_vpn_same, RuleChoices.label(ctx, rule))
            setOnPreferenceClickListener {
                RuleChoices.ask(ctx, getString(R.string.trust_vpn_title),
                    if (Rules.hasOwnRule(ctx, networkKey)) rule else null, getString(R.string.rule_same_wifi)) { picked ->
                    // Changing the VPN doesn't change whether the network is trusted.
                    Trust.update(ctx, networkKey) { it.copy(trusted = marked) }
                    Rules.set(ctx, networkKey, picked)
                    changed()
                }
                true
            }
        })
        // Only for a trusted network that keeps its VPN; everywhere else the main switch decides.
        if (marked && rule != Rules.NONE && Rules.killSwitch(ctx)) {
            screen.addPreference(SwitchPreferenceCompat(ctx).apply {
                title = getString(R.string.kill_switch_title)
                summary = getString(R.string.trust_kill_switch_summary)
                isPersistent = false
                isChecked = trust.killSwitch
                setOnPreferenceChangeListener { _, on ->
                    Trust.update(ctx, networkKey) { it.copy(killSwitch = on as Boolean) }
                    changed()
                    true
                }
            })
        }

        if (marked) {
            screen.addPreference(Preference(ctx).apply {
                title = getString(R.string.trust_dns_title)
                summary = when (trust.dns) {
                    null -> getString(R.string.trust_dns_same)
                    NetworkTrust.DNS_OFF -> getString(R.string.trust_dns_network)
                    else -> trust.dns
                }
                setOnPreferenceClickListener { askDns(trust.dns); true }
            })

            val proof = PreferenceCategory(ctx).apply { title = getString(R.string.trust_proof_category) }
            screen.addPreference(proof)
            proof.addPreference(Preference(ctx).apply {
                title = getString(R.string.home_check_title)
                summary = trust.home?.let { getString(R.string.home_check_on, it.address) }
                    ?: getString(R.string.home_check_off)
                setOnPreferenceClickListener {
                    if (trust.home == null) askHomeAddress("") else showHome(trust.home)
                    true
                }
            })
            // With a home check, the router doesn't matter: the check is stronger.
            if (trust.home == null) {
                proof.addPreference(SwitchPreferenceCompat(ctx).apply {
                    title = getString(R.string.pin_routers_title)
                    summary = if (trust.pinRouters && trust.routers.isNotEmpty()) {
                        resources.getQuantityString(R.plurals.pin_routers_count, trust.routers.size, trust.routers.size)
                    } else {
                        getString(R.string.pin_routers_summary)
                    }
                    isPersistent = false
                    isChecked = trust.pinRouters
                    setOnPreferenceChangeListener { _, on ->
                        val now = if (here) engine.router else null
                        Trust.update(ctx, networkKey) {
                            // Switching it on starts fresh, with the router in use now.
                            if (on as Boolean) it.copy(pinRouters = true, routers = setOfNotNull(now))
                            else it.copy(pinRouters = false)
                        }
                        if (on as Boolean && now == null) toast(getString(R.string.pin_routers_later))
                        changed()
                        true
                    }
                })
            }
            proof.addPreference(Preference(ctx).apply {
                summary = getString(R.string.trust_proof_footer)
                isSelectable = false
            })
        }

        screen.addPreference(Preference(ctx).apply {
            title = getString(R.string.trust_remove)
            summary = getString(R.string.trust_remove_summary)
            setOnPreferenceClickListener {
                Trust.forget(ctx, networkKey)
                Rules.set(ctx, networkKey, null)
                engine.trustChanged()
                requireActivity().finish()
                true
            }
        })
    }

    private fun askDns(current: String?) {
        val ctx = requireContext()
        val choices = arrayOf(getString(R.string.trust_dns_same), getString(R.string.trust_dns_network),
            getString(R.string.trust_dns_provider))
        val selected = when (current) { null -> 0; NetworkTrust.DNS_OFF -> 1; else -> 2 }
        AlertDialog.Builder(ctx)
            .setTitle(R.string.trust_dns_title)
            .setSingleChoiceItems(choices, selected) { d, which ->
                d.dismiss()
                when (which) {
                    0 -> setDns(null)
                    1 -> setDns(NetworkTrust.DNS_OFF)
                    else -> askText(R.string.trust_dns_provider, R.string.trust_dns_hint, null,
                        current?.takeIf { it != NetworkTrust.DNS_OFF } ?: "") { text ->
                        val host = text.trim().lowercase()
                        if (HOST_NAME.matches(host)) setDns(host) else toast(getString(R.string.trust_dns_invalid))
                    }
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun setDns(dns: String?) {
        Trust.update(requireContext(), networkKey) { it.copy(dns = dns) }
        changed()
    }

    private fun showHome(home: HomeServer) {
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.home_check_title)
            .setMessage(getString(R.string.home_check_details, home.address, readable(home.pin)))
            .setPositiveButton(R.string.home_check_again) { _, _ -> askHomeAddress(home.address) }
            .setNeutralButton(R.string.home_check_remove) { _, _ ->
                Trust.update(requireContext(), networkKey) { it.copy(home = null) }
                changed()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    /** Setting it up needs the real network: that's when the server can be asked who it is. */
    private fun askHomeAddress(address: String) {
        if (!here) return toast(getString(R.string.home_check_be_there))
        askText(R.string.home_check_title, R.string.home_check_hint, R.string.home_check_explain, address) { text ->
            val (host, port) = HomeServer.parse(text) ?: return@askText toast(getString(R.string.home_check_invalid))
            val network = engine.network
            if (!here || network == null) return@askText toast(getString(R.string.home_check_be_there))
            toast(getString(R.string.home_check_asking))
            HomeCheck.ask(network, host, port) { result ->
                activity?.runOnUiThread { if (isResumed) homeAnswered(host, port, result) }
            }
        }
    }

    private fun homeAnswered(host: String, port: Int, result: HomeCheck.Result) {
        val ctx = requireContext()
        when (result) {
            is HomeCheck.Result.NoAnswer -> message(getString(R.string.home_check_no_answer, host))
            is HomeCheck.Result.NotLocal -> message(getString(R.string.home_check_not_local, host))
            is HomeCheck.Result.Answered -> AlertDialog.Builder(ctx)
                .setTitle(R.string.home_check_found)
                .setMessage(getString(R.string.home_check_confirm, result.owner, result.address, readable(result.pin)))
                .setPositiveButton(R.string.home_check_use) { _, _ ->
                    Trust.update(ctx, networkKey) { it.copy(home = HomeServer(host, port, result.pin)) }
                    changed()
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
    }

    /** A fingerprint in groups of four, so two can be compared by eye. */
    private fun readable(pin: String) = java.util.Base64.getDecoder().decode(pin)
        .joinToString("") { "%02x".format(it) }.chunked(4).joinToString(" ")

    private fun askText(title: Int, hint: Int, explain: Int?, text: String, done: (String) -> Unit) {
        val ctx = requireContext()
        val field = EditText(ctx).apply {
            this.hint = getString(hint)
            setText(text)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        }
        val pad = (20 * ctx.resources.displayMetrics.density).toInt()
        AlertDialog.Builder(ctx)
            .setTitle(title)
            .apply { if (explain != null) setMessage(explain) }
            .setView(FrameLayout(ctx).apply { setPadding(pad, pad / 2, pad, 0); addView(field) })
            .setPositiveButton(R.string.save) { _, _ -> done(field.text.toString()) }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun message(text: String) {
        AlertDialog.Builder(requireContext()).setMessage(text).setPositiveButton(android.R.string.ok, null).show()
    }

    private fun toast(message: String) =
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()

    private companion object {
        val HOST_NAME = Regex("[a-z0-9]([a-z0-9-]*[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+")
    }
}
