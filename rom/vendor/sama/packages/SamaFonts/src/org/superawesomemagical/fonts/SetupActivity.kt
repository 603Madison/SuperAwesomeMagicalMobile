// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.fonts

import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.RadioGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.setupcompat.template.FooterBarMixin
import com.google.android.setupcompat.template.FooterButton
import com.google.android.setupcompat.util.ResultCodes.RESULT_SKIP
import com.google.android.setupdesign.GlifLayout

/** The setup wizard's page. Back returns to the page before it; Skip changes nothing. */
class SetupActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!SystemFont.mayChoose(this)) {
            leave(RESULT_SKIP)
            return
        }
        setContentView(R.layout.setup)
        val fonts = requireViewById<RadioGroup>(R.id.fonts)
        fonts.showFonts()
        if (savedInstanceState == null) fonts.check(SystemFont.chosen(contentResolver).button)

        val footer = requireViewById<GlifLayout>(R.id.setup).getMixin(FooterBarMixin::class.java)
        footer.setPrimaryButton(FooterButton.Builder(this)
            .setText(R.string.next)
            .setButtonType(FooterButton.ButtonType.NEXT)
            .setTheme(com.google.android.setupdesign.R.style.SudGlifButton_Primary)
            .setListener {
                fonts.pickedFont()?.let { SystemFont.choose(contentResolver, it) }
                leave(RESULT_OK)
            }
            .build())
        footer.setSecondaryButton(FooterButton.Builder(this)
            .setText(R.string.skip)
            .setButtonType(FooterButton.ButtonType.SKIP)
            .setTheme(com.google.android.setupdesign.R.style.SudGlifButton_Secondary)
            .setListener { leave(RESULT_SKIP) }
            .build())
        intent.getStringExtra(EXTRA_STEP)?.let { showStep(it) }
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

    private fun leave(result: Int) {
        setResult(result)
        finish()
    }

    private companion object {
        const val EXTRA_STEP = "org.superawesomemagical.extra.STEP"
    }
}
