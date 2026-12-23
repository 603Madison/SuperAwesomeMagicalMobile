/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.superawesomemagical.wellbeing

import android.content.Intent
import android.content.pm.SuspendDialogInfo
import android.os.Bundle
import android.os.CountDownTimer
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/**
 * A screen that asks for the Wellbeing PIN, or a wait, before letting the user do something.
 */
abstract class GateActivity : AppCompatActivity() {

    protected val store by lazy { WellbeingStore.get(this) }
    private var timer: CountDownTimer? = null

    /** What to do once the user is through. */
    protected abstract fun onPassed()

    protected fun setUp(
        title: String, mode: BlockMode, waitSeconds: Int,
        pinPrompt: Int, waitPrompt: Int, actionText: Int,
    ) {
        setContentView(R.layout.activity_block)
        findViewById<TextView>(R.id.block_title).text = title
        val action = findViewById<Button>(R.id.block_action)
        action.setText(actionText)
        findViewById<Button>(R.id.block_cancel).setOnClickListener { finish() }
        when (mode) {
            BlockMode.PIN -> setUpPin(action, pinPrompt)
            BlockMode.WAIT -> setUpWait(action, waitSeconds, waitPrompt)
            BlockMode.HARD -> finish()
        }
    }

    private fun setUpPin(action: Button, prompt: Int) {
        findViewById<TextView>(R.id.block_message).setText(
            if (store.hasPin()) prompt else R.string.block_no_pin)
        val pin = findViewById<EditText>(R.id.block_pin)
        if (!store.hasPin()) { action.isEnabled = false; return }
        pin.visibility = android.view.View.VISIBLE
        pin.addTextChangedListener(afterChanged = { action.isEnabled = it.length >= 4 })
        action.setOnClickListener {
            if (store.checkPin(pin.text.toString())) return@setOnClickListener onPassed()
            pin.setText("")
            val locked = store.pinLockedFor()
            Toast.makeText(this,
                if (locked > 0) getString(R.string.pin_locked, (locked + 999) / 1000)
                else getString(R.string.pin_wrong), Toast.LENGTH_SHORT).show()
        }
    }

    private fun setUpWait(action: Button, seconds: Int, prompt: Int) {
        findViewById<TextView>(R.id.block_message).setText(prompt)
        val countdown = findViewById<TextView>(R.id.block_countdown)
        countdown.visibility = android.view.View.VISIBLE
        timer = object : CountDownTimer(seconds * 1000L, 1000L) {
            override fun onTick(ms: Long) {
                countdown.text = ((ms / 1000) + 1).toString()
            }
            override fun onFinish() {
                countdown.text = "0"
                action.isEnabled = true
            }
        }.start()
        action.setOnClickListener { onPassed() }
    }

    override fun onDestroy() {
        timer?.cancel()
        super.onDestroy()
    }
}

/**
 * Shown when a blocked app is opened, from the suspend dialog's button. Enforces the app's block
 * mode: unlock with the Wellbeing PIN, or wait out a countdown. (Hard-blocked apps have no button,
 * so they never reach here.) On success the app is let in for a short grace window.
 */
class BlockActivity : GateActivity() {

    private lateinit var pkg: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pkg = intent.getStringExtra(Intent.EXTRA_PACKAGE_NAME) ?: run { finish(); return }
        val engine = WellbeingEngine(this)
        val rule = engine.verdict(pkg)?.rule ?: run {
            // Nothing pauses it any more: put that right instead of asking for anything.
            Wellbeing.apply(this); finish(); return
        }
        setUp(getString(R.string.block_title, engine.appLabel(pkg)), rule.blockMode,
            rule.waitSeconds, R.string.block_pin_prompt, R.string.block_wait_prompt,
            R.string.block_open)
    }

    override fun onPassed() {
        // Something stricter may have started while this screen was open.
        if (WellbeingEngine(this).verdict(pkg)?.rule?.blockMode == BlockMode.HARD) {
            Wellbeing.apply(this); finish(); return
        }
        letIn()
    }

    /** Let the app run for a short grace window, then recompute. */
    private fun letIn() {
        val until = TrustedClock.now() + GRACE_MINUTES * 60_000L
        store.allow(pkg, until)
        try {
            packageManager.setPackagesSuspended(arrayOf(pkg), false, null, null, null as SuspendDialogInfo?)
        } catch (e: Exception) {
            android.util.Log.e("SamaWellbeing", "unsuspend failed", e)
        }
        Wellbeing.apply(this)
        packageManager.getLaunchIntentForPackage(pkg)?.let {
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(it)
        }
        finish()
    }

    companion object {
        private const val GRACE_MINUTES = 10L
    }
}

/** Ends Focus early: the same PIN or wait as opening an app that Focus paused. */
class EndFocusActivity : GateActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val rule = store.focusRule()
        if (!store.isFocusOn()) { finish(); return }
        if (rule.blockMode == BlockMode.HARD) {
            Toast.makeText(this, getString(R.string.focus_no_way_out,
                WellbeingEngine(this).timeText(store.focusUntil())), Toast.LENGTH_LONG).show()
            finish(); return
        }
        // Without a PIN there'd be no way out, so ask for the wait instead.
        val mode = if (store.hasPin()) rule.blockMode else BlockMode.WAIT
        setUp(getString(R.string.focus_end_title), mode, rule.waitSeconds,
            R.string.focus_end_pin, R.string.focus_end_wait, R.string.focus_end)
    }

    override fun onPassed() {
        store.endFocus()
        Wellbeing.apply(this)
        finish()
    }
}

/** Small helper so we don't pull in a full TextWatcher each time. */
private fun EditText.addTextChangedListener(afterChanged: (CharSequence) -> Unit) {
    addTextChangedListener(object : android.text.TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun afterTextChanged(e: android.text.Editable?) { afterChanged(e ?: "") }
    })
}
