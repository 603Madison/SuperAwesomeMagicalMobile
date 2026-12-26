// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.fonts

import android.os.Bundle
import android.os.PowerManager
import android.view.View
import android.widget.RadioGroup
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity

class MainActivity : CollapsingToolbarBaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.main)
        val mayChoose = SystemFont.mayChoose(this)
        val fonts = requireViewById<RadioGroup>(R.id.fonts)
        val note = requireViewById<TextView>(R.id.note)
        val restart = requireViewById<View>(R.id.restart)
        note.setText(if (mayChoose) R.string.note else R.string.admin_only)
        restart.visibility = if (mayChoose) View.VISIBLE else View.GONE
        restart.setOnClickListener { askRestart() }

        fonts.showFonts()
        fonts.check(SystemFont.chosen(contentResolver).button)
        for (i in 0 until fonts.childCount) fonts.getChildAt(i).isEnabled = mayChoose
        fonts.setOnCheckedChangeListener { group, _ ->
            if (mayChoose) group.pickedFont()?.let { SystemFont.choose(contentResolver, it) }
        }
    }

    private fun askRestart() {
        AlertDialog.Builder(this)
            .setTitle(R.string.restart_title)
            .setMessage(R.string.restart_text)
            .setPositiveButton(R.string.restart) { _, _ -> getSystemService(PowerManager::class.java)!!.reboot(null) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
