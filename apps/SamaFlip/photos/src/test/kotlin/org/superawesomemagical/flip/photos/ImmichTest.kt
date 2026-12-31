// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
package org.superawesomemagical.flip.photos

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ImmichTest {
    @Test fun pagesBothWays() {
        assertEquals("abc", Immich.nextPage(JSONObject("""{"nextCursor":"abc","nextPage":"2"}"""))!!.getString("cursor"))
        assertEquals(2, Immich.nextPage(JSONObject("""{"nextPage":"2"}"""))!!.getInt("page"))
        assertNull(Immich.nextPage(JSONObject("""{"nextCursor":null,"nextPage":null}""")))
    }

    @Test fun checksum() = assertEquals("a9993e364706816aba3e25717850c26c9cd0d89d",
        Immich.sha1("abc".byteInputStream()).joinToString("") { "%02x".format(it) })

    @Test fun gridKeys() {
        // Right off the end of a row goes on to the next row, down past the last row to the next page.
        assertEquals(3, Grid.move(2, 1, 100))
        assertEquals(10, Grid.move(7, 3, 100))
        assertEquals(0, Grid.move(0, -1, 100))
        assertEquals(2, Grid.move(2, -3, 100))
        assertEquals(10, Grid.move(8, 3, 11))
        assertEquals(10, Grid.move(10, 3, 11))
        // A number key is the same place on whichever page is showing.
        assertEquals(3, Grid.key(5, 4, 100))
        assertEquals(12, Grid.key(17, 4, 100))
        assertNull(Grid.key(10, 9, 11))
    }
}
