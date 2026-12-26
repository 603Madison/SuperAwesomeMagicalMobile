// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.ai;

/** How an answer comes back: any number of onText, then exactly one onDone or onError. */
oneway interface IAiListener {
    /** The AI finished. */
    const int DONE = 0;
    /** The answer got too long and was cut off. */
    const int DONE_CUT_OFF = 1;
    /** The AI declined to answer. Leave this question out of the next request. */
    const int DONE_DECLINED = 2;

    /** AI is off on this phone. */
    const int ERROR_OFF = 1;
    /** The request is empty, too long, or doesn't start and end with the person. */
    const int ERROR_BAD_REQUEST = 2;
    /** This app already has as many questions running as it may. */
    const int ERROR_BUSY = 3;
    /** The server couldn't be reached. */
    const int ERROR_NO_CONNECTION = 4;
    /** The server didn't accept the key. */
    const int ERROR_KEY = 5;
    /** The server says to slow down, or that it's overloaded. */
    const int ERROR_TRY_LATER = 6;
    /** Anything else the server got wrong or refused. */
    const int ERROR_SERVER = 7;

    /** The next piece of the answer. */
    void onText(int id, String text);
    void onDone(int id, int how);
    /** [message] is for showing to people, in the phone's language. */
    void onError(int id, int kind, String message);
}
