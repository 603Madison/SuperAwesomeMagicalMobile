// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// Signing in without typing on a keypad: while the sign-in screen is open, the phone serves one small
// page on its own Wi-Fi address. You open it on another phone or computer on the same Wi-Fi.
//
// The address ends in four random digits, shown only on this phone. Without them there's nothing to
// see, and after ten wrong guesses it stops. It's plain http, so nothing here should be more than
// what the other device's owner would type on their own Wi-Fi; the page says so.
package org.superawesomemagical.flip.link

import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.security.SecureRandom
import kotlin.concurrent.thread

/** What a page answers: a page to show, or somewhere else to go. */
class Answer private constructor(val html: String?, val goTo: String?) {
    companion object {
        fun page(html: String) = Answer(html, null)
        fun goTo(url: String) = Answer(null, url)
    }
}

class PairServer(
    private val host: String,
    /** Too many wrong guesses: it has stopped. Called from its own thread. */
    private val onGuessing: () -> Unit = {},
    /** Answers the page at this path ("" is the first one), from its own thread. */
    private val answer: (path: String, fields: Map<String, String>) -> Answer,
) : Closeable {
    private val socket = open(host)
    private val code = "%04d".format(SecureRandom().nextInt(10_000))
    private var wrong = 0

    val origin = "http://$host:${socket.localPort}"
    val address = "$origin/$code"

    fun start() = thread(name = "pair", isDaemon = true) {
        while (!socket.isClosed) {
            val s = try { socket.accept() } catch (e: IOException) { break }
            try { s.use { serve(it) } } catch (e: Exception) { /* they went away */ }
        }
    }

    override fun close() = socket.close()

    private fun serve(s: Socket) {
        s.soTimeout = 5_000
        val input = s.getInputStream()
        val head = readHead(input) ?: return
        val lines = head.split("\r\n")
        val (method, target) = lines.first().split(' ').takeIf { it.size == 3 } ?: return
        var fields = parse(target.substringAfter('?', ""))
        if (method == "POST") {
            val length = lines.firstOrNull { it.startsWith("content-length:", ignoreCase = true) }
                ?.substringAfter(':')?.trim()?.toIntOrNull() ?: 0
            if (length > MAX) return
            fields = fields + parse(String(readExactly(input, length), Charsets.UTF_8))
        }
        val path = target.substringBefore('?').trim('/').split('/')
        if (path.first() != code) {
            // Browsers ask for an icon by themselves; that's not a guess, and neither is leaving the digits off.
            if (path.first().isNotEmpty() && path.first() != "favicon.ico" && ++wrong >= GUESSES) { close(); onGuessing() }
            write(s, 404, page("Almost", "<p>Add the four numbers from the flip phone's screen to the end of the address.</p>"))
            return
        }
        val a = answer(path.drop(1).joinToString("/"), fields)
        if (a.goTo != null) write(s, 303, "", "Location: ${a.goTo.filter { it > ' ' }}\r\n") else write(s, 200, a.html!!)
    }

    private fun write(s: Socket, status: Int, html: String, extra: String = "") {
        val body = html.toByteArray()
        val head = "HTTP/1.1 $status ${if (status == 200) "OK" else if (status == 303) "See Other" else "Not Found"}\r\n" +
            "Content-Type: text/html; charset=utf-8\r\nContent-Length: ${body.size}\r\nConnection: close\r\n" +
            "Cache-Control: no-store\r\nReferrer-Policy: no-referrer\r\nX-Frame-Options: DENY\r\n" +
            "Content-Security-Policy: default-src 'none'; style-src 'unsafe-inline'\r\n$extra\r\n"
        s.getOutputStream().apply { write(head.toByteArray()); write(body); flush() }
    }

    companion object {
        private const val MAX = 16 * 1024
        private const val GUESSES = 10

        private fun open(host: String): ServerSocket {
            val at = InetAddress.getByName(host)
            // A fixed port is easier to type; the next ones are in case something else has it.
            for (port in 8090..8099) try { return ServerSocket(port, 8, at) } catch (e: IOException) { }
            return ServerSocket(0, 8, at)
        }

        private fun readHead(input: InputStream): String? {
            val out = StringBuilder()
            while (out.length < MAX) {
                val b = input.read()
                if (b < 0) return null
                out.append(b.toChar())
                if (out.endsWith("\r\n\r\n")) return out.toString()
            }
            return null
        }

        private fun readExactly(input: InputStream, n: Int): ByteArray {
            val out = ByteArray(n)
            var at = 0
            while (at < n) { val r = input.read(out, at, n - at); if (r < 0) throw IOException("cut off"); at += r }
            return out
        }

        fun parse(query: String): Map<String, String> = query.split('&').filter { it.isNotEmpty() }.associate {
            URLDecoder.decode(it.substringBefore('='), "UTF-8") to URLDecoder.decode(it.substringAfter('=', ""), "UTF-8")
        }

        fun escape(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

        /** Our page around [body] (which is HTML already). */
        fun page(title: String, body: String) = """<!doctype html><html lang="en"><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1"><title>${escape(title)}</title><style>
body{font:18px/1.5 Lexend,system-ui,sans-serif;max-width:32rem;margin:0 auto;padding:1.5rem;background:#14121b;color:#ece9f5}
h1{font-size:1.5rem;color:#b9a8ff}label{display:block;margin:1rem 0 .3rem}
input{font:inherit;width:100%;box-sizing:border-box;padding:.8rem;border-radius:14px;border:2px solid #a9a4ba;background:#221f2e;color:inherit}
button{font:inherit;font-weight:600;margin-top:1.2rem;padding:.8rem 1.5rem;border:0;border-radius:14px;background:#6e55e0;color:#fff}
input:focus,button:focus{outline:3px solid #8ec5ff;outline-offset:2px}.bad{background:#4a1f2b;padding:.8rem;border-radius:14px}
.small{font-size:.85rem;color:#a9a4ba}a{color:#8ec5ff}</style><h1>${escape(title)}</h1>$body</html>"""
    }
}
