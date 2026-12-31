// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.wifi.WifiConfiguration
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.WindowManager
import android.widget.Toast
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceGroup
import androidx.preference.PreferenceScreen
import androidx.preference.SwitchPreferenceCompat
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity
import org.superawesomemagical.servers.Choices

/** Shows what a homelab profile (D93) would change, one switch for each thing, then does it. */
class HomelabActivity : CollapsingToolbarBaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The profile holds a VPN key and maybe a Wi-Fi password.
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        title = getString(R.string.homelab_title)
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(com.android.settingslib.collapsingtoolbar.R.id.content_frame, HomelabFragment())
                .commit()
        }
    }

    companion object {
        private const val EXTRA_TEXT = "text"
        fun intent(context: Context, text: String): Intent =
            Intent(context, HomelabActivity::class.java).putExtra(EXTRA_TEXT, text)
        fun text(intent: Intent) = intent.getStringExtra(EXTRA_TEXT) ?: ""
    }
}

class HomelabFragment : PreferenceFragmentCompat() {
    /**
     * One change. [needs] is another change's id that has to be on too. [blocked] is why it can't
     * be done now (or needn't be). [run] says whether it worked.
     */
    private class Change(
        val id: String,
        val title: String,
        val summary: String,
        val needs: String? = null,
        val blocked: String? = null,
        val run: () -> Boolean,
    )

    private var off = mutableSetOf<String>()
    /** After "Set up": the ids that worked and the ones that didn't. */
    private var done: List<String>? = null
    private var failed = emptyList<String>()

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        preferenceScreen = preferenceManager.createPreferenceScreen(requireContext())
        savedInstanceState?.let {
            off = it.getStringArrayList("off").orEmpty().toMutableSet()
            done = it.getStringArrayList("done")
            failed = it.getStringArrayList("failed").orEmpty()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArrayList("off", ArrayList(off))
        done?.let { outState.putStringArrayList("done", ArrayList(it)) }
        outState.putStringArrayList("failed", ArrayList(failed))
    }

    override fun onResume() {
        super.onResume()
        rebuild()
    }

    private fun rebuild() {
        val ctx = requireContext()
        val screen = preferenceScreen
        screen.removeAll()
        val profile = try {
            HomelabProfile.parse(HomelabActivity.text(requireActivity().intent)) { Profiles.problem(it) == null }
        } catch (e: HomelabProfile.NewerVersion) {
            return note(screen, getString(R.string.homelab_newer))
        } catch (e: HomelabProfile.NotAProfile) {
            return note(screen, getString(R.string.homelab_broken))
        }
        val changes = changes(ctx, profile)
        if (done == null) preview(ctx, screen, profile, changes) else results(ctx, screen, changes)
        byHand(ctx, screen, profile)
        if (profile.problems.isNotEmpty() || profile.unknown.isNotEmpty()) {
            val skipped = category(screen, R.string.homelab_skipped)
            profile.problems.forEach {
                note(skipped, getString(R.string.homelab_skipped_problem, getString(label(it))))
            }
            profile.unknown.forEach { note(skipped, getString(R.string.homelab_skipped_unknown, it)) }
        }
    }

    private fun preview(ctx: Context, screen: PreferenceScreen,
                        profile: HomelabProfile, changes: List<Change>) {
        note(screen, getString(R.string.homelab_warning), profile.name.ifEmpty { null })
        if (changes.isEmpty()) return note(screen, getString(R.string.homelab_nothing))
        val list = category(screen, R.string.homelab_changes)
        for (c in changes) {
            val needsMissing = c.needs != null && !wanted(changes, c.needs)
            list.addPreference(SwitchPreferenceCompat(ctx).apply {
                title = c.title
                summary = c.blocked ?: c.summary
                isPersistent = false
                isEnabled = c.blocked == null && !needsMissing
                isChecked = wanted(changes, c.id)
                setOnPreferenceChangeListener { _, on ->
                    if (on as Boolean) off -= c.id else off += c.id
                    // Rebuilt after this tap is finished: other switches may depend on it.
                    listView.post { if (isAdded) rebuild() }
                    true
                }
            })
        }
        val count = changes.count { wanted(changes, it.id) }
        screen.addPreference(Preference(ctx).apply {
            title = resources.getQuantityString(R.plurals.homelab_apply, count, count)
            summary = getString(R.string.homelab_apply_summary)
            isEnabled = count > 0
            setOnPreferenceClickListener { apply(ctx, changes); true }
        })
    }

