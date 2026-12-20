// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
package org.superawesomemagical.flip.home

import android.content.Context
import org.superawesomemagical.flip.ui.Sam

/** The shared look (flip/ui), with SAM Home's own theme and text-size settings. */
fun homeSam(context: Context): Sam = Prefs(context).let { Sam(context, it.lightTheme, it.largeText) }

val Sam.prefs: Prefs get() = Prefs(context)
