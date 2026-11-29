package me.watchy.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormatTest {
    private val now = System.currentTimeMillis()

    @Test fun todayShowsTimeOnly() {
        assertEquals(fmtTime(now), fmtDayTime(now, now))
    }

    @Test fun otherDayShowsWeekdayFirst() {
        val later = now + 3 * 24 * 3_600_000L
        val s = fmtDayTime(later, now)
        assertNotEquals(fmtTime(later), s)
        assertTrue(s.endsWith(" " + fmtTime(later)))
    }

    @Test fun matchupUsesTeamCodes() {
        val c = Channel("x", 1, "", "CGY @ EDM", "Feed", "CGY", "EDM")
        assertEquals("CGY @ EDM", BroadcastPicker.matchup(Game("CGY @ EDM", listOf(c), null, null, true, null)))
    }

    @Test fun matchupFallsBackToTitle() {
        val c = Channel("x", 1, "", "Main event", "Feed", null, null)
        assertEquals("Main event", BroadcastPicker.matchup(Game("Main event", listOf(c), null, null, true, null)))
    }
}
