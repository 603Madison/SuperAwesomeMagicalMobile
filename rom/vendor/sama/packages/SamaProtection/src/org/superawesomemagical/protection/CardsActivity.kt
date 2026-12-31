// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.protection

import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.setupcompat.template.FooterBarMixin
import com.google.android.setupcompat.template.FooterButton
import com.google.android.setupcompat.util.ResultCodes.RESULT_SKIP
import com.google.android.setupdesign.GlifLayout

/**
 * A setup wizard page with three choices. Back returns to the page before it. Next needs a choice,
 * so nothing is ever picked for someone without them seeing it.
 */
abstract class CardsActivity : AppCompatActivity() {
    protected val store by lazy { Store(this) }

    protected abstract val titleText: Int
    protected abstract val aboutText: Int
    /** The name and text of each of the three choices. */
    protected abstract val choices: List<Pair<Int, Int>>
    /** Which choice is marked at first, or null. */
    protected abstract fun marked(): Int?
    protected abstract fun next(choice: Int)
    protected abstract fun skip()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!store.mayChange()) {
            leave(RESULT_SKIP)
            return
        }
        setContentView(R.layout.setup)
        val page = requireViewById<GlifLayout>(R.id.setup)
        page.setHeaderText(titleText)
        page.setDescriptionText(aboutText)
        val group = requireViewById<RadioGroup>(R.id.cards)
        choices.forEachIndexed { i, (name, about) ->
            requireViewById<RadioButton>(CARDS[i]).text = describe(name, about)
        }
        if (savedInstanceState == null) marked()?.let { group.check(CARDS[it]) }

        val footer = page.getMixin(FooterBarMixin::class.java)
        val next = FooterButton.Builder(this)
            .setText(R.string.next)
            .setButtonType(FooterButton.ButtonType.NEXT)
            .setTheme(com.google.android.setupdesign.R.style.SudGlifButton_Primary)
            .setListener {
                val choice = CARDS.indexOf(group.checkedRadioButtonId)
                if (choice >= 0) next(choice)
            }
            .build()
        footer.setPrimaryButton(next)
        footer.setSecondaryButton(FooterButton.Builder(this)
            .setText(R.string.skip)
            .setButtonType(FooterButton.ButtonType.SKIP)
            .setTheme(com.google.android.setupdesign.R.style.SudGlifButton_Secondary)
            .setListener { skip() }
            .build())
        group.setOnCheckedChangeListener { _, id -> next.isEnabled = id in CARDS }
        intent.getStringExtra(EXTRA_STEP)?.let { showStep(it) }
    }

    /** Runs after a rotation has put the marked choice back, too. */
    override fun onPostCreate(savedInstanceState: Bundle?) {
        super.onPostCreate(savedInstanceState)
        val page = findViewById<GlifLayout>(R.id.setup) ?: return
        page.getMixin(FooterBarMixin::class.java).primaryButton.isEnabled =
            requireViewById<RadioGroup>(R.id.cards).checkedRadioButtonId in CARDS
    }

    protected fun leave(result: Int, data: Intent? = null) {
        setResult(result, data)
        finish()
    }

    /** "Step 3 of 9", in the top corner like on the wizard's own pages. */
    private fun showStep(step: String) {
        val label = TextView(this, null, 0, R.style.StepLabel)
        label.text = step
        addContentView(label, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.TOP or Gravity.END))
        label.setOnApplyWindowInsetsListener { view, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            view.translationY = bars.top.toFloat()
            insets
        }
        label.requestApplyInsets()
    }

    private fun describe(name: Int, about: Int) = SpannableStringBuilder().apply {
        append(getString(name))
        setSpan(StyleSpan(Typeface.BOLD), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        val start = length
        append("\n").append(getString(about))
        setSpan(RelativeSizeSpan(0.875f), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    private companion object {
        val CARDS = listOf(R.id.card1, R.id.card2, R.id.card3)
        const val EXTRA_STEP = "org.superawesomemagical.extra.STEP"
    }
}
