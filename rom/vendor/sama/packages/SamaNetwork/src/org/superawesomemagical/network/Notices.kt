// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import java.util.Date

/** Plain-language notifications, so a paused VPN is never a mystery. */
object Notices {
    private const val CHANNEL = "vpn"
    private const val SIGN_IN = 1
    private const val UNREACHABLE = 2
    private const val PAUSED = 3
    private const val SPOT = 4
    private const val SPOT_CHANNEL = "spots"

    private fun manager(context: Context): NotificationManager {
        val nm = context.getSystemService(NotificationManager::class.java)!!
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(
                CHANNEL, context.getString(R.string.notice_channel), NotificationManager.IMPORTANCE_DEFAULT))
        }
        return nm
    }

    /** "Sign in to this Wi-Fi first." The VPN stays on; the sign-in app is exempt from it. */
    fun showSignIn(context: Context, network: String) {
        val open = PendingIntent.getActivity(context, 0,
            Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        manager(context).notify(SIGN_IN, Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_vpn)
            .setContentTitle(context.getString(R.string.notice_sign_in_title, network))
            .setContentText(context.getString(R.string.notice_sign_in_text))
            .setStyle(Notification.BigTextStyle().bigText(context.getString(R.string.notice_sign_in_text)))
            .setContentIntent(open)
            .setOngoing(true)
            .build())
    }

    fun hideSignIn(context: Context) = manager(context).cancel(SIGN_IN)

    /**
     * "VPN can't connect on <network>", with Try again and Pause for 1 hour. Pausing needs the
     * phone unlocked, so nobody can turn the VPN off from the lock screen.
     */
    fun showUnreachable(context: Context, profile: String, network: String) {
        val text = context.getString(R.string.notice_unreachable_text, profile)
        val retry = Notification.Action.Builder(null, context.getString(R.string.notice_retry),
            VpnActionReceiver.pending(context, VpnActionReceiver.RETRY)).build()
        val pause = Notification.Action.Builder(null, context.getString(R.string.notice_pause),
            VpnActionReceiver.pending(context, VpnActionReceiver.PAUSE))
            .setAuthenticationRequired(true)
            .build()
        manager(context).notify(UNREACHABLE, Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_vpn)
            .setContentTitle(context.getString(R.string.notice_unreachable_title, network))
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(openApp(context))
            .addAction(retry)
            .addAction(pause)
            .setOnlyAlertOnce(true)
            .build())
    }

    fun hideUnreachable(context: Context) = manager(context).cancel(UNREACHABLE)

    /** "VPN paused on <network> until 3:15 PM", with Turn back on. */
    fun showPaused(context: Context, network: String, until: Long) {
        val time = DateFormat.getTimeFormat(context).format(Date(until))
        val text = context.getString(R.string.notice_paused_text, time)
        val resume = Notification.Action.Builder(null, context.getString(R.string.notice_resume),
            VpnActionReceiver.pending(context, VpnActionReceiver.RESUME)).build()
        manager(context).notify(PAUSED, Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_vpn)
            .setContentTitle(context.getString(R.string.notice_paused_title, network))
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(openApp(context))
            .addAction(resume)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build())
    }

    fun hidePaused(context: Context) = manager(context).cancel(PAUSED)

    private fun spotManager(context: Context): NotificationManager {
        val nm = manager(context)
        if (nm.getNotificationChannel(SPOT_CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(
                SPOT_CHANNEL, context.getString(R.string.spot_channel), NotificationManager.IMPORTANCE_LOW))
        }
        return nm
    }

    /** "On McDonald's Wi-Fi": a free Wi-Fi spot signed in by itself (D79). Quiet. */
    fun showSpotConnected(context: Context, spot: String) {
        spotManager(context).notify(SPOT, Notification.Builder(context, SPOT_CHANNEL)
            .setSmallIcon(R.drawable.ic_vpn)
            .setContentTitle(context.getString(R.string.notice_spot_ok_title, spot))
            .setContentText(context.getString(R.string.notice_spot_ok_text))
            .setContentIntent(openApp(context))
            .setAutoCancel(true)
            .setTimeoutAfter(SPOT_NOTICE_MILLIS)
            .build())
    }

    /** "Couldn't sign in to McDonald's Wi-Fi for you", with why; Android's sign-in notice still works. */
    fun showSpotFailed(context: Context, spot: String, reason: String) {
        val text = context.getString(R.string.notice_spot_failed_text, reason)
        spotManager(context).notify(SPOT, Notification.Builder(context, SPOT_CHANNEL)
            .setSmallIcon(R.drawable.ic_vpn)
            .setContentTitle(context.getString(R.string.notice_spot_failed_title, spot))
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(openApp(context))
            .setAutoCancel(true)
            .build())
    }

    private const val SPOT_NOTICE_MILLIS = 10 * 60 * 1000L

    private fun openApp(context: Context) = PendingIntent.getActivity(context, 0,
        Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
}
