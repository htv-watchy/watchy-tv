package me.watchy.tv

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** A TV sign-in code from `POST /api/device/start`. */
class DeviceCode(
    val deviceCode: String, val userCode: String, val uri: String, val uriComplete: String,
    val expiresIn: Int, val interval: Int,
)

enum class PollResult { PENDING, SLOW_DOWN, EXPIRED, DENIED, APPROVED, ERROR }

/**
 * The device token, encrypted with an AndroidKeyStore AES/GCM key (API 23+) and kept in
 * SharedPreferences `watchy` under `token_enc`. Never logged. If the keystore fails, the
 * token lives in memory only for this run.
 */
internal interface TokenVault {
    fun get(): String?
    fun set(token: String?)
}

internal class TokenStore(private val prefs: SharedPreferences, private val prefKey: String = KEY) : TokenVault {
    private var cached: String? = null
    private var loaded = false

    override fun get(): String? {
        if (!loaded) {
            loaded = true
            cached = prefs.getString(prefKey, null)?.let { runCatching { decrypt(it) }.getOrNull() }
        }
        return cached
    }

    override fun set(token: String?) {
        cached = token
        loaded = true
        val enc = token?.let { runCatching { encrypt(it) }.getOrNull() }
        prefs.edit().apply { if (enc != null) putString(prefKey, enc) else remove(prefKey) }.apply()
    }

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance(STORE).apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE)
        gen.init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build())
        return gen.generateKey()
    }

    private fun encrypt(plain: String): String {
        val c = Cipher.getInstance(CIPHER)
        c.init(Cipher.ENCRYPT_MODE, key())
        val iv = c.iv
        val ct = c.doFinal(plain.toByteArray(Charsets.UTF_8))
        val out = ByteArray(1 + iv.size + ct.size)
        out[0] = iv.size.toByte()
        System.arraycopy(iv, 0, out, 1, iv.size)
        System.arraycopy(ct, 0, out, 1 + iv.size, ct.size)
        return Base64.encodeToString(out, Base64.NO_WRAP)
    }

    private fun decrypt(stored: String): String {
        val raw = Base64.decode(stored, Base64.NO_WRAP)
        val n = raw[0].toInt()
        val c = Cipher.getInstance(CIPHER)
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, raw, 1, n))
        return String(c.doFinal(raw, 1 + n, raw.size - 1 - n), Charsets.UTF_8)
    }

    companion object {
        const val KEY = "token_enc"
        const val REMOTE_KEY = "remote_key_enc"
        private const val STORE = "AndroidKeyStore"
        private const val ALIAS = "watchy.token"
        private const val CIPHER = "AES/GCM/NoPadding"
    }
}

/**
 * Sign-in v2 against watchy.zuxi.me (`AUTH_ORIGIN`): TV device flow, password with a device,
 * token refresh and sign out, plus the v1 `/auth/key` fallback for backends without v2.
 * Session prefs (`watchy`): token_enc, base, secret, username, feed_playlist, feed_guide;
 * `password` only for a v1 session that hasn't been upgraded yet; remote_key_enc (the remote
 * control key, encrypted like the token).
 */
