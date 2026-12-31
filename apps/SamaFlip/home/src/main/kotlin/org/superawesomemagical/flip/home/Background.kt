// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// The picture behind the home screen: an aurora, or none. Only the home screen has it; lists stay
// plain, so they're easy to read. tools/make-flip-backgrounds.py makes the pictures and dims what's
// behind the text. Credits: apps/SamaFlip/home/BACKGROUND-CREDITS.md.
package org.superawesomemagical.flip.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.Drawable
import android.util.TypedValue
import android.widget.ImageView
import org.superawesomemagical.flip.ui.Palette
import org.superawesomemagical.flip.ui.Sam

enum class Background(val id: String, val label: String, val picture: Int) {
    HOT_SPRING("hot_spring", "Aurora: hot spring", R.drawable.bg_hot_spring),
    TREES("trees", "Aurora: trees", R.drawable.bg_trees),
    LAKE("lake", "Aurora: lake", R.drawable.bg_lake),
    MOUNTAINS("mountains", "Aurora: mountains", R.drawable.bg_mountains),
    PLAIN("plain", "Plain (no picture)", 0);

    /** The home screen's look. A picture is dark, so it gets light text in the light theme too. */
    fun sam(context: Context, prefs: Prefs): Sam =
        if (this == PLAIN) Sam(context, prefs.lightTheme, prefs.largeText)
        else Sam(context, light = false, large = prefs.largeText, p = Palette.PICTURE)

    /** The picture, filling the screen behind everything. Null for PLAIN. */
    fun view(context: Context): ImageView? {
        if (this == PLAIN) return null
        val bitmap = loaded?.takeIf { it.first == this }?.second ?: decode(context, 1) ?: return null
        loaded = this to bitmap
        return ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setImageBitmap(bitmap)
            importantForAccessibility = ImageView.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
    }

    /** A small one, for the list in Settings. */
    fun thumbnail(context: Context): Drawable? =
        if (this == PLAIN) null else decode(context, 8)?.let { android.graphics.drawable.BitmapDrawable(context.resources, it) }

    private fun decode(context: Context, sample: Int): Bitmap? {
        val value = TypedValue()
        return context.resources.openRawResource(picture, value).use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        }
    }

    companion object {
        val DEFAULT = HOT_SPRING
        fun of(id: String?): Background = entries.firstOrNull { it.id == id } ?: DEFAULT

        /** The home screen is rebuilt each time it opens, so the picture is only read once (about 1 MB). */
        private var loaded: Pair<Background, Bitmap>? = null
    }
}
