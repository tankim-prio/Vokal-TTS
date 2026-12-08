package io.github.tankimprio.voicestudio.ai

import android.content.Context
import io.github.tankimprio.voicestudio.domain.accounts.BanglaSetup
import io.github.tankimprio.voicestudio.domain.accounts.HuggingFace
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class HuggingFaceAccount(val username: String, val token: String, val signedIn: Boolean) {
    override fun toString(): String = "HuggingFaceAccount($username)" // never print the token
}

/** The Hugging Face account, encrypted on this phone like the Kaggle key. */
class HuggingFaceAccountStore(context: Context) {
    private val prefs = context.getSharedPreferences("hf_account", Context.MODE_PRIVATE)
    private val box = SecretBox("vokal_hf_key")
    private val _account = MutableStateFlow(load())
    val account: StateFlow<HuggingFaceAccount?> = _account.asStateFlow()

    fun save(account: HuggingFaceAccount) {
        val (iv, sealed) = box.seal(account.token.trim())
        prefs.edit()
            .putString(USERNAME, account.username.trim())
            .putBoolean(SIGNED_IN, account.signedIn)
            .putString(IV, iv)
            .putString(TOKEN, sealed)
            .apply()
        _account.value = account.copy(username = account.username.trim(), token = account.token.trim())
    }

    fun remove() {
        prefs.edit().clear().apply()
        _account.value = null
    }

    private fun load(): HuggingFaceAccount? {
        val username = prefs.getString(USERNAME, null) ?: return null
        val token = box.open(prefs.getString(IV, null) ?: return null, prefs.getString(TOKEN, null) ?: return null)
            ?: return null
        return HuggingFaceAccount(username, token, prefs.getBoolean(SIGNED_IN, false))
    }

    private companion object {
        const val USERNAME = "username"
        const val SIGNED_IN = "signed_in"
        const val IV = "iv"
        const val TOKEN = "token"
    }
}

enum class HuggingFaceProblem { NO_INTERNET, WRONG_TOKEN, DENIED, NOT_SET_UP, ERROR }

class HuggingFaceException(val problem: HuggingFaceProblem) : Exception(problem.name)

/** The three Hugging Face calls the app makes, over HTTPS. */
class HuggingFaceClient {
    /** The username behind [token]; proves the token works. */
    suspend fun whoami(token: String): String = withContext(Dispatchers.IO) {
        val connection = open(HuggingFace.WHOAMI_URL)
        try {
            connection.setRequestProperty("Authorization", "Bearer ${token.trim()}")
            when (connection.responseCode) {
                in 200..299 -> {
                    val name = JSONObject(connection.inputStream.bufferedReader().use { it.readText() }).optString("name")
                    if (!HuggingFace.isUsername(name)) throw HuggingFaceException(HuggingFaceProblem.ERROR)
                    name
                }
                401, 403 -> throw HuggingFaceException(HuggingFaceProblem.WRONG_TOKEN)
                else -> throw HuggingFaceException(HuggingFaceProblem.ERROR)
            }
        } catch (e: IOException) {
            throw HuggingFaceException(HuggingFaceProblem.NO_INTERNET)
        } finally {
            connection.disconnect()
        }
    }

    /** Swaps the sign-in code for an access token (PKCE: proves this app started the sign-in). */
    suspend fun exchange(clientId: String, code: String, verifier: String): String = withContext(Dispatchers.IO) {
        val connection = open(HuggingFace.TOKEN_URL)
        try {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            connection.setRequestProperty("Accept", "application/json")
            connection.outputStream.use {
                it.write(HuggingFace.tokenRequestBody(clientId, code, verifier).toByteArray(Charsets.UTF_8))
            }
            if (connection.responseCode !in 200..299) throw HuggingFaceException(HuggingFaceProblem.DENIED)
            val token = JSONObject(connection.inputStream.bufferedReader().use { it.readText() }).optString("access_token")
            if (token.isBlank()) throw HuggingFaceException(HuggingFaceProblem.DENIED)
            token
        } catch (e: IOException) {
            throw HuggingFaceException(HuggingFaceProblem.NO_INTERNET)
        } finally {
            connection.disconnect()
        }
    }

    /** True when the user may read [repo] (gated models after "Agree"), false when not, null when unknown. */
    suspend fun hasAccess(token: String, repo: String): Boolean? =
        when (headCode(token, HuggingFace.accessCheckUrl(repo))) {
            in 200..399 -> true
            401, 403 -> false
            else -> null
        }

