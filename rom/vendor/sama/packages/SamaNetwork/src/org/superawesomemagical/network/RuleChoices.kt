// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.VpnService

/** The VPN choices a network can have, and the dialog for picking one. */
object RuleChoices {
    /** "No VPN", each WireGuard profile, then each installed VPN app. */
    fun all(ctx: Context): List<Pair<String, String>> {
        val list = mutableListOf(Rules.NONE to ctx.getString(R.string.rule_none))
        Profiles.names(ctx).forEach { list += "wg:$it" to ctx.getString(R.string.rule_wireguard, it) }
        ctx.packageManager.queryIntentServices(Intent(VpnService.SERVICE_INTERFACE), 0)
            .map { it.serviceInfo.packageName }
            .filter { it != ctx.packageName }
            .distinct()
            .sortedBy { appLabel(ctx, it).lowercase() }
            .forEach { list += "app:$it" to ctx.getString(R.string.rule_app, appLabel(ctx, it)) }
        return list
    }

    fun label(ctx: Context, rule: String, choices: List<Pair<String, String>> = all(ctx)) =
        choices.firstOrNull { it.first == rule }?.second ?: ctx.getString(R.string.rule_none)

    fun appLabel(ctx: Context, pkg: String): String =
        try {
            ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(pkg, 0)).toString()
        } catch (e: Exception) {
            pkg
        }

    /**
     * Asks which VPN to use. [unset] is the first choice's text when having no rule of its own is
     * allowed ("Same as mobile data"); picking it gives null.
     */
    fun ask(ctx: Context, title: String, current: String?, unset: String?, picked: (String?) -> Unit) {
        val choices: List<Pair<String?, String>> = listOfNotNull(unset?.let { null to it }) + all(ctx)
        AlertDialog.Builder(ctx)
            .setTitle(title)
            .setSingleChoiceItems(choices.map { it.second }.toTypedArray(),
                choices.indexOfFirst { it.first == current }) { d, which ->
                d.dismiss()
                picked(choices[which].first)
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
}
