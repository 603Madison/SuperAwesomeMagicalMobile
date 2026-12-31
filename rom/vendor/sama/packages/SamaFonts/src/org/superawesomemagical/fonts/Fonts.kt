// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.fonts

import android.content.ContentResolver
import android.graphics.Typeface
import android.os.UserManager
import android.content.Context
import android.provider.Settings
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import android.widget.RadioButton
import android.widget.RadioGroup

/** The fonts to choose from. [family] is the name in the system's font list (fonts.xml). */
enum class SystemFont(val saved: String, val family: String, val button: Int, val title: Int, val about: Int) {
    LEXEND("", "lexend", R.id.lexend, R.string.lexend, R.string.lexend_about),
    ATKINSON("atkinson-hyperlegible", "atkinson-hyperlegible", R.id.atkinson, R.string.atkinson, R.string.atkinson_about),
    OPENDYSLEXIC("opendyslexic", "opendyslexic", R.id.opendyslexic, R.string.opendyslexic, R.string.opendyslexic_about),
    ROBOTO("roboto", "roboto", R.id.roboto, R.string.roboto, R.string.roboto_about);

    companion object {
        /** SamaFont.java in the system reads this. Unset means Lexend. */
        private const val SETTING = "sama_font"

        fun chosen(resolver: ContentResolver): SystemFont {
            val saved = Settings.Global.getString(resolver, SETTING).orEmpty()
            return entries.firstOrNull { it.saved == saved } ?: LEXEND
        }

        fun choose(resolver: ContentResolver, font: SystemFont) {
            if (font != chosen(resolver)) Settings.Global.putString(resolver, SETTING, font.saved)
        }

        /** One font for everyone who uses the phone, so its main person picks it. */
        fun mayChoose(context: Context): Boolean =
            context.getSystemService(UserManager::class.java)!!.isAdminUser
    }
}

/** Each card is written in its own font. */
fun RadioGroup.showFonts() {
    for (font in SystemFont.entries) {
        requireViewById<RadioButton>(font.button).apply {
            typeface = Typeface.create(font.family, Typeface.NORMAL)
            text = SpannableStringBuilder(context.getString(font.title)).apply {
                val start = length
                append("\n").append(context.getString(font.about))
                append("\n").append(context.getString(R.string.sample))
                setSpan(RelativeSizeSpan(0.875f), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
    }
}

fun RadioGroup.pickedFont(): SystemFont? = SystemFont.entries.firstOrNull { it.button == checkedRadioButtonId }
