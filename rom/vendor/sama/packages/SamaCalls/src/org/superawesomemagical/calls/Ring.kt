// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.calls

/**
 * What is known about an incoming call. `null` always means "couldn't find out", and then the phone
 * rings: a missed doctor is worse than one ring too many.
 */
data class Caller(
    /** Null or empty when the caller hides it. */
    val number: String?,
    /** Android lets every call through for a while after an emergency call. */
    val afterEmergency: Boolean?,
    val emergencyNumber: Boolean?,
    val contact: Boolean?,
    /** Your outgoing calls of the last [Ring.CALLED_DAYS] days. */
    val outgoing: List<Past>?,
    /** The calls you missed in the last [Ring.TWICE_MINUTES] minutes. */
    val missed: List<Past>?,
)

/** A call in the call history. */
data class Past(val number: String, val time: Long, val emergencyNumber: Boolean = false)

data class Choice(val ringIfCalled: Boolean, val ringIfTwice: Boolean)

object Ring {
    const val CALLED_DAYS = 30L
    const val TWICE_MINUTES = 15L
    private const val AFTER_EMERGENCY_HOURS = 24L

    /** Whether this call may ring. [same] tells whether two numbers are the same phone. */
    fun rings(caller: Caller, choice: Choice, now: Long, same: (String, String) -> Boolean): Boolean {
        val outgoing = caller.outgoing ?: return true
        val missed = caller.missed ?: return true
        if (caller.afterEmergency != false) return true
        // A second guard: carriers can set the time Android waits after an emergency call to none.
        if (outgoing.any { it.emergencyNumber && now - it.time < AFTER_EMERGENCY_HOURS * HOUR }) return true

        // Nothing to look up for a hidden number.
        val number = caller.number
        if (number.isNullOrBlank()) return false

        if (caller.emergencyNumber != false || caller.contact != false) return true
        if (choice.ringIfCalled &&
            outgoing.any { now - it.time < CALLED_DAYS * 24 * HOUR && same(it.number, number) }) return true
        return choice.ringIfTwice &&
            missed.any { now - it.time < TWICE_MINUTES * 60_000 && same(it.number, number) }
    }

    /** A number that can be put in a text, or null. The reply page can be opened by any app. */
    fun textable(number: String?): String? = number?.trim()?.takeIf { n ->
        n.length <= 30 && n.count { it in '0'..'9' } >= 3 && n.all { it in '0'..'9' || it in "+*#-(). " }
    }

    private const val HOUR = 3_600_000L
}
