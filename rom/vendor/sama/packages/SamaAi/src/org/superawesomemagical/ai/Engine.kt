// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.ai

import android.content.Context
import java.io.IOException
import java.net.HttpURLConnection
import java.util.concurrent.Executors

/** Asks the AI, for apps and for our own assistant alike. Everything goes through the log. */
object Engine {
    /** Called on a background thread. After [done] or [failed], nothing more comes. */
    interface Sink {
        fun thinking() {}
        fun text(piece: String)
        fun done(how: Int)
        /**
         * Called instead of [done] by default. [message] is the whole answer as the server wants it back
         * in [Turn.steps], and [calls] is what the AI wants done. Both only come if it was given tools.
         */
        fun ended(how: Int, message: String?, calls: List<Call>) = done(how)
        fun failed(kind: Int, message: String)
    }

    class Running internal constructor() {
        @Volatile internal var stopped = false
        private var connection: HttpURLConnection? = null

        fun stop() {
            stopped = true
            // Closing a connection counts as using the network, so never on the main thread.
            synchronized(this) { connection }?.let { pool.execute { it.disconnect() } }
        }

        internal fun use(c: HttpURLConnection) {
            synchronized(this) { connection = c }
            if (stopped) throw IOException("Stopped")
        }
    }

    private const val MAX_PER_APP = 2
    private val pool = Executors.newCachedThreadPool()
    private val running = HashMap<Int, Int>()

    /**
     * [uid] and [app] are who asks. [tools] is for our own assistant only: other apps never get any.
     * With [only], nothing is sent if another AI was picked meanwhile.
     */
    fun ask(context: Context, uid: Int, app: String, instructions: String?, turns: List<Turn>, sink: Sink,
        tools: List<Tool> = emptyList(), only: Provider? = null): Running {
        val ctx = context.applicationContext
        val job = Running()
        val free = synchronized(running) {
            val now = running[uid] ?: 0
            (now < MAX_PER_APP).also { if (it) running[uid] = now + 1 }
        }
        pool.execute {
            try {
                if (!free) sink.failed(IAiListener.ERROR_BUSY, ctx.getString(R.string.error_busy))
                else run(ctx, app, instructions, turns, sink, job, tools, only)
            } finally {
                if (free) synchronized(running) {
                    val left = (running[uid] ?: 1) - 1
                    if (left > 0) running[uid] = left else running.remove(uid)
                }
            }
        }
        return job
    }

    private fun run(ctx: Context, app: String, instructions: String?, turns: List<Turn>, sink: Sink, job: Running,
        tools: List<Tool>, only: Provider?) {
        fun fail(kind: Int, text: Int, vararg args: Any) {
            if (!job.stopped) sink.failed(kind, ctx.getString(text, *args))
        }
        val provider = Store.active(ctx) ?: return fail(IAiListener.ERROR_OFF, R.string.error_off)
        if (only != null && only != provider) return fail(IAiListener.ERROR_OFF, R.string.error_changed)
        if (!Wire.isValid(instructions, turns)) {
            return fail(IAiListener.ERROR_BAD_REQUEST, R.string.error_bad_request)
        }
        if (job.stopped) return
        val server = Address.shown(provider.base)
        val body = Wire.body(provider.kind, provider.model, instructions, turns, tools)
        val entry = try {
            SentLog.start(ctx, app, server, provider.model.id, body)
        } catch (_: Exception) {
            return fail(IAiListener.ERROR_BAD_REQUEST, R.string.error_no_log)
        }

        val whole = if (tools.isEmpty()) null else Whole(provider.kind)
        var letters = 0
        var how: Int? = null
        var failed: Piece.Failed? = null
        var outcome = SentLog.Outcome.FAILED
        var connection: HttpURLConnection? = null
        try {
            connection = Client.openAnswer(provider)
            job.use(connection)
            val bytes = body.toByteArray()
            connection.setFixedLengthStreamingMode(bytes.size)
            connection.outputStream.use {
                if (job.stopped) return
                it.write(bytes)
            }
            val code = connection.responseCode
            if (code != 200) {
                val said = Client.errorText(connection) ?: ctx.getString(R.string.error_code, code)
                return when (code) {
                    401, 403 -> fail(IAiListener.ERROR_KEY, R.string.error_key, server, said)
                    429, 503, 529 -> fail(IAiListener.ERROR_TRY_LATER, R.string.error_later, server, said)
                    // Not every AI can be given things to do, and servers say so in their own words.
                    else -> fail(IAiListener.ERROR_SERVER,
                        if (tools.isNotEmpty() && !turns.last().fromAi && said.contains("tool", true)) R.string.error_no_tools
                        else R.string.error_server, server, said)
                }
            }
            Client.read(connection, provider.kind, whole) { piece ->
                when (piece) {
                    is Piece.Text -> { letters += piece.text.length; if (!job.stopped) sink.text(piece.text) }
                    is Piece.Thinking -> if (!job.stopped) sink.thinking()
                    is Piece.Done -> if (how == null || piece.how != Wire.DONE) how = piece.how
                    is Piece.Failed -> failed = piece
                }
                !job.stopped && failed == null
            }
            val error = failed
            // An answer that broke off may have asked for only half of something.
            val calls = if (how == Wire.DONE) whole?.calls().orEmpty() else emptyList()
            val goesOn = turns.last().fromAi // Then it may have nothing left to say.
            when {
                job.stopped -> {}
                error != null -> fail(
                    if (error.later) IAiListener.ERROR_TRY_LATER else IAiListener.ERROR_SERVER,
                    if (error.later) R.string.error_later else R.string.error_server,
                    server, error.message.ifEmpty { ctx.getString(R.string.error_unknown) })
                how == null -> fail(IAiListener.ERROR_NO_CONNECTION, R.string.error_broke_off, server)
                letters == 0 && how == Wire.DONE && calls.isEmpty() && !goesOn -> fail(IAiListener.ERROR_SERVER, R.string.error_empty, server)
                else -> {
                    outcome = SentLog.Outcome.ANSWERED
                    sink.ended(how!!, whole?.message(how == Wire.DONE), calls)
                }
            }
        } catch (_: Exception) {
            fail(IAiListener.ERROR_NO_CONNECTION,
                if (letters > 0) R.string.error_broke_off else R.string.error_no_connection, server)
        } finally {
            connection?.disconnect()
            SentLog.finish(ctx, entry, if (job.stopped) SentLog.Outcome.STOPPED else outcome, letters)
        }
    }
}
