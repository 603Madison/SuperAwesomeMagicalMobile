// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.home

import android.app.Activity
import android.content.Context
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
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
