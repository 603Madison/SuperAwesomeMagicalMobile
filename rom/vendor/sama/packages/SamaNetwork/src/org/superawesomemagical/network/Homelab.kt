// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import java.net.URI
import java.util.Base64
import org.json.JSONException
import org.json.JSONObject
import org.superawesomemagical.servers.Addresses

/** The parts a homelab profile can have. [key] is its name in the file. */
enum class HomelabPart(val key: String) {
    VPN("vpn"),
    WIFI("wifi"),
    HOME_CHECK("home_check"),
    PRIVATE_DNS("private_dns"),
    NETWORK_CHECK("network_check"),
    TIME("time"),
    LOCATION("location"),
    UPDATES("updates"),
    // No setting on the phone takes these yet, so they're shown for doing by hand.
    CALENDAR("calendar"),
    PUSH("push"),
    TAILSCALE("tailscale"),
    AI("ai"),
    BACKUP("backup"),
    MATRIX("matrix");

    companion object {
        val BY_HAND = listOf(CALENDAR, PUSH, TAILSCALE, AI, BACKUP, MATRIX)
    }
}

/**
 * One file or QR code that sets a phone up for someone's own servers (D93). The format is in
 * docs/homelab.md. Anyone can make a QR code, so nothing here is trusted: every value is checked,
 * and nothing changes until the person has seen the list and agreed. Free of Android, for tests.
 *
 * @property problems parts that were there but can't be used
 * @property unknown names this version doesn't know, so nothing is ignored in silence
 */
