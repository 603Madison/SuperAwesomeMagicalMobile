// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// Keeps sign-ins and other private things encrypted (AES-GCM), with a key in the phone's own key
// store that can't be copied off the phone.
package org.superawesomemagical.flip.link

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class Secrets(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("secrets", Context.MODE_PRIVATE)

    operator fun get(name: String): String? {
        val stored = prefs.getString(name, null) ?: return null
        return try {
            val raw = Base64.decode(stored, Base64.NO_WRAP)
            val c = Cipher.getInstance(CIPHER)
            c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, raw, 0, IV))
            c.updateAAD(name.toByteArray())
            String(c.doFinal(raw, IV, raw.size - IV), Charsets.UTF_8)
        } catch (e: Exception) {
            Log.w("SamaFlip", "couldn't read a saved secret; it has to be entered again", e)
            null
        }
    }

    /** Null forgets it. Written before this returns, so nothing is lost if the phone turns off. */
    operator fun set(name: String, value: String?) {
        if (value == null) { prefs.edit().remove(name).commit(); return }
        val c = Cipher.getInstance(CIPHER)
        c.init(Cipher.ENCRYPT_MODE, key())
        c.updateAAD(name.toByteArray())
        val sealed = c.iv + c.doFinal(value.toByteArray())
        prefs.edit().putString(name, Base64.encodeToString(sealed, Base64.NO_WRAP)).commit()
    }

    fun clear() { prefs.edit().clear().commit() }

    private fun key(): SecretKey = synchronized(Secrets::class.java) {
        val store = KeyStore.getInstance(STORE).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey) ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE).run {
            init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build())
            generateKey()
        }
    }

    private companion object {
        const val STORE = "AndroidKeyStore"
        const val ALIAS = "sama_flip"
        const val CIPHER = "AES/GCM/NoPadding"
        const val IV = 12
    }
}