class Auth internal constructor(
    private val http: OkHttpClient,
    private val prefs: SharedPreferences,
    private val deviceName: () -> String,
    private val tokens: TokenVault = TokenStore(prefs),
    private val remoteKeys: TokenVault = TokenStore(prefs, TokenStore.REMOTE_KEY),
) {
    private val origin get() = BuildConfig.AUTH_ORIGIN.trimEnd('/')
    private val jsonType = "application/json".toMediaType()

    val signedIn: Boolean get() {
        val ok = prefs.getString("secret", null).orEmpty().isNotEmpty() && prefs.getString("base", null).orEmpty().isNotEmpty()
        return ok && (tokens.get() != null || prefs.contains("password"))
    }

    /** The saved device token, null for v1 sessions. Never logged. */
    val token: String? get() = tokens.get()

    fun device(): JSONObject = JSONObject()
        .put("kind", "tv").put("name", deviceName()).put("platform", "androidtv").put("version", BuildConfig.VERSION_NAME)

    private class Resp(val code: Int, val json: JSONObject?) {
        val error: String? get() = json?.optString("error")?.ifEmpty { null }
    }

    /** POST JSON; IOException when the server can't be reached. */
    private suspend fun post(url: String, body: JSONObject?, bearer: String? = null): Resp = withContext(Dispatchers.IO) {
        val req = try {
            Request.Builder().url(url)
                .apply { if (bearer != null) header("Authorization", "Bearer $bearer") }
                .post((body?.toString() ?: "").toRequestBody(jsonType))
                .build()
        } catch (e: IllegalArgumentException) { throw IOException("bad auth URL") }
        http.newCall(req).execute().use { r ->
            Resp(r.code, runCatching { JSONObject(r.body?.string().orEmpty()) }.getOrNull())
        }
    }

    /** Starts a TV sign-in. ApiException on network errors, 5xx and 429. */
    suspend fun deviceStart(): DeviceCode {
        val r = try { post("$origin/api/device/start", JSONObject().put("device", device())) }
                catch (e: IOException) { throw ApiException("Can't reach Watchy") }
        val j = r.json
        if (r.code != 200 || j == null || j.optString("device_code").isEmpty()) throw ApiException(r.error ?: "Sign-in unavailable (${r.code})")
        return DeviceCode(
            j.getString("device_code"), j.optString("user_code"),
            j.optString("verification_uri").ifEmpty { "$origin/link" },
            j.optString("verification_uri_complete").ifEmpty { j.optString("verification_uri").ifEmpty { "$origin/link" } },
            j.optInt("expires_in", 600), j.optInt("interval", 5).coerceAtLeast(1),
        )
    }

    /** One poll. APPROVED means the session is saved. */
    suspend fun devicePoll(deviceCode: String): PollResult {
        val r = try { post("$origin/api/device/poll", JSONObject().put("device_code", deviceCode)) }
                catch (e: IOException) { return PollResult.ERROR }
        return when (r.code) {
            200 -> try { save(r.json, null); PollResult.APPROVED } catch (e: ApiException) { PollResult.DENIED }
            202 -> PollResult.PENDING
            429 -> PollResult.SLOW_DOWN
            410 -> if (r.error == "denied") PollResult.DENIED else PollResult.EXPIRED
            else -> PollResult.ERROR
        }
    }

    /**
     * Password sign-in with a device (the password form). Throws AuthException on 401,
     * ApiException (server message) otherwise. A backend without v2 (404) uses v1.
     */
    suspend fun password(user: String, pass: String) {
        val body = JSONObject().put("username", user).put("password", pass).put("device", device())
        val r = try { post("$origin/api/password", body) } catch (e: IOException) { throw ApiException("Can't reach Watchy. Check your internet connection.") }
        when {
            r.code == 200 -> save(r.json, user)
            r.code == 401 -> throw AuthException(r.error ?: "Wrong username or password")
            r.code == 404 -> loginV1(user, pass)
            else -> throw ApiException(r.error ?: "Sign-in failed (${r.code})")
        }
    }

    /**
     * Re-checks the session (every launch, and when the stream host answers 401/403 or the
     * playlist 404). AuthException: signed out (session cleared). ApiException: offline or
     * server error, keep the saved base and secret.
     */
    suspend fun refresh() {
        val token = tokens.get()
        if (token != null) {
            val r = try { post("$origin/api/refresh", JSONObject().put("device", device()), token) }
                    catch (e: IOException) { throw ApiException("Can't reach Watchy") }
            when {
                r.code == 401 -> { clear(); throw AuthException("Signed out") }
                r.code == 200 -> save(r.json, null)
                else -> throw ApiException("Watchy server error ${r.code}")
            }
            return
        }
        val pass = prefs.getString("password", null) ?: run { clear(); throw AuthException("Signed out") }
        val user = prefs.getString("username", null).orEmpty()
        // In-place upgrade: a v1 password and no token. Trade it for a token once.
        val r = try { post("$origin/api/password", JSONObject().put("username", user).put("password", pass).put("device", device())) }
                catch (e: IOException) { null }
        when {
            r != null && r.code == 200 && r.json?.optString("token").orEmpty().isNotEmpty() -> save(r.json, user)
            r != null && r.code == 401 -> { clear(); throw AuthException("Invalid username or password.") }
            else -> loginV1(user, pass) // v2 not deployed or unreachable: the old path, unchanged
        }
    }

    /** v1: `POST {AUTH_URL}` with the password; keeps the password for later re-logins. */
    private suspend fun loginV1(user: String, pass: String) {
        val r = try { post(BuildConfig.AUTH_URL, JSONObject().put("username", user).put("password", pass)) }
                catch (e: IOException) { throw ApiException("Can't reach Watchy") }
        when {
            r.code == 401 -> { clear(); throw AuthException(r.error ?: "Wrong username or password") }
            r.code != 200 -> throw ApiException(r.error ?: "Sign-in failed (${r.code})")
        }
        val sec = r.json?.optString("secret").orEmpty().trim('/')
        val base = r.json?.optString("base").orEmpty().ifEmpty { prefs.getString("base", null).orEmpty() }.trimEnd('/')
        if (sec.isEmpty() || base.isEmpty()) throw ApiException("Server did not return a key")
        prefs.edit().putString("username", user).putString("password", pass)
            .putString("secret", sec).putString("base", base)
            .remove("feed_playlist").remove("feed_guide").apply()
    }

    /** Stores an app success body or a refresh body. Never stores the password. */
    private fun save(json: JSONObject?, user: String?) {
        val j = json ?: throw ApiException("Server did not return a key")
        val sec = j.optString("secret").trim('/')
        val base = j.optString("base").trimEnd('/')
        if (sec.isEmpty() || base.isEmpty()) throw ApiException("Server did not return a key")
        j.optString("token").ifEmpty { null }?.let { tokens.set(it) }
        val feeds = j.optJSONObject("feeds")
        val name = j.optString("username").ifEmpty { user ?: prefs.getString("username", null).orEmpty() }
        prefs.edit().apply {
            putString("secret", sec).putString("base", base).putString("username", name)
            feeds?.optString("playlist")?.ifEmpty { null }?.let { putString("feed_playlist", it) } ?: remove("feed_playlist")
            feeds?.optString("guide")?.ifEmpty { null }?.let { putString("feed_guide", it) } ?: remove("feed_guide")
            if (tokens.get() != null) remove("password")
        }.apply()
    }

    /**
     * The account's remote-control key (`GET /api/remote/key`). 200: saved (encrypted) and
     * returned. 401: signed out (session cleared), AuthException. No token, network error,
     * other status or bad body: ApiException. Never logs the key.
     */
    suspend fun remoteKey(): RemoteCreds = withContext(Dispatchers.IO) {
        val token = tokens.get() ?: throw ApiException("Not signed in")
        val req = try {
            Request.Builder().url("$origin/api/remote/key").header("Authorization", "Bearer $token").get().build()
        } catch (e: IllegalArgumentException) { throw ApiException("Bad auth URL") }
        val (code, body) = try {
            http.newCall(req).execute().use { r -> r.code to r.body?.string().orEmpty() }
        } catch (e: IOException) { throw ApiException("Can't reach Watchy") }
        when (code) {
            200 -> {}
            401 -> { clear(); throw AuthException("Signed out") }
            else -> throw ApiException("Watchy server error $code")
        }
        val json = runCatching { JSONObject(body) }.getOrNull()
        val creds = json?.let { parseRemoteKey(it) } ?: throw ApiException("Server did not return a remote key")
        remoteKeys.set(JSONObject().put("key", RemoteCrypto.b64url(creds.key))
            .put("key_id", creds.keyId).put("device_id", creds.deviceId).toString())
        creds
    }

    /** The last saved remote key, or null. */
    fun savedRemoteKey(): RemoteCreds? =
        remoteKeys.get()?.let { runCatching { JSONObject(it) }.getOrNull() }?.let { parseRemoteKey(it) }

    /** {"key": b64url of 32 bytes, "key_id", "device_id"}; null when anything is missing or wrong. */
    private fun parseRemoteKey(j: JSONObject): RemoteCreds? {
        val key = runCatching { RemoteCrypto.unb64url(j.optString("key")) }.getOrNull() ?: return null
        val keyId = j.optString("key_id")
        val deviceId = j.optString("device_id")
        if (key.size != 32 || keyId.isEmpty() || deviceId.isEmpty()) return null
        return RemoteCreds(key, keyId, deviceId)
    }

    /** Sign out from the rail: tell the server (best effort), then forget the session. */
    fun signOut() {
        val token = tokens.get()
        if (token != null) {
            val req = runCatching {
                Request.Builder().url("$origin/api/signout").header("Authorization", "Bearer $token")
                    .post("".toRequestBody(jsonType)).build()
            }.getOrNull()
            req?.let { http.newCall(it).enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {}
                override fun onResponse(call: Call, response: Response) { response.close() }
            }) }
        }
        clear()
    }

    /** Forgets token, remote key, base, secret, feeds, any v1 password and the synced account cache. Keeps the username and settings. */
    fun clear() {
        tokens.set(null)
        remoteKeys.set(null)
        prefs.edit().remove(TokenStore.KEY).remove(TokenStore.REMOTE_KEY).remove("base").remove("secret")
            .remove("feed_playlist").remove("feed_guide").remove("password").apply()
        Account.clear(prefs)
    }

    companion object {
        /** `Settings.Global.DEVICE_NAME` ("device_name", API 25 constant) if set, else the model. */
        fun deviceName(ctx: Context): String =
            runCatching { Settings.Global.getString(ctx.contentResolver, "device_name") }.getOrNull()?.trim()?.ifEmpty { null }
                ?: Build.MODEL
    }
}
