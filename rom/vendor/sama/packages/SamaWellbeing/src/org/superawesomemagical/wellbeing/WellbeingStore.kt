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

package org.superawesomemagical.wellbeing

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * All of Wellbeing's saved state: the per-app rules, the user settings, and the machinery for
 * "loosening waits" — a change that grants more access is staged and only takes effect after a
 * delay, while a change that tightens applies at once.
 *
 * Stored as one JSON file in device-protected storage, so the engine can run and keep apps blocked
 * before the phone is unlocked after a reboot.
 */
class WellbeingStore private constructor(context: Context) {

    // AtomicFile: a crash mid-write keeps the previous copy, so rules and the PIN are never lost.
    private val file = AtomicFile(File(
        context.createDeviceProtectedStorageContext().filesDir, "wellbeing.json"))

    private val rules = HashMap<String, AppRule>()
    private val pending = HashMap<String, Pending>()
    private val allowUntil = HashMap<String, Long>()
    /** The apps we paused, each with what its pause dialog says. */
    private val suspended = HashMap<String, String>()
    /** When Focus ends: 0 = it's off, [FOCUS_NO_END] = when it's turned off. */
    private var focusUntil = 0L

    /** "Take a break" friction prompts. Off by default (the owner asked for this). */
    var frictionPrompts = false
        private set
    /** How long a loosening waits before it takes effect. */
    var loosenDelayHours = 24
        private set
    private var pinSalt: String? = null
    private var pinHash: String? = null
    /** A shorter loosen delay is itself a loosening: it waits out the current delay. */
    private var pendingLoosenHours: Int? = null
    private var pendingLoosenAt = 0L
    /** Wrong-PIN back-off. */
    private var pinFailures = 0
    private var pinLockedUntil = 0L

    data class Pending(val rule: AppRule, val effectiveAt: Long, val remove: Boolean = false)

    init { load() }

    // ---------------------------------------------------------------- rules

    @Synchronized
    fun managedPackages(): Set<String> =
        rules.keys.filter { AppRule.kindOf(it) == RuleKind.APP }.toSet()

    /** The groups' ids, in name order. */
    @Synchronized
    fun groupIds(): List<String> = rules.keys.filter { AppRule.kindOf(it) == RuleKind.GROUP }
        .sortedBy { displayedRule(it)?.name?.lowercase() ?: "" }

    @Synchronized
    fun hasRule(id: String) = rules.containsKey(id)

    /** Every rule in force: apps, groups, Focus and Bedtime. */
    @Synchronized
    fun allRules(): List<AppRule> = rules.values.toList()

    /** The rule the user last set (what the editor should show), pending or not. */
    @Synchronized
    fun displayedRule(pkg: String): AppRule? {
        val p = pending[pkg]
        if (p != null) return if (p.remove) null else p.rule
        return rules[pkg]
    }

    @Synchronized
    fun pendingEffectiveAt(pkg: String): Long? = pending[pkg]?.effectiveAt

    /**
     * Set [pkg]'s rule. If it tightens (or is new), it applies now. If it loosens, it is staged
     * and takes effect after [loosenDelayHours]; the stricter current rule keeps running until
     * then. Returns the time the change takes effect (now, or later).
     */
    @Synchronized
    fun setRule(newRule: AppRule, now: Long = TrustedClock.now()): Long {
        val current = rules[newRule.packageName]
        if (current == null || !newRule.isLooserThan(current)) {
            rules[newRule.packageName] = newRule
            pending.remove(newRule.packageName)
            save()
            return now
        }
        // The name, Do Not Disturb and gray screen don't let anyone into an app: no wait for them.
        rules[newRule.packageName] = current.copy(
            name = newRule.name, quiet = newRule.quiet, grayscale = newRule.grayscale)
        // Saving again without relaxing it further keeps the wait that's already running.
        val waiting = pending[newRule.packageName]
            ?.takeIf { !it.remove && !newRule.isLooserThan(it.rule) }
        val at = waiting?.effectiveAt ?: (now + loosenDelayHours.toLong() * 3600_000L)
        pending[newRule.packageName] = Pending(newRule, at)
        save()
        return at
    }

