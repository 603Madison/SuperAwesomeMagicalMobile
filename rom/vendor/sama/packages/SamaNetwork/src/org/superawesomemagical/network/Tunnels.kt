// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import android.content.Context
import android.util.Log
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import java.util.concurrent.Executors

/** Starts and stops the built-in WireGuard tunnel. At most one runs at a time. */
object Tunnels {
    private const val TAG = "SamaTunnels"
    private lateinit var backend: GoBackend
    private val worker = Executors.newSingleThreadExecutor()
    private var tunnel: NamedTunnel? = null

    /** The profile that's up, or null. */
    @Volatile var current: String? = null
        private set

    /** Why the last start failed, or null. */
    @Volatile var lastError: String? = null
        private set

    private class NamedTunnel(private val name: String) : Tunnel {
        override fun getName() = name
        override fun onStateChange(newState: Tunnel.State) {}
    }

    /** [onAlwaysOn] runs when Android starts us as the always-on VPN (for example at boot). */
    fun init(context: Context, onAlwaysOn: () -> Unit) {
        backend = GoBackend(context.applicationContext)
        GoBackend.setAlwaysOnCallback { onAlwaysOn() }
    }

    /** Brings [name] up, replacing any other profile. Reloads the config if it's already up. */
    fun up(context: Context, name: String, done: () -> Unit = {}) = worker.execute {
        try {
            val config = Profiles.runningConfig(context, name) ?: error("there's no profile $name")
            val old = tunnel
            if (old != null && old.getName() != name) backend.setState(old, Tunnel.State.DOWN, null)
            val t = if (old?.getName() == name) old else NamedTunnel(name)
            backend.setState(t, Tunnel.State.UP, config)
            tunnel = t
            current = name
            lastError = null
        } catch (e: Exception) {
            Log.w(TAG, "Couldn't bring up $name", e)
            lastError = e.message ?: e.javaClass.simpleName
        }
        done()
    }

    fun down(done: () -> Unit = {}) = worker.execute {
        tunnel?.let {
            try {
                backend.setState(it, Tunnel.State.DOWN, null)
            } catch (e: Exception) {
                Log.w(TAG, "Couldn't bring down ${it.getName()}", e)
            }
        }
        tunnel = null
        current = null
        done()
    }
}
