package me.watchy.tv

import android.content.SharedPreferences
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

private const val BASE = "https://tv.example"
private const val SECRET = "TESTSECRET"
private const val TOKEN = "wdt_test_token"

private const val APPROVED_JSON = """{"token":"wdt_test_token","base":"https://tv.example","secret":"TESTSECRET","username":"alice","feeds":{"playlist":"https://tv.example/TESTSECRET/playlist.m3u","guide":"https://tv.example/TESTSECRET/guide.xml"}}"""

private fun api(path: String) = BuildConfig.AUTH_ORIGIN.trimEnd('/') + path

/** A canned server reply. offline = the connection fails before any reply. */
private class Canned(val code: Int, val json: String = "", val offline: Boolean = false)

/** Fake watchy.zuxi.me: answers by exact URL, records every request in order. */
private class FakeServer : Interceptor {
    val routes = HashMap<String, Canned>()
    private val received = LinkedBlockingQueue<Request>()

    override fun intercept(chain: Interceptor.Chain): Response {
        val req = chain.request()
        received.put(req)
        val c = routes[req.url.toString()] ?: Canned(404, "{}")
        if (c.offline) throw IOException("offline")
        return Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(c.code).message("test")
            .body(c.json.toResponseBody("application/json".toMediaType())).build()
    }

    /** The next request the app sent. Waits for async calls (sign out) up to 5 s. */
    fun pollNow(): Request? = received.poll()

    fun next(): Request = received.poll(5, TimeUnit.SECONDS) ?: throw AssertionError("no request was sent")
}

private fun FakeServer.on(url: String, code: Int, json: String = "") {
    routes[url] = Canned(code, json)
}

/** In-memory SharedPreferences: writes are applied immediately. */
private class FakePrefs : SharedPreferences {
    val values = HashMap<String, Any?>()

    override fun getAll(): MutableMap<String, *> = HashMap(values)
    override fun getString(key: String?, defValue: String?): String? = (values[key] as? String) ?: defValue
    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? = defValues
    override fun getInt(key: String?, defValue: Int): Int = defValue
    override fun getLong(key: String?, defValue: Long): Long = defValue
    override fun getFloat(key: String?, defValue: Float): Float = defValue
    override fun getBoolean(key: String?, defValue: Boolean): Boolean = defValue
    override fun contains(key: String?): Boolean = values.containsKey(key)
    override fun edit(): SharedPreferences.Editor = Editor()
    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

    private inner class Editor : SharedPreferences.Editor {
        override fun putString(key: String?, value: String?): SharedPreferences.Editor = also { values[key!!] = value }
        override fun putStringSet(key: String?, v: MutableSet<String>?): SharedPreferences.Editor = also { values[key!!] = v }
        override fun putInt(key: String?, value: Int): SharedPreferences.Editor = also { values[key!!] = value }
        override fun putLong(key: String?, value: Long): SharedPreferences.Editor = also { values[key!!] = value }
        override fun putFloat(key: String?, value: Float): SharedPreferences.Editor = also { values[key!!] = value }
        override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor = also { values[key!!] = value }
        override fun remove(key: String?): SharedPreferences.Editor = also { values.remove(key) }
        override fun clear(): SharedPreferences.Editor = also { values.clear() }
        override fun commit(): Boolean = true
        override fun apply() {}
    }
}

/** Token store double: keeps the token in memory, no Keystore on the JVM. */
private class FakeTokens(var value: String? = null) : TokenVault {
    override fun get(): String? = value
    override fun set(token: String?) { value = token }
}

private class Harness(
    val server: FakeServer = FakeServer(),
    val prefs: FakePrefs = FakePrefs(),
    val tokens: FakeTokens = FakeTokens(),
    val remoteKeys: FakeTokens = FakeTokens(),
) {
    val auth = Auth(OkHttpClient.Builder().addInterceptor(server).build(), prefs, { "Test device" }, tokens, remoteKeys)

    /** A signed-in v2 session: token, base, secret and feeds. */
    fun signedInSession() {
        tokens.value = TOKEN
        prefs.edit().putString("username", "alice").putString("base", BASE).putString("secret", SECRET)
            .putString("feed_playlist", "$BASE/$SECRET/playlist.m3u")
            .putString("feed_guide", "$BASE/$SECRET/guide.xml").apply()
    }

    /** A v1 session with a saved password and no token yet. */
    fun v1Session() {
        prefs.edit().putString("username", "alice").putString("password", "old-pass")
            .putString("base", BASE).putString("secret", SECRET).apply()
    }
}

