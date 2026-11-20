// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

/** Plain-language notifications, so a paused VPN is never a mystery. */
object Notices {
    private const val CHANNEL = "vpn"
    private const val SIGN_IN = 1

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
}
