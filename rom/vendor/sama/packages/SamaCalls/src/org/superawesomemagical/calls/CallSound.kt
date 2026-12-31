// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.calls

import android.content.Context
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.os.ParcelFileDescriptor
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.util.Log
import java.io.FileInputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Carries the sound of one call between the phone network and SAM Messages, through two pipes. It is
 * passed on as it comes: nothing is stored.
 */
class CallSound(context: Context, private val pipes: Bridge.Pipes) {
    private val audio = context.getSystemService(AudioManager::class.java)!!
    @Volatile private var running = false
    private var threads = emptyList<Thread>()

    fun start() {
        if (running || threads.isNotEmpty()) return
        running = true
        val test = Bridge.isTest()
        threads = listOf(
            Thread(if (test) ::testHear else ::hear, "call-hear"),
            Thread(if (test) ::testSpeak else ::speak, "call-speak"),
        ).onEach { it.start() }
    }

    fun stop() {
        running = false
        val old = threads
        // Not before the threads are done: a closed file's number can be given to another file.
        Thread {
            old.forEach { it.join(2_000) }
            pipes.close()
        }.start()
    }

    /** What the caller says, to the other phone. */
    private fun hear() {
        val frame = ByteArray(Share.FRAME)
        repeatWhileRunning("hear", ::openRecord, AudioRecord::release) { record ->
            val got = record.read(frame, 0, frame.size)
            if (got > 0) send(frame, got)
            got >= 0
        }
    }

    /** What you say on the other phone, to the caller. */
    private fun speak() {
        val frame = ByteArray(Share.FRAME)
        FileInputStream(pipes.speak.fileDescriptor).let { from ->
            repeatWhileRunning("speak", ::openTrack, AudioTrack::release) { track ->
                fetch(from, frame)
                track.write(frame, 0, frame.size) >= 0
            }
        }
    }

    /**
     * Android can take the sound away for a moment, for example between ringing and talking. Then
     * this opens it again.
     */
    private fun <T : Any> repeatWhileRunning(name: String, open: () -> T, close: (T) -> Unit, step: (T) -> Boolean) {
        var problem: String? = null
        while (running) {
            val device = try {
                open()
            } catch (e: Exception) {
                if (problem != e.toString()) Log.w(TAG, "No call sound yet ($name)", e)
                problem = e.toString()
                pause(200)
                continue
            }
            problem = null
            try {
                while (running && step(device)) Unit
            } catch (e: Exception) {
                Log.w(TAG, "The call sound stopped ($name)", e)
            } finally {
                runCatching { close(device) }
            }
            if (running) pause(20)
        }
    }

    private fun openRecord(): AudioRecord = audio.getCallDownlinkExtractionAudioRecord(
        format(AudioFormat.CHANNEL_IN_MONO)).also { it.startRecording() }

    private fun openTrack(): AudioTrack = audio.getCallUplinkInjectionAudioTrack(
        format(AudioFormat.CHANNEL_OUT_MONO)).also {
        // We fill whatever room there is, and all of it is delay. Android gives at least what it needs.
        val before = it.bufferSizeInFrames
        val now = it.setBufferSizeInFrames(Share.RATE / 1000 * TRACK_MS)
        Log.i(TAG, "sound into the call: ${now * 1000 / Share.RATE} ms waiting, was ${before * 1000 / Share.RATE} ms")
        it.play()
    }

    private fun format(channel: Int) = AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
        .setSampleRate(Share.RATE).setChannelMask(channel).build()

    /** Never waits: if SAM Messages isn't reading, this bit of sound is dropped. */
    private fun send(frame: ByteArray, size: Int) {
        try {
            Os.write(pipes.hear.fileDescriptor, frame, 0, size)
        } catch (e: ErrnoException) {
            if (e.errno != OsConstants.EAGAIN) pause(10)
        }
    }

    /** The next 10 ms, or silence if nothing arrives in time. */
    private fun fetch(from: FileInputStream, frame: ByteArray): Boolean {
        val skip = Share.skip(from.available())
        if (skip > 0) from.skip(skip.toLong())
        var waited = 0
        while (from.available() < frame.size) {
            if (!running || waited++ >= 10) {
                frame.fill(0)
                return false
            }
            pause(2)
        }
        var at = 0
        while (at < frame.size) {
            val got = from.read(frame, at, frame.size - at)
            if (got <= 0) break
            at += got
        }
        return at == frame.size
    }

    private fun pause(ms: Long) = try { Thread.sleep(ms) } catch (_: InterruptedException) { }

    // ------------------------------------------------------------------ Emulator only (Bridge.isTest)

    private fun testHear() {
        val frame = ByteArray(Share.FRAME)
        var sample = 0
        while (running) {
            for (i in 0 until frame.size / 2) {
                val value = (sin(2 * PI * 440 * sample++ / Share.RATE) * 8000).toInt()
                frame[2 * i] = value.toByte()
                frame[2 * i + 1] = (value shr 8).toByte()
            }
            send(frame, frame.size)
            pause(10)
        }
    }

    private fun testSpeak() {
        val frame = ByteArray(Share.FRAME)
        val from = FileInputStream(pipes.speak.fileDescriptor)
        var frames = 0
        var loudest = 0
        var round = 0
        while (running) {
            if (fetch(from, frame)) frames++
            for (i in 0 until frame.size / 2) {
                loudest = maxOf(loudest, abs((frame[2 * i + 1].toInt() shl 8) or (frame[2 * i].toInt() and 255)))
            }
            if (++round % 100 == 0) {
                Log.i(TAG, "test: $frames frames from the other phone, loudest $loudest")
                loudest = 0
            }
        }
    }

    init {
        // So that a reader who stopped can never hold up a call.
        Os.fcntlInt(pipes.hear.fileDescriptor, OsConstants.F_SETFL, OsConstants.O_WRONLY or OsConstants.O_NONBLOCK)
    }

    private companion object {
        const val TAG = "SamaCalls"
        const val TRACK_MS = 40
    }
}
