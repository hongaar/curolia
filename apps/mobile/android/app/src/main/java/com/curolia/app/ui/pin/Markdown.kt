package com.curolia.app.ui.pin

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

/** A run of text in one style. */
data class Span(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val code: Boolean = false,
    val link: String? = null,
)

/** A paragraph, heading or list item of a pin's text. */
data class Block(
    val spans: List<Span>,
    /** 1 to 6 for a heading, 0 for anything else. */
    val heading: Int = 0,
    /** What stands before a list item: "•" or "1.". */
    val marker: String? = null,
)

private val HEADING = Regex("""^\s{0,3}(#{1,6})\s+(.*)$""")
private val BULLET = Regex("""^\s*[-*+]\s+(.*)$""")
private val NUMBERED = Regex("""^\s*(\d+)[.)]\s+(.*)$""")
private val IMAGE = Regex("""!\[[^\]]*]\([^)]*\)""")
private val LINK = Regex("""^\[([^\]]+)]\(([^)\s]+)\)""")

/**
 * The Markdown a pin's text uses, as blocks to draw: paragraphs, headings, lists, bold, italic,
 * code and links. Pictures are left out, and anything else stays as it was typed.
 */
fun markdownBlocks(markdown: String): List<Block> {
    val blocks = mutableListOf<Block>()
    val paragraph = mutableListOf<String>()
    fun endParagraph() {
        if (paragraph.isNotEmpty()) blocks += Block(markdownSpans(paragraph.joinToString(" ")))
        paragraph.clear()
    }
    for (line in markdown.replace(IMAGE, "").lines()) {
        val heading = HEADING.find(line)
        val bullet = BULLET.find(line)
        val numbered = NUMBERED.find(line)
        when {
            line.isBlank() -> endParagraph()
            heading != null -> {
                endParagraph()
                blocks += Block(markdownSpans(heading.groupValues[2]), heading = heading.groupValues[1].length)
            }
            bullet != null -> {
                endParagraph()
                blocks += Block(markdownSpans(bullet.groupValues[1]), marker = "•")
            }
            numbered != null -> {
                endParagraph()
                blocks += Block(markdownSpans(numbered.groupValues[2]), marker = "${numbered.groupValues[1]}.")
            }
            else -> paragraph += line.trim()
        }
    }
    endParagraph()
    return blocks.filter { block -> block.spans.any { it.text.isNotBlank() } }
}

/** One line of Markdown as runs of text. A mark without its closing partner stays as typed. */
fun markdownSpans(line: String): List<Span> {
    val spans = mutableListOf<Span>()
    val plain = StringBuilder()
    var bold = false
    var italic = false
    fun flush() {
        if (plain.isNotEmpty()) spans += Span(plain.toString(), bold, italic)
        plain.clear()
    }
    var at = 0
    while (at < line.length) {
        val rest = line.substring(at)
        val link = if (rest.startsWith("[")) LINK.find(rest) else null
        when {
            link != null -> {
                flush()
                spans += Span(link.groupValues[1], bold, italic, link = link.groupValues[2])
                at += link.value.length
            }
            rest.startsWith("`") && rest.indexOf('`', 1) > 0 -> {
                flush()
                val end = rest.indexOf('`', 1)
                spans += Span(rest.substring(1, end), code = true)
                at += end + 1
            }
            (rest.startsWith("**") || rest.startsWith("__")) && (bold || rest.indexOf(rest.take(2), 2) > 0) -> {
                flush()
                bold = !bold
                at += 2
            }
            (rest[0] == '*' || rest[0] == '_') && !rest.startsWith("**") && !rest.startsWith("__") &&
                (italic || closesItalic(line, at)) -> {
                flush()
                italic = !italic
                at += 1
            }
            else -> {
                plain.append(rest[0])
                at += 1
            }
        }
    }
    flush()
    return spans
}

/** Whether the mark at [at] opens italic text: it touches a word and the same mark comes again. */
private fun closesItalic(line: String, at: Int): Boolean {
    val mark = line[at]
    val next = line.getOrNull(at + 1) ?: return false
    if (next.isWhitespace()) return false
    // An underscore inside a word, as in snake_case, is not a mark.
    if (mark == '_' && line.getOrNull(at - 1)?.isLetterOrDigit() == true) return false
    return line.indexOf(mark, at + 1) > 0
}

/** A pin's text, or another text in Markdown. Links open through [onLink]; [style] is for all but headings. */
@Composable
fun MarkdownText(
    markdown: String,
    onLink: (String) -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onBackground,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
) {
    val linkStyle = SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline)
    Column(modifier) {
        val blocks = markdownBlocks(markdown)
        for ((index, block) in blocks.withIndex()) {
            // The items of one list stand closer together than paragraphs.
            val inList = block.marker != null && blocks.getOrNull(index - 1)?.marker != null
            if (index > 0) Spacer(Modifier.height(if (inList) 4.dp else 10.dp))
            val text = styled(block.spans, linkStyle, onLink)
            val blockStyle = when (block.heading) {
                0 -> style
                1 -> MaterialTheme.typography.titleLarge
                else -> MaterialTheme.typography.titleMedium
            }
            val weight = if (block.heading > 0) FontWeight.SemiBold else null
            if (block.marker == null) {
                Text(text, style = blockStyle, fontWeight = weight, color = color)
            } else {
                Row {
                    Text(
                        block.marker,
                        style = blockStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(24.dp),
                    )
                    Text(text, style = blockStyle, color = color)
                }
            }
        }
    }
}

private fun styled(spans: List<Span>, linkStyle: SpanStyle, onLink: (String) -> Unit): AnnotatedString =
    buildAnnotatedString {
        for (span in spans) {
            val style = SpanStyle(
                fontWeight = if (span.bold) FontWeight.SemiBold else null,
                fontStyle = if (span.italic) FontStyle.Italic else null,
                fontFamily = if (span.code) FontFamily.Monospace else null,
            )
            if (span.link != null) {
                withLink(LinkAnnotation.Clickable(span.link, TextLinkStyles(linkStyle)) { onLink(span.link) }) {
                    withStyle(style) { append(span.text) }
                }
            } else {
                withStyle(style) { append(span.text) }
            }
        }
    }
