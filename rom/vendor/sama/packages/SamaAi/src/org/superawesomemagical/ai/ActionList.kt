// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.ai

import org.json.JSONArray
import org.json.JSONObject

/** Something the AI can be told about and ask for. The same three things as a tool in MCP. */
data class Tool(val name: String, val description: String, val schema: String)

/** Whether the AI may do something: not at all, after asking each time, or right away. */
enum class Mode { OFF, ASK, GO }

/** What the AI asked for, checked. */
sealed class Wanted {
    data class Light(val on: Boolean) : Wanted()
    data class Timer(val seconds: Int, val label: String) : Wanted()
    data class Alarm(val hour: Int, val minute: Int, val label: String) : Wanted()
    data class OpenApp(val name: String) : Wanted()
    data class OpenSettings(val page: String) : Wanted()
    data class Message(val to: String, val text: String) : Wanted()
    data class Volume(val percent: Int) : Wanted()
    object Status : Wanted()
}

/** The AI asked for something that doesn't exist or makes no sense. It's told [message]. */
class BadWish(message: String) : Exception(message)

/**
 * Everything the AI can ask this phone to do. No Android code here: Phone.kt does the doing.
 *
 * What's deliberately not here: calls, sending anything, paying, deleting, installing, changing
 * security settings, and reading messages, contacts, notifications or the screen.
 */
