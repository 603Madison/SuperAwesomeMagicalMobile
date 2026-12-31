// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** "Trust this network": says whether the Wi-Fi in use is trusted, and switches it (D92). */
class TrustTileService : TileService() {
    override fun onStartListening() = update()

    override fun onClick() {
        val engine = SamaNetworkApp.engine
        // The network and the direction as shown when tapped, not after the phone is unlocked.
        val key = engine.networkKey ?: return
        val on = !Trust.marked(this, key, engine.networkOpen)
        val change = Runnable { if (engine.networkKey == key) engine.trustHere(on) }
        // Trusting a network loosens things, so it takes an unlocked phone.
        if (isLocked) unlockAndRun(change) else change.run()
    }

    private fun update() {
        val tile = qsTile ?: return
        val engine = SamaNetworkApp.engine
        val key = engine.networkKey
        val wifi = key != null && key.startsWith("wifi:")
        tile.icon = Icon.createWithResource(this, R.drawable.ic_trust)
        tile.label = getString(R.string.trust_tile_label)
        tile.subtitle = getString(when {
            !wifi -> R.string.trust_tile_no_wifi
            engine.networkOpen -> R.string.trust_tile_open
            else -> TrustText.short(engine.trust)
        })
        tile.state = when {
            !wifi || engine.networkOpen -> Tile.STATE_UNAVAILABLE
            engine.trust == TrustState.NOT_TRUSTED -> Tile.STATE_INACTIVE
            else -> Tile.STATE_ACTIVE
        }
        tile.updateTile()
    }
}

/** What each trust state is called. */
object TrustText {
    fun short(state: TrustState) = when (state) {
        TrustState.NOT_TRUSTED -> R.string.trust_short_no
        TrustState.CHECKING -> R.string.trust_short_checking
        TrustState.TRUSTED -> R.string.trust_short_yes
        TrustState.NEW_ROUTER -> R.string.trust_short_router
        TrustState.HOME_CHECK_FAILED -> R.string.trust_short_failed
    }

    fun long(state: TrustState) = when (state) {
        TrustState.NOT_TRUSTED -> R.string.trust_state_no
        TrustState.CHECKING -> R.string.trust_state_checking
        TrustState.TRUSTED -> R.string.trust_state_yes
        TrustState.NEW_ROUTER -> R.string.trust_state_router
        TrustState.HOME_CHECK_FAILED -> R.string.trust_state_failed
    }
}