private fun Request.bodyText(): String {
    val b = body ?: return ""
    val buf = Buffer()
    b.writeTo(buf)
    return buf.readUtf8()
}

private inline fun <reified T : Throwable> assertThrowsType(block: () -> Unit): T {
    try {
        block()
    } catch (e: Throwable) {
        if (e is T) return e
        throw e
    }
    throw AssertionError("expected ${T::class.java.simpleName}")
}

class AuthTest {
    @Test fun AUTH01_devicePoll202_returnsPending() {
        val h = Harness()
        h.server.on(api("/api/device/poll"), 202, "{}")
        assertEquals(PollResult.PENDING, runBlocking { h.auth.devicePoll("dc_1") })
    }

    @Test fun AUTH02_devicePoll429_returnsSlowDown() {
        val h = Harness()
        h.server.on(api("/api/device/poll"), 429, """{"error":"slow_down"}""")
        assertEquals(PollResult.SLOW_DOWN, runBlocking { h.auth.devicePoll("dc_1") })
    }

    @Test fun AUTH03_devicePoll410Expired_returnsExpired() {
        val h = Harness()
        h.server.on(api("/api/device/poll"), 410, """{"error":"expired_token"}""")
        assertEquals(PollResult.EXPIRED, runBlocking { h.auth.devicePoll("dc_1") })
    }

    @Test fun AUTH04_devicePoll410Denied_returnsDenied() {
        val h = Harness()
        h.server.on(api("/api/device/poll"), 410, """{"error":"denied"}""")
        assertEquals(PollResult.DENIED, runBlocking { h.auth.devicePoll("dc_1") })
    }

    @Test fun AUTH05_devicePoll200_approvedSavesSessionWithoutPassword() {
        val h = Harness()
        h.prefs.edit().putString("password", "old-v1-pass").apply()
        h.server.on(api("/api/device/poll"), 200, APPROVED_JSON)

        assertEquals(PollResult.APPROVED, runBlocking { h.auth.devicePoll("dc_1") })

        assertEquals(TOKEN, h.tokens.get())
        assertEquals(BASE, h.prefs.getString("base", null))
        assertEquals(SECRET, h.prefs.getString("secret", null))
        assertEquals("$BASE/$SECRET/playlist.m3u", h.prefs.getString("feed_playlist", null))
        assertEquals("$BASE/$SECRET/guide.xml", h.prefs.getString("feed_guide", null))
        assertFalse(h.prefs.contains("password"))
        assertTrue(h.auth.signedIn)
    }

    @Test fun AUTH06_refresh401_clearsTheSession() {
        val h = Harness()
        h.signedInSession()
        h.server.on(api("/api/refresh"), 401, """{"error":"invalid_token"}""")

        assertThrowsType<AuthException> { runBlocking { h.auth.refresh() } }

        assertNull(h.tokens.get())
        assertNull(h.prefs.getString("base", null))
        assertNull(h.prefs.getString("secret", null))
        assertNull(h.prefs.getString("feed_playlist", null))
        assertNull(h.prefs.getString("feed_guide", null))
        assertFalse(h.auth.signedIn)
    }

    @Test fun AUTH07_refreshNetworkErrorOrServer500_keepsBaseAndSecret() {
        val replies = listOf(Canned(200, offline = true), Canned(500, """{"error":"boom"}"""))
        for (reply in replies) {
            val h = Harness()
            h.signedInSession()
            h.server.routes[api("/api/refresh")] = reply

            assertThrowsType<ApiException> { runBlocking { h.auth.refresh() } }

            assertEquals(BASE, h.prefs.getString("base", null))
            assertEquals(SECRET, h.prefs.getString("secret", null))
            assertEquals(TOKEN, h.tokens.get())
        }
    }

    @Test fun AUTH08_v1PasswordWithoutToken_upgradesToTokenAndDeletesPassword() {
        val h = Harness()
        h.v1Session()
        h.server.on(api("/api/password"), 200, APPROVED_JSON)

        runBlocking { h.auth.refresh() }

        assertEquals("/api/password", h.server.next().url.encodedPath)
        assertEquals(TOKEN, h.tokens.get())
        assertFalse(h.prefs.contains("password"))
        assertTrue(h.auth.signedIn)
    }

