// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// Signs in to a free Wi-Fi spot (D79): loads its sign-in page off-screen on that Wi-Fi, ticks the
// "I accept the terms" box and presses Accept, Connect or the like, a few pages at most, until
// Android sees the network work. It never types anything: a page that needs details stops it.
// From SamaNetwork's PortalSignInService; keep the page script in step.
package org.superawesomemagical.flip.wifi

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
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

class SignInService : Service() {
    private val connectivity by lazy { getSystemService(ConnectivityManager::class.java) }
    private val main = Handler(Looper.getMainLooper())
    private var network: Network? = null
    private var spotId = ""
    private var spotName = ""
    private var web: WebView? = null
    private var clicks = 0
    private var done = false
    private val step = Runnable { step() }
    private val giveUp = Runnable { finish("Couldn't find the button on its page") }

    private val watch = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(n: Network, caps: NetworkCapabilities) {
            if (n == network && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) &&
                !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)) finish(null)
        }
        override fun onLost(n: Network) { if (n == network) finish("Went out of range") }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Always answer startForegroundService, even when there's nothing to do.
        val name = intent?.getStringExtra(EXTRA_SPOT_NAME).orEmpty()
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, "Signing in", NotificationManager.IMPORTANCE_LOW))
        startForeground(1, Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_wifi)
            .setContentTitle("Signing in to $name Wi-Fi").build())
        if (network != null) return START_NOT_STICKY  // one at a time
        @Suppress("DEPRECATION")
        val n = intent?.getParcelableExtra<Network>(EXTRA_NETWORK) ?: run { stopSelf(); return START_NOT_STICKY }
        network = n
        spotId = intent.getStringExtra(EXTRA_SPOT_ID).orEmpty()
        spotName = name
        connectivity.bindProcessToNetwork(n)
        connectivity.registerNetworkCallback(
            NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(), watch, main)
        main.postDelayed({ finish("Its page took too long") }, TIMEOUT_MILLIS)
        Thread {
            val url = try { portalUrl(n) } catch (e: Exception) { Log.w(TAG, "probe failed: $e"); probeUrl() }
            main.post { open(url) }
        }.start()
        return START_NOT_STICKY
    }

    /** Where the network sends Android's check, or null if it's already online. */
    private fun portalUrl(n: Network): String? {
        val probe = probeUrl()
        val c = n.openConnection(URL(probe)) as HttpURLConnection
        try {
            c.instanceFollowRedirects = false
            c.useCaches = false
            c.connectTimeout = 10_000
            c.readTimeout = 10_000
            return when (val code = c.responseCode) {
                204 -> null
                in 300..399 -> c.getHeaderField("Location")?.let { URL(URL(probe), it).toString() } ?: probe
                else -> probe.also { Log.i(TAG, "check answered $code") }
            }
        } finally { c.disconnect() }
    }

    private fun probeUrl() = Settings.Global.getString(contentResolver, "captive_portal_http_url") ?: DEFAULT_PROBE

    private fun open(url: String?) {
        if (done) return
        if (url == null) { recheck(); return }
        CookieManager.getInstance().setAcceptCookie(true)
        web = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String) {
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
        (web ?: return).evaluateJavascript(STEP_JS) { raw ->
            val result = raw?.trim('"').orEmpty()
            Log.i(TAG, "page step: $result")
            when {
                done -> {}
                result == "NEEDS_INPUT" -> finish("Its page asks for details, so it needs you")
                result.startsWith("CLICKED") -> if (++clicks > MAX_CLICKS) giveUp.run() else {
                    main.postDelayed({ recheck() }, RECHECK_MILLIS)
                    main.postDelayed(step, NEXT_STEP_MILLIS)  // in case the button only ran a script
                }
                else -> {
                    recheck()
                    main.removeCallbacks(giveUp)
                    main.postDelayed(giveUp, GIVE_UP_MILLIS)
                }
            }
        }
    }

    /** Asks Android to check the network again, so a successful sign-in shows up quickly. */
    private fun recheck() { network?.let { connectivity.reportNetworkConnectivity(it, true) } }

    /** [problem] is null when it worked. */
    private fun finish(problem: String?) {
        if (done) return
        done = true
        Log.i(TAG, "$spotName: ${problem ?: "signed in"}")
        main.removeCallbacksAndMessages(null)
        sendBroadcast(Intent(this, ResultReceiver::class.java).putExtra(EXTRA_SPOT_ID, spotId)
            .putExtra(EXTRA_SPOT_NAME, spotName).putExtra(EXTRA_PROBLEM, problem))
        try { connectivity.unregisterNetworkCallback(watch) } catch (e: IllegalArgumentException) { }
        web?.destroy()
        connectivity.bindProcessToNetwork(null)
        stopSelf()
    }

    // The browser engine keeps its memory until its process ends, and this phone has 1 GB.
    override fun onDestroy() { super.onDestroy(); android.os.Process.killProcess(android.os.Process.myPid()) }

    companion object {
        private const val TAG = "SamWifi"
        private const val CHANNEL = "signin"
        const val EXTRA_NETWORK = "network"
        const val EXTRA_SPOT_ID = "spot_id"
        const val EXTRA_SPOT_NAME = "spot_name"
        const val EXTRA_PROBLEM = "problem"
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
            context.startForegroundService(Intent(context, SignInService::class.java)
                .putExtra(EXTRA_NETWORK, network).putExtra(EXTRA_SPOT_ID, spot.id).putExtra(EXTRA_SPOT_NAME, spot.name))
        }

        /**
         * One look at the page. Returns NEEDS_INPUT (a required field to fill), CLICKED:<text> or
         * NOTHING. Ticks only boxes about terms or policies, never offers or newsletters.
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