    private fun wanted(changes: List<Change>, id: String): Boolean {
        val c = changes.firstOrNull { it.id == id } ?: return false
        if (c.blocked != null) return false
        return id !in off && (c.needs == null || wanted(changes, c.needs))
    }

    private fun apply(ctx: Context, changes: List<Change>) {
        if (done != null) return
        val ok = mutableListOf<String>()
        val bad = mutableListOf<String>()
        for (c in changes.filter { wanted(changes, it.id) }) {
            val worked = (c.needs == null || c.needs in ok) && try {
                c.run()
            } catch (e: RuntimeException) {
                Log.w(TAG, "Couldn't set up ${c.id}", e)
                false
            }
            if (worked) ok += c.id else bad += c.id
        }
        done = ok
        failed = bad
        SamaNetworkApp.engine.savedNetworksChanged()
        SamaNetworkApp.engine.trustChanged()
        SamaNetworkApp.engine.apply()
        rebuild()
        listView.scrollToPosition(0)
    }

    private fun results(ctx: Context, screen: PreferenceScreen, changes: List<Change>) {
        val list = category(screen, R.string.homelab_done)
        for (id in done.orEmpty() + failed) {
            val change = changes.firstOrNull { it.id == id } ?: continue
            note(list, getString(if (id in failed) R.string.homelab_failed else R.string.homelab_worked), change.title)
        }
        screen.addPreference(Preference(ctx).apply {
            title = getString(R.string.homelab_close)
            setOnPreferenceClickListener { requireActivity().finish(); true }
        })
    }

    private fun byHand(ctx: Context, screen: PreferenceScreen, profile: HomelabProfile) {
        if (profile.byHand.isEmpty()) return
        val list = category(screen, R.string.homelab_by_hand)
        for ((part, address) in profile.byHand) {
            // DAVx5 opens davx5://server/path as "add this account".
            val open = if (part == HomelabPart.CALENDAR && address.startsWith("https://")) {
                Intent(Intent.ACTION_VIEW, Uri.parse("davx5://" + address.removePrefix("https://")))
                    .takeIf { it.resolveActivity(ctx.packageManager) != null }
            } else null
            list.addPreference(Preference(ctx).apply {
                title = getString(label(part))
                summary = address + "\n" +
                    getString(if (open != null) R.string.homelab_open else hint(part))
                setOnPreferenceClickListener {
                    if (open != null) startActivity(open) else copy(ctx, address)
                    true
                }
            })
        }
    }

    private fun copy(ctx: Context, address: String) {
        ctx.getSystemService(ClipboardManager::class.java)
            ?.setPrimaryClip(ClipData.newPlainText(getString(R.string.homelab_title), address))
        Toast.makeText(ctx, R.string.homelab_copied, Toast.LENGTH_SHORT).show()
    }

    // ------------------------------------------------------------------ The changes

