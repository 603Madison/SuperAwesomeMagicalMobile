// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.ai

import org.json.JSONArray
import org.json.JSONObject

/** Which way of talking a server uses. */
enum class Kind { OPENAI, ANTHROPIC }

/**
 * One turn in a chat. [steps] is only there when the AI could do things on the phone: every message
 * of its turn exactly as it came and went, in the server's own language, with what it asked for and
 * what we told it. Servers want those back unchanged.
 */
data class Turn(val fromAi: Boolean, val text: String, val steps: List<String> = emptyList()) {
    val letters: Long get() = if (steps.isEmpty()) text.length.toLong() else steps.sumOf { it.length.toLong() }

    /** Just the words, which any server and model understands. */
    fun plain() = if (steps.isEmpty()) this else Turn(fromAi, text.ifBlank { "OK." })
}

/** Something the AI wants done. [input] is null when it can't be read; [raw] is what came. */
data class Call(val id: String, val name: String, val input: JSONObject?, val raw: String)

/** What came of a [Call]: [text] is told to the AI. */
data class Outcome(val text: String, val failed: Boolean)

data class Model(val id: String, val name: String, val maxOutput: Int = 0)

/** One thing found in a server's answer. */
sealed class Piece {
    data class Text(val text: String) : Piece()
    object Thinking : Piece()
    data class Done(val how: Int) : Piece()
    data class Failed(val message: String, val later: Boolean) : Piece()
}

/** What gets sent and how answers are read, for both kinds of server. No Android code here. */
object Wire {
    const val ANTHROPIC = "https://api.anthropic.com"
    const val ANTHROPIC_VERSION = "2026-10-21"
    private const val ANTHROPIC_OUTPUT = 8_192
    private const val MOST_OUTPUT = 64_000

    /** Letters in one request, instructions included. */
    const val MAX_LETTERS = 200_000

    // The same numbers as IAiListener.DONE*.
    const val DONE = 0
    const val CUT_OFF = 1
    const val DECLINED = 2

    fun isValid(instructions: String?, turns: List<Turn>): Boolean =
        turns.isNotEmpty() && !turns.first().fromAi &&
            // It goes on by itself after hearing what came of the things it asked for.
            turns.last().let { !it.fromAi || it.steps.isNotEmpty() } &&
            turns.none { it.text.isBlank() && it.steps.isEmpty() } &&
            turns.sumOf { it.letters } + (instructions?.length ?: 0) <= MAX_LETTERS

    fun askUrl(kind: Kind, base: String) = when (kind) {
        Kind.OPENAI -> "$base/chat/completions"
        Kind.ANTHROPIC -> "$base/v1/messages"
    }

    fun modelsUrl(kind: Kind, base: String) = when (kind) {
        Kind.OPENAI -> "$base/models"
        Kind.ANTHROPIC -> "$base/v1/models?limit=1000"
    }

    fun headers(kind: Kind, key: String): Map<String, String> = when (kind) {
        Kind.OPENAI -> if (key.isEmpty()) emptyMap() else mapOf("Authorization" to "Bearer $key")
        Kind.ANTHROPIC -> mapOf("x-api-key" to key, "anthropic-version" to ANTHROPIC_VERSION)
    }

    /** A key goes in a header, so only plain letters, numbers and signs can be in it. */
    fun cleanKey(typed: String): String? = typed.trim().takeIf { key -> key.all { it in '!'..'~' } }

    fun body(kind: Kind, model: Model, instructions: String?, turns: List<Turn>,
        tools: List<Tool> = emptyList()): String {
        val messages = JSONArray()
        val root = JSONObject().put("model", model.id).put("stream", true)
        if (!instructions.isNullOrBlank()) when (kind) {
            Kind.OPENAI -> messages.put(message("system", instructions))
            Kind.ANTHROPIC -> root.put("system", instructions)
        }
        for (turn in turns) {
            if (turn.steps.isEmpty()) messages.put(message(if (turn.fromAi) "assistant" else "user", turn.text))
            else for (step in turn.steps) messages.put(JSONObject(step))
        }
        if (tools.isNotEmpty()) root.put("tools", JSONArray(tools.map { tool(kind, it) }))
        // Anthropic wants a limit. Others have their own, which is the better choice for them.
        if (kind == Kind.ANTHROPIC) {
            root.put("max_tokens", if (model.maxOutput > 0) minOf(model.maxOutput, MOST_OUTPUT) else ANTHROPIC_OUTPUT)
        }
        return root.put("messages", messages).toString()
    }

    private fun tool(kind: Kind, tool: Tool): JSONObject {
        val o = JSONObject().put("name", tool.name).put("description", tool.description)
        val schema = JSONObject(tool.schema)
        return when (kind) {
            Kind.OPENAI -> JSONObject().put("type", "function").put("function", o.put("parameters", schema))
            Kind.ANTHROPIC -> o.put("input_schema", schema)
        }
    }

