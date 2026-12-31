// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.home

import org.junit.Assert.assertEquals
import org.junit.Test

class LookPlanTest {
    private val all = listOf("a", "b", "c")

    private fun plan(known: Set<String> = setOf("a"), chosen: Set<String> = emptySet(),
        newPhone: Boolean = false, askFirst: Boolean = false) =
        LookPlan.afterUpdate(all, known, chosen, newPhone, askFirst)

    @Test fun newLooksAreListedAndStayOn() =
        assertEquals(LookPlan.Plan(listOf("b", "c"), emptyList()), plan())

    @Test fun askFirstKeepsThemOff() =
        assertEquals(LookPlan.Plan(listOf("b", "c"), listOf("b", "c")), plan(askFirst = true))

    @Test fun aChoiceMadeBeforeStays() =
        assertEquals(LookPlan.Plan(listOf("b", "c"), listOf("c")),
            plan(chosen = setOf("b"), askFirst = true))

    @Test fun updateWithoutNewLooks() =
        assertEquals(LookPlan.Plan(emptyList(), emptyList()),
            plan(known = all.toSet(), askFirst = true))

    @Test fun newPhoneHasNothingNew() =
        assertEquals(LookPlan.Plan(emptyList(), emptyList()),
            plan(known = emptySet(), newPhone = true, askFirst = true))
}
