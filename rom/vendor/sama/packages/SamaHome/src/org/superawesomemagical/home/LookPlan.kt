// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.home

/** What to do about new looks after an update (D103). No Android in here, so it can be tested. */
object LookPlan {
    /**
     * @param show the new looks to list in What's new
     * @param switchOff the ones to keep off until the person turns them on
     */
    data class Plan(val show: List<String>, val switchOff: List<String>)

    /**
     * @param all every look change this build knows, oldest first
     * @param known the ones an earlier build already had
     * @param alreadyChosen the ones the person has switched on or off before; those stay as they are
     */
    fun afterUpdate(
        all: List<String>,
        known: Set<String>,
        alreadyChosen: Set<String>,
        newPhone: Boolean,
        askFirst: Boolean,
    ): Plan {
        // On a new phone nothing "changed".
        if (newPhone) return Plan(emptyList(), emptyList())
        val fresh = all.filter { it !in known }
        return Plan(fresh, if (askFirst) fresh.filter { it !in alreadyChosen } else emptyList())
    }
}
