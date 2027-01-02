package com.curolia.app.ui.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.map.PinTag
import com.curolia.app.ui.pin.PinLink
import com.curolia.app.ui.pin.PinPhoto
import com.curolia.app.ui.map.parseHexColor
import com.curolia.app.ui.map.SheetForm
import com.curolia.app.ui.tags.TagDraft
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
class PinEditScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val tags = listOf(
        PinTag("t1", "Food", "🍝", parseHexColor("#6366f1")),
        PinTag("t2", "Evening", null, parseHexColor("#fde68a")),
        PinTag("t3", "Museums and galleries", "🖼️", null),
    )
    private val links = PinLinks(
        listOf(
            PinLink("l1", "https://www.example.com/tarts", "Where to eat custard tarts in Lisbon, a long guide", "example.com"),
            PinLink("l2", "https://tram.example.org", "tram.example.org", "tram.example.org"),
        ),
        nextOrder = 2,
    )
    private val draft = PinDraft(
        "Dinner in Trastevere", "2026-03-04", null,
        "The **best** carbonara of the trip, at a place *Anna* found.\n\n## What we ate\n- Carbonara\n- Artichokes",
        setOf("t1"),
    )

    private val photos = PinPhotos(
        listOf("p1", "p2", "p3", "p4").map { EditPhoto(PinPhoto(it, "https://example.com/$it.jpg"), "m/p/$it.jpg", chosen = it == "p2") },
        nextOrder = 4,
    )

    @Test
    @Config(qualifiers = "w360dp-h1200dp-mdpi")
    fun photos() = capture(dark = false, PinEditState.Editing(tags, draft, photos = photos), height = 1200)

    @Test
    @Config(qualifiers = "w360dp-h1200dp-mdpi")
    fun photosDark() = capture(
        dark = true,
        PinEditState.Editing(tags, draft, photos = photos, photoWork = "Uploading 2 of 3…", photoProblem = "Could not upload a photo. Please try again."),
        height = 1200,
    )

    @Test
    @Config(qualifiers = "w360dp-h1000dp-mdpi")
    fun onePhoto() = capture(dark = false, PinEditState.Editing(tags, draft, photos = PinPhotos(photos.photos.take(1), 1)), height = 1000)

    @Test
    fun light() = capture(dark = false, PinEditState.Editing(tags, draft))

    @Test
    fun dark() = capture(dark = true, PinEditState.Editing(tags, draft))

    @Test
    fun problem() = capture(
        dark = false,
        PinEditState.Editing(tags, draft.copy(date = null, endDate = "2026-03-06"), problem = "Clear the end date or set a start date."),
    )

    @Test
    fun saving() = capture(dark = false, PinEditState.Editing(tags, draft, saving = true))

    /** On a taller screen, so that the end of the form with its delete button is in the picture. */
    @Test
    @Config(qualifiers = "w360dp-h1000dp-mdpi")
    fun end() = capture(dark = false, PinEditState.Editing(tags, draft, links = links), height = 1000)

    @Test
    @Config(qualifiers = "w360dp-h1000dp-mdpi")
    fun endDark() = capture(
        dark = true,
        PinEditState.Editing(tags, draft, links = links, linkDraft = "example", linkProblem = "Could not add link. Check the address."),
        height = 1000,
    )

    @Test
    @Config(qualifiers = "w360dp-h800dp-mdpi")
    fun deleting() = capture(dark = true, PinEditState.Editing(tags, draft, deleting = true), height = 800)

    @Test
    fun placing() = capture(dark = false, PinEditState.Editing(tags, draft, placing = true))

    @Test
    fun placingDark() = capture(dark = true, PinEditState.Editing(tags, draft, placing = true, moving = true))

    @Test
    fun placingFailed() = capture(dark = false, PinEditState.Editing(tags, draft, placing = true, problem = "Could not move the pin."))

    @Test
    fun empty() = capture(dark = false, PinEditState.Editing(emptyList(), PinDraft()))

    @Test
    fun failed() = capture(dark = false, PinEditState.Failed)

    /** "New tag…" opens the tag's form over the pin's. */
    @Test
    fun newTag() = capture(dark = false, PinEditState.Editing(tags, draft), tagForm = SheetForm.Tag(null, TagDraft(color = "#5f81e7")))

    private fun capture(dark: Boolean, state: PinEditState, height: Int = 720, tagForm: SheetForm.Tag? = null) {
        compose.setContent {
            CuroliaTheme(dark = dark) {
                Box(Modifier.size(360.dp, height.dp)) {
                    PinEditScreen(
                        state,
                        photo = { _, modifier -> Box(modifier.background(MaterialTheme.colorScheme.outlineVariant)) },
                        onAddPhotos = {}, onRemovePhoto = {}, onCover = {},
                        // Where the map would be; a picture of the screen needs no tiles.
                        placeMap = { _, _ -> Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant)) },
                        onPlacing = {}, onMove = {}, onLinkDraft = {}, onAddLink = {}, onRemoveLink = {}, onDraft = {}, onBack = {}, onRetry = {}, onMore = {}, onDelete = {}, onSave = {},
                        tagForm = tagForm,
                    )
                }
            }
        }
        compose.onRoot().captureRoboImage()
    }
}
