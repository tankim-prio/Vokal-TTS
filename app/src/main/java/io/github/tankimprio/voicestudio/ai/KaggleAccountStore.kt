package io.github.tankimprio.voicestudio.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class KaggleAccount(val username: String, val key: String)

/**
 * The user's Kaggle username and API key, kept only on this phone. The key is encrypted with a key
 * from the Android Keystore, which never leaves the device. Never logged, never backed up.
 */
class KaggleAccountStore(context: Context) {
    private val prefs = context.getSharedPreferences("kaggle_account", Context.MODE_PRIVATE)
    private val _account = MutableStateFlow(load())
    val account: StateFlow<KaggleAccount?> = _account.asStateFlow()

    fun save(account: KaggleAccount) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val sealed = cipher.doFinal(account.key.trim().toByteArray(Charsets.UTF_8))
        prefs.edit()
            .putString(USERNAME, account.username.trim())
            .putString(IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .putString(KEY, Base64.encodeToString(sealed, Base64.NO_WRAP))
            .apply()
        _account.value = account.copy(username = account.username.trim(), key = account.key.trim())
    }

    fun remove() {
        prefs.edit().clear().apply()
        _account.value = null
    }

    private fun load(): KaggleAccount? {
        val username = prefs.getString(USERNAME, null) ?: return null
        val iv = prefs.getString(IV, null) ?: return null
        val sealed = prefs.getString(KEY, null) ?: return null
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
            KaggleAccount(username, String(cipher.doFinal(Base64.decode(sealed, Base64.NO_WRAP)), Charsets.UTF_8))
        } catch (e: Exception) {
            // The Keystore key is gone (for example after a restore): ask for the key again.
            null
        }
    }

    private fun secretKey(): SecretKey {
        val store = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "vokal_kaggle_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val USERNAME = "username"
        const val IV = "iv"
        const val KEY = "key"
    }
}
