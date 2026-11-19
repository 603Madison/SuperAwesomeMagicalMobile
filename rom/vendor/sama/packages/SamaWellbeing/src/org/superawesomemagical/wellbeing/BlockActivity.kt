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
 * Shown when a blocked app is opened, from the suspend dialog's button. Enforces the app's block
 * mode: unlock with the Wellbeing PIN, or wait out a countdown. (Hard-blocked apps have no button,
 * so they never reach here.) On success the app is let in for a short grace window.
 */
class BlockActivity : AppCompatActivity() {

    private val store by lazy { WellbeingStore.get(this) }
    private lateinit var pkg: String
    private var timer: CountDownTimer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pkg = intent.getStringExtra(Intent.EXTRA_PACKAGE_NAME) ?: run { finish(); return }
        val rule = store.effectiveRule(pkg) ?: run { finish(); return }

        setContentView(R.layout.activity_block)
        val label = WellbeingEngine(this).appLabel(pkg)
        findViewById<TextView>(R.id.block_title).text = getString(R.string.block_title, label)
        val action = findViewById<Button>(R.id.block_action)
        findViewById<Button>(R.id.block_cancel).setOnClickListener { finish() }

        when (rule.blockMode) {
            BlockMode.PIN -> setUpPin(action)
            BlockMode.WAIT -> setUpWait(action, rule.waitSeconds)
            BlockMode.HARD -> { finish(); return }
        }
    }

    private fun setUpPin(action: Button) {
        findViewById<TextView>(R.id.block_message).setText(
            if (store.hasPin()) R.string.block_pin_prompt else R.string.block_no_pin)
        val pin = findViewById<EditText>(R.id.block_pin)
        if (!store.hasPin()) { action.isEnabled = false; return }
        pin.visibility = android.view.View.VISIBLE
        pin.addTextChangedListener(afterChanged = { action.isEnabled = it.length >= 4 })
        action.setText(R.string.block_open)
        action.setOnClickListener {
            if (store.checkPin(pin.text.toString())) return@setOnClickListener letIn()
            pin.setText("")
            val locked = store.pinLockedFor()
            Toast.makeText(this,
                if (locked > 0) getString(R.string.pin_locked, (locked + 999) / 1000)
                else getString(R.string.pin_wrong), Toast.LENGTH_SHORT).show()
        }
    }

    private fun setUpWait(action: Button, seconds: Int) {
        findViewById<TextView>(R.id.block_message).setText(R.string.block_wait_prompt)
        val countdown = findViewById<TextView>(R.id.block_countdown)
        countdown.visibility = android.view.View.VISIBLE
        action.setText(R.string.block_open)
        timer = object : CountDownTimer(seconds * 1000L, 1000L) {
            override fun onTick(ms: Long) {
                countdown.text = ((ms / 1000) + 1).toString()
            }
            override fun onFinish() {
                countdown.text = "0"
                action.isEnabled = true
            }
        }.start()
        action.setOnClickListener { letIn() }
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

    override fun onDestroy() {
        timer?.cancel()
        super.onDestroy()
    }

    companion object {
        private const val GRACE_MINUTES = 10L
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
