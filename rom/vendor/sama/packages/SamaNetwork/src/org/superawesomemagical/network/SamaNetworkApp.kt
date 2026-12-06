// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import android.app.Application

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
    }

    companion object {
        lateinit var engine: RuleEngine
            private set
    }
}
