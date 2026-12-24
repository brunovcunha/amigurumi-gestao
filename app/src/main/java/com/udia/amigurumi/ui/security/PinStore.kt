package com.udia.amigurumi.ui.security

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

const val PIN_LENGTH = 6

/** Guarda só um "hash" do PIN (nunca o PIN em si) e controla as tentativas erradas. */
class PinStore(context: Context) {
    sealed interface Result {
        object Ok : Result
        data class Wrong(val attemptsLeft: Int) : Result
        data class Locked(val seconds: Int) : Result
    }

    private val prefs = context.getSharedPreferences("security", Context.MODE_PRIVATE)

    val isEnabled: Boolean get() = prefs.contains("hash")

    var biometric: Boolean
        get() = prefs.getBoolean("biometric", false)
        set(value) { prefs.edit().putBoolean("biometric", value).apply() }

    fun set(pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        prefs.edit()
            .putString("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString("hash", Base64.encodeToString(hash(pin, salt), Base64.NO_WRAP))
            .putInt("fails", 0).putLong("lockedUntil", 0L).apply()
    }

    fun clear() { prefs.edit().clear().apply() }

    fun verify(pin: String): Result {
        val now = System.currentTimeMillis()
        val until = prefs.getLong("lockedUntil", 0L)
        if (now < until) return Result.Locked(((until - now + 999) / 1000).toInt())
        val salt = Base64.decode(prefs.getString("salt", null) ?: return Result.Wrong(0), Base64.NO_WRAP)
        val expected = Base64.decode(prefs.getString("hash", null) ?: return Result.Wrong(0), Base64.NO_WRAP)
        if (MessageDigest.isEqual(expected, hash(pin, salt))) {
            prefs.edit().putInt("fails", 0).putLong("lockedUntil", 0L).apply()
            return Result.Ok
        }
        val fails = prefs.getInt("fails", 0) + 1
        if (fails % 5 == 0) {
            // A cada 5 erros: espera de 30 s, depois dobra (máx. 10 min)
            val wait = minOf(30L * (1L shl (fails / 5 - 1).coerceAtMost(10)), 600L)
            prefs.edit().putInt("fails", fails).putLong("lockedUntil", now + wait * 1000).apply()
            return Result.Locked(wait.toInt())
        }
        prefs.edit().putInt("fails", fails).apply()
        return Result.Wrong(5 - fails % 5)
    }

    private fun hash(pin: String, salt: ByteArray): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(pin.toCharArray(), salt, 100_000, 256)).encoded
}
