// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// SuperAwesomeMagicalHealth's API (its docs/API.md): the same small one its watch app uses for today
// and for logging, and its sign-in with a short code. Everything here waits for the network.
package org.superawesomemagical.flip.health

import android.content.Context
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import org.superawesomemagical.flip.link.Http
import org.superawesomemagical.flip.link.HttpError
import org.superawesomemagical.flip.link.Secrets
import java.io.IOException
import java.util.UUID

class Health(context: Context) {
    private val app = context.applicationContext
    private val secrets = Secrets(app)

    val server: String get() = secrets["server"].orEmpty()
    private val headers get() = mapOf("Authorization" to "Bearer ${secrets["token"].orEmpty()}")
    val signedIn get() = secrets["token"] != null

    fun save(server: String, signedIn: JSONObject) {
        secrets["server"] = server
        secrets["token"] = signedIn.getString("token")
    }

    fun signOut() {
        try { Http.post("$server/api/auth/logout", JSONObject(), headers) } catch (e: IOException) { /* it's gone from here either way */ }
        secrets.clear()
    }

    fun today(): Today = Today(Http.get("$server/api/watch/today", headers).json())
    fun imperial(): Boolean = Http.get("$server/api/profile", headers).json().optString("units") == "IMPERIAL"

    /** "Right now": the few live things. Needs nothing sealed; an older server may not have it. */
    fun now(): List<Now> = try {
        Http.get("$server/api/feed", headers).json().optJSONArray("now").objects().map { Now(it.optString("kind"), it.optString("title"), it.text("detail")) }
    } catch (e: HttpError) { if (e.code == 401) throw e else emptyList() }

    /** The day's insights, in the server's own words. */
    fun insights(): List<Pair<String, String>> = Http.get("$server/api/day/today", headers).json().optJSONArray("insights").objects()
        .map { it.optString("title") to it.optString("body") }

    // --- Logging. Everything goes through a list kept on the phone, so nothing is lost without a connection. ---

    /** What was logged here and not sent yet. */
    fun waiting(): List<JSONObject> = synchronized(lock) { queue().map { it.getJSONObject("log") } }

    fun log(entry: JSONObject) = synchronized(lock) {
        save(queue() + JSONObject().put("key", UUID.randomUUID().toString()).put("log", entry.put("at", System.currentTimeMillis())))
    }

    /**
     * Sends what's waiting, oldest first. Each has its own key, so the server counts it once even if
     * its answer got lost. Something the server refuses for good is dropped, and what it said is returned.
     */
    fun send(): String? = synchronized(sending) {
        var refused: String? = null
        while (signedIn) {
            val next = synchronized(lock) { queue().firstOrNull() } ?: break
            try {
                Http.post("$server/api/watch/log", next.getJSONObject("log"), headers + ("Idempotency-Key" to next.getString("key")))
            } catch (e: HttpError) {
                if (!givesUp(e.code)) throw e
                refused = e.message
            }
            synchronized(lock) { save(queue().filter { it.getString("key") != next.getString("key") }) }
        }
        refused
    }

    private fun queue(): List<JSONObject> = try { JSONArray(secrets["waiting"] ?: "[]").objects() } catch (e: Exception) { emptyList() }
    private fun save(q: List<JSONObject>) { secrets["waiting"] = if (q.isEmpty()) null else JSONArray(q).toString() }

    companion object {
        const val PORT = 8080
        private val lock = Any()
        private val sending = Any()
        val device: String get() = "Flip phone (${Build.MODEL})"

        /** Signed out, busy, locked or too often can still work later; any other 4xx never will. */
        fun givesUp(code: Int) = code in 400..499 && code !in setOf(401, 408, 409, 423, 425, 429)

        /** A code sign-in, started: what to show, and what to ask with. */
        class Code(val shown: String, val page: String, val link: String, val secret: String, val seconds: Int, val until: Long)

        fun startCode(server: String): Code = Http.post("$server/api/auth/device/start", JSONObject().put("deviceName", device)).json().run {
            Code(getString("userCode"), getString("verificationUri"), getString("verificationUriComplete"), getString("deviceCode"),
                optInt("interval", 5).coerceIn(1, 60), System.currentTimeMillis() + optInt("expiresIn", 600) * 1000L)
        }

        /** The sign-in once it's approved, null while it isn't. */
        fun pollCode(server: String, code: Code): JSONObject? {
            val r = Http.post("$server/api/auth/device/poll", JSONObject().put("deviceCode", code.secret)).json()
            return when (r.optString("status")) {
                "approved" -> r
                "pending", "slow_down" -> null
                else -> throw HttpError(403, r.text("message") ?: "That code ran out. Get a new one.")
            }
        }

        /** With a password. [ask] gets the two-factor code when the account has one; null cancels. */
        fun password(server: String, name: String, password: String, ask: () -> String?): JSONObject? {
            try {
                return Http.post("$server/api/auth/login", JSONObject().put("username", name).put("password", password)
                    .put("app", true).put("deviceName", device)).json()
            } catch (e: HttpError) {
                val step = e.body?.optJSONObject("secondStep") ?: throw e
                val code = ask() ?: return null
                return Http.post("$server/api/auth/login/code", JSONObject().put("token", step.getString("token")).put("code", code)).json()
            }
        }
    }
}

class Now(val kind: String, val title: String, val detail: String?)

/** Today in the size of a watch face (WatchToday). */
class Today(o: JSONObject) {
    class Dose(val medicationId: String, val scheduledFor: Long, val name: String, val time: String, val taken: Boolean)
    class Habit(val id: String, val name: String, val done: Boolean)

    val readiness = o.number("readiness"); val sleep = o.number("sleep"); val activity = o.number("activity")
    val steps = o.optInt("steps"); val stepGoal = o.optInt("stepGoal")
    val water = o.optBoolean("water", true); val waterMl = o.optInt("waterMl"); val waterGoal = o.optInt("waterGoal")
    val modules = o.optJSONArray("modules").let { a -> if (a == null) emptySet() else (0 until a.length()).map { a.optString(it) }.toSet() }
    val doses = o.optJSONArray("doses").objects().map { Dose(it.getString("medicationId"), it.getLong("scheduledFor"), it.optString("name"), it.optString("time"), it.optBoolean("taken")) }
    val habits = o.optJSONArray("habits").objects().map { Habit(it.getString("id"), it.optString("name"), it.optBoolean("done")) }
}

/** Amounts of water in the person's own units. The server keeps millilitres. */
object Water {
    private const val OUNCE = 29.5735
    fun choices(imperial: Boolean): List<Pair<String, Int>> =
        if (imperial) listOf(8, 12, 16, 20, 32).map { "$it oz" to ounces(it) } else listOf(200, 250, 350, 500, 750).map { "$it ml" to it }
    fun ounces(oz: Int) = Math.round(oz * OUNCE).toInt()
    fun say(ml: Int, imperial: Boolean) = if (imperial) "${Math.round(ml / OUNCE)} oz" else "%,d ml".format(ml)
}

private fun JSONObject.number(key: String): Int? = if (isNull(key)) null else optInt(key)
private fun JSONObject.text(key: String): String? = if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }
private fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
