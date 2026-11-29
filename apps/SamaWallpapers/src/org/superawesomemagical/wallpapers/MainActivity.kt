/*
 * Copyright (C) 2026 SuperAwesomeMagicalMobile
 * SPDX-License-Identifier: Apache-2.0
 */

package org.superawesomemagical.wallpapers

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import kotlin.concurrent.thread

/** SAM Wallpapers: the daily spotlight's settings, "Change now", and a way into the picker. */
class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val daily = findViewById<SwitchCompat>(R.id.daily)
        daily.isChecked = Spotlight.isEnabled(this)
        daily.setOnCheckedChangeListener { _, on ->
            Spotlight.setEnabled(this, on)
            if (on) changeNow(force = false)
        }

        val target = findViewById<RadioGroup>(R.id.target)
        target.check(
            when (Spotlight.target(this)) {
                Spotlight.TARGET_HOME -> R.id.target_home
                Spotlight.TARGET_LOCK -> R.id.target_lock
                else -> R.id.target_both
            },
        )
        target.setOnCheckedChangeListener { _, id ->
            Spotlight.setTarget(
                this,
                when (id) {
                    R.id.target_home -> Spotlight.TARGET_HOME
                    R.id.target_lock -> Spotlight.TARGET_LOCK
                    else -> Spotlight.TARGET_BOTH
                },
            )
        }

        showCollections()

        findViewById<Button>(R.id.change_now).setOnClickListener { changeNow(force = true) }
        findViewById<Button>(R.id.browse).setOnClickListener {
            startActivity(
                Intent.createChooser(
                    Intent(Intent.ACTION_SET_WALLPAPER),
                    getString(R.string.browse_all),
                ),
            )
        }
        findViewById<Button>(R.id.credits).setOnClickListener {
            startActivity(Intent(this, CreditsActivity::class.java))
        }
    }

    private fun showCollections() {
        val box = findViewById<LinearLayout>(R.id.collections)
        val counts = Spotlight.all(this).groupingBy { it.collection }.eachCount()
        val ordered = Spotlight.COLLECTION_ORDER.filter { it in counts } +
            counts.keys.filter { it !in Spotlight.COLLECTION_ORDER }.sorted()
        val chosen = Spotlight.collections(this).toMutableSet()
        for (collection in ordered) {
            val check = CheckBox(this)
            check.text = getString(R.string.collection_count, label(collection), counts[collection])
            check.textSize = 16f
            check.minHeight = (48 * resources.displayMetrics.density).toInt()
            check.isChecked = collection in chosen
            check.setOnCheckedChangeListener { button, on ->
                if (on) chosen += collection else chosen -= collection
                if (chosen.isEmpty()) {
                    // At least one collection: the spotlight needs something to pick from.
                    button.isChecked = true
                    chosen += collection
                    Toast.makeText(this, R.string.pick_one_collection, Toast.LENGTH_SHORT).show()
                    return@setOnCheckedChangeListener
                }
                Spotlight.setCollections(this, chosen.toSet())
            }
            box.addView(check)
        }
    }

    private fun label(collection: String): String = getString(
        when (collection) {
            "orbs" -> R.string.collection_orbs
            "gradient" -> R.string.collection_gradient
            "nature" -> R.string.collection_nature
            "space" -> R.string.collection_space
            "art" -> R.string.collection_art
            "lineage" -> R.string.collection_lineage
            else -> R.string.collection_other
        },
    )

    private fun changeNow(force: Boolean) {
        val context = applicationContext
        thread {
            val changed = Spotlight.changeIfNewDay(context, force)
            if (changed) {
                runOnUiThread {
                    Toast.makeText(context, R.string.changed, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}
