// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.ai;

/** One turn of a conversation. */
parcelable AiMessage {
    /** True for something the AI answered earlier, false for the person's side. */
    boolean fromAi;
    String text;
}
