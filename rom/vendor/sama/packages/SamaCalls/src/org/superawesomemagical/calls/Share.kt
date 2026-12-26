// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.calls

/** What decides whether a call may be used from your other phone (D108). No Android in here, so it can be tested. */
object Share {
    /** A call as Android describes it. Null means Android couldn't say, and then it isn't shared. */
    data class Facts(
        val number: String?,
        val emergency: Boolean?,          // the number is one, or the network says it's an emergency callback
        val afterEmergency: Boolean?,     // an emergency call was made a short while ago
        val ordinary: Boolean,            // a normal voice call: no video, no conference, not another app's
        val otherCalls: Int,
    )

    enum class No { EMERGENCY, BUSY, UNSUITABLE }

    /** Null: it may ring on the other phone too. This phone rings as always, whatever this says. */
    fun incoming(call: Facts): No? = when {
        call.emergency != false || call.afterEmergency != false -> No.EMERGENCY
        call.otherCalls > 0 -> No.BUSY
        !call.ordinary -> No.UNSUITABLE
        else -> null
    }

    /** Null: this phone may place the call for the other one. Emergency calls never go this way. */
    fun outgoing(call: Facts): No? = when {
        call.emergency != false -> No.EMERGENCY
        call.otherCalls > 0 -> No.BUSY
        !isDialable(call.number) -> No.UNSUITABLE
        else -> null
    }

    /** Digits only. Codes like *#06# or *72 change settings of the phone or the line, so they stay out. */
    fun isDialable(number: String?): Boolean {
        val digits = number?.filterNot { it in " -(). " } ?: return false
        return digits.removePrefix("+").let { rest -> rest.length in 2..20 && rest.all { it in '0'..'9' } }
    }

    fun isTone(key: Char) = key in '0'..'9' || key == '*' || key == '#'

    /** Sound waiting in the pipe beyond this is old. Throwing it away keeps the delay short. */
    const val RATE = 48_000
    const val FRAME = RATE / 100 * 2      // 10 ms, one channel, 16 bits
    private const val LATE = FRAME * 12

    /** How much waiting sound to skip, in whole samples, so that only a little is left. */
    fun skip(waiting: Int): Int = if (waiting <= LATE) 0 else (waiting - FRAME * 3) and 1.inv()
}
