// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
package org.superawesomemagical.flip.home

import org.superawesomemagical.flip.ui.*
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.drawable.Drawable
import android.os.Process
import android.os.UserHandle

/** One app in the list. The icon loads when first shown, not for every app up front. */
class AppEntry(val label: String, val component: ComponentName, private val info: LauncherActivityInfo) {
    val key: String = component.flattenToString()
    private var cachedIcon: Drawable? = null
    fun icon(): Drawable = cachedIcon ?: info.getIcon(0).also { cachedIcon = it }
}

/** The installed apps, in the person's order, with hidden ones kept apart. */
class Apps(private val context: Context) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val prefs = Prefs(context)

    private fun installed(): List<AppEntry> =
        launcherApps.getActivityList(null, Process.myUserHandle())
            .filter { it.componentName.packageName != context.packageName }
            .map { AppEntry(it.label?.toString().orEmpty().ifEmpty { it.componentName.packageName }, it.componentName, it) }

    private fun sorted(list: List<AppEntry>): List<AppEntry> {
        val rank = prefs.order.withIndex().associate { it.value to it.index }
        return list.sortedWith(
            compareBy<AppEntry> { rank[it.key] ?: Int.MAX_VALUE }.thenBy { it.label.lowercase() },
        )
    }

    fun visible(): List<AppEntry> { val h = prefs.hidden; return sorted(installed().filter { it.key !in h }) }
    fun hidden(): List<AppEntry> { val h = prefs.hidden; return sorted(installed().filter { it.key in h }) }
    fun byKey(key: String): AppEntry? = installed().firstOrNull { it.key == key }

    /** Moves an app by [delta] rows (-1 up, +1 down, Int.MIN_VALUE to the top). */
    fun move(key: String, delta: Int) {
        val keys = visible().map { it.key }.toMutableList()
        val from = keys.indexOf(key).takeIf { it >= 0 } ?: return
        val to = if (delta == Int.MIN_VALUE) 0 else (from + delta).coerceIn(0, keys.lastIndex)
        keys.add(to, keys.removeAt(from))
        // Keep hidden apps' places too, so un-hiding puts them back where they were.
        prefs.order = keys + prefs.order.filter { it !in keys }
    }

    fun setHidden(key: String, hide: Boolean) {
        prefs.hidden = if (hide) prefs.hidden + key else prefs.hidden - key
    }

    fun launch(entry: AppEntry) {
        val open = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(entry.component)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        context.startActivity(Limits(context).gate(open, entry.label) ?: open)
    }

    /** Calls [onChange] whenever an app is installed, removed or updated. */
    fun watch(onChange: () -> Unit): LauncherApps.Callback {
        val cb = object : LauncherApps.Callback() {
            override fun onPackageRemoved(p: String?, u: UserHandle?) = onChange()
            override fun onPackageAdded(p: String?, u: UserHandle?) = onChange()
            override fun onPackageChanged(p: String?, u: UserHandle?) = onChange()
            override fun onPackagesAvailable(p: Array<out String>?, u: UserHandle?, r: Boolean) = onChange()
            override fun onPackagesUnavailable(p: Array<out String>?, u: UserHandle?, r: Boolean) = onChange()
        }
        launcherApps.registerCallback(cb)
        return cb
    }

    fun unwatch(cb: LauncherApps.Callback) = launcherApps.unregisterCallback(cb)
}
