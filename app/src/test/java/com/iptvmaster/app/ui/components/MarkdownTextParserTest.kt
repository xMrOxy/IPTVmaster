package com.iptvmaster.app.ui.components

import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownTextParserTest {

    @Test
    fun `parses headings, bullets, ordered lists and paragraphs`() {
        val blocks = parseMarkdownBlocks(
            """
            ### Novità v1.5.0

            - **Live TV**: primo punto
            - Secondo punto
               continuazione
            1. Primo numerato
            2. Secondo numerato

            Testo normale
            su due righe.
            """.trimIndent(),
        )

        assertEquals(
            listOf(
                MarkdownBlock.Heading(3, "Novità v1.5.0"),
                MarkdownBlock.ListItem("•", "**Live TV**: primo punto"),
                MarkdownBlock.ListItem("•", "Secondo punto continuazione"),
                MarkdownBlock.ListItem("1.", "Primo numerato"),
                MarkdownBlock.ListItem("2.", "Secondo numerato"),
                MarkdownBlock.Paragraph("Testo normale su due righe."),
            ),
            blocks,
        )
    }

    @Test
    fun `parses fenced code blocks and skips horizontal rules`() {
        val blocks = parseMarkdownBlocks(
            """
            Intro

            ---

            ```
            val x = 1
            val y = 2
            ```
            """.trimIndent(),
        )

        assertEquals(
            listOf(
                MarkdownBlock.Paragraph("Intro"),
                MarkdownBlock.CodeBlock("val x = 1\nval y = 2"),
            ),
            blocks,
        )
    }

    @Test
    fun `strips bold, italic, code, links and strikethrough markers`() {
        val text = parseInlineMarkdown(
            "**grassetto** e *corsivo* e `codice` e [link](https://example.com) e ~~barrato~~",
        )

        assertEquals("grassetto e corsivo e codice e link e barrato", text.text)
        val boldStart = text.spanStyles.first { it.item.fontWeight == FontWeight.Bold }
        assertEquals("grassetto", text.text.substring(boldStart.start, boldStart.end))
        val italicStart = text.spanStyles.first { it.item.fontStyle == FontStyle.Italic }
        assertEquals("corsivo", text.text.substring(italicStart.start, italicStart.end))
        val underline = text.spanStyles.first { it.item.textDecoration == TextDecoration.Underline }
        assertEquals("link", text.text.substring(underline.start, underline.end))
        val strike = text.spanStyles.first { it.item.textDecoration == TextDecoration.LineThrough }
        assertEquals("barrato", text.text.substring(strike.start, strike.end))
    }

    @Test
    fun `supports nested inline styles and escapes`() {
        val text = parseInlineMarkdown("**bold with `code`** and \\*literal\\*")

        assertEquals("bold with code and *literal*", text.text)
        val boldChars = text.spanStyles
            .filter { it.item.fontWeight == FontWeight.Bold }
            .sumOf { it.end - it.start }
        assertEquals("bold with code".length, boldChars)
        assertTrue(text.spanStyles.any { it.item.fontFamily !== null && it.end - it.start == "code".length })
    }

    @Test
    fun `does not treat intraword underscores as italic`() {
        val text = parseInlineMarkdown("liveMiniPlayerOnBack e _corsivo_")

        assertEquals("liveMiniPlayerOnBack e corsivo", text.text)
        val italic = text.spanStyles.filter { it.item.fontStyle == FontStyle.Italic }
        assertEquals(1, italic.size)
        assertEquals("corsivo", text.text.substring(italic.single().start, italic.single().end))
    }

    @Test
    fun `leaves plain text untouched`() {
        val plain = "Bug fixes and performance improvements."
        assertEquals(listOf(MarkdownBlock.Paragraph(plain)), parseMarkdownBlocks(plain))
        assertEquals(plain, parseInlineMarkdown(plain).text)
        assertTrue(parseInlineMarkdown(plain).spanStyles.isEmpty())
    }
}
