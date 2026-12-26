// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.calls

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Process
import android.os.UserManager

/** Being the app Android asks about incoming calls. While it's off, Android never starts us. */
object Screening {
    private fun roles(context: Context) = context.getSystemService(RoleManager::class.java)!!

    fun isOn(context: Context) = roles(context).isRoleHeld(RoleManager.ROLE_CALL_SCREENING)

    /** The name of another app that does this now, or null. */
    fun otherApp(context: Context): String? {
        val holder = roles(context).getRoleHoldersAsUser(RoleManager.ROLE_CALL_SCREENING, Process.myUserHandle())
            .firstOrNull { it != context.packageName } ?: return null
        return try {
            context.packageManager.run { getApplicationLabel(getApplicationInfo(holder, 0)).toString() }
        } catch (_: PackageManager.NameNotFoundException) {
            holder
        }
    }

    fun set(context: Context, on: Boolean, then: (Boolean) -> Unit) {
        val change = if (on) roles(context)::addRoleHolderAsUser else roles(context)::removeRoleHolderAsUser
        change(RoleManager.ROLE_CALL_SCREENING, context.packageName, RoleManager.MANAGE_HOLDERS_FLAG_DONT_KILL_APP,
            Process.myUserHandle(), context.mainExecutor) { then(it) }
    }

    /** Whether calls after an emergency call can be recognised: Android tells only the main person. */
    fun isAvailable(context: Context) = context.getSystemService(UserManager::class.java)!!.isSystemUser

    fun hasPermissions(context: Context) =
        listOf(Manifest.permission.READ_CONTACTS, Manifest.permission.READ_CALL_LOG)
            .all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
}
