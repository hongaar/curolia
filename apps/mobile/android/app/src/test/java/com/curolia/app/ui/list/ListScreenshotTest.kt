package com.curolia.app.ui.list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.map.MapChoice
import com.curolia.app.ui.map.MapView
import com.curolia.app.ui.map.Place
import com.curolia.app.ui.map.PinTag
import com.curolia.app.ui.map.parseHexColor
import com.curolia.app.ui.pin.PinPhoto
import com.curolia.app.ui.pin.Reaction
import com.curolia.app.ui.map.SheetForm
import androidx.compose.runtime.CompositionLocalProvider
import com.curolia.app.ui.moderation.LocalModeration
import com.curolia.app.ui.moderation.Moderation
import com.curolia.app.ui.search.PinText
import com.curolia.app.ui.search.SearchPlace
import com.curolia.app.ui.search.SearchState
import com.curolia.app.ui.search.pinsHere
import com.curolia.app.ui.search.searchCommands
import com.curolia.app.ui.theme.CuroliaTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// The size of a usual phone, so that whole cards and photo rows are in the picture.
@Config(qualifiers = "w390dp-h844dp-xhdpi")
class ListScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val map = ListMap("m", "Italy 2026", "Two weeks from Rome to the lakes.", "/anna/italy", emoji = "🍝")
    private val owner = ListOwner("Anna", "Always looking for the next lake.", "https://example.com/anna.jpg", "/anna", "anna-id")
    private val summaries = mapOf("2" to PinSummary(listOf(Reaction("👍", 3), Reaction("❤️", 1)), comments = 2))
    private val wide = PinPhoto("w", "", 4000, 3000)
    private val tall = PinPhoto("t", "", 3000, 4000)
    private val pins = listOf(
        ListPin(
            "1", "trastevere", "Dinner in Trastevere", "2026-03-04", description = "The **best** carbonara of the trip.",
            tags = listOf(PinTag("t1", "Food", "🍝", parseHexColor("#6366f1"))), photos = listOf(wide, tall, wide), cover = wide,
        ),
        ListPin("2", "colosseum", "The Colosseum at sunrise", "2026-03-02", photos = listOf(tall), cover = tall),
        ListPin("3", "lake", "A long walk along the lake to the next village", "2026-03-09", "2026-03-11", description = "Rain all day."),
        ListPin("4", "market", null, photos = listOf(wide, wide), cover = wide),
    )

    @Test
    fun gallery() = capture(MapView.Gallery, dark = false, ListState.Loaded(pins))

    @Test
    fun galleryDark() = capture(MapView.Gallery, dark = true, ListState.Loaded(pins))

    /** A second line in the first card's title must not put the third card in the second column. */
    @Test
    fun galleryOrder() = capture(
        MapView.Gallery,
        dark = true,
        ListState.Loaded(
            listOf(
                ListPin("1", "1", "First, with a title of two lines", "2023-06-28", "2023-07-02", photos = List(14) { wide }, cover = wide),
                ListPin("2", "2", "Second", "2023-07-02", photos = listOf(wide), cover = wide),
                ListPin("3", "3", "Third, with a title of two lines", "2023-07-05", "2023-07-08", photos = List(9) { wide }, cover = wide),
                ListPin("4", "4", "Fourth, with a title of two lines", "2023-07-08", "2023-07-11", photos = List(29) { wide }, cover = wide),
            ),
        ),
    )

    @Test
    fun blog() = capture(MapView.Blog, dark = false, ListState.Loaded(pins))

    @Test
    fun blogDark() = capture(MapView.Blog, dark = true, ListState.Loaded(pins))

    /** Someone else's map names its owner above the order and has no settings button. */
    @Test
    fun ofSomeoneElse() = capture(MapView.Gallery, dark = false, ListState.Loaded(pins), maps = emptyList(), map = map.copy(owner = owner), moderation = true)

    @Test
    fun ofSomeoneElseDark() = capture(MapView.Blog, dark = true, ListState.Loaded(pins), maps = emptyList(), map = map.copy(owner = owner.copy(bio = null, avatar = null)), moderation = true)

    private val found = SearchState(
        "lake",
        maps = listOf(MapChoice("l", "Lakes of Europe", "🚐", "/anna/lakes/blog")),
        pins = pinsHere(pins.map { PinText(it.id, it.slug, it.name, it.title, it.description, it.tags) }, "lake", "m", "Italy 2026", "/anna/italy"),
        places = listOf(Place("Lake Como", "Lombardy, Italy", 46.0, 9.2)),
    )

    @Test
    fun blogSearch() = capture(MapView.Blog, dark = false, ListState.Loaded(pins), search = found)

    @Test
    fun gallerySearchDark() = capture(MapView.Gallery, dark = true, ListState.Loaded(pins), search = found)

    /** A pin opens on its page and another map on its own address; "New map" opens the form. */
    @Test
    fun searchOpensWhatItFound() {
        val went = mutableListOf<String>()
        capture(MapView.Gallery, dark = false, ListState.Loaded(pins), onNavigate = { went += it }, search = found.copy(commands = searchCommands(SearchPlace(MapView.Gallery, map.views, map.path, member = true, signedIn = true), "new map")), picture = false)
        compose.onAllNodesWithText("A long walk along the lake to the next village").onLast().performClick()
        compose.onNodeWithText("Lakes of Europe").performClick()
        assertEquals(listOf("/anna/italy/pin/lake", "/anna/lakes/blog"), went)
        compose.onNodeWithText("New map").performClick()
        compose.onNodeWithText("Create").assertExists()
    }

    @Test
    fun blogSummaries() = capture(MapView.Blog, dark = false, ListState.Loaded(pins), summaries = summaries)

    @Test
    fun blogSummariesDark() = capture(MapView.Blog, dark = true, ListState.Loaded(pins), summaries = summaries)

    /** Once scrolled, only the logo stays in view. */
    @Test
    fun galleryScrolled() = capture(MapView.Gallery, dark = false, ListState.Loaded(pins)) { scrollOn() }

    @Test
    fun blogScrolledDark() = capture(MapView.Blog, dark = true, ListState.Loaded(pins)) { scrollOn() }

    /** A tap on the logo opens the bar, a second one leads to the map, and scrolling on closes it. */
    @Test
    fun blogToolbar() {
        val went = mutableListOf<String>()
        capture(MapView.Blog, dark = false, ListState.Loaded(pins), onNavigate = { went += it }) {
            scrollOn()
            compose.onNodeWithContentDescription("Show toolbar").performClick()
        }
        compose.onNodeWithContentDescription("Curolia").performClick()
        compose.onNodeWithContentDescription("Map settings").performClick()
        assertEquals(listOf("/anna/italy/map", "/anna/italy/settings"), went)
        scrollOn()
        compose.onNodeWithContentDescription("Show toolbar").assertExists()
        compose.onNodeWithContentDescription("Account").assertDoesNotExist()
    }

    /** The account menu is there without the map, which may be turned off. */
    @Test
    fun accountMenu() {
        val went = mutableListOf<String>()
        capture(MapView.Blog, dark = false, ListState.Loaded(pins), onNavigate = { went += it }, map = map.copy(views = setOf(MapView.Blog))) {
            scrollOn()
            compose.onNodeWithContentDescription("Show toolbar").performClick()
            compose.onNodeWithContentDescription("Account").performClick()
        }
        compose.onNodeWithText("Settings").performClick()
        assertEquals(listOf("/settings"), went)
    }

    /** A visitor who is not signed in gets the sign in instead of a menu. */
    @Test
    fun accountOfAVisitor() {
        val went = mutableListOf<String>()
        capture(MapView.Gallery, dark = true, ListState.Loaded(pins), onNavigate = { went += it }, maps = emptyList(), account = ListAccount(signedIn = false), map = map.copy(name = "Three months along the coast of the Mediterranean"))
        compose.onNodeWithContentDescription("Account").performClick()
        assertEquals(listOf("/login"), went)
    }

    @Test
    fun galleryToolbarDark() = capture(MapView.Gallery, dark = true, ListState.Loaded(pins)) {
        scrollOn()
        compose.onNodeWithContentDescription("Show toolbar").performClick()
    }

    private fun scrollOn() {
        compose.onRoot().performTouchInput { swipeUp(startY = height * 0.7f, endY = height * 0.4f) }
        compose.waitForIdle()
    }

    /** Photos lie in the web's rows, with none larger than the others for being the first. */
    @Test
    fun blogPhotos() = capture(
        MapView.Blog,
        dark = false,
        ListState.Loaded(listOf(ListPin("1", "1", "A day of photos", "2026-03-04", photos = listOf(tall, wide, wide, wide, tall, tall, wide)))),
    )

    @Test
    fun blogPhotoOpen() = capture(MapView.Blog, dark = false, ListState.Loaded(pins), openPhoto = "1" to 1)

    /** A tapped photo opens over the list; only the title and the button open the pin. */
    @Test
    fun aPhotoOpensInTheViewer() {
        var went: String? = null
        compose.setContent {
            CuroliaTheme(dark = false) {
                Box(Modifier.size(390.dp, 844.dp)) {
                    ListScreen(
                        MapView.Blog,
                        map,
                        ListState.Loaded(pins.take(1)),
                        onNavigate = { went = it },
                        onRetry = {},
                        onLink = {},
                        photo = { photo, modifier, whole -> Box(modifier.testTag("${photo.id}${if (whole) " whole" else ""}")) },
                    )
                }
            }
        }
        compose.onNodeWithTag("t").performScrollTo().performClick()
        compose.onNodeWithText("2 of 3").assertExists()
        assertNull(went)
        compose.onNodeWithContentDescription("Close photo").performClick()
        compose.onNodeWithText("2 of 3").assertDoesNotExist()
        compose.onNodeWithText("Pin details").performScrollTo().performClick()
        assertEquals("/anna/italy/pin/trastevere", went)
    }

    @Test
    fun empty() = capture(MapView.Gallery, dark = false, ListState.Loaded(emptyList()))

    @Test
    fun failed() = capture(MapView.Blog, dark = false, ListState.Failed)

    @Test
    fun filtered() = capture(MapView.Gallery, dark = false, ListState.Loaded(pins), filter = setOf("t1"))

    @Test
    fun orders() = capture(MapView.Blog, dark = false, ListState.Loaded(pins), sort = ListSort(ListOrder.Alphabetical), opened = ListMenu.Order)

    @Test
    fun tags() = capture(MapView.Gallery, dark = true, ListState.Loaded(pins), filter = setOf("t1"), opened = ListMenu.Tags)

    /** Who may change the map sees all of its tags, with a pencil on each and "New tag…". */
    @Test
    fun tagsToChange() = capture(MapView.Blog, dark = false, ListState.Loaded(pins), opened = ListMenu.Tags, canEdit = true, mapTags = mapTags)

    @Test
    fun mapsWithNewMap() = capture(MapView.Gallery, dark = false, ListState.Loaded(pins), opened = ListMenu.Maps)

    @Test
    fun editTag() = capture(MapView.Gallery, dark = false, ListState.Loaded(pins), canEdit = true, mapTags = mapTags, openForm = SheetForm.edit(mapTags.last()))

    private val mapTags = listOf(
        PinTag("t1", "Food", "🍝", 0xFF6366F1.toInt()),
        PinTag("t9", "Someday", null, 0xFF2D6A5D.toInt()),
    )

    private fun capture(
        view: MapView,
        dark: Boolean,
        state: ListState,
        sort: ListSort = ListSort(),
        filter: Set<String> = emptySet(),
        opened: ListMenu? = null,
        maps: List<MapChoice> = listOf(MapChoice("m", "Italy 2026", "🍝", "/anna/italy")),
        openPhoto: Pair<String, Int>? = null,
        map: ListMap = this.map,
        summaries: Map<String, PinSummary> = emptyMap(),
        account: ListAccount = ListAccount(person = "Anna", avatar = "https://example.com/anna.jpg", unread = 2),
        onNavigate: (String) -> Unit = {},
        canEdit: Boolean = false,
        mapTags: List<PinTag> = emptyList(),
        openForm: SheetForm? = null,
        moderation: Boolean = false,
        search: SearchState? = null,
        picture: Boolean = true,
        before: () -> Unit = {},
    ) {
        compose.setContent {
            CuroliaTheme(dark = dark) {
                CompositionLocalProvider(LocalModeration provides if (moderation) Moderation({}, {}) else null) { Box(Modifier.size(390.dp, 844.dp)) {
                    ListScreen(
                        view,
                        map,
                        state,
                        onNavigate = onNavigate,
                        onRetry = {},
                        onLink = {},
                        // A photo is its place in the page here, so the picture needs no network.
                        photo = { _, modifier, _ -> Box(modifier.background(MaterialTheme.colorScheme.outlineVariant)) },
                        sort = sort,
                        filter = filter,
                        opened = opened,
                        maps = maps,
                        account = account,
                        openPhoto = openPhoto,
                        summaries = summaries,
                        canEdit = canEdit,
                        mapTags = mapTags,
                        openForm = openForm,
                        search = search,
                    )
                } }
            }
        }
        before()
        if (picture) compose.onRoot().captureRoboImage()
    }
}
