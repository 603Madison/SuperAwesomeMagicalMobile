// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.ai

import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Process
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.Window
import android.view.WindowInsets
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * The assistant: a plain chat with the AI from Settings. Opened by holding the power button once
 * it's picked as the default assistant. It doesn't look at the screen, and closing it forgets the
 * chat (what was sent stays in the log).
 */
class AskActivity : Activity() {
    private val turns = mutableListOf<Turn>()
    private var job: Engine.Running? = null

    private lateinit var chat: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText
    private lateinit var send: Button
    private lateinit var status: TextView
    private lateinit var fresh: Button
    private lateinit var setUp: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        val gap = dp(16)

        val title = TextView(this).apply {
            setText(R.string.ask_name)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            typeface = Typeface.create(typeface, 500, false)
            isAccessibilityHeading = true
        }
        fresh = Button(this, null, android.R.attr.borderlessButtonStyle).apply {
            setText(R.string.ask_new)
            isAllCaps = false
            setOnClickListener { startOver() }
        }
        val top = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(gap, 0, gap / 2, 0)
            minimumHeight = dp(56)
            addView(title, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            addView(fresh)
        }
        chat = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(gap, 0, gap, gap)
        }
        scroll = ScrollView(this).apply { addView(chat) }
        status = TextView(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setPadding(gap, dp(4), gap, dp(4))
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        setUp = Button(this, null, 0, R.style.PillButton).apply {
            setText(R.string.ask_set_up)
            isAllCaps = false
            setOnClickListener { startActivity(Intent(this@AskActivity, MainActivity::class.java)) }
        }
        input = EditText(this).apply {
            setHint(R.string.ask_hint)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT
            maxLines = 5
        }
        send = Button(this, null, 0, R.style.PillButton).apply {
            isAllCaps = false
            setOnClickListener { if (job == null) ask() else stop() }
        }
        val bottom = LinearLayout(this).apply {
            gravity = Gravity.BOTTOM
            setPadding(gap, 0, gap, gap / 2)
            addView(input, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            addView(send)
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(top)
            addView(scroll, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(status)
            addView(setUp, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
                marginStart = gap
                bottomMargin = gap
            })
            addView(bottom)
            setOnApplyWindowInsetsListener { v, insets ->
                val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime() or
                    WindowInsets.Type.displayCutout())
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                WindowInsets.CONSUMED
            }
        }
        setContentView(root)
        startOver()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onDestroy() {
        job?.stop()
        super.onDestroy()
    }

    /** What can be done right now. */
    private fun refresh() {
        val ready = Store.active(this) != null
        setUp.visibility = if (ready) View.GONE else View.VISIBLE
        input.visibility = if (ready) View.VISIBLE else View.GONE
        send.visibility = input.visibility
        send.setText(if (job == null) R.string.ask_send else R.string.ask_stop)
        fresh.visibility = if (chat.childCount > 0) View.VISIBLE else View.INVISIBLE
        if (!ready) say(getString(R.string.error_off))
        else if (chat.childCount == 0) {
            say(getString(R.string.ask_goes_to, Store.active(this)?.let { Address.shown(it.base) }))
        }
        if (ready && chat.childCount == 0) {
            input.requestFocus()
            window.insetsController?.show(WindowInsets.Type.ime())
        }
    }

    private fun say(text: String?) {
        status.text = text
        status.visibility = if (text.isNullOrEmpty()) View.GONE else View.VISIBLE
    }

    private fun startOver() {
        job?.stop()
        job = null
        turns.clear()
        chat.removeAllViews()
        refresh()
    }

    /** Stops the answer. What's there stays on the screen, but isn't part of the chat any more. */
    private fun stop() {
        job?.stop()
        job = null
        turns.removeAt(turns.lastIndex)
        say(getString(R.string.ask_stopped))
        refresh()
    }

    private fun ask() {
        val question = input.text.toString().trim()
        if (question.isEmpty()) return
        input.text.clear()
        turns += Turn(false, question)
        bubble(question, mine = true)
        val answer = bubble("", mine = false).apply { visibility = View.GONE }
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
        say(getString(R.string.waiting))

        val whole = StringBuilder()
        lateinit var mine: Engine.Running
        // Answers to a question that was stopped are dropped.
        fun onScreen(change: () -> Unit) = runOnUiThread { if (job === mine) change() }
        fun end(note: String?, keep: Boolean) {
            job = null
            if (keep) turns += Turn(true, whole.toString())
            else turns.removeAt(turns.lastIndex)
            say(note)
            refresh()
        }
        mine = Engine.ask(this, Process.myUid(), packageName, Store.instructions(this), turns.toList(),
            object : Engine.Sink {
                override fun thinking() = onScreen { if (whole.isEmpty()) say(getString(R.string.thinking)) }

                override fun text(piece: String) = onScreen {
                    val atEnd = !scroll.canScrollVertically(1)
                    whole.append(piece)
                    answer.visibility = View.VISIBLE
                    answer.text = whole
                    // Follow along, unless someone scrolled up to read.
                    if (atEnd) scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
                }

                override fun done(how: Int) = onScreen {
                    when (how) {
                        // The AI declined: this question would make it decline the next ones too.
                        Wire.DECLINED -> end(getString(R.string.ask_declined), keep = false)
                        Wire.CUT_OFF -> end(getString(R.string.ask_cut_off), keep = whole.isNotBlank())
                        else -> end(getString(R.string.ask_done), keep = whole.isNotBlank())
                    }
                }

                override fun failed(kind: Int, message: String) = onScreen {
                    end(message, keep = false)
                    // Give the question back, so it needn't be typed again.
                    if (whole.isEmpty() && input.text.isEmpty()) {
                        input.setText(question)
                        input.setSelection(question.length)
                    }
                }
            })
        job = mine
        refresh()
    }

    private fun bubble(words: String, mine: Boolean): TextView = TextView(this).also { view ->
        val night = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        view.text = words
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        view.setLineSpacing(0f, 1.25f)
        view.setTextIsSelectable(true)
        view.setPadding(dp(16), dp(12), dp(16), dp(12))
        view.setTextColor(getColor(when {
            mine && night -> android.R.color.system_on_primary_container_dark
            mine -> android.R.color.system_on_primary_container_light
            night -> android.R.color.system_on_surface_dark
            else -> android.R.color.system_on_surface_light
        }))
        view.background = GradientDrawable().apply {
            cornerRadius = dp(24).toFloat()
            setColor(getColor(when {
                mine && night -> android.R.color.system_primary_container_dark
                mine -> android.R.color.system_primary_container_light
                night -> android.R.color.system_surface_container_high_dark
                else -> android.R.color.system_surface_container_high_light
            }))
        }
        chat.addView(view, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
            topMargin = dp(12)
            gravity = if (mine) Gravity.END else Gravity.START
            if (mine) marginStart = dp(48) else marginEnd = dp(24)
        })
    }

    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()
}
