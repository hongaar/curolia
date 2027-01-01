package com.curolia.app.ui.list

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The first four have the same cases as `masonry-layout.test.ts` of the web. */
@RunWith(RobolectricTestRunner::class)
class MasonryTest {
    @get:Rule
    val compose = createComposeRule()

    private val width = 300
    private val landscape = 400
    private val portrait = 575

    private fun columnsOf(heights: List<Int>, count: Int): List<Int> {
        val grid = MasonryColumns(count, width)
        return heights.map { grid.place(it).column }
    }

    @Test
    fun `fills rows from left to right when cards are equally tall`() {
        assertEquals(listOf(0, 1, 2, 0, 1, 2, 0), columnsOf(List(7) { landscape }, 3))
    }

    @Test
    fun `keeps the next row in order after one portrait photo`() {
        val row = listOf(landscape, landscape, portrait, landscape)
        assertEquals(listOf(0, 1, 2, 3, 0, 1, 2, 3), columnsOf(row + row, 4))
    }

    @Test
    fun `passes over a column that is much taller than the others`() {
        assertEquals(listOf(0, 1, 2, 1), columnsOf(listOf(1000, landscape, landscape, landscape), 3))
    }

    @Test
    fun `never starts a card far above one that comes before it`() {
        for (count in 2..5) {
            val grid = MasonryColumns(count, width)
            var lowest = 0
            for (i in 0 until 200) {
                val top = grid.place(200 + (i * 97) % 400).top
                assertTrue(top >= lowest - width * 0.6f)
                lowest = maxOf(lowest, top)
            }
        }
    }

    @Test
    fun `composes only the cards near the screen and scrolls to the last one`() {
        val composed = mutableSetOf<Int>()
        compose.setContent {
            Box(Modifier.size(360.dp, 640.dp)) {
                MasonryGrid(
                    items = (1..750).toList(),
                    key = { it.toString() },
                    columns = 2,
                    gap = 10.dp,
                    below = 10.dp,
                    side = 16.dp,
                    bottom = 80.dp,
                    header = { Text("Header") },
                ) {
                    composed += it
                    Box(Modifier.fillMaxWidth().height((150 + it * 37 % 120).dp)) { Text("Card $it") }
                }
            }
        }
        compose.onNodeWithText("Card 1").assertIsDisplayed()
        assertTrue("${composed.size} cards were composed", composed.size < 20)

        // Often enough, because the cards further down are only guessed at first.
        repeat(200) {
            compose.onNode(hasScrollAction()).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 600f) }
            compose.waitForIdle()
        }
        compose.onNodeWithText("Card 750").assertIsDisplayed()
        compose.onNodeWithText("Card 1").assertDoesNotExist()
    }
}
