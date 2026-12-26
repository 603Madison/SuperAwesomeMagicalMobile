// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.protection

import com.google.android.setupcompat.util.ResultCodes.RESULT_SKIP

/** The setup wizard's protection level page. Skip changes nothing. */
class SetupActivity : CardsActivity() {
    override val titleText = R.string.setup_title
    override val aboutText = R.string.setup_text
    override val choices = Level.entries.map { Words.name(it) to Words.about(it) }

    override fun marked() = Levels.matching(store.now())?.ordinal

    override fun next(choice: Int) {
        store.choose(Level.entries[choice])
        // A new phone has nothing worth going back to.
        store.forget()
        leave(RESULT_OK)
    }

    override fun skip() = leave(RESULT_SKIP)
}
