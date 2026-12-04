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

    // Traffic counters at the last [check], and how many checks in a row saw no answer.
    private var lastTx = -1L
    private var lastRx = -1L
    private var silentChecks = 0

    private class NamedTunnel(private val name: String) : Tunnel {
        override fun getName() = name
        override fun onStateChange(newState: Tunnel.State) {}
    }

    /** [onAlwaysOn] runs when Android starts us as the always-on VPN (for example at boot). */
    fun init(context: Context, onAlwaysOn: () -> Unit) {
        backend = GoBackend(context.applicationContext)
        GoBackend.setAlwaysOnCallback { onAlwaysOn() }
    }

    /** The config text of the running tunnel, to skip re-applying the same one. */
    private var appliedConfig: String? = null

    /**
     * Brings [name] up, replacing any other profile. Reloads the config if it changed. When the
     * same profile is already up with the same config, it does nothing: restarting it would race
     * with the running tunnel (Android starting us as the always-on VPN re-applies the rules) and
     * can close it, which, with the kill switch on, leaves the network without internet.
     */
    fun up(context: Context, name: String, done: () -> Unit = {}) = worker.execute {
        try {
            val config = Profiles.runningConfig(context, name) ?: error("there's no profile $name")
            val text = config.toWgQuickString()
            val running = tunnel
            if (running != null && running.getName() == name && text == appliedConfig &&
                backend.getState(running) == Tunnel.State.UP) {
                current = name
                lastError = null
                done()
                return@execute
            }
            val old = tunnel
            if (old != null && old.getName() != name) backend.setState(old, Tunnel.State.DOWN, null)
            val t = if (old?.getName() == name) old else NamedTunnel(name)
            backend.setState(t, Tunnel.State.UP, config)
            tunnel = t
            current = name
            appliedConfig = text
            lastError = null
            resetCheck()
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
        appliedConfig = null
        resetCheck()
        done()
    }

    private fun resetCheck() {
        lastTx = -1
        lastRx = -1
        silentChecks = 0
    }

    /**
     * Whether the server answers the tunnel that's up. WireGuard has no "connected" state, so this
     * watches the traffic: true after a handshake in the last 3 minutes or any answer since the
     * last check; false when the tunnel isn't running, or the phone kept sending with no answer
     * for two checks in a row; null when it can't tell yet (no tunnel, or nothing sent).
     */
    fun check(done: (Boolean?) -> Unit) = worker.execute {
        val t = tunnel
        val result: Boolean? = if (t == null) null else try {
            // The tunnel stopped (Android closed the VPN, or it never came up): that's "can't
            // connect" right away, whatever the counters say.
            if (backend.getState(t) != Tunnel.State.UP) {
                silentChecks = 0
                return@execute done(false)
            }
            val stats = backend.getStatistics(t)
            val now = System.currentTimeMillis()
            val recentHandshake = stats.peers().any { key ->
                val at = stats.peer(key)?.latestHandshakeEpochMillis() ?: 0
                at > 0 && now - at < HANDSHAKE_FRESH_MILLIS
            }
            val tx = stats.totalTx()
            val rx = stats.totalRx()
            val sent = lastTx >= 0 && tx > lastTx
            val answered = lastRx >= 0 && rx > lastRx
            lastTx = tx
            lastRx = rx
            when {
                recentHandshake || answered -> { silentChecks = 0; true }
                sent -> if (++silentChecks >= 2) false else null
                else -> null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Couldn't read the tunnel's statistics", e)
            null
        }
        done(result)
    }

    private const val HANDSHAKE_FRESH_MILLIS = 180_000L
}
