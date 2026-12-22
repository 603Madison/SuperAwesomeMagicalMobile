// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.logs

/** Why an app stopped, in one of a few kinds people can do something with. */
enum class Cause {
    BUG, MEMORY_FULL, MEMORY_BUG, MEMORY_CAUGHT, ABORT, BLOCKED_CALL, PERMISSION, NETWORK, GOOGLE,
    STORAGE, DATABASE, MISSING_PART, RULES, ANR
}

/** Works out the [Cause] from a crash's technical text. Plain Kotlin, so it's tested off the phone. */
object Explain {
    private val exceptionLine =
        Regex("""^(?:Caused by: )?((?:[A-Za-z_$][\w$]*\.)+[A-Za-z_$][\w$]*)(?::\s?(.*))?$""")
    private val signalLine = Regex("""\bsignal \d+ \((SIG[A-Z]+)\)""")

    fun cause(text: String, anr: Boolean): Cause {
        if (anr) return Cause.ANR
        signalLine.find(text)?.let { return native(it.groupValues[1], text) }

        // The first line is what stopped the app; the last "Caused by" is where it began.
        val exceptions = text.lines().mapNotNull { exceptionLine.matchEntire(it.trim()) }
            .filter { looksLikeException(it.groupValues[1]) }
        if (exceptions.isEmpty()) return Cause.BUG
        // The deepest one usually says the most, so look there first.
        for (e in exceptions.reversed()) {
            java(e.groupValues[1], e.groupValues[2])?.let { return it }
        }
        return Cause.BUG
    }

    private fun looksLikeException(name: String): Boolean {
        val simple = name.substringAfterLast('.').substringAfterLast('$')
        return simple.endsWith("Exception") || simple.endsWith("Error") || simple.endsWith("Throwable")
    }

    private fun native(signal: String, text: String): Cause = when {
        "hardened_malloc" in text || "fatal allocator error" in text || "SEGV_MTE" in text ||
            "CFI: " in text -> Cause.MEMORY_CAUGHT
        signal == "SIGSYS" -> Cause.BLOCKED_CALL
        signal == "SIGSEGV" || signal == "SIGBUS" -> Cause.MEMORY_BUG
        signal == "SIGABRT" || signal == "SIGTRAP" -> Cause.ABORT
        else -> Cause.BUG
    }

    private fun java(name: String, message: String): Cause? {
        val simple = name.substringAfterLast('.').substringAfterLast('$')
        return when {
            simple.startsWith("GooglePlayServices") ||
                "Google Play services" in message || "Google Play Services" in message -> Cause.GOOGLE
            simple == "OutOfMemoryError" -> Cause.MEMORY_FULL
            "ENOSPC" in message || "No space left" in message || simple == "SQLiteFullException" ->
                Cause.STORAGE
            simple == "SecurityException" || "EPERM" in message || "EACCES" in message ->
                if (name.startsWith("java.net.")) Cause.NETWORK else Cause.PERMISSION
            name.startsWith("java.net.") && simple !in badAddress -> Cause.NETWORK
            simple.startsWith("SQLite") -> Cause.DATABASE
            simple == "UnsatisfiedLinkError" || simple == "NoClassDefFoundError" ||
                simple == "ClassNotFoundException" || simple == "NoSuchMethodError" ||
                simple == "NoSuchFieldError" || simple == "NotFoundException" -> Cause.MISSING_PART
            simple.startsWith("ForegroundService") || simple.startsWith("BackgroundServiceStart") ||
                simple == "BadForegroundServiceNotificationException" ||
                simple == "RemoteServiceException" || simple == "CannotPostForegroundServiceNotificationException" ->
                Cause.RULES
            else -> null
        }
    }

    // In java.net, but about a badly written address, not the connection.
    private val badAddress = setOf("MalformedURLException", "URISyntaxException")
}
