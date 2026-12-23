/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.superawesomemagical.wellbeing.ui

import android.content.Context
import android.content.Intent
import android.text.InputType
import android.widget.EditText
import androidx.appcompat.app.AlertDialog
import org.superawesomemagical.wellbeing.R

/** Lists apps the user can manage and resolves package labels. */
object AppPicker {

    /** Launchable apps as (package, label), sorted by label, de-duplicated by package. */
    fun launchableApps(context: Context): List<Pair<String, String>> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .mapNotNull { it.activityInfo?.packageName }
            .filterNot { it == context.packageName }
            .distinct()
            .map { it to label(context, it) }
            .sortedBy { it.second.lowercase() }
    }

    /** Ask for a group's name; an empty one is ignored. */
    fun askName(context: Context, current: String, onNamed: (String) -> Unit) {
        val input = EditText(context).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            hint = context.getString(R.string.group_name_hint)
            setText(current)
        }
        AlertDialog.Builder(context)
            .setTitle(R.string.group_name)
            .setView(input)
            .setPositiveButton(R.string.ok) { _, _ ->
                input.text.toString().trim().takeIf { it.isNotEmpty() }?.let(onNamed)
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    fun label(context: Context, pkg: String): String = try {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) { pkg }
}
