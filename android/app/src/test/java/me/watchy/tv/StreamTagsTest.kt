package me.watchy.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StreamTagsTest {
    private fun ch(provider: String, game: String = "CAR @ EDM") =
        Channel("htv-1", 1, if (provider == "Main feed") game else "$game · $provider", game, provider, "CAR", "EDM")

    @Test fun tagsFollowHtvFeedSuffix() {
        assertEquals(listOf("HOME"), StreamTags.tags(ch("SN West")))
        assertEquals(listOf("AWAY"), StreamTags.tags(ch("ESPN+ (away feed)")))
        assertEquals(listOf("FR"), StreamTags.tags(ch("TVA Sports (french)")))
        assertEquals(listOf("CS"), StreamTags.tags(ch("Nova Sport 2 (czech)")))
        assertEquals(emptyList<String>(), StreamTags.tags(ch("TSN (national feed)")))
        assertEquals(emptyList<String>(), StreamTags.tags(ch("Main feed")))
    }

    @Test fun frenchHomeFeedShowsBoth() {
        assertEquals(listOf("HOME", "FR"), StreamTags.tags(ch("TVA Sports", "MTL @ TOR"), role = "french"))
        assertEquals(listOf("AWAY", "FR"), StreamTags.tags(ch("RDS (away feed)", "MTL @ TOR"), role = "french"))
    }

    @Test fun broadcasterDropsSuffix() {
        assertEquals("ESPN+", ch("ESPN+ (away feed)").broadcaster)
        assertEquals("SN West", ch("SN West").broadcaster)
        assertEquals("FR", BroadcastPicker.roleLabel(ch("TVA Sports (french)")))
        assertNull(BroadcastPicker.roleLabel(ch("TSN (national feed)")))
        assertEquals("away", StreamTags.spoken(ch("ESPN+ (away feed)")))
    }
}
