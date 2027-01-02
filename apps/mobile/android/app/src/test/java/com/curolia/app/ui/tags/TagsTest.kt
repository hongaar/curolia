package com.curolia.app.ui.tags

import com.curolia.app.ui.map.PinTag
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TagsTest {
    /** The grid `PRESET_PIN_TAG_COLOR_GRID` of `apps/web/src/lib/preset-pin-tag-colors.ts` gives. */
    @Test
    fun theColorsAreTheWebs() {
        assertEquals(
            listOf(
                listOf("#f7dede", "#f7f1de", "#ebf7de", "#def7e4", "#def7f7", "#dee4f7", "#ebdef7", "#f7def1"),
                listOf("#efa9a9", "#efdda9", "#ccefa9", "#a9efbb", "#a9efef", "#a9bbef", "#cca9ef", "#efa9dd"),
                listOf("#e75f5f", "#e7c55f", "#a3e75f", "#5fe781", "#5fe7e7", "#5f81e7", "#a35fe7", "#e75fc5"),
                listOf("#d32222", "#d3a622", "#7ad322", "#22d34e", "#22d3d3", "#224ed3", "#7a22d3", "#d322a6"),
                listOf("#812222", "#816922", "#528122", "#2d6a5d", "#228181", "#223a81", "#522281", "#812269"),
            ),
            TAG_COLORS,
        )
    }

    @Test
    fun aNewTagStartsWithOneOfTheColors() {
        repeat(20) { assertTrue(randomTagColor(Random(it)) in TAG_COLORS.flatten()) }
    }

    @Test
    fun aTagIsSavedAsTheWebSavesIt() {
        val fields = tagFields(TagDraft(" Food ", "#e75f5f", " 🍝 "))
        assertEquals("Food", fields.getString("name"))
        assertEquals("#e75f5f", fields.getString("color"))
        assertEquals("🍝", fields.getString("icon_emoji"))
        assertTrue(tagFields(TagDraft("Food", "#e75f5f", " ")).isNull("icon_emoji"))
    }

    @Test
    fun aTagNeedsAName() {
        assertFalse(TagDraft(name = "  ").ready)
        assertTrue(TagDraft(name = "Food").ready)
    }

    @Test
    fun theFormStartsWithTheTag() {
        assertEquals(TagDraft("Food", "#6366f1", "🍝"), draftOf(PinTag("t1", "Food", "🍝", 0xFF6366F1.toInt())))
        // A tag whose color cannot be read gets the default one.
        assertEquals(TagDraft("Plain", DEFAULT_TAG_COLOR, ""), draftOf(PinTag("t3", "Plain", null, null)))
        assertEquals("#00ff0a", hexOf(0xFF00FF0A.toInt()))
    }
}