data class HomelabProfile(
    val name: String,
    val vpn: Vpn?,
    val wifi: HomeWifi?,
    val privateDns: String?,
    val networkCheck: String?,
    val time: String?,
    val location: String?,
    val updates: String?,
    val byHand: Map<HomelabPart, String>,
    val problems: List<HomelabPart>,
    val unknown: List<String>,
) {
    data class Vpn(val name: String, val config: String, val forWifi: Boolean, val forMobile: Boolean) {
        // Never print the private key.
        override fun toString() = "Vpn($name)"
    }

    data class HomeWifi(val ssid: String, val password: String?, val home: HomeServer?, val dns: String?) {
        override fun toString() = "HomeWifi($ssid)"
    }

    class NewerVersion : Exception()
    class NotAProfile : Exception()

    companion object {
        const val VERSION = 1
        private const val MARK = "sama_homelab"
        private const val MAX_TEXT = 64 * 1024
        private val VPN_NAME = Regex("[a-zA-Z0-9_=+.-]{1,15}")
        private val TOP = HomelabPart.entries.map { it.key }.toSet() - HomelabPart.HOME_CHECK.key + MARK + "name"

        /** Whether [text] says it's a homelab profile (it may still be broken). */
        fun looksLikeOne(text: String) = text.length <= MAX_TEXT && text.trimStart().startsWith("{") &&
            "\"$MARK\"" in text

        /** @param wireguard whether a WireGuard config can be used */
        @Throws(NewerVersion::class, NotAProfile::class)
        fun parse(text: String, wireguard: (String) -> Boolean): HomelabProfile {
            if (!looksLikeOne(text)) throw NotAProfile()
            val o = try {
                JSONObject(text)
            } catch (e: JSONException) {
                throw NotAProfile()
            } catch (e: StackOverflowError) { // thousands of nested brackets
                throw NotAProfile()
            }
            val version = o.opt(MARK) as? Int ?: throw NotAProfile()
            if (version > VERSION) throw NewerVersion()
            if (version < 1) throw NotAProfile()

            val problems = mutableListOf<HomelabPart>()
            val unknown = names(o).filter { it !in TOP }.toMutableList()

            /** The part's value if it's there and [check] likes it; otherwise a problem is noted. */
            fun <T> read(from: JSONObject, part: HomelabPart, check: (Any) -> T?): T? {
                val value = from.opt(part.key) ?: return null
                return check(value).also { if (it == null) problems += part }
            }
            fun inside(part: HomelabPart, from: JSONObject, vararg known: String) {
                unknown += names(from).filter { it !in known }.map { "${part.key}.$it" }
            }

            val vpn = read(o, HomelabPart.VPN) { v ->
                (v as? JSONObject)?.let {
                    inside(HomelabPart.VPN, it, "name", "wireguard", "use_for")
                    val name = it.opt("name") as? String ?: "home"
                    val config = it.opt("wireguard") as? String
                    val uses = it.optJSONArray("use_for")
                    val use = (0 until (uses?.length() ?: 0)).map { i -> uses!!.opt(i) }
                    if (config != null && VPN_NAME.matches(name) && wireguard(config) &&
                        use.all { u -> u == "wifi" || u == "mobile" }) {
                        Vpn(name, config, "wifi" in use, "mobile" in use)
                    } else null
                }
            }
            val wifi = read(o, HomelabPart.WIFI) { v ->
                (v as? JSONObject)?.let {
                    inside(HomelabPart.WIFI, it, "ssid", "password", "home_check", "private_dns")
                    val ssid = (it.opt("ssid") as? String)
                        ?.takeIf { s -> s.toByteArray().size in 1..32 && clean(s, 32) == s }
                    val password = it.opt("password")
                    val passwordOk = password == null || (password is String &&
                        password.length in 8..63 && password.all { c -> c in ' '..'~' })
                    if (ssid != null && passwordOk) {
                        val home = read(it, HomelabPart.HOME_CHECK) { h -> (h as? JSONObject)?.let(::homeServer) }
                        val dns = read(it, HomelabPart.PRIVATE_DNS) { d ->
                            if (d == NetworkTrust.DNS_OFF) NetworkTrust.DNS_OFF else dnsName(d)
                        }
                        // A home check that can't be used must not turn into trust without one.
                        if (it.has("home_check") && home == null) null
                        else HomeWifi(ssid, password as String?, home, dns)
                    } else null
                }
            }
            return HomelabProfile(
                name = clean(o.opt("name") as? String ?: "", 40),
                vpn = vpn,
                wifi = wifi,
                privateDns = read(o, HomelabPart.PRIVATE_DNS, ::dnsName),
                networkCheck = read(o, HomelabPart.NETWORK_CHECK) { (it as? String)?.let(Addresses::checkServer) },
                time = read(o, HomelabPart.TIME) { (it as? String)?.let(Addresses::timeServer) },
                location = read(o, HomelabPart.LOCATION) { (it as? String)?.let(Addresses::locationServer) },
                updates = read(o, HomelabPart.UPDATES) { (it as? String)?.let(Addresses::updateServer) },
                byHand = HomelabPart.BY_HAND.mapNotNull { part ->
                    read(o, part, ::webAddress)?.let { part to it }
                }.toMap(),
                problems = problems.distinct(),
                unknown = unknown.map { clean(it, 40) },
            )
        }

        private fun names(o: JSONObject): List<String> = o.keys().asSequence().map { it.toString() }.toList()

        private fun homeServer(o: JSONObject): HomeServer? {
            val (host, port) = (o.opt("server") as? String)?.let(HomeServer::parse) ?: return null
            val pin = o.opt("pin") as? String ?: return null
            val hash = try {
                Base64.getDecoder().decode(pin)
            } catch (e: IllegalArgumentException) {
                return null
            }
            // Written back out, so it's exactly what HomeCheck compares with.
            return if (hash.size == 32) HomeServer(host, port, Base64.getEncoder().encodeToString(hash)) else null
        }

        /** Private DNS needs a name: Android doesn't take an IP address there. */
        private fun dnsName(value: Any): String? = (value as? String)?.let(Addresses::timeServer)
            ?.takeIf { '.' in it && it.substringAfterLast('.').any(Char::isLetter) }

        /** An address to show and copy. No "name:password@" in it, which could also hide the real host. */
        private fun webAddress(value: Any): String? {
            val text = value as? String ?: return null
            if (text.length > 300 || text.any { it !in '!'..'~' }) return null
            return try {
                val uri = URI(text)
                text.takeIf { uri.scheme in setOf("https", "http") && !uri.host.isNullOrEmpty() && uri.userInfo == null }
            } catch (e: Exception) {
                null
            }
        }

        /**
         * Text from the profile that's shown on screen, without line breaks or characters that
         * reorder text, so it can't pretend to be part of the page.
         */
        fun clean(text: String, max: Int): String = text.filterNot {
            it.isISOControl() || it.category in setOf(CharCategory.FORMAT, CharCategory.LINE_SEPARATOR,
                CharCategory.PARAGRAPH_SEPARATOR, CharCategory.PRIVATE_USE, CharCategory.UNASSIGNED)
        }.trim().take(max)
    }
}
