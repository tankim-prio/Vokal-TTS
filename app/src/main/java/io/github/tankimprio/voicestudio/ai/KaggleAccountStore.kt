package io.github.tankimprio.voicestudio.ai

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class KaggleAccount(val username: String, val key: String) {
    override fun toString(): String = "KaggleAccount($username)" // never print the key
}

/**
 * The user's Kaggle username and API key, kept only on this phone. The key is encrypted with a key
 * from the Android Keystore, which never leaves the device. Never logged, never backed up.
 */
class KaggleAccountStore(context: Context) {
    private val prefs = context.getSharedPreferences("kaggle_account", Context.MODE_PRIVATE)
    private val box = SecretBox("vokal_kaggle_key")
    private val _account = MutableStateFlow(load())
    val account: StateFlow<KaggleAccount?> = _account.asStateFlow()

    fun save(account: KaggleAccount) {
        val clean = account.copy(username = account.username.trim(), key = account.key.trim())
        val (iv, sealed) = box.seal(clean.key)
        prefs.edit().putString(USERNAME, clean.username).putString(IV, iv).putString(KEY, sealed).apply()
        _account.value = clean
    }

    fun remove() {
        prefs.edit().clear().apply()
        _account.value = null
    }

    private fun load(): KaggleAccount? {
        val username = prefs.getString(USERNAME, null) ?: return null
        val iv = prefs.getString(IV, null) ?: return null
        val sealed = prefs.getString(KEY, null) ?: return null
        // The Keystore key is gone (for example after a restore): ask for the key again.
        return box.open(iv, sealed)?.let { KaggleAccount(username, it) }
    }

    private companion object {
        const val USERNAME = "username"
        const val IV = "iv"
        const val KEY = "key"
    }
}
