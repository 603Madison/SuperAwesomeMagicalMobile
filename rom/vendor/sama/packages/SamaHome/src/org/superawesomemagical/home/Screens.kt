// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.home

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.Button
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * The layout of SAM Home's screens: a back arrow and a big title, then the content, scrolling.
 *
 * Android 15 and later draw apps edge to edge, and the old title bar no longer moves the content
 * clear of the status bar. So these screens have no title bar of their own; they pad themselves by
 * the status and navigation bars instead, the same on every version.
 */
object Screens {
    fun show(activity: Activity, title: CharSequence, content: View) {
        val ctx: Context = activity
        fun dp(v: Int) = (v * ctx.resources.displayMetrics.density).toInt()
        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(8), dp(20), dp(4))
            addView(ImageButton(ctx).apply {
                setImageResource(R.drawable.ic_sama_back)
                background = ctx.getDrawable(
                    resolveAttr(ctx, android.R.attr.selectableItemBackgroundBorderless))
                contentDescription = ctx.getString(R.string.back)
                setOnClickListener { activity.finish() }
            }, LinearLayout.LayoutParams(dp(48), dp(48)))
            addView(TextView(ctx).apply {
                text = title
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(primaryText(ctx))
                setPadding(dp(8), 0, 0, 0)
            })
        }
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            addView(header, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            addView(ScrollView(ctx).apply { addView(content) }, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        }
        root.setOnApplyWindowInsetsListener { v, insets ->
            val bars = insets.getInsets(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsets.CONSUMED
        }
        activity.setContentView(root)
    }

    /** A button for a small action in a list: the accent colour on a faint pill of the same colour. */
    fun smallButton(ctx: Context): Button {
        val accent = ctx.getColor(resolveAttr(ctx, android.R.attr.colorAccent))
        return pillButton(ctx, accent, faint(accent, 0x26), faint(accent, 0x40))
    }

    /** The one main button of a page: a filled pill in the accent colour. */
    fun mainButton(ctx: Context): Button {
        val accent = ctx.getColor(resolveAttr(ctx, android.R.attr.colorAccent))
        val text = if (Color.luminance(accent) > 0.4f) 0xFF1B1B1F.toInt() else Color.WHITE
        return pillButton(ctx, text, accent, faint(text, 0x40))
    }

    private fun pillButton(ctx: Context, text: Int, fill: Int, ripple: Int): Button {
        fun dp(v: Int) = (v * ctx.resources.displayMetrics.density).toInt()
        fun pill(color: Int) = GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(24).toFloat()
        }
        return Button(ctx, null, android.R.attr.borderlessButtonStyle).apply {
            setTextColor(text)
            minHeight = dp(48)
            minWidth = 0
            minimumWidth = 0
            // Drawn a little smaller than the area that takes the tap, so it has space around it.
            background = InsetDrawable(RippleDrawable(ColorStateList.valueOf(ripple),
                pill(fill), pill(Color.WHITE)), 0, dp(5), dp(6), dp(5))
            setPadding(dp(20), dp(10), dp(26), dp(10))
        }
    }

    private fun faint(color: Int, alpha: Int) = (color and 0xFFFFFF) or (alpha shl 24)

    /** The theme's main text colour (plain TextViews default to the dimmer secondary one). */
    fun primaryText(ctx: Context): Int {
        val a = ctx.obtainStyledAttributes(intArrayOf(android.R.attr.textColorPrimary))
        try {
            return a.getColor(0, 0xFFFFFFFF.toInt())
        } finally {
            a.recycle()
        }
    }

    private fun resolveAttr(ctx: Context, attr: Int): Int {
        val tv = TypedValue()
        ctx.theme.resolveAttribute(attr, tv, true)
        return tv.resourceId
    }
}
