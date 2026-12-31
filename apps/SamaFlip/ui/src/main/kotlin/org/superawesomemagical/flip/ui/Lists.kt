// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// The one building block every screen uses: a title, a list moved with the D-pad, and a soft-key
// bar that always says what the keys do. ListView (not RecyclerView) because it already handles
// the D-pad, scrolling and the highlighted row, with no extra library on a 1 GB phone.
package org.superawesomemagical.flip.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.res.ColorStateList
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import android.text.InputType
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.inputmethod.EditorInfo
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView

/** One row: a title, an optional second line, an optional icon, and an optional 1-9 shortcut. */
class Row(
    val title: CharSequence,
    val subtitle: CharSequence? = null,
    val icon: (() -> Drawable)? = null,
    val number: Int? = null,
    val action: () -> Unit = {},
)

class RowAdapter(private val sam: Sam, var rows: List<Row>) : BaseAdapter() {
    override fun getCount() = rows.size
    override fun getItem(position: Int) = rows[position]
    override fun getItemId(position: Int) = position.toLong()

    private val textColors = ColorStateList(
        arrayOf(intArrayOf(android.R.attr.state_selected), intArrayOf()), intArrayOf(sam.p.onFocus, sam.p.text),
    )
    private val quietColors = ColorStateList(
        arrayOf(intArrayOf(android.R.attr.state_selected), intArrayOf()), intArrayOf(sam.p.onFocus, sam.p.quiet),
    )

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val row = rows[position]
        val holder = (convertView?.tag as? Holder) ?: Holder()
        holder.title.text = row.title
        holder.subtitle.text = row.subtitle ?: ""
        holder.subtitle.visibility = if (row.subtitle.isNullOrEmpty()) View.GONE else View.VISIBLE
        holder.number.text = row.number?.toString() ?: ""
        if (row.icon != null) { holder.icon.setImageDrawable(row.icon.invoke()); holder.icon.visibility = View.VISIBLE }
        else holder.icon.visibility = View.GONE
        return holder.root
    }

    private inner class Holder {
        val icon = ImageView(sam.context)
        val title = sam.text(16f).apply { setTextColor(textColors); maxLines = 2 }
        val subtitle = sam.text(13f).apply { setTextColor(quietColors); maxLines = 2 }
        val number = sam.text(13f, 500).apply { setTextColor(quietColors); gravity = Gravity.CENTER }
        val root: LinearLayout = LinearLayout(sam.context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = sam.dp(44)
            setPadding(sam.dp(12), sam.dp(8), sam.dp(10), sam.dp(8))
            addView(icon, LinearLayout.LayoutParams(sam.dp(28), sam.dp(28)).apply { marginEnd = sam.dp(10) })
            addView(LinearLayout(sam.context).apply {
                orientation = LinearLayout.VERTICAL
                addView(title)
                addView(subtitle, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = sam.dp(2) })
            }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            addView(number, LinearLayout.LayoutParams(sam.dp(18), WRAP_CONTENT))
            tag = this@Holder
        }
    }
}

/** The bar along the bottom: left soft key, OK, right soft key. Empty labels are left blank. */
fun softKeyBar(sam: Sam, left: String, center: String, right: String): LinearLayout =
    LinearLayout(sam.context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setBackgroundColor(sam.p.card)
        setPadding(sam.dp(10), 0, sam.dp(10), 0)
        fun key(s: String, g: Int, color: Int) = sam.text(13f, 500, color).apply {
            text = s; gravity = g or Gravity.CENTER_VERTICAL; maxLines = 1
        }
        addView(key(left, Gravity.START, sam.p.text), LinearLayout.LayoutParams(0, MATCH_PARENT, 1f))
        addView(key(center, Gravity.CENTER, sam.p.name), LinearLayout.LayoutParams(0, MATCH_PARENT, 1f))
        addView(key(right, Gravity.END, sam.p.text), LinearLayout.LayoutParams(0, MATCH_PARENT, 1f))
    }

