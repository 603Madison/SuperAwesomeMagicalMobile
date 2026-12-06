// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager

/**
 * Apps that always skip the VPN, because their job is to talk to the local network in front of
 * the phone rather than the internet. They're left out of our WireGuard tunnels and allowed
 * through the kill switch; everything else stays protected.
 *
 * - Android Auto, and AARE (our car system, D55): wireless car connections talk to the head unit
 *   (or a wireless adapter such as a smartbox) over its own Wi-Fi. Inside the VPN that traffic is
 *   sent into the tunnel or blocked, and it fails to connect.
 * - Android's Wi-Fi sign-in app, and SAM Network's free Wi-Fi spot sign-in (D79): they show a
 *   hotel or café login page, which only the Wi-Fi network itself can serve. Letting it through means the VPN never has to be paused for a
 *   login page (which used to switch off protection for whatever network was in use).
 */
object VpnExemptions {
    const val ANDROID_AUTO = "com.google.android.projection.gearhead"
    const val AARE = "net.prototux.aare"
    const val WIFI_SIGN_IN = "com.android.captiveportallogin"
    // SAM Network itself, for its free Wi-Fi spot sign-in (D79), which loads a spot's sign-in
    // page the same way. It sends nothing else outside the tunnel it runs.
    const val SAMA_NETWORK = "org.superawesomemagical.network"
    val PACKAGES = listOf(ANDROID_AUTO, AARE, WIFI_SIGN_IN, SAMA_NETWORK)

    /**
     * The exempt apps that are installed. WireGuard refuses to start a tunnel whose exclusion list
     * names a missing app, so only these go into a tunnel config.
     */
    fun installed(context: Context): List<String> = PACKAGES.filter {
        try {
            context.packageManager.getPackageInfo(it, 0); true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }

    /** Re-apply the rules when an exempt app is installed, updated or removed. */
    fun watch(context: Context, onChange: () -> Unit) {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_PACKAGE_FULLY_REMOVED)
            addDataScheme("package")
        }
        context.registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                if (intent.data?.schemeSpecificPart in PACKAGES) onChange()
            }
        }, filter, Context.RECEIVER_NOT_EXPORTED)
    }
}
