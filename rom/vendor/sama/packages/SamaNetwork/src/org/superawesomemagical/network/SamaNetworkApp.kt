// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.WifiManager
import android.os.UserManager

/** Runs all the time (a persistent system app), so network rules apply even after a restart. */
class SamaNetworkApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // The free Wi-Fi sign-in helper runs in its own process (":portal"); the rules run only here.
        if (Application.getProcessName() != packageName) return
        engine = RuleEngine(this)
        // Android starts us as the always-on VPN at boot and after crashes: bring the right
        // profile back up.
        Tunnels.init(this) { engine.apply() }
        engine.start()
        // An exempt app (Android Auto) installed or updated later: re-apply, so it takes effect.
        VpnExemptions.watch(this) { engine.apply() }
        // A network forgotten in Settings loses its rule and trust (D92). Only once unlocked: before
        // that, Android doesn't list the networks saved for this user alone.
        registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                // Only when something was removed: at other times the list may still be loading.
                if (intent.getIntExtra(WifiManager.EXTRA_CHANGE_REASON, -1) != WifiManager.CHANGE_REASON_REMOVED) return
                if (getSystemService(UserManager::class.java)?.isUserUnlocked == true) engine.savedNetworksChanged()
            }
        }, IntentFilter(WifiManager.CONFIGURED_NETWORKS_CHANGED_ACTION), Context.RECEIVER_EXPORTED)
        // Free Wi-Fi spots (D79): "Also try other open Wi-Fi" looks at each Wi-Fi scan.
        getSystemService(WifiManager::class.java)?.registerScanResultsCallback(mainExecutor,
            object : WifiManager.ScanResultsCallback() {
                override fun onScanResultsAvailable() = Spots.onScanResults(this@SamaNetworkApp)
            })
        // Spots saved before an update (or the built-in list growing): keep the saved networks in step.
        Spots.syncSavedNetworks(this)
    }

    companion object {
        lateinit var engine: RuleEngine
            private set
    }
}
