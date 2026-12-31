// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// Choosing favorites: by room, by kind, or by part of a name. OK adds a thing or takes it off.
package org.superawesomemagical.flip.house

import android.app.Activity
import android.os.Bundle
import android.view.KeyEvent
import org.superawesomemagical.flip.link.Http
import org.superawesomemagical.flip.link.Work
import org.superawesomemagical.flip.ui.Dialogs
import org.superawesomemagical.flip.ui.Keys
import org.superawesomemagical.flip.ui.ListScreen
import org.superawesomemagical.flip.ui.Row
import org.superawesomemagical.flip.ui.Sam

class PickActivity : Activity() {
    private lateinit var favorites: Favorites
    private lateinit var work: Work
    private lateinit var screen: ListScreen
    private var things: List<Thing> = emptyList()
    private var rooms: Map<String, String> = emptyMap()

    /** The list being looked at, or null for the first page; and where the first page was left. */
    private var open: Pair<String, List<Thing>>? = null
    private var firstPosition = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        favorites = Favorites(this)
        work = Work(this)
        draw("Add or remove", listOf(Row("Asking Home Assistant…", "This takes a few seconds")))
        load()
    }

    override fun onDestroy() { super.onDestroy(); work.close() }

    private fun load() {
        val ha = Ha(this)
        work.run({ ha.states() to ha.rooms() }, failed = {
            draw("Add or remove", listOf(Row("That didn't work", Http.words(it)), Row("Try again") { load() }))
        }) { (all, where) ->
            rooms = where.orEmpty()
            // Without the ones hidden in Home Assistant, when we know which those are.
            things = all.filter { it.domain in Things.SHOWN && (where == null || it.id in where) }.sortedBy { it.name.lowercase() }
            first()
        }
    }

    private fun draw(title: String, rows: List<Row>, position: Int = 0) {
        screen = ListScreen(this, Sam(this), title, "Find", if (open == null) "Open" else "Choose", "Back")
        window.statusBarColor = screen.sam.p.bg
        screen.attach()
        screen.show(rows, keepPosition = false)
        if (position > 0) screen.select(position)
    }

    private fun first() {
        open = null
        val rows = mutableListOf(Row("Find by name", "Type part of it") { find() })
        fun group(name: String, list: List<Thing>) { if (list.isNotEmpty()) rows += Row(name, "${list.size}") { firstPosition = screen.list.selectedItemPosition; show(name, list) } }
        // Sensors would drown the rooms' lights and locks, so they're only under their kind.
        val sensors = Things.KINDS["Sensors"]!!
        rooms.values.filter { it.isNotEmpty() }.distinct().sortedBy { it.lowercase() }.forEach { room ->
            group(room, things.filter { rooms[it.id] == room && it.domain !in sensors })
        }
        Things.KINDS.forEach { (kind, domains) -> group(kind, things.filter { it.domain in domains }) }
        if (things.isEmpty()) rows += Row("Nothing here yet", "Home Assistant has nothing to switch")
        draw("Add or remove", rows, firstPosition)
    }

    private fun show(title: String, list: List<Thing>) {
        open = title to list
        draw(title, rows(list))
    }

    private fun rows(list: List<Thing>): List<Row> = list.map { t ->
        val on = favorites.has(t.id)
        val room = rooms[t.id].orEmpty().takeIf { it != open?.first }.orEmpty()
        Row((if (on) "✓ " else "") + t.name, listOf(room, Things.words(t)).filter { it.isNotEmpty() }.joinToString(" · ")) {
            if (on) favorites.remove(t.id) else favorites.add(Favorite(t.id, t.name))
            screen.update(rows(list))
        }
    }.ifEmpty { listOf(Row("Nothing found", "Try fewer letters")) }

    private fun find() = Dialogs.input(this, screen.sam, "Find", "", "kitchen") { typed ->
        val words = typed.lowercase().split(' ').filter { it.isNotBlank() }
        if (words.isNotEmpty()) show("\"${typed.trim()}\"", things.filter { t ->
            val text = "${t.name} ${rooms[t.id].orEmpty()}".lowercase()
            words.all { it in text }
        })
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when {
            Keys.isSoftLeft(keyCode) -> if (things.isNotEmpty()) find()
            Keys.isSoftRight(keyCode) || keyCode == KeyEvent.KEYCODE_BACK -> if (open != null) first() else finish()
            else -> return super.onKeyDown(keyCode, event)
        }
        return true
    }
}
