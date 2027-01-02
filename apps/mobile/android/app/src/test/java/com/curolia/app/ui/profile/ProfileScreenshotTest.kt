package com.curolia.app.ui.profile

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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// Tall enough for the whole form, which scrolls on a phone.
@Config(qualifiers = "w360dp-h1300dp-mdpi")
class ProfileScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val profile = OwnProfile(
        draft = ProfileDraft("Anna de Vries", "Walks a lot, writes a little.", "anna"),
        savedSlug = "anna",
        avatarUrl = "photo",
        visibility = ProfileVisibility.Unlisted,
    )
    private val editing = ProfileState.Editing(profile)

    @Test
    fun light() = capture(dark = false, editing)

    @Test
    fun dark() = capture(dark = true, editing)

    @Test
    fun noPhotoAndSaved() = capture(dark = false, editing.copy(profile = profile.copy(avatarUrl = null), notice = "Profile saved"))

    @Test
    fun addressTaken() = capture(
        dark = false,
        editing.copy(
            draft = profile.draft.copy(slug = "ben"),
            slugProblem = "“ben” is not available. Try a different profile URL.",
            photoProblem = "Image must be 2 MB or smaller.",
        ),
    )

    @Test
    fun failed() = capture(dark = false, ProfileState.Failed, height = 640)

    private fun capture(dark: Boolean, state: ProfileState, height: Int = 1300) {
        compose.setContent {
            CuroliaTheme(dark = dark) {
                Box(Modifier.size(360.dp, height.dp)) {
                    ProfileScreen(
                        state = state,
                        email = "anna@example.com",
                        host = "curolia.com",
                        onDraft = {},
                        onSave = {},
                        onUpload = {},
                        onRemovePhoto = {},
                        onVisibility = {},
                        onRetry = {},
                        onBack = {},
                        photo = { _, modifier -> Box(modifier.background(MaterialTheme.colorScheme.tertiary)) },
                    )
                }
            }
        }
        compose.onRoot().captureRoboImage()
    }
}
