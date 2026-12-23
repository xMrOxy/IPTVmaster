package com.iptvmaster.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.iptvmaster.app.ui.theme.IptvPrimary

private val HeadingRegex = Regex("^(#{1,6})\\s+(.*)$")
private val BulletRegex = Regex("^[-*+]\\s+(.*)$")
private val OrderedRegex = Regex("^(\\d+)[.)]\\s+(.*)$")
private val HorizontalRuleRegex = Regex("^([-*_])(\\s*\\1){2,}$")

internal sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class ListItem(val marker: String, val text: String) : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
    data class CodeBlock(val text: String) : MarkdownBlock
}

internal fun parseMarkdownBlocks(markdown: String): List<MarkdownBlock> {
    val blocks = mutableListOf<MarkdownBlock>()
    val paragraph = StringBuilder()
    val lines = markdown.replace("\r\n", "\n").replace('\r', '\n').split('\n')
    var listContinuationAllowed = false

    fun flushParagraph() {
        if (paragraph.isNotBlank()) {
            blocks += MarkdownBlock.Paragraph(paragraph.toString().trim())
        }
        paragraph.clear()
    }

    var i = 0
    while (i < lines.size) {
        val line = lines[i].trim()
        when {
            line.isEmpty() -> {
                flushParagraph()
                listContinuationAllowed = false
            }
            line.startsWith("```") -> {
                flushParagraph()
                listContinuationAllowed = false
                val code = StringBuilder()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    if (code.isNotEmpty()) code.append('\n')
                    code.append(lines[i])
                    i++
                }
                blocks += MarkdownBlock.CodeBlock(code.toString())
            }
            HorizontalRuleRegex.matches(line) -> {
                flushParagraph()
                listContinuationAllowed = false
            }
            HeadingRegex.matches(line) -> {
                flushParagraph()
                listContinuationAllowed = false
                val match = HeadingRegex.matchEntire(line)!!
                blocks += MarkdownBlock.Heading(match.groupValues[1].length, match.groupValues[2].trim())
            }
            BulletRegex.matches(line) -> {
                flushParagraph()
                val match = BulletRegex.matchEntire(line)!!
                blocks += MarkdownBlock.ListItem("•", match.groupValues[1].trim())
                listContinuationAllowed = true
            }
            OrderedRegex.matches(line) -> {
                flushParagraph()
                val match = OrderedRegex.matchEntire(line)!!
                blocks += MarkdownBlock.ListItem("${match.groupValues[1]}.", match.groupValues[2].trim())
                listContinuationAllowed = true
            }
            line.startsWith(">") -> {
                flushParagraph()
                listContinuationAllowed = false
                val quote = line.removePrefix(">").trim()
                if (quote.isNotEmpty()) blocks += MarkdownBlock.Paragraph(quote)
            }
            listContinuationAllowed && paragraph.isEmpty() && blocks.lastOrNull() is MarkdownBlock.ListItem -> {
                val last = blocks.removeAt(blocks.lastIndex) as MarkdownBlock.ListItem
                blocks += last.copy(text = last.text + " " + line)
            }
            else -> {
                listContinuationAllowed = false
                if (paragraph.isNotEmpty()) paragraph.append(' ')
                paragraph.append(line)
            }
        }
        i++
    }
    flushParagraph()
    return blocks
}

internal fun parseInlineMarkdown(text: String): AnnotatedString =
    buildAnnotatedString { appendInline(this, text, InlineFlags()) }

private data class InlineFlags(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val strike: Boolean = false,
    val code: Boolean = false,
    val link: Boolean = false,
)

private fun appendStyled(builder: AnnotatedString.Builder, text: String, flags: InlineFlags) {
    if (text.isEmpty()) return
    if (!flags.bold && !flags.italic && !flags.strike && !flags.code && !flags.link) {
        builder.append(text)
        return
    }
    val decoration = when {
        flags.link -> TextDecoration.Underline
        flags.strike -> TextDecoration.LineThrough
        else -> null
    }
    builder.pushStyle(
        SpanStyle(
            fontWeight = if (flags.bold) FontWeight.Bold else null,
            fontStyle = if (flags.italic) FontStyle.Italic else null,
            fontFamily = if (flags.code) FontFamily.Monospace else null,
            background = if (flags.code) Color.White.copy(alpha = 0.08f) else Color.Unspecified,
            color = if (flags.link) IptvPrimary else Color.Unspecified,
            textDecoration = decoration,
        ),
    )
    builder.append(text)
    builder.pop()
}