enum class Action(val id: String, private val description: String, private val inputs: Map<String, JSONObject>,
    private val required: List<String>) {

    LIGHT("flashlight", "Turns the phone's flashlight on or off. Use it when the person asks for light.",
        mapOf("on" to input("boolean", "true turns it on, false turns it off")), listOf("on")),

    TIMER("set_timer", "Starts a timer in the phone's clock app. Use it when the person wants to be told " +
        "after some time, like \"in 10 minutes\". For a time of day, use set_alarm.",
        mapOf("seconds" to input("integer", "How long, in seconds. At most 86400 (24 hours)."),
            "label" to input("string", "What it's for, in a few words. Leave it out if the person didn't say.")),
        listOf("seconds")),

    ALARM("set_alarm", "Sets an alarm in the phone's clock app for the next time it's this time of day. " +
        "It can't set an alarm more than 24 hours ahead.",
        mapOf("hour" to input("integer", "0 to 23"), "minute" to input("integer", "0 to 59"),
            "label" to input("string", "What it's for, in a few words. Leave it out if the person didn't say.")),
        listOf("hour", "minute")),

    APP("open_app", "Opens an app on the phone. Use it when the person asks to open or start an app.",
        mapOf("name" to input("string", "The app's name, as the person said it")), listOf("name")),

    SETTINGS("open_settings", "Opens a page in the phone's settings, so the person can change something there. " +
        "It changes nothing itself.",
        mapOf("page" to input("string", "Which page").put("enum", JSONArray(PAGES))), listOf("page")),

    MESSAGE("write_message", "Opens the messages app with a text message filled in. It does not send it: the " +
        "person reads it and sends it, or not. Use it when the person wants help writing a text message.",
        mapOf("text" to input("string", "The whole message"),
            "to" to input("string", "The phone number. Leave it out if the person didn't give a number: " +
                "they can pick who it's for in the messages app.")),
        listOf("text")),

    VOLUME("set_volume", "Sets how loud music and videos are. It doesn't change the ringtone or alarms.",
        mapOf("percent" to input("integer", "0 (silent) to 100 (loudest)")), listOf("percent")),

    STATUS("phone_status", "Tells you the phone's date and time, battery level, and whether it's on silent. " +
        "Use it when you need one of these to answer.", emptyMap(), emptyList());

    val tool: Tool
        get() = Tool(id, description, JSONObject().put("type", "object")
            .put("properties", JSONObject().also { all -> inputs.forEach { (name, what) -> all.put(name, what) } })
            .put("required", JSONArray(required)).put("additionalProperties", false).toString())

    /** Throws [BadWish] if it can't be done like this. */
    fun check(asked: JSONObject): Wanted = when (this) {
        LIGHT -> Wanted.Light(yesNo(asked, "on"))
        TIMER -> Wanted.Timer(number(asked, "seconds", 1..86_400), label(asked))
        ALARM -> Wanted.Alarm(number(asked, "hour", 0..23), number(asked, "minute", 0..59), label(asked))
        APP -> Wanted.OpenApp(line(asked, "name").ifEmpty { throw BadWish("\"name\" is missing.") })
        SETTINGS -> Wanted.OpenSettings(line(asked, "page").also {
            if (it !in PAGES) throw BadWish("\"page\" must be one of: ${PAGES.joinToString()}.")
        })
        MESSAGE -> {
            val text = (asked.opt("text") as? String).orEmpty().filterNot(::isHidden).trim()
            if (text.isEmpty()) throw BadWish("\"text\" is missing.")
            if (text.length > MAX_MESSAGE) throw BadWish("\"text\" must be at most $MAX_MESSAGE letters.")
            val to = line(asked, "to")
            if (to.isNotEmpty() && !NUMBER.matches(to)) {
                throw BadWish("\"to\" must be a phone number. Without one, leave it out.")
            }
            Wanted.Message(to, text)
        }
        VOLUME -> Wanted.Volume(number(asked, "percent", 0..100))
        STATUS -> Wanted.Status
    }

    companion object {
        private const val MAX_LINE = 80
        private const val MAX_MESSAGE = 2_000
        private val NUMBER = Regex("\\+?[0-9][0-9 ()-]{1,24}")

        fun of(id: String): Action? = entries.firstOrNull { it.id == id }

        /**
         * Which of these app names is the one someone means, or null if there's none or it isn't clear.
         * The AI never gets the list.
         */
        fun findApp(names: List<String>, wanted: String): Int? {
            fun plain(s: String) = s.lowercase().filter { it.isLetterOrDigit() }
            val want = plain(wanted).ifEmpty { return null }
            val all = names.map(::plain)
            for (fits in listOf<(String) -> Boolean>({ it == want }, { it.startsWith(want) }, { want in it })) {
                val found = all.indices.filter { fits(all[it]) }
                if (found.isNotEmpty()) return found.singleOrNull()
            }
            return null
        }

        // Models on home servers often write true as "true" and 5 as "5" or 5.0.
        private fun yesNo(o: JSONObject, name: String): Boolean = when (o.opt(name)?.toString()?.lowercase()) {
            "true" -> true
            "false" -> false
            else -> throw BadWish("\"$name\" must be true or false.")
        }

        private fun number(o: JSONObject, name: String, range: IntRange): Int {
            val n = o.opt(name)?.toString()?.toDoubleOrNull()
            if (n == null || n != Math.rint(n) || n < range.first || n > range.last) {
                throw BadWish("\"$name\" must be a whole number from ${range.first} to ${range.last}.")
            }
            return n.toInt()
        }

        private fun label(o: JSONObject) = line(o, "label")

        /** One short line. People see it when we ask them, so it can't hide anything. */
        private fun line(o: JSONObject, name: String): String = (o.opt(name) as? String).orEmpty()
            .replace(Regex("\\s+"), " ").filterNot(::isHidden).trim().take(MAX_LINE)

        /** Letters nobody can see, or that turn the text after them around. */
        private fun isHidden(c: Char): Boolean = when (Character.getType(c).toByte()) {
            Character.CONTROL -> c != '\n'
            // Two of these hold emoji and some scripts together.
            Character.FORMAT -> c != '\u200C' && c != '\u200D'
            else -> false
        }
    }
}

/** The settings pages that can be opened. Phone.kt knows where they are. */
val PAGES = listOf("main", "wifi", "bluetooth", "mobile_network", "display", "sound", "do_not_disturb",
    "battery", "apps", "notifications", "location", "accessibility", "date_and_time", "storage")

private fun input(type: String, description: String) = JSONObject().put("type", type).put("description", description)
