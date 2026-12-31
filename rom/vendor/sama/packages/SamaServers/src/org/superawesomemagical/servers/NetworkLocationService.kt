// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.servers

import android.app.Service
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.location.Location
import android.location.LocationManager
import android.location.provider.LocationProviderBase
import android.location.provider.ProviderProperties
import android.location.provider.ProviderRequest
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.SystemClock
import android.provider.Settings
import android.telephony.CellIdentityGsm
import android.telephony.CellIdentityLte
import android.telephony.CellIdentityWcdma
import android.telephony.CellInfo
import android.telephony.TelephonyManager
import android.util.Log
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Finds the phone from the Wi-Fi networks and cell towers around it, by asking the server chosen
 * in "Servers this phone uses" (D88). Android starts this at boot, but it's off until then.
 */
class NetworkLocationService : Service() {
    private var provider: NetworkLocation? = null

    override fun onBind(intent: Intent): IBinder? {
        val current = provider ?: NetworkLocation(this).also { provider = it }
        return current.binder
    }

    override fun onDestroy() {
        provider?.stop()
        provider = null
        super.onDestroy()
    }
}

/** How the last question to the location server went. Only kept in memory, never where you were. */
object LastAnswer {
    enum class Result { FOUND, UNKNOWN_PLACE, NO_ANSWER }

    @Volatile
    var result: Result? = null
}

