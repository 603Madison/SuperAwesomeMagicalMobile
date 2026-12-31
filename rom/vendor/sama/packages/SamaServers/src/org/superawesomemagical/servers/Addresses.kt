// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.servers

import java.net.URI

/** Turns what someone typed into an address Android accepts, or null if it can't be one. */
object Addresses {
    private val NAME = Regex("[A-Za-z0-9]([A-Za-z0-9-]*[A-Za-z0-9])?(\\.[A-Za-z0-9]([A-Za-z0-9-]*[A-Za-z0-9])?)*")

    /** The word that turns network time off. Not a server name (frameworks/base patch, D88). */
    const val TIME_OFF = "off"

    /** A time server: just a name or an IPv4 address. */
    fun timeServer(typed: String): String? =
        typed.trim().removePrefix("ntp://").trimEnd('/')
            .takeIf { NAME.matches(it) && it.length <= 253 && !it.equals(TIME_OFF, ignoreCase = true) }

    /**
     * A network check server. Android asks the same server twice, over http and https, so any
     * http:// or https:// in front is dropped, and a port can't work. Returns name and path.
     */
    fun checkServer(typed: String): String? {
        val bare = typed.trim().removePrefix("https://").removePrefix("http://")
        val name = bare.substringBefore('/')
        val path = bare.substringAfter('/', "").ifEmpty { "generate_204" }
        if (!NAME.matches(name) || name.length > 253) return null
        return clean("https://$name/$path")?.removePrefix("https://")
    }

    /** A location server. Always https, because what's sent says where the phone is. */
    fun locationServer(typed: String): String? {
        val text = typed.trim()
        if (text.startsWith("http://")) return null
        val full = if (text.startsWith("https://")) text else "https://$text"
        val address = clean(full) ?: return null
        val path = URI(address).path
        return if (path.isNullOrEmpty() || path == "/") address.trimEnd('/') + "/v1/geolocate" else address
    }

    /**
     * Where the list of phone updates is. "{device}" stands for the phone's model name, and is
     * added when only a folder is given. Always https.
     */
    fun updateServer(typed: String): String? {
        val text = typed.trim()
        if (text.startsWith("http://")) return null
        val full = if (text.startsWith("https://")) text else "https://$text"
        if (clean(full.replace(DEVICE, "device")) == null) return null
        return if (full.endsWith(".json")) full else full.trimEnd('/') + "/$DEVICE.json"
    }

    const val DEVICE = "{device}"

    private fun clean(address: String): String? = try {
        val uri = URI(address)
        address.takeIf { !uri.host.isNullOrEmpty() && uri.userInfo == null && uri.fragment == null }
    } catch (_: Exception) {
        null
    }
}
