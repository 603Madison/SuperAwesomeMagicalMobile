// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// SAM House's main screen (D124): your favorites and how they are now. A number key or OK does the
// obvious thing (light on or off, door locked); the left soft key has the rest.
package org.superawesomemagical.flip.house

import android.app.Activity
import android.content.Intent
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.KeyEvent
import android.widget.Toast
import org.superawesomemagical.flip.link.Http
import org.superawesomemagical.flip.link.HttpError
import org.superawesomemagical.flip.link.Work
import org.superawesomemagical.flip.ui.Dialogs
import org.superawesomemagical.flip.ui.Keys
import org.superawesomemagical.flip.ui.ListScreen
import org.superawesomemagical.flip.ui.Row
import org.superawesomemagical.flip.ui.Sam

class MainActivity : Activity() {
    private lateinit var ha: Ha
    private lateinit var favorites: Favorites
    private lateinit var work: Work
    private lateinit var screen: ListScreen
    private val main = Handler(Looper.getMainLooper())
    private val states = HashMap<String, Thing?>()
    private val busy = HashSet<String>()
    private var problem: String? = null
    private var refreshing = false
    private val tick = Runnable { refresh() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        favorites = Favorites(this)
        work = Work(this, threads = 2)
    }

    override fun onResume() {
        super.onResume()
        ha = Ha(this)
        screen = ListScreen(this, Sam(this), "SAM House", if (ha.signedIn) "Options" else "", "OK", "Exit")
        window.statusBarColor = screen.sam.p.bg
        screen.attach()
        screen.show(rows(), keepPosition = false)
        refresh()
    }

    override fun onPause() { super.onPause(); main.removeCallbacks(tick) }
    override fun onDestroy() { super.onDestroy(); work.close() }

    private fun refresh() {
        main.removeCallbacks(tick)
        val ids = favorites.all().map { it.id }
        if (!ha.signedIn || ids.isEmpty() || refreshing) return
        refreshing = true
        work.run({ ids.associateWith { ha.state(it) } }, failed = {
            refreshing = false
            problem = Http.words(it)
            screen.update(rows())
            // Not again and again after a refused sign-in: Home Assistant counts those as attacks.
            if ((it as? HttpError)?.code != 401) main.postDelayed(tick, 20_000)
        }) {
            refreshing = false
            problem = null
            states.putAll(it)
            screen.update(rows())
            main.postDelayed(tick, 10_000)
        }
    }

    private fun rows(): List<Row> {
        if (!ha.signedIn) return listOf(
            Row("Sign in to Home Assistant", "You can do it on another phone or a computer") { startActivity(Intent(this, SignIn::class.java)) },
            Row("About") { about() },
        )
        val rows = mutableListOf<Row>()
        problem?.let { p -> rows += Row("Can't show what's on now", p) { if (p.endsWith("Sign in again.")) startActivity(Intent(this, SignIn::class.java)) else refresh() } }
        favorites.all().forEachIndexed { i, f ->
            val known = f.id in states
            val t = states[f.id]
            val line = if (f.id in busy) "…" else if (!known) (if (problem == null) "Checking…" else "Not known") else if (t == null) "Not in Home Assistant any more" else Things.words(t)
            rows += Row(f.name, line, icon = { dot(t != null && Things.isOn(t)) }, number = (i + 1).takeIf { it <= 9 }) { press(f) }
        }
        rows += Row("Add or remove", if (favorites.all().isEmpty()) "Choose what goes on keys 1 to 9" else null) { startActivity(Intent(this, PickActivity::class.java)) }
        rows += Row("Sign out", ha.server.substringAfter("://")) { signOut() }
        rows += Row("About") { about() }
        return rows
    }

