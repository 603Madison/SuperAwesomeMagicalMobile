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
    private const val ASK_TRUST = 5
    private const val UNPROVEN = 6
    private const val SPOT_CHANNEL = "spots"
    private const val TRUST_CHANNEL = "trust"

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

    /** "Is Home your home or work network?", once for each network. Quiet. */
    fun showAskTrust(context: Context, network: String) {
        val nm = manager(context)
        if (nm.getNotificationChannel(TRUST_CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(TRUST_CHANNEL,
                context.getString(R.string.trust_channel), NotificationManager.IMPORTANCE_LOW))
        }
        val text = context.getString(R.string.notice_ask_trust_text)
        nm.notify(ASK_TRUST, Notification.Builder(context, TRUST_CHANNEL)
            .setSmallIcon(R.drawable.ic_trust)
            .setContentTitle(context.getString(R.string.notice_ask_trust_title, network))
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(openApp(context))
            .addAction(unlockedAction(context, R.string.notice_ask_trust_yes, VpnActionReceiver.TRUST))
            .addAction(unlockedAction(context, R.string.notice_ask_trust_no, VpnActionReceiver.NOT_TRUSTED))
            .setAutoCancel(true)
            .build())
    }

    fun hideAskTrust(context: Context) = manager(context).cancel(ASK_TRUST)

    /** A trusted network on an access point the phone hasn't seen: "Add this router". */
    fun showNewRouter(context: Context, network: String) = showUnproven(context,
        context.getString(R.string.notice_new_router_title, network),
        context.getString(R.string.notice_new_router_text),
        unlockedAction(context, R.string.notice_new_router_add, VpnActionReceiver.ADD_ROUTER))

    /** A trusted network whose home check failed: "Try again". */
    fun showHomeCheckFailed(context: Context, network: String) = showUnproven(context,
        context.getString(R.string.notice_home_failed_title, network),
        context.getString(R.string.notice_home_failed_text),
        Notification.Action.Builder(null, context.getString(R.string.notice_retry),
            VpnActionReceiver.pending(context, VpnActionReceiver.CHECK_HOME)).build())

    private fun showUnproven(context: Context, title: String, text: String, action: Notification.Action) =
        manager(context).notify(UNPROVEN, Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_trust)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(openApp(context))
            .addAction(action)
            .setOnlyAlertOnce(true)
            .build())

    fun hideUnproven(context: Context) = manager(context).cancel(UNPROVEN)

    /** A button that needs the phone unlocked, so nobody can loosen things from the lock screen. */
    private fun unlockedAction(context: Context, label: Int, action: String) =
        Notification.Action.Builder(null, context.getString(label), VpnActionReceiver.pending(context, action))
            .setAuthenticationRequired(true)
            .build()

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
