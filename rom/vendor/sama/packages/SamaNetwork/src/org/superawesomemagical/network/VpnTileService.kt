// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * Quick settings tile: shows the network and VPN at a glance ("Café · WireGuard home") and opens
 * VPN and network rules when tapped.
 */
class VpnTileService : TileService() {
    override fun onStartListening() = update()

    override fun onClick() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
    }

    private fun update() {
        val tile = qsTile ?: return
        val engine = SamaNetworkApp.engine
        val vpnOn = Tunnels.current != null || engine.alwaysOnPackage() != null
        tile.icon = Icon.createWithResource(this, R.drawable.ic_vpn)
        tile.label = getString(R.string.tile_label)
        tile.subtitle = when {
            engine.pausedUntil() != null -> getString(R.string.tile_paused_here)
            engine.unreachable || Tunnels.lastError != null -> getString(R.string.tile_cant_connect)
            engine.signInNetwork != null -> getString(R.string.tile_paused)
            Tunnels.current != null -> Tunnels.current
            vpnOn -> getString(R.string.tile_on)
            else -> getString(R.string.vpn_off)
        }
        tile.state = if (vpnOn) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }
}
