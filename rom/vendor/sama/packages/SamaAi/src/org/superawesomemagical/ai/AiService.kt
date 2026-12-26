// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.ai

import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Binder
import android.os.IBinder
import android.os.RemoteException
import android.os.SystemClock
import android.util.ArrayMap

/** The way in for other apps. See IAiService.aidl. */
class AiService : Service() {
    private inner class Question(val uid: Int, val listener: IAiListener) : IBinder.DeathRecipient {
        var id = 0
        var running: Engine.Running? = null
        var over = false

        override fun binderDied() = stop()

        fun stop() {
            finish()
            synchronized(this) { running }?.stop()
        }

        /** Nothing more is sent to the app after this. */
        fun finish() {
            synchronized(this) { if (over) return else over = true }
            synchronized(questions) { questions.remove(id) }
            try {
                listener.asBinder().unlinkToDeath(this, 0)
            } catch (_: NoSuchElementException) {
                // It was never linked, because the app was already gone.
            }
        }
    }

    private val questions = ArrayMap<Int, Question>()
    private var lastId = 0

    override fun onBind(intent: Intent?): IBinder = binder

    /** Nobody is connected any more, so nobody is waiting for an answer. */
    override fun onDestroy() {
        synchronized(questions) { questions.values.toList() }.forEach { it.stop() }
        super.onDestroy()
    }

    private val binder = object : IAiService.Stub() {
        override fun isReady(): Boolean {
            check()
            return Store.active(this@AiService) != null
        }

        override fun ask(request: AiRequest?, listener: IAiListener?): Int {
            check()
            requireNotNull(request) { "request" }
            requireNotNull(listener) { "listener" }
            val uid = Binder.getCallingUid()
            val app = packageManager.getPackagesForUid(uid)?.firstOrNull() ?: throw SecurityException("Unknown app")
            val turns = request.messages.orEmpty().filterNotNull().map { Turn(it.fromAi, it.text.orEmpty()) }
            val question = Question(uid, listener)
            val id = synchronized(questions) { (++lastId).also { question.id = it; questions[it] = question } }
            try {
                listener.asBinder().linkToDeath(question, 0)
            } catch (_: RemoteException) {
                question.finish()
                return id
            }
            val job = Engine.ask(this@AiService, uid, app, request.instructions, turns, Answer(id, question))
            val late = synchronized(question) { question.running = job; question.over }
            if (late) job.stop()
            return id
        }

        override fun cancel(id: Int) {
            check()
            val uid = Binder.getCallingUid()
            synchronized(questions) { questions[id]?.takeIf { it.uid == uid } }?.stop()
        }

        /** The manifest checks when an app connects. This catches a permission taken away since. */
        private fun check() {
            if (checkCallingPermission(PERMISSION) != PackageManager.PERMISSION_GRANTED) {
                throw SecurityException("Needs $PERMISSION")
            }
        }
    }

    /** Passes the answer on, in pieces that aren't too small. */
    private inner class Answer(private val id: Int, private val question: Question) : Engine.Sink {
        private val waiting = StringBuilder()
        private var lastSent = 0L

        override fun text(piece: String) {
            waiting.append(piece)
            if (SystemClock.elapsedRealtime() - lastSent >= GAP_MS) flush()
        }

        override fun done(how: Int) {
            flush()
            send { onDone(id, how) }
            question.finish()
        }

        override fun failed(kind: Int, message: String) {
            flush()
            send { onError(id, kind, message) }
            question.finish()
        }

        private fun flush() {
            // One call to another app can only carry so much.
            for (part in waiting.chunked(MAX_PIECE)) send { onText(id, part) }
            waiting.setLength(0)
            lastSent = SystemClock.elapsedRealtime()
        }

        private fun send(call: IAiListener.() -> Unit) {
            if (synchronized(question) { question.over }) return
            try {
                question.listener.call()
            } catch (_: RemoteException) {
                question.stop()
            }
        }
    }

    companion object {
        const val PERMISSION = "org.superawesomemagical.permission.USE_AI"
        private const val GAP_MS = 60L
        private const val MAX_PIECE = 20_000
    }
}
