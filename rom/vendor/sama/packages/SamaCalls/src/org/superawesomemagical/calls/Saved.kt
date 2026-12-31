// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.calls

import android.content.Context

/** The choices on the page. Whether it's on at all is Android's call screening role (Screening.kt). */
class Saved(private val context: Context) {
    private val prefs = context.getSharedPreferences("quiet_calls", Context.MODE_PRIVATE)

    var ringIfCalled: Boolean
        get() = prefs.getBoolean("ring_if_called", true)
        set(value) = prefs.edit().putBoolean("ring_if_called", value).apply()

    var ringIfTwice: Boolean
        get() = prefs.getBoolean("ring_if_twice", false)
        set(value) = prefs.edit().putBoolean("ring_if_twice", value).apply()

    fun replies(): List<String> = context.resources.getStringArray(R.array.replies)
        .mapIndexed { i, original -> prefs.getString("reply_$i", null) ?: original }

    /** An empty text brings the original back. */
    fun setReply(index: Int, text: String) = prefs.edit().run {
        if (text.isBlank()) remove("reply_$index") else putString("reply_$index", text.trim())
        apply()
    }
}
