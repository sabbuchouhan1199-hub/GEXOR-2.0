package com.gexor.runtime.ui.components

import org.junit.Assert.*
import org.junit.Test

class MarkdownTest {
    @Test fun basicSyntaxAndLiteralHtml() {
        val parts = markdownParts("**bold** *italic* `code`\n- item\n<script>")
        assertTrue(parts.contains(MarkdownPart("bold", MarkdownKind.BOLD)))
        assertTrue(parts.contains(MarkdownPart("italic", MarkdownKind.ITALIC)))
        assertTrue(parts.contains(MarkdownPart("code", MarkdownKind.CODE)))
        assertTrue(parts.any { it.text.contains("• item") })
        assertTrue(parts.any { it.text == "<script>" })
    }
    @Test fun headingsAndCombinedEmphasisStayPlainText() {
        val parts = markdownParts("# Heading\n## Second\n### ***both***\n[link](https://example.com)")
        assertTrue(parts.contains(MarkdownPart("Heading", heading = 1)))
        assertTrue(parts.contains(MarkdownPart("Second", heading = 2)))
        assertTrue(parts.contains(MarkdownPart("both", MarkdownKind.BOLD_ITALIC, heading = 3)))
        assertTrue(parts.any { it.text == "[link](https://example.com)" })
    }
    @Test fun fencedContentIsLiteral() {
        val parts = markdownParts("```\n**literal**\n```")
        assertTrue(parts.contains(MarkdownPart("**literal**", MarkdownKind.CODE)))
    }
}
