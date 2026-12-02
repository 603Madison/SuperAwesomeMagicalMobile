// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.home

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** The Calm mode tile in quick settings: one tap on, one tap back to how things were. */
class CalmModeTile : TileService() {

    override fun onStartListening() {
        refresh()
    }

    override fun onClick() {
        CalmMode.set(this, !CalmMode.isOn(this))
        refresh()
    }

    private fun refresh() {
        val tile = qsTile ?: return
        val on = CalmMode.isOn(this)
        tile.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.subtitle = getString(if (on) R.string.calm_mode_on else R.string.calm_mode_off)
        tile.updateTile()
    }
}
