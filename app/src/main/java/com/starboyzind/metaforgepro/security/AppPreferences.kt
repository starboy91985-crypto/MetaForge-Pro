package com.starboyzind.metaforgepro.security

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import com.starboyzind.metaforgepro.config.AppConfig

enum class StudioThemeMode {
    AMOLED,
    LIGHT,
    DYNAMIC
}

class AppPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("metaforge_studio_prefs", Context.MODE_PRIVATE)

    var onboardingCompleted: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_DONE, false)
        set(value) = prefs.edit().putBoolean(KEY_ONBOARDING_DONE, value).apply()

    var termsAccepted: Boolean
        get() = prefs.getBoolean(KEY_TERMS_ACCEPTED, false)
        set(value) = prefs.edit().putBoolean(KEY_TERMS_ACCEPTED, value).apply()

    var themeMode: StudioThemeMode
        get() = runCatching {
            StudioThemeMode.valueOf(prefs.getString(KEY_THEME_MODE, StudioThemeMode.AMOLED.name)!!)
        }.getOrDefault(StudioThemeMode.AMOLED)
        set(value) = prefs.edit().putString(KEY_THEME_MODE, value.name).apply()

    var languageCode: String
        get() = prefs.getString(KEY_LANGUAGE, "en") ?: "en"
        set(value) = prefs.edit().putString(KEY_LANGUAGE, value).apply()

    var biometricEnabled: Boolean
        get() = prefs.getBoolean(KEY_BIOMETRIC_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_BIOMETRIC_ENABLED, value).apply()

    var flagSecureGlobal: Boolean
        get() = prefs.getBoolean(KEY_FLAG_SECURE_GLOBAL, false)
        set(value) = prefs.edit().putBoolean(KEY_FLAG_SECURE_GLOBAL, value).apply()

    var appLockEnabled: Boolean
        get() = prefs.getBoolean(KEY_APP_LOCK_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_APP_LOCK_ENABLED, value).apply()

    fun hasPinConfigured(): Boolean {
        return !prefs.getString(KEY_PIN_HASH_ENC, null).isNullOrEmpty()
    }

    fun savePin(pin: String) {
        val salt = KeystoreCryptoManager.generateSalt()
        val hash = KeystoreCryptoManager.hashPin(pin, salt)
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val encHash = KeystoreCryptoManager.encryptString(hash)
        val encSalt = KeystoreCryptoManager.encryptString(saltB64)
        prefs.edit()
            .putString(KEY_PIN_HASH_ENC, encHash)
            .putString(KEY_PIN_SALT_ENC, encSalt)
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL, 0L)
            .apply()
    }

    fun clearPin() {
        prefs.edit()
            .remove(KEY_PIN_HASH_ENC)
            .remove(KEY_PIN_SALT_ENC)
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL, 0L)
            .apply()
    }

    fun verifyPinWithCooldown(pin: String): PinVerifyResult {
        val now = System.currentTimeMillis()
        val lockoutUntil = prefs.getLong(KEY_LOCKOUT_UNTIL, 0L)
        if (now < lockoutUntil) {
            val remainingSec = ((lockoutUntil - now) / 1000L).coerceAtLeast(1L)
            return PinVerifyResult.LockedOut(remainingSec)
        }

        val encHash = prefs.getString(KEY_PIN_HASH_ENC, null) ?: return PinVerifyResult.NotConfigured
        val encSalt = prefs.getString(KEY_PIN_SALT_ENC, null) ?: return PinVerifyResult.NotConfigured

        val expectedHash = runCatching { KeystoreCryptoManager.decryptString(encHash) }.getOrNull()
            ?: return PinVerifyResult.Failed(0)
        val saltB64 = runCatching { KeystoreCryptoManager.decryptString(encSalt) }.getOrNull()
            ?: return PinVerifyResult.Failed(0)

        return if (KeystoreCryptoManager.verifyPin(pin, saltB64, expectedHash)) {
            prefs.edit()
                .putInt(KEY_FAILED_ATTEMPTS, 0)
                .putLong(KEY_LOCKOUT_UNTIL, 0L)
                .apply()
            PinVerifyResult.Success
        } else {
            val attempts = prefs.getInt(KEY_FAILED_ATTEMPTS, 0) + 1
            if (attempts >= AppConfig.MAX_PIN_ATTEMPTS) {
                val until = now + AppConfig.PIN_COOLDOWN_SECONDS * 1000L
                prefs.edit()
                    .putInt(KEY_FAILED_ATTEMPTS, 0)
                    .putLong(KEY_LOCKOUT_UNTIL, until)
                    .apply()
                PinVerifyResult.LockedOut(AppConfig.PIN_COOLDOWN_SECONDS)
            } else {
                prefs.edit().putInt(KEY_FAILED_ATTEMPTS, attempts).apply()
                PinVerifyResult.Failed(AppConfig.MAX_PIN_ATTEMPTS - attempts)
            }
        }
    }

    sealed class PinVerifyResult {
        data object Success : PinVerifyResult()
        data object NotConfigured : PinVerifyResult()
        data class Failed(val remainingAttempts: Int) : PinVerifyResult()
        data class LockedOut(val remainingSeconds: Long) : PinVerifyResult()
    }

    companion object {
        private const val KEY_ONBOARDING_DONE = "onboarding_done"
        private const val KEY_TERMS_ACCEPTED = "terms_accepted"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_LANGUAGE = "language_code"
        private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
        private const val KEY_FLAG_SECURE_GLOBAL = "flag_secure_global"
        private const val KEY_APP_LOCK_ENABLED = "app_lock_enabled"
        private const val KEY_PIN_HASH_ENC = "pin_hash_enc"
        private const val KEY_PIN_SALT_ENC = "pin_salt_enc"
        private const val KEY_FAILED_ATTEMPTS = "pin_failed_attempts"
        private const val KEY_LOCKOUT_UNTIL = "pin_lockout_until"
    }
}
