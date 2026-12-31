// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.calls

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.telephony.PhoneNumberUtils
import android.widget.Toast
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity

/** Pick a ready-made text for a caller. It opens in the app for texts, filled in but not sent. */
class ReplyActivity : CollapsingToolbarBaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (number() == null) {
            finish()
            return
        }
        if (savedInstanceState == null) show(ReplyFragment())
    }

    fun number(): String? =
        Ring.textable(intent.data?.takeIf { it.scheme == "tel" }?.schemeSpecificPart)
}

class ReplyFragment : RowsFragment() {
    override fun rebuild() {
        val ctx = requireContext()
        val number = (requireActivity() as ReplyActivity).number() ?: return
        val nice = PhoneNumberUtils.formatNumber(number, QuietCallsService.country(ctx)) ?: number
        preferenceScreen.removeAll()
        preferenceScreen.row(getString(R.string.reply_to, nice), getString(R.string.reply_note))
        for (text in Saved(ctx).replies()) preferenceScreen.row(text, null) { write(number, text) }
        preferenceScreen.row(getString(R.string.reply_own), null) { write(number, null) }
    }

    private fun write(number: String, text: String?) {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null))
        if (text != null) intent.putExtra("sms_body", text)
        try {
            startActivity(intent)
            requireActivity().finish()
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(requireContext(), R.string.reply_no_app, Toast.LENGTH_LONG).show()
        }
    }
}