    /** Stop managing [pkg]. Removing a rule is a loosening, so it waits too. */
    @Synchronized
    fun removeRule(pkg: String, now: Long = TrustedClock.now()): Long {
        val current = rules[pkg] ?: return now
        pending[pkg]?.let { if (it.remove) return it.effectiveAt }
        if (!current.restricts) {
            rules.remove(pkg); pending.remove(pkg); save()
            return now
        }
        // Removing all limits is a loosening, so it waits like any other.
        val at = now + loosenDelayHours.toLong() * 3600_000L
        pending[pkg] = Pending(AppRule(pkg), at, remove = true)
        save()
        return at
    }

    /** Promote any pending loosening whose time has come. Returns true if anything changed. */
    @Synchronized
    fun promoteDuePending(now: Long = TrustedClock.now()): Boolean {
        var changed = false
        pendingLoosenHours?.let { h ->
            if (pendingLoosenAt <= now) {
                loosenDelayHours = h; pendingLoosenHours = null; changed = true
            }
        }
        val due = pending.filterValues { it.effectiveAt <= now }
        if (due.isEmpty()) { if (changed) save(); return changed }
        for ((pkg, p) in due) {
            if (p.remove) rules.remove(pkg) else rules[pkg] = p.rule
            pending.remove(pkg)
        }
        save()
        return true
    }

    /** The next time a pending change is due, or null. */
    @Synchronized
    fun nextPendingAt(): Long? = (pending.values.map { it.effectiveAt } +
        listOfNotNull(pendingLoosenHours?.let { pendingLoosenAt })).minOrNull()

    // ---------------------------------------------------------------- focus

    @Synchronized
    fun isFocusOn(now: Long = TrustedClock.now()) = focusUntil > now

    /** When Focus ends (0 = off, [FOCUS_NO_END] = when it's turned off). */
    @Synchronized
    fun focusUntil(now: Long = TrustedClock.now()): Long = if (focusUntil > now) focusUntil else 0L

    /** The Focus settings, also before they've ever been saved. */
    @Synchronized
    fun focusRule(): AppRule = rules[AppRule.FOCUS_ID] ?: AppRule.default(AppRule.FOCUS_ID)

    /** Turn Focus on for the length in its settings. */
    @Synchronized
    fun startFocus(now: Long = TrustedClock.now()) {
        if (isFocusOn(now)) return
        val rule = focusRule()
        rules[AppRule.FOCUS_ID] = rule
        // "No way in" has no way out either, so it always needs an end.
        val length = if (rule.lengthMinutes == 0 && rule.blockMode == BlockMode.HARD) 25
        else rule.lengthMinutes
        // End on a full minute, so every place that shows the time says the same one.
        val end = now + length * 60_000L + 59_999L
        focusUntil = if (length == 0) FOCUS_NO_END else end - end % 60_000L
        save()
    }

    @Synchronized
    fun endFocus() { focusUntil = 0L; save() }

    /**
     * Save the Focus settings. Focus only runs when the user starts it, so nothing waits 24 hours
     * here; but while it's on it can't be made easier. Returns false if that's what was asked.
     */
    @Synchronized
    fun setFocusRule(rule: AppRule, now: Long = TrustedClock.now()): Boolean {
        if (isFocusOn(now) && rule.isLooserThan(focusRule())) return false
        // A Focus that's on with no end, made "no way in", would never end.
        if (focusUntil == FOCUS_NO_END && rule.blockMode == BlockMode.HARD) return false
        rules[AppRule.FOCUS_ID] = rule
        save()
        return true
    }

    // ---------------------------------------------------------------- transient allowances

