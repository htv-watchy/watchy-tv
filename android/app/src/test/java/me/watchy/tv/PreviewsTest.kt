package me.watchy.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PreviewsTest {
    private val t0 = 1_800_000_000_000L
    private fun pv(away: String, home: String, start: Long, streaks: String? = null, notes: String? = null) =
        Preview(away, home, start, "$away at $home", streaks, notes)

    private val list = listOf(
        pv("EDM", "SEA", t0 - 86_400_000, "old"),
        pv("EDM", "SEA", t0 + 600_000, "tonight"),
        pv("BOS", "TOR", t0),
    )

    @Test fun picksClosestStart() = assertEquals("tonight", Previews.match(list, "EDM", "SEA", t0)?.teamStreaks)
    @Test fun codesIgnoreCase() = assertEquals("tonight", Previews.match(list, "edm", "sea", t0)?.teamStreaks)
    @Test fun otherTeamsNoMatch() = assertNull(Previews.match(list, "SEA", "EDM", t0))
    @Test fun nullCodesNoMatch() = assertNull(Previews.match(list, null, "SEA", t0))
    @Test fun noStartUsesNow() = assertEquals("old", Previews.match(list, "EDM", "SEA", null, now = t0 - 86_000_000)?.teamStreaks)

    @Test fun bodyJoinsBoth() = assertEquals("A. B.", Previews.body(pv("A", "B", 0, "A.", "B.")))
    @Test fun bodyOneLine() = assertEquals("B.", Previews.body(pv("A", "B", 0, "  ", "B.")))
    @Test fun bodyNone() = assertNull(Previews.body(pv("A", "B", 0)))

    @Test fun line1AddsTime() = assertEquals("EDM at SEA · 7:00 PM", Previews.line1(pv("EDM", "SEA", t0)) { "7:00 PM" })

    @Test fun isoWithAndWithoutMillis() {
        assertEquals(1_795_921_200_000L, Previews.parseIso("2026-11-29T03:00:00.000Z"))
        assertEquals(1_795_921_200_000L, Previews.parseIso("2026-11-29T03:00:00Z"))
        assertNull(Previews.parseIso("tomorrow"))
    }
}
