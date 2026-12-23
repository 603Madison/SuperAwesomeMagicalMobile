// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.ai

import org.json.JSONArray
import org.json.JSONObject

/** Which way of talking a server uses. */
enum class Kind { OPENAI, ANTHROPIC }

data class Turn(val fromAi: Boolean, val text: String)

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
        turns.isNotEmpty() && !turns.first().fromAi && !turns.last().fromAi &&
            turns.none { it.text.isBlank() } &&
            turns.sumOf { it.text.length.toLong() } + (instructions?.length ?: 0) <= MAX_LETTERS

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

    fun body(kind: Kind, model: Model, instructions: String?, turns: List<Turn>): String {
        val messages = JSONArray()
        val root = JSONObject().put("model", model.id).put("stream", true)
        if (!instructions.isNullOrBlank()) when (kind) {
            Kind.OPENAI -> messages.put(message("system", instructions))
            Kind.ANTHROPIC -> root.put("system", instructions)
        }
        for (turn in turns) messages.put(message(if (turn.fromAi) "assistant" else "user", turn.text))
        // Anthropic wants a limit. Others have their own, which is the better choice for them.
        if (kind == Kind.ANTHROPIC) {
            root.put("max_tokens", if (model.maxOutput > 0) minOf(model.maxOutput, MOST_OUTPUT) else ANTHROPIC_OUTPUT)
        }
        return root.put("messages", messages).toString()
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
