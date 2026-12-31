package com.curolia.app.ui.edit

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.map.PinTag
import com.curolia.app.ui.map.parseHexColor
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
    private val draft = PinDraft(
        "Dinner in Trastevere", "2026-03-04", null,
        "The **best** carbonara of the trip, at a place *Anna* found.\n\n## What we ate\n- Carbonara\n- Artichokes",
        setOf("t1"),
    )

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
    @Config(qualifiers = "w360dp-h800dp-mdpi")
    fun end() = capture(dark = false, PinEditState.Editing(tags, draft), height = 800)

    @Test
    @Config(qualifiers = "w360dp-h800dp-mdpi")
    fun deleting() = capture(dark = true, PinEditState.Editing(tags, draft, deleting = true), height = 800)

    @Test
    fun empty() = capture(dark = false, PinEditState.Editing(emptyList(), PinDraft()))

    @Test
    fun failed() = capture(dark = false, PinEditState.Failed)

    private fun capture(dark: Boolean, state: PinEditState, height: Int = 720) {
        compose.setContent {
            CuroliaTheme(dark = dark) {
                Box(Modifier.size(360.dp, height.dp)) {
                    PinEditScreen(state, onDraft = {}, onBack = {}, onRetry = {}, onMore = {}, onDelete = {}, onSave = {})
                }
            }
        }
        compose.onRoot().captureRoboImage()
    }
}
