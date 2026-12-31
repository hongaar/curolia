package com.curolia.app.ui.pin

import org.junit.Assert.assertEquals
import org.junit.Test

class MarkdownTest {
    @Test
    fun `lines of one paragraph are joined and blank lines part paragraphs`() {
        val blocks = markdownBlocks("One\ntwo\n\nThree")
        assertEquals(listOf("One two", "Three"), blocks.map { block -> block.spans.joinToString("") { it.text } })
    }

    @Test
    fun `headings and lists`() {
        val blocks = markdownBlocks("# Day one\n- Coffee\n* Museum\n2. Dinner\n## Later")
        assertEquals(listOf(1, 0, 0, 0, 2), blocks.map { it.heading })
        assertEquals(listOf(null, "•", "•", "2.", null), blocks.map { it.marker })
        assertEquals("Museum", blocks[2].spans.single().text)
    }

    @Test
    fun `bold, italic, code and links`() {
        assertEquals(
            listOf(
                Span("A "),
                Span("bold", bold = true),
                Span(" and "),
                Span("slanted", italic = true),
                Span(" word, "),
                Span("code", code = true),
                Span(" and a "),
                Span("link", link = "https://example.com"),
                Span("."),
            ),
            markdownSpans("A **bold** and *slanted* word, `code` and a [link](https://example.com)."),
        )
    }

    @Test
    fun `marks without a partner stay as typed`() {
        assertEquals(listOf(Span("2 * 3 = 6")), markdownSpans("2 * 3 = 6"))
        assertEquals(listOf(Span("snake_case and more_of_it")), markdownSpans("snake_case and more_of_it"))
        assertEquals(listOf(Span("a ** b")), markdownSpans("a ** b"))
        assertEquals(listOf(Span("[not a link]")), markdownSpans("[not a link]"))
    }

    @Test
    fun `pictures are left out`() {
        assertEquals(listOf(Span("Before  after")), markdownBlocks("Before ![alt](https://x/y.jpg) after").single().spans)
        assertEquals(emptyList<Block>(), markdownBlocks("![alt](https://x/y.jpg)"))
    }
}
