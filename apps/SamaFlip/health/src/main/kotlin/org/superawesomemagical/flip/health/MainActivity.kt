// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// SAM Health's one screen (D125): today, and logging in two presses. Each kind of logging keeps its
// number whatever features are on, so the fingers can learn them.
package org.superawesomemagical.flip.health

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.widget.Toast
import org.json.JSONObject
import org.superawesomemagical.flip.link.Http
import org.superawesomemagical.flip.link.Work
import org.superawesomemagical.flip.ui.Dialogs
import org.superawesomemagical.flip.ui.Keys
import org.superawesomemagical.flip.ui.ListScreen
import org.superawesomemagical.flip.ui.Row
import org.superawesomemagical.flip.ui.Sam

class MainActivity : Activity() {
    private lateinit var health: Health
    private lateinit var work: Work
    private lateinit var screen: ListScreen
    private var today: Today? = null
    private var now: List<Now> = emptyList()
    private var problem: String? = null
    private val prefs get() = getSharedPreferences("health", Context.MODE_PRIVATE)
    private val imperial get() = prefs.getBoolean("imperial", false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        health = Health(this)
        work = Work(this)
    }

    override fun onResume() {
        super.onResume()
        screen = ListScreen(this, Sam(this), "Today", if (health.signedIn) "Refresh" else "", "OK", "Exit")
        window.statusBarColor = screen.sam.p.bg
        screen.attach()
        screen.show(rows(), keepPosition = false)
        refresh()
    }

    override fun onDestroy() { super.onDestroy(); work.close() }

    private fun refresh() {
        if (!health.signedIn) return
        work.run({
            val refused = health.send()
            val t = health.today()
            Triple(refused, t, health.now()).also { prefs.edit().putBoolean("imperial", health.imperial()).apply() }
        }, failed = { problem = Http.words(it); screen.show(rows()) }) { (refused, t, live) ->
            problem = null; today = t; now = live
            screen.show(rows())
            refused?.let { toast("The server didn't take something: $it") }
        }
    }

    private fun rows(): List<Row> {
        if (!health.signedIn) return listOf(
            Row("Sign in to your health server", "You approve it on another phone or a computer") { startActivity(Intent(this, SignIn::class.java)) },
            Row("About") { about() },
        )
        val rows = mutableListOf<Row>()
        val waiting = health.waiting()
        problem?.let { rows += Row("Can't check today", it) { refresh() } }
        if (waiting.isNotEmpty()) rows += Row("${waiting.size} waiting to be sent", "Kept on this phone until there's a connection") { refresh() }
        val t = today
        if (t == null) { if (problem == null) rows += Row("Checking today…") } else {
            val scores = listOfNotNull(t.readiness?.let { "Readiness $it" }, t.sleep?.let { "Sleep $it" }, t.activity?.let { "Activity $it" })
            val steps = "%,d".format(t.steps) + (if (t.stepGoal > 0) " of %,d".format(t.stepGoal) else "") + " steps"
            rows += Row(scores.joinToString(" · ").ifEmpty { "No scores yet today" }, steps) { insights() }
        }
        // Doses are under Medicine already.
        now.filter { !it.kind.startsWith("DOSE") }.forEach { n -> rows += Row(n.title, n.detail) { Dialogs.message(this, screen.sam, n.title, n.detail ?: "Open SuperAwesomeMagicalHealth on your main phone for more.") } }

        fun sum(kind: String) = waiting.filter { it.optString("kind") == kind }.sumOf { it.optInt("value") }
        if (t?.water != false) rows += Row("Water", t?.let { Water.say(it.waterMl + sum("WATER"), imperial) + if (it.waterGoal > 0) " of " + Water.say(it.waterGoal, imperial) else "" }, number = 1) { water() }
        if (t == null) return rows + account()
        if ("MIND" in t.modules) rows += Row("Mood", "How are you right now?", number = 2) { mood() }
        val taken = waiting.filter { it.optString("kind") == "DOSE_TAKEN" }.map { it.optString("ref") }
        fun isTaken(d: Today.Dose) = d.taken || "${d.medicationId}@${d.scheduledFor}" in taken
        if (t.doses.isNotEmpty()) rows += Row("Medicine", "${t.doses.count(::isTaken)} of ${t.doses.size} taken today", number = 3) { doses(t, ::isTaken) }
        if (t.habits.isNotEmpty()) rows += Row("Habits", "${t.habits.count { it.done }} of ${t.habits.size} done today", number = 4) { habits(t) }
        if (more(t).isNotEmpty()) rows += Row("Log something else", more(t).joinToString(", ") { it.title.toString().lowercase() }, number = 5) { pick("Log", more(t)) }
        return rows + account()
    }

    private fun account() = listOf(
        Row("Sign out", health.server.substringAfter("://")) {
            val lost = health.waiting().size
            Dialogs.message(this, screen.sam, "Sign out?", if (lost > 0) "$lost not sent yet will be lost." else "You can sign in again any time.", yes = "Sign out", no = "Cancel") {
                work.run({ health.signOut() }) { today = null; now = emptyList(); problem = null; onResume() }
            }
        },
        Row("About") { about() },
    )

