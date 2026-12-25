// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.calls

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.telecom.TelecomManager
import android.telephony.TelephonyManager
import android.util.Log

/** Places a call for the other phone, so that this phone's number shows. */
object Dial {
    private const val TAG = "SamaCalls"
    const val EXTRA = "org.superawesomemagical.calls.extra.FOR_OTHER_PHONE"
    private const val PATIENCE_MS = 10_000L
    private val main = Handler(Looper.getMainLooper())

    fun start(context: Context, id: String, number: String?, sound: Bridge.Pipes) {
        val telecom = context.getSystemService(TelecomManager::class.java)!!
        val busy = Bridge.dialing != null || telecom.isInCall
        val no = Share.outgoing(Share.Facts(
            number = number,
            // If Android can't say, it counts as one: the other phone then calls by itself.
            emergency = runCatching {
                context.getSystemService(TelephonyManager::class.java)!!.isEmergencyNumber(number!!)
            }.getOrNull(),
            afterEmergency = false,
            ordinary = true,
            otherCalls = if (busy) 1 else 0,
        ))
        if (no != null) {
            sound.close()
            Bridge.over(id, when (no) {
                Share.No.EMERGENCY -> "emergency"
                Share.No.BUSY -> "busy"
                Share.No.UNSUITABLE -> "failed"
            })
            return
        }
        Bridge.dialing = Bridge.Dialing(id, number!!, sound)
        try {
            telecom.placeCall(Uri.fromParts("tel", number, null), Bundle().apply {
                putBundle(TelecomManager.EXTRA_OUTGOING_CALL_EXTRAS, Bundle().apply { putString(EXTRA, id) })
            })
        } catch (e: Exception) {
            Log.w(TAG, "Couldn't place the call", e)
            fail(id)
            return
        }
        main.postDelayed({ fail(id) }, PATIENCE_MS)
    }

    /** Hung up before Android even showed the call. SharedCallService ends it when it appears. */
    fun cancel(id: String) = fail(id)

    private fun fail(id: String) {
        val waiting = Bridge.dialing?.takeIf { it.id == id } ?: return
        Bridge.dialing = null
        waiting.sound.close()
        Bridge.over(id, "failed")
    }
}
