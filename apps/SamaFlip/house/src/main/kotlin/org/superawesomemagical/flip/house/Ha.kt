// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// Home Assistant's REST API (developers.home-assistant.io/docs/api/rest) and its sign-in
// (…/docs/auth_api). Everything here waits for the network: call it off the main thread.
package org.superawesomemagical.flip.house

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import org.superawesomemagical.flip.link.Http
import org.superawesomemagical.flip.link.HttpError
import org.superawesomemagical.flip.link.Reply
import org.superawesomemagical.flip.link.Secrets
import java.io.IOException

class Ha(context: Context) {
    private val secrets = Secrets(context)

    /** The sign-in: server, client (who we said we were), and refresh (or a long-lived token). */
    private var saved: JSONObject? = secrets["ha"]?.let { try { JSONObject(it) } catch (e: Exception) { null } }

    val signedIn get() = saved != null
    val server get() = saved?.optString("server").orEmpty()

    /** Swaps the one-time code for a sign-in. */
    fun signIn(server: String, client: String, code: String) {
        val r = Http.form("$server/auth/token", mapOf("grant_type" to "authorization_code", "code" to code, "client_id" to client)).json()
        save(JSONObject().put("server", server).put("client", client).put("refresh", r.getString("refresh_token")))
        remember(r)
    }

    /** With a long-lived access token, made on your profile page in Home Assistant. */
    fun signInWithToken(server: String, token: String) {
        Http.get("$server/api/config", mapOf("Authorization" to "Bearer $token"))
        save(JSONObject().put("server", server).put("token", token))
    }

    fun signOut() {
        val s = saved ?: return
        try {
            if (s.has("refresh")) Http.form("$server/auth/token", mapOf("action" to "revoke", "token" to s.getString("refresh")))
        } catch (e: IOException) { /* offline: it's gone from this phone either way */ }
        save(null)
        access = null
    }

    private fun save(s: JSONObject?) { saved = s; secrets["ha"] = s?.toString() }

    fun states(): List<Thing> = authed { h -> Http.get("$server/api/states", h) }.array().let { a -> (0 until a.length()).map { thing(a.getJSONObject(it)) } }

    /** Null when Home Assistant doesn't have it any more. */
    fun state(id: String): Thing? = try { thing(authed { h -> Http.get("$server/api/states/$id", h) }.json()) }
        catch (e: HttpError) { if (e.code == 404) null else throw e }

    fun act(id: String, act: Act, code: String? = null) {
        val body = JSONObject(act.data).put("entity_id", id)
        if (code != null) body.put("code", code)
        authed { h -> Http.post("$server/api/services/${id.substringBefore('.')}/${act.service}", body, h) }
    }

    /**
     * Each thing's room, without the ones hidden in Home Assistant. Only an administrator's account
     * may ask (it's a template); for anyone else it's null, and the app sorts by kind instead.
     */
    fun rooms(): Map<String, String>? = try {
        authed { h -> Http.post("$server/api/template", JSONObject().put("template", ROOMS), h) }.text.lines()
            .filter { '|' in it }.associate { it.substringBefore('|').trim() to it.substringAfter('|').trim() }
    } catch (e: HttpError) { null }

    private fun thing(o: JSONObject) = Thing(o.getString("entity_id"), o.optString("state"), o.optJSONObject("attributes") ?: JSONObject())

    // --- Access tokens: short-lived, kept in memory only ---

    private fun authed(call: (Map<String, String>) -> Reply): Reply {
        try { return call(header(false)) } catch (e: HttpError) { if (e.code != 401) throw e }
        // It can run out early: Home Assistant restarted, or this phone's clock is off.
        return call(header(true))
    }

    private fun header(renew: Boolean): Map<String, String> = synchronized(lock) {
        val s = saved ?: throw IOException("Sign in first.")
        s.optString("token").takeIf { it.isNotEmpty() }?.let { return mapOf("Authorization" to "Bearer $it") }
        val now = System.currentTimeMillis()
        if (renew || access == null || now > accessUntil) {
            try {
                remember(Http.form("$server/auth/token", mapOf("grant_type" to "refresh_token",
                    "refresh_token" to s.getString("refresh"), "client_id" to s.getString("client"))).json())
            } catch (e: HttpError) {
                if (e.code == 400) throw HttpError(401, "Home Assistant ended this sign-in. Sign in again.") else throw e
            }
        }
        mapOf("Authorization" to "Bearer $access")
    }

    private fun remember(r: JSONObject) {
        access = r.getString("access_token")
        accessUntil = System.currentTimeMillis() + (r.optLong("expires_in", 1800) - 60) * 1000
    }

    companion object {
        const val PORT = 8123
        private val lock = Any()
        // Shared by the screens, so opening one doesn't ask for a new token.
        @Volatile private var access: String? = null
        @Volatile private var accessUntil = 0L

        private const val ROOMS = "{% for s in states if not is_hidden_entity(s.entity_id) %}{{ s.entity_id }}|{{ area_name(s.entity_id) or '' }}\n{% endfor %}"

        /** Signs in with a name and password typed here. [ask] gets a two-factor code when it's wanted. */
        fun passwordCode(server: String, name: String, password: String, ask: () -> String?): String? {
            val client = "$server/"
            val start = Http.post("$server/auth/login_flow", JSONObject().put("client_id", client)
                .put("handler", JSONArray(listOf("homeassistant", JSONObject.NULL))).put("redirect_uri", client)).json()
            val flow = "$server/auth/login_flow/${start.getString("flow_id")}"
            var step = Http.post(flow, JSONObject().put("client_id", client).put("username", name).put("password", password)).json()
            var tries = 0
            while (step.optString("type") == "form") {
                if (step.optString("step_id") != "mfa") throw IOException("That name or password isn't right.")
                if (tries++ == 3) throw IOException("That code isn't right.")
                val code = ask() ?: return null
                step = Http.post(flow, JSONObject().put("client_id", client).put("code", code)).json()
            }
            if (step.optString("type") != "create_entry") throw IOException("Home Assistant didn't accept that sign-in.")
            return step.getString("result")
        }
    }
}
