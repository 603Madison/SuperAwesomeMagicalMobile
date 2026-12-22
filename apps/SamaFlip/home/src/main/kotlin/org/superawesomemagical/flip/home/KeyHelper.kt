// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// Taught keys (D85): extra keys, like the mail key, that open what you choose.
//
// SAM Home handles them on the home screen by itself. The key helper (an accessibility service,
// off unless you turn it on) makes them work everywhere, and gets them before the phone's own
// software does. Android shows it every key press, so it's kept as small as possible: it looks
// at the key code, acts on the taught keys, and passes everything else on untouched. It stores
// nothing, can't read the screen, and SAM Home has no internet permission.
package org.superawesomemagical.flip.home

import org.superawesomemagical.flip.ui.*
import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

object TaughtKeys {
    /** A stable name for a key. Some phones send code 0 and only the scan code tells keys apart. */
    fun id(event: KeyEvent): String =
        if (event.keyCode != KeyEvent.KEYCODE_UNKNOWN) "code:${event.keyCode}" else "scan:${event.scanCode}"

    /**
     * Keys that can't be taught: calling, typing, moving around, and turning the phone on or off
     * must always do their normal job.
     */
    fun isReserved(event: KeyEvent): Boolean {
        val c = event.keyCode
        return Keys.isOk(c) || Keys.isSoftLeft(c) || Keys.isSoftRight(c) || Keys.isBack(c) ||
            Keys.dialChar(c) != null || KeyEvent.isModifierKey(c) || c in RESERVED ||
            c in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z ||
            (c == KeyEvent.KEYCODE_UNKNOWN && event.scanCode == 0)
    }

    private val RESERVED = setOf(
        KeyEvent.KEYCODE_CALL, KeyEvent.KEYCODE_ENDCALL, KeyEvent.KEYCODE_HEADSETHOOK,
        KeyEvent.KEYCODE_POWER, KeyEvent.KEYCODE_SLEEP, KeyEvent.KEYCODE_WAKEUP, KeyEvent.KEYCODE_SOFT_SLEEP,
        KeyEvent.KEYCODE_HOME, KeyEvent.KEYCODE_APP_SWITCH,
        KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE, KeyEvent.KEYCODE_MUTE,
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
        KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_PLUS,
    )

    fun name(id: String): String {
        val code = id.removePrefix("code:").toIntOrNull() ?: return "Key ${id.removePrefix("scan:")}"
        return when (code) {
            KeyEvent.KEYCODE_ENVELOPE -> "Mail key"
            KeyEvent.KEYCODE_CAMERA -> "Camera key"
            KeyEvent.KEYCODE_CONTACTS -> "Contacts key"
            KeyEvent.KEYCODE_EXPLORER -> "Browser key"
            KeyEvent.KEYCODE_VOICE_ASSIST, KeyEvent.KEYCODE_ASSIST -> "Assistant key"
            else -> KeyEvent.keyCodeToString(code).removePrefix("KEYCODE_").replace('_', ' ').lowercase()
                .replaceFirstChar { it.uppercase() }.let { if (it.toIntOrNull() != null) "Key $it" else "$it key" }
        }
    }

    /** What this key opens, or null if it isn't a taught key. */
    fun target(prefs: Prefs, event: KeyEvent): String? {
        if (isReserved(event)) return null
        val id = id(event)
        return if (id in prefs.taught) prefs.shortcut(id).ifEmpty { null } else null
    }

    /** Is the key helper turned on in the phone's accessibility settings? */
    fun helperOn(context: Context): Boolean {
        val me = ComponentName(context, KeyHelperService::class.java)
        return Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            .orEmpty().split(':').any { ComponentName.unflattenFromString(it) == me }
    }
}

class KeyHelperService : AccessibilityService() {
    private val prefs by lazy { Prefs(this) }
    private val apps by lazy { Apps(this) }
    private var held: String? = null  // the taught key that's down, so its release is ours too

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val id = TaughtKeys.id(event)
        if (event.action == KeyEvent.ACTION_UP) {
            if (held != id) return false
            held = null
            return true
        }
        // The "Teach a key" screen is open: it gets the key, even one the phone would act on.
        teaching?.let { teach ->
            if (TaughtKeys.isReserved(event)) return false
            held = id
            if (event.repeatCount == 0) teach(event)
            return true
        }
        val target = TaughtKeys.target(prefs, event) ?: return false
        if (getSystemService(KeyguardManager::class.java).isKeyguardLocked) return false
        held = id
        if (event.repeatCount == 0) Targets.open(this, apps, target)
        return true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit  // asks for none
    override fun onInterrupt() = Unit

    companion object {
        /** Set while the "Teach a key" screen is showing. Main thread only, like onKeyEvent. */
        var teaching: ((KeyEvent) -> Unit)? = null
    }
}
