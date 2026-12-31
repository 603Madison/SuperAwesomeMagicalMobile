// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// Small web requests with what Android already has, so a 1 GB phone loads no extra library. Always
// called off the main thread. Redirects aren't followed: they could carry a sign-in to another server.
package org.superawesomemagical.flip.link

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/** The server answered, but not with yes. [message] is fit to show. */
class HttpError(val code: Int, message: String, val body: JSONObject? = null) : IOException(message)

class Reply(val code: Int, val bytes: ByteArray) {
    val text get() = String(bytes, Charsets.UTF_8)
    fun json(): JSONObject = try { JSONObject(text) } catch (e: Exception) { throw notJson() }
    fun array(): JSONArray = try { JSONArray(text) } catch (e: Exception) { throw notJson() }
    private fun notJson() = IOException("The server answered with something else. Is the address right?")
}

object Http {
    private const val CONNECT_MS = 10_000
    private const val READ_MS = 30_000
    private const val MAX_BYTES = 32 * 1024 * 1024

    fun get(url: String, headers: Map<String, String> = emptyMap()) = send("GET", url, headers)

    fun post(url: String, json: JSONObject, headers: Map<String, String> = emptyMap()) =
        send("POST", url, headers, json.toString().toByteArray(), "application/json")

    fun form(url: String, fields: Map<String, String>) =
        send("POST", url, emptyMap(), query(fields).toByteArray(), "application/x-www-form-urlencoded")

    fun query(fields: Map<String, String>) = fields.entries.joinToString("&") { (k, v) ->
        URLEncoder.encode(k, "UTF-8") + "=" + URLEncoder.encode(v, "UTF-8")
    }

    fun send(method: String, url: String, headers: Map<String, String>, body: ByteArray? = null, type: String? = null): Reply {
        val c = open(method, url, headers)
        try {
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", type)
                c.setFixedLengthStreamingMode(body.size)
                c.outputStream.use { it.write(body) }
            }
            return finish(c)
        } finally { c.disconnectIfBroken() }
    }

    /** A connection ready to use, for anything bigger than [send] is meant for (uploads). End with [finish]. */
    fun open(method: String, url: String, headers: Map<String, String>): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = CONNECT_MS
            readTimeout = READ_MS
            instanceFollowRedirects = false
            useCaches = false
            setRequestProperty("User-Agent", "SamaFlip")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }

    fun finish(c: HttpURLConnection): Reply {
        val code = c.responseCode
        val bytes = (if (code >= 400) c.errorStream else c.inputStream)?.use { read(it) } ?: ByteArray(0)
        if (code in 200..299) return Reply(code, bytes)
        if (code in 300..399) {
            val to = c.getHeaderField("Location").orEmpty()
            val other = to.takeIf { it.startsWith("http") }?.let { it.split('/').take(3).joinToString("/") }
            throw HttpError(code, if (other != null) "That address sends you on to $other. Try that one."
                else "The server wants something else first. Is the address right?")
        }
        val json = try { JSONObject(String(bytes, Charsets.UTF_8)) } catch (e: Exception) { null }
        // Each server has its own name for "what went wrong, in words".
        val said = listOf("error_description", "message", "error").firstNotNullOfOrNull { key -> (json?.opt(key) as? String)?.takeIf { it.isNotBlank() } }
        throw HttpError(code, said?.take(200) ?: when (code) {
            401, 403 -> "The server didn't accept the sign-in."
            404 -> "The server doesn't have that."
            429 -> "Too many tries. Wait a minute."
            in 500..599 -> "The server has a problem right now ($code)."
            else -> "The server said no ($code)."
        }, json)
    }

    private fun read(s: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        while (true) {
            val n = s.read(buf)
            if (n < 0) return out.toByteArray()
            out.write(buf, 0, n)
            if (out.size() > MAX_BYTES) throw IOException("The server's answer is too big for this phone.")
        }
    }

    private fun HttpURLConnection.disconnectIfBroken() {
        // Read to the end, a connection goes back for the next request. After an error it may be half read.
        try { if (responseCode !in 200..299) disconnect() } catch (e: IOException) { disconnect() }
    }

    /** What went wrong, in plain words. */
    fun words(e: Throwable): String = when (e) {
        is HttpError, is Address.Bad -> e.message!!
        is UnknownHostException -> "Can't find that server. Check the address and the internet connection."
        is SocketTimeoutException -> "The server took too long to answer."
        is ConnectException, is NoRouteToHostException -> "Can't reach the server. Is it on, and is this phone online?"
        is SSLException -> "This phone doesn't trust the server's certificate."
        is IOException -> e.message ?: "The connection broke."
        else -> "Something went wrong (${e.javaClass.simpleName})."
    }
}
