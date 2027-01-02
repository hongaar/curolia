package com.curolia.app.ui.whatsnew

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.theme.CuroliaTheme
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WhatsNewScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val now = Instant.parse("2026-12-31T12:00:00Z")
    private val feed = Feed(
        person = FeedPerson("Anna", "/anna"),
        news = listOf(
            NewsEntry("n1", LocalDate.of(2026, 12, 28), "Curolia has a new logo.", null),
            NewsEntry("n2", LocalDate.of(2026, 12, 20), "A timeline below the map shows your pins in order of their dates.", null),
        ),
        maps = listOf(
            FeedMap("m1", "Italy 2026", "Three weeks from Rome to the Dolomites.", "cover", "🍝", now.minusSeconds(3 * 3600), "Ben", 12, "/ben/italy-2026"),
            FeedMap("m2", "Coffee in Lisbon", null, null, null, now.minusSeconds(4 * 86_400), "@carla", 1, "/carla/coffee"),
        ),
    )

    @Test
    fun light() = capture(dark = false, WhatsNewState.Loaded(feed))

    @Test
    fun dark() = capture(dark = true, WhatsNewState.Loaded(feed))

    @Test
    fun empty() = capture(dark = false, WhatsNewState.Loaded(Feed(null, emptyList(), emptyList())))

    @Test
    fun failed() = capture(dark = false, WhatsNewState.Failed)

    /** An admin can open the older news, and add and change news. */
    @Test
    fun admin() = capture(dark = false, WhatsNewState.Loaded(feed.copy(admin = true, canViewAllNews = true)))

    @Test
    fun adminDark() = capture(dark = true, WhatsNewState.Loaded(feed.copy(admin = true)))

    @Test
    fun newNews() = capture(dark = false, WhatsNewState.Loaded(feed, editing = newsDraft(null, LocalDate.of(2027, 1, 2))))

    @Test
    fun changedNews() = capture(
        dark = false,
        WhatsNewState.Loaded(feed, editing = newsDraft(feed.news[0], LocalDate.of(2027, 1, 2)).copy(imageUrl = "picture", problem = "Could not save the entry.")),
    )

    @Test
    fun changedNewsDark() = capture(dark = true, WhatsNewState.Loaded(feed, editing = newsDraft(feed.news[0], LocalDate.of(2027, 1, 2)).copy(imageUrl = "picture")))

    @Test
    fun keepsNewsAsTheWebDoes() {
        val draft = newsDraft(null, LocalDate.of(2027, 1, 2))
        assertEquals("2027-01-02", draft.day)
        assertFalse(draft.canSave)
        val written = draft.copy(text = " New search.  ")
        assertTrue(written.canSave)
        assertFalse(written.copy(work = true).canSave)
        val row = newsRow(written)
        assertEquals("2027-01-02", row.getString("published_on"))
        assertEquals("New search.", row.getString("description"))
        assertTrue(row.isNull("image_url"))
        assertEquals("https://x/y.jpg", newsRow(written.copy(imageUrl = "https://x/y.jpg")).getString("image_url"))
        assertEquals("n1", newsDraft(feed.news[0], LocalDate.of(2027, 1, 2)).id)
    }

    private fun capture(dark: Boolean, state: WhatsNewState) {
        compose.setContent {
            CuroliaTheme(dark = dark) {
                Box(Modifier.size(360.dp, 760.dp)) {
                    WhatsNewScreen(
                        state,
                        now,
                        onBack = {},
                        onRetry = {},
                        onViewAllNews = {},
                        onNavigate = {},
                        // A picture is its place in the page here, so the test needs no network.
                        picture = { _, modifier -> Box(modifier.background(MaterialTheme.colorScheme.outlineVariant)) },
                    )
                }
            }
        }
        compose.onRoot().captureRoboImage()
    }
}
