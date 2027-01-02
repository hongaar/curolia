package com.curolia.app.ui.edit

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performTextInput
import com.curolia.app.ui.pin.PinMusic
import com.curolia.app.ui.pin.parsePlaceFacts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.map.PinTag
import com.curolia.app.ui.pin.PinLink
import com.curolia.app.ui.pin.PinPhoto
import com.curolia.app.ui.map.parseHexColor
import com.curolia.app.ui.map.SheetForm
import com.curolia.app.ui.tags.TagDraft
import com.curolia.app.ui.theme.CuroliaTheme
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalRoborazziApi::class)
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
        mapCoverId = "p1",
    )
    private val place = pinPlace(
        JSONObject("""{"properties":{"street":"Via della Scala","city":"Rome","state":"Lazio","country":"Italy"}}"""),
        "city_country",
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

    /** The choices for a photo that is neither cover, for the map's owner. */
    @Test
    @Config(qualifiers = "w360dp-h1200dp-mdpi")
    fun photoMenu() {
        show(dark = false, PinEditState.Editing(tags, draft, ownsMap = true, photos = photos), height = 1200)
        compose.onNodeWithContentDescription("Options for photo 3").performClick()
        for (choice in listOf("Use as pin cover", "Use as map cover", "Remove photo")) compose.onNodeWithText(choice).assertIsDisplayed()
        compose.onRoot().captureRoboImage()
    }

    /** What the menu offers depends on the photo and on whose map it is. */
    @Test
    @Config(qualifiers = "w360dp-h1200dp-mdpi")
    fun photoMenuOfTheCover() {
        val covers = mutableListOf<String?>()
        show(dark = true, PinEditState.Editing(tags, draft, photos = photos), height = 1200, PhotoActions(onCover = { covers += it?.photo?.id }))
        compose.onNodeWithContentDescription("Options for photo 2").performClick()
        compose.onNodeWithText("Use first photo as cover").assertIsDisplayed()
        compose.onNodeWithText("Use as pin cover").assertDoesNotExist()
        compose.onNodeWithText("Use as map cover").assertDoesNotExist()
        compose.onRoot().captureRoboImage()
        compose.onNodeWithText("Use first photo as cover").performClick()
        compose.waitForIdle()
        assertEquals(listOf<String?>(null), covers)
        compose.onNodeWithText("Remove photo").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w360dp-h1200dp-mdpi")
    fun draggingAPhoto() {
        var order: List<String>? = null
        show(dark = false, PinEditState.Editing(tags, draft, photos = photos), height = 1200, PhotoActions(onOrder = { order = it }))
        val handle = compose.onNodeWithContentDescription("Drag photo 1 to reorder")
        // In steps, as a finger does: to the place of the third photo, two to the right.
        handle.performTouchInput {
            down(center)
            repeat(20) { moveBy(Offset(11.5f, 1f)) }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage()
        assertNull(order)
        handle.performTouchInput { up() }
        compose.waitForIdle()
        assertEquals(listOf("p2", "p3", "p1", "p4"), order)
    }

    /** Holding a finger on the photo itself lifts it too. */
    @Test
    @Config(qualifiers = "w360dp-h1200dp-mdpi")
    fun holdingAPhoto() {
        var order: List<String>? = null
        show(dark = false, PinEditState.Editing(tags, draft, photos = photos), height = 1200, PhotoActions(onOrder = { order = it }))
        compose.onNodeWithTag("photo p4").performTouchInput {
            down(center)
            advanceEventTime(1000)
            repeat(10) { moveBy(Offset(0f, -12f)) }
            up()
        }
        compose.waitForIdle()
        assertEquals(listOf("p4", "p1", "p2", "p3"), order)
    }

    /** A photo that is held at the edge of the screen scrolls the form, so that it can go further. */
    @Test
    fun draggingPastTheEdge() {
        var order: List<String>? = null
        val many = PinPhotos((1..30).map { EditPhoto(PinPhoto("p$it", "https://example.com/$it.jpg"), "m/p/$it.jpg", chosen = false) }, 30)
        show(dark = false, PinEditState.Editing(emptyList(), PinDraft(), photos = many), height = 720, PhotoActions(onOrder = { order = it }))
        val handle = compose.onNodeWithContentDescription("Drag photo 1 to reorder")
        handle.performScrollTo()
        val from = handle.fetchSemanticsNode().boundsInRoot.top
        handle.performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(0f, (700f - from) / 10)) }
        }
        compose.waitForIdle()
        handle.performTouchInput { up() }
        compose.waitForIdle()
        // Past the nine photos or so that were in view.
        assertTrue("${order?.indexOf("p1")}", order!!.indexOf("p1") > 20)
    }

    @Test
    @Config(qualifiers = "w360dp-h1000dp-mdpi")
    fun choosingThePlaceName() {
        var chosen: String? = null
        show(dark = false, PinEditState.Editing(tags, draft, place = place), height = 1000, onPlaceName = { chosen = it })
        compose.onNodeWithContentDescription("Place name").performClick()
        compose.onNodeWithText("Via della Scala, Rome, Italy").assertIsDisplayed()
        compose.waitForIdle()
        captureScreenRoboImage()
        compose.onNodeWithText("Via della Scala, Rome, Italy").performClick()
        assertEquals("street_city_country", chosen)
    }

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

    /** On a taller screen, so that the links and tags are in the picture; `extras` shows the end of the form. */
    @Test
    @Config(qualifiers = "w360dp-h1000dp-mdpi")
    fun end() = capture(dark = false, PinEditState.Editing(tags, draft, place = place, links = links), height = 1000)

    @Test
    @Config(qualifiers = "w360dp-h1000dp-mdpi")
    fun endDark() = capture(
        dark = true,
        PinEditState.Editing(tags, draft, place = PinPlace(looking = true), links = links, linkDraft = "example", linkProblem = "Could not add link. Check the address."),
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

    private val facts = FactsState(
        parsePlaceFacts(
            """[{"field_key":"place_type","source_plugin_id":"poi","value":{"label":"Restaurant"},"updated_at":"2026-03-04T10:00:00+00:00"},
            {"field_key":"opening_hours","source_plugin_id":"poi","value":{"raw":"Mo-Fr 12:00-23:00; Sa 18:00-23:00","display":"Mo-Fr 12:00-23:00\nSa 18:00-23:00"},"updated_at":"2026-03-04T10:00:00+00:00"},
            {"field_key":"website","source_plugin_id":"manual","value":{"url":"https://www.daenzoal29.com/menu","label":"Menu"},"updated_at":"2026-03-04T10:00:00+00:00"}]""",
        ),
    )
    private val maps = listOf(MapChoice("m2", "Lisbon with Anna", "🚋"), MapChoice("m3", "Places to eat", null))
    private val extras = PinExtras(
        maps, setOf(SPOTIFY, COMMONS, GOOGLE_PHOTOS), mapOf("poi" to "Points of interest"), facts,
        MusicState(PinMusic("Volare", "Domenico Modugno", "https://open.spotify.com/track/t1", cover = "https://i.example/1.jpg")),
    )
    private val found = MusicResults(
        listOf(MusicHit(true, "p1", "Rome in the evening", "Anna", "https://open.spotify.com/playlist/p1", null, "playlist")),
        listOf(
            MusicHit(false, "t1", "Volare", "Domenico Modugno", "https://open.spotify.com/track/t1", "https://i.example/1.jpg"),
            MusicHit(false, "t2", "Azzurro", "Adriano Celentano", "https://open.spotify.com/track/t2", "https://i.example/2.jpg"),
        ),
    )
    private val nearby = (1..5).map { CommonsPhoto("File:$it.jpg", "https://upload.example/$it.jpg", "Photo $it", 40.0 + it * 310, "{}") }
    private val short = PinDraft("Dinner in Trastevere", "2026-03-04", null, "", emptySet())

    /** The parts after the tags: the place's details, the music and the end of the form. */
    @Test
    @Config(qualifiers = "w360dp-h1700dp-mdpi")
    fun extras() = capture(dark = false, PinEditState.Editing(tags, short, extras = extras), height = 1700)

    @Test
    @Config(qualifiers = "w360dp-h2100dp-mdpi")
    fun extrasAtWorkDark() = capture(
        dark = true,
        PinEditState.Editing(
            emptyList(), short,
            extras = extras.copy(
                maps = emptyList(),
                music = MusicState(results = found),
                commons = CommonsState(nearby),
                photoNotice = "Imported 2 photos. That photo is already on this pin.",
            ),
        ),
        height = 2100,
        start = FormStart(factDraft = FactDraft("website", "not a site", touched = true), musicQuery = "vola", commonsChosen = setOf("File:2.jpg", "File:4.jpg")),
    )

    @Test
    @Config(qualifiers = "w360dp-h1700dp-mdpi")
    fun importingAndSearching() = capture(
        dark = false,
        PinEditState.Editing(
            emptyList(), short,
            extras = PinExtras(
                maps, setOf(SPOTIFY, COMMONS, GOOGLE_PHOTOS),
                music = MusicState(results = MusicResults(emptyList(), found.catalog, linkNeeded = true)),
                importing = "Importing photos…",
                photoNotice = "Date range copied. Paste it into Google Photos search.",
            ),
        ),
        height = 1700,
        start = FormStart(factDraft = newFactDraft("wheelchair_access"), musicQuery = "vola"),
    )

    @Test
    fun addingADetail() = capture(dark = false, PinEditState.Editing(tags, draft, extras = extras), start = FormStart(addingDetail = true))

    @Test
    fun choosingAnotherMapDark() = capture(dark = true, PinEditState.Editing(tags, draft, extras = extras), start = FormStart(choosingMap = true))

    @Test
    fun askingBeforeThePinMoves() {
        show(dark = false, PinEditState.Editing(tags, draft, extras = extras), height = 720, start = FormStart(moveTo = maps[0]))
        compose.waitForIdle()
        captureScreenRoboImage()
    }

    @Test
    @Config(qualifiers = "w360dp-h1300dp-mdpi")
    fun addsADetailAndMovesThePin() {
        var saved: Pair<String, String>? = null
        var movedTo: MapChoice? = null
        show(
            dark = false, PinEditState.Editing(emptyList(), short, extras = extras), height = 1300,
            extraActions = ExtraActions(onSaveFact = { key, value -> saved = key to value.toString() }, onMoveToMap = { movedTo = it }),
        )
        compose.onNodeWithText("Add detail").performClick()
        compose.onNodeWithText("Phone").performClick()
        // The first "Add" is the links' own.
        compose.onAllNodesWithText("Add").onLast().assertIsNotEnabled()
        compose.onNodeWithText("Phone").performTextInput("+31 20 123 4567")
        compose.onAllNodesWithText("Add").onLast().performScrollTo().performClick()
        assertEquals("phone" to """{"tel":"+31201234567","display":"+31 20 123 4567"}""", saved)
        // A fact a plugin found cannot be changed; one typed by hand can.
        compose.onNodeWithContentDescription("Edit Website").assertIsDisplayed()
        compose.onAllNodesWithText("via Points of interest").onLast().assertIsDisplayed()

        compose.onNodeWithText("Move to another map…").performScrollTo().performClick()
        compose.onNodeWithText("Lisbon with Anna").performClick()
        // The dialog's button; the first "Move pin" is the row that moves it on the map.
        compose.onAllNodesWithText("Move pin").onLast().performClick()
        assertEquals(maps[0], movedTo)
    }

    private fun capture(dark: Boolean, state: PinEditState, height: Int = 720, start: FormStart) {
        show(dark, state, height, start = start)
        compose.onRoot().captureRoboImage()
    }

    /** "New tag…" opens the tag's form over the pin's. */
    @Test
    fun newTag() = capture(dark = false, PinEditState.Editing(tags, draft), tagForm = SheetForm.Tag(null, TagDraft(color = "#5f81e7")))

    private fun capture(dark: Boolean, state: PinEditState, height: Int = 720, tagForm: SheetForm.Tag? = null) {
        show(dark, state, height, tagForm = tagForm)
        compose.onRoot().captureRoboImage()
    }

    private fun show(
        dark: Boolean,
        state: PinEditState,
        height: Int,
        photoActions: PhotoActions = PhotoActions(),
        onPlaceName: (String) -> Unit = {},
        extraActions: ExtraActions = ExtraActions(),
        start: FormStart = FormStart(),
        tagForm: SheetForm.Tag? = null,
    ) {
        compose.setContent {
            CuroliaTheme(dark = dark) {
                Box(Modifier.size(360.dp, height.dp)) {
                    PinEditScreen(
                        state,
                        photo = { photo, modifier -> Box(modifier.testTag("photo ${photo.id}").background(MaterialTheme.colorScheme.outlineVariant)) },
                        photoActions = photoActions,
                        // Where the map would be; a picture of the screen needs no tiles.
                        placeMap = { _, _ -> Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant)) },
                        onPlacing = {}, onMove = {}, onLinkDraft = {}, onAddLink = {}, onRemoveLink = {}, onDraft = {}, onBack = {}, onRetry = {}, onPlaceName = onPlaceName, onDelete = {}, onSave = {},
                        extraActions = extraActions, start = start,
                        tagForm = tagForm,
                    )
                }
            }
        }
    }
}
