// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import java.util.Date

/**
 * The result of a free Wi-Fi spot sign-in ([PortalSignInService], in its own process), back in the
 * main process: remembered for the spot's line in SAM Network, and told to the person.
 */
class SpotResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(PortalSignInService.EXTRA_SPOT_ID) ?: return
        val name = intent.getStringExtra(PortalSignInService.EXTRA_SPOT_NAME) ?: ""
        val ok = intent.getStringExtra(EXTRA_RESULT) == OK
        val reason = intent.getStringExtra(EXTRA_REASON)
        // Other open Wi-Fi ("any:<name>"): a failure forgets it quietly, for good.
        if (id.startsWith("any:")) {
            if (ok) Notices.showSpotConnected(context, name) else Spots.anyOpenFailed(context, name)
            SamaNetworkApp.engine.spotSignInDone(ok)
            return
        }
        val time = DateFormat.getTimeFormat(context).format(Date())
        Spots.setLastResult(context, id, if (ok) {
            context.getString(R.string.spot_result_ok, time)
        } else {
            context.getString(R.string.spot_result_failed, time, reason ?: "")
        })
        if (ok) Notices.showSpotConnected(context, name) else Notices.showSpotFailed(context, name, reason ?: "")
        SamaNetworkApp.engine.spotSignInDone(ok)
    }

    companion object {
        const val EXTRA_RESULT = "result"
        const val EXTRA_REASON = "reason"
        const val OK = "ok"
        const val FAILED = "failed"
    }
}
