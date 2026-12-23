// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.protection

import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.graphics.Typeface
import android.widget.RadioButton
import android.widget.RadioGroup
import androidx.appcompat.app.AppCompatActivity
import com.google.android.setupcompat.template.FooterBarMixin
import com.google.android.setupcompat.template.FooterButton
import com.google.android.setupcompat.util.ResultCodes.RESULT_SKIP
import com.google.android.setupdesign.GlifLayout

/** The setup wizard's page. Back returns to the page before it; Skip changes nothing. */
class SetupActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store(this)
        if (!store.mayChange()) {
            leave(RESULT_SKIP)
            return
        }
        setContentView(R.layout.setup)
        val group = requireViewById<RadioGroup>(R.id.levels)
        val buttons = mapOf(
            Level.RELAXED to R.id.relaxed, Level.BALANCED to R.id.balanced, Level.HARDENED to R.id.hardened)
        for ((level, id) in buttons) requireViewById<RadioButton>(id).text = describe(level)
        if (savedInstanceState == null) {
            Levels.matching(store.now())?.let { group.check(buttons.getValue(it)) }
        }

        val footer = requireViewById<GlifLayout>(R.id.setup).getMixin(FooterBarMixin::class.java)
        footer.setPrimaryButton(FooterButton.Builder(this)
            .setText(R.string.next)
            .setButtonType(FooterButton.ButtonType.NEXT)
            .setTheme(com.google.android.setupdesign.R.style.SudGlifButton_Primary)
            .setListener {
                buttons.entries.firstOrNull { it.value == group.checkedRadioButtonId }?.let { store.choose(it.key) }
                // A new phone has nothing worth going back to.
                store.forget()
                leave(RESULT_OK)
            }
            .build())
        footer.setSecondaryButton(FooterButton.Builder(this)
            .setText(R.string.skip)
            .setButtonType(FooterButton.ButtonType.SKIP)
            .setTheme(com.google.android.setupdesign.R.style.SudGlifButton_Secondary)
            .setListener { leave(RESULT_SKIP) }
            .build())
    }

    private fun leave(result: Int) {
        setResult(result)
        finish()
    }

    private fun describe(level: Level) = SpannableStringBuilder().apply {
        append(getString(Words.name(level)))
        setSpan(StyleSpan(Typeface.BOLD), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        val start = length
        append("\n").append(getString(Words.about(level)))
        setSpan(RelativeSizeSpan(0.875f), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
}
