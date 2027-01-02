package com.curolia.app.ui.list

import com.curolia.app.ui.map.PinTag
import com.curolia.app.ui.pin.StoredPhoto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ListDataTest {
    private val pins = listOf(
        ListPin("b", "second", "banana", date = "2026-03-04", createdAt = "2026-01-03"),
        ListPin("a", "first", "Cherry", date = "2026-03-04", createdAt = "2026-01-01"),
        ListPin("c", "third", "apple", date = "2026-03-01", createdAt = "2026-01-02"),
        ListPin("d", "undated", null, createdAt = "2026-01-04"),
    )

    private fun ids(sort: ListSort) = orderedPins(pins, sort).joinToString("") { it.id }

    @Test
    fun `by day, pins without a day come last in both directions`() {
        assertEquals("cabd", ids(ListSort()))
        assertEquals("abcd", ids(ListSort(newestFirst = true)))
    }

    @Test
    fun `by name, without minding capitals`() {
        assertEquals("cbad", ids(ListSort(ListOrder.Alphabetical)))
        assertEquals("dabc", ids(ListSort(ListOrder.Alphabetical, newestFirst = true)))
    }

    @Test
    fun `by when the pin was made`() {
        assertEquals("acbd", ids(ListSort(ListOrder.Created)))
        assertEquals("dbca", ids(ListSort(ListOrder.Created, newestFirst = true)))
    }

    @Test
    fun `the direction is worded as on the web`() {
        assertEquals("Oldest first", ListSort().directionLabel)
        assertEquals("Newest first", ListSort(newestFirst = true).directionLabel)
        assertEquals("A–Z", ListSort(ListOrder.Alphabetical).directionLabel)
        assertEquals("Z–A", ListSort(ListOrder.Alphabetical, newestFirst = true).directionLabel)
    }

    @Test
    fun `the cover is the marked photo, else the first`() {
        val first = StoredPhoto("1", "a", null, null, null, cover = false)
        val marked = StoredPhoto("2", "b", null, null, null, cover = true)
        assertEquals(marked, coverPhoto(listOf(first, marked)))
        assertEquals(first, coverPhoto(listOf(first)))
        assertNull(coverPhoto(emptyList()))
    }

    @Test
    fun `photos are grouped by pin in their order`() {
        val byPin = photosByPin(
            """[{"id":"1","pin_id":"a","storage_path":"x/1","external_ref":null,"width":null,"height":null,"is_cover":false},
                {"id":"2","pin_id":"b","storage_path":"x/2","external_ref":null,"width":null,"height":null,"is_cover":false},
                {"id":"3","pin_id":"a","storage_path":"x/3","external_ref":null,"width":null,"height":null,"is_cover":true}]""",
        )
        assertEquals(listOf("1", "3"), byPin.getValue("a").map { it.id })
        assertEquals(listOf("2"), byPin.getValue("b").map { it.id })
    }

    @Test
    fun `reads pins and counts photos in words`() {
        val pin = parseListPins(
            """[{"id":"p","slug":"rome","title":null,"date":"2026-03-04","end_date":null,"description":" Hello ",
                "created_at":"2026-01-01T10:00:00+00:00","pin_tags":[{"tags":{"id":"t","name":"Food","color":"#6366f1","icon_emoji":null}}]}]""",
        ).single()
        assertEquals("Untitled pin", pin.name)
        assertEquals("Hello", pin.description)
        assertEquals(listOf("Food"), pin.tags.map { it.name })
        assertNull(photoCount(0))
        assertEquals("1 photo", photoCount(1))
        assertEquals("12 photos", photoCount(12))
    }

    @Test
    fun `another order starts in its usual direction`() {
        val sort = ListSort(newestFirst = true)
        assertEquals(ListSort(ListOrder.Created, newestFirst = true), sort.orderedBy(ListOrder.Created))
        assertEquals(ListSort(ListOrder.Alphabetical), sort.orderedBy(ListOrder.Alphabetical))
    }

    @Test
    fun `a kept sort is read back, and anything else is the usual sort`() {
        for (sort in listOf(ListSort(), ListSort(ListOrder.Created, true), ListSort(ListOrder.Alphabetical, true))) {
            assertEquals(sort, parseListSort(sort.stored))
        }
        assertEquals(ListSort(), parseListSort(null))
        assertEquals(ListSort(), parseListSort("Sideways:asc"))
        assertEquals(ListSort(), parseListSort("nonsense"))
    }

    @Test
    fun `tags are listed once by name and keep the pins that carry any of them`() {
        val food = PinTag("f", "food", null, null)
        val art = PinTag("a", "Art", null, null)
        val pins = listOf(
            ListPin("1", "one", "One", tags = listOf(food)),
            ListPin("2", "two", "Two", tags = listOf(food, art)),
            ListPin("3", "three", "Three"),
        )
        assertEquals(listOf(art, food), tagsOf(pins))
        assertEquals(listOf("2"), pinsWithTags(pins, setOf("a")).map { it.id })
        assertEquals(listOf("1", "2"), pinsWithTags(pins, setOf("a", "f")).map { it.id })
        assertEquals(pins, pinsWithTags(pins, emptySet()))
    }

    @Test
    fun `counts reactions and comments by pin, with at most four reactions`() {
        val reactions = listOf("👍", "👍", "🎉", "🔥", "👏", "✨").withIndex()
            .joinToString(",", "[", "]") { (index, emoji) -> """{"id":"$index","pin_id":"a","user_id":null,"emoji":"$emoji"}""" }
        val summaries = pinSummaries(reactions, """[{"pin_id":"a"},{"pin_id":"b"},{"pin_id":"b"}]""")
        assertEquals(listOf("👍" to 2, "🎉" to 1, "🔥" to 1, "👏" to 1), summaries.getValue("a").reactions.map { it.emoji to it.count })
        assertEquals("1 comment", summaries.getValue("a").commentCount)
        assertEquals("2 comments", summaries.getValue("b").commentCount)
        assertNull(summaries["c"])
        assertNull(PinSummary().commentCount)
    }

    @Test
    fun `reads who made the map`() {
        assertEquals(ListOwner("Anna", null, null, "/anna"), parseOwner("""{"name":"Anna","bio":null,"avatar":null,"path":"/anna"}"""))
    }
}
