// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.wellbeing

import android.app.AutomaticZenRule
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.service.notification.Condition
import android.service.notification.ZenDeviceEffects
import android.service.notification.ZenPolicy
import android.util.Log
import java.util.Calendar

/**
 * Do Not Disturb and the gray screen for Focus and Bedtime, through Android's own modes. They show
 * up in Settings > Modes, and turning one off there (or in quick settings) is respected until the
 * next time Focus or Bedtime starts.
 */
class ModeEffects(private val context: Context) {

    private val nm = context.getSystemService(NotificationManager::class.java)

    fun apply(rules: List<AppRule>, focusOn: Boolean, now: Long) {
        try {
            val cal = Calendar.getInstance().apply { timeInMillis = now }
            val focus = rules.firstOrNull { it.kind == RuleKind.FOCUS }
            set(AppRule.FOCUS_ID, R.string.focus_title, focus, focusOn)
            val bedtime = rules.firstOrNull { it.kind == RuleKind.BEDTIME }
            set(AppRule.BEDTIME_ID, R.string.bedtime_title, bedtime,
                bedtime != null && !bedtime.scheduleAllows(cal))
        } catch (e: Exception) {
            // Pausing apps must not depend on this.
            Log.e(TAG, "Do Not Disturb or gray screen failed", e)
        }
    }

    private fun set(id: String, title: Int, rule: AppRule?, active: Boolean) {
        val uri = Uri.Builder().scheme(Condition.SCHEME).authority(context.packageName)
            .appendPath(id).build()
        val existing = nm.automaticZenRules.entries.firstOrNull { it.value.conditionId == uri }
        if (rule == null || !(rule.quiet || rule.grayscale)) {
            existing?.let { nm.removeAutomaticZenRule(it.key) }
            return
        }
        val filter = if (rule.quiet) NotificationManager.INTERRUPTION_FILTER_PRIORITY
        else NotificationManager.INTERRUPTION_FILTER_ALL
        val ruleId = when {
            existing == null -> if (active) nm.addAutomaticZenRule(build(uri, title, rule, filter))
                else return
            existing.value.interruptionFilter != filter ||
                (existing.value.deviceEffects?.shouldDisplayGrayscale() ?: false) != rule.grayscale -> {
                nm.updateAutomaticZenRule(existing.key, build(uri, title, rule, filter))
                existing.key
            }
            else -> existing.key
        }
        nm.setAutomaticZenRuleState(ruleId, Condition(uri, "",
            if (active) Condition.STATE_TRUE else Condition.STATE_FALSE))
    }

    private fun build(uri: Uri, title: Int, rule: AppRule, filter: Int): AutomaticZenRule {
        val b = AutomaticZenRule.Builder(context.getString(title), uri)
            .setConfigurationActivity(ComponentName(context, "${context.packageName}.ui.MainActivity"))
            .setInterruptionFilter(filter)
            .setDeviceEffects(ZenDeviceEffects.Builder()
                .setShouldDisplayGrayscale(rule.grayscale).build())
        // Alarms always ring. Everything else follows the user's own Do Not Disturb settings.
        if (rule.quiet) b.setZenPolicy(ZenPolicy.Builder().allowAlarms(true).build())
        return b.build()
    }

    companion object { private const val TAG = "SamaWellbeing" }
}
