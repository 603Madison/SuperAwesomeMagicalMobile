// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// Signing in to Immich (D126): paste an API key on another phone or computer, or type an email and
// password here. A key is better: it can be limited to looking and adding, so it can't delete anything.
package org.superawesomemagical.flip.photos

import android.text.InputType
import org.superawesomemagical.flip.link.Address
import org.superawesomemagical.flip.link.Answer
import org.superawesomemagical.flip.link.Http
import org.superawesomemagical.flip.link.PairServer
import org.superawesomemagical.flip.link.SignInActivity
import org.superawesomemagical.flip.ui.Dialogs

class SignIn : SignInActivity() {
    override fun answer(path: String, fields: Map<String, String>): Answer = when (path) {
        "go" -> try {
            val server = Address.clean(fields["server"].orEmpty(), Immich.PORT)
            Http.get("$server/api/server/ping")
            second(server, null)
        } catch (e: Exception) {
            form("SAM Photos", "", "go", listOf(server(fields["server"].orEmpty())), "Next", Http.words(e))
        }
        "key" -> {
            val server = fields["server"].orEmpty()
            try {
                Immich.saveKey(this, Address.clean(server, Immich.PORT), fields["key"].orEmpty().trim())
                signedIn()
                Answer.page(PairServer.page("Done", "<p>The flip phone is signed in. You can close this page.</p>"))
            } catch (e: Exception) { second(server, Http.words(e)) }
        }
        else -> form("SAM Photos", "<p>Type the address you use for Immich.</p>", "go", listOf(server("")), "Next")
    }

    private fun server(now: String) = Field("server", "Address, like photos.example.com or 192.168.1.20:2283", value = now)

    private fun second(server: String, problem: String?): Answer {
        val s = PairServer.escape(server)
        return form("Make a key", "<p>1. Open <a href=\"$s/user-settings?isOpen=api-keys\" target=_blank rel=noreferrer>your keys in Immich</a> and choose <b>New API key</b>.</p>" +
            "<p>2. Name it Flip phone. Choose only these: <b>${Immich.PERMISSIONS.joinToString("</b>, <b>")}</b>.</p><p>3. Paste the key here.</p>" +
            "<p class=small>The key goes to the flip phone over your own Wi-Fi, not encrypted. Do this at home, not on public Wi-Fi.</p>",
            "key", listOf(Field("server", "Server", value = server), Field("key", "Key", type = "password")), "Sign in", problem)
    }

    override fun typeHere() {
        val text = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        Dialogs.input(this, sam, "Immich's address", "", "photos.example.com", type = text) { typed ->
            val server = try { Address.clean(typed, Immich.PORT) } catch (e: Address.Bad) { toast(e.message!!); return@input }
            Dialogs.input(this, sam, "Your email", "", "Email", type = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS) { email ->
                Dialogs.input(this, sam, "Your password", "", "Password", type = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD) { password ->
                    toast("Signing in…")
                    work.run({ Immich.savePassword(this, server, email.trim(), password) }, failed = { toast(Http.words(it)) }) { signedIn() }
                }
            }
        }
    }
}
