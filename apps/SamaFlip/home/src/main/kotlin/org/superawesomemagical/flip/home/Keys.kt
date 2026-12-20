// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// Flip phones don't agree on key codes. The soft keys arrive as SOFT_LEFT/SOFT_RIGHT on some,
// MENU on others, F1/F2 on a few. Everything that reads keys goes through here, and Settings ->
// Key test shows what a given phone really sends, so a new phone is one edit to support.
package org.superawesomemagical.flip.home

import android.view.KeyEvent

object Keys {
    fun isOk(code: Int) = code == KeyEvent.KEYCODE_DPAD_CENTER ||
        code == KeyEvent.KEYCODE_ENTER || code == KeyEvent.KEYCODE_NUMPAD_ENTER

    fun isSoftLeft(code: Int) = code == KeyEvent.KEYCODE_SOFT_LEFT ||
        code == KeyEvent.KEYCODE_MENU || code == KeyEvent.KEYCODE_F1

    fun isSoftRight(code: Int) = code == KeyEvent.KEYCODE_SOFT_RIGHT || code == KeyEvent.KEYCODE_F2

    fun isBack(code: Int) = code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_DEL ||
        code == KeyEvent.KEYCODE_CLEAR

    /** The digit (or * #) a key types, or null. Digits 1-9 also pick list rows. */
    fun dialChar(code: Int): Char? = when (code) {
        in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> '0' + (code - KeyEvent.KEYCODE_0)
        in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 -> '0' + (code - KeyEvent.KEYCODE_NUMPAD_0)
        KeyEvent.KEYCODE_STAR, KeyEvent.KEYCODE_NUMPAD_MULTIPLY -> '*'
        KeyEvent.KEYCODE_POUND -> '#'
        else -> null
    }

    /** 1..9 for the number keys, else null (0, * and # aren't row shortcuts). */
    fun rowNumber(code: Int): Int? = dialChar(code)?.takeIf { it in '1'..'9' }?.let { it - '0' }
}
