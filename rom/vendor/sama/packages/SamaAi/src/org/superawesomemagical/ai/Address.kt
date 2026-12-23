// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.ai

import java.net.URI

/** Rules for the address of someone's own AI server. */
object Address {
    /** What people paste often includes the last step. It's added again when it's needed. */
    private val ENDINGS = listOf("/chat/completions", "/models")

    /**
     * Turns what someone typed into an address without a slash at the end, or null if it can't be
     * used. Plain http:// only works at home, because the key and every question would be readable.
     */
    fun clean(typed: String): String? {
        val text = typed.trim()
        val lower = text.lowercase()
        val full = when {
            lower.startsWith("https://") || lower.startsWith("http://") -> text
            "://" in text -> return null
            else -> (if (isHome(hostOf("http://$text") ?: return null)) "http://" else "https://") + text
        }
        val uri = parse(full) ?: return null
        if (uri.scheme.equals("http", ignoreCase = true) && !isHome(uri.host)) return null
        var address = full.trimEnd('/')
        ENDINGS.firstOrNull { address.endsWith(it) }?.let { address = address.removeSuffix(it).trimEnd('/') }
        return address
    }

    /** True when [typed] would be fine if it were https. */
    fun needsHttps(typed: String): Boolean =
        typed.trim().startsWith("http://", ignoreCase = true) && clean(typed) == null &&
            parse(typed.trim()) != null

    /**
     * Where the API might be under an address, most likely first: as typed, Ollama and most others,
     * OpenWebUI, LibreChat.
     */
    fun candidates(address: String): List<String> =
        if (address.endsWith("/v1")) listOf(address)
        else listOf(address, "$address/v1", "$address/api", "$address/api/agents/v1")

    /** Just the server's name (and port), for showing. */
    fun shown(address: String): String = address.substringAfter("://").substringBefore('/')

    /** Names and numbers that only exist on a home network or a private VPN. */
    fun isHome(host: String): Boolean {
        val name = host.lowercase().removeSurrounding("[", "]").trimEnd('.')
        if (':' in name) return name == "::1" || HOME_V6.containsMatchIn(name)
        if (LOOKS_V4.matches(name)) {
            val n = name.split('.').map { it.toIntOrNull()?.takeIf { p -> p in 0..255 } ?: return false }
            return n[0] == 10 || n[0] == 127 || (n[0] == 192 && n[1] == 168) ||
                (n[0] == 172 && n[1] in 16..31) || (n[0] == 169 && n[1] == 254) ||
                (n[0] == 100 && n[1] in 64..127) // Tailscale, Headscale
        }
        // "2130706433" and "0x7f.1" are numbers in disguise, not names.
        if (name.isEmpty() || name.all { it.isDigit() || it == '.' } || name.startsWith("0x")) return false
        return '.' !in name || HOME_ENDINGS.any { name.endsWith(it) }
    }

    private val LOOKS_V4 = Regex("\\d+\\.\\d+\\.\\d+\\.\\d+")
    private val HOME_V6 = Regex("^(f[cd][0-9a-f]{2}|fe[89ab][0-9a-f]):")
    private val HOME_ENDINGS = listOf(".local", ".lan", ".home.arpa", ".internal", ".localhost")

    private fun hostOf(address: String) = parse(address)?.host

    private fun parse(address: String): URI? = try {
        URI(address).takeIf {
            !it.host.isNullOrEmpty() && it.userInfo == null && it.query == null && it.fragment == null
        }
    } catch (_: Exception) {
        null
    }
}
