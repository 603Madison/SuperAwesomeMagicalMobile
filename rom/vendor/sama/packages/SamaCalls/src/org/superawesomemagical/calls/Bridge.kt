// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.calls

import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.ParcelFileDescriptor
import android.os.RemoteException
import android.os.SystemProperties
import android.os.UserHandle
import android.util.Log

/**
 * "Calls on both phones" (D108). SAM Messages talks to your other phone; this app only works the
 * calls. They meet here. The words both sides use are in this file and in SAM Messages' HostLink.kt:
 * change them together.
 */
object Bridge {
    private const val TAG = "SamaCalls"
    private const val MESSAGES = "org.superawesomemagical.messages"

    // From SAM Messages.
    const val HELLO = 1       // replyTo: where to send news
    const val TAKE = 2        // ID, HEAR, SPEAK: answer this ringing call for the other phone
    const val DIAL = 3        // ID, NUMBER, HEAR, SPEAK: place a call for the other phone
    const val END = 4         // ID: hang up
    const val TONE = 5        // ID, KEY: a key pressed during the call

    // To SAM Messages.
    const val SHARE = 11      // ON: whether this phone shares its calls
    const val RING = 12       // ID, NUMBER, NAME, QUIET
    const val STATE = 13      // ID, NOW, WHY

    const val ID = "id"
    const val NUMBER = "number"
    const val NAME = "name"
    const val QUIET = "quiet"
    const val HEAR = "hear"   // pipe: this app writes what the caller says
    const val SPEAK = "speak" // pipe: this app reads what you say
    const val KEY = "key"
    const val ON = "on"
    const val NOW = "now"     // "dialing", "active" or "over"
    const val WHY = "why"     // for "over": "ended", "answered", "here", "busy", "emergency", "failed"

    private var remote: Messenger? = null
    var calls: SharedCallService? = null
    /** A call the other phone asked for, until Android shows it to us. */
    var dialing: Dialing? = null

    class Dialing(val id: String, val number: String, val sound: Pipes)
    class Pipes(val hear: ParcelFileDescriptor, val speak: ParcelFileDescriptor) {
        fun close() { runCatching { hear.close() }; runCatching { speak.close() } }
    }

    // ------------------------------------------------------------------ The switch

    private fun prefs(context: Context) = context.getSharedPreferences("both_phones", Context.MODE_PRIVATE)

    fun isOn(context: Context) = prefs(context).getBoolean("on", false) && canShare(context)

    /** Off means Android doesn't even start the part that sees calls. */
    fun set(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean("on", on).commit()
        context.packageManager.setComponentEnabledSetting(ComponentName(context, SharedCallService::class.java),
            if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DEFAULT,
            PackageManager.DONT_KILL_APP)
        if (!on) calls?.letGo()
        tell(SHARE) { putBoolean(ON, on) }
    }

    fun canShare(context: Context): Boolean = UserHandle.myUserId() == UserHandle.USER_SYSTEM &&
        (isTest() || runCatching {
            context.getSystemService(AudioManager::class.java)!!.isPstnCallAudioInterceptable
        }.getOrDefault(false))

    /** The emulator has no call sound to pass on. This uses a test tone there. Never in a release. */
    fun isTest() = Build.IS_DEBUGGABLE && SystemProperties.getBoolean("persist.sama.bridge_test", false)

    // ------------------------------------------------------------------ Talking to SAM Messages

    fun tell(what: Int, fill: Bundle.() -> Unit) {
        val to = remote ?: return
        try {
            to.send(Message.obtain(null, what).apply { data = Bundle().apply(fill) })
        } catch (e: RemoteException) {
            Log.w(TAG, "SAM Messages is gone")
        }
    }

    fun over(id: String, why: String) = tell(STATE) {
        putString(ID, id); putString(NOW, "over"); putString(WHY, why)
    }

    /** Only the SAM Messages that is part of the system. An app that merely uses its name isn't. */
    private fun isMessages(context: Context, uid: Int): Boolean =
        UserHandle.getUserId(uid) == UserHandle.USER_SYSTEM &&
            context.packageManager.getPackagesForUid(uid)?.toList() == listOf(MESSAGES) &&
            context.packageManager.getApplicationInfo(MESSAGES, 0).flags and ApplicationInfo.FLAG_SYSTEM != 0

    fun receive(context: Context, message: Message) {
        val data = message.data
        val sound = pipes(data)
        if (!runCatching { isMessages(context, message.sendingUid) }.getOrDefault(false)) {
            Log.w(TAG, "Refused an app that isn't SAM Messages")
            sound?.close()
            return
        }
        if (message.what == HELLO) {
            hello(context, message.replyTo ?: return)
            return
        }
        val id = data.getString(ID) ?: return
        if (!isOn(context)) {
            sound?.close()
            over(id, "failed")
            return
        }
        when (message.what) {
            TAKE -> if (sound == null) over(id, "failed") else calls?.take(id, sound) ?: run {
                sound.close()
                over(id, "ended")
            }
            DIAL -> if (sound == null) over(id, "failed") else Dial.start(context, id, data.getString(NUMBER), sound)
            END -> if (calls?.end(id) != true) Dial.cancel(id)
            TONE -> data.getString(KEY)?.singleOrNull()?.let { calls?.tone(id, it) }
        }
    }

    @Suppress("DEPRECATION")
    private fun pipes(data: Bundle): Pipes? {
        val hear = data.getParcelable<ParcelFileDescriptor>(HEAR)
        val speak = data.getParcelable<ParcelFileDescriptor>(SPEAK)
        if (hear != null && speak != null) return Pipes(hear, speak)
        hear?.close()
        speak?.close()
        return null
    }

    private fun hello(context: Context, to: Messenger) {
        remote = to
        runCatching {
            to.binder.linkToDeath({
                Handler(Looper.getMainLooper()).post { if (remote?.binder == to.binder) lost() }
            }, 0)
        }
        tell(SHARE) { putBoolean(ON, isOn(context)) }
        calls?.ringAgain()
    }

    /** SAM Messages stopped. A call it was carrying ends, like any call that loses its connection. */
    private fun lost() {
        remote = null
        calls?.lostRemote()
        dialing?.let { Dial.cancel(it.id) }
    }
}

class BridgeService : Service() {
    private val inbox = Messenger(object : Handler(Looper.getMainLooper()) {
        override fun handleMessage(message: Message) = Bridge.receive(applicationContext, message)
    })

    override fun onBind(intent: Intent): IBinder = inbox.binder
}