/** A full list screen. The activity's onKeyDown still sees the soft keys and digits. */
class ListScreen(private val activity: Activity, val sam: Sam, title: String,
                 private val left: String, private val center: String, private val right: String) {
    private val bar = softKeyBar(sam, left, center, right)
    val adapter = RowAdapter(sam, emptyList())
    val list = ListView(activity).apply {
        this.adapter = this@ListScreen.adapter
        divider = null
        dividerHeight = 0
        selector = InsetDrawable(sam.rounded(sam.p.focus), sam.dp(6), sam.dp(2), sam.dp(6), sam.dp(2))
        isVerticalScrollBarEnabled = true
        itemsCanFocus = false
        setOnItemClickListener { _, _, pos, _ -> this@ListScreen.adapter.rows.getOrNull(pos)?.action?.invoke() }
    }
    val root = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(sam.p.bg)
        addView(sam.title(title).apply { setTextColor(sam.p.name) })
        addView(list, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        addView(bar, LinearLayout.LayoutParams(MATCH_PARENT, sam.dp(30)))
    }

    /** Shows the screen. On TCL feature phones the labels go in TCL's own bar and ours is hidden. */
    fun attach() {
        activity.setContentView(root)
        if (TclMenuBar.label(activity, left, center, right)) bar.visibility = View.GONE
    }

    fun show(rows: List<Row>, keepPosition: Boolean = true) {
        val pos = if (keepPosition) list.selectedItemPosition.coerceAtLeast(0) else 0
        adapter.rows = rows
        adapter.notifyDataSetChanged()
        select(pos.coerceAtMost(rows.lastIndex.coerceAtLeast(0)))
    }

    /** New texts for the same rows, without moving the highlight or scrolling. */
    fun update(rows: List<Row>) {
        if (rows.size != adapter.rows.size) return show(rows)
        adapter.rows = rows
        adapter.notifyDataSetChanged()
    }

    /** Highlights a row straight away. Without this the first D-pad press only "wakes" the list. */
    fun select(pos: Int) = list.post {
        list.requestFocusFromTouch()
        list.setSelection(pos)
    }

    val selected: Row? get() = adapter.rows.getOrNull(list.selectedItemPosition)

    /** Runs the row a number key points at (1 = first row). */
    fun pickNumber(n: Int): Boolean {
        val row = adapter.rows.firstOrNull { it.number == n } ?: return false
        row.action(); return true
    }
}

/** Pop-up lists and text input, in our colours, closed with the right soft key or Back. */
object Dialogs {
    /**
     * True for the release of a key that was also pressed in this pop-up. The key that opened it is
     * let go after it appears, and must not count as Save, Cancel or a choice.
     */
    private class Presses {
        private val down = HashSet<Int>()
        fun released(code: Int, ev: KeyEvent): Boolean {
            if (ev.action == KeyEvent.ACTION_DOWN && ev.repeatCount == 0) down += code
            return ev.action == KeyEvent.ACTION_UP && down.remove(code)
        }
    }

    private fun builder(sam: Sam, activity: Activity) = AlertDialog.Builder(
        activity, if (sam.light) R.style.Theme_SamFlip_Dialog_Light else R.style.Theme_SamFlip_Dialog,
    )

    fun list(activity: Activity, sam: Sam, title: String, rows: List<Row>): AlertDialog {
        val adapter = RowAdapter(sam, rows)
        lateinit var dialog: AlertDialog
        val list = ListView(activity).apply {
            this.adapter = adapter
            divider = null
            selector = InsetDrawable(sam.rounded(sam.p.focus), sam.dp(4), sam.dp(2), sam.dp(4), sam.dp(2))
            setOnItemClickListener { _, _, pos, _ -> dialog.dismiss(); rows[pos].action() }
        }
        val body = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            addView(sam.title(title).apply { setTextColor(sam.p.name) })
            addView(list, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(softKeyBar(sam, "", "Select", "Cancel").apply { background = null; tag = "bar" },
                LinearLayout.LayoutParams(MATCH_PARENT, sam.dp(28)))
        }
        dialog = builder(sam, activity).setView(body).create()
        val presses = Presses()
        dialog.setOnKeyListener { d, code, ev ->
            val released = presses.released(code, ev)
            if (released && Keys.isSoftRight(code)) { d.dismiss(); true }
            else if (released) {
                Keys.rowNumber(code)?.let { n -> rows.firstOrNull { it.number == n } }
                    ?.let { d.dismiss(); it.action(); true } ?: false
            } else false
        }
        dialog.setOnShowListener {
            if (TclMenuBar.label(dialog, "", "Select", "Cancel")) body.findViewWithTag<View>("bar")?.visibility = View.GONE
            list.requestFocusFromTouch(); list.setSelection(0)
        }
        dialog.show()
        return dialog
    }