    /** The messages that tell the AI what came of everything it asked for in one answer. */
    fun outcomes(kind: Kind, all: List<Pair<Call, Outcome>>): List<String> = when (kind) {
        Kind.OPENAI -> all.map { (call, outcome) ->
            message("tool", outcome.text).put("tool_call_id", call.id).toString()
        }
        Kind.ANTHROPIC -> {
            val content = JSONArray()
            for ((call, outcome) in all) {
                val o = JSONObject().put("type", "tool_result").put("tool_use_id", call.id).put("content", outcome.text)
                content.put(if (outcome.failed) o.put("is_error", true) else o)
            }
            listOf(JSONObject().put("role", "user").put("content", content).toString())
        }
    }

    private fun message(role: String, text: String) = JSONObject().put("role", role).put("content", text)

    /** The models in a server's list, or null if this isn't such a list. */
    fun models(json: String): List<Model>? = try {
        val data = JSONObject(json).getJSONArray("data")
        (0 until data.length()).mapNotNull { i ->
            val o = data.optJSONObject(i) ?: return@mapNotNull null
            val id = o.text("id") ?: return@mapNotNull null
            Model(id, o.text("display_name") ?: o.text("name") ?: id, o.optInt("max_tokens", 0))
        }.distinctBy { it.id }
    } catch (_: Exception) {
        null
    }

    /** Reads the data of one event of a streamed answer. */
    fun event(kind: Kind, data: String): List<Piece> {
        if (data == "[DONE]") return emptyList()
        val o = try { JSONObject(data) } catch (_: Exception) { return emptyList() }
        if (o.has("error") && !o.isNull("error")) return listOf(Piece.Failed(errorText(data) ?: "", isLater(o)))
        return if (kind == Kind.OPENAI) openAi(o) else anthropic(o)
    }

    private fun openAi(o: JSONObject): List<Piece> {
        val choice = o.optJSONArray("choices")?.optJSONObject(0) ?: return emptyList()
        val out = mutableListOf<Piece>()
        // "message" instead of "delta": the server ignored "stream" and sent it all at once.
        val said = choice.optJSONObject("delta") ?: choice.optJSONObject("message")
        if (said != null) {
            if (said.text("reasoning_content") != null || said.text("reasoning") != null) out += Piece.Thinking
            said.text("content")?.let { out += Piece.Text(it) }
            said.text("refusal")?.let { out += Piece.Text(it); out += Piece.Done(DECLINED) }
        }
        when (choice.text("finish_reason")) {
            null -> {}
            "length" -> out += Piece.Done(CUT_OFF)
            "content_filter" -> out += Piece.Done(DECLINED)
            else -> out += Piece.Done(DONE)
        }
        return out
    }

    private fun anthropic(o: JSONObject): List<Piece> = when (o.text("type")) {
        "content_block_start" ->
            if (o.optJSONObject("content_block")?.text("type") == "thinking") listOf(Piece.Thinking) else emptyList()
        "content_block_delta" -> o.optJSONObject("delta")?.let { delta ->
            if (delta.text("type") == "text_delta") delta.text("text")?.let { listOf(Piece.Text(it)) } else null
        } ?: emptyList()
        "message_delta" -> when (o.optJSONObject("delta")?.text("stop_reason")) {
            null -> emptyList()
            "max_tokens", "model_context_window_exceeded" -> listOf(Piece.Done(CUT_OFF))
            "refusal" -> listOf(Piece.Done(DECLINED))
            else -> listOf(Piece.Done(DONE))
        }
        else -> emptyList()
    }

    /** The server's own words in an error, in any of the usual shapes. */
    fun errorText(json: String): String? = try {
        val o = JSONObject(json)
        val text = o.optJSONObject("error")?.text("message") ?: o.text("error") ?: o.text("detail") ?: o.text("message")
        text?.trim()?.take(300)?.ifEmpty { null }
    } catch (_: Exception) {
        null
    }

    private fun isLater(o: JSONObject): Boolean =
        o.optJSONObject("error")?.text("type") in setOf("overloaded_error", "rate_limit_error")

    /** Like optString, but nothing for a missing, null, empty or non-text value. */
    private fun JSONObject.text(name: String): String? = (opt(name) as? String)?.ifEmpty { null }
}

/** Puts the lines of a streamed answer ("server-sent events") together into events. */
class Events {
    private val data = StringBuilder()

    /** Takes the next line. Returns an event's data when this line ends one. */
    fun line(line: String): String? {
        if (line.isEmpty()) return end()
        if (line.startsWith("data:")) {
            if (data.isNotEmpty()) data.append('\n')
            data.append(line.removePrefix("data:").removePrefix(" "))
        }
        return null
    }

