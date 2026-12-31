// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
package org.superawesomemagical.flip.link

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.HttpURLConnection
import java.net.URL

class LinkTest {
    @Test fun addresses() {
        for ((typed, want) in mapOf(
            "ha.example.com" to "https://ha.example.com",
            " HTTPS://HA.Example.com/lovelace/0 " to "https://ha.example.com",
            "https://ha.example.com:8443/" to "https://ha.example.com:8443",
            "192.168.1.20" to "http://192.168.1.20:8123",
            "192.168.1.20:9000" to "http://192.168.1.20:9000",
            "http://homeassistant.local" to "http://homeassistant.local",
            "homeassistant" to "http://homeassistant:8123",
            "100.100.1.2" to "http://100.100.1.2:8123",
            "https://10.0.0.5" to "https://10.0.0.5",
        )) assertEquals(typed, want, Address.clean(typed, 8123))
        for (bad in listOf("", "http://ha.example.com", "ftp://10.0.0.5", "https://me:pw@ha.example.com", "a b/:", "http://8.8.8.8", "http://172.32.0.1"))
            assertThrows(bad, Address.Bad::class.java) { Address.clean(bad, 8123) }
    }

    private fun fetch(url: String, body: String? = null): Triple<Int, String, String?> {
        val c = URL(url).openConnection() as HttpURLConnection
        c.instanceFollowRedirects = false
        if (body != null) { c.doOutput = true; c.outputStream.use { it.write(body.toByteArray()) } }
        val code = c.responseCode
        return Triple(code, (if (code >= 400) c.errorStream else c.inputStream).readBytes().decodeToString(), c.getHeaderField("Location"))
    }

    @Test fun pageNeedsTheCode() {
        PairServer("127.0.0.1") { path, fields -> if (path == "go") Answer.goTo("https://x.example/?a=1") else Answer.page("$path|${fields["q"]}") }.use { s ->
            s.start()
            assertEquals("|a b&c", fetch(s.address + "?q=a+b%26c").second)
            assertEquals("save|é", fetch(s.address + "/save", "q=%C3%A9").second)
            assertEquals(303, fetch(s.address + "/go").first)
            assertEquals("https://x.example/?a=1", fetch(s.address + "/go").third)
            assertEquals(404, fetch(s.origin + "/").first)
            assertEquals(404, fetch(s.origin + "/nope").first)
        }
    }

    @Test fun guessingStopsIt() {
        var told = false
        val s = PairServer("127.0.0.1", onGuessing = { told = true }) { _, _ -> Answer.page("secret") }
        s.start()
        repeat(9) { assertEquals(404, fetch(s.origin + "/x$it").first) }
        assertFalse(told)
        fetch(s.origin + "/x9")
        assertTrue(told)
        assertThrows(java.io.IOException::class.java) { fetch(s.address) }
    }

    @Test fun errorsInWords() {
        PairServer("127.0.0.1") { _, _ -> Answer.goTo("https://login.example/start?x=1") }.use { s ->
            s.start()
            val e = assertThrows(HttpError::class.java) { Http.get(s.address) }
            assertEquals("That address sends you on to https://login.example. Try that one.", Http.words(e))
        }
    }
}
