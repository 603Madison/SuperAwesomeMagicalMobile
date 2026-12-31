// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// Signing in to Home Assistant (D124). The page on the flip only asks for the server's address, then
// sends the browser to Home Assistant's own sign-in page. So the password, passkey or single sign-on
// never passes through here: the flip gets a one-time code back, and swaps it for its own sign-in.
package org.superawesomemagical.flip.house

import android.text.InputType
import org.superawesomemagical.flip.link.Address
import org.superawesomemagical.flip.link.Answer
import org.superawesomemagical.flip.link.Http
import org.superawesomemagical.flip.link.PairServer
import org.superawesomemagical.flip.link.SignInActivity
import org.superawesomemagical.flip.ui.Dialogs
import java.util.UUID
import java.util.concurrent.SynchronousQueue

class SignIn : SignInActivity() {
    private val state = UUID.randomUUID().toString()
    @Volatile private var server = ""

    override fun answer(path: String, fields: Map<String, String>): Answer {
        val pair = pair ?: return Answer.page("")
        return when (path) {
            "go" -> try {
                val typed = Address.clean(fields["server"].orEmpty(), Ha.PORT)
                // Checked from here: the flip has to be able to reach it, not just the other device.
                Http.get("$typed/auth/providers")
                server = typed
                Answer.goTo("$typed/auth/authorize?" + Http.query(mapOf("response_type" to "code", "client_id" to pair.origin + "/",
                    "redirect_uri" to pair.address + "/back", "state" to state)))
            } catch (e: Exception) { first(fields["server"].orEmpty(), Http.words(e)) }
            "back" -> try {
                if (fields["state"] != state || server.isEmpty()) return first("", "That sign-in was for another time. Start again.")
                Ha(this).signIn(server, pair.origin + "/", fields["code"].orEmpty())
                signedIn()
                Answer.page(PairServer.page("Done", "<p>The flip phone is signed in. You can close this page.</p>"))
            } catch (e: Exception) { first(server, Http.words(e)) }
            else -> first("", null)
        }
    }

    private fun first(typed: String, problem: String?) = form("SAM House", "<p>Type the address you use for Home Assistant. " +
        "You sign in on Home Assistant's own page next, not here.</p>", "go",
        listOf(Field("server", "Address, like homeassistant.local:8123 or ha.example.com", value = typed)), "Next", problem)

    override fun typeHere() {
        val text = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        Dialogs.input(this, sam, "Home Assistant's address", "", "ha.example.com", type = text) { typed ->
            val server = try { Address.clean(typed, Ha.PORT) } catch (e: Address.Bad) { toast(e.message!!); return@input }
            Dialogs.input(this, sam, "Your username", "", "Username", type = text) { name ->
                Dialogs.input(this, sam, "Your password", "", "Password",
                    type = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD) { password -> send(server, name.trim(), password) }
            }
        }
    }

    private fun send(server: String, name: String, password: String) {
        toast("Signing in…")
        work.run({
            val code = Ha.passwordCode(server, name, password, ::askCode) ?: return@run false
            Ha(this).signIn(server, "$server/", code); true
        }, failed = { toast(Http.words(it)) }) { if (it) signedIn() }
    }

    /** Asks on the screen for the two-factor code, and waits for it here. Null if it's cancelled. */
    private fun askCode(): String? {
        val answer = SynchronousQueue<String>()
        runOnUiThread { Dialogs.input(this, sam, "Two-factor code", "", "6 digits", number = true) { answer.offer(it.trim(), 1, java.util.concurrent.TimeUnit.SECONDS) } }
        return answer.poll(2, java.util.concurrent.TimeUnit.MINUTES)
    }
}
