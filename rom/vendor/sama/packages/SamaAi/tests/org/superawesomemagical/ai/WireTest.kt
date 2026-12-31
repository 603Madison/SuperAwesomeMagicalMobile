// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.ai

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WireTest {
    private val hello = listOf(Turn(false, "Hi"), Turn(true, "Hello"), Turn(false, "Tell me \"more\""))

    // ---------------------------------------------------------------- Addresses

    @Test fun homeAddressesMayBePlain() {
        assertEquals("http://192.168.1.5:11434", Address.clean("192.168.1.5:11434/"))
        assertEquals("http://ollama:11434", Address.clean("http://ollama:11434"))
        assertEquals("http://ai.lan", Address.clean("ai.lan"))
        assertEquals("http://100.64.0.9:3000", Address.clean("http://100.64.0.9:3000"))
        assertEquals("http://[fd00::5]:8080", Address.clean("http://[fd00::5]:8080"))
    }

    @Test fun otherAddressesMustBeHttps() {
        assertEquals("https://ai.example.com", Address.clean("ai.example.com"))
        assertEquals("https://ai.example.com/v1", Address.clean("https://ai.example.com/v1/chat/completions"))
        for (bad in listOf("http://ai.example.com", "http://8.8.8.8", "http://100.128.0.1", "http://172.32.0.1",
                "http://2130706433", "http://0x7f.1", "http://192.168.1.999", "http://10.evil.com",
                "http://[2001:db8::1]", "http://fd00.example.com")) {
            assertNull(bad, Address.clean(bad))
        }
        assertTrue(Address.needsHttps("http://ai.example.com"))
        assertFalse(Address.needsHttps("http://ai.lan"))
        assertFalse(Address.needsHttps("nonsense here"))
    }

    @Test fun oddAddressesAreRefused() {
        for (bad in listOf("", "   ", "ftp://ai.lan", "https://", "https://me:pw@ai.lan", "ai lan",
                "https://ai.example.com/?key=1", "https://ai.example.com/#x")) assertNull(bad, Address.clean(bad))
    }

    @Test fun looksInTheUsualPlaces() {
        assertEquals(listOf("https://a.b/v1"), Address.candidates("https://a.b/v1"))
        assertEquals(4, Address.candidates("https://a.b").size)
        assertEquals("a.b:3000", Address.shown("https://a.b:3000/v1"))
    }

    // ---------------------------------------------------------------- What's sent

    @Test fun openAiBody() {
        val o = JSONObject(Wire.body(Kind.OPENAI, Model("llama", "Llama"), "Be short", hello))
        assertEquals("llama", o.getString("model"))
        assertTrue(o.getBoolean("stream"))
        assertFalse(o.has("max_tokens"))
        val m = o.getJSONArray("messages")
        assertEquals(listOf("system", "user", "assistant", "user"),
            (0 until m.length()).map { m.getJSONObject(it).getString("role") })
        assertEquals("Tell me \"more\"", m.getJSONObject(3).getString("content"))
    }

    @Test fun anthropicBody() {
        val o = JSONObject(Wire.body(Kind.ANTHROPIC, Model("m", "M", 128_000), "Be short", hello))
        assertEquals("Be short", o.getString("system"))
        assertEquals(64_000, o.getInt("max_tokens"))
        assertEquals(3, o.getJSONArray("messages").length())
        for (unwanted in listOf("temperature", "top_p", "top_k")) assertFalse(o.has(unwanted))
        val small = JSONObject(Wire.body(Kind.ANTHROPIC, Model("m", "M"), null, hello))
        assertEquals(8_192, small.getInt("max_tokens"))
        assertFalse(small.has("system"))
    }

    @Test fun keysStayOutOfTheBody() {
        assertEquals(mapOf("Authorization" to "Bearer k"), Wire.headers(Kind.OPENAI, "k"))
        assertTrue(Wire.headers(Kind.OPENAI, "").isEmpty())
        assertEquals("k", Wire.headers(Kind.ANTHROPIC, "k")["x-api-key"])
        assertEquals("sk-1", Wire.cleanKey(" sk-1\n"))
        assertNull(Wire.cleanKey("a\nb"))
        assertNull(Wire.cleanKey("schlüssel"))
    }

    @Test fun badRequestsAreCaught() {
        assertTrue(Wire.isValid(null, hello))
        assertFalse(Wire.isValid(null, emptyList()))
        assertFalse(Wire.isValid(null, hello.dropLast(1)))
        assertFalse(Wire.isValid(null, hello.drop(1)))
        assertFalse(Wire.isValid(null, listOf(Turn(false, " "))))
        assertFalse(Wire.isValid("xx", listOf(Turn(false, "a".repeat(Wire.MAX_LETTERS - 1)))))
    }

    // ---------------------------------------------------------------- What comes back

    @Test fun modelLists() {
        assertEquals(listOf(Model("a", "a"), Model("b", "Bee")),
            Wire.models("""{"data":[{"id":"a"},{"id":"b","name":"Bee"},{"id":"a"},{}]}"""))
        assertEquals(Model("c", "See", 5),
            Wire.models("""{"data":[{"id":"c","display_name":"See","max_tokens":5}]}""")!![0])
        assertNull(Wire.models("<html>"))
        assertNull(Wire.models("""{"ok":true}"""))
    }

    @Test fun openAiAnswer() {
        fun e(s: String) = Wire.event(Kind.OPENAI, s)
        assertEquals(listOf(Piece.Text("Hi")), e("""{"choices":[{"delta":{"content":"Hi"},"finish_reason":null}]}"""))
        assertEquals(listOf(Piece.Thinking), e("""{"choices":[{"delta":{"content":null,"reasoning_content":"hm"}}]}"""))
        assertEquals(listOf(Piece.Done(Wire.DONE)), e("""{"choices":[{"delta":{},"finish_reason":"stop"}]}"""))
        assertEquals(listOf(Piece.Done(Wire.CUT_OFF)), e("""{"choices":[{"delta":{},"finish_reason":"length"}]}"""))
        assertEquals(listOf(Piece.Text("All"), Piece.Done(Wire.DONE)),
            e("""{"choices":[{"message":{"content":"All"},"finish_reason":"stop"}]}"""))
        assertEquals(listOf(Piece.Failed("broke", false)), e("""{"error":{"message":"broke"}}"""))
        for (nothing in listOf("[DONE]", "", "{", """{"choices":[],"usage":{}}""")) assertTrue(e(nothing).isEmpty())
    }

    @Test fun anthropicAnswer() {
        fun e(s: String) = Wire.event(Kind.ANTHROPIC, s)
        assertEquals(listOf(Piece.Text("Hi")),
            e("""{"type":"content_block_delta","delta":{"type":"text_delta","text":"Hi"}}"""))
        assertTrue(e("""{"type":"content_block_delta","delta":{"type":"thinking_delta","thinking":"x"}}""").isEmpty())
        assertEquals(listOf(Piece.Thinking), e("""{"type":"content_block_start","content_block":{"type":"thinking"}}"""))
        assertEquals(listOf(Piece.Done(Wire.DONE)), e("""{"type":"message_delta","delta":{"stop_reason":"end_turn"}}"""))
        assertEquals(listOf(Piece.Done(Wire.DECLINED)), e("""{"type":"message_delta","delta":{"stop_reason":"refusal"}}"""))
        assertEquals(listOf(Piece.Failed("Overloaded", true)),
            e("""{"type":"error","error":{"type":"overloaded_error","message":"Overloaded"}}"""))
        assertTrue(e("""{"type":"ping"}""").isEmpty())
    }

    @Test fun errorShapes() {
        assertEquals("a", Wire.errorText("""{"error":{"message":"a"}}"""))
        assertEquals("b", Wire.errorText("""{"error":"b"}"""))
        assertEquals("c", Wire.errorText("""{"detail":"c"}"""))
        assertNull(Wire.errorText("<html>"))
        assertNull(Wire.errorText("""{"error":null}"""))
    }

    @Test fun eventsFromLines() {
        val events = Events()
        val out = listOf(": comment", "event: x", "data: {\"a\":", "data:1}", "", "", "data: [DONE]").mapNotNull(events::line)
        assertEquals(listOf("{\"a\":\n1}"), out)
        assertEquals("[DONE]", events.end())
        assertNull(events.end())
    }
}
