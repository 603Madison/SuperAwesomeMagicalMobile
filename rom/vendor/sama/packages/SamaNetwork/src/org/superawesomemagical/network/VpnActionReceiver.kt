// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** The buttons on the VPN notices, and the end of a pause. Not exported: only we send these. */
class VpnActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val engine = SamaNetworkApp.engine
        when (intent.action) {
            RETRY -> engine.retry()
            PAUSE -> engine.pauseHere()
            RESUME -> engine.resume()
            PAUSE_ENDED -> engine.apply()
            TRUST -> engine.trustHere(true)
            NOT_TRUSTED -> engine.trustHere(false)
            ADD_ROUTER -> engine.addRouterHere()
            CHECK_HOME -> engine.trustChanged()
        }
    }

    companion object {
        const val RETRY = "org.superawesomemagical.network.action.RETRY"
        const val PAUSE = "org.superawesomemagical.network.action.PAUSE"
        const val RESUME = "org.superawesomemagical.network.action.RESUME"
        const val PAUSE_ENDED = "org.superawesomemagical.network.action.PAUSE_ENDED"

        const val TRUST = "org.superawesomemagical.network.action.TRUST"
        const val NOT_TRUSTED = "org.superawesomemagical.network.action.NOT_TRUSTED"
        const val ADD_ROUTER = "org.superawesomemagical.network.action.ADD_ROUTER"
        const val CHECK_HOME = "org.superawesomemagical.network.action.CHECK_HOME"

        fun pending(context: Context, action: String): PendingIntent = PendingIntent.getBroadcast(
            context, action.hashCode(), Intent(action).setClass(context, VpnActionReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE)
    }
}
