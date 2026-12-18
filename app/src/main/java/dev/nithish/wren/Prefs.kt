package dev.nithish.wren

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Settings, with the Claude API key encrypted by a key that never leaves the
 * Android Keystore. Backups are off in the manifest, so the key stays on the phone.
 */
class Prefs(context: Context) {
    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("wren", Context.MODE_PRIVATE)

    var model: String
        get() = sp.getString("model", Models.DEFAULT) ?: Models.DEFAULT
        set(v) = sp.edit().putString("model", v).apply()

    var effort: String
        get() = sp.getString("effort", "medium") ?: "medium"
        set(v) = sp.edit().putString("effort", v).apply()

    /** Read replies aloud. */
    var speak: Boolean
        get() = sp.getBoolean("speak", true)
        set(v) = sp.edit().putBoolean("speak", v).apply()

    /** Keep listening for a follow-up after Wren answers a spoken request. */
    var handsFree: Boolean
        get() = sp.getBoolean("hands_free", true)
        set(v) = sp.edit().putBoolean("hands_free", v).apply()

    /** Ask before every tap and keystroke, not only before risky steps. */
    var askEveryStep: Boolean
        get() = sp.getBoolean("ask_every_step", false)
        set(v) = sp.edit().putBoolean("ask_every_step", v).apply()

    /** Send screenshots as well as the screen's text. */
    var useScreenshots: Boolean
        get() = sp.getBoolean("screenshots", true)
        set(v) = sp.edit().putBoolean("screenshots", v).apply()

    var sessionMinutes: Int
        get() = sp.getInt("session_minutes", 10)
        set(v) = sp.edit().putInt("session_minutes", v.coerceIn(1, 60)).apply()

    var setupDone: Boolean
        get() = sp.getBoolean("setup_done", false)
        set(v) = sp.edit().putBoolean("setup_done", v).apply()

    var totalCostMicros: Long
        get() = sp.getLong("cost_micros", 0L)
        set(v) = sp.edit().putLong("cost_micros", v).apply()

    var apiKey: String?
        get() {
            val stored = sp.getString("api_key", null) ?: return null
            return try { decrypt(stored) } catch (e: Exception) { null }
        }
        set(v) {
            if (v.isNullOrBlank()) sp.edit().remove("api_key").apply()
            else sp.edit().putString("api_key", encrypt(v.trim())).apply()
        }

    fun signOut() {
        sp.edit().remove("api_key").apply()
    }

    private fun secretKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    private fun encrypt(plain: String): String {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, secretKey())
        val iv = Base64.encodeToString(c.iv, Base64.NO_WRAP)
        val body = Base64.encodeToString(c.doFinal(plain.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
        return "$iv:$body"
    }

    private fun decrypt(stored: String): String {
        val (iv, body) = stored.split(":", limit = 2)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
        return String(c.doFinal(Base64.decode(body, Base64.NO_WRAP)), Charsets.UTF_8)
    }

    companion object {
        private const val ALIAS = "wren_api_key"
    }
}

/** Claude models offered in settings, with API prices in US dollars per million tokens. */
object Models {
    const val DEFAULT = "claude-opus-5-5"

    data class Info(val id: String, val label: String, val note: String,
                    val input: Double, val output: Double, val cacheRead: Double)

    val all = listOf(
        Info("claude-opus-5-5", "Claude Opus 5.5", "Most reliable at long tasks", 4.0, 20.0, 0.20),
        Info("claude-sonnet-5-5", "Claude Sonnet 5.5", "Faster, about half the price", 2.0, 10.0, 0.10),
        Info("claude-haiku-5-5", "Claude Haiku 5.5", "Fastest and cheapest, best for simple tasks", 0.10, 0.50, 0.01),
    )

    fun find(id: String) = all.firstOrNull { it.id == id } ?: all.first()
}
