// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.fonts

import android.os.Bundle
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
    }

    private fun leave(result: Int) {
        setResult(result)
        finish()
    }
}
