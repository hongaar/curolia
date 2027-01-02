package com.curolia.app.ui.pin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.emoji.Emoji
import com.curolia.app.ui.emoji.EmojiGroup
import com.curolia.app.ui.map.PinTag
import com.curolia.app.ui.map.parseHexColor
import androidx.compose.runtime.CompositionLocalProvider
import com.curolia.app.ui.moderation.LocalModeration
import com.curolia.app.ui.moderation.Moderation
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
class PinScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val pin = PinDetail(
        id = "1",
        slug = "trastevere",
        title = "Dinner in Trastevere",
        date = "2026-03-04",
        endDate = "2026-03-06",
        description = "The **best** carbonara of the trip, at a place *Anna* found.\n\n" +
            "## What we ate\n- Carbonara\n- Artichokes\n\nSee [the menu](https://example.com).",
        place = "Via della Scala, Rome, Italy",
        tags = listOf(
            PinTag("t1", "Food", "🍝", parseHexColor("#6366f1")),
            PinTag("t2", "Evening", null, parseHexColor("#fde68a")),
        ),
        photos = listOf(
            PinPhoto("a", "", 4000, 3000),
            PinPhoto("b", "", 3000, 4000),
            PinPhoto("c", "", 4000, 3000),
            PinPhoto("d", "", 4000, 2250),
            PinPhoto("e", "", 3000, 4000),
        ),
        links = listOf(
            PinLink("l1", "https://example.com/menu", "Da Enzo al 29", "example.com", "A small trattoria with tables on the street.", "https://example.com/menu.jpg"),
            PinLink("l2", "https://maps.example/x", "Trastevere", "maps.example"),
        ),
        trip = TripPlace(
            3, 12, TripStop("colosseum", "The Colosseum at sunrise"), TripStop("vatican", "Vatican"),
            // Two pins on the first day, the open pin two days later, then a longer way to the last.
            stops = listOf(
                TimelineStop("arrival", "Arrival", null, "2026-03-02"),
                TimelineStop("colosseum", "The Colosseum at sunrise", parseHexColor("#f59e0b"), "2026-03-02"),
                TimelineStop("trastevere", "Dinner in Trastevere", parseHexColor("#6366f1"), "2026-03-04"),
                TimelineStop("vatican", "Vatican", parseHexColor("#10b981"), "2026-03-04"),
                TimelineStop("lake", "The lake", null, "2026-03-09"),
            ),
        ),
        footer = "Modified 6 Mar 2026, 21:14 by Anna",
        weather = PinWeather("⛅", "Cloudy", "18°C"),
    )

    @Test
    fun light() = capture(dark = false, PinState.Loaded(pin))

    @Test
    fun dark() = capture(dark = true, PinState.Loaded(pin))

    /** On a whole phone screen, so that the rows of photos are in the picture. */
    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun photos() = capture(dark = false, PinState.Loaded(pin.copy(description = null, place = null)))

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun photosDark() = capture(dark = true, PinState.Loaded(pin.copy(description = null, place = null)))

    @Test
    fun links() = capture(dark = false, PinState.Loaded(pin.copy(description = null, photos = emptyList(), tags = emptyList())))

    @Test
    fun linksDark() = capture(dark = true, PinState.Loaded(pin.copy(description = null, photos = emptyList(), tags = emptyList())))

    private val reactions = PinReactions(
        listOf(Reaction("👍", 3, mine = true), Reaction("🔥", 1)),
        canReact = true,
    )

    // Written long ago, so that the pictures do not change with the day they are drawn on.
    private val comments = PinComments(
        listOf(
            PinComment("a", "Anna", "The carbonara here was the best of the whole trip.", "2020-03-06T21:20:00+00:00", mine = true, picture = "https://example.com/anna.jpg", profile = "/anna"),
            PinComment("b", "Ben", "Adding this to my list!", "2020-03-07T08:00:00+00:00", authorId = "ben-id"),
        ),
        canComment = true,
    )
    private val discussed = pin.copy(description = null, photos = emptyList(), links = emptyList(), trip = null, reactions = reactions, comments = comments)

    @Test
    fun reactions() = capture(dark = false, PinState.Loaded(discussed))

    @Test
    fun reactionsDark() = capture(dark = true, PinState.Loaded(discussed))

    /** Someone else's pin: it can be reported, and so can the comments of others. */
    @Test
    fun ofSomeoneElse() = capture(dark = false, PinState.Loaded(discussed), mayEdit = false, moderation = true)

    @Test
    fun ofSomeoneElseDark() = capture(dark = true, PinState.Loaded(discussed), mayEdit = false, moderation = true)

    @Test
    fun reportPin() = capture(dark = false, PinState.Loaded(discussed.copy(reactions = null, comments = null)), mayEdit = false, moderation = true)

    private val enriched = pin.copy(
        description = null,
        photos = emptyList(),
        links = emptyList(),
        trip = null,
        article = PinArticle(
            "Colosseum",
            "The Colosseum is an elliptical amphitheatre in the centre of the city of Rome, Italy, just east of the Roman Forum. It is the largest ancient amphitheatre ever built.",
            "https://it.wikipedia.org/wiki/Colosseo",
            thumbnail = "https://example.com/colosseum.jpg",
            language = "IT",
        ),
        route = PinRoute("hiking · 12.4 km · 380 m ascent"),
    )

    private val musical = pin.copy(
        description = null,
        photos = emptyList(),
        links = emptyList(),
        trip = null,
        music = PinMusic("Roma Capoccia", "Antonello Venditti", "https://open.spotify.com/track/abc", cover = "https://example.com/cover.jpg"),
    )

    @Test
    fun music() = capture(dark = false, PinState.Loaded(musical))

    @Test
    fun musicDark() = capture(dark = true, PinState.Loaded(musical))

    private val linked = pin.copy(
        description = null,
        photos = emptyList(),
        links = emptyList(),
        trip = null,
        linkedPlace = LinkedPlace(
            "monument",
            3,
            "The Colosseum is an elliptical amphitheatre in the centre of the city of Rome, Italy, just east of the Roman Forum.",
        ),
    )

    @Test
    fun linkedPlace() = capture(dark = false, PinState.Loaded(linked))

    @Test
    fun linkedPlaceDark() = capture(dark = true, PinState.Loaded(linked))

    private val place = PlaceDetails(
        line = listOf(PlaceWord("Restaurant"), PlaceWord("Italian"), PlaceWord("Wheelchair friendly", true), PlaceWord("Dogs unwelcome", false)),
        rows = listOf(
            PlaceRow("dietary_options", "Vegetarian · Vegan"),
            PlaceRow("opening_hours", "Mo-Fr 12:00-15:00\nSa 19:00-23:00"),
            PlaceRow("phone", "+39 06 123 4567", "tel:+39061234567"),
            PlaceRow("website", "daenzo.example/menu", "https://daenzo.example/menu"),
            PlaceRow("email", "ciao@daenzo.example", "mailto:ciao@daenzo.example"),
        ),
        sources = listOf("Points of interest"),
    )
    private val directions = PinDirections("https://www.google.com/maps/dir/?api=1&destination=41.9%2C12.5", "Google Maps")

    /** A pin of a known place, for someone with the Directions plugin: the button stands in the row above the title. */
    private val known = pin.copy(description = "The best carbonara of the trip.", photos = emptyList(), links = emptyList(), trip = null, tags = emptyList(), placeDetails = place, directions = directions)

    @Test
    fun placeDetails() = capture(dark = false, PinState.Loaded(known))

    @Test
    fun placeDetailsDark() = capture(dark = true, PinState.Loaded(known))

    /** With a cover, the Directions button floats on it beside Edit. */
    @Test
    fun directionsOnTheCover() = capture(dark = false, PinState.Loaded(pin.copy(directions = directions, placeDetails = place.copy(rows = emptyList()))))

    private val emoji = listOf(
        EmojiGroup("Smileys & emotion", "😀 😃 😄 😁 😆 😅 🤣 😂 🙂 🙃 😉 😊 😇 🥰 😍 🤩 😘 😗 😚 😙".split(" ").map { Emoji(it, "face") }),
        EmojiGroup("Food & drink", "🍇 🍈 🍉 🍊 🍋 🍌 🍍 🥭 🍎 🍏 🍐 🍑".split(" ").map { Emoji(it, "fruit") }),
    )

    @Test
    fun emojiPicker() = capture(dark = false, PinState.Loaded(discussed), pickingEmoji = true)

    @Test
    fun emojiPickerDark() = capture(dark = true, PinState.Loaded(discussed), pickingEmoji = true)

    @Test
    fun sections() = capture(dark = false, PinState.Loaded(enriched))

    @Test
    fun sectionsDark() = capture(dark = true, PinState.Loaded(enriched))

    @Test
    fun viewer() = capture(dark = false, PinState.Loaded(pin), openPhoto = 1)

    @Test
    fun bare() = capture(dark = false, PinState.Loaded(PinDetail("2", "x", null)), mayEdit = false)

    @Test
    fun failed() = capture(dark = false, PinState.Failed)

    private fun capture(dark: Boolean, state: PinState, mayEdit: Boolean = true, openPhoto: Int? = null, pickingEmoji: Boolean = false, moderation: Boolean = false) {
        compose.setContent {
            CuroliaTheme(dark = dark) {
                CompositionLocalProvider(LocalModeration provides if (moderation) Moderation({}, {}) else null) { Box(Modifier.size(360.dp, 640.dp)) {
                    PinScreen(
                        state,
                        onBack = {},
                        onEdit = if (mayEdit) ({}) else null,
                        onRetry = {},
                        onPin = {},
                        onLink = {},
                        // A photo is its place in the page here, so the picture needs no network.
                        photo = { photo, modifier, whole ->
                            val place = if (whole) modifier.wrapContentSize().fillMaxWidth().aspectRatio(photo.shape) else modifier
                            Box(place.background(MaterialTheme.colorScheme.outlineVariant))
                        },
                        openPhoto = openPhoto,
                        pickingEmoji = pickingEmoji,
                        emoji = emoji,
                    )
                } }
            }
        }
        compose.onRoot().captureRoboImage()
    }
}
