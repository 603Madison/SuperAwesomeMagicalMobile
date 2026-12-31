// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// Signing in to SuperAwesomeMagicalHealth (D125): type the server's address, then a short code appears.
// You approve it on the server's /link page, on a phone or computer that's signed in already. A server
// that's too old for codes gets a name and password instead.
package org.superawesomemagical.flip.health

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import org.json.JSONObject
import org.superawesomemagical.flip.link.Address
import org.superawesomemagical.flip.link.Http
import org.superawesomemagical.flip.link.HttpError
import org.superawesomemagical.flip.link.SignInActivity
import org.superawesomemagical.flip.link.Work
import org.superawesomemagical.flip.ui.Dialogs
import org.superawesomemagical.flip.ui.Keys
import org.superawesomemagical.flip.ui.ListScreen
import org.superawesomemagical.flip.ui.Row
import org.superawesomemagical.flip.ui.Sam
import org.superawesomemagical.flip.ui.TclMenuBar
import org.superawesomemagical.flip.ui.softKeyBar
import java.util.concurrent.SynchronousQueue
import java.util.concurrent.TimeUnit

class SignIn : Activity() {
    private lateinit var sam: Sam
    private lateinit var work: Work
    private val main = Handler(Looper.getMainLooper())
    private var server = ""
    private var showingCode = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sam = Sam(this)
        work = Work(this)
        window.statusBarColor = sam.p.bg
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        choices()
        askServer()
    }

    override fun onDestroy() { super.onDestroy(); main.removeCallbacksAndMessages(null); work.close() }

    private fun choices(problem: String? = null) {
        showingCode = false
        main.removeCallbacksAndMessages(null)
        val rows = listOfNotNull(
            problem?.let { Row("That didn't work", it) },
            Row("Server", server.ifEmpty { "OK to type its address" }) { askServer() },
            if (server.isEmpty()) null else Row("Sign in with a code", "Approve it on another phone or a computer") { start() },
            if (server.isEmpty()) null else Row("Sign in with a password", "Typed on this phone") { askPassword() },
        )
        ListScreen(this, sam, "Sign in", "", "OK", "Back").run { attach(); show(rows, keepPosition = false) }
    }

    private fun askServer() = Dialogs.input(this, sam, "Your health server", server.removePrefix("https://"), "health.example.com", type = URL) { typed ->
        try { server = Address.clean(typed, Health.PORT) } catch (e: Address.Bad) { choices(e.message); return@input }
        start()
    }

    private fun start() {
        toast("Getting a code…")
        work.run({ Health.startCode(server) }, failed = {
            if ((it as? HttpError)?.code in setOf(404, 405)) {
                choices("This server can't do codes yet. Update it, or use a password.")
            } else choices(Http.words(it))
        }) { showCode(it) }
    }

    private fun showCode(code: Health.Companion.Code) {
        showingCode = true
        val bar = softKeyBar(sam, "", "", "Back")
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(sam.p.bg)
            addView(sam.title("Sign in").apply { setTextColor(sam.p.name) })
            addView(sam.text(14f).apply {
                text = "On your other phone or a computer, scan this, or open ${code.page.substringAfter("://")} and type:"
                setPadding(sam.dp(12), 0, sam.dp(12), sam.dp(4))
            })
            addView(sam.text(24f, 600, sam.p.date).apply { text = code.shown; gravity = Gravity.CENTER },
                LinearLayout.LayoutParams(MATCH_PARENT, sam.dp(32)))
            addView(ImageView(context).apply {
                setImageBitmap(SignInActivity.qr(code.link)); scaleType = ImageView.ScaleType.FIT_CENTER
                contentDescription = "QR code that opens the same page"
            }, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f).apply { setMargins(0, sam.dp(4), 0, sam.dp(6)) })
            addView(bar, LinearLayout.LayoutParams(MATCH_PARENT, sam.dp(30)))
        })
        if (TclMenuBar.label(this, "", "", "Back")) bar.visibility = View.GONE
        poll(code)
    }

    private fun poll(code: Health.Companion.Code): Unit = main.run {
        postDelayed({
            if (System.currentTimeMillis() > code.until) { choices("That code ran out. Get a new one."); return@postDelayed }
            work.run({ Health.pollCode(server, code) }, failed = {
                // A dropped connection isn't the end; a no from the server is.
                if (it is HttpError && it.code in 400..499 && it.code != 429) choices(Http.words(it)) else if (showingCode) poll(code)
            }) { if (it != null) done(it) else if (showingCode) poll(code) }
        }, code.seconds * 1000L)
    }

    private fun askPassword() = Dialogs.input(this, sam, "Your username", "", "Username", type = URL) { name ->
        Dialogs.input(this, sam, "Your password", "", "Password", type = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD) { password ->
            toast("Signing in…")
            work.run({ Health.password(server, name.trim(), password, ::askCode) }, failed = { choices(Http.words(it)) }) { if (it != null) done(it) }
        }
    }

    private fun askCode(): String? {
        val answer = SynchronousQueue<String>()
        runOnUiThread { Dialogs.input(this, sam, "Two-factor code", "", "6 digits", number = true) { answer.offer(it.trim(), 1, TimeUnit.SECONDS) } }
        return answer.poll(2, TimeUnit.MINUTES)
    }

    private fun done(signedIn: JSONObject) {
        if (signedIn.optBoolean("twoFactorSetupRequired")) return choices("Set up two-factor sign-in on the website first, then sign in here.")
        Health(this).save(server, signedIn)
        toast("Signed in")
        finish()
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (!Keys.isSoftRight(keyCode) && keyCode != KeyEvent.KEYCODE_BACK) return super.onKeyDown(keyCode, event)
        if (showingCode) choices() else finish()
        return true
    }

    private companion object { const val URL = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI }
}