    private fun changes(ctx: Context, p: HomelabProfile): List<Change> = buildList {
        p.vpn?.let { vpn ->
            val same = Profiles.text(ctx, vpn.name)?.trim() == vpn.config.trim()
            add(Change("vpn", getString(R.string.homelab_vpn, vpn.name),
                getString(if (Profiles.exists(ctx, vpn.name)) R.string.homelab_vpn_replace else R.string.homelab_vpn_new,
                    endpoint(vpn.config))) {
                if (!same) {
                    Profiles.save(ctx, vpn.name, vpn.config)
                    // In use right now: bring it up again with the new config.
                    if (Tunnels.current == vpn.name) Tunnels.up(ctx, vpn.name)
                }
                true
            })
            if (vpn.forWifi) add(rule(ctx, "vpn_wifi", Rules.WIFI_DEFAULT, R.string.homelab_vpn_wifi, vpn.name))
            if (vpn.forMobile) add(rule(ctx, "vpn_mobile", Rules.MOBILE, R.string.homelab_vpn_mobile, vpn.name))
        }
        // Before the Wi-Fi network: trusting it may swap Private DNS, and has to put this one back.
        p.privateDns?.let { host ->
            add(Change("private_dns", getString(R.string.homelab_private_dns),
                nowAndNew(privateDns(ctx), host) + "\n" + getString(R.string.homelab_private_dns_note)) {
                val cr = ctx.contentResolver
                Settings.Global.putString(cr, "private_dns_specifier", host) &&
                    Settings.Global.putString(cr, "private_dns_mode", "hostname")
            })
        }
        p.networkCheck?.let { server ->
            add(Change("network_check", getString(R.string.homelab_network_check),
                nowAndNew(kind(Choices.check(ctx), Choices.checkServer(ctx)), server)) {
                Choices.setCheck(ctx, server)
                true
            })
        }
        p.time?.let { server ->
            add(Change("time", getString(R.string.homelab_time),
                nowAndNew(kind(Choices.time(ctx), Choices.timeServer(ctx)), server)) {
                Choices.setTime(ctx, server)
                true
            })
        }
        p.location?.let { server ->
            add(Change("location", getString(R.string.homelab_location),
                nowAndNew(kind(Choices.location(ctx), Choices.locationServer(ctx)), server) + "\n" +
                    getString(R.string.homelab_location_note)) {
                Choices.setLocation(ctx, server)
                true
            })
        }
        p.updates?.let { server ->
            add(Change("updates", getString(R.string.homelab_updates),
                nowAndNew(kind(Choices.updates(ctx), Choices.updateServer(ctx)), server) + "\n" +
                    getString(R.string.homelab_updates_note)) {
                Choices.setUpdateServer(ctx, server)
                true
            })
        }
        p.wifi?.let { add(trustWifi(ctx, it)) }
    }

    private fun rule(ctx: Context, id: String, key: String, title: Int, vpn: String): Change =
        Change(id, getString(title), nowAndNew(RuleChoices.label(ctx, Rules.get(ctx, key)),
            getString(R.string.rule_wireguard, vpn)), needs = "vpn") {
            Rules.set(ctx, key, "wg:$vpn")
            true
        }

    private fun trustWifi(ctx: Context, wifi: HomelabProfile.HomeWifi): Change {
        val saved = WifiNetworks.saved(ctx).filter { it.name == wifi.ssid }
        val blocked = when {
            saved.any { !it.open } -> null
            saved.isNotEmpty() -> getString(R.string.homelab_wifi_open)
            wifi.password == null -> getString(R.string.homelab_wifi_join_first)
            else -> null
        }
        val lines = listOfNotNull(
            getString(R.string.homelab_wifi_trust),
            if (saved.isEmpty()) getString(R.string.homelab_wifi_save) else null,
            wifi.home?.let { getString(R.string.homelab_wifi_home_check, it.address) },
            wifi.dns?.let {
                if (it == NetworkTrust.DNS_OFF) getString(R.string.homelab_wifi_dns_off)
                else getString(R.string.homelab_wifi_dns, it)
            },
        )
        return Change("wifi", getString(R.string.homelab_wifi, wifi.ssid), lines.joinToString("\n"), blocked = blocked) {
            val network = secured(ctx, wifi.ssid)
                ?: wifi.password?.let { save(ctx, wifi.ssid, it); secured(ctx, wifi.ssid) }
            if (network == null) false else {
                // The checks first, so it's never trusted without them. What isn't in the
                // profile stays as it was.
                Trust.update(ctx, network.key) {
                    it.copy(home = wifi.home ?: it.home, dns = wifi.dns ?: it.dns)
                }
                Trust.setTrusted(ctx, network.key, true)
                Trust.setAsked(ctx, network.key, true)
                true
            }
        }
    }