    private fun pick(title: String, rows: List<Row>) = Dialogs.list(this, screen.sam, title,
        rows.mapIndexed { i, r -> Row(r.title, r.subtitle, number = (i + 1).takeIf { it <= 9 }, action = r.action) })

    private fun water() = pick("Water", Water.choices(imperial).map { (name, ml) -> Row(name) { log("Water: $name", "WATER", ml) } } +
        Row("Another amount") {
            Dialogs.input(this, screen.sam, if (imperial) "How many ounces?" else "How many ml?", "", "", number = true) { typed ->
                val n = typed.toIntOrNull() ?: return@input
                val ml = if (imperial && n < 1000) Water.ounces(n) else n
                if (ml in 1..3000) log("Water: ${Water.say(ml, imperial)}", "WATER", ml) else toast("That's more than fits in one go.")
            }
        })

    // Best first would nudge; this is the order the server counts in.
    private fun mood() = pick("How are you?", listOf("Very low", "Low", "Okay", "Good", "Great").mapIndexed { i, s -> Row(s) { log("Mood: ${s.lowercase()}", "MOOD", i + 1) } })

    private fun doses(t: Today, isTaken: (Today.Dose) -> Boolean) = pick("Medicine", t.doses.map { d ->
        Row((if (isTaken(d)) "✓ " else "") + d.name, d.time + if (isTaken(d)) " · taken" else "") {
            // Asked first: a dose can't be taken back from here.
            if (isTaken(d)) toast("Already marked as taken.")
            else Dialogs.message(this, screen.sam, "Taken?", "${d.name}, ${d.time}.\n\nThis marks it as taken now.", yes = "Taken", no = "Cancel") {
                log("${d.name}: taken", "DOSE_TAKEN", null, "${d.medicationId}@${d.scheduledFor}")
            }
        }
    })

    private fun habits(t: Today) = pick("Habits", t.habits.map { h ->
        Row((if (h.done) "✓ " else "") + h.name, if (h.done) "Done. OK undoes it" else null) {
            log("${h.name}: ${if (h.done) "not done" else "done"}", "HABIT", if (h.done) 0 else 1, h.id)
        }
    })

    private fun more(t: Today): List<Row> {
        val rows = mutableListOf<Row>()
        if ("NUTRITION" in t.modules) rows += Row("Coffee") { log("Coffee", "COFFEE", null) }
        if ("CONTINENCE" in t.modules) {
            rows += Row("Bathroom") { log("Bathroom", "TOILET", null) }
            rows += Row("Bowel movement") { log("Bowel movement", "BOWEL", null) }
            rows += Row("Leak") { log("Leak", "LEAK", null) }
        }
        if ("SYMPTOMS" in t.modules) rows += Row("Symptom") { symptom() }
        return rows
    }

    private fun symptom() = pick("Which one?", listOf("Headache", "Pain", "Nausea", "Fatigue", "Dizziness").map { s -> Row(s) { howBad(s) } } +
        Row("Something else") { Dialogs.input(this, screen.sam, "Symptom", "", "In a word or two") { if (it.isNotBlank()) howBad(it.trim().take(60)) } })

    private fun howBad(s: String) = pick(s, listOf("A little" to 2, "Some" to 5, "A lot" to 8).map { (word, n) -> Row(word) { log("$s: ${word.lowercase()}", "SYMPTOM", n, s) } })

    /** Kept first, then sent: it's logged at the moment of the press, with or without a connection. */
    private fun log(said: String, kind: String, value: Int?, ref: String? = null) {
        work.run({
            health.log(JSONObject().put("kind", kind).putOpt("value", value).putOpt("ref", ref))
            try { health.send() to true } catch (e: java.io.IOException) { SendJob.plan(this); null to false }
        }, failed = { toast("That couldn't be saved.") }) { (refused, sent) ->
            toast(refused ?: if (sent) "$said ✓" else "$said ✓ It's sent when there's a connection.")
            if (sent) refresh() else screen.show(rows())
        }
    }

    private fun insights() {
        toast("Looking…")
        work.run({ health.insights() }, failed = { toast(Http.words(it)) }) { list ->
            Dialogs.message(this, screen.sam, "Today", list.joinToString("\n\n") { (title, body) -> "$title\n$body" }.ifEmpty { "Nothing to point out today." })
        }
    }

    private fun about() = Dialogs.message(this, screen.sam, "SAM Health",
        "Today's numbers and quick logging, for your own SuperAwesomeMagicalHealth server.\n\n" +
        "1 water, 2 mood, 3 medicine, 4 habits, 5 the rest. You only see what's turned on in the main app.\n\n" +
        "It talks only to your server. This isn't a medical device, and it doesn't remind you about medicine.")

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        Keys.rowNumber(keyCode)?.let { if (event.repeatCount > 0 || screen.pickNumber(it)) return true }
        when {
            Keys.isSoftLeft(keyCode) -> refresh()
            Keys.isSoftRight(keyCode) || keyCode == KeyEvent.KEYCODE_BACK -> finish()
            else -> return super.onKeyDown(keyCode, event)
        }
        return true
    }
}
