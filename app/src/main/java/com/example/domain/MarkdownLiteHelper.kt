package com.example.domain

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp

/**
 * Fast, offline-friendly Markdown-lite formatting helpers for Diary and Notes.
 * Supports **bold**, *italic*, __underline__, `code`, headings, bullets, and quotes.
 * Keeps stored text clean, searchable, and syncable while rendering live styled text
 * (hiding raw syntax codes) both inside the Diary editor and on saved cards.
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

    /**
     * Toggles or wraps an inline style marker (`**`, `*`, `__`, `` ` ``) around the current
     * selection inside a [TextFieldValue]. When nothing is selected, inserts a pre-selected
     * word inside the markers so typing immediately replaces it in that live style.
     */
    fun applyInlineFormat(
        value: TextFieldValue,
        marker: String,
        placeholder: String
    ): TextFieldValue {
        val text = value.text
        val start = value.selection.min.coerceIn(0, text.length)
        val end = value.selection.max.coerceIn(0, text.length)
        val mLen = marker.length

        if (start < end) {
            val selected = text.substring(start, end)
            val hasOutside = start >= mLen &&
                end + mLen <= text.length &&
                text.substring(start - mLen, start) == marker &&
                text.substring(end, end + mLen) == marker
            return if (hasOutside) {
                // Toggle off: remove surrounding markers
                val nextText = text.removeRange(end, end + mLen).removeRange(start - mLen, start)
                TextFieldValue(
                    text = nextText,
                    selection = TextRange(start - mLen, end - mLen)
                )
            } else if (selected.length >= 2 * mLen &&
                selected.startsWith(marker) && selected.endsWith(marker)
            ) {
                // Toggle off when user selected the markers too
                val inner = selected.substring(mLen, selected.length - mLen)
                val nextText = text.replaceRange(start, end, inner)
                TextFieldValue(
                    text = nextText,
                    selection = TextRange(start, start + inner.length)
                )
            } else {
                val wrapped = "$marker$selected$marker"
                val nextText = text.replaceRange(start, end, wrapped)
                TextFieldValue(
                    text = nextText,
                    selection = TextRange(start + mLen, start + mLen + selected.length)
                )
            }
        }

        val insertion = "$marker$placeholder$marker"
        val nextText = text.replaceRange(start, end, insertion)
        return TextFieldValue(
            text = nextText,
            selection = TextRange(start + mLen, start + mLen + placeholder.length)
        )
    }

    /**
     * Inserts a line prefix snippet (`# `, `- `, `> `) at the current cursor line.
     */
    fun applyLinePrefix(value: TextFieldValue, prefix: String): TextFieldValue {
        val text = value.text
        val pos = value.selection.min.coerceIn(0, text.length)
        val needsNewline = pos > 0 && text[pos - 1] != '\n'
        val toInsert = if (needsNewline) "\n$prefix" else prefix
        val nextText = text.replaceRange(pos, value.selection.max.coerceIn(0, text.length), toInsert)
        val nextCursor = pos + toInsert.length
        return TextFieldValue(
            text = nextText,
            selection = TextRange(nextCursor, nextCursor)
        )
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
     * Renders simple inline Markdown-lite (`**bold**`, `__underline__`, `*italic*`, `` `code` ``,
     * `# Heading`, `- Bullet`, `> Quote`) into a Compose [AnnotatedString].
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

    /**
     * Live Compose [VisualTransformation] that hides `**`, `__`, `*`, and `` ` `` markers
     * while rendering Bold, Underline, Italic, and Monospace styles directly inside the editor.
     * Uses a guaranteed-safe monotonic [OffsetMapping].
     */
    fun liveVisualTransformation(
        accentColor: Color,
        mutedColor: Color
    ): VisualTransformation = VisualTransformation { rawAnnotated ->
        val raw = rawAnnotated.text
        val origToTrans = IntArray(raw.length + 1)
        val transToOrig = ArrayList<Int>(raw.length + 1)
        val spans = ArrayList<Triple<Int, Int, SpanStyle>>()
        val out = StringBuilder(raw.length)

        fun emitChar(origIndex: Int, ch: Char) {
            origToTrans[origIndex] = out.length
            transToOrig.add(origIndex)
            out.append(ch)
        }

        fun skipMarker(startIdx: Int, count: Int) {
            val mapped = out.length
            for (k in 0 until count) {
                origToTrans[startIdx + k] = mapped
            }
        }

        // Process line-by-line so an unclosed marker on one line never swallows the rest
        var lineStart = 0
        while (lineStart < raw.length) {
            val nlIdx = raw.indexOf('\n', lineStart)
            val lineEnd = if (nlIdx == -1) raw.length else nlIdx
            val lineLen = lineEnd - lineStart

            // Lightly style heading/quote prefixes while keeping raw character indices exact
            if (lineLen >= 2 && raw[lineStart] == '#' && raw[lineStart + 1] == ' ') {
                spans.add(
                    Triple(
                        out.length,
                        out.length + lineLen,
                        SpanStyle(fontWeight = FontWeight.Bold, color = accentColor)
                    )
                )
            } else if (lineLen >= 2 && raw[lineStart] == '>' && raw[lineStart + 1] == ' ') {
                spans.add(
                    Triple(
                        out.length,
                        out.length + lineLen,
                        SpanStyle(fontStyle = FontStyle.Italic, color = mutedColor)
                    )
                )
            }

            var i = lineStart
            while (i < lineEnd) {
                when {
                    i + 2 <= lineEnd && raw.startsWith("**", i) -> {
                        val close = raw.indexOf("**", i + 2)
                        if (close in (i + 3) until lineEnd) {
                            skipMarker(i, 2)
                            val spanStart = out.length
                            for (j in i + 2 until close) emitChar(j, raw[j])
                            spans.add(Triple(spanStart, out.length, SpanStyle(fontWeight = FontWeight.Bold)))
                            skipMarker(close, 2)
                            i = close + 2
                        } else {
                            emitChar(i, raw[i])
                            i++
                        }
                    }
                    i + 2 <= lineEnd && raw.startsWith("__", i) -> {
                        val close = raw.indexOf("__", i + 2)
                        if (close in (i + 3) until lineEnd) {
                            skipMarker(i, 2)
                            val spanStart = out.length
                            for (j in i + 2 until close) emitChar(j, raw[j])
                            spans.add(Triple(spanStart, out.length, SpanStyle(textDecoration = TextDecoration.Underline)))
                            skipMarker(close, 2)
                            i = close + 2
                        } else {
                            emitChar(i, raw[i])
                            i++
                        }
                    }
                    raw[i] == '*' -> {
                        val close = raw.indexOf('*', i + 1)
                        if (close in (i + 2) until lineEnd &&
                            !(close + 1 < lineEnd && raw[close + 1] == '*')
                        ) {
                            skipMarker(i, 1)
                            val spanStart = out.length
                            for (j in i + 1 until close) emitChar(j, raw[j])
                            spans.add(Triple(spanStart, out.length, SpanStyle(fontStyle = FontStyle.Italic)))
                            skipMarker(close, 1)
                            i = close + 1
                        } else {
                            emitChar(i, raw[i])
                            i++
                        }
                    }
                    raw[i] == '`' -> {
                        val close = raw.indexOf('`', i + 1)
                        if (close in (i + 2) until lineEnd) {
                            skipMarker(i, 1)
                            val spanStart = out.length
                            for (j in i + 1 until close) emitChar(j, raw[j])
                            spans.add(
                                Triple(
                                    spanStart,
                                    out.length,
                                    SpanStyle(
                                        fontFamily = FontFamily.Monospace,
                                        color = accentColor,
                                        background = mutedColor.copy(alpha = 0.14f)
                                    )
                                )
                            )
                            skipMarker(close, 1)
                            i = close + 1
                        } else {
                            emitChar(i, raw[i])
                            i++
                        }
                    }
                    else -> {
                        emitChar(i, raw[i])
                        i++
                    }
                }
            }

            if (nlIdx != -1) {
                emitChar(nlIdx, '\n')
                lineStart = nlIdx + 1
            } else {
                lineStart = raw.length
            }
        }

        val transformedLength = out.length
        origToTrans[raw.length] = transformedLength
        transToOrig.add(raw.length)

        val annotated = buildAnnotatedString {
            append(out.toString())
            spans.forEach { (s, e, style) ->
                if (s in 0 until e && e <= length) {
                    addStyle(style, s, e)
                }
            }
        }

        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                val safe = offset.coerceIn(0, raw.length)
                return origToTrans[safe].coerceIn(0, transformedLength)
            }

            override fun transformedToOriginal(offset: Int): Int {
                val safe = offset.coerceIn(0, transformedLength)
                return transToOrig[safe].coerceIn(0, raw.length)
            }
        }
        TransformedText(annotated, mapping)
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
                text.startsWith("__", i) -> {
                    val end = text.indexOf("__", i + 2)
                    if (end > i + 2) {
                        val s = length
                        append(text.substring(i + 2, end))
                        addStyle(SpanStyle(textDecoration = TextDecoration.Underline), s, length)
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
