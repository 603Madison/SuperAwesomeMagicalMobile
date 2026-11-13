// Copyright (C) 2026 SuperAwesomeMagicalAndroid
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import android.app.Application

/** Runs all the time (a persistent system app), so network rules apply even after a restart. */
class SamaNetworkApp : Application() {
    override fun onCreate() {
        super.onCreate()
        engine = RuleEngine(this)
        // Android starts us as the always-on VPN at boot and after crashes: bring the right
        // profile back up.
        Tunnels.init(this) { engine.apply() }
        engine.start()
    }

    companion object {
        lateinit var engine: RuleEngine
            private set
    }
}
