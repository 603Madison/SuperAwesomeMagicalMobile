// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
package org.superawesomemagical.flip.health

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthTest {
    @Test fun readsToday() {
        val t = Today(JSONObject("""{"date":"2026-12-31","readiness":82,"sleep":null,"steps":4210,"stepGoal":8000,"waterMl":500,"waterGoal":2000,
            "modules":["MIND","MEDICATIONS"],"doses":[{"medicationId":"m1","scheduledFor":1798700000000,"name":"Example","time":"8:00 AM","taken":false}],"habits":[]}"""))
        assertEquals(82, t.readiness)
        assertNull(t.sleep)
        assertNull(t.activity)
        assertTrue(t.water)
        assertEquals(1798700000000, t.doses.single().scheduledFor)
        assertTrue("MIND" in t.modules)
    }

    @Test fun waterUnits() {
        assertEquals("8 oz" to 237, Water.choices(true).first())
        assertEquals("8 oz", Water.say(237, true))
        assertEquals(5, Water.choices(false).size)
    }

    @Test fun keepsWhatCanStillWork() {
        for (code in listOf(401, 409, 423, 429, 500, 503)) assertFalse("$code", Health.givesUp(code))
        for (code in listOf(400, 404)) assertTrue("$code", Health.givesUp(code))
    }
}
