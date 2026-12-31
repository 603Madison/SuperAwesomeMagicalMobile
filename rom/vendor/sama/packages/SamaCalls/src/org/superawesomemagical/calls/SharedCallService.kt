// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.calls

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.provider.BlockedNumberContract
import android.telecom.Call
import android.telecom.InCallService
import android.telecom.VideoProfile
import android.telephony.TelephonyManager
import android.util.Log
import java.util.UUID

/**
 * Sees this phone's calls while "Calls on both phones" is on, and hands one to your other phone when
 * you answer or dial there. Android turns off this phone's own microphone and speaker for that call.
 *
 * If anything goes wrong before the other phone has the call, this phone just keeps ringing. If the
 * connection breaks during a call, the call ends: switching this phone's microphone on in an empty
 * room would let the caller listen in.
 */
class SharedCallService : InCallService() {
    private enum class Stage { RINGING, DIALING, TAKING, TAKEN }

    private class Shared(val id: String, val call: Call, var stage: Stage) {
        var sound: CallSound? = null
    }

    private var shared: Shared? = null
    private val main = Handler(Looper.getMainLooper())

    private val callback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            shared?.takeIf { it.call == call }?.let { changed(it, state) }
        }
    }

    private val buttons = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val now = shared?.takeIf { it.id == intent.data?.schemeSpecificPart } ?: return
            if (intent.action == HERE) here(now) else now.call.disconnect()
        }
    }

    override fun onCreate() {
        super.onCreate()
        Bridge.calls = this
        registerReceiver(buttons, IntentFilter().apply {
            addAction(HERE)
            addAction(HANG_UP)
            addDataScheme("call")
        }, Context.RECEIVER_NOT_EXPORTED)
    }

    override fun onDestroy() {
        shared?.let { forget(it, "ended") }
        if (Bridge.calls == this) Bridge.calls = null
        unregisterReceiver(buttons)
        super.onDestroy()
    }

    override fun onCallAdded(call: Call) {
        val details = call.details
        val forOther = details.intentExtras?.getString(Dial.EXTRA)
        when {
            forOther != null -> placed(call, forOther)
            details.callDirection == Call.Details.DIRECTION_INCOMING && call.details.state == Call.STATE_RINGING -> ring(call)
        }
    }

    override fun onCallRemoved(call: Call) {
        shared?.takeIf { it.call == call }?.let { forget(it, "ended") }
    }

    // ------------------------------------------------------------------ Incoming

    private fun ring(call: Call) {
        val no = Share.incoming(facts(call))
        if (no != null || !Bridge.isOn(this)) {
            Log.i(TAG, "This call only rings here: $no")
            return
        }
        call.registerCallback(callback)
        shared = Shared(UUID.randomUUID().toString(), call, Stage.RINGING)
        ringAgain()
    }

    fun ringAgain() {
        val now = shared?.takeIf { it.stage == Stage.RINGING } ?: return
        val details = now.call.details
        Bridge.tell(Bridge.RING) {
            putString(Bridge.ID, now.id)
            putString(Bridge.NUMBER, details.handle?.schemeSpecificPart)
            putString(Bridge.NAME, details.contactDisplayName ?: details.callerDisplayName)
            // "Quiet unknown callers" (D107) counts on both phones.
            putBoolean(Bridge.QUIET, details.extras?.getBoolean(Call.EXTRA_SILENT_RINGING_REQUESTED) == true)
        }
    }

    private fun facts(call: Call): Share.Facts {
        val details = call.details
        val number = details.handle?.schemeSpecificPart
        val odd = Call.Details.PROPERTY_CONFERENCE or Call.Details.PROPERTY_SELF_MANAGED or
            Call.Details.PROPERTY_IS_EXTERNAL_CALL
        return Share.Facts(
            number = number,
            emergency = runCatching {
                details.hasProperty(Call.Details.PROPERTY_EMERGENCY_CALLBACK_MODE) ||
                    details.hasProperty(Call.Details.PROPERTY_NETWORK_IDENTIFIED_EMERGENCY_CALL) ||
                    (!number.isNullOrBlank() &&
                        getSystemService(TelephonyManager::class.java)!!.isEmergencyNumber(number))
            }.getOrNull(),
            afterEmergency = runCatching {
                BlockedNumberContract.SystemContract.getBlockSuppressionStatus(this).isSuppressed
            }.getOrNull(),
            ordinary = details.callProperties and odd == 0 && VideoProfile.isAudioOnly(details.videoState),
            otherCalls = calls.count { it != call },
        )
    }

    /** You answered on the other phone. */
    fun take(id: String, pipes: Bridge.Pipes) {
        val now = shared?.takeIf { it.id == id && it.stage == Stage.RINGING && it.call.details.state == Call.STATE_RINGING }
        if (now == null) {
            pipes.close()
            Bridge.over(id, "answered")
            return
        }
        now.sound = CallSound(this, pipes)
        now.stage = Stage.TAKING
        process(now)
    }

    // ------------------------------------------------------------------ Outgoing

    private fun placed(call: Call, id: String) {
        val asked = Bridge.dialing?.takeIf { it.id == id }
        if (asked == null || !Bridge.isOn(this)) {
            // You hung up on the other phone already, or it took too long.
            call.disconnect()
            return
        }
        Bridge.dialing = null
        call.registerCallback(callback)
        val now = Shared(id, call, Stage.DIALING)
        shared = now
        // Until they pick up, this is an ordinary call: keep this room out of it.
        setMuted(true)
        now.sound = CallSound(this, asked.sound).also { it.start() }
        Bridge.tell(Bridge.STATE) { putString(Bridge.ID, id); putString(Bridge.NOW, "dialing") }
        notice(now)
        changed(now, call.details.state)
    }

    // ------------------------------------------------------------------ During

    private fun process(now: Shared) {
        try {
            now.call.enterBackgroundAudioProcessing(Call.AUDIO_PROCESSING_USE_CASE_CALL_SCREENING)
        } catch (e: Exception) {
            Log.w(TAG, "Android won't hand over this call", e)
            failed(now)
            return
        }
        main.postDelayed({ if (shared == now && now.stage == Stage.TAKING) failed(now) }, PATIENCE_MS)
    }

    private fun changed(now: Shared, state: Int) {
        when (state) {
            Call.STATE_AUDIO_PROCESSING -> if (now.stage != Stage.TAKEN) {
                now.stage = Stage.TAKEN
                setMuted(false)       // only this phone's microphone was muted, and Android turned that off now
                now.sound?.start()
                Bridge.tell(Bridge.STATE) { putString(Bridge.ID, now.id); putString(Bridge.NOW, "active") }
                notice(now)
            }
            Call.STATE_ACTIVE -> when (now.stage) {
                Stage.RINGING -> forget(now, "answered")
                Stage.DIALING -> { now.stage = Stage.TAKING; process(now) }
                Stage.TAKING -> Unit  // on its way
                Stage.TAKEN -> forget(now, "here")
            }
            // A second call pushed this one aside on this phone, so it isn't the other phone's any more.
            Call.STATE_HOLDING -> forget(now, "here")
            Call.STATE_DISCONNECTED -> forget(now, "ended")
        }
    }

    /** "Take it here" on the notification. */
    private fun here(now: Shared) {
        if (now.stage == Stage.TAKEN) {
            // The only way out that Android allows: any other change ends the call.
            runCatching { now.call.exitBackgroundAudioProcessing(false) }
                .onFailure { Log.w(TAG, "Couldn't take the call back", it) }
        }
        setMuted(false)
        forget(now, "here")
    }

    private fun failed(now: Shared) {
        val answered = now.call.details.state != Call.STATE_RINGING
        forget(now, "failed")
        // Still ringing: leave it, you can answer here. Answered or dialed for nobody: end it.
        if (answered) now.call.disconnect()
    }

    fun end(id: String): Boolean {
        val now = shared?.takeIf { it.id == id } ?: return false
        // Declining on the other phone only stops the ringing there.
        if (now.stage != Stage.RINGING) now.call.disconnect()
        return true
    }

    fun tone(id: String, key: Char) {
        val now = shared?.takeIf { it.id == id && it.stage == Stage.TAKEN && Share.isTone(key) } ?: return
        now.call.playDtmfTone(key)
        main.postDelayed({ runCatching { now.call.stopDtmfTone() } }, TONE_MS)
    }

    fun lostRemote() {
        val now = shared ?: return
        // Still ringing: this phone goes on as if nothing happened, and tells SAM Messages if it returns.
        if (now.stage != Stage.RINGING) now.call.disconnect()
    }

    /** The switch went off. */
    fun letGo() {
        val now = shared ?: return
        if (now.stage == Stage.RINGING) forget(now, "ended") else now.call.disconnect()
    }

    private fun forget(now: Shared, why: String) {
        if (shared != now) return
        shared = null
        now.call.unregisterCallback(callback)
        now.sound?.stop()
        getSystemService(NotificationManager::class.java)!!.cancel(NOTICE)
        Bridge.over(now.id, why)
    }

    // ------------------------------------------------------------------ Notification

    private fun notice(now: Shared) {
        val manager = getSystemService(NotificationManager::class.java)!!
        // Silent, but not "low": those hide at the bottom of the shade, and "Take it here" has to be easy to find.
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.both_title), NotificationManager.IMPORTANCE_DEFAULT)
                .apply { setSound(null, null) })
        fun button(action: String, text: Int) = Notification.Action.Builder(null, getString(text),
            PendingIntent.getBroadcast(this, 0,
                Intent(action, android.net.Uri.fromParts("call", now.id, null)).setPackage(packageName),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)).build()
        manager.notify(NOTICE, Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_both_phones)
            .setContentTitle(getString(R.string.both_now_title))
            .setContentText(getString(R.string.both_now_text))
            .setCategory(Notification.CATEGORY_CALL)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .addAction(button(HERE, R.string.both_here))
            .addAction(button(HANG_UP, R.string.both_hang_up))
            .build())
    }

    companion object {
        private const val TAG = "SamaCalls"
        private const val CHANNEL = "both_phones"
        private const val NOTICE = 1
        private const val PATIENCE_MS = 8_000L
        private const val TONE_MS = 160L
        private const val HERE = "org.superawesomemagical.calls.action.TAKE_HERE"
        private const val HANG_UP = "org.superawesomemagical.calls.action.HANG_UP"
    }
}
