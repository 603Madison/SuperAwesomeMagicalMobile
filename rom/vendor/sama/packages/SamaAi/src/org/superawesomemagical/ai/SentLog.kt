// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.ai

import android.content.Context
import android.util.AtomicFile
import java.io.File
import org.json.JSONObject

/**
 * Exactly what was sent to the AI, by which app, and where to. It's written before anything is
 * sent, and stays on the phone. The key isn't in it. Each question is two small files: the facts
 * (.json) and the text that was sent (.txt).
 */
object SentLog {
    enum class Outcome { WAITING, ANSWERED, STOPPED, FAILED }

    data class Entry(val id: Long, val app: String, val server: String, val model: String,
        val outcome: Outcome, val replyLetters: Int) {
        /** When it was sent. The id is the time, nudged when two come at once. */
        val time get() = id
    }

    const val KEEP_DAYS = 7
    private const val KEEP_MS = KEEP_DAYS * 24 * 60 * 60 * 1000L
    private const val MAX_ENTRIES = 500
    private const val MAX_BYTES = 20L * 1024 * 1024

    private fun dir(ctx: Context) = File(ctx.filesDir, "sent").apply { mkdirs() }
    private fun facts(ctx: Context, id: Long) = File(dir(ctx), "$id.json")
    private fun text(ctx: Context, id: Long) = File(dir(ctx), "$id.txt")

    /** Throws if it can't be written, and then nothing may be sent. */
    @Synchronized
    fun start(ctx: Context, app: String, server: String, model: String, body: String): Long {
        trim(ctx)
        val id = maxOf(System.currentTimeMillis(), (ids(ctx).firstOrNull() ?: 0) + 1)
        write(text(ctx, id), body)
        write(facts(ctx, id), JSONObject().put("app", app).put("server", server).put("model", model)
            .put("outcome", Outcome.WAITING.name).put("reply", 0).toString())
        return id
    }

    @Synchronized
    fun finish(ctx: Context, id: Long, outcome: Outcome, replyLetters: Int) {
        val file = facts(ctx, id)
        if (!file.exists()) return // The log was cleared meanwhile.
        try {
            write(file, JSONObject(file.readText()).put("outcome", outcome.name).put("reply", replyLetters).toString())
        } catch (_: Exception) {
            // It stays as "waiting": what was sent is still there.
        }
    }

    /** Newest first. */
    @Synchronized
    fun entries(ctx: Context): List<Entry> {
        trim(ctx)
        return ids(ctx).mapNotNull { id ->
            try {
                val o = JSONObject(facts(ctx, id).readText())
                Entry(id, o.getString("app"), o.getString("server"), o.getString("model"),
                    Outcome.entries.firstOrNull { it.name == o.getString("outcome") } ?: Outcome.WAITING,
                    o.optInt("reply"))
            } catch (_: Exception) {
                null
            }
        }
    }

    fun sent(ctx: Context, id: Long): String? =
        try { text(ctx, id).readText() } catch (_: Exception) { null }

    @Synchronized
    fun clear(ctx: Context) {
        dir(ctx).listFiles()?.forEach { it.delete() }
    }

    private fun ids(ctx: Context): List<Long> = dir(ctx).list().orEmpty()
        .filter { it.endsWith(".json") }
        .mapNotNull { it.removeSuffix(".json").toLongOrNull() }
        .sortedDescending()

    private fun trim(ctx: Context) {
        val oldest = System.currentTimeMillis() - KEEP_MS
        var bytes = 0L
        ids(ctx).forEachIndexed { i, id ->
            bytes += text(ctx, id).length()
            if (id < oldest || i >= MAX_ENTRIES || bytes > MAX_BYTES) {
                facts(ctx, id).delete()
                text(ctx, id).delete()
            }
        }
    }

    private fun write(file: File, content: String) {
        val atomic = AtomicFile(file)
        val out = atomic.startWrite()
        try {
            out.write(content.toByteArray())
            atomic.finishWrite(out)
        } catch (e: Exception) {
            atomic.failWrite(out)
            throw e
        }
    }
}
