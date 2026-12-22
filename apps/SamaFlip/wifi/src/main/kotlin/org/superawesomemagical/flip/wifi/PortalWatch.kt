// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// Wakes us when a Wi-Fi network shows a sign-in page, with nothing running in between: Android
// holds the request and sends a broadcast. Each request works once, so it's set again after use.
package org.superawesomemagical.flip.wifi

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.SystemClock
import android.util.Log

class PortalWatch(private val context: Context) {
    private val sp = context.getSharedPreferences("watch", Context.MODE_PRIVATE)
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)

    // The number makes every request a new one: Android drops a used one a few seconds after it
    // fires, and would take an identical new one with it.
    private fun intent(n: Int): PendingIntent = PendingIntent.getBroadcast(context, 0,
        Intent(context, PortalReceiver::class.java).setData(Uri.parse("samwifi:$n")),
        PendingIntent.FLAG_UPDATE_CURRENT)  // changeable: Android adds the network to it

    /** Watches for sign-in pages, if the switch is on. Replaces the last watch. */
    fun arm() {
        val last = sp.getInt("n", 0)
        try { connectivity.unregisterNetworkCallback(intent(last)) } catch (e: IllegalArgumentException) { }
        intent(last).cancel()
        if (!Spots(context).on) return
        sp.edit().putInt("n", last + 1).commit()
        connectivity.registerNetworkCallback(NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL).build(), intent(last + 1))
    }

    /**
     * After a page we can't do, look again later: straight away would find the same page and loop.
     * Doesn't wake a sleeping phone for it.
     */
    fun armLater() = context.getSystemService(AlarmManager::class.java).set(AlarmManager.ELAPSED_REALTIME,
        SystemClock.elapsedRealtime() + LATER_MILLIS, PendingIntent.getBroadcast(context, 0,
            Intent(context, StartReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))

    /** One go per connection: reconnecting makes a new network, which gets a new go. */
    var triedNetwork: Long
        get() = sp.getLong("tried", 0)
        set(v) { sp.edit().putLong("tried", v).commit() }

    companion object { private const val LATER_MILLIS = 10 * 60_000L }
}

class PortalReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val watch = PortalWatch(context)
        @Suppress("DEPRECATION")
        val network = intent.getParcelableExtra<Network>(ConnectivityManager.EXTRA_NETWORK)
        val ssid = context.getSystemService(WifiManager::class.java).connectionInfo?.ssid?.removeSurrounding("\"")
        val spot = ssid?.let { Spots(context).forSsid(it) }
        Log.i("SamWifi", "sign-in page on ${if (spot == null) "a network that isn't a spot" else spot.name}")
        if (network == null || spot == null || watch.triedNetwork == network.networkHandle) { watch.armLater(); return }
        watch.triedNetwork = network.networkHandle
        SignInService.start(context, network, spot)
    }
}

/** What the sign-in service reports (it's in its own process). */
class ResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(SignInService.EXTRA_SPOT_ID).orEmpty()
        val name = intent.getStringExtra(SignInService.EXTRA_SPOT_NAME).orEmpty()
        val problem = intent.getStringExtra(SignInService.EXTRA_PROBLEM)
        Spots(context).setResult(id, problem ?: "Signed in last time")
        val notes = context.getSystemService(NotificationManager::class.java)
        notes.createNotificationChannel(NotificationChannel("results", "Joined Wi-Fi", NotificationManager.IMPORTANCE_LOW))
        notes.notify(2, Notification.Builder(context, "results").setSmallIcon(R.drawable.ic_wifi)
            .setContentTitle(if (problem == null) "On $name Wi-Fi" else "Not on $name Wi-Fi")
            .setContentText(problem ?: "Signed in for you. Saving mobile data.")
            .setTimeoutAfter(30 * 60_000L).build())
        if (problem == null) PortalWatch(context).arm() else PortalWatch(context).armLater()
    }
}

/** After a restart or an update (Android forgets the watch), and for armLater. */
class StartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Network numbers start over after a restart, so an old "tried" could match a new network.
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) PortalWatch(context).triedNetwork = 0
        Spots(context).sync()
    }
}
