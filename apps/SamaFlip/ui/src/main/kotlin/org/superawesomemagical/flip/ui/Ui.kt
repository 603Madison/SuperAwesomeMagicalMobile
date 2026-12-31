// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// The look (D24, D85): Lexend everywhere, rounded shapes, calm colours, generous spacing scaled
// down for a 2.8" 240x320 screen. Views are built in code so the palette and text size can change
// without restarting, and so there's nothing touch-only hiding in a layout file.
package org.superawesomemagical.flip.ui

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.widget.TextView
import kotlin.math.roundToInt

/** One set of colours. All text/background pairs meet WCAG AA. */
data class Palette(
    val bg: Int,       // screen background
    val card: Int,     // soft-key bar, dialogs
    val focus: Int,    // the highlighted row (where the D-pad is)
    val onFocus: Int,  // text on the highlighted row
    val text: Int,
    val quiet: Int,    // secondary text
    val name: Int,     // purple: names (the SAM Linux colour grammar, D67)
    val date: Int,     // blue: times and dates
) {
    companion object {
        val DARK = Palette(
            bg = 0xFF14121B.toInt(), card = 0xFF221F2E.toInt(), focus = 0xFF6E55E0.toInt(),
            onFocus = 0xFFFFFFFF.toInt(), text = 0xFFECE9F5.toInt(), quiet = 0xFFA9A4BA.toInt(),
            name = 0xFFB9A8FF.toInt(), date = 0xFF8EC5FF.toInt(),
        )
        val LIGHT = Palette(
            bg = 0xFFF6F4FB.toInt(), card = 0xFFFFFFFF.toInt(), focus = 0xFF5B3FD1.toInt(),
            onFocus = 0xFFFFFFFF.toInt(), text = 0xFF1C1A24.toInt(), quiet = 0xFF5E5970.toInt(),
            name = 0xFF5B3FD1.toInt(), date = 0xFF1E63B8.toInt(),
        )
        /** On top of a picture: DARK with lighter text. tools/make-flip-backgrounds.py checks it. */
        val PICTURE = DARK.copy(
            text = 0xFFFFFFFF.toInt(), quiet = 0xFFFFFFFF.toInt(),
            name = 0xFFD6CBFF.toInt(), date = 0xFFBFDFFF.toInt(),
        )
    }
}

/** Lexend at a given weight, from the variable font in assets. Cached: Typefaces are heavy. */
object Fonts {
    private val cache = HashMap<Int, Typeface>()

    fun lexend(context: Context, weight: Int): Typeface = cache.getOrPut(weight) {
        try {
            Typeface.Builder(context.assets, "fonts/Lexend-VF.ttf")
                .setFontVariationSettings("'wght' $weight")
                .build()
        } catch (e: Exception) {
            Typeface.create(Typeface.SANS_SERIF, if (weight >= 600) Typeface.BOLD else Typeface.NORMAL)
        }
    }
}

/** Per-screen helper: the current palette and text size, plus small view builders. */
class Sam(val context: Context, val light: Boolean = false, val large: Boolean = false,
          val p: Palette = if (light) Palette.LIGHT else Palette.DARK) {
    val scale = if (large) 1.2f else 1f

    fun dp(v: Number): Int = (v.toFloat() * context.resources.displayMetrics.density).roundToInt()

    fun text(size: Float, weight: Int = 400, color: Int = p.text): TextView = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size * scale)
        typeface = Fonts.lexend(context, weight)
        setTextColor(color)
        includeFontPadding = false
        // No italics anywhere (D24); Lexend has none anyway.
    }

    fun rounded(color: Int, radiusDp: Number = 14): GradientDrawable = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radiusDp).toFloat()
    }

    fun title(s: CharSequence): TextView = text(17f, 600).apply {
        text = s
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(12), dp(10), dp(12), dp(6))
    }
}
