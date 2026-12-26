// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.ai

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Process
import android.speech.RecognizerIntent
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.Window
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * The assistant: a plain chat with the AI from Settings. Opened by holding the power button once
 * it's picked as the default assistant. It doesn't look at the screen, and closing it forgets the
 * chat (what was sent stays in the log). If someone turned that on, the AI can ask for the few things
 * in ActionList.kt, and this page asks the person before Phone.kt does them.
 */
class AskActivity : Activity() {
    private val turns = mutableListOf<Turn>()
    private var talk: Talk? = null
    /** What the chat so far was made with. */
    private var setup: Setup? = null

    private lateinit var chat: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText
    private lateinit var speak: Button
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
        scroll = ScrollView(this).apply {
            addView(chat)
            // The end stays in sight when the keyboard opens or the phone is turned.
            addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
                val before = oldBottom - oldTop
                if (bottom - top != before && (talk != null || scrollY + before >= chat.height)) follow(always = true)
            }
        }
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
        speak = Button(this, null, android.R.attr.borderlessButtonStyle).apply {
            setText(R.string.ask_speak)
            isAllCaps = false
            setOnClickListener { listen() }
        }
        send = Button(this, null, 0, R.style.PillButton).apply {
            isAllCaps = false
            setOnClickListener { if (talk == null) ask() else stop() }
        }
        val bottom = LinearLayout(this).apply {
            gravity = Gravity.BOTTOM
            setPadding(gap, 0, gap, gap / 2)
            addView(input, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            addView(speak)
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
        darkIcons()
        startOver()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        darkIcons()
    }

    /** The status bar's icons must be readable on a light page, too. */
    private fun darkIcons() {
        val light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
            WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        window.insetsController?.setSystemBarsAppearance(if (night) 0 else light, light)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onDestroy() {
        talk?.drop()
        talk = null
        super.onDestroy()
    }

    /** What can be done right now. */
    private fun refresh() {
        val ready = Store.active(this) != null
        setUp.visibility = if (ready) View.GONE else View.VISIBLE
        input.visibility = if (ready) View.VISIBLE else View.GONE
        send.visibility = input.visibility
        speak.visibility = if (ready && talk == null && hears()) View.VISIBLE else View.GONE
        send.setText(if (talk == null) R.string.ask_send else R.string.ask_stop)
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
        talk?.drop()
        talk = null
        turns.clear()
        chat.removeAllViews()
        refresh()
    }

    /** Stops the answer. What's there stays on the screen, but isn't part of the chat any more. */
    private fun stop() {
        talk?.run {
            drop()
            end(getString(R.string.ask_stopped), keep = false)
        }
    }

    private fun ask() {
        val question = input.text.toString().trim()
        val provider = Store.active(this)
        if (question.isEmpty() || provider == null) return
        input.text.clear()
        val tools = Action.entries.filter { Store.mode(this, it) != Mode.OFF }.map { it.tool }
        val now = Setup(provider, Store.instructions(this), tools)
        if (now != setup) {
            // What the last AI thought and asked for only makes sense to that AI, with those tools.
            turns.replaceAll { it.plain() }
            setup = now
        }
        turns += Turn(false, question)
        bubble(question, mine = true)
        talk = Talk(question, now).apply { next() }
        refresh()
    }

    /** The phone's own speech to text (SAM Voice, D106). Other apps' windows might use the internet. */
    private fun ears() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .setPackage(getString(android.R.string.config_systemSpeechRecognizer))
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)

    private fun hears() = ears().run { !`package`.isNullOrEmpty() && resolveActivity(packageManager) != null }

    private fun listen() = try {
        startActivityForResult(ears(), HEARD)
    } catch (e: ActivityNotFoundException) {
        refresh()
    }

    /** What was said lands in the box, so it can be checked before it's sent. */
    override fun onActivityResult(request: Int, result: Int, data: Intent?) {
        super.onActivityResult(request, result, data)
        val words = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (request != HEARD || result != RESULT_OK || words.isNullOrBlank()) return
        val before = input.text.toString().trimEnd()
        input.setText(if (before.isEmpty()) words else "$before $words")
        input.setSelection(input.text.length)
    }

    private data class Setup(val provider: Provider, val instructions: String, val tools: List<Tool>)

    /** One question, until its answer is finished. In between, the AI may want things done. */
    private inner class Talk(private val question: String, private val setup: Setup) {
        private var job: Engine.Running? = null
        private val said = StringBuilder()
        private val steps = mutableListOf<String>()
        /** What was done, in the person's language. */
        private val did = mutableListOf<String>()
        private var rounds = 0
        private var choice: View? = null

        /** Nothing more comes from the server after this. */
        fun drop() {
            job?.stop()
            choice?.let(chat::removeView)
            choice = null
        }

        /** Sends the question, or what came of the things the AI wanted done. */
        fun next() {
            val answer = bubble("", mine = false).apply { visibility = View.GONE }
            follow(always = true)
            say(getString(R.string.waiting))
            val now = StringBuilder()
            lateinit var mine: Engine.Running
            // Answers to a question that was stopped are dropped.
            fun onScreen(change: () -> Unit) = runOnUiThread { if (talk === this && job === mine) change() }
            val sofar = if (steps.isEmpty()) turns.toList() else turns + Turn(true, said.toString(), steps.toList())
            mine = Engine.ask(this@AskActivity, Process.myUid(), packageName, setup.instructions, sofar,
                object : Engine.Sink {
                    override fun thinking() = onScreen { if (now.isEmpty()) say(getString(R.string.thinking)) }

                    override fun text(piece: String) = onScreen {
                        if (now.isEmpty() && said.isNotEmpty()) said.append("\n\n")
                        now.append(piece)
                        said.append(piece)
                        answer.visibility = View.VISIBLE
                        answer.text = now
                        follow(always = false)
                    }

                    override fun done(how: Int) = Unit

                    override fun ended(how: Int, message: String?, calls: List<Call>) = onScreen {
                        if (message != null) steps += message
                        when {
                            // The AI declined: this question would make it decline the next ones too.
                            how == Wire.DECLINED -> end(getString(R.string.ask_declined), keep = false)
                            calls.isNotEmpty() -> {
                                rounds++
                                doNext(calls, emptyList())
                            }
                            how == Wire.CUT_OFF -> end(getString(R.string.ask_cut_off), message != null)
                            else -> end(getString(R.string.ask_done), message != null)
                        }
                    }

                    override fun failed(kind: Int, message: String) = onScreen {
                        end(message, keep = false)
                        // Give the question back, so it needn't be typed again.
                        if (said.isEmpty() && did.isEmpty() && input.text.isEmpty()) {
                            input.setText(question)
                            input.setSelection(question.length)
                        }
                    }
                }, setup.tools, setup.provider)
            job = mine
        }

        /** [keep] is whether the answer is finished, so that it can go back to the server as it was. */
        fun end(note: String, keep: Boolean) {
            val words = said.toString().trim()
            when {
                keep && steps.isNotEmpty() -> turns += Turn(true, (listOf(words) + did).joinToString("\n").trim(), steps)
                keep && words.isNotEmpty() -> turns += Turn(true, words)
                // The AI should still know what it did, or it might do it again.
                did.isNotEmpty() -> turns += Turn(true, (listOf(words) + did).joinToString("\n").trim())
                else -> turns.removeAt(turns.lastIndex)
            }
            talk = null
            say(note)
            refresh()
        }

        /** Does the first of [calls] that has no outcome yet, and so on until all have one. */
        private fun doNext(calls: List<Call>, outcomes: List<Outcome>) {
            if (outcomes.size == calls.size) {
                steps += Wire.outcomes(setup.provider.kind, calls.zip(outcomes))
                if (rounds < MAX_ROUNDS) next() else end(getString(R.string.ask_too_many), keep = false)
                return
            }
            fun after(outcome: Outcome) = doNext(calls, outcomes + outcome)
            val call = calls[outcomes.size]
            val action = Action.of(call.name)
            val mode = action?.let { Store.mode(this@AskActivity, it) } ?: Mode.OFF
            if (action == null || mode == Mode.OFF) return after(Outcome("This isn't turned on.", true))
            if (outcomes.size >= MAX_CALLS) return after(Outcome("Too many at once. Do the rest later.", true))
            val plan = try {
                Phone.plan(this@AskActivity, action.check(call.input ?: throw BadWish("This isn't valid JSON.")))
            } catch (e: BadWish) {
                return after(Outcome(e.message.orEmpty(), true))
            }
            fun go() {
                val result = plan.run()
                note(result.shown)
                if (!result.outcome.failed) did += result.shown
                after(result.outcome)
            }
            // Nothing happens by itself while someone is doing something else.
            if (mode == Mode.GO && isResumed) return go()
            say(getString(R.string.act_waits))
            choice = choice(plan.question, yes = {
                choice = null
                go()
            }, no = {
                choice = null
                note(getString(R.string.act_refused))
                after(Outcome("The person said no. Don't try it again unless they ask for it.", true))
            })
            follow(always = true)
        }
    }

    /** Asks about one thing the AI wants to do. It goes away once it's answered. */
    private fun choice(question: String, yes: () -> Unit, no: () -> Unit): View {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fun button(name: Int, then: () -> Unit) = Button(this, null, 0, R.style.PillButton).apply {
            setText(name)
            isAllCaps = false
            // A tap that was meant for the keyboard must not land here.
            isEnabled = false
            postDelayed({ isEnabled = true }, CARD_DELAY)
            // Not if another app covers the question.
            filterTouchesWhenObscured = true
            setOnClickListener {
                // A second tap while it goes away must not do it twice.
                if (box.parent == null) return@setOnClickListener
                chat.removeView(box)
                then()
            }
        }
        box.addView(TextView(this).apply {
            text = question
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setLineSpacing(0f, 1.25f)
            setTextColor(getColor(
                if (night) android.R.color.system_on_surface_dark else android.R.color.system_on_surface_light))
        })
        box.addView(LinearLayout(this).apply {
            setPadding(0, dp(12), 0, 0)
            addView(button(R.string.act_no, no))
            addView(button(R.string.act_yes, yes), LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
                marginStart = dp(12)
            })
        })
        box.setPadding(dp(16), dp(16), dp(16), dp(16))
        box.background = GradientDrawable().apply {
            cornerRadius = dp(24).toFloat()
            setStroke(dp(2), getColor(android.R.color.system_outline_light))
        }
        chat.addView(box, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(12) })
        // With the phone turned sideways, the keyboard leaves no room for the question.
        window.insetsController?.hide(WindowInsets.Type.ime())
        return box
    }

    /** A small line in the chat about something that was done, or wasn't. */
    private fun note(words: String) {
        chat.addView(TextView(this).apply {
            text = words
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setPadding(dp(16), dp(12), dp(16), 0)
        })
    }

    /**
     * Scrolls along, unless someone scrolled up to read. Not with fullScroll(): that also moves the
     * focus to the last answer, and then nothing you type lands in the question box.
     */
    private fun follow(always: Boolean) {
        if (always || !scroll.canScrollVertically(1)) scroll.post { scroll.scrollTo(0, chat.height) }
    }

    private val night
        get() = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

    private fun bubble(words: String, mine: Boolean): TextView = TextView(this).also { view ->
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

    companion object {
        private const val HEARD = 1
        /** How often the AI may ask for things after one question, and for how many at a time. */
        private const val MAX_ROUNDS = 8
        private const val MAX_CALLS = 5
        /** How long the buttons of a question can't be tapped, in milliseconds. */
        private const val CARD_DELAY = 700L
    }
}
