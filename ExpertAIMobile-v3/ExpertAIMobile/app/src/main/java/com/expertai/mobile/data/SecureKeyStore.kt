package com.expertai.mobile.data

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Encrypted key-value storage on device. Holds API keys and provider settings.
 * Nothing secret is compiled into the APK.
 */
class SecureKeyStore(context: Context) {

    private val prefs = EncryptedSharedPreferences.create(
        context,
        "expertai_secure_prefs",
        MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun getString(name: String): String? =
        prefs.getString(name, null)?.takeIf { it.isNotBlank() }

    fun setString(name: String, value: String) {
        prefs.edit().putString(name, value.trim()).apply()
    }
}