    /** Let [pkg] run until [until] (a PIN or wait unlock); tightening is immediate elsewhere. */
    @Synchronized
    fun allow(pkg: String, until: Long) { allowUntil[pkg] = until; save() }

    @Synchronized
    fun allowedUntil(pkg: String): Long = allowUntil[pkg] ?: 0L

    @Synchronized
    fun clearExpiredAllowances(now: Long = TrustedClock.now()) {
        if (allowUntil.entries.removeIf { it.value <= now }) save()
    }

    /** The apps we have suspended, so we can release one that stops being managed. */
    @Synchronized
    fun suspendedSet(): Set<String> = suspended.keys.toSet()

    /** What [pkg]'s pause dialog says, or null if we haven't paused it. */
    @Synchronized
    fun suspendedText(pkg: String): String? = suspended[pkg]

    @Synchronized
    fun markSuspended(pkg: String, text: String) {
        if (suspended.put(pkg, text) != text) save()
    }

    @Synchronized
    fun markReleased(pkg: String) { if (suspended.remove(pkg) != null) save() }

    // ---------------------------------------------------------------- settings

    @Synchronized
    fun setFrictionPrompts(on: Boolean) { frictionPrompts = on; save() }

    /**
     * Change the loosen delay. A longer delay applies at once; a shorter one is a loosening, so it
     * waits out the current delay. Returns when it takes effect.
     */
    @Synchronized
    fun setLoosenDelayHours(hours: Int, now: Long = TrustedClock.now()): Long {
        val h = hours.coerceIn(0, 168)
        if (h >= loosenDelayHours) {
            loosenDelayHours = h; pendingLoosenHours = null; save(); return now
        }
        pendingLoosenHours = h
        pendingLoosenAt = now + loosenDelayHours.toLong() * 3600_000L
        save()
        return pendingLoosenAt
    }

    /** A shorter delay waiting to take effect, or null. */
    @Synchronized
    fun pendingLoosenHours(): Int? = pendingLoosenHours

    @Synchronized
    fun hasPin() = pinHash != null

    @Synchronized
    fun setPin(pin: String?) {
        require(pin.isNullOrEmpty() || isValidPin(pin)) { "PIN must be at least $MIN_PIN digits" }
        pinFailures = 0; pinLockedUntil = 0
        if (pin.isNullOrEmpty()) { pinSalt = null; pinHash = null }
        else {
            val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
            pinSalt = salt.toHex()
            pinHash = hash(pin, salt)
        }
        save()
    }

    /** How long PIN entry is locked after too many wrong tries, in ms (0 = not locked). */
    @Synchronized
    fun pinLockedFor(now: Long = TrustedClock.now()): Long = (pinLockedUntil - now).coerceAtLeast(0)

    /**
     * Check [pin]. After 5 wrong tries in a row, entry locks for 30 s, doubling with each further
     * wrong try (up to an hour). A right PIN resets the count.
     */
    @Synchronized
    fun checkPin(pin: String, now: Long = TrustedClock.now()): Boolean {
        val salt = pinSalt ?: return false
        if (pinLockedFor(now) > 0) return false
        val ok = java.security.MessageDigest.isEqual(
            (pinHash ?: "").toByteArray(), hash(pin, salt.fromHex()).toByteArray())
        if (ok) {
            pinFailures = 0; pinLockedUntil = 0
        } else {
            pinFailures++
            if (pinFailures >= MAX_PIN_TRIES) {
                val shift = (pinFailures - MAX_PIN_TRIES).coerceAtMost(7)
                pinLockedUntil = now + (30_000L shl shift).coerceAtMost(3_600_000L)
            }
        }
        save()
        return ok
    }

    // ---------------------------------------------------------------- persistence

