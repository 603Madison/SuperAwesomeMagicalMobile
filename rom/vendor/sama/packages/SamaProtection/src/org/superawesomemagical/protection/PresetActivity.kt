// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.protection

import android.content.Intent
import com.google.android.setupcompat.util.ResultCodes.RESULT_SKIP

/**
 * The setup wizard's "How do you want to use this phone?" page. The answer tells the wizard which
 * later pages it can leave out. Skip (also after coming back here) leaves the usual settings and
 * every page.
 */
class PresetActivity : CardsActivity() {
    override val titleText = R.string.preset_title
    override val aboutText = R.string.preset_text
    override val choices = Preset.entries.map { Words.name(it) to Words.about(it) }

    override fun marked() = store.preset()?.ordinal

    override fun next(choice: Int) {
        val preset = Preset.entries[choice]
        store.choose(preset)
        leave(RESULT_OK, Intent().putExtra(EXTRA_FEWER, preset.fewer))
    }

    override fun skip() {
        store.clearPreset()
        leave(RESULT_SKIP)
    }

    private companion object {
        const val EXTRA_FEWER = "org.superawesomemagical.extra.FEWER_QUESTIONS"
    }
}