    /** A longer text, scrolled with the D-pad. With [yes], the left soft key says yes; without, it's just to read. */
    fun message(activity: Activity, sam: Sam, title: String, text: CharSequence, yes: String = "",
                no: String = "Close", onYes: () -> Unit = {}) {
        lateinit var dialog: AlertDialog
        val scroll = ScrollView(activity).apply {
            isFocusable = true
            isScrollbarFadingEnabled = false
            defaultFocusHighlightEnabled = false
            addView(sam.text(15f).apply { this.text = text; setPadding(sam.dp(12), 0, sam.dp(12), sam.dp(8)) })
        }
        val body = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            addView(sam.title(title).apply { setTextColor(sam.p.name) })
            addView(scroll, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(softKeyBar(sam, yes, "", no).apply { background = null; tag = "bar" },
                LinearLayout.LayoutParams(MATCH_PARENT, sam.dp(28)))
        }
        dialog = builder(sam, activity).setView(body).create()
        val presses = Presses()
        dialog.setOnKeyListener { d, code, ev ->
            val released = presses.released(code, ev)
            val left = Keys.isSoftLeft(code) && yes.isNotEmpty()
            if (!left && !Keys.isSoftRight(code)) return@setOnKeyListener false
            if (released) { d.dismiss(); if (left) onYes() }
            true
        }
        dialog.setOnShowListener {
            if (TclMenuBar.label(dialog, yes, "", no)) body.findViewWithTag<View>("bar")?.visibility = View.GONE
            scroll.requestFocus()
        }
        dialog.show()
    }

    fun input(activity: Activity, sam: Sam, title: String, initial: String, hint: String,
              number: Boolean = false, type: Int? = null, onDone: (String) -> Unit) {
        lateinit var dialog: AlertDialog
        val edit = EditText(activity).apply {
            setText(initial)
            setSelection(initial.length)
            this.hint = hint
            setTextColor(sam.p.text)
            setHintTextColor(sam.p.quiet)
            inputType = type ?: if (number) InputType.TYPE_CLASS_NUMBER
                else InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            typeface = Fonts.lexend(activity, 400)
            imeOptions = EditorInfo.IME_ACTION_DONE
            if (type == null) setSingleLine() // on a password it would show the letters
            setOnEditorActionListener { _, _, _ -> onDone(text.toString()); dialog.dismiss(); true }
        }
        val body = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, sam.dp(4))
            addView(sam.title(title).apply { setTextColor(sam.p.name) })
            addView(edit, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                marginStart = sam.dp(12); marginEnd = sam.dp(12)
            })
            addView(softKeyBar(sam, "Save", "", "Cancel").apply { background = null; tag = "bar" },
                LinearLayout.LayoutParams(MATCH_PARENT, sam.dp(28)))
        }
        dialog = builder(sam, activity).setView(body).create()
        dialog.setOnShowListener {
            if (TclMenuBar.label(dialog, "Save", "", "Cancel")) body.findViewWithTag<View>("bar")?.visibility = View.GONE
        }
        // In a text box, Back deletes a letter; the soft keys save or cancel.
        val presses = Presses()
        val keys = View.OnKeyListener { _, code, ev ->
            if (!presses.released(code, ev)) return@OnKeyListener Keys.isSoftLeft(code) || Keys.isSoftRight(code)
            when {
                Keys.isSoftLeft(code) -> { onDone(edit.text.toString()); dialog.dismiss(); true }
                Keys.isSoftRight(code) -> { dialog.dismiss(); true }
                Keys.isOk(code) -> { onDone(edit.text.toString()); dialog.dismiss(); true }
                else -> false
            }
        }
        edit.setOnKeyListener(keys)
        dialog.show()
        edit.requestFocus()
    }

}
