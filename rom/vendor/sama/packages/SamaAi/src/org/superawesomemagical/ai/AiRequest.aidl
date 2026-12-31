// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.ai;

import org.superawesomemagical.ai.AiMessage;

/** A question for the AI. Text only. */
parcelable AiRequest {
    /** How the AI should answer ("system prompt"). May be empty. */
    @nullable String instructions;
    /** The conversation, oldest first. The first and last must be from the person. */
    AiMessage[] messages;
}
