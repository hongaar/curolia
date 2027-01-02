package com.curolia.app.ui.mapsettings

import com.curolia.app.ui.emoji.Emoji
import com.curolia.app.ui.emoji.EmojiGroup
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
@Config(qualifiers = "w360dp-h1900dp-mdpi")
class MapSettingsScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val settings = MapSettings(
        name = "Japan 2025",
        icon = "🗾",
        style = MapStyle.Street,
        terrain = true,
        satelliteLabels = false,
        description = "Three weeks from Tokyo to Kyushu by train.",
        views = ViewChoices(ViewKind.Map, setOf(ViewKind.Map, ViewKind.Blog)),
        route = true,
    )
    private val editing = MapSettingsState.Editing(settings)

    @Test
    fun light() = capture(dark = false, editing)

    @Test
    fun dark() = capture(dark = true, editing)

    @Test
    fun changedAndSaved() = capture(
        dark = false,
        editing.copy(
            draft = settings.copy(style = MapStyle.Satellite, satelliteLabels = true, views = ViewChoices(ViewKind.Gallery, setOf(ViewKind.Gallery))),
            notice = "Map settings saved",
        ),
        cover = MapCoverState(MapCover(), notice = "Cover photo removed"),
    )

    @Test
    fun notTheOwner() = capture(dark = false, editing, owner = false)

    /** The icon is chosen from every emoji, in a sheet. */
    @Test
    fun choosingTheIcon() = capture(dark = false, editing, height = 640, pickingIcon = true)

    @Test
    fun failed() = capture(dark = false, MapSettingsState.Failed, height = 640)

    private fun capture(dark: Boolean, state: MapSettingsState, owner: Boolean = true, height: Int = 1900, cover: MapCoverState = MapCoverState(MapCover("photo")), pickingIcon: Boolean = false) {
        compose.setContent {
            CuroliaTheme(dark = dark) {
                Box(Modifier.size(360.dp, height.dp)) {
                    MapSettingsScreen(
                        state = state,
                        owner = owner,
                        onDraft = {},
                        onSave = {},
                        onRetry = {},
                        onBack = {},
                        cover = { icon ->
                            MapCoverField(
                                state = cover,
                                icon = icon,
                                enabled = owner,
                                onUpload = {},
                                onChoose = {},
                                onRemove = {},
                                photo = { _, modifier -> Box(modifier.background(MaterialTheme.colorScheme.tertiary)) },
                            )
                        },
                        // Has pictures of its own (MapSharingScreenshotTest).
                        sharing = {},
                        // And so have these (MapPluginsScreenshotTest).
                        plugins = {},
                        pickingIcon = pickingIcon,
                        emoji = listOf(
                            EmojiGroup("Travel & places", "🌍 🌎 🌏 🗺️ 🧭 🏔️ ⛰️ 🌋 🗻 🏕️ 🏖️ 🏜️".split(" ").map { Emoji(it, "place") }),
                        ),
                    )
                }
            }
        }
        compose.onRoot().captureRoboImage()
    }
}