    /** Filled when it's on, a ring when it isn't. The words say it too. */
    private fun dot(on: Boolean): Drawable {
        val sam = screen.sam
        val oval = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            if (on) setColor(0xFFFFC857.toInt()) else setColor(0)
            setStroke(sam.dp(2), if (on) 0xFFFFC857.toInt() else sam.p.quiet)
        }
        return InsetDrawable(oval, sam.dp(8))
    }

    private fun press(f: Favorite) {
        val t = states[f.id] ?: return toast(if (f.id in states) "Home Assistant doesn't have this any more." else "Still checking. Try again in a moment.")
        val act = Things.main(t)
        when {
            act != null -> ask(f, act)
            Things.more(t).isNotEmpty() -> options(f)
            else -> toast("${f.name}: ${Things.words(t)}")
        }
    }

    /** The questions some things need first: are you sure, and what's the code. */
    private fun ask(f: Favorite, act: Act) {
        fun code() = if (!act.code) run(f, act, null) else Dialogs.input(this, screen.sam, "Code for ${f.name}", "", "Code",
            type = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD) { run(f, act, it) }
        if (act.confirm == null) code()
        else Dialogs.message(this, screen.sam, act.label, act.confirm, yes = "Yes", no = "No") { code() }
    }

    private fun run(f: Favorite, act: Act, code: String?) {
        if (!busy.add(f.id)) return
        screen.update(rows())
        work.run({
            ha.act(f.id, act, code)
            // Many things take a moment to say they've changed.
            Thread.sleep(700)
            ha.state(f.id)
        }, failed = {
            busy -= f.id
            toast(Http.words(it))
            screen.update(rows())
        }) {
            busy -= f.id
            states[f.id] = it
            act.done?.let(::toast)
            screen.update(rows())
            main.removeCallbacks(tick); main.postDelayed(tick, 2_500)
        }
    }

    private fun options(f: Favorite) {
        val t = states[f.id]
        val acts = if (t == null) emptyList() else (listOfNotNull(Things.main(t)) + Things.more(t)).distinctBy { it.label }
        val rows = acts.map { a -> Row(a.label) { ask(f, a) } } + listOf(
            Row("Move up") { favorites.move(f.id, -1); screen.show(rows()) },
            Row("Move down") { favorites.move(f.id, 1); screen.show(rows()) },
            Row("Rename") { Dialogs.input(this, screen.sam, "Name", f.name, "Name") { n -> if (n.isNotBlank()) { favorites.rename(f.id, n.trim()); screen.show(rows()) } } },
            Row("Take off this screen") { favorites.remove(f.id); screen.show(rows()) },
        )
        Dialogs.list(this, screen.sam, f.name, rows.mapIndexed { i, r -> Row(r.title, number = (i + 1).takeIf { it <= 9 }, action = r.action) })
    }

    private fun signOut() = Dialogs.message(this, screen.sam, "Sign out?", "Your favorites stay on this phone.", yes = "Sign out", no = "Cancel") {
        work.run({ ha.signOut() }) { states.clear(); problem = null; onResume() }
    }

    private fun about() = Dialogs.message(this, screen.sam, "SAM House",
        "Your Home Assistant on number keys.\n\n1 to 9 do the obvious thing: a light goes on or off, a door locks. " +
        "Unlocking, opening a garage or gate, and turning an alarm off ask first.\n\nThe left soft key has more: brightness, temperature, moving and renaming.\n\n" +
        "It talks only to your own Home Assistant. It isn't made by or connected to the Home Assistant project.")

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        // Held down, a number key would switch a light on and off again.
        Keys.rowNumber(keyCode)?.let { if (event.repeatCount > 0 || screen.pickNumber(it)) return true }
        when {
            Keys.isSoftLeft(keyCode) -> {
                val i = screen.list.selectedItemPosition - if (problem != null) 1 else 0
                favorites.all().getOrNull(i)?.takeIf { ha.signedIn }?.let { options(it) }
            }
            Keys.isSoftRight(keyCode) || keyCode == KeyEvent.KEYCODE_BACK -> finish()
            else -> return super.onKeyDown(keyCode, event)
        }
        return true
    }
}
