/*
 * Copyright (C) 2026 SuperAwesomeMagicalMobile
 * SPDX-License-Identifier: Apache-2.0
 */

package org.superawesomemagical.mocklocation

import android.Manifest
import android.app.AppOpsManager
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged

/** Enter or paste coordinates, then Start; Stop (here or in the notification) ends it. */
class MainActivity : AppCompatActivity() {
    private lateinit var coords: EditText
    private lateinit var accuracy: EditText
    private lateinit var parsed: TextView
    private lateinit var status: TextView
    private lateinit var setup: View
    private lateinit var start: Button
    private lateinit var stop: Button
    private val prefs by lazy { getSharedPreferences("mock", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        coords = findViewById(R.id.coords)
        accuracy = findViewById(R.id.accuracy)
        parsed = findViewById(R.id.parsed)
        status = findViewById(R.id.status)
        setup = findViewById(R.id.setup)
        start = findViewById(R.id.start)
        stop = findViewById(R.id.stop)

        coords.setText(prefs.getString("coords", ""))
        accuracy.setText(prefs.getString("accuracy", "5"))
        coords.doAfterTextChanged { showParsed() }
        findViewById<Button>(R.id.paste).setOnClickListener { paste() }
        findViewById<Button>(R.id.open_dev_options).setOnClickListener {
            startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
        }
        start.setOnClickListener { startMocking() }
        stop.setOnClickListener { MockLocationService.stop(this); refresh(stopping = true) }
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
        }
        handleShared(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShared(intent)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    /** A place shared from a maps app ("Share" or "Open with"). */
    private fun handleShared(intent: Intent?) {
        val text = when (intent?.action) {
            Intent.ACTION_VIEW -> intent.dataString
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            else -> null
        } ?: return
        coords.setText(Coordinates.parse(text)?.toString() ?: text)
    }

    private fun paste() {
        val clip = getSystemService(ClipboardManager::class.java).primaryClip ?: return
        val text = clip.getItemAt(0)?.coerceToText(this)?.toString() ?: return
        coords.setText(Coordinates.parse(text)?.toString() ?: text)
    }

    private fun showParsed() {
        val p = Coordinates.parse(coords.text.toString())
        parsed.text = when {
            coords.text.isBlank() -> getString(R.string.coords_help)
            p == null -> getString(R.string.coords_invalid)
            else -> getString(R.string.coords_ok, p.lat, p.lon)
        }
        start.isEnabled = p != null && isMockApp()
    }

    private fun startMocking() {
        val p = Coordinates.parse(coords.text.toString()) ?: return
        val acc = accuracy.text.toString().toFloatOrNull()?.coerceIn(1f, 5000f) ?: 5f
        prefs.edit().putString("coords", p.toString()).putString("accuracy", acc.toInt().toString()).apply()
        MockLocationService.start(this, p, acc)
        status.postDelayed({ refresh() }, 700)
    }

    /** Whether the user picked this app in Developer options > Select mock location app. */
    private fun isMockApp(): Boolean {
        val ops = getSystemService(AppOpsManager::class.java)
        return ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_MOCK_LOCATION, Process.myUid(), packageName) ==
            AppOpsManager.MODE_ALLOWED
    }

    private fun refresh(stopping: Boolean = false) {
        val ready = isMockApp()
        setup.visibility = if (ready) View.GONE else View.VISIBLE
        val where = MockLocationService.current
        status.text = when {
            !ready -> getString(R.string.status_not_selected)
            stopping || !MockLocationService.running || where == null -> getString(R.string.status_off)
            else -> getString(R.string.status_on, where.lat, where.lon)
        }
        stop.isEnabled = MockLocationService.running && !stopping
        showParsed()
    }
}
