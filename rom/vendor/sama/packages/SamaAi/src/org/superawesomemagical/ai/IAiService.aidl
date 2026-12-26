// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.ai;

import org.superawesomemagical.ai.AiRequest;
import org.superawesomemagical.ai.IAiListener;

/**
 * The phone's AI service. Bind to action org.superawesomemagical.ai.SERVICE in package
 * org.superawesomemagical.ai, holding the runtime permission
 * org.superawesomemagical.permission.USE_AI. Which AI answers is up to the phone's owner.
 */
interface IAiService {
    /** Whether an AI is set up and on. */
    boolean isReady();
    /** Asks, and returns a number that names this question. The answer goes to [listener]. */
    int ask(in AiRequest request, IAiListener listener);
    /** Stops a question this app asked. Nothing more arrives for it. */
    void cancel(int id);
}
