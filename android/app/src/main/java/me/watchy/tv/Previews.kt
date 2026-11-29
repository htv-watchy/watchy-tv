package me.watchy.tv

import org.json.JSONObject
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * A game description from the key backend (`GET {AUTH_ORIGIN}/api/previews`, spec
 * `watchy/docs/game-previews.md`). Line 1 is [matchup] plus the local start time; the
 * streaks and player notes are only there when the server found something notable.
 */
data class Preview(
    val away: String, val home: String, val start: Long, val matchup: String,
    val teamStreaks: String?, val playerNotes: String?,
)

object Previews {
    /** The preview for a game: same away and home codes, start closest to the game's (or now). */
    fun match(list: List<Preview>, away: String?, home: String?, start: Long?, now: Long = System.currentTimeMillis()): Preview? {
        if (away == null || home == null) return null
        val at = start ?: now
        return list.filter { it.away.equals(away, true) && it.home.equals(home, true) }
            .minByOrNull { kotlin.math.abs(it.start - at) }
    }

    /** "Edmonton Oilers at Seattle Kraken · Climate Pledge Arena, Seattle · 7:00 PM" */
    fun line1(p: Preview, time: (Long) -> String = { fmtTime(it) }): String = "${p.matchup} · ${time(p.start)}"

    /** Team streaks and player notes as one paragraph, or null when there are neither. */
    fun body(p: Preview): String? =
        listOfNotNull(p.teamStreaks?.trim()?.ifEmpty { null }, p.playerNotes?.trim()?.ifEmpty { null })
            .joinToString(" ").ifEmpty { null }

    /** `{"previews":[…]}`; malformed entries are skipped, a bad body is an empty list. */
    fun parse(json: String): List<Preview> {
        val arr = runCatching { JSONObject(json).optJSONArray("previews") }.getOrNull() ?: return emptyList()
        val out = mutableListOf<Preview>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            fun str(k: String): String? = if (o.isNull(k)) null else o.optString(k).trim().ifEmpty { null }
            val away = str("away") ?: continue
            val home = str("home") ?: continue
            val matchup = str("matchup") ?: continue
            val start = str("start")?.let(::parseIso) ?: continue
            out += Preview(away, home, start, matchup, str("team_streaks"), str("player_notes"))
        }
        return out
    }

    /** "2026-11-29T03:00:00.000Z" (millis optional) -> epoch ms. */
    fun parseIso(s: String): Long? {
        for (f in listOf("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", "yyyy-MM-dd'T'HH:mm:ss'Z'")) {
            val fmt = SimpleDateFormat(f, Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC"); isLenient = false }
            try { return fmt.parse(s)?.time } catch (e: ParseException) {}
        }
        return null
    }
}
