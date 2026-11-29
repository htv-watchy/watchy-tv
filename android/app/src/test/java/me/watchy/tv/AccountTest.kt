package me.watchy.tv

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class AccountTest {
    @Test fun toneMatchesWebHash() {
        // Expected values from watchy-web avatarTone (Math.imul(h, 31) + code >>> 0, % 6).
        assertEquals(3, Account.toneIndex("marcus"))
        assertEquals(0, Account.toneIndex("alice"))
        assertEquals(1, Account.toneIndex("bob"))
        assertEquals(0, Account.toneIndex("a-very-long-username-that-overflows"))
        assertEquals(5, Account.toneIndex("é"))
        assertEquals(0xFF7A3FC2.toInt(), Account.avatarTone("bob"))
    }

    @Test fun nameAndLetter() {
        val none = Profile(null, Avatar.Letter)
        assertEquals("alice", Account.nameOf("alice", none))
        assertEquals("A", Account.avatarLetter("alice", none))
        val named = Profile("zoë K", Avatar.Letter)
        assertEquals("zoë K", Account.nameOf("alice", named))
        assertEquals("Z", Account.avatarLetter("alice", named))
        assertEquals("?", Account.avatarLetter("", none))
    }

    @Test fun parsesProfile() {
        val p = Account.parseProfile(JSONObject("""{"display_name":"  Marcus ","avatar":{"kind":"icon","icon":"hockey"}}"""))
        assertEquals(Profile("Marcus", Avatar.Icon("hockey")), p)
        assertEquals(Avatar.Image("/api/me/avatar?v=0123456789abcdef"),
            Account.parseAvatar(JSONObject("""{"kind":"image","url":"/api/me/avatar?v=0123456789abcdef"}""")))
        // Not on the list, or an outside URL: the letter.
        assertEquals(Avatar.Letter, Account.parseAvatar(JSONObject("""{"kind":"icon","icon":"skull"}""")))
        assertEquals(Avatar.Letter, Account.parseAvatar(JSONObject("""{"kind":"image","url":"https://evil.example/x.png"}""")))
        assertEquals(Profile.DEFAULT, Account.parseProfile(JSONObject("""{"display_name":null}""")))
        assertEquals(p, Account.parseProfile(Account.toJson(p)))
    }

    @Test fun parsesPrefsWithDefaults() {
        assertEquals(Prefs(), Account.parsePrefs(JSONObject("{}")))
        val q = Account.parsePrefs(JSONObject("""{"autoplay":false,"start_muted":true,"auto_switch":false,"preferred_feed":"away",
            "time_format":"24h","start_view":"guide","favourite_teams":["tor","MTL","TOR"]}"""))
        assertEquals(Prefs(false, true, false, "away", "24h", "guide", listOf("TOR", "MTL")), q)
        assertTrue(q.hour24)
        // Bad values fall back to the defaults.
        val bad = Account.parsePrefs(JSONObject("""{"autoplay":"yes","preferred_feed":"best","time_format":"am","start_view":"x"}"""))
        assertEquals(Prefs(), bad)
        assertEquals(q, Account.parsePrefs(Account.toJson(q)))
    }

    private fun game(title: String, away: String, home: String, vararg providers: String) =
        Game(title, providers.mapIndexed { i, p -> Channel("$title$i", i, title, "$away @ $home", p, away, home) }, null, null, true, null)

    @Test fun favouritesFirstKeepOrder() {
        val a = game("a", "BOS", "NYR", "x"); val b = game("b", "TOR", "MTL", "x"); val c = game("c", "EDM", "TOR", "x"); val d = game("d", "CGY", "VAN", "x")
        val teams = { g: Game -> listOf(g.away, g.home) }
        assertEquals(listOf(a, b, c, d), Account.favouriteFirst(listOf(a, b, c, d), teams, emptyList()))
        assertEquals(listOf(b, c, a, d), Account.favouriteFirst(listOf(a, b, c, d), teams, listOf("TOR")))
    }

    @Test fun pickFeedFollowsPreferredSide() {
        val g = game("g", "TOR", "MTL", "MTL Home", "TOR Away", "National")
        assertEquals("MTL Home", Account.pickFeed(g, "any").provider)
        assertEquals("MTL Home", Account.pickFeed(g, "home").provider)
        assertEquals("TOR Away", Account.pickFeed(g, "away").provider)
        val onlyNational = game("n", "TOR", "MTL", "National")
        assertEquals("National", Account.pickFeed(onlyNational, "away").provider)
    }

    @Test fun timeFormat() {
        val ms = Calendar.getInstance().apply { set(2026, 10, 29, 19, 5, 0) }.timeInMillis
        assertEquals("19:05", fmtTime(ms, hour24 = true))
        assertFalse(fmtTime(ms, hour24 = false).startsWith("19"))
        assertTrue(fmtTime(ms, hour24 = false).startsWith("7:05"))
    }
}