    @Synchronized
    private fun load() {
        try {
            if (!file.baseFile.exists()) return
            val o = JSONObject(String(file.readFully()))
            frictionPrompts = o.optBoolean("friction", false)
            loosenDelayHours = o.optInt("loosenHours", 24)
            pinSalt = o.optString("pinSalt", null)
            pinHash = o.optString("pinHash", null)
            if (o.has("pendingLoosenHours")) {
                pendingLoosenHours = o.getInt("pendingLoosenHours")
                pendingLoosenAt = o.optLong("pendingLoosenAt", 0L)
            }
            pinFailures = o.optInt("pinFailures", 0)
            pinLockedUntil = o.optLong("pinLockedUntil", 0L)
            o.optJSONArray("rules")?.let { a ->
                for (i in 0 until a.length()) {
                    val r = AppRule.fromJson(a.getJSONObject(i)); rules[r.packageName] = r
                }
            }
            o.optJSONObject("pending")?.let { p ->
                for (k in p.keys()) {
                    val e = p.getJSONObject(k)
                    pending[k] = Pending(AppRule.fromJson(e.getJSONObject("rule")),
                        e.getLong("at"), e.optBoolean("remove", false))
                }
            }
            o.optJSONObject("allow")?.let { al ->
                for (k in al.keys()) allowUntil[k] = al.getLong(k)
            }
            // Older versions kept only the names.
            o.optJSONArray("suspended")?.let { a ->
                for (i in 0 until a.length()) suspended[a.getString(i)] = ""
            }
            o.optJSONObject("paused")?.let { p ->
                for (k in p.keys()) suspended[k] = p.getString(k)
            }
            focusUntil = o.optLong("focusUntil", 0L)
        } catch (e: Exception) {
            Log.e(TAG, "load failed", e)
        }
    }

    @Synchronized
    private fun save() {
        try {
            val o = JSONObject()
            o.put("friction", frictionPrompts)
            o.put("loosenHours", loosenDelayHours)
            if (pinSalt != null) o.put("pinSalt", pinSalt)
            if (pinHash != null) o.put("pinHash", pinHash)
            pendingLoosenHours?.let {
                o.put("pendingLoosenHours", it); o.put("pendingLoosenAt", pendingLoosenAt)
            }
            o.put("pinFailures", pinFailures)
            o.put("pinLockedUntil", pinLockedUntil)
            o.put("rules", org.json.JSONArray().apply { rules.values.forEach { put(it.toJson()) } })
            o.put("pending", JSONObject().apply {
                pending.forEach { (k, p) ->
                    put(k, JSONObject().put("rule", p.rule.toJson())
                        .put("at", p.effectiveAt).put("remove", p.remove))
                }
            })
            o.put("allow", JSONObject().apply { allowUntil.forEach { (k, v) -> put(k, v) } })
            o.put("paused", JSONObject().apply { suspended.forEach { (k, v) -> put(k, v) } })
            o.put("focusUntil", focusUntil)
            file.baseFile.parentFile?.mkdirs()
            val out = file.startWrite()
            try {
                out.write(o.toString().toByteArray()); file.finishWrite(out)
            } catch (e: Exception) {
                file.failWrite(out); throw e
            }
        } catch (e: Exception) {
            Log.e(TAG, "save failed", e)
        }
    }

    companion object {
        private const val TAG = "SamaWellbeing"
        const val MIN_PIN = 4
        const val FOCUS_NO_END = Long.MAX_VALUE
        private const val MAX_PIN_TRIES = 5
        fun isValidPin(pin: String) = pin.length >= MIN_PIN && pin.all { it.isDigit() }
        @Volatile private var instance: WellbeingStore? = null
        fun get(context: Context): WellbeingStore =
            instance ?: synchronized(this) {
                instance ?: WellbeingStore(context.applicationContext).also { instance = it }
            }

        private fun hash(pin: String, salt: ByteArray): String {
            val md = MessageDigest.getInstance("SHA-256")
            md.update(salt)
            return md.digest(pin.toByteArray()).toHex()
        }
    }
}

private fun ByteArray.toHex() = joinToString("") { "%02x".format(it) }
private fun String.fromHex() = chunked(2).map { it.toInt(16).toByte() }.toByteArray()
