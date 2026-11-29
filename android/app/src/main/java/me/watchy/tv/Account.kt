package me.watchy.tv

import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.text.BreakIterator
import java.util.Locale

/**
 * The account's synced profile and preferences from the key backend
 * (watchy `docs/pi-auth-service.md` → Profile, avatar and preferences). Read-only on TV:
 * `GET {AUTH_ORIGIN}/api/me/profile` and `/api/me/prefs` with the device token on launch,
 * sign-in and return to the foreground (MainActivity.onStart). The last answers are cached in
 * the `watchy` prefs (`me_profile`, `me_prefs`) for first paint and offline. 401 = signed out;
 * anything else keeps the cache. Twin of watchy-web `src/lib/profile.ts` + `prefs.ts`.
 */
sealed class Avatar {
    data object Letter : Avatar()
    data class Icon(val name: String) : Avatar()
    /** [url] is a path on the backend (`/api/me/avatar?v=<16 hex>`); it changes with the image. */
    data class Image(val url: String) : Avatar()
}

data class Profile(val displayName: String?, val avatar: Avatar) {
    companion object {
        val DEFAULT = Profile(null, Avatar.Letter)
    }
}

data class Prefs(
    val autoplay: Boolean = true,
    val startMuted: Boolean = false,
    val autoSwitch: Boolean = true,
    /** `any`, `home` or `away`. */
    val preferredFeed: String = "any",
    /** `12h` or `24h`. */
    val timeFormat: String = "12h",
    /** `home`, `schedule` or `guide`. */
    val startView: String = "home",
    val favouriteTeams: List<String> = emptyList(),
) {
    val hour24 get() = timeFormat == "24h"
}

object Account {
    val ICONS = listOf("hockey", "trophy", "star", "lightning", "fire", "snowflake", "rocket", "crown",
        "ghost", "cat", "dog", "bird", "smiley", "popcorn", "game-controller", "heart")

    /** White text is at least 4.5:1 on each (same order as watchy-web `AVATAR_TONES`). */
    val TONES = listOf(0xFF0B6BC4.toInt(), 0xFF7A3FC2.toInt(), 0xFFB3261E.toInt(), 0xFF0A7A5A.toInt(), 0xFFA34A00.toInt(), 0xFF3D5A80.toInt())

    private const val K_PROFILE = "me_profile"
    private const val K_PREFS = "me_prefs"
    private val AVATAR_URL = Regex("^/api/me/avatar\\?v=[0-9a-f]{16}$")
    private val FEEDS = setOf("any", "home", "away")
    private val TIMES = setOf("12h", "24h")
    private val VIEWS = setOf("home", "schedule", "guide")

    @Volatile var profile: Profile = Profile.DEFAULT
        private set
    @Volatile var prefs: Prefs = Prefs()
        private set

    /** Loads the cached answers (called once from [Api]'s constructor). */
    fun load(sp: SharedPreferences) {
        profile = runCatching { sp.getString(K_PROFILE, null)?.let { parseProfile(JSONObject(it)) } }.getOrNull() ?: Profile.DEFAULT
        prefs = runCatching { sp.getString(K_PREFS, null)?.let { parsePrefs(JSONObject(it)) } }.getOrNull() ?: Prefs()
    }

    /** Forgets the cached account (sign-out). */
    fun clear(sp: SharedPreferences) {
        profile = Profile.DEFAULT
        prefs = Prefs()
        sp.edit().remove(K_PROFILE).remove(K_PREFS).apply()
    }

    /**
     * Fetches both. True when anything changed. 401 on either: [AuthException] (the caller signs
     * out). No token, offline, other status or a bad body: keeps the cache, false.
     */
    suspend fun sync(http: OkHttpClient, origin: String, token: String?, sp: SharedPreferences): Boolean = withContext(Dispatchers.IO) {
        if (token == null) return@withContext false
        val o = origin.trimEnd('/')
        val p = get(http, "$o/api/me/profile", token)?.let { runCatching { parseProfile(it) }.getOrNull() }
        val q = get(http, "$o/api/me/prefs", token)?.let { runCatching { parsePrefs(it) }.getOrNull() }
        var changed = false
        if (p != null && p != profile) { profile = p; changed = true; sp.edit().putString(K_PROFILE, toJson(p).toString()).apply() }
        if (q != null && q != prefs) { prefs = q; changed = true; sp.edit().putString(K_PREFS, toJson(q).toString()).apply() }
        changed
    }

    private fun get(http: OkHttpClient, url: String, token: String): JSONObject? {
        val req = try { Request.Builder().url(url).header("Authorization", "Bearer $token").header("Accept", "application/json").get().build() }
                  catch (e: IllegalArgumentException) { return null }
        return try {
            http.newCall(req).execute().use { r ->
                if (r.code == 401) throw AuthException("Signed out")
                if (!r.isSuccessful) null else runCatching { JSONObject(r.body?.string().orEmpty()) }.getOrNull()
            }
        } catch (e: IOException) { null }
    }

    // ---- parsing (same rules as watchy-web toAvatar / normalisePrefs)

