package com.curolia.app.ui.notifications

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationsTest {
    @Test
    fun `reads the rows the REST API returns`() {
        val items = parseNotifications(
            """[
              {"id":"1","title":"Anna invited you","body":"To the map Italy","created_at":"2026-12-30T10:00:00.123456+00:00","read_at":null,"action_path":"/invitations"},
              {"id":"2","title":"Welcome","body":null,"created_at":"2026-12-01T08:00:00+00:00","read_at":"2026-12-02T08:00:00+00:00","action_path":null}
            ]""",
        )
        assertEquals(
            Notification("1", "Anna invited you", "To the map Italy", Instant.parse("2026-12-30T10:00:00.123456Z"), true, "/invitations"),
            items[0],
        )
        assertEquals(Notification("2", "Welcome", null, Instant.parse("2026-12-01T08:00:00Z"), false, null), items[1])
    }

    @Test
    fun `tells time as the web app does`() {
        val now = Instant.parse("2026-12-31T12:00:00Z")
        fun ago(seconds: Long) = timeAgo(now.minusSeconds(seconds), now)
        assertEquals("just now", ago(59))
        assertEquals("1m ago", ago(60))
        assertEquals("59m ago", ago(3599))
        assertEquals("23h ago", ago(86_399))
        assertEquals("6d ago", ago(7 * 86_400 - 1))
        assertEquals("4w ago", ago(34 * 86_400))
        assertEquals("1mo ago", ago(35 * 86_400))
        assertEquals("11mo ago", ago(359 * 86_400))
        assertEquals("1y ago", ago(360 * 86_400))
        assertEquals("2y ago", ago(730 * 86_400))
        assertEquals("just now", ago(-30))
    }
}
