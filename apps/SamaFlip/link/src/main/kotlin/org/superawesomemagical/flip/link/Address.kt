// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// Turns what someone typed ("ha.example.com", "192.168.1.20", "https://…/lovelace") into a server's
// address. Without https:// or http://, it's https, except for addresses at home. Plain http is only
// for home addresses: anywhere else it would send the sign-in where others can read it.
package org.superawesomemagical.flip.link

import java.net.URI

object Address {
    class Bad(message: String) : Exception(message)

    /** [homePort] is the server's usual port, used for a home address typed without one. */
    fun clean(typed: String, homePort: Int): String {
        val s = typed.filterNot { it.isWhitespace() }.trimEnd('/')
        if (s.isEmpty()) throw Bad("Type the server's address first.")
        val hasScheme = "://" in s
        val uri = try { URI(if (hasScheme) s else "x://$s") } catch (e: Exception) { throw Bad("That doesn't look like an address.") }
        val host = uri.host?.lowercase() ?: throw Bad("That doesn't look like an address.")
        if (uri.userInfo != null) throw Bad("Leave the name and password out of the address.")
        val home = isHome(host)
        val scheme = if (hasScheme) uri.scheme.lowercase() else if (home) "http" else "https"
        if (scheme != "http" && scheme != "https") throw Bad("The address should start with https://")
        if (scheme == "http" && !home) throw Bad("Use https:// for a server outside your home. Plain http can be read by others.")
        val port = when {
            uri.port > 0 -> ":${uri.port}"
            !hasScheme && home -> ":$homePort"
            else -> ""
        }
        return "$scheme://$host$port"
    }

    /** At home: a private or Tailscale address, or a name only a home network knows. */
    fun isHome(host: String): Boolean {
        val h = host.trim('[', ']')
        val parts = h.split('.').map { it.toIntOrNull() }
        if (parts.size == 4 && parts.all { it != null && it in 0..255 }) {
            val (a, b) = parts.map { it!! }
            return a == 10 || a == 127 || (a == 192 && b == 168) || (a == 172 && b in 16..31) ||
                (a == 169 && b == 254) || (a == 100 && b in 64..127)
        }
        if (':' in h) return h == "::1" || h.startsWith("fe80") || h.startsWith("fc") || h.startsWith("fd")
        return '.' !in h || listOf(".local", ".lan", ".home", ".internal", ".home.arpa").any { h.endsWith(it) }
    }
}
