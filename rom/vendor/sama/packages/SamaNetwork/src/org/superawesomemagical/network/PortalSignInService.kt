// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import java.net.HttpURLConnection
import java.net.URL

/**
 * Signs in to a free Wi-Fi spot's sign-in page by itself (D79): it loads the page off-screen on
 * that Wi-Fi network, ticks the "I accept the terms" box and presses the button that says Accept,
 * Agree, Connect or the like, a few pages at most, until Android sees the network work.
 *
 * It never types anything: a page that needs details (an email, a room number, a code) stops it,
 * and the person signs in with Android's own sign-in page as before. Social sign-ins, sign-ups and
 * paid plans are never pressed. Runs in its own process (":portal") so binding the process to the
 * Wi-Fi network can't touch the VPN; SAM Network is exempt from the VPN for this (VpnExemptions).
 * The result goes back to the main process in a broadcast ([SpotResultReceiver]).
 */
class PortalSignInService : Service() {
    private val connectivity by lazy { getSystemService(ConnectivityManager::class.java)!! }
    private val main = Handler(Looper.getMainLooper())
    private var network: Network? = null
    private var spotId = ""
    private var spotName = ""
    private var web: WebView? = null
    private var clicks = 0
    private var done = false
    private val step = Runnable { step() }
    private val giveUp = Runnable { finish(SpotResultReceiver.FAILED, getString(R.string.spot_failed_unknown)) }

