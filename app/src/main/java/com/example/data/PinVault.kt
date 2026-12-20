package com.example.data

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom

class PinVault(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun hasPin(): Boolean = prefs.getString(KEY_HASH, null) != null

    fun setPin(pin: String) {
        require(pin.length == PIN_LENGTH && pin.all { it.isDigit() })
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        val hash = hashPin(pin, salt)
        prefs.edit()
            .putString(KEY_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(KEY_HASH, hash)
            .apply()
    }

    fun verifyPin(pin: String): Boolean {
        val saltB64 = prefs.getString(KEY_SALT, null) ?: return false
        val savedHash = prefs.getString(KEY_HASH, null) ?: return false
        return try {
            val salt = Base64.decode(saltB64, Base64.NO_WRAP)
            val attempt = hashPin(pin, salt)
            MessageDigest.isEqual(attempt.toByteArray(), savedHash.toByteArray())
        } catch (_: Exception) {
            false
        }
    }

    fun clearPin() {
        prefs.edit().remove(KEY_SALT).remove(KEY_HASH).apply()
    }

    fun isAutoKeyframeEnabled(): Boolean = prefs.getBoolean(KEY_AUTO_KF, true)

    fun setAutoKeyframeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_KF, enabled).apply()
    }

    private fun hashPin(pin: String, salt: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        var bytes = digest.digest(pin.toByteArray(Charsets.UTF_8))
        repeat(1200) {
            digest.reset()
            digest.update(salt)
            bytes = digest.digest(bytes)
        }
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    companion object {
        const val PIN_LENGTH = 4
        private const val PREFS_NAME = "kineticlab_vault"
        private const val KEY_SALT = "pin_salt"
        private const val KEY_HASH = "pin_hash"
        private const val KEY_AUTO_KF = "auto_kf"
    }
}