class NetworkLocation(private val context: Context) : LocationProviderBase(
    context, TAG,
    ProviderProperties.Builder()
        .setHasNetworkRequirement(true)
        .setPowerUsage(ProviderProperties.POWER_USAGE_LOW)
        .setAccuracy(ProviderProperties.ACCURACY_COARSE)
        .build(),
) {
    private class Answer(val location: Location, val around: Set<String>, val atMs: Long)

    private val thread = HandlerThread("sama-network-location").apply { start() }
    private val handler = Handler(thread.looper)
    private val wifi = context.getSystemService(WifiManager::class.java)
    private val phone = context.getSystemService(TelephonyManager::class.java)

    // Everything below is only touched on the thread above.
    private var request = ProviderRequest.EMPTY_REQUEST
    private var round = 0
    private var askedAtMs = 0L
    private var waitUntilMs = 0L
    private var last: Answer? = null

    private val choice = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) {
            last = null
            waitUntilMs = 0
            askedAtMs = 0
            LastAnswer.result = null
            isAllowed = Choices.locationServer(context) != null
            restart()
        }
    }

    private val scanDone = object : WifiManager.ScanResultsCallback() {
        override fun onScanResultsAvailable() = scanned()
    }
    private var waitingForScan = false
    private val scanTooSlow = Runnable { scanned() }
    private val next = Runnable { look() }

    init {
        isAllowed = Choices.locationServer(context) != null
        context.contentResolver.registerContentObserver(
            Settings.Global.getUriFor(Choices.LOCATION_SERVER), false, choice)
        wifi?.registerScanResultsCallback(handler::post, scanDone)
    }

    fun stop() {
        context.contentResolver.unregisterContentObserver(choice)
        wifi?.unregisterScanResultsCallback(scanDone)
        thread.quitSafely()
    }

    override fun onSetRequest(request: ProviderRequest) {
        handler.post {
            this.request = request
            restart()
        }
    }

    override fun onFlush(callback: OnFlushCompleteCallback) = callback.onFlushComplete()

    override fun onSendExtraCommand(command: String, extras: Bundle?) = Unit

    /**
     * Emergency location comes in as a request that ignores the location settings. It gets no answer
     * from here, so emergency calls find the phone exactly as they would without this app.
     */
    private fun wanted() = request.isActive && !request.isBypass && Choices.locationServer(context) != null

    private fun restart() {
        round++
        waitingForScan = false
        handler.removeCallbacks(next)
        handler.removeCallbacks(scanTooSlow)
        if (!wanted()) return
        val sinceMs = SystemClock.elapsedRealtime() - askedAtMs
        val waitMs = if (askedAtMs == 0L) 0 else (MIN_INTERVAL_MS - sinceMs).coerceAtLeast(0)
        // Someone new is asking: the last place, if still fresh, is better than making them wait.
        last?.takeIf { waitMs > 0 }?.let { reportLocation(it.location) }
        handler.postDelayed(next, waitMs)
    }

    private fun look() {
        if (!wanted()) return
        askedAtMs = SystemClock.elapsedRealtime()
        handler.postDelayed(next, request.intervalMillis.coerceIn(MIN_INTERVAL_MS, MAX_INTERVAL_MS))
        waitingForScan = true
        @Suppress("DEPRECATION")
        val started = try {
            wifi?.startScan() == true
        } catch (e: SecurityException) {
            Log.w(TAG, "not allowed to look for Wi-Fi", e)
            false
        }
        // Without a scan (Wi-Fi scanning is off), there may still be cell towers.
        handler.postDelayed(scanTooSlow, if (started) SCAN_LIMIT_MS else 0)
    }

    private fun scanned() {
        if (!waitingForScan) return
        waitingForScan = false
        handler.removeCallbacks(scanTooSlow)
        val networks = Lookup.usable(nearbyWifi())
        val telephony = phone
        if (networks.size >= 2 || telephony == null) return ask(networks, emptyList())

        val mine = round
        val answer = object : TelephonyManager.CellInfoCallback() {
            override fun onCellInfo(cells: MutableList<CellInfo>) {
                if (mine == round) ask(networks, cells.mapNotNull(::tower))
            }

            override fun onError(errorCode: Int, detail: Throwable?) {
                if (mine == round) ask(networks, emptyList())
            }
        }
        try {
            telephony.requestCellInfoUpdate(handler::post, answer)
        } catch (e: RuntimeException) {
            // Also when this device has no mobile network at all.
            Log.w(TAG, "couldn't look for cell towers: ${e.javaClass.simpleName}")
            ask(networks, emptyList())
        }
    }

    private fun nearbyWifi(): List<Wifi> = try {
        val nowUs = SystemClock.elapsedRealtime() * 1000
        wifi?.scanResults.orEmpty()
            .filter { nowUs - it.timestamp < MAX_SCAN_AGE_MS * 1000 }
            .map { found ->
                Wifi(found.BSSID.orEmpty(), found.wifiSsid?.bytes?.let { String(it, Charsets.UTF_8) }.orEmpty().trim('\u0000'),
                    found.level, found.frequency)
            }
    } catch (e: SecurityException) {
        Log.w(TAG, "not allowed to see Wi-Fi networks", e)
        emptyList()
    }

    /** Only towers with a full identity. 5G ones are left out: the server format has no 5G. */
    private fun tower(info: CellInfo): Cell? {
        val signal = info.cellSignalStrength.dbm.takeIf { it in -200..-1 }
        val id = info.cellIdentity
        val country = id.mccString?.toIntOrNull() ?: return null
        val network = id.mncString?.toIntOrNull() ?: return null
        val (radio, area, cell) = when (id) {
            is CellIdentityLte -> Triple("lte", id.tac, id.ci)
            is CellIdentityWcdma -> Triple("wcdma", id.lac, id.cid)
            is CellIdentityGsm -> Triple("gsm", id.lac, id.cid)
            else -> return null
        }
        if (area == CellInfo.UNAVAILABLE || cell == CellInfo.UNAVAILABLE) return null
        return Cell(radio, country, network, area, cell, signal)
    }

    private fun ask(networks: List<Wifi>, cells: List<Cell>) {
        if (!wanted()) return
        val now = SystemClock.elapsedRealtime()
        val around = Lookup.surroundings(networks, cells)
        last?.let {
            if (now - it.atMs < REUSE_MS && Lookup.samePlace(it.around, around)) return report(Location(it.location))
        }
        if (now < waitUntilMs) return
        val body = Lookup.body(networks, cells) ?: return
        val server = Choices.locationServer(context) ?: return
        val found = try {
            send(server, body)
        } catch (e: Exception) {
            Log.w(TAG, "no answer from the location server: ${e.javaClass.simpleName}")
            LastAnswer.result = LastAnswer.Result.NO_ANSWER
            waitUntilMs = now + PAUSE_MS
            return
        }
        // The choice may have changed while the server was answering.
        if (found == null || Choices.locationServer(context) != server) return
        last = Answer(found, around, now)
        report(Location(found))
    }

    private fun report(location: Location) {
        location.time = System.currentTimeMillis()
        location.elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
        if (wanted()) reportLocation(location)
    }

    /** Returns null if the server doesn't know this place. Throws if it didn't answer properly. */
    private fun send(server: String, body: String): Location? {
        val connection = URL(server).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = NETWORK_LIMIT_MS
            connection.readTimeout = NETWORK_LIMIT_MS
            // What's sent says where the phone is, so it only ever goes to the server you picked.
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("User-Agent", USER_AGENT)
            connection.outputStream.use { it.write(body.toByteArray()) }
            when (val code = connection.responseCode) {
                200 -> Unit
                404 -> {
                    LastAnswer.result = LastAnswer.Result.UNKNOWN_PLACE
                    return null
                }
                else -> throw IllegalStateException("HTTP $code")
            }
            val json = JSONObject(connection.inputStream.use(::readSome))
            val place = json.getJSONObject("location")
            val latitude = place.getDouble("lat")
            val longitude = place.getDouble("lng")
            val accuracy = json.getDouble("accuracy")
            require(latitude in -90.0..90.0 && longitude in -180.0..180.0 && accuracy > 0) { "not a place" }
            // "Somewhere in this country" is no use to anyone, and Android drops the vaguest ones.
            if (accuracy > MAX_ACCURACY_M) {
                LastAnswer.result = LastAnswer.Result.UNKNOWN_PLACE
                return null
            }
            LastAnswer.result = LastAnswer.Result.FOUND
            return Location(LocationManager.NETWORK_PROVIDER).also {
                it.latitude = latitude
                it.longitude = longitude
                it.accuracy = accuracy.toFloat()
                it.time = System.currentTimeMillis()
                it.elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun readSome(input: InputStream): String {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(4096)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) return out.toString("UTF-8")
            out.write(buffer, 0, count)
            check(out.size() <= MAX_ANSWER) { "answer too long" }
        }
    }

    companion object {
        private const val TAG = "SamaNetworkLocation"

        /** The server's rules ask apps to say what they are. Says nothing about this ROM or phone. */
        const val USER_AGENT = "AndroidNetworkLocationProvider/1.0"

        private const val MIN_INTERVAL_MS = 30_000L
        private const val MAX_INTERVAL_MS = 60 * 60_000L
        private const val SCAN_LIMIT_MS = 10_000L
        private const val MAX_SCAN_AGE_MS = 60_000L
        private const val REUSE_MS = 30 * 60_000L
        private const val PAUSE_MS = 5 * 60_000L
        private const val NETWORK_LIMIT_MS = 10_000
        private const val MAX_ANSWER = 64 * 1024
        private const val MAX_ACCURACY_M = 100_000.0
    }
}
