package com.gexor.runtime.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

internal enum class MarkdownKind { TEXT, BOLD, ITALIC, CODE }
internal data class MarkdownPart(val text: String, val kind: MarkdownKind = MarkdownKind.TEXT)
private val inline = Regex("`([^`\\n]+)`|\\*\\*([^*\\n]+)\\*\\*|\\*([^*\\n]+)\\*")
private val bullet = Regex("^([ \\t]*)[-*+] (.*)$")

/** Bounded plain-text Markdown subset. Links, HTML and images are never executed or loaded. */
internal fun markdownParts(source: String): List<MarkdownPart> = buildList {
    var fenced = false
    source.split('\n').forEachIndexed { index, raw ->
        if (index > 0) add(MarkdownPart("\n", if (fenced) MarkdownKind.CODE else MarkdownKind.TEXT))
        if (raw.trimStart().startsWith("```")) {
            fenced = !fenced
        } else if (fenced) {
            add(MarkdownPart(raw, MarkdownKind.CODE))
        } else {
            val line = bullet.matchEntire(raw)?.let { it.groupValues[1] + "• " + it.groupValues[2] } ?: raw
            var at = 0
            for (match in inline.findAll(line)) {
                if (match.range.first > at) add(MarkdownPart(line.substring(at, match.range.first)))
                val group = (1..3).first { match.groups[it] != null }
                add(MarkdownPart(match.groupValues[group], when(group) {
                    1 -> MarkdownKind.CODE
                    2 -> MarkdownKind.BOLD
                    else -> MarkdownKind.ITALIC
                }))
                at = match.range.last + 1
            }
            if (at < line.length) add(MarkdownPart(line.substring(at)))
        }
    }
}

@Composable
fun MarkdownText(source: String) {
    val text = remember(source) {
        buildAnnotatedString {
            markdownParts(source).forEach { part ->
                val style = when (part.kind) {
                    MarkdownKind.TEXT -> SpanStyle()
                    MarkdownKind.BOLD -> SpanStyle(fontWeight = FontWeight.Bold)
                    MarkdownKind.ITALIC -> SpanStyle(fontStyle = FontStyle.Italic)
                    MarkdownKind.CODE -> SpanStyle(fontFamily = FontFamily.Monospace)
                }
                withStyle(style) { append(part.text) }
            }
        }
    }
    Text(text, style = MaterialTheme.typography.bodyLarge)
}
