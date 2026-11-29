/*
 * Copyright (C) 2026 SuperAwesomeMagicalMobile
 * SPDX-License-Identifier: Apache-2.0
 */

package org.superawesomemagical.wallpapers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Never called: it only exists so the system wallpaper picker finds this package (it looks for a
 * system app that handles PARTNER_CUSTOMIZATION) and reads its `partner_wallpapers`.
 */
class PartnerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {}
}