    /** What's left when the answer stops without an empty line. */
    fun end(): String? = data.toString().ifEmpty { null }.also { data.setLength(0) }
}

/**
 * Puts the pieces of one streamed answer back together into the message the server wants to see again,
 * and finds what the AI asked for in it.
 */
class Whole(private val kind: Kind) {
    private class Part(val block: JSONObject) {
        val json = StringBuilder()
    }

    private class Asked(var id: String) {
        val name = StringBuilder()
        val json = StringBuilder()
    }

    private val parts = sortedMapOf<Int, Part>() // Anthropic
    private val text = StringBuilder() // The others
    private val asked = mutableListOf<Pair<Int, Asked>>()

    /** Takes the data of one event. */
    fun take(data: String) {
        val o = try { JSONObject(data) } catch (_: Exception) { return }
        if (kind == Kind.OPENAI) openAi(o) else anthropic(o)
    }

    private fun anthropic(o: JSONObject) {
        val index = o.optInt("index", -1)
        when (o.optString("type")) {
            "content_block_start" -> o.optJSONObject("content_block")?.let { parts[index] = Part(it) }
            "content_block_delta" -> {
                val part = parts[index] ?: return
                val delta = o.optJSONObject("delta") ?: return
                fun add(name: String) = part.block.put(name, part.block.optString(name) + delta.optString(name))
                when (delta.optString("type")) {
                    "text_delta" -> add("text")
                    "thinking_delta" -> add("thinking")
                    "signature_delta" -> add("signature")
                    "input_json_delta" -> part.json.append(delta.optString("partial_json"))
                }
            }
        }
    }

    private fun openAi(o: JSONObject) {
        val choice = o.optJSONArray("choices")?.optJSONObject(0) ?: return
        val said = choice.optJSONObject("delta") ?: choice.optJSONObject("message") ?: return
        (said.opt("content") as? String)?.let(text::append)
        val calls = said.optJSONArray("tool_calls") ?: return
        for (i in 0 until calls.length()) {
            val call = calls.optJSONObject(i) ?: continue
            val index = call.optInt("index", i)
            val id = (call.opt("id") as? String).orEmpty()
            // Some servers give every call the same index, but never the same id.
            val now = asked.lastOrNull { it.first == index && (id.isEmpty() || it.second.id == id) }?.second
                ?: Asked(id.ifEmpty { "call_${asked.size}" }).also { asked += index to it }
            val function = call.optJSONObject("function") ?: continue
            if (now.name.isEmpty()) (function.opt("name") as? String)?.let(now.name::append)
            // Should be text with JSON in it. Some servers send the JSON itself.
            when (val more = function.opt("arguments")) {
                is String -> now.json.append(more)
                is JSONObject -> now.json.append(more.toString())
            }
        }
    }

    fun calls(): List<Call> = when (kind) {
        Kind.OPENAI -> asked.map { (_, a) -> call(a.id, a.name.toString(), a.json.toString()) }
        Kind.ANTHROPIC -> parts.values.filter { it.block.optString("type") == "tool_use" }.map {
            call(it.block.optString("id"), it.block.optString("name"),
                it.json.toString().ifEmpty { it.block.optJSONObject("input")?.toString().orEmpty() })
        }
    }

    private fun call(id: String, name: String, raw: String) = Call(id, name,
        try { JSONObject(raw.ifBlank { "{}" }) } catch (_: Exception) { null }, raw)

    /** Null if there's nothing worth keeping. An answer that broke off is kept without its calls. */
    fun message(withCalls: Boolean): String? {
        val calls = if (withCalls) calls() else emptyList()
        val o = JSONObject().put("role", "assistant")
        when (kind) {
            Kind.OPENAI -> {
                if (text.isBlank() && calls.isEmpty()) return null
                o.put("content", if (text.isEmpty()) JSONObject.NULL else text.toString())
                if (calls.isNotEmpty()) o.put("tool_calls", JSONArray(calls.map { call ->
                    JSONObject().put("id", call.id).put("type", "function").put("function", JSONObject()
                        .put("name", call.name)
                        // Broken JSON would make some servers refuse the whole chat.
                        .put("arguments", (call.input ?: JSONObject()).toString()))
                }))
            }
            Kind.ANTHROPIC -> {
                val content = JSONArray()
                var worth = false
                for (part in parts.values) when (part.block.optString("type")) {
                    "tool_use" -> calls.firstOrNull { it.id == part.block.optString("id") }?.let {
                        content.put(JSONObject(part.block.toString()).put("input", it.input ?: JSONObject()))
                        worth = true
                    }
                    // Empty text comes sometimes, but can't be sent back.
                    "text" -> if (part.block.optString("text").isNotBlank()) {
                        content.put(part.block)
                        worth = true
                    }
                    else -> content.put(part.block)
                }
                if (!worth) return null
                o.put("content", content)
            }
        }
        return o.toString()
    }
}