    @Test fun AUTH09_passwordEndpoint404_fallsBackToV1AndKeepsWorking() {
        val h = Harness()
        h.v1Session()
        h.server.on(api("/api/password"), 404)
        h.server.on(BuildConfig.AUTH_URL, 200, """{"base":"$BASE/","secret":"/$SECRET/"}""")

        runBlocking { h.auth.refresh() }

        assertEquals("/api/password", h.server.next().url.encodedPath)
        assertEquals(BuildConfig.AUTH_URL, h.server.next().url.toString())
        assertEquals(SECRET, h.prefs.getString("secret", null))
        assertEquals(BASE, h.prefs.getString("base", null))
        assertNull(h.tokens.get())
        assertTrue(h.auth.signedIn)
    }

    @Test fun AUTH10_signOutClearsSessionEvenWhenServerCallFails() {
        val h = Harness()
        h.signedInSession()
        h.prefs.edit().putString("password", "old-v1-pass").apply()
        h.server.routes[api("/api/signout")] = Canned(200, offline = true)

        h.auth.signOut()

        assertEquals("/api/signout", h.server.next().url.encodedPath)
        assertNull(h.tokens.get())
        assertNull(h.prefs.getString("base", null))
        assertNull(h.prefs.getString("secret", null))
        assertNull(h.prefs.getString("feed_playlist", null))
        assertNull(h.prefs.getString("feed_guide", null))
        assertNull(h.prefs.getString("password", null))
        assertFalse(h.auth.signedIn)
    }

    @Test fun AUTH11_requestsCarryBearerTokenAndNeverPutItInUrlOrBody() {
        val h = Harness()
        h.signedInSession()
        h.server.on(api("/api/refresh"), 200, APPROVED_JSON)
        h.server.on(api("/api/signout"), 204)

        runBlocking { h.auth.refresh() }
        val refresh = h.server.next()
        assertEquals("Bearer $TOKEN", refresh.header("Authorization"))
        assertFalse(refresh.url.toString().contains(TOKEN))
        assertFalse(refresh.bodyText().contains(TOKEN))

        h.auth.signOut()
        val signout = h.server.next()
        assertEquals("Bearer $TOKEN", signout.header("Authorization"))
        assertFalse(signout.url.toString().contains(TOKEN))
        assertFalse(signout.bodyText().contains(TOKEN))
    }

    @Test fun AUTH12_streamCredentialRule_stream404NeverTriggersReauthOrSignOut() {
        assertFalse(isCredentialError(404))
        assertTrue(isCredentialError(401))
        assertTrue(isCredentialError(403))
        assertFalse(isCredentialError(null))
    }

    @Test fun AUTH13_remoteKey200_returnsDecodedCredsAndSendsBearerGet() {
        val h = Harness()
        h.signedInSession()
        val key = ByteArray(32) { (it + 1).toByte() }
        val b64 = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(key)
        h.server.on(api("/api/remote/key"), 200, """{"key":"$b64","key_id":"rk_abcd1234","device_id":"dev_tv1"}""")

        val creds = runBlocking { h.auth.remoteKey() }

        assertTrue(key.contentEquals(creds.key))
        assertEquals(32, creds.key.size)
        assertEquals("rk_abcd1234", creds.keyId)
        assertEquals("dev_tv1", creds.deviceId)
        val req = h.server.next()
        assertEquals("GET", req.method)
        assertEquals(api("/api/remote/key"), req.url.toString())
        assertEquals("Bearer $TOKEN", req.header("Authorization"))
        assertTrue(key.contentEquals(h.auth.savedRemoteKey()!!.key))
    }

    @Test fun AUTH14_remoteKey401_throwsAuthExceptionAndClearsSession() {
        val h = Harness()
        h.signedInSession()
        h.remoteKeys.value = """{"key":"x","key_id":"k","device_id":"d"}"""
        h.server.on(api("/api/remote/key"), 401, """{"error":"invalid_token"}""")

        assertThrowsType<AuthException> { runBlocking { h.auth.remoteKey() } }

        assertNull(h.tokens.get())
        assertNull(h.remoteKeys.get())
        assertNull(h.prefs.getString("secret", null))
        assertFalse(h.auth.signedIn)
    }

    @Test fun AUTH15_remoteKeyWithoutTokenOrOn500_throwsApiException() {
        val v1 = Harness()
        v1.v1Session()
        assertThrowsType<ApiException> { runBlocking { v1.auth.remoteKey() } }
        assertNull(v1.server.pollNow())

        val h = Harness()
        h.signedInSession()
        h.server.on(api("/api/remote/key"), 500, """{"error":"boom"}""")
        assertThrowsType<ApiException> { runBlocking { h.auth.remoteKey() } }
        assertEquals(TOKEN, h.tokens.get())
        assertNull(h.auth.savedRemoteKey())
    }
}
