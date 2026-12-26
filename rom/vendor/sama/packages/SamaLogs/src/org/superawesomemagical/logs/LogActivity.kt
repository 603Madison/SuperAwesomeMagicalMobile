// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.logs

import android.graphics.Typeface
import android.os.Bundle
import android.os.UserManager
import android.view.Menu
import android.view.MenuItem
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity
import java.io.IOException
import java.util.concurrent.Executors

/** The phone's log, as it was when opened or refreshed. Android asks before letting it be read. */
class LogActivity : CollapsingToolbarBaseActivity() {
    private val background = Executors.newSingleThreadExecutor()
    private var all: List<String> = emptyList()
    private var shown: List<String> = emptyList()
    private var level = Level.ALL
    private val adapter = Lines()
    private lateinit var status: TextView
    private lateinit var list: RecyclerView
    private lateinit var search: EditText

    private enum class Level(val label: Int, val letters: String) {
        ALL(R.string.log_level_all, "VDIWEFA"),
        WARNINGS(R.string.log_level_warnings, "WEFA"),
        ERRORS(R.string.log_level_errors, "EFA"),
    }

    private val saveTo = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) Sharing.save(this, uri, shown.joinToString("\n"))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!getSystemService(UserManager::class.java)!!.isAdminUser) {
            finish()
            return
        }
        setContentView(R.layout.log_screen)
        level = Level.entries[savedInstanceState?.getInt(KEY_LEVEL) ?: 0]
        status = requireViewById(R.id.status)
        list = requireViewById(R.id.lines)
        search = requireViewById(R.id.search)
        list.layoutManager = LinearLayoutManager(this).apply { stackFromEnd = true }
        list.adapter = adapter
        search.doAfterTextChanged { filter() }
        load()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_LEVEL, level.ordinal)
    }

    override fun onDestroy() {
        background.shutdownNow()
        super.onDestroy()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menu.add(0, MENU_REFRESH, 0, R.string.log_refresh)
        val levels = menu.addSubMenu(R.string.log_level)
        for (l in Level.entries) {
            levels.add(1, MENU_LEVEL + l.ordinal, 0, l.label).isChecked = l == level
        }
        levels.setGroupCheckable(1, true, true)
        menu.add(0, MENU_SHARE, 0, R.string.log_share)
        menu.add(0, MENU_SAVE, 0, R.string.log_save)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            MENU_REFRESH -> load()
            MENU_SHARE -> Sharing.share(this, Sharing.fileName("log"), shown.joinToString("\n"))
            MENU_SAVE -> saveTo.launch(Sharing.fileName("log"))
            in MENU_LEVEL until MENU_LEVEL + Level.entries.size -> {
                level = Level.entries[item.itemId - MENU_LEVEL]
                item.isChecked = true
                filter()
            }
            else -> return super.onOptionsItemSelected(item)
        }
        return true
    }

    private fun load() {
        status.setText(R.string.log_loading)
        background.execute {
            val lines = try {
                val p = ProcessBuilder("logcat", "-d", "-v", "threadtime",
                    "-b", "main,system,crash", "-t", MAX_LINES.toString())
                    .redirectErrorStream(true).start()
                p.outputStream.close()
                p.inputStream.bufferedReader().readLines()
            } catch (e: IOException) {
                emptyList()
            }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                all = lines
                filter()
            }
        }
    }

    private fun filter() {
        val words = search.text.toString().trim()
        shown = all.filter { line ->
            val letter = levelLetter(line)
            (letter == null || letter in level.letters) &&
                (words.isEmpty() || line.contains(words, ignoreCase = true))
        }
        adapter.notifyDataSetChanged()
        status.text = if (all.isEmpty()) getString(R.string.log_denied)
        else resources.getQuantityString(R.plurals.log_count, shown.size, shown.size)
        if (shown.isNotEmpty()) list.scrollToPosition(shown.size - 1)
    }

    /** "12-22 13:44:37.123  1234  1250 W Tag: words": the W. Null for logcat's own notes. */
    private fun levelLetter(line: String): Char? = lineStart.find(line)?.groupValues?.get(1)?.single()

    private inner class Lines : RecyclerView.Adapter<Line>() {
        override fun getItemCount() = shown.size
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Line(TextView(parent.context).apply {
            typeface = Typeface.MONOSPACE
            textSize = 12f
            setPadding(0, 4, 0, 4)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        override fun onBindViewHolder(holder: Line, position: Int) {
            holder.text.text = shown[position]
        }
    }

    private class Line(val text: TextView) : RecyclerView.ViewHolder(text)

    private companion object {
        const val MAX_LINES = 5000
        const val MENU_REFRESH = 1
        const val MENU_SHARE = 2
        const val MENU_SAVE = 3
        const val MENU_LEVEL = 10
        const val KEY_LEVEL = "level"
        val lineStart = Regex("""^\S+ \S+\s+\d+\s+\d+ ([VDIWEFA]) """)
    }
}
