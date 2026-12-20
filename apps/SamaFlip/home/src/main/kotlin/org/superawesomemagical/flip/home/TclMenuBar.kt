// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// TCL feature phones (TCL Flip 2 / Dumbphone 2) add a soft-key label bar to the bottom of every
// window: android.widget.MenuBar, reached with Activity.getMenuBar() / Dialog.getMenuBar(). Its
// own apps label it with setSoftKeyName(position, text), positions 0 = left, 1 = middle (OK),
// 2 = right. Left empty it's a black strip under our own bar, so on those phones we fill it in
// and hide ours. Not a public API: reached by reflection, and anything that fails just means
// "no TCL bar here" (the emulator, other phones), so our own bar stays.
package org.superawesomemagical.flip.home

import android.util.Log

object TclMenuBar {
    /** Labels the TCL bar of [owner] (an Activity or Dialog). True if this phone has one. */
    fun label(owner: Any, left: String, center: String, right: String): Boolean = try {
        val bar = owner.javaClass.getMethod("getMenuBar").invoke(owner) ?: throw NoSuchMethodException("null")
        val set = bar.javaClass.getMethod("setSoftKeyName", Int::class.javaPrimitiveType, String::class.java)
        set.invoke(bar, 0, left)
        set.invoke(bar, 1, center)
        set.invoke(bar, 2, right)
        true
    } catch (e: Throwable) {
        if (e !is NoSuchMethodException) Log.w("SamaFlipHome", "TCL soft-key bar didn't take labels", e)
        false
    }
}
