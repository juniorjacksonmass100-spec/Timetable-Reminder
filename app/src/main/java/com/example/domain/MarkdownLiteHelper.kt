package com.example.domain

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Fast, offline-friendly Markdown-lite formatting helpers for Diary and Notes.
 * Keeps stored text clean, searchable, and syncable without WebView overhead.
 */
object MarkdownLiteHelper {

    fun appendSnippet(current: String, snippet: String): String {
        val needsNewline = current.isNotEmpty() && !current.endsWith("\n") &&
            (snippet.startsWith("# ") || snippet.startsWith("- ") || snippet.startsWith("> "))
        return buildString {
            append(current)
            if (needsNewline) append('\n')
            else if (current.isNotEmpty() && !current.endsWith(" ") && !current.endsWith("\n") &&
                !snippet.startsWith("\n")
            ) {
                append(' ')
            }
            append(snippet)
        }
    }

    fun countWords(text: String): Int {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return 0
        return cleaned.split(Regex("\\s+")).count { it.any(Char::isLetterOrDigit) }
    }

    fun parseCsv(csv: String): List<String> =
        csv.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

    fun encodeCsv(items: List<String>): String =
        items.map { it.trim().replace(",", "") }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(",")

    /**
     * Renders simple inline Markdown-lite (`**bold**`, `*italic*`, `` `code` ``, `# Heading`,
     * `- Bullet`, `> Quote`) into a Compose [AnnotatedString].
     */
    fun toAnnotatedString(
        raw: String,
        accentColor: Color,
        mutedColor: Color
    ): AnnotatedString = buildAnnotatedString {
        val lines = raw.split('\n')
        lines.forEachIndexed { idx, originalLine ->
            val line = originalLine
            when {
                line.startsWith("## ") -> {
                    val start = length
                    appendInline(line.removePrefix("## "), accentColor, mutedColor)
                    addStyle(
                        SpanStyle(fontWeight = FontWeight.Bold, fontSize = 15.sp),
                        start,
                        length
                    )
                }
                line.startsWith("# ") -> {
                    val start = length
                    appendInline(line.removePrefix("# "), accentColor, mutedColor)
                    addStyle(
                        SpanStyle(fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = accentColor),
                        start,
                        length
                    )
                }
                line.startsWith("> ") -> {
                    val start = length
                    append("│ ")
                    addStyle(SpanStyle(color = accentColor, fontWeight = FontWeight.Bold), start, length)
                    val qStart = length
                    appendInline(line.removePrefix("> "), accentColor, mutedColor)
                    addStyle(SpanStyle(fontStyle = FontStyle.Italic, color = mutedColor), qStart, length)
                }
                line.startsWith("- ") || line.startsWith("* ") -> {
                    val start = length
                    append("• ")
                    addStyle(SpanStyle(color = accentColor, fontWeight = FontWeight.Bold), start, length)
                    appendInline(line.drop(2), accentColor, mutedColor)
                }
                else -> appendInline(line, accentColor, mutedColor)
            }
            if (idx < lines.lastIndex) append('\n')
        }
    }

    private fun AnnotatedString.Builder.appendInline(
        text: String,
        accentColor: Color,
        mutedColor: Color
    ) {
        var i = 0
        while (i < text.length) {
            when {
                text.startsWith("**", i) -> {
                    val end = text.indexOf("**", i + 2)
                    if (end > i + 2) {
                        val s = length
                        append(text.substring(i + 2, end))
                        addStyle(SpanStyle(fontWeight = FontWeight.Bold), s, length)
                        i = end + 2
                    } else {
                        append(text[i])
                        i++
                    }
                }
                text[i] == '*' -> {
                    val end = text.indexOf('*', i + 1)
                    if (end > i + 1) {
                        val s = length
                        append(text.substring(i + 1, end))
                        addStyle(SpanStyle(fontStyle = FontStyle.Italic), s, length)
                        i = end + 1
                    } else {
                        append(text[i])
                        i++
                    }
                }
                text[i] == '`' -> {
                    val end = text.indexOf('`', i + 1)
                    if (end > i + 1) {
                        val s = length
                        append(text.substring(i + 1, end))
                        addStyle(
                            SpanStyle(
                                fontFamily = FontFamily.Monospace,
                                color = accentColor,
                                background = mutedColor.copy(alpha = 0.14f)
                            ),
                            s,
                            length
                        )
                        i = end + 1
                    } else {
                        append(text[i])
                        i++
                    }
                }
                else -> {
                    append(text[i])
                    i++
                }
            }
        }
    }
}
