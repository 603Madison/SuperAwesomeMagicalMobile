// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.wellbeing

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import org.superawesomemagical.wellbeing.ui.AppRuleActivity

/** The Focus tile in quick settings: tap to start, tap again to end (after the wait or PIN). */
class FocusTile : TileService() {

    private val store by lazy { WellbeingStore.get(this) }

    override fun onStartListening() = show()

    override fun onClick() {
        when {
            store.isFocusOn() -> unlockAndRun { open(Intent(this, EndFocusActivity::class.java)) }
            // Nothing picked to pause yet: show the settings instead of doing nothing.
            store.focusRule().members.isEmpty() -> unlockAndRun {
                open(Intent(this, AppRuleActivity::class.java)
                    .putExtra(AppRuleActivity.EXTRA_PACKAGE, AppRule.FOCUS_ID))
            }
            else -> {
                store.startFocus()
                Wellbeing.apply(this)
                show()
            }
        }
    }

    private fun open(intent: Intent) = startActivityAndCollapse(PendingIntent.getActivity(this, 0,
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))

    private fun show() {
        val tile = qsTile ?: return
        val until = store.focusUntil()
        tile.state = if (until != 0L) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.subtitle = focusText(this, until)
        tile.updateTile()
    }

    companion object {
        fun refresh(context: Context) = try {
            requestListeningState(context, ComponentName(context, FocusTile::class.java))
        } catch (e: Exception) {
            // The tile isn't in the panel.
        }

        /** "Off", "On" or "On until 15:30". */
        fun focusText(context: Context, until: Long): String = when (until) {
            0L -> context.getString(R.string.state_off)
            WellbeingStore.FOCUS_NO_END -> context.getString(R.string.state_on)
            else -> context.getString(R.string.state_on_until,
                android.text.format.DateFormat.getTimeFormat(context).format(until))
        }
    }
}
