package com.curolia.app.ui.publicprofile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.CompositionLocalProvider
import com.curolia.app.ui.moderation.LocalModeration
import com.curolia.app.ui.moderation.Moderation
import com.curolia.app.ui.theme.CuroliaTheme
import com.curolia.app.ui.whatsnew.FeedMap
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PublicProfileScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val now = Instant.parse("2026-12-31T12:00:00Z")
    private val anna = PublicProfile(
        kind = ProfileKind.Ok,
        name = "Anna",
        bio = "Slow travel, mostly by train.",
        followers = 1204,
        following = 31,
        canFollow = true,
        maps = listOf(
            FeedMap("m1", "Italy 2026", "Three weeks from Rome to the Dolomites.", "cover", "🍝", now.minusSeconds(3 * 3600), "Anna", 12, "/anna/italy-2026"),
            FeedMap("m2", "Coffee in Lisbon", null, null, null, now.minusSeconds(4 * 86_400), "Anna", 1, "/anna/coffee"),
        ),
    )

    @Test
    fun readsWhatTheWebAppPasses() {
        val parsed = parsePublicProfile(
            """{"kind":"ok","name":"Anna","bio":"Slow travel, mostly by train.","avatar":null,"owner":false,
            "followers":1204,"following":31,"follow":null,"canFollow":true,"requiresApproval":false,"login":"/login",
            "maps":[{"id":"m2","name":"Coffee in Lisbon","description":null,"cover":null,"emoji":null,
            "updated":"2026-12-27T12:00:00+00:00","pins":1,"path":"/anna/coffee"}]}""",
        )
        assertEquals(anna.copy(maps = listOf(anna.maps[1])), parsed)
    }

    @Test
    fun namesTheFollowButton() {
        assertEquals("Follow", followLabel(anna))
        assertEquals("Following", followLabel(anna.copy(follow = "approved")))
        assertEquals("Requested", followLabel(anna.copy(follow = "pending", requiresApproval = true)))
        assertEquals("Request to follow", followLabel(anna.copy(requiresApproval = true)))
        // Signed out: the button leads to sign in, whatever was stored.
        assertEquals("Follow", followLabel(anna.copy(canFollow = false, follow = "approved")))
    }

    @Test
    fun light() = capture(dark = false, anna)

    @Test
    fun dark() = capture(dark = true, anna.copy(follow = "approved"))

    @Test
    fun canBeReported() = capture(dark = false, anna.copy(id = "anna-id", maps = emptyList()), moderation = true)

    @Test
    fun blocked() = capture(dark = true, PublicProfile(ProfileKind.Blocked, id = "ben-id", name = "Ben"))

    @Test
    fun owner() = capture(dark = false, anna.copy(owner = true, canFollow = false, maps = emptyList()))

    @Test
    fun restricted() = capture(dark = false, PublicProfile(ProfileKind.Restricted, name = "Ben", canFollow = true, follow = "pending"))

    @Test
    fun signedOut() = capture(dark = false, PublicProfile(ProfileKind.RestrictedSignedOut))

    @Test
    fun missing() = capture(dark = false, PublicProfile(ProfileKind.Missing))

    private fun capture(dark: Boolean, profile: PublicProfile, moderation: Boolean = false) {
        compose.setContent {
            CuroliaTheme(dark = dark) {
                CompositionLocalProvider(LocalModeration provides if (moderation) Moderation({}, {}) else null) { Box(Modifier.size(360.dp, 760.dp)) {
                    PublicProfileScreen(
                        profile,
                        now,
                        busy = false,
                        problem = null,
                        onFollow = {},
                        onBack = {},
                        onNavigate = {},
                        picture = { _, modifier -> Box(modifier.background(MaterialTheme.colorScheme.outlineVariant)) },
                    )
                } }
            }
        }
        compose.onRoot().captureRoboImage()
    }
}
