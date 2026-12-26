// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import android.net.Network
import java.io.IOException
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.Base64
import java.util.concurrent.Executors
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.X509TrustManager

/**
 * The home check (D92): a server on the network has to prove it holds the key the person pinned.
 * A look-alike network can copy a name, a password and a router's address, but not that key.
 *
 * It pins the certificate's public key, so a renewed certificate with the same key still passes,
 * and self-signed certificates (usual on a homelab) are fine. The server has to have a local
 * address: one on the internet would answer from any network.
 */
object HomeCheck {
    sealed class Result {
        /** @property pin the key's fingerprint; [owner] and [address] are for showing to people */
        data class Answered(val pin: String, val owner: String, val address: String) : Result()
        /** Nothing answered (yet). */
        object NoAnswer : Result()
        /** The address is on the internet, not on this network. */
        object NotLocal : Result()
    }

    private const val TIMEOUT_MILLIS = 4000
    private val executor = Executors.newCachedThreadPool { Thread(it, "SamaHomeCheck") }

    /** Asks the server on [network] (outside any VPN) who it is. [done] runs on a worker thread. */
    fun ask(network: Network, host: String, port: Int, done: (Result) -> Unit) = executor.execute {
        done(try {
            connect(network, host, port)
        } catch (e: IOException) {
            Result.NoAnswer
        } catch (e: RuntimeException) {
            Result.NoAnswer
        })
    }

    private fun connect(network: Network, host: String, port: Int): Result {
        // Names like nas.lan are only known to the network's own DNS, not to a Private DNS provider.
        val all = network.privateDnsBypassingCopy.getAllByName(host)
        val local = all.firstOrNull { isLocal(it) }
            ?: return if (all.isEmpty()) Result.NoAnswer else Result.NotLocal
        var leaf: X509Certificate? = null
        val keep = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<X509Certificate>, type: String) =
                throw CertificateException()
            // Any certificate may answer; the caller compares its key with the pinned one. The
            // handshake below only finishes if the server holds that certificate's private key.
            override fun checkServerTrusted(chain: Array<X509Certificate>, type: String) {
                leaf = chain.firstOrNull() ?: throw CertificateException()
            }
            override fun getAcceptedIssuers() = emptyArray<X509Certificate>()
        }
        // A new context each time: no resumed session, so the server proves itself every time.
        val tls = SSLContext.getInstance("TLS").apply { init(null, arrayOf(keep), null) }
        network.socketFactory.createSocket().use { plain ->
            plain.soTimeout = TIMEOUT_MILLIS
            plain.connect(InetSocketAddress(local, port), TIMEOUT_MILLIS)
            (tls.socketFactory.createSocket(plain, host, port, true) as SSLSocket).use { it.startHandshake() }
        }
        val cert = leaf ?: return Result.NoAnswer
        return Result.Answered(pinOf(cert), ownerOf(cert), local.hostAddress ?: host)
    }

    private fun pinOf(cert: X509Certificate): String = Base64.getEncoder()
        .encodeToString(MessageDigest.getInstance("SHA-256").digest(cert.publicKey.encoded))

    private fun ownerOf(cert: X509Certificate): String =
        Regex("CN=([^,]+)").find(cert.subjectX500Principal.name)?.groupValues?.get(1)
            ?: cert.subjectX500Principal.name

    /** Home and office addresses: 10.x, 172.16-31.x, 192.168.x, link-local, and IPv6's fc00::/7. */
    fun isLocal(a: InetAddress): Boolean = !a.isLoopbackAddress &&
        (a.isSiteLocalAddress || a.isLinkLocalAddress ||
            (a is Inet6Address && (a.address[0].toInt() and 0xFE) == 0xFC))
}
