package com.curolia.app.ui.pin

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
class PinCommentsTest {
    @Test
    fun readsTheCommentsAndWhichAreMine() {
        val rows = """[
            {"id":"a","author_user_id":"me","author_display_name":" Anna ","body":"Lovely","created_at":"2026-03-04T10:00:00+00:00"},
            {"id":"b","author_user_id":null,"author_display_name":"","body":"Where is this?","created_at":"2026-03-05T10:00:00+00:00"}
        ]"""
        assertEquals(
            listOf(
                PinComment("a", "Anna", "Lovely", "2026-03-04T10:00:00+00:00", mine = true, authorId = "me"),
                PinComment("b", "Traveler", "Where is this?", "2026-03-05T10:00:00+00:00"),
            ),
            parseComments(rows, "me"),
        )
        assertEquals(listOf(false, false), parseComments(rows, null).map { it.mine })
    }

    @Test
    fun givesWritersWithAnAccountTheirPictureAndProfile() {
        val writers = parseCommentWriters(
            """[
                {"id":"me","avatar_url":"https://example.com/anna.jpg","gravatar_hash":"abc","slug":"anna"},
                {"id":"ben","avatar_url":null,"gravatar_hash":"def","slug":null},
                {"id":"cleo","avatar_url":null,"gravatar_hash":null,"slug":"cleo"}
            ]""",
        )
        val rows = """[
            {"id":"a","author_user_id":"me","author_display_name":"Anna","body":"1","created_at":""},
            {"id":"b","author_user_id":"ben","author_display_name":"Ben","body":"2","created_at":""},
            {"id":"c","author_user_id":"cleo","author_display_name":"Cleo","body":"3","created_at":""},
            {"id":"d","author_user_id":null,"author_display_name":"Dora","body":"4","created_at":""},
            {"id":"e","author_user_id":"gone","author_display_name":"Eve","body":"5","created_at":""}
        ]"""
        val comments = parseComments(rows, null, writers)
        assertEquals(
            listOf("https://example.com/anna.jpg", "https://www.gravatar.com/avatar/def?s=64&d=404&r=g", null, null, null),
            comments.map { it.picture },
        )
        assertEquals(listOf("/anna", null, "/cleo", null, null), comments.map { it.profile })
        assertEquals(PinPhoto("writer-a", "https://example.com/anna.jpg"), comments[0].portrait)
    }

    @Test
    fun saysHowLongAgoInShort() {
        val now = Instant.parse("2026-03-10T12:00:00Z")
        fun age(written: String) = commentAge(written, now)
        assertEquals("just now", age("2026-03-10T11:59:30+00:00"))
        assertEquals("just now", age("2026-03-10T12:00:30+00:00"))
        assertEquals("5m ago", age("2026-03-10T11:55:00+00:00"))
        assertEquals("3h ago", age("2026-03-10T10:00:00.123456+01:00"))
        assertEquals("6d ago", age("2026-03-04T12:00:00+00:00"))
        assertEquals("1w ago", age("2026-03-03T12:00:00+00:00"))
        assertEquals("4w ago", age("2026-02-06T12:00:00+00:00"))
        assertEquals("1mo ago", age("2026-02-03T12:00:00+00:00"))
        assertEquals("11mo ago", age("2025-04-01T12:00:00+00:00"))
        assertEquals("1y ago", age("2025-03-12T12:00:00+00:00"))
        assertEquals("2y ago", age("2024-03-01T12:00:00+00:00"))
        assertEquals("", age("yesterday"))
    }
}
