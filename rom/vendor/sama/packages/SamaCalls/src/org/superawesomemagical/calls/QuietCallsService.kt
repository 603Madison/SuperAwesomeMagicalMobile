// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.calls

import android.content.Context
import android.net.Uri
import android.provider.BlockedNumberContract
import android.provider.CallLog.Calls
import android.provider.ContactsContract.PhoneLookup
import android.telecom.Call
import android.telecom.CallScreeningService
import android.telephony.PhoneNumberUtils
import android.telephony.TelephonyManager
import android.util.Log
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Android asks this about every incoming call while the switch is on. It only ever silences: the
 * caller still hears ringing and reaches voicemail. Whatever goes wrong here, the phone rings.
 * Android itself never asks about emergency callbacks the network marks as such.
 */
class QuietCallsService : CallScreeningService() {
    private val background = Executors.newSingleThreadExecutor()

    override fun onScreenCall(details: Call.Details) {
        if (details.callDirection != Call.Details.DIRECTION_INCOMING) return
        background.execute {
            val rings = try {
                val saved = Saved(this)
                val country = country(this)
                val now = System.currentTimeMillis()
                Ring.rings(look(details, now), Choice(saved.ringIfCalled, saved.ringIfTwice), now) { a, b ->
                    PhoneNumberUtils.areSamePhoneNumber(a, b, country)
                }
            } catch (e: Exception) {
                // Never the number: logs can be shared.
                Log.w(TAG, "Couldn't check the caller, so it rings", e)
                true
            }
            respondToCall(details, CallResponse.Builder().setSilenceCall(!rings).build())
        }
    }

    override fun onDestroy() {
        background.shutdown()
        super.onDestroy()
    }

    private fun look(details: Call.Details, now: Long): Caller {
        val number = details.handle?.schemeSpecificPart
        val phone = getSystemService(TelephonyManager::class.java)!!
        val known = !number.isNullOrBlank()
        return Caller(
            number = number,
            afterEmergency = BlockedNumberContract.SystemContract.getBlockSuppressionStatus(this).isSuppressed,
            emergencyNumber = if (known) phone.isEmergencyNumber(number!!) else false,
            contact = if (known) isContact(number!!) else false,
            outgoing = past(Calls.OUTGOING_TYPE, now - Ring.CALLED_DAYS * 24 * 3_600_000, phone),
            missed = past(Calls.MISSED_TYPE, now - Ring.TWICE_MINUTES * 60_000, null),
        )
    }

    private fun isContact(number: String): Boolean? =
        contentResolver.query(Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number)),
            arrayOf(PhoneLookup._ID), null, null, null)?.use { it.count > 0 }

    private fun past(type: Int, since: Long, emergency: TelephonyManager?): List<Past>? =
        contentResolver.query(Calls.CONTENT_URI, arrayOf(Calls.NUMBER, Calls.DATE),
            "${Calls.TYPE} = ? AND ${Calls.DATE} > ?", arrayOf(type.toString(), since.toString()),
            "${Calls.DATE} DESC")?.use { rows ->
            buildList {
                while (rows.moveToNext()) {
                    val number = rows.getString(0)?.takeIf { it.isNotBlank() } ?: continue
                    add(Past(number, rows.getLong(1), emergency?.isEmergencyNumber(number) == true))
                }
            }
        }

    companion object {
        private const val TAG = "SamaCalls"

        fun country(context: Context): String {
            val phone = context.getSystemService(TelephonyManager::class.java)!!
            return phone.networkCountryIso.ifEmpty { phone.simCountryIso }
                .ifEmpty { Locale.getDefault().country }.uppercase(Locale.ROOT)
        }
    }
}