    fun parseAvatar(a: JSONObject?): Avatar {
        if (a == null) return Avatar.Letter
        return when (a.optString("kind")) {
            "icon" -> a.optString("icon").takeIf { it in ICONS }?.let { Avatar.Icon(it) } ?: Avatar.Letter
            "image" -> a.optString("url").takeIf { AVATAR_URL.matches(it) }?.let { Avatar.Image(it) } ?: Avatar.Letter
            else -> Avatar.Letter
        }
    }

    fun parseProfile(j: JSONObject): Profile {
        val name = if (j.isNull("display_name")) null else j.optString("display_name").trim().ifEmpty { null }
        return Profile(name, parseAvatar(j.optJSONObject("avatar")))
    }

    fun parsePrefs(j: JSONObject): Prefs {
        val d = Prefs()
        fun bool(k: String, def: Boolean) = (j.opt(k) as? Boolean) ?: def
        fun pick(k: String, ok: Set<String>, def: String) = (j.opt(k) as? String)?.takeIf { it in ok } ?: def
        val teams = (j.opt("favourite_teams") as? JSONArray)?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.opt(it) as? String }.map { it.uppercase(Locale.US) }.filter { it.isNotEmpty() }.distinct().take(12)
        } ?: d.favouriteTeams
        return Prefs(
            autoplay = bool("autoplay", d.autoplay),
            startMuted = bool("start_muted", d.startMuted),
            autoSwitch = bool("auto_switch", d.autoSwitch),
            preferredFeed = pick("preferred_feed", FEEDS, d.preferredFeed),
            timeFormat = pick("time_format", TIMES, d.timeFormat),
            startView = pick("start_view", VIEWS, d.startView),
            favouriteTeams = teams,
        )
    }

    fun toJson(p: Profile): JSONObject = JSONObject().put("display_name", p.displayName ?: JSONObject.NULL).put("avatar", when (val a = p.avatar) {
        Avatar.Letter -> JSONObject().put("kind", "letter")
        is Avatar.Icon -> JSONObject().put("kind", "icon").put("icon", a.name)
        is Avatar.Image -> JSONObject().put("kind", "image").put("url", a.url)
    })

    fun toJson(p: Prefs): JSONObject = JSONObject()
        .put("autoplay", p.autoplay).put("start_muted", p.startMuted).put("auto_switch", p.autoSwitch)
        .put("preferred_feed", p.preferredFeed).put("time_format", p.timeFormat).put("start_view", p.startView)
        .put("favourite_teams", JSONArray(p.favouriteTeams))

    // ---- display (twins of watchy-web nameOf / avatarLetter / avatarTone)

    fun nameOf(username: String, p: Profile = profile): String = p.displayName ?: username

    /** First letter (grapheme) of the display name, else the username, upper-cased; "?" when empty. */
    fun avatarLetter(username: String, p: Profile = profile): String {
        val s = nameOf(username, p).trim()
        if (s.isEmpty()) return "?"
        val it = BreakIterator.getCharacterInstance().apply { setText(s) }
        val end = it.next().takeIf { e -> e != BreakIterator.DONE } ?: s.length
        return s.substring(0, end).uppercase(Locale.getDefault()).ifEmpty { "?" }
    }

    /** `h = h * 31 + charCode` in unsigned 32-bit, then `h % 6` (same as watchy-web `avatarTone`). */
    fun toneIndex(username: String): Int {
        var h = 0
        for (c in username) h = h * 31 + c.code
        return ((h.toLong() and 0xFFFFFFFFL) % TONES.size).toInt()
    }

    fun avatarTone(username: String): Int = TONES[toneIndex(username)]

    // ---- applying prefs

    /** Games with a favourite team first, otherwise in their order (watchy-web `favouriteFirst`). */
    fun <T> favouriteFirst(items: List<T>, teamsOf: (T) -> List<String?>, fav: List<String> = prefs.favouriteTeams): List<T> {
        if (fav.isEmpty()) return items
        val (a, b) = items.partition { t -> teamsOf(t).any { it != null && it in fav } }
        return a + b
    }

    /** The feed Watch plays: the first feed for the preferred side, else the first feed. */
    fun pickFeed(g: Game, side: String = prefs.preferredFeed): Channel {
        val want = when (side) { "home" -> Games.Role.HOME; "away" -> Games.Role.AWAY; else -> null }
        return want?.let { r -> g.feeds.firstOrNull { Games.feedRole(it) == r } } ?: g.feeds.first()
    }

    /** Short, human summary of the synced prefs that the TV uses (Settings → Account). */
    fun summary(p: Prefs = prefs): String {
        val teams = if (p.favouriteTeams.isEmpty()) "none" else p.favouriteTeams.joinToString(", ")
        val feed = when (p.preferredFeed) { "home" -> "home broadcast"; "away" -> "away broadcast"; else -> "recommended" }
        val view = if (p.startView == "guide") "Guide" else "Home"
        return "Favourite teams: $teams  ·  Times: ${if (p.hour24) "24-hour" else "12-hour"}  ·  Watch plays: $feed  ·  Opens on: $view"
    }
}
