// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.home

import android.app.Activity
import android.content.res.Configuration
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONObject

/**
 * Settings → Display → Colour scheme (D74): SuperAwesomeMagicalLinux's colour schemes for the
 * whole phone. SuperAwesomeMagical (the purple, green and blue Aurora theme) is the default.
 */
class ColorSchemeActivity : Activity() {
    private lateinit var column: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = getString(R.string.color_scheme)
        actionBar?.setDisplayHomeAsUpEnabled(true)
        column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(20))
        }
        setContentView(ScrollView(this).apply { addView(column) })
        show()
    }

    override fun onNavigateUp(): Boolean {
        finish()
        return true
    }

    private fun current(): String =
        Settings.Secure.getString(contentResolver, SETTING) ?: ColorSchemePreviews.ALL.first().id

    private fun show() {
        column.removeAllViews()
        column.addView(TextView(this).apply {
            text = getString(R.string.color_scheme_intro)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            alpha = 0.72f
            setPadding(0, 0, 0, dp(8))
        })
        val dark = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES
        val chosen = current()
        for (scheme in ColorSchemePreviews.ALL) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(10), 0, dp(10))
                isClickable = true
                setOnClickListener { choose(scheme.id) }
            }
            row.addView(RadioButton(this).apply {
                isChecked = scheme.id == chosen
                isClickable = false
            })
            row.addView(TextView(this).apply {
                text = scheme.label
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
                if (scheme.id == chosen) setTypeface(typeface, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            for (color in if (dark) scheme.dark else scheme.light) row.addView(swatch(color))
            column.addView(row)
        }
    }

    private fun swatch(color: Int): View = View(this).apply {
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
            setStroke(dp(1), 0x33888888)
        }
        layoutParams = LinearLayout.LayoutParams(dp(24), dp(24)).apply { marginStart = dp(6) }
    }

    /**
     * Picks a scheme. The theme also goes back to SAM colours if the person had chosen wallpaper
     * colours in Wallpaper & style (the scheme only applies to SAM colours).
     */
    private fun choose(id: String) {
        val cr = contentResolver
        Settings.Secure.putString(cr, SETTING, id)
        val key = Settings.Secure.THEME_CUSTOMIZATION_OVERLAY_PACKAGES
        val json = try { JSONObject(Settings.Secure.getString(cr, key) ?: "{}") } catch (e: Exception) { JSONObject() }
        if (json.optString(COLOR_SOURCE_KEY) != SAMA_SOURCE) {
            json.remove("android.theme.customization.system_palette")
            json.remove("android.theme.customization.accent_color")
            json.put(COLOR_SOURCE_KEY, SAMA_SOURCE)
            json.put("_applied_timestamp", System.currentTimeMillis())
            Settings.Secure.putString(cr, key, json.toString())
        }
        show()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    companion object {
        /** Must match SystemUI's SamaColorSchemes.SETTING. */
        const val SETTING = "sama_color_scheme"
        private const val COLOR_SOURCE_KEY = "android.theme.customization.color_source"
        /** Must match SystemUI's AuroraTheme.COLOR_SOURCE. */
        private const val SAMA_SOURCE = "sama_aurora"
    }
}
