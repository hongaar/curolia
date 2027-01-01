package com.curolia.app.ui.whatsnew

import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WhatsNewTest {
    private fun map(id: String) = FeedMap(id, id, null, null, null, Instant.EPOCH, "@anna", 0, "/anna/$id")

    @Test
    fun readsTheFeedRows() {
        val maps = parseFeedMaps(
            """[{"map_id":"m1","name":"Italy 2026","slug":"italy-2026","description":" ","cover_url":null,
            "icon_emoji":"🍝","updated_at":"2026-12-30T10:00:00+00:00","visited_at":null,
            "owner_profile_slug":"anna","owner_display_name":null,"owner_avatar_url":null,
            "owner_gravatar_hash":null,"pin_count":12}]""",
        )
        assertEquals(
            listOf(FeedMap("m1", "Italy 2026", null, null, "🍝", Instant.parse("2026-12-30T10:00:00Z"), "@anna", 12, "/anna/italy-2026")),
            maps,
        )
    }

    @Test
    fun readsTheNews() {
        val news = parseNews("""[{"id":"n1","published_on":"2026-12-28","description":"A new logo.","image_url":null}]""")
        assertEquals(listOf(NewsEntry("n1", LocalDate.of(2026, 12, 28), "A new logo.", null)), news)
    }

    @Test
    fun mixesFollowedAndOtherMapsInTurn() {
        val mixed = mixFeedMaps(listOf(map("a"), map("b")), listOf(map("x"), map("a"), map("y")))
        assertEquals(listOf("a", "x", "b", "y"), mixed.map { it.id })
    }

    @Test
    fun stopsAtTheLimit() {
        val mixed = mixFeedMaps(listOf(map("a"), map("b")), listOf(map("x"), map("y")), limit = 3)
        assertEquals(listOf("a", "x", "b"), mixed.map { it.id })
    }

    @Test
    fun countsPinsInWords() {
        assertEquals(listOf("No pins", "1 pin", "12 pins"), listOf(0, 1, 12).map(::pinCount))
    }
}
