// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.ai

import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/** Talks to the server. Call it off the main thread. */
object Client {
    private const val CONNECT_MS = 15_000
    private const val LIST_MS = 20_000
    /** A home server may first have to load a big model. */
    private const val ANSWER_MS = 5 * 60_000
    private const val MAX_LIST = 8 * 1024 * 1024
    private const val MAX_ERROR = 64 * 1024
    private const val MAX_ANSWER = 32 * 1024 * 1024

    sealed class Listed {
        /** [base] is where the API really was, under the address someone typed. */
        data class Found(val base: String, val models: List<Model>) : Listed()
        object KeyRefused : Listed()
        object NoConnection : Listed()
        object NotAnAi : Listed()
    }

    /** Asks a server which models it has, looking in the usual places. */
    fun models(kind: Kind, address: String, key: String): Listed {
        val places = if (kind == Kind.OPENAI) Address.candidates(address) else listOf(address)
        var refused = false
        for (base in places) {
            try {
                val connection = open(Wire.modelsUrl(kind, base), kind, key, LIST_MS)
                try {
                    val code = connection.responseCode
                    if (code == 401 || code == 403) refused = true
                    if (code != 200) continue
                    val models = Wire.models(connection.inputStream.use { it.readNBytes(MAX_LIST) }.decodeToString())
                    if (!models.isNullOrEmpty()) return Listed.Found(base, models)
                } finally {
                    connection.disconnect()
                }
            } catch (_: IOException) {
                return Listed.NoConnection
            }
        }
        return if (refused) Listed.KeyRefused else Listed.NotAnAi
    }

    fun openAnswer(provider: Provider): HttpURLConnection =
        open(Wire.askUrl(provider.kind, provider.base), provider.kind, provider.key, ANSWER_MS).apply {
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "text/event-stream")
        }

    /** Reads an answer piece by piece until [use] returns false or it ends. [whole] gets all of it. */
    fun read(connection: HttpURLConnection, kind: Kind, whole: Whole?, use: (Piece) -> Boolean) {
        val lines = Capped(connection.inputStream, MAX_ANSWER).bufferedReader()
        if (connection.contentType.orEmpty().startsWith("application/json")) {
            val data = lines.readText()
            whole?.take(data)
            Wire.event(kind, data).all(use)
            return
        }
        val events = Events()
        while (true) {
            val line = lines.readLine()
            val data = if (line == null) events.end() else events.line(line)
            if (data != null) whole?.take(data)
            if (data != null && !Wire.event(kind, data).all(use)) return
            if (line == null || data == "[DONE]") return
        }
    }

    fun errorText(connection: HttpURLConnection): String? = try {
        connection.errorStream?.use { Wire.errorText(it.readNBytes(MAX_ERROR).decodeToString()) }
    } catch (_: IOException) {
        null
    }

    private fun open(url: String, kind: Kind, key: String, readMs: Int): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_MS
            readTimeout = readMs
            useCaches = false
            // A redirect could take the key and the question to another server.
            instanceFollowRedirects = false
            // Android's own name for itself gives away the phone's model.
            setRequestProperty("User-Agent", "SAM-AI/1")
            for ((name, value) in Wire.headers(kind, key)) setRequestProperty(name, value)
        }

    /** Stops a server that never stops. */
    private class Capped(private val from: InputStream, private var left: Int) : InputStream() {
        override fun read(): Int {
            if (left <= 0) throw IOException("Answer too long")
            return from.read().also { if (it >= 0) left-- }
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (len == 0) return 0
            if (left <= 0) throw IOException("Answer too long")
            return from.read(b, off, minOf(len, left)).also { if (it > 0) left -= it }
        }

        override fun close() = from.close()
    }
}
