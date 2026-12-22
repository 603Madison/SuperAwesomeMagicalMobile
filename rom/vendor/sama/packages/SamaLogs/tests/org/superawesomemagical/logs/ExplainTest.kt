// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.logs

import org.junit.Assert.assertEquals
import org.junit.Test

class ExplainTest {
    private fun check(want: Cause, text: String) = assertEquals(want, Explain.cause(text, false))

    @Test fun ordinaryBug() = check(Cause.BUG,
        "java.lang.NullPointerException: Attempt to invoke virtual method on a null object reference\n" +
            "\tat org.example.Main.onCreate(Main.java:12)\n")

    @Test fun deepestCauseWins() = check(Cause.PERMISSION,
        "java.lang.RuntimeException: Unable to start activity ComponentInfo{org.example/.Main}\n" +
            "\tat android.app.ActivityThread.performLaunchActivity(ActivityThread.java:4000)\n" +
            "Caused by: java.lang.SecurityException: Permission Denial: not allowed\n\t... 9 more\n")

    @Test fun plainDeepCauseKeepsTheOuterOne() = check(Cause.DATABASE,
        "android.database.sqlite.SQLiteException: no such table: x\n" +
            "Caused by: java.lang.IllegalStateException: closed\n")

    @Test fun network() = check(Cause.NETWORK,
        "java.net.UnknownHostException: Unable to resolve host \"example.org\"\n")

    @Test fun networkSwitchedOff() = check(Cause.NETWORK,
        "java.net.SocketException: socket failed: EPERM (Operation not permitted)\n")

    @Test fun badAddressIsNotTheNetwork() = check(Cause.BUG,
        "java.net.MalformedURLException: no protocol: example\n")

    @Test fun storage() = check(Cause.STORAGE,
        "java.io.IOException: write failed: ENOSPC (No space left on device)\n")

    @Test fun outOfMemory() = check(Cause.MEMORY_FULL,
        "java.lang.OutOfMemoryError: Failed to allocate a 100 byte allocation\n")

    @Test fun innerClassException() = check(Cause.RULES,
        "android.app.RemoteServiceException\$ForegroundServiceDidNotStartInTimeException: " +
            "Context.startForegroundService() did not then call Service.startForeground()\n")

    @Test fun google() = check(Cause.GOOGLE,
        "java.lang.IllegalStateException: Google Play services is missing\n")

    @Test fun missingLibrary() = check(Cause.MISSING_PART,
        "java.lang.UnsatisfiedLinkError: dlopen failed: library \"libx.so\" not found\n")

    @Test fun nativeCrash() = check(Cause.MEMORY_BUG,
        "*** *** ***\nsignal 11 (SIGSEGV), code 1 (SEGV_MAPERR), fault addr 0x0\n")

    @Test fun nativeAbort() = check(Cause.ABORT,
        "signal 6 (SIGABRT), code -1 (SI_QUEUE), fault addr --------\nAbort message: 'oh no'\n")

    @Test fun hardenedMalloc() = check(Cause.MEMORY_CAUGHT,
        "signal 6 (SIGABRT), code -1 (SI_QUEUE), fault addr --------\n" +
            "Abort message: 'hardened_malloc: fatal allocator error: double free'\n")

    @Test fun blockedCall() = check(Cause.BLOCKED_CALL, "signal 31 (SIGSYS), code 1 (SYS_SECCOMP)\n")

    @Test fun frozen() = assertEquals(Cause.ANR, Explain.cause("signal 11 (SIGSEGV)", true))

    @Test fun nothingKnown() = check(Cause.BUG, "")
}
