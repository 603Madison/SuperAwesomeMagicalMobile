// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.wifi.ScanResult
import android.net.wifi.WifiManager
import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreferenceCompat
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity

class MainActivity : CollapsingToolbarBaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Profiles hold WireGuard private keys: keep them out of screenshots and the recents view.
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(com.android.settingslib.collapsingtoolbar.R.id.content_frame, MainFragment())
                .commit()
        }
    }
}

class MainFragment : PreferenceFragmentCompat() {
    private val openFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importFile(uri)
    }

    private val scanQr = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.getStringExtra(ScanActivity.EXTRA_TEXT)?.let { received(null, it) }
    }

    private val openQrPicture = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) importQrPicture(uri)
    }

    /** Trust and rules can change under the open page, from the notification or the tile. */
    private val watcher = Runnable { activity?.runOnUiThread { if (isResumed) rebuild() } }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        preferenceScreen = preferenceManager.createPreferenceScreen(requireContext())
    }

    override fun onResume() {
        super.onResume()
        SamaNetworkApp.engine.watchers += watcher
        rebuild()
    }

    override fun onPause() {
        SamaNetworkApp.engine.watchers -= watcher
        super.onPause()
    }

    private fun rebuild() {
        val ctx = requireContext()
        val screen = preferenceScreen
        screen.removeAll()

        screen.addPreference(Preference(ctx).apply {
            title = getString(R.string.status_title)
            summary = statusLine(ctx)
            isSelectable = false
        })
        // The escape hatch: no VPN on this network for an hour, or back on now.
        val engine = SamaNetworkApp.engine
        val key = engine.networkKey
        if (engine.pausedUntil() != null) {
            screen.addPreference(Preference(ctx).apply {
                title = getString(R.string.resume_title)
                setOnPreferenceClickListener { engine.resume(); rebuild(); true }
            })
        } else if (key != null && Rules.engineEnabled(ctx) && engine.usesVpnHere()) {
            screen.addPreference(Preference(ctx).apply {
                title = getString(R.string.pause_here_title)
                summary = getString(R.string.pause_here_summary)
                setOnPreferenceClickListener { engine.pauseHere(); rebuild(); true }
            })
        }
        screen.addPreference(SwitchPreferenceCompat(ctx).apply {
            title = getString(R.string.engine_title)
            summary = getString(R.string.engine_summary)
            isPersistent = false
            isChecked = Rules.engineEnabled(ctx)
            setOnPreferenceChangeListener { _, on ->
                Rules.setEngineEnabled(ctx, on as Boolean)
                SamaNetworkApp.engine.apply()
                true
            }
        })

        // WireGuard profiles
        val profiles = PreferenceCategory(ctx).apply { title = getString(R.string.profiles_category) }
        screen.addPreference(profiles)
        val names = Profiles.names(ctx)
        if (names.isEmpty()) {
            profiles.addPreference(Preference(ctx).apply {
                title = getString(R.string.profiles_none)
                isSelectable = false
            })
        }
        for (name in names) {
            profiles.addPreference(Preference(ctx).apply {
                title = name
                summary = if (Tunnels.current == name) getString(R.string.vpn_wireguard_on, name) else null
                setOnPreferenceClickListener {
                    startActivity(Intent(ctx, ProfileActivity::class.java).putExtra(ProfileActivity.EXTRA_NAME, name))
                    true
                }
            })
        }
        profiles.addPreference(Preference(ctx).apply {
            title = getString(R.string.profile_add)
            setIcon(R.drawable.ic_add)
            setOnPreferenceClickListener { askHowToAdd(false); true }
        })

        // One code or file for everything on someone's own servers (D93).
        screen.addPreference(Preference(ctx).apply {
            title = getString(R.string.homelab_title)
            summary = getString(R.string.homelab_summary)
            setOnPreferenceClickListener { askHowToAdd(true); true }
        })

        // Rules
        val rules = PreferenceCategory(ctx).apply { title = getString(R.string.rules_category) }
        screen.addPreference(rules)
        rules.addPreference(rulePreference(ctx, Rules.MOBILE, getString(R.string.rule_mobile), null))
        // With two or more SIMs, each can have its own rule; otherwise it follows Mobile data.
        val sims = SamaNetworkApp.engine.sims()
        if (sims.size >= 2) {
            for ((id, name) in sims) {
                rules.addPreference(rulePreference(ctx, Rules.simKey(id),
                    getString(R.string.rule_mobile_sim, name), null, getString(R.string.rule_same_mobile)))
            }
        }
        rules.addPreference(rulePreference(ctx, Rules.ROAMING, getString(R.string.rule_roaming), null,
            getString(R.string.rule_same_mobile)))
        rules.addPreference(rulePreference(ctx, Rules.WIFI_DEFAULT,
            getString(R.string.rule_wifi_default), getString(R.string.rule_wifi_default_summary)))
        rules.addPreference(SwitchPreferenceCompat(ctx).apply {
            title = getString(R.string.kill_switch_title)
            summary = getString(R.string.kill_switch_summary)
            isPersistent = false
            isChecked = Rules.killSwitch(ctx)
            setOnPreferenceChangeListener { _, on ->
                Rules.setKillSwitch(ctx, on as Boolean)
                SamaNetworkApp.engine.apply()
                true
            }
        })

        // Trusted networks (D92) and other Wi-Fi with its own rule, and + to add one.
        val exceptions = PreferenceCategory(ctx).apply { title = getString(R.string.exceptions_category) }
        screen.addPreference(exceptions)
        val saved = WifiNetworks.saved(ctx)
        for (network in saved.filter { listed(ctx, it) }) {
            val rule = RuleChoices.label(ctx, Rules.forNetwork(ctx, network.key))
            exceptions.addPreference(Preference(ctx).apply {
                title = displayName(network)
                summary = if (!Trust.marked(ctx, network.key, network.open)) rule
                else if (network.key == engine.networkKey && engine.trust.unproven) getString(TrustText.long(engine.trust))
                else getString(R.string.trusted_with_rule, rule)
                setOnPreferenceClickListener { open(network); true }
            })
        }
        exceptions.addPreference(Preference(ctx).apply {
            title = getString(R.string.exception_add)
            setIcon(R.drawable.ic_add)
            setOnPreferenceClickListener { askForException(); true }
        })
        exceptions.addPreference(SwitchPreferenceCompat(ctx).apply {
            title = getString(R.string.mac_follows_title)
            summary = getString(R.string.mac_follows_summary)
            isPersistent = false
            isChecked = Trust.macFollows(ctx)
            setOnPreferenceChangeListener { _, on ->
                Trust.setMacFollows(ctx, on as Boolean)
                engine.trustChanged()
                true
            }
        })
        exceptions.addPreference(Preference(ctx).apply {
            summary = getString(R.string.rules_footer)
            isSelectable = false
        })

        // Free Wi-Fi spots (D79): open Wi-Fi joined and signed in to by itself, to save data.
        // One main switch, Passpoint-style; each spot can be skipped.
        val spots = PreferenceCategory(ctx).apply { title = getString(R.string.spots_category) }
        screen.addPreference(spots)
        val auto = Spots.auto(ctx)
        spots.addPreference(SwitchPreferenceCompat(ctx).apply {
            title = getString(R.string.spots_auto_title)
            summary = getString(R.string.spots_auto_summary)
            isChecked = auto
            isPersistent = false
            setOnPreferenceChangeListener { _, on ->
                if (on as Boolean && !Spots.consented(ctx)) {
                    askSpotConsent()
                    false
                } else {
                    Spots.setAuto(ctx, on)
                    rebuild()
                    true
                }
            }
        })
        if (auto) {
            spots.addPreference(SwitchPreferenceCompat(ctx).apply {
                title = getString(R.string.spots_any_title)
                summary = getString(R.string.spots_any_summary)
                isChecked = Spots.anyOpen(ctx)
                isPersistent = false
                setOnPreferenceChangeListener { _, on ->
                    if (on as Boolean) {
                        askAnyOpen()
                        false
                    } else {
                        Spots.setAnyOpen(ctx, false)
                        true
                    }
                }
            })
            for (spot in Spots.all(ctx)) {
                spots.addPreference(SwitchPreferenceCompat(ctx).apply {
                    title = spot.name
                    summary = Spots.lastResult(ctx, spot)
                        ?: if (spot.builtIn) spot.ssids.joinToString(", ") else getString(R.string.spot_custom_summary)
                    isChecked = !Spots.skipped(ctx, spot)
                    isPersistent = false
                    setOnPreferenceChangeListener { _, on ->
                        Spots.setSkipped(ctx, spot, !(on as Boolean))
                        true
                    }
                })
            }
            spots.addPreference(Preference(ctx).apply {
                title = getString(R.string.spot_add)
                setIcon(R.drawable.ic_add)
                setOnPreferenceClickListener { askForSpot(); true }
            })
            if (Spots.all(ctx).any { !it.builtIn }) {
                spots.addPreference(Preference(ctx).apply {
                    title = getString(R.string.spot_remove)
                    setOnPreferenceClickListener { askToRemoveSpot(); true }
                })
            }
        }
        spots.addPreference(Preference(ctx).apply {
            summary = getString(R.string.spots_footer)
            isSelectable = false
        })
    }

    /** The first switch-on: say plainly what it does, and switch on only on Yes. */
    private fun askSpotConsent() {
        val ctx = requireContext()
        AlertDialog.Builder(ctx)
            .setTitle(R.string.spot_consent_title)
            .setMessage(R.string.spot_consent_text)
            .setPositiveButton(R.string.spot_consent_yes) { _, _ ->
                Spots.setConsented(ctx)
                Spots.setAuto(ctx, true)
                rebuild()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    /** "Also try other open Wi-Fi": its own warning every time it's switched on. */
    private fun askAnyOpen() {
        val ctx = requireContext()
        AlertDialog.Builder(ctx)
            .setTitle(R.string.spots_any_title)
            .setMessage(R.string.spots_any_warning)
            .setPositiveButton(R.string.spot_consent_yes) { _, _ ->
                Spots.setAnyOpen(ctx, true)
                rebuild()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    /** Lists the open Wi-Fi networks nearby (and saved), strongest first, to make one a spot. */
    @Suppress("DEPRECATION")
    private fun askForSpot() {
        val ctx = requireContext()
        val wifi = ctx.getSystemService(WifiManager::class.java)
        val known = Spots.all(ctx).flatMap { it.ssids }.toSet()
        val nearby = wifi?.scanResults.orEmpty()
            .filter { isOpen(it) && !it.SSID.isNullOrBlank() }
            .sortedByDescending { it.level }
            .map { it.SSID }
        val saved = WifiNetworks.saved(ctx).filter { it.open }.map { it.name }
        val names = (nearby + saved).distinct().filterNot { it in known }
        if (names.isEmpty()) return toast(getString(R.string.spot_none_nearby))
        AlertDialog.Builder(ctx)
            .setTitle(R.string.spot_pick)
            .setItems(names.toTypedArray()) { _, which ->
                Spots.add(ctx, names[which])
                rebuild()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun askToRemoveSpot() {
        val ctx = requireContext()
        val custom = Spots.all(ctx).filterNot { it.builtIn }
        AlertDialog.Builder(ctx)
            .setTitle(R.string.spot_remove)
            .setItems(custom.map { it.name }.toTypedArray()) { _, which ->
                Spots.remove(ctx, custom[which])
                rebuild()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    /** No password: plain open networks and Wi-Fi's "enhanced open" (OWE). */
    private fun isOpen(r: ScanResult): Boolean {
        val c = r.capabilities ?: return false
        return !Regex("WEP|WPA|RSN|SAE|EAP|PSK").containsMatchIn(c.replace("OWE", ""))
    }

    private fun displayName(network: SavedWifi) =
        if (network.open) getString(R.string.wifi_open_name, network.name) else network.name

    private fun listed(ctx: Context, network: SavedWifi) =
        Rules.hasOwnRule(ctx, network.key) || Trust.marked(ctx, network.key, network.open)

    /** A network with a password has its own page; one without can't be trusted, only have a rule. */
    private fun open(network: SavedWifi) {
        if (network.open) chooseException(network, isNew = false)
        else startActivity(NetworkActivity.intent(requireContext(), network))
    }

    /** Lists the saved networks that aren't in the list yet. */
    private fun askForException() {
        val ctx = requireContext()
        val saved = WifiNetworks.saved(ctx)
        val candidates = saved.filterNot { listed(ctx, it) }
        if (candidates.isEmpty()) {
            return toast(getString(if (saved.isEmpty()) R.string.exception_no_networks else R.string.exception_all_done))
        }
        AlertDialog.Builder(ctx)
            .setTitle(R.string.exception_pick_network)
            .setItems(candidates.map { displayName(it) }.toTypedArray()) { _, which ->
                val network = candidates[which]
                if (network.open) {
                    chooseException(network, isNew = true)
                } else {
                    Trust.setTrusted(ctx, network.key, true)
                    SamaNetworkApp.engine.trustChanged()
                    open(network)
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    /** Picks the rule for one Wi-Fi network without a password, or removes it. */
    private fun chooseException(network: SavedWifi, isNew: Boolean) {
        val ctx = requireContext()
        val choices = RuleChoices.all(ctx)
        // A new exception suggests the first rule that differs from Wi-Fi's (usually No VPN).
        val wifiRule = Rules.get(ctx, Rules.WIFI_DEFAULT)
        val selected = if (isNew) {
            choices.indexOfFirst { it.first != wifiRule }
        } else {
            choices.indexOfFirst { it.first == Rules.get(ctx, network.key) }
        }
        AlertDialog.Builder(ctx)
            .setTitle(displayName(network))
            .setSingleChoiceItems(choices.map { it.second }.toTypedArray(), selected) { d, which ->
                Rules.set(ctx, network.key, choices[which].first)
                SamaNetworkApp.engine.apply()
                d.dismiss()
                rebuild()
            }
            .apply {
                if (!isNew) {
                    setNeutralButton(R.string.exception_remove) { _, _ ->
                        Rules.set(ctx, network.key, null)
                        SamaNetworkApp.engine.apply()
                        rebuild()
                    }
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun statusLine(ctx: Context): String {
        val engine = SamaNetworkApp.engine
        val network = engine.networkLabel ?: return getString(R.string.status_no_network)
        val paused = engine.pausedUntil()
        val vpn = when {
            paused != null -> getString(R.string.vpn_paused_until,
                android.text.format.DateFormat.getTimeFormat(ctx).format(java.util.Date(paused)))
            engine.signInNetwork != null -> getString(R.string.tile_paused)
            Tunnels.lastError != null -> getString(R.string.vpn_failed, Tunnels.lastError)
            engine.unreachable -> getString(R.string.vpn_unreachable, Tunnels.current ?: "")
            Tunnels.current != null -> getString(R.string.vpn_wireguard_on, Tunnels.current)
            engine.alwaysOnPackage() != null -> RuleChoices.appLabel(ctx, engine.alwaysOnPackage()!!)
            else -> getString(R.string.vpn_off)
        }
        return getString(R.string.status_line, network, vpn)
    }

    /**
     * A row that shows a network's rule and lets the person pick another. [unset] is for networks
     * that follow mobile data's rule until they have their own: what to call that choice.
     */
    private fun rulePreference(ctx: Context, key: String, title: String, extra: String?, unset: String? = null) =
        Preference(ctx).apply {
            this.title = title
            val own = unset == null || Rules.hasOwnRule(ctx, key)
            val current = if (own) Rules.get(ctx, key) else null
            summary = listOfNotNull(current?.let { RuleChoices.label(ctx, it) } ?: unset, extra).joinToString("\n")
            setOnPreferenceClickListener {
                RuleChoices.ask(ctx, title, current, unset) { picked ->
                    Rules.set(ctx, key, picked)
                    SamaNetworkApp.engine.apply()
                    rebuild()
                }
                true
            }
        }

    /** A homelab profile gets its own page; anything else has to be a WireGuard config. */
    private fun received(name: String?, text: String) {
        if (HomelabProfile.looksLikeOne(text)) startActivity(HomelabActivity.intent(requireContext(), text))
        else askForProfile(name, text)
    }

    private fun askHowToAdd(homelab: Boolean) {
        val ctx = requireContext()
        val options = arrayOf(
            getString(R.string.profile_add_qr),
            getString(R.string.profile_add_qr_picture),
            getString(if (homelab) R.string.homelab_paste else R.string.profile_add_paste),
            getString(if (homelab) R.string.homelab_file else R.string.profile_add_file),
        )
        AlertDialog.Builder(ctx)
            .setTitle(if (homelab) R.string.homelab_title else R.string.profile_add)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> scanQr.launch(Intent(ctx, ScanActivity::class.java))
                    1 -> openQrPicture.launch("image/*")
                    2 -> if (homelab) askForHomelab() else askForProfile(null, "")
                    else -> openFile.launch(arrayOf("*/*"))
                }
            }
            .show()
    }

    private fun importQrPicture(uri: Uri) {
        val ctx = requireContext()
        val text = try {
            QrCodes.decode(ctx, uri)
        } catch (e: Exception) {
            null
        }
        when {
            text == null -> toast(getString(R.string.qr_none))
            HomelabProfile.looksLikeOne(text) || Profiles.problem(text) == null -> received(null, text)
            else -> toast(getString(R.string.scan_not_wireguard))
        }
    }

    private fun importFile(uri: Uri) {
        val ctx = requireContext()
        // A WireGuard config is a few hundred bytes. Read at most 64 KB, so a huge file can't run
        // the persistent process (which also runs the network rules) out of memory.
        val bytes = try {
            ctx.contentResolver.openInputStream(uri)?.use { it.readNBytes(MAX_IMPORT + 1) } ?: return
        } catch (e: Exception) {
            return toast(getString(R.string.scan_not_wireguard))
        }
        if (bytes.size > MAX_IMPORT) return toast(getString(R.string.scan_not_wireguard))
        val text = bytes.decodeToString()
        val suggested = (uri.lastPathSegment ?: "").substringAfterLast('/').substringAfterLast(':')
            .removeSuffix(".conf").filter { it.isLetterOrDigit() || it in "_=+.-" }.take(15)
        received(suggested, text)
    }

    private fun askForHomelab() {
        val ctx = requireContext()
        val field = EditText(ctx).apply {
            minLines = 6
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        }
        AlertDialog.Builder(ctx)
            .setTitle(R.string.homelab_title)
            .setView(field)
            .setPositiveButton(R.string.homelab_next) { _, _ ->
                val text = field.text.toString()
                if (HomelabProfile.looksLikeOne(text)) received(null, text)
                else toast(getString(R.string.homelab_broken))
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    /** Asks for a name (and the config text, when pasting), checks both, then saves. */
    private fun askForProfile(name: String?, text: String) {
        val ctx = requireContext()
        val nameField = EditText(ctx).apply {
            hint = getString(R.string.profile_name_hint)
            setText(name ?: "")
            inputType = InputType.TYPE_CLASS_TEXT
        }
        val configField = EditText(ctx).apply {
            setText(text)
            minLines = 6
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        }
        val pad = (20 * ctx.resources.displayMetrics.density).toInt()
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, 0)
            addView(nameField)
            addView(configField)
        }
        AlertDialog.Builder(ctx)
            .setTitle(R.string.profile_add)
            .setView(layout)
            .setPositiveButton(R.string.save) { _, _ ->
                val n = nameField.text.toString().trim()
                val t = configField.text.toString()
                val problem = Profiles.problem(t)
                when {
                    !Profiles.isValidName(n) -> toast(getString(R.string.profile_name_invalid))
                    Profiles.exists(ctx, n) -> toast(getString(R.string.profile_exists))
                    problem != null -> toast(getString(R.string.profile_config_invalid, problem))
                    else -> {
                        Profiles.save(ctx, n, t)
                        // Wi-Fi uses the VPN by default: the first profile becomes Wi-Fi's rule,
                        // unless the person has already picked one (No VPN included).
                        if (!Rules.hasOwnRule(ctx, Rules.WIFI_DEFAULT)) {
                            Rules.set(ctx, Rules.WIFI_DEFAULT, "wg:$n")
                            toast(getString(R.string.wifi_uses_new_profile, n))
                        }
                        SamaNetworkApp.engine.apply()
                        rebuild()
                    }
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun toast(message: String) =
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()

    private companion object {
        const val MAX_IMPORT = 64 * 1024
    }
}