    /**
     * True when the owner's Bangla copy is complete (its last uploaded file can be read), false when
     * it is not there yet, null when Hugging Face could not be reached.
     */
    suspend fun copyReady(token: String, repo: String): Boolean? =
        when (headCode(token, BanglaSetup.copyReadyUrl(repo))) {
            in 200..399 -> true
            401, 403, 404 -> false
            else -> null
        }

    /** The answer code for a HEAD request, or null without internet. Redirects are not followed. */
    private suspend fun headCode(token: String, url: String): Int? = withContext(Dispatchers.IO) {
        val connection = open(url)
        try {
            connection.requestMethod = "HEAD"
            connection.instanceFollowRedirects = false // a redirect to the file store already means "allowed"
            connection.setRequestProperty("Authorization", "Bearer ${token.trim()}")
            connection.responseCode
        } catch (e: IOException) {
            null
        } finally {
            connection.disconnect()
        }
    }

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 30_000
        }
}

sealed interface SignInState {
    data object Idle : SignInState
    /** The Hugging Face page is open; waiting for the user to come back. */
    data object Waiting : SignInState
    data object Checking : SignInState
    data class Failed(val problem: HuggingFaceProblem) : SignInState
    data object Done : SignInState
}

/**
 * "Sign in with Hugging Face": opens Hugging Face's own page in an in-app browser tab, and finishes
 * when Hugging Face sends the user back to [HuggingFace.REDIRECT_URI]. The app never sees the password.
 */
class HuggingFaceSignIn(
    context: Context,
    private val accounts: HuggingFaceAccountStore,
    private val client: HuggingFaceClient,
    private val clientId: String,
) {
    private val prefs = context.getSharedPreferences("hf_sign_in", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val random = SecureRandom()
    private val _state = MutableStateFlow<SignInState>(SignInState.Idle)
    val state: StateFlow<SignInState> = _state.asStateFlow()

    /** Signing in needs the app's public client id (set once by the owner, see docs/ACCOUNTS.md). */
    val available: Boolean get() = clientId.isNotBlank()

    /** The address to open, or null when signing in is not available. */
    fun begin(): String? {
        if (!available) return null
        val verifier = HuggingFace.verifier(ByteArray(32).also(random::nextBytes))
        val state = HuggingFace.state(ByteArray(24).also(random::nextBytes))
        prefs.edit().putString(VERIFIER, verifier).putString(STATE, state).apply()
        _state.value = SignInState.Waiting
        return HuggingFace.authorizeUrl(clientId, state, HuggingFace.challenge(verifier))
    }

    /** Called with the address Hugging Face sent the user back to. Anything else is ignored. */
    fun complete(uri: String?) {
        val expected = prefs.getString(STATE, null)
        val verifier = prefs.getString(VERIFIER, null)
        when (val redirect = HuggingFace.readRedirect(uri.orEmpty(), expected)) {
            HuggingFace.Redirect.Invalid -> return
            is HuggingFace.Redirect.Denied -> {
                clearPending()
                _state.value = SignInState.Failed(HuggingFaceProblem.DENIED)
            }
            is HuggingFace.Redirect.Code -> {
                clearPending() // a code works only once
                if (verifier == null) return
                _state.value = SignInState.Checking
                scope.launch {
                    _state.value = try {
                        val token = client.exchange(clientId, redirect.code, verifier)
                        val name = client.whoami(token)
                        accounts.save(HuggingFaceAccount(name, token, signedIn = true))
                        SignInState.Done
                    } catch (e: HuggingFaceException) {
                        SignInState.Failed(e.problem)
                    } catch (e: Exception) {
                        SignInState.Failed(HuggingFaceProblem.ERROR)
                    }
                }
            }
        }
    }

    /** Saves a token the user pasted, after checking it with Hugging Face. */
    fun usePastedToken(token: String) {
        if (!HuggingFace.looksLikeToken(token)) {
            _state.value = SignInState.Failed(HuggingFaceProblem.WRONG_TOKEN)
            return
        }
        _state.value = SignInState.Checking
        scope.launch {
            _state.value = try {
                accounts.save(HuggingFaceAccount(client.whoami(token), token.trim(), signedIn = false))
                SignInState.Done
            } catch (e: HuggingFaceException) {
                SignInState.Failed(e.problem)
            } catch (e: Exception) {
                SignInState.Failed(HuggingFaceProblem.ERROR)
            }
        }
    }

    fun reset() {
        clearPending()
        _state.value = SignInState.Idle
    }

    private fun clearPending() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val VERIFIER = "verifier"
        const val STATE = "state"
    }
}
