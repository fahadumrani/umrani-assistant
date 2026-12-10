package com.umrani.assistant.core

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * All settings and secrets. Secrets (API key, PIN, voiceprint) live in
 * EncryptedSharedPreferences (Android Keystore) and never leave the phone.
 */
object Prefs {
    private var secure: SharedPreferences? = null
    private var plain: SharedPreferences? = null

    fun init(context: Context) {
        if (secure != null) return
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        secure = EncryptedSharedPreferences.create(
            context,
            "umrani_secure",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
        plain = context.getSharedPreferences("umrani_settings", Context.MODE_PRIVATE)
    }

    private fun s(): SharedPreferences = checkNotNull(secure) { "Prefs.init not called" }
    private fun p(): SharedPreferences = checkNotNull(plain) { "Prefs.init not called" }

    // ---- secrets ----
    var apiKey: String
        get() = s().getString("api_key", "") ?: ""
        set(v) = s().edit().putString("api_key", v.trim()).apply()

    var unlockPin: String
        get() = s().getString("unlock_pin", "") ?: ""
        set(v) = s().edit().putString("unlock_pin", v).apply()

    /** Comma-separated float voiceprint embedding, or empty if not enrolled. */
    var voiceprint: String
        get() = s().getString("voiceprint", "") ?: ""
        set(v) = s().edit().putString("voiceprint", v).apply()

    /** Comma-separated float wake-phrase template (MFCC frames flattened), or empty. */
    var wakeTemplate: String
        get() = s().getString("wake_template", "") ?: ""
        set(v) = s().edit().putString("wake_template", v).apply()

    // ---- settings ----
    var wakeWordEnabled: Boolean
        get() = p().getBoolean("wake_enabled", true)
        set(v) = p().edit().putBoolean("wake_enabled", v).apply()

    var lockScreenEnabled: Boolean
        get() = p().getBoolean("lock_screen_enabled", true)
        set(v) = p().edit().putBoolean("lock_screen_enabled", v).apply()

    var batterySaverEnabled: Boolean
        get() = p().getBoolean("battery_saver", true)
        set(v) = p().edit().putBoolean("battery_saver", v).apply()

    /** Gemini Live prebuilt voice name, e.g. Kore, Puck, Charon, Aoede, Fenrir, Leda, Orus, Zephyr. */
    var voiceName: String
        get() = p().getString("voice_name", "Kore") ?: "Kore"
        set(v) = p().edit().putString("voice_name", v).apply()

    /** auto | ur | en | sd | ps | pa */
    var language: String
        get() = p().getString("language", "auto") ?: "auto"
        set(v) = p().edit().putString("language", v).apply()

    var userName: String
        get() = p().getString("user_name", "Fahad") ?: "Fahad"
        set(v) = p().edit().putString("user_name", v).apply()

    /** Emergency contacts for SOS / anti-theft: "Name|number" entries separated by ';'. */
    var emergencyContacts: String
        get() = p().getString("emergency_contacts", "") ?: ""
        set(v) = p().edit().putString("emergency_contacts", v).apply()

    var sosSendLocation: Boolean
        get() = p().getBoolean("sos_location", true)
        set(v) = p().edit().putBoolean("sos_location", v).apply()

    var failedVoiceUnlocks: Int
        get() = p().getInt("failed_voice_unlocks", 0)
        set(v) = p().edit().putInt("failed_voice_unlocks", v).apply()

    var antiTheftEnabled: Boolean
        get() = p().getBoolean("anti_theft", false)
        set(v) = p().edit().putBoolean("anti_theft", v).apply()
}
