// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// The things on the main screen, in order. The first nine are on the number keys.
package org.superawesomemagical.flip.house

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class Favorite(val id: String, val name: String)

class Favorites(context: Context) {
    private val prefs = context.getSharedPreferences("favorites", Context.MODE_PRIVATE)

    fun all(): List<Favorite> = JSONArray(prefs.getString("list", "[]")).let { a ->
        (0 until a.length()).map { a.getJSONObject(it).run { Favorite(getString("id"), getString("name")) } }
    }

    fun save(list: List<Favorite>) = prefs.edit().putString("list",
        JSONArray(list.map { JSONObject().put("id", it.id).put("name", it.name) }).toString()).apply()

    fun has(id: String) = all().any { it.id == id }
    fun add(f: Favorite) { if (!has(f.id)) save(all() + f) }
    fun remove(id: String) = save(all().filter { it.id != id })
    fun rename(id: String, name: String) = save(all().map { if (it.id == id) Favorite(id, name) else it })

    fun move(id: String, by: Int) {
        val list = all().toMutableList()
        val from = list.indexOfFirst { it.id == id }
        if (from < 0) return
        val it = list.removeAt(from)
        list.add((from + by).coerceIn(0, list.size), it)
        save(list)
    }
}
