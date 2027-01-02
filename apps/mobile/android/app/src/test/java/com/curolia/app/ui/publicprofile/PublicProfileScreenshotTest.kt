package com.curolia.app.ui.publicprofile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
        id = "anna-id",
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
            "id":"anna-id","followers":1204,"following":31,"follow":null,"canFollow":true,"requiresApproval":false,"login":"/login",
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
    fun readsTheListsOfPeople() {
        val people = parseFollowPeople(
            """[{"profile_id":"b","slug":"ben","display_name":" Ben ","avatar_url":null,"gravatar_hash":"abc","is_private":false},
            {"profile_id":"c","slug":"cleo","display_name":null,"avatar_url":"https://x/c.jpg","gravatar_hash":"def","is_private":true},
            {"profile_id":"d","slug":null,"display_name":"Dan","avatar_url":null,"gravatar_hash":null,"is_private":false}]""",
        )
        assertEquals(FollowPerson("b", "ben", "Ben", "https://www.gravatar.com/avatar/abc?s=96&d=404&r=g", private = false), people[0])
        assertEquals("/ben", people[0].path)
        // A private profile and one without an address lead nowhere.
        assertEquals(FollowPerson("c", "cleo", "Unknown", "https://x/c.jpg", private = true), people[1])
        assertEquals(null, people[1].path)
        assertEquals(null, people[2].path)
    }

    @Test
    fun asksTheDatabaseAsTheWebDoes() {
        val asked = mutableListOf<String>()
        val source = FollowersSource { name, arguments -> asked += "$name $arguments"; "[]" }
        source.list("p1", FollowKind.Followers)
        source.list("p1", FollowKind.Following)
        source.requests()
        source.answer("f1", approve = true)
        source.answer("f1", approve = false)
        source.remove("f1")
        assertEquals(
            listOf(
                """list_profile_followers {"p_profile_id":"p1"}""",
                """list_profile_following {"p_profile_id":"p1"}""",
                "list_pending_follow_requests {}",
                """approve_follow_request {"p_follower_id":"f1"}""",
                """decline_follow_request {"p_follower_id":"f1"}""",
                """remove_follower {"p_follower_id":"f1"}""",
            ),
            asked,
        )
    }

    private val ben = FollowPerson("b", "ben", "Ben", "picture", private = false)
    private val cleo = FollowPerson("c", "cleo", "Cleo van der Meer-Oosterhuis", null, private = false)
    private val dan = FollowPerson("d", null, "Dan", null, private = true)
    private val me = anna.copy(owner = true, canFollow = false, removeFollowers = true, followers = 2)

    @Test
    fun light() = capture(dark = false, anna)

    @Test
    fun requestsWaiting() = capture(dark = false, me, requests = listOf(cleo))

    @Test
    fun followersWithRequests() = capture(dark = false, me, FollowList(FollowKind.Followers, listOf(ben, dan), busy = "d"), requests = listOf(cleo, dan.copy(id = "e", name = "Eva")))

    @Test
    fun followersWithRequestsDark() = capture(dark = true, me, FollowList(FollowKind.Followers, listOf(ben, dan), problem = "That did not work. Try again."), requests = listOf(cleo))

    @Test
    fun following() = capture(dark = false, anna, FollowList(FollowKind.Following, listOf(ben, cleo, dan)))

    @Test
    fun noFollowers() = capture(dark = false, anna.copy(followers = 0), FollowList(FollowKind.Followers, emptyList()))

    @Test
    fun listLoading() = capture(dark = false, anna, FollowList(FollowKind.Followers))

    @Test
    fun listFailed() = capture(dark = false, anna, FollowList(FollowKind.Following, failed = true))

    @Test
    fun opensTheListsAndAnswersRequests() {
        val did = mutableListOf<String>()
        var list by mutableStateOf<FollowList?>(null)
        compose.setContent {
            CuroliaTheme(dark = false) {
                PublicProfileScreen(
                    me,
                    now,
                    busy = false,
                    problem = null,
                    list = list,
                    requests = listOf(cleo),
                    onList = { kind -> did += "list $kind"; list = kind?.let { FollowList(it, listOf(ben)) } },
                    onAnswer = { person, approve -> did += "answer ${person.id} $approve" },
                    onRemove = { did += "remove ${it.id}" },
                    onFollow = {},
                    onBack = {},
                    onNavigate = { did += "open $it" },
                    picture = { _, modifier -> Box(modifier) },
                )
            }
        }
        compose.onNodeWithContentDescription("Followers: 2, pending follow requests").performClick()
        compose.onNodeWithText("Approve").performClick()
        compose.onNodeWithText("Decline").performClick()
        compose.onNodeWithContentDescription("Remove follower Ben").performClick()
        compose.onNodeWithText("Ben").performClick()
        assertEquals(listOf("list Followers", "answer c true", "answer c false", "remove b", "list null", "open /ben"), did)
    }

    @Test
    fun onlyTheOwnerOfARestrictedProfileRemovesFollowers() {
        compose.setContent {
            CuroliaTheme(dark = false) {
                PublicProfileScreen(anna, now, false, null, FollowList(FollowKind.Followers, listOf(ben)), emptyList(), {}, { _, _ -> }, {}, {}, {}, {}) { _, modifier -> Box(modifier) }
            }
        }
        compose.onNodeWithText("Ben").assertExists()
        compose.onNodeWithContentDescription("Remove follower Ben").assertDoesNotExist()
        compose.onNodeWithText("Requests").assertDoesNotExist()
    }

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

    private fun capture(dark: Boolean, profile: PublicProfile, list: FollowList? = null, requests: List<FollowPerson> = emptyList(), moderation: Boolean = false) {
        compose.setContent {
            CuroliaTheme(dark = dark) {
                CompositionLocalProvider(LocalModeration provides if (moderation) Moderation({}, {}) else null) { Box(Modifier.size(360.dp, 760.dp)) {
                    PublicProfileScreen(
                        profile,
                        now,
                        busy = false,
                        problem = null,
                        list = list,
                        requests = requests,
                        onList = {},
                        onAnswer = { _, _ -> },
                        onRemove = {},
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