private fun appendInline(builder: AnnotatedString.Builder, text: String, flags: InlineFlags) {
    val plain = StringBuilder()

    fun flushPlain() {
        if (plain.isNotEmpty()) {
            appendStyled(builder, plain.toString(), flags)
            plain.clear()
        }
    }

    var i = 0
    while (i < text.length) {
        val c = text[i]
        when {
            c == '\\' && i + 1 < text.length && text[i + 1] in "\\`*_{}[]()#+-.!~>" -> {
                plain.append(text[i + 1])
                i += 2
            }
            c == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    flushPlain()
                    appendStyled(builder, text.substring(i + 1, end), flags.copy(code = true))
                    i = end + 1
                } else {
                    plain.append(c)
                    i++
                }
            }
            text.startsWith("**", i) || text.startsWith("__", i) -> {
                val delim = text.substring(i, i + 2)
                val end = findCloser(text, i, delim)
                if (end != -1) {
                    flushPlain()
                    appendInline(builder, text.substring(i + 2, end), flags.copy(bold = true))
                    i = end + 2
                } else {
                    plain.append(c)
                    i++
                }
            }
            text.startsWith("~~", i) -> {
                val end = findCloser(text, i, "~~")
                if (end != -1) {
                    flushPlain()
                    appendInline(builder, text.substring(i + 2, end), flags.copy(strike = true))
                    i = end + 2
                } else {
                    plain.append(c)
                    i++
                }
            }
            c == '*' || c == '_' -> {
                val end = findCloser(text, i, c.toString())
                if (end != -1) {
                    flushPlain()
                    appendInline(builder, text.substring(i + 1, end), flags.copy(italic = true))
                    i = end + 1
                } else {
                    plain.append(c)
                    i++
                }
            }
            c == '[' -> {
                val closeBracket = text.indexOf("](", i + 1)
                val closeParen = if (closeBracket != -1) text.indexOf(')', closeBracket + 2) else -1
                if (closeBracket > i + 1 && closeParen > closeBracket + 2) {
                    flushPlain()
                    appendInline(
                        builder,
                        text.substring(i + 1, closeBracket),
                        flags.copy(link = true),
                    )
                    i = closeParen + 1
                } else {
                    plain.append(c)
                    i++
                }
            }
            else -> {
                plain.append(c)
                i++
            }
        }
    }
    flushPlain()
}

private fun findCloser(text: String, openIndex: Int, delim: String): Int {
    val innerStart = openIndex + delim.length
    var searchFrom = innerStart
    while (true) {
        val end = text.indexOf(delim, searchFrom)
        if (end == -1) return -1
        val inner = text.substring(innerStart, end)
        val validInner = inner.isNotEmpty() &&
            !inner.first().isWhitespace() &&
            !inner.last().isWhitespace()
        // GitHub does not treat intraword underscores as emphasis.
        val validUnderscoreBoundary = delim[0] != '_' ||
            (openIndex == 0 || !text[openIndex - 1].isLetterOrDigit()) &&
            (end + delim.length >= text.length || !text[end + delim.length].isLetterOrDigit())
        if (validInner && validUnderscoreBoundary) return end
        searchFrom = end + delim.length
    }
}

@Composable
fun MarkdownText(
    markdown: String,
    modifier: Modifier = Modifier,
    color: Color = Color.White.copy(alpha = 0.82f),
) {
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Heading -> Text(
                    text = parseInlineMarkdown(block.text),
                    style = when (block.level) {
                        1 -> MaterialTheme.typography.titleLarge
                        2 -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.titleSmall
                    }.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                )
                is MarkdownBlock.ListItem -> Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = block.marker,
                        style = MaterialTheme.typography.bodyMedium,
                        color = color,
                    )
                    Text(
                        text = parseInlineMarkdown(block.text),
                        style = MaterialTheme.typography.bodyMedium,
                        color = color,
                    )
                }
                is MarkdownBlock.Paragraph -> Text(
                    text = parseInlineMarkdown(block.text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = color,
                )
                is MarkdownBlock.CodeBlock -> Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.White.copy(alpha = 0.06f),
                ) {
                    Text(
                        text = block.text,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = color,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
        }
    }
}