    private fun secured(ctx: Context, ssid: String) =
        WifiNetworks.saved(ctx).firstOrNull { it.name == ssid && !it.open }

    /** Saves a WPA2 network; Android adds WPA3 to it by itself. */
    @Suppress("DEPRECATION")
    private fun save(ctx: Context, ssid: String, password: String) {
        val wifi = ctx.getSystemService(WifiManager::class.java) ?: return
        val result = wifi.addNetworkPrivileged(WifiConfiguration().apply {
            SSID = "\"$ssid\""
            setSecurityParams(WifiInfo.SECURITY_TYPE_PSK)
            preSharedKey = "\"$password\""
        })
        if (result.statusCode == WifiManager.AddNetworkResult.STATUS_SUCCESS) {
            wifi.enableNetwork(result.networkId, false)
        } else {
            Log.w(TAG, "Couldn't save the Wi-Fi network: ${result.statusCode}")
        }
    }

    // ------------------------------------------------------------------ Words

    private fun nowAndNew(now: String, new: String) = getString(R.string.homelab_now_new, now, new)

    private fun kind(kind: Choices.Kind, server: String?): String = when (kind) {
        Choices.Kind.OURS -> getString(R.string.homelab_ours)
        Choices.Kind.OFF -> getString(R.string.homelab_off)
        Choices.Kind.YOURS -> server ?: getString(R.string.homelab_off)
    }

    private fun privateDns(ctx: Context): String {
        val cr = ctx.contentResolver
        return when (Settings.Global.getString(cr, "private_dns_mode")) {
            "off" -> getString(R.string.homelab_off)
            "hostname" -> Settings.Global.getString(cr, "private_dns_specifier") ?: getString(R.string.homelab_off)
            else -> getString(R.string.homelab_automatic)
        }
    }

    private fun endpoint(config: String): String =
        Profiles.parse(config).peers.firstNotNullOfOrNull { it.endpoint.orElse(null) }?.toString() ?: "?"

    private fun label(part: HomelabPart): Int = when (part) {
        HomelabPart.VPN -> R.string.homelab_part_vpn
        HomelabPart.WIFI -> R.string.homelab_part_wifi
        HomelabPart.HOME_CHECK -> R.string.homelab_part_home_check
        HomelabPart.PRIVATE_DNS -> R.string.homelab_private_dns
        HomelabPart.NETWORK_CHECK -> R.string.homelab_network_check
        HomelabPart.TIME -> R.string.homelab_time
        HomelabPart.LOCATION -> R.string.homelab_location
        HomelabPart.CALENDAR -> R.string.homelab_part_calendar
        HomelabPart.PUSH -> R.string.homelab_part_push
        HomelabPart.TAILSCALE -> R.string.homelab_part_tailscale
        HomelabPart.AI -> R.string.homelab_part_ai
        HomelabPart.BACKUP -> R.string.homelab_part_backup
        HomelabPart.UPDATES -> R.string.homelab_updates
        HomelabPart.MATRIX -> R.string.homelab_part_matrix
    }

    private fun hint(part: HomelabPart): Int = when (part) {
        HomelabPart.CALENDAR -> R.string.homelab_hint_calendar
        HomelabPart.PUSH -> R.string.homelab_hint_push
        HomelabPart.TAILSCALE -> R.string.homelab_hint_tailscale
        HomelabPart.AI -> R.string.homelab_hint_ai
        HomelabPart.BACKUP -> R.string.homelab_hint_backup
        HomelabPart.MATRIX -> R.string.homelab_hint_matrix
        else -> R.string.homelab_hint_later
    }

    private fun category(screen: PreferenceScreen, name: Int) =
        PreferenceCategory(requireContext()).apply { title = getString(name) }.also { screen.addPreference(it) }

    private fun note(group: PreferenceGroup, text: String, heading: String? = null) {
        group.addPreference(Preference(requireContext()).apply {
            if (heading != null) title = heading
            summary = text
            isSelectable = false
        })
    }

    private companion object {
        const val TAG = "SamaHomelab"
    }
}