    private val watch = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(n: Network, caps: NetworkCapabilities) {
            if (n == network && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) &&
                !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)) {
                main.post { finish(SpotResultReceiver.OK, null) }
            }
        }

        override fun onLost(n: Network) {
            if (n == network) main.post { finish(SpotResultReceiver.FAILED, getString(R.string.spot_failed_left)) }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (network != null) return START_NOT_STICKY // one sign-in at a time
        val n = intent?.getParcelableExtra(EXTRA_NETWORK, Network::class.java)
        if (intent == null || n == null) { stopSelf(); return START_NOT_STICKY }
        network = n
        spotId = intent.getStringExtra(EXTRA_SPOT_ID) ?: ""
        spotName = intent.getStringExtra(EXTRA_SPOT_NAME) ?: ""
        Log.i(TAG, "signing in to $spotName")
        connectivity.bindProcessToNetwork(n)
        connectivity.registerNetworkCallback(
            NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(), watch, main)
        main.postDelayed({ finish(SpotResultReceiver.FAILED, getString(R.string.spot_failed_timeout)) }, TIMEOUT_MILLIS)
        Thread {
            val url = try { portalUrl(n) } catch (e: Exception) { Log.w(TAG, "probe failed: $e"); probeUrl() }
            main.post { open(url) }
        }.start()
        return START_NOT_STICKY
    }

    /** Where the sign-in page is: the address the network redirects Android's check to. */
    private fun portalUrl(n: Network): String? {
        val probe = probeUrl()
        val c = n.openConnection(URL(probe)) as HttpURLConnection
        try {
            c.instanceFollowRedirects = false
            c.useCaches = false
            c.connectTimeout = 10_000
            c.readTimeout = 10_000
            val code = c.responseCode
            Log.i(TAG, "check answered $code")
            return when (code) {
                204 -> null // already online
                in 300..399 -> c.getHeaderField("Location")?.let { URL(URL(probe), it).toString() } ?: probe
                else -> probe // the page itself came back instead of 204
            }
        } finally {
            c.disconnect()
        }
    }

    private fun probeUrl() =
        Settings.Global.getString(contentResolver, "captive_portal_http_url") ?: DEFAULT_PROBE

    private fun open(url: String?) {
        if (done) return
        if (url == null) { recheck(); return }
        CookieManager.getInstance().setAcceptCookie(true)
        web = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String) {
                    // A new page: look at it once its scripts have had a moment to draw the form.
                    main.removeCallbacks(step)
                    main.removeCallbacks(giveUp)
                    main.postDelayed(step, PAGE_SETTLE_MILLIS)
                }
            }
            // Never on screen, so give it a phone-sized page; at 0 x 0 every button looks hidden.
            measure(View.MeasureSpec.makeMeasureSpec(PAGE_WIDTH, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(PAGE_HEIGHT, View.MeasureSpec.EXACTLY))
            layout(0, 0, PAGE_WIDTH, PAGE_HEIGHT)
            loadUrl(url)
        }
    }

    private fun step() {
        if (done) return
        val view = web ?: return
        view.evaluateJavascript(STEP_JS) { raw ->
            val result = raw?.trim('"') ?: ""
            Log.i(TAG, "page step: $result")
            when {
                result == "NEEDS_INPUT" -> finish(SpotResultReceiver.FAILED, getString(R.string.spot_failed_details))
                result.startsWith("CLICKED") -> {
                    if (++clicks > MAX_CLICKS) {
                        finish(SpotResultReceiver.FAILED, getString(R.string.spot_failed_unknown))
                    } else {
                        main.postDelayed({ recheck() }, RECHECK_MILLIS)
                        // No new page (the button only ran a script): look at this one again.
                        main.postDelayed(step, NEXT_STEP_MILLIS)
                    }
                }
                else -> {
                    // Nothing to press: maybe the last press already did it, or a new page is coming.
                    recheck()
                    main.removeCallbacks(giveUp)
                    main.postDelayed(giveUp, GIVE_UP_MILLIS)
                }
            }
        }
    }

    /** Asks Android to check the network again, so a successful sign-in shows up quickly. */
    private fun recheck() {
        network?.let { connectivity.reportNetworkConnectivity(it, true) }
    }

    private fun finish(result: String, reason: String?) {
        if (done) return
        done = true
        Log.i(TAG, "$spotName: $result ${reason ?: ""}")
        main.removeCallbacksAndMessages(null)
        sendBroadcast(Intent(this, SpotResultReceiver::class.java)
            .putExtra(SpotResultReceiver.EXTRA_RESULT, result)
            .putExtra(SpotResultReceiver.EXTRA_REASON, reason)
            .putExtra(EXTRA_SPOT_ID, spotId)
            .putExtra(EXTRA_SPOT_NAME, spotName))
        try { connectivity.unregisterNetworkCallback(watch) } catch (e: IllegalArgumentException) { }
        web?.destroy()
        web = null
        connectivity.bindProcessToNetwork(null)
        stopSelf()
    }

    companion object {
        private const val TAG = "SamaSpotSignIn"
        const val EXTRA_NETWORK = "network"
        const val EXTRA_SPOT_ID = "spot_id"
        const val EXTRA_SPOT_NAME = "spot_name"
        private const val DEFAULT_PROBE = "http://connectivitycheck.603norton.org/generate_204"
        private const val TIMEOUT_MILLIS = 90_000L
        private const val PAGE_SETTLE_MILLIS = 1_500L
        private const val RECHECK_MILLIS = 3_000L
        private const val NEXT_STEP_MILLIS = 7_000L
        private const val GIVE_UP_MILLIS = 10_000L
        private const val MAX_CLICKS = 5
        private const val PAGE_WIDTH = 1080
        private const val PAGE_HEIGHT = 2400

        fun start(context: Context, network: Network, spot: Spot) {
            context.startService(Intent(context, PortalSignInService::class.java)
                .putExtra(EXTRA_NETWORK, network)
                .putExtra(EXTRA_SPOT_ID, spot.id)
                .putExtra(EXTRA_SPOT_NAME, spot.name))
        }

        /**
         * One look at the sign-in page. Returns NEEDS_INPUT (a required field to fill), CLICKED:<text>
         * or NOTHING. Ticks only boxes about terms or policies (never offers, newsletters or
         * partners), and presses only short buttons about accepting or connecting.
         */
        private val STEP_JS = """
            (function () {
              function shown(e) { var r = e.getBoundingClientRect(); var s = getComputedStyle(e);
                return (r.width > 0 || r.height > 0) && s.visibility !== 'hidden' && s.display !== 'none'; }
              function label(e) { return ((e.innerText || e.value || e.getAttribute('aria-label') || e.title || '') + '')
                .replace(/\s+/g, ' ').trim(); }
              var avoid = /(facebook|google|apple|twitter|instagram|linkedin|sign ?up|register|create|account|pay|purchase|buy|premium|upgrade|plan|\$|£|€|email me|offer|subscribe|newsletter|decline|cancel|no thanks)/i;
              var press = /(accept|agree|connect|continue|get online|go online|start (browsing|surfing)|get connected|free (wi-?fi|access|internet)|^ok$|^go$|^submit$|^log ?in$|^sign ?in$|^enter$)/i;
              var all = function (sel) { return Array.prototype.slice.call(document.querySelectorAll(sel)); };
              var fields = all('input, textarea, select').filter(function (i) {
                var t = (i.type || '').toLowerCase();
                var typed = i.tagName !== 'INPUT' || ['text','email','tel','number','password','date'].indexOf(t) >= 0;
                return typed && shown(i) && !i.value && (i.required || i.getAttribute('aria-required') === 'true');
              });
              if (fields.length) return 'NEEDS_INPUT';
              var boxes = all('input[type=checkbox]').filter(function (c) {
                if (c.checked || c.disabled) return false;
                var text = (c.labels && c.labels.length ? label(c.labels[0]) : '') + ' ' + label(c.parentElement || c);
                return /(terms|agree|accept|condition|policy|acceptable use|eula)/i.test(text) &&
                       !/(offer|email|news|marketing|promot|subscribe|partner|third)/i.test(text);
              });
              boxes.forEach(function (c) { c.click(); if (!c.checked) { c.checked = true;
                c.dispatchEvent(new Event('change', { bubbles: true })); } });
              var button = all('button, input[type=submit], input[type=button], input[type=image], a, [role=button]')
                .filter(function (b) { return shown(b) && !b.disabled; })
                .find(function (b) { var t = label(b); return t && t.length <= 40 && press.test(t) && !avoid.test(t); });
              if (button) { button.click(); return 'CLICKED:' + label(button); }
              if (boxes.length && boxes[0].form) { var f = boxes[0].form;
                if (f.requestSubmit) f.requestSubmit(); else f.submit(); return 'CLICKED:form'; }
              return 'NOTHING';
            })()
        """.trimIndent()
    }
}
