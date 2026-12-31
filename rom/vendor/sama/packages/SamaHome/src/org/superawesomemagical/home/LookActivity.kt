// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.home

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Settings → Wallpaper & style (D98): everything about how the phone looks, in one list. Each row
 * opens the page that does the work. Rows whose page isn't on this build aren't shown.
 */
class LookActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = getString(R.string.look)
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(8), 0, dp(20))
        }
        for (row in rows()) {
            if (packageManager.resolveActivity(row.intent, 0) != null) column.addView(view(row))
        }
        Screens.show(this, title, column)
    }

    private class Row(val title: Int, val summary: Int, val intent: Intent)

    private fun rows() = listOf(
        Row(R.string.look_wallpaper, R.string.look_wallpaper_summary, picker()),
        Row(R.string.look_daily, R.string.look_daily_summary, Intent().setComponent(ComponentName(
            "org.superawesomemagical.wallpapers", "org.superawesomemagical.wallpapers.MainActivity"))),
        Row(R.string.color_scheme, R.string.color_scheme_summary,
            Intent(this, ColorSchemeActivity::class.java)),
        Row(R.string.look_font, R.string.look_font_summary, Intent().setComponent(ComponentName(
            "org.superawesomemagical.fonts", "org.superawesomemagical.fonts.MainActivity"))),
        // The picker's own name for its icon page (ThemePickerCustomizationOptionUtil).
        Row(R.string.look_icons, R.string.look_icons_summary,
            picker().putExtra("destination", "icons")),
        Row(R.string.look_dark, R.string.look_dark_summary,
            Intent(Settings.ACTION_DARK_THEME_SETTINGS)),
        Row(R.string.look_size, R.string.look_size_summary,
            Intent("android.settings.TEXT_READING_SETTINGS")),
        Row(R.string.next_up, R.string.next_up_summary,
            Intent(this, NextUpActivity::class.java)),
    )

    private fun picker() = Intent()
        .setComponent(ComponentName("com.android.wallpaper",
            "com.android.customization.picker.CustomizationPickerActivity"))
        .putExtra("com.android.wallpaper.LAUNCH_SOURCE", "app_launched_settings")

    private fun view(row: Row) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(72)
        setPadding(dp(20), dp(12), dp(20), dp(12))
        val ripple = TypedValue()
        theme.resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)
        setBackgroundResource(ripple.resourceId)
        addView(TextView(context).apply {
            setText(row.title)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            setTextColor(Screens.primaryText(context))
        })
        addView(TextView(context).apply {
            setText(row.summary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            alpha = 0.72f
        })
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        setOnClickListener {
            try {
                startActivity(row.intent)
            } catch (e: ActivityNotFoundException) {
                // Switched off since this page opened.
            }
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
