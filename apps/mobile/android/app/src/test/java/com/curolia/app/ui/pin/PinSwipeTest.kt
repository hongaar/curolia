package com.curolia.app.ui.pin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTopPositionInRootIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.theme.CuroliaTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** Swiping between the pins of a trip: what shows meanwhile, and where it leads. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PinSwipeTest {
    @get:Rule
    val compose = createComposeRule()

    private val stops = listOf(
        TimelineStop("colosseum", "The Colosseum at sunrise", 0xFFF59E0B.toInt(), "2026-03-02"),
        TimelineStop("trastevere", "Dinner in Trastevere", 0xFF6366F1.toInt(), "2026-03-04"),
        TimelineStop("vatican", "Vatican", 0xFF10B981.toInt(), "2026-03-05"),
    )
    private val tram = PinDetail(
        "2", "trastevere", "Dinner in Trastevere",
        date = "2026-03-04",
        description = "The best carbonara of the trip, at a place Anna found.\n\n" + "And then we walked on along the river.\n\n".repeat(12),
        place = "Rome, Italy",
        photos = listOf(PinPhoto("a", "")),
        trip = TripPlace(2, 3, TripStop("colosseum", "The Colosseum at sunrise"), TripStop("vatican", "Vatican"), stops),
        footer = "Created 4 Mar 2026, 14:05 by Anna",
        mapId = "m",
    )
    private val vatican = tram.ahead("vatican")!!.copy(
        id = "3",
        description = "Early, before the queues.",
        place = "Vatican City",
        photos = listOf(PinPhoto("b", "")),
    )

    private var open by mutableStateOf(tram)
    private val asked = mutableListOf<String>()

    private fun show(dark: Boolean = false, read: Boolean = true) = compose.setContent {
        CuroliaTheme(dark = dark) {
            Box(Modifier.size(360.dp, 640.dp)) {
                PinScreen(
                    PinState.Loaded(open),
                    onBack = {},
                    onEdit = {},
                    onRetry = {},
                    onPin = { asked += it },
                    onLink = {},
                    photo = { photo, modifier, _ -> Box(modifier.background(if (photo.id == "a") Color(0xFFD9A26B) else Color(0xFF7FA7C9))) },
                    neighbor = { slug -> vatican.takeIf { read && slug == "vatican" } },
                )
            }
        }
    }

    /** Drags over the cover photo by a part of the screen's width, and keeps the finger down. */
    private fun drag(part: Float) = compose.onRoot().performTouchInput {
        down(Offset(width * (if (part < 0) 0.9f else 0.1f), height * 0.15f))
        repeat(10) { moveBy(Offset(width * part / 10, 0f)) }
    }

    private fun letGo() = compose.onRoot().performTouchInput { up() }

    @Test
    fun nextPinComesIn() {
        show()
        drag(-0.45f)
        compose.onRoot().captureRoboImage()
    }

    @Test
    fun nextPinComesInDark() {
        show(dark = true)
        drag(-0.45f)
        compose.onRoot().captureRoboImage()
    }

    /** Only its name, day and place in the trip are known. */
    @Test
    fun aPinThatWasNotReadComesIn() {
        show()
        drag(0.6f)
        compose.onRoot().captureRoboImage()
    }

    @Test
    fun aSwipeOpensTheNextPinAtItsTop() {
        show()
        compose.onNodeWithText("Created 4 Mar 2026, 14:05 by Anna").performScrollTo()
        // On the text, as the cover is scrolled out of sight.
        drag(-0.6f)
        letGo()
        compose.onRoot().performTouchInput { advanceEventTime(1) }
        assertEquals(listOf("vatican"), asked)
        open = vatican
        compose.onNodeWithText("Early, before the queues.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").assertTopPositionInRootIsEqualTo(12.dp)
    }

    @Test
    fun aShortSwipeStaysOnThePin() {
        show()
        drag(-0.1f)
        letGo()
        compose.waitForIdle()
        assertEquals(emptyList<String>(), asked)
        compose.onNodeWithText("Dinner in Trastevere").assertIsDisplayed()
    }
}
