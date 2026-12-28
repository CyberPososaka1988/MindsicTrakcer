package com.mindsictrakcer.app.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Stores an OAuth token encrypted with an AES-GCM key held by Android Keystore. */
class TokenVault(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("secure_tokens", Context.MODE_PRIVATE)
    private val alias = "mindsic_yandex_token_v1"

    fun saveYandexToken(token: String) {
        require(token.isNotBlank()) { "Token cannot be blank" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val ciphertext = cipher.doFinal(token.toByteArray(Charsets.UTF_8))
        preferences.edit()
            .putString("yandex_iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .putString("yandex_ciphertext", Base64.encodeToString(ciphertext, Base64.NO_WRAP))
            .apply()
    }

    fun readYandexToken(): String? {
        val ivValue = preferences.getString("yandex_iv", null) ?: return null
        val ciphertextValue = preferences.getString("yandex_ciphertext", null) ?: return null
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            getOrCreateKey(),
            GCMParameterSpec(128, Base64.decode(ivValue, Base64.NO_WRAP))
        )
        return cipher.doFinal(Base64.decode(ciphertextValue, Base64.NO_WRAP)).toString(Charsets.UTF_8)
    }

    fun clearYandexToken() {
        preferences.edit().remove("yandex_iv").remove("yandex_ciphertext").apply()
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (keyStore.containsAlias(alias)) keyStore.deleteEntry(alias)
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
