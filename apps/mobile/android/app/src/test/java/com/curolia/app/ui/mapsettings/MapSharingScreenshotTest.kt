package com.curolia.app.ui.mapsettings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.theme.CuroliaTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// Tall enough for the whole section, which scrolls on a phone.
@Config(qualifiers = "w360dp-h1700dp-mdpi")
class MapSharingScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val sharing = MapSharing(
        name = "Japan 2025",
        visibility = MapVisibility.Unlisted,
        showOnProfile = true,
        members = listOf(
            MapMember("a", "Anna de Vries", MapRole.Owner, self = true, email = "anna@example.com", avatarUrl = "photo"),
            MapMember("b", "Ben", MapRole.Contributor),
        ),
        invitations = listOf(PendingInvitation("1", "charlotte.with.a.long.address@example.com", MapRole.Viewer)),
        privateProfile = true,
    )
    private val state = MapSharingState(sharing)

    @Test
    fun light() = capture { Section(state.copy(inviteEmail = "dirk@example.com", notice = "Ben is now a contributor")) }

    @Test
    fun dark() = capture(dark = true) { Section(state.copy(notice = "Public link copied", told = SharingPart.Visibility)) }

    @Test
    fun privateAndRefused() = capture(height = 1120) {
        Section(
            MapSharingState(
                sharing.copy(visibility = MapVisibility.Private, invitations = emptyList(), privateProfile = false),
                inviteEmail = "ben@example.com",
                problem = "That user is already a member of this map",
            ),
        )
    }

    @Test
    fun notTheOwner() = capture(height = 400) { Section(MapSharingState(sharing.copy(invitations = emptyList())), owner = false) }

    @Test
    fun deleteRefused() {
        show(dark = false, height = 640) { Section(state.copy(question = SharingQuestion.Delete, problem = "You cannot delete your only map")) }
        compose.onNode(isDialog()).captureRoboImage()
    }

    @Test
    fun transfer() = capture(height = 320) {
        Box(Modifier.padding(16.dp)) {
            TransferForm(state.copy(transferEmail = "ben@example.com", problem = "No account found for that email address"), "Japan 2025") {}
        }
    }

    @Test
    fun coverPhotos() = capture(height = 640) {
        val photos = (1..5).map { CoverPhoto("$it", "$it.jpg", "photo") }
        CoverPhotosSheet(CoverPhotos.Ready(photos), chosen = "2", onPick = {}, onClose = {}, photo = { _, modifier -> Picture(modifier) })
    }

    @Composable
    private fun Section(state: MapSharingState, owner: Boolean = true) = Box(Modifier.padding(16.dp)) {
        MapSharingSection(state, owner, "https://curolia.com/anna/japan-2025", { _, modifier -> Picture(modifier) }, SharingActions())
    }

    @Composable
    private fun Picture(modifier: Modifier) = Box(modifier.background(MaterialTheme.colorScheme.tertiary))

    private fun show(dark: Boolean, height: Int, content: @Composable BoxScope.() -> Unit) = compose.setContent {
        CuroliaTheme(dark = dark) {
            Box(Modifier.size(360.dp, height.dp).background(MaterialTheme.colorScheme.background), content = content)
        }
    }

    private fun capture(dark: Boolean = false, height: Int = 1700, content: @Composable BoxScope.() -> Unit) {
        show(dark, height, content)
        compose.onRoot().captureRoboImage()
    }
}
