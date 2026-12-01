package com.clipbridge.app.data

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class DeviceStore(context: Context) {
    private val json = Json { ignoreUnknownKeys = true }
    private val masterKey =
        MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
    private val preferences =
        EncryptedSharedPreferences.create(
            context,
            "clipbridge_secure_preferences",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )

    fun load(): PairedDevice? {
        val raw = preferences.getString(KEY_DEVICE, null) ?: return null
        return runCatching { json.decodeFromString<PairedDevice>(raw) }.getOrNull()
    }

    fun save(device: PairedDevice) {
        preferences.edit()
            .putString(KEY_DEVICE, json.encodeToString(device))
            .apply()
    }

    fun clear() {
        preferences.edit().remove(KEY_DEVICE).apply()
    }

    private companion object {
        const val KEY_DEVICE = "paired_device"
    }
}
