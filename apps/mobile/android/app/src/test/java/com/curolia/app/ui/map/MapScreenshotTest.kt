package com.curolia.app.ui.map

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.curolia.app.ui.tags.TAG_COLORS
import com.curolia.app.ui.tags.TagDraft
import com.curolia.app.ui.search.FoundPerson
import com.curolia.app.ui.search.FoundPin
import com.curolia.app.ui.search.SearchPlace
import com.curolia.app.ui.search.SearchState
import com.curolia.app.ui.search.searchCommands
import androidx.compose.runtime.CompositionLocalProvider
import com.curolia.app.ui.list.ListOwner
import com.curolia.app.ui.moderation.LocalModeration
import com.curolia.app.ui.moderation.Moderation
import com.curolia.app.ui.theme.CuroliaTheme
import org.junit.Assert.assertEquals
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The controls over the map. The map itself cannot be drawn here; the emulator shows it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MapScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val line get() = timelineItems(
        listOf(
            MapPin("1", "rome", "Rome", 41.9, 12.5, tags.take(1), "2026-03-02", "2026-03-03"),
            MapPin("2", "dinner", "Dinner in Trastevere", 41.9, 12.5, tags.drop(1).take(1), "2026-03-04"),
            MapPin("3", "lisbon", "Lisbon", 38.7, -9.1, emptyList(), "2026-06-20"),
            MapPin("4", "someday", "Someday", 38.7, -9.1),
        ),
        covers = mapOf("2" to "https://example.com/2.jpg"),
        locale = java.util.Locale.UK,
    )

    @Test
    fun timelineHandle() = capture(dark = false, name = "Italy 2026", timeline = MapTimeline())

    @Test
    fun timelineLight() = capture(dark = false, name = "Italy 2026", timeline = MapTimeline(true, line))

    @Test
    fun timelineDark() = capture(dark = true, name = "Italy 2026", timeline = MapTimeline(true, line))

    /** A pin chosen on the timeline opens its sheet over it. */
    @Test
    fun timelinePin() = capture(
        dark = false,
        name = "Italy 2026",
        timeline = MapTimeline(true, line),
        pin = MapPin("2", "dinner", "Dinner in Trastevere", 41.9, 12.5),
    )

    @Test
    fun timelineEmpty() = capture(dark = false, name = "Italy 2026", timeline = MapTimeline(true, emptyList(), "No pins match the current filters."))

    @Test
    fun canAdd() = capture(dark = false, name = "Italy 2026", canAdd = true)

    @Test
    fun addingLight() = capture(dark = false, name = "Italy 2026", canAdd = true, adding = AddingPin())

    @Test
    fun addingDark() = capture(dark = true, name = "Italy 2026", canAdd = true, adding = AddingPin(sending = true))

    @Test
    fun addingFailed() = capture(dark = false, name = "Italy 2026", canAdd = true, adding = AddingPin(problem = "Could not add a pin here."))

    @Test
    fun movingMarker() = capture(dark = false, name = "Italy 2026", canAdd = true, adding = AddingPin(moving = pin))

    @Test
    fun markerMenuLight() = capture(dark = false, name = "Italy 2026", canAdd = true, markerMenu = MarkerMenu.Actions(pin))

    @Test
    fun markerMenuDark() = capture(dark = true, name = "Italy 2026", canAdd = true, markerMenu = MarkerMenu.Actions(pin))

    @Test
    fun markerMenuViewer() = capture(dark = false, name = "Italy 2026", markerMenu = MarkerMenu.Actions(pin))

    @Test
    fun markerTagsLight() = capture(dark = false, name = "Italy 2026", canAdd = true, markerMenu = MarkerMenu.Tags(pin))

    @Test
    fun markerTagsDark() = capture(dark = true, name = "Italy 2026", canAdd = true, markerMenu = MarkerMenu.Tags(pin, problem = "Could not update tags."))

    private fun exploring(category: String? = null, expanded: Boolean = false, fetching: Boolean = false, found: Boolean = true, selected: Int? = null) =
        ExploreModel(parseExplore(EXPLORE_SETUP)).apply {
            this.expanded = expanded
            if (category != null) toggle(category)
            this.fetching = fetching
            view = ExploreView(LngLat(12.5, 41.9), 13.0, 12.4, 41.8, 12.6, 42.0)
            if (found) entries = parseExploreEntries(org.json.JSONArray(EXPLORE_ENTRIES))
            this.selected = selected?.let { entries[it] }
        }

    @Test
    fun exploreChipsLight() = capture(dark = false, name = "Italy 2026", explore = exploring())

    @Test
    fun exploreChipsDark() = capture(dark = true, name = "Italy 2026", explore = exploring())

    @Test
    fun exploreAllChips() = capture(dark = false, name = "Italy 2026", explore = exploring("poi:parks", expanded = true, found = false))

    @Test
    fun explorePlacesLight() = capture(dark = false, name = "Italy 2026", explore = exploring("poi:coffee"))

    @Test
    fun explorePlacesDark() = capture(dark = true, name = "Italy 2026", explore = exploring("poi:coffee"))

    @Test
    fun exploreLoading() = capture(dark = false, name = "Italy 2026", explore = exploring("poi:coffee", fetching = true, found = false))

    @Test
    fun exploreRoutes() = capture(dark = false, name = "Italy 2026", explore = exploring("route:hiking"))

    @Test
    fun exploreNothing() = capture(dark = true, name = "Italy 2026", explore = exploring("route:hiking", found = false))

    @Test
    fun explorePlaceLight() = capture(dark = false, name = "Italy 2026", canAdd = true, explore = exploring("poi:coffee", selected = 0))

    @Test
    fun explorePlaceDark() = capture(dark = true, name = "Italy 2026", canAdd = true, explore = exploring("poi:coffee", selected = 0).apply { problem = "Could not save pin" })

    /** Someone who may not change the map cannot save. */
    @Test
    fun exploreRouteViewer() = capture(dark = false, name = "Italy 2026", explore = exploring("route:hiking", selected = 3))

    @Test
    fun light() = capture(dark = false, name = "Italy 2026")

    @Test
    fun dark() = capture(dark = true, name = "Italy 2026")

    /** The street map stays light in the dark theme, so the gear on it is dark. */
    @Test
    fun darkOnStreetMap() = capture(dark = true, name = "Italy 2026", style = "street")

    @Test
    fun longName() = capture(dark = false, name = "A road trip through all of Scandinavia and back")

    @Test
    fun groupLight() = capture(dark = false, name = "Italy 2026", group = group)

    @Test
    fun groupDark() = capture(dark = true, name = "Italy 2026", group = group)

    @Test
    fun mapsLight() = capture(dark = false, name = "Italy 2026", menu = MapMenu.Maps)

    @Test
    fun mapsDark() = capture(dark = true, name = "Italy 2026", menu = MapMenu.Maps)

    @Test
    fun mapsOfSomeoneElse() = capture(dark = false, name = "Italy 2026", menu = MapMenu.Maps, maps = maps.drop(1))

    /** A menu takes the place of the gear, to report the map or block who made it. */
    @Test
    fun ofSomeoneElse() = capture(dark = false, name = "Italy 2026", maps = maps.drop(1), owner = ListOwner("Ben", null, null, "/ben", "ben-id"))

    @Test
    fun ofSomeoneElseOnSatellite() =
        capture(dark = false, name = "A road trip through all of Scandinavia", style = "satellite", maps = maps.drop(1), owner = ListOwner("Ben", null, null, "/ben", "ben-id"))

    @Test
    fun accountLight() = capture(dark = false, name = "Italy 2026", menu = MapMenu.Account)

    @Test
    fun accountDark() = capture(dark = true, name = "Italy 2026", menu = MapMenu.Account)

    @Test
    fun unreadLight() = capture(dark = false, name = "Italy 2026", avatar = "a", unread = 3)

    @Test
    fun unreadMenuLight() = capture(dark = false, name = "Italy 2026", menu = MapMenu.Account, person = "Anna", avatar = "a", unread = 3)

    @Test
    fun unreadMenuDark() = capture(dark = true, name = "Italy 2026", menu = MapMenu.Account, person = "Anna", unread = 12)

    @Test
    fun accountOfAPerson() = capture(dark = false, name = "Italy 2026", menu = MapMenu.Account, person = "Anna", avatar = "a")

    /** The whole menu fits, down to "Sign out". */
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    @Test
    fun accountOnASmallPhone() =
        capture(dark = false, name = "Italy 2026", menu = MapMenu.Account, person = "android-check-1798835692-4531")

    @Test
    fun accountPicture() = capture(dark = false, name = "Italy 2026", avatar = "a")

    /** On most phones the lowest round buttons fit beside the view switch; the other pictures are too narrow for that. */
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    @Test
    fun cornersBesideTheTabs() = capture(dark = false, name = "Italy 2026", canAdd = true, timeline = MapTimeline())

    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    @Test
    fun cornersAboveTheTimeline() = capture(dark = true, name = "Italy 2026", canAdd = true, timeline = MapTimeline(true, line))

    @Test
    fun creditsLight() = capture(dark = false, name = "Italy 2026", menu = MapMenu.Credits)

    @Test
    fun satelliteCredits() = capture(dark = true, name = "Italy 2026", menu = MapMenu.Credits, style = "satellite")

    /** The logo and the button for the credits suit the map, here the light street map in dark mode. */
    @Test
    fun streetDark() = capture(dark = true, name = "Italy 2026", style = "street")

    @Test
    fun satelliteLight() = capture(dark = false, name = "Italy 2026", style = "satellite")

    @Test
    fun tagsLight() = capture(dark = false, name = "Italy 2026", menu = MapMenu.Tags)

    @Test
    fun tagsDark() = capture(dark = true, name = "Italy 2026", menu = MapMenu.Tags)

    /** Who may change the map gets a pencil on each tag and "New tag…". */
    @Test
    fun tagsToChange() = capture(dark = false, name = "Italy 2026", menu = MapMenu.Tags, canAdd = true)

    @Test
    fun tagsToChangeDark() = capture(dark = true, name = "Italy 2026", menu = MapMenu.Tags, canAdd = true)

    /** A map without tags still has the button for who may make the first. */
    @Test
    fun noTagsYet() = capture(dark = false, name = "Italy 2026", menu = MapMenu.Tags, canAdd = true, tags = emptyList())

    @Test
    fun newTag() = capture(dark = false, name = "Italy 2026", canAdd = true, form = SheetForm.Tag(null, TagDraft(color = "#e7c55f")))

    @Test
    fun editTagDark() = capture(dark = true, name = "Italy 2026", canAdd = true, form = SheetForm.edit(tags.first()))

    @Test
    fun newMap() = capture(dark = false, name = "Italy 2026", form = SheetForm.NewMap)

    @Test
    fun newMapDark() = capture(dark = true, name = "Italy 2026", form = SheetForm.NewMap)

    /** What a form says when its work did not go through. */
    @Test
    fun newMapFailed() = capture(dark = false, name = "Italy 2026", form = SheetForm.NewMap, onNewMap = { _, _, done -> done(NEW_MAP_FAILED) }) {
        compose.onNode(hasText("Map") and hasSetTextAction()).performTextInput("Summer in Sweden")
        compose.onNodeWithText("Create").performClick()
    }

    @Test
    fun aNewTagIsSentAsItWasFilledIn() {
        var sent: Pair<PinTag?, TagDraft>? = null
        capture(dark = false, name = "Italy 2026", canAdd = true, form = SheetForm.Tag(null, TagDraft(color = "#e7c55f")), onSaveTag = { tag, draft, done ->
            sent = tag to draft
            done(null)
        }) {
            compose.onNodeWithText("Create tag").assertIsNotEnabled()
            compose.onNodeWithText("Tag").performTextInput(" Hikes ")
            compose.onNodeWithContentDescription("Color 12").performClick()
            compose.onNodeWithText("Create tag").performClick()
        }
        assertEquals(null to TagDraft(" Hikes ", TAG_COLORS[1][3], ""), sent)
    }

    @Test
    fun filtered() = capture(dark = false, name = "Italy 2026")

    @Test
    fun searchLight() = capture(dark = false, name = "Italy 2026", search = found)

    @Test
    fun searchDark() = capture(dark = true, name = "Italy 2026", search = found)

    /** Before anything is typed: what the search is for, and the actions to start with. */
    @Test
    fun searchEmpty() = capture(dark = false, name = "Italy 2026", search = SearchState(commands = searchCommands(here, "")))

    @Test
    fun searchNothing() = capture(dark = false, name = "Italy 2026", search = SearchState("qqq"))

    /** A page, a map and people, which one letter already finds. */
    @Test
    fun searchEverything() = capture(
        dark = false,
        name = "Italy 2026",
        search = SearchState(
            "s",
            commands = searchCommands(here, "terms"),
            maps = maps.drop(1).take(1),
            people = listOf(FoundPerson("Sanne de Vries", "@sanne", "/sanne", "https://example.com/sanne.jpg"), FoundPerson("sam", null, "/sam", null)),
        ),
    )

    @Test
    fun placeLight() = capture(dark = false, name = "Italy 2026", canAdd = true, place = Place("Trastevere", "Rome, Italy", 41.88, 12.47))

    @Test
    fun placeDark() = capture(dark = true, name = "Italy 2026", place = Place("Trafalgar Square with a name that does not fit on one line", "London, United Kingdom", 51.5, -0.12))

    private val here = SearchPlace(MapView.Map, MapView.entries.toSet(), "/anna/italy", member = true, signedIn = true)

    private val found
        get() = SearchState(
            "tra",
            pins = group.take(2).map { FoundPin(it.id, it.slug, "1", it.name, "Italy 2026", "/anna/italy", it.look) } +
                FoundPin("9", "tram", "2", "Tram 28", "A road trip through all of Scandinavia and back", "/anna/scandinavia", MarkerLook(null, null)),
            places = listOf(
                Place("Trastevere", "Rome, Italy", 41.88, 12.47),
                Place("Trafalgar Square with a name that does not fit on one line", "London, United Kingdom", 51.5, -0.12),
                Place("Tralee", null, 52.27, -9.7),
            ),
        )

    private val maps = listOf(
        MapChoice("1", "Italy 2026", "🍝", "/anna/italy"),
        MapChoice("2", "A road trip through all of Scandinavia and back", "🚐", "/anna/scandinavia"),
        MapChoice("3", "Home", "📔", "/anna/home"),
    )

    private val tags = listOf(
        PinTag("t1", "Food", "🍝", 0xFF6366F1.toInt()),
        PinTag("t2", "Favourites", null, 0xFFFDE68A.toInt()),
        PinTag("t3", "Plain", null, null),
    )

    @Test
    fun pinLight() = capture(dark = false, name = "Italy 2026", pin = pin)

    @Test
    fun pinDark() = capture(dark = true, name = "Italy 2026", pin = pin)

    /** The sheet once the pin's own details are read: its cover, its place in the trip and where it is. */
    @Test
    fun pinDetails() = capture(dark = false, name = "Italy 2026", pin = pin, pinDetail = details, canAdd = true)

    @Test
    fun pinDetailsDark() = capture(dark = true, name = "Italy 2026", pin = pin, pinDetail = details, canAdd = true)

    /** Halfway to the whole screen, with the finger still down: the cover has grown with the sheet. */
    @Test
    fun pinSheetDrawnUp() {
        show(dark = false, name = "Italy 2026", pin = pin, pinDetail = details, canAdd = true)
        compose.onNodeWithContentDescription("Open pin").performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(0f, -18.dp.toPx())) }
        }
        compose.onRoot().captureRoboImage()
    }

    private val details get() = com.curolia.app.ui.pin.PinDetail(
        "1", "trattoria", "Trattoria da Enzo", "2026-03-04", null, "We had **the best** carbonara here.",
        place = "Trastevere, Rome, Italy",
        tags = pin.tags.take(1),
        photos = listOf(com.curolia.app.ui.pin.PinPhoto("a", "a"), com.curolia.app.ui.pin.PinPhoto("b", "b"), com.curolia.app.ui.pin.PinPhoto("c", "c")),
        trip = com.curolia.app.ui.pin.TripPlace(
            2, 3, com.curolia.app.ui.pin.TripStop("arrival", "Arrival"), com.curolia.app.ui.pin.TripStop("lake", "The lake"),
            listOf(
                com.curolia.app.ui.pin.TimelineStop("arrival", "Arrival", null, "2026-03-02"),
                com.curolia.app.ui.pin.TimelineStop("trattoria", "Trattoria da Enzo", 0xFF6366F1.toInt(), "2026-03-04"),
                com.curolia.app.ui.pin.TimelineStop("lake", "The lake", 0xFF10B981.toInt(), "2026-03-09"),
            ),
        ),
    )

    /** A pin with photos that is not read yet: the cover's room is there already. */
    @Test
    fun pinBeforeItsPhoto() = capture(dark = false, name = "Italy 2026", pin = pin.copy(hasPhoto = true))

    @Test
    fun pinBare() = capture(dark = false, name = "Italy 2026", pin = MapPin("3", "untitled", null, 41.9, 12.5))

    private val pin = MapPin(
        "1", "trattoria", "Trattoria da Enzo al 29, the one everybody told us about before we left", 41.9, 12.5,
        listOf(PinTag("t1", "Food", "🍝", 0xFF6366F1.toInt()), PinTag("t2", "Favourites", null, 0xFFFDE68A.toInt()), PinTag("t3", "Plain", null, null)),
        "2026-03-04", "2026-03-09",
        "## Day one\n\nWe had **the best** carbonara here. " + "The queue went round the corner, and it was worth every minute. ".repeat(8),
    )

    /** Every kind of marker the map draws, on the map's own background. */
    @Test
    fun markers() {
        val looks = listOf(
            MarkerLook("🍝", 0xFF6366F1.toInt()),
            MarkerLook("⛰️", 0xFF0F766E.toInt(), badge = 2),
            MarkerLook(null, 0xFFF59E0B.toInt()),
            MarkerLook(null, null, badge = 12),
            MarkerLook("🏛️", null, badge = 128),
            MarkerLook("🍝", 0xFF6366F1.toInt(), selected = true),
            MarkerLook(null, null, badge = 3, selected = true),
        )
        // A photo that fades from one color to another, so its cut and its edge can be told.
        val photo = android.graphics.Bitmap.createBitmap(160, 120, android.graphics.Bitmap.Config.ARGB_8888).also {
            for (x in 0 until 160) for (y in 0 until 120) it.setPixel(x, y, android.graphics.Color.rgb(255 - x, 120 + y, 60 + x))
        }
        val photoLooks = listOf(
            MarkerLook(null, null, photo = "a"),
            MarkerLook("🍝", 0xFF6366F1.toInt(), photo = "b"),
            MarkerLook(null, 0xFFF59E0B.toInt(), badge = 4, photo = "c"),
            MarkerLook("🍝", 0xFF6366F1.toInt(), selected = true, photo = "d"),
        )
        compose.setContent {
            CuroliaTheme(dark = false) {
                val colors = markerColors()
                Column(Modifier.background(MaterialTheme.colorScheme.surfaceVariant).padding(8.dp)) {
                    for (row in looks.chunked(4)) {
                        Row {
                            for (look in row) {
                                Image(markerBitmap(look, colors, LocalDensity.current.density).asImageBitmap(), contentDescription = null)
                            }
                        }
                    }
                    Row {
                        for (look in photoLooks) {
                            Image(markerBitmap(look, colors, LocalDensity.current.density, photo).asImageBitmap(), contentDescription = null)
                        }
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage()
    }

    private val group = listOf(
        MapPin("1", "trattoria", "Trattoria da Enzo", 41.9, 12.5, listOf(PinTag("t1", "Food", "🍝", 0xFF6366F1.toInt()))),
        MapPin("2", "view", "The view from the Gianicolo at sunset, with a very long title", 41.9, 12.5, listOf(PinTag("t4", "Views", null, 0xFFF59E0B.toInt()))),
        MapPin("3", "untitled", null, 41.9, 12.5),
    )

    @Composable
    private fun markerColors() = MarkerColors(
        fill = MaterialTheme.colorScheme.primary.toArgb(),
        badge = MaterialTheme.colorScheme.onBackground.toArgb(),
        onBadge = MaterialTheme.colorScheme.background.toArgb(),
    )

    private fun capture(
        dark: Boolean,
        name: String,
        group: List<MapPin>? = null,
        pin: MapPin? = null,
        pinDetail: com.curolia.app.ui.pin.PinDetail? = null,
        menu: MapMenu? = null,
        person: String? = null,
        avatar: String? = null,
        unread: Int = 0,
        style: String = "auto",
        maps: List<MapChoice> = this.maps,
        search: SearchState? = null,
        place: Place? = null,
        canAdd: Boolean = false,
        adding: AddingPin? = null,
        timeline: MapTimeline? = null,
        tags: List<PinTag> = this.tags,
        form: SheetForm? = null,
        onNewMap: (String, String, (String?) -> Unit) -> Unit = { _, _, done -> done(null) },
        onSaveTag: (PinTag?, TagDraft, (String?) -> Unit) -> Unit = { _, _, done -> done(null) },
        before: () -> Unit = {},
        markerMenu: MarkerMenu? = null,
        explore: ExploreModel? = null,
        owner: ListOwner? = null,
    ) {
        show(dark, name, group, pin, pinDetail, menu, person, avatar, unread, style, maps, search, canAdd, adding, timeline, place, tags, form, onNewMap, onSaveTag, markerMenu, explore, owner)
        before()
        compose.onRoot().captureRoboImage()
    }

    private fun show(
        dark: Boolean,
        name: String,
        group: List<MapPin>? = null,
        pin: MapPin? = null,
        pinDetail: com.curolia.app.ui.pin.PinDetail? = null,
        menu: MapMenu? = null,
        person: String? = null,
        avatar: String? = null,
        unread: Int = 0,
        style: String = "auto",
        maps: List<MapChoice> = this.maps,
        search: SearchState? = null,
        canAdd: Boolean = false,
        adding: AddingPin? = null,
        timeline: MapTimeline? = null,
        place: Place? = null,
        tags: List<PinTag> = this.tags,
        form: SheetForm? = null,
        onNewMap: (String, String, (String?) -> Unit) -> Unit = { _, _, done -> done(null) },
        onSaveTag: (PinTag?, TagDraft, (String?) -> Unit) -> Unit = { _, _, done -> done(null) },
        markerMenu: MarkerMenu? = null,
        explore: ExploreModel? = null,
        owner: ListOwner? = null,
    ) {
        compose.setContent {
            CuroliaTheme(dark = dark) {
                CompositionLocalProvider(LocalModeration provides Moderation({}, {}).takeIf { owner != null }) { Box(Modifier.size(360.dp, 640.dp)) {
                    MapScreen(
                        OpenMap("1", name, "🍝", style, "/anna/italy"),
                        onNavigate = {},
                        owner = owner,
                        canAdd = canAdd,
                        adding = adding,
                        markerMenu = markerMenu,
                        explore = explore,
                        timeline = timeline,
                        photo = { _, modifier -> Box(modifier.background(MaterialTheme.colorScheme.outlineVariant)) },
                        group = group,
                        colors = markerColors(),
                        pin = pin,
                        pinDetail = pinDetail,
                        maps = maps,
                        tags = tags,
                        filter = setOf("t1", "t2"),
                        menu = menu,
                        form = form,
                        onNewMap = onNewMap,
                        onSaveTag = onSaveTag,
                        person = person,
                        avatar = avatar,
                        unread = unread,
                        search = search,
                        place = place,
                        // The real button asks Android for the position; this is how it looks up to Android 16.
                        locate = { RoundButton(LocateIcon, "My location") {} },
                    ) {
                        val ground = when (style) {
                            "street" -> Color(0xFFF8F4F0)
                            "satellite" -> Color(0xFF1C3A4A)
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        Box(Modifier.fillMaxSize().background(ground))
                    }
                } }
            }
        }
    }
}
