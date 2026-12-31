// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.ai

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionListTest {
    private fun check(action: Action, json: String) = action.check(JSONObject(json))
    private fun refused(action: Action, json: String) = assertThrows(json, BadWish::class.java) { check(action, json) }

    @Test
    fun readsWhatModelsWrite() {
        assertEquals(Wanted.Light(true), check(Action.LIGHT, """{"on":true}"""))
        assertEquals(Wanted.Light(false), check(Action.LIGHT, """{"on":"False"}"""))
        assertEquals(Wanted.Timer(300, "tea"), check(Action.TIMER, """{"seconds":300.0,"label":" tea "}"""))
        assertEquals(Wanted.Alarm(7, 5, ""), check(Action.ALARM, """{"hour":"7","minute":5}"""))
        assertEquals(Wanted.OpenSettings("wifi"), check(Action.SETTINGS, """{"page":"wifi"}"""))
        assertEquals(Wanted.Message("+1 603-555-0100", "a\nb"), check(Action.MESSAGE, """{"to":"+1 603-555-0100","text":"a\nb"}"""))
        assertEquals(Wanted.Volume(0), check(Action.VOLUME, """{"percent":0}"""))
        assertEquals(Wanted.Status, check(Action.STATUS, "{}"))
    }

    @Test
    fun refusesNonsense() {
        refused(Action.LIGHT, "{}")
        refused(Action.LIGHT, """{"on":null}""")
        for (n in listOf("0", "-5", "86401", "1.5", "\"soon\"", "null", "1e99", "\"NaN\"")) refused(Action.TIMER, """{"seconds":$n}""")
        refused(Action.ALARM, """{"hour":24,"minute":0}""")
        refused(Action.ALARM, """{"hour":7}""")
        refused(Action.APP, """{"name":"  "}""")
        refused(Action.SETTINGS, """{"page":"developer"}""")
        refused(Action.VOLUME, """{"percent":101}""")
        refused(Action.MESSAGE, """{"text":""}""")
        refused(Action.MESSAGE, """{"text":"hi","to":"Mum"}""")
        refused(Action.MESSAGE, """{"text":"hi","to":"5551234;5556789"}""")
        refused(Action.MESSAGE, JSONObject().put("text", "a".repeat(2001)).toString())
    }

    @Test
    fun hidesNothingInTheQuestion() {
        val odd = JSONObject().put("name", "Cal\u202Eendar\u200B\n\n x" + "y".repeat(200))
        val name = (Action.APP.check(odd) as Wanted.OpenApp).name
        assertTrue(name, name.startsWith("Calendar xyy"))
        assertEquals(80, name.length)
        // Family emoji keep the joiner that holds them together.
        val family = "\uD83D\uDC69\u200D\uD83D\uDC67"
        assertEquals(Wanted.Message("", family), Action.MESSAGE.check(JSONObject().put("text", family)))
    }

    @Test
    fun findsTheRightAppOrNone() {
        val names = listOf("SAM Messages", "SAM Music", "Clock", "Clock Faces", "F-Droid")
        assertEquals(2, Action.findApp(names, "clock"))
        assertEquals(4, Action.findApp(names, "fdroid"))
        assertEquals(1, Action.findApp(names, "Music"))
        assertEquals(3, Action.findApp(names, "clock f"))
        assertNull(Action.findApp(names, "SAM"))
        assertNull(Action.findApp(names, "Bank"))
        assertNull(Action.findApp(names, "?!"))
        assertNull(Action.findApp(listOf("Same", "Same"), "Same"))
    }

    @Test
    fun describesEveryAction() {
        for (action in Action.entries) {
            assertEquals(action, Action.of(action.id))
            assertTrue(action.id, Regex("[a-z_]{1,64}").matches(action.id))
            val schema = JSONObject(action.tool.schema)
            assertEquals("object", schema.getString("type"))
            assertFalse(schema.getBoolean("additionalProperties"))
            val inputs = schema.getJSONObject("properties")
            val required = schema.getJSONArray("required")
            for (i in 0 until required.length()) assertTrue(inputs.has(required.getString(i)))
        }
        assertNull(Action.of("call"))
        val pages = JSONObject(Action.SETTINGS.tool.schema).getJSONObject("properties").getJSONObject("page").getJSONArray("enum")
        assertEquals(PAGES, (0 until pages.length()).map(pages::getString))
    }

    @Test
    fun givesClaudeItsWholeAnswerBack() {
        val whole = Whole(Kind.ANTHROPIC)
        for (event in listOf(
            """{"type":"content_block_start","index":0,"content_block":{"type":"thinking","thinking":"","signature":""}}""",
            """{"type":"content_block_delta","index":0,"delta":{"type":"thinking_delta","thinking":"hm"}}""",
            """{"type":"content_block_delta","index":0,"delta":{"type":"signature_delta","signature":"abc="}}""",
            """{"type":"content_block_start","index":1,"content_block":{"type":"redacted_thinking","data":"zz"}}""",
            """{"type":"content_block_start","index":2,"content_block":{"type":"text","text":""}}""",
            """{"type":"content_block_start","index":3,"content_block":{"type":"tool_use","id":"t1","name":"set_timer","input":{}}}""",
            """{"type":"content_block_delta","index":3,"delta":{"type":"input_json_delta","partial_json":"{\"seco"}}""",
            """{"type":"content_block_delta","index":3,"delta":{"type":"input_json_delta","partial_json":"nds\":60}"}}""",
            """{"type":"message_delta","delta":{"stop_reason":"tool_use"}}""")) whole.take(event)
        val call = whole.calls().single()
        assertEquals("t1", call.id)
        assertEquals(Wanted.Timer(60, ""), Action.of(call.name)!!.check(call.input!!))

        val content = JSONObject(whole.message(true)!!).getJSONArray("content")
        assertEquals(listOf("thinking", "redacted_thinking", "tool_use"),
            (0 until content.length()).map { content.getJSONObject(it).getString("type") })
        assertEquals("hm", content.getJSONObject(0).getString("thinking"))
        assertEquals("abc=", content.getJSONObject(0).getString("signature"))
        assertEquals("zz", content.getJSONObject(1).getString("data"))
        assertEquals(60, content.getJSONObject(2).getJSONObject("input").getInt("seconds"))
        // Broken off before it said anything: nothing to keep.
        assertNull(whole.message(false))

        val told = JSONObject(Wire.outcomes(Kind.ANTHROPIC, listOf(call to Outcome("no", true))).single())
        assertEquals("user", told.getString("role"))
        val result = told.getJSONArray("content").getJSONObject(0)
        assertEquals("tool_result", result.getString("type"))
        assertEquals("t1", result.getString("tool_use_id"))
        assertTrue(result.getBoolean("is_error"))
    }

    private fun others(vararg deltas: String) = Whole(Kind.OPENAI).apply {
        for (d in deltas) take("""{"choices":[{"delta":$d}]}""")
        take("[DONE]")
    }

    @Test
    fun putsCallsFromOtherServersTogether() {
        // OpenAI and vLLM: in small pieces.
        val pieces = others("""{"role":"assistant","content":null,"tool_calls":[{"index":0,"id":"a","type":"function","function":{"name":"flashlight","arguments":""}}]}""",
            """{"tool_calls":[{"index":0,"function":{"arguments":"{\"on\":"}}]}""",
            """{"tool_calls":[{"index":0,"function":{"arguments":"true}"}}]}""",
            """{"tool_calls":[{"index":1,"id":"b","type":"function","function":{"name":"phone_status","arguments":""}}]}""")
        assertEquals(listOf("a", "b"), pieces.calls().map { it.id })
        assertEquals(Wanted.Light(true), Action.LIGHT.check(pieces.calls()[0].input!!))
        assertEquals(0, pieces.calls()[1].input!!.length())
        val message = JSONObject(pieces.message(true)!!)
        assertTrue(message.isNull("content"))
        assertEquals("{}", message.getJSONArray("tool_calls").getJSONObject(1).getJSONObject("function").getString("arguments"))

        // Whole calls, all with the same index.
        val same = others("""{"tool_calls":[{"index":0,"id":"a","function":{"name":"flashlight","arguments":"{\"on\":true}"}}]}""",
            """{"tool_calls":[{"index":0,"id":"b","function":{"name":"flashlight","arguments":{"on":false}}}]}""")
        assertEquals(listOf(true, false), same.calls().map { it.input!!.getBoolean("on") })

        // JSON that broke: the call is refused, but the chat can go on.
        val broken = others("""{"tool_calls":[{"index":0,"id":"a","function":{"name":"flashlight","arguments":"{\"on\":"}}]}""")
        assertNull(broken.calls().single().input)
        assertEquals("{}", JSONObject(broken.message(true)!!).getJSONArray("tool_calls").getJSONObject(0)
            .getJSONObject("function").getString("arguments"))

        val told = Wire.outcomes(Kind.OPENAI, pieces.calls().map { it to Outcome("ok", false) }).map(::JSONObject)
        assertEquals(listOf("a", "b"), told.map { it.getString("tool_call_id") })
        assertEquals("tool", told[0].getString("role"))
    }

    @Test
    fun sendsStepsAsTheyWere() {
        val steps = listOf("""{"role":"assistant","content":"x"}""", """{"role":"tool","tool_call_id":"a","content":"ok"}""")
        val turns = listOf(Turn(false, "hi"), Turn(true, "", steps))
        assertTrue(Wire.isValid(null, turns))
        assertFalse(Wire.isValid(null, listOf(Turn(false, "hi"), Turn(true, "x"))))
        val body = JSONObject(Wire.body(Kind.OPENAI, Model("m", "m"), null, turns, listOf(Action.LIGHT.tool)))
        assertEquals(3, body.getJSONArray("messages").length())
        assertEquals("flashlight", body.getJSONArray("tools").getJSONObject(0).getJSONObject("function").getString("name"))
        val claude = JSONObject(Wire.body(Kind.ANTHROPIC, Model("m", "m"), null, turns.take(1), listOf(Action.LIGHT.tool)))
        assertTrue(claude.getJSONArray("tools").getJSONObject(0).has("input_schema"))
        assertFalse(JSONObject(Wire.body(Kind.OPENAI, Model("m", "m"), null, turns.take(1))).has("tools"))
        assertEquals(Turn(true, "OK."), turns[1].plain())
    }
}
