package com.example.util

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp
import com.example.data.model.DocumentFormatState
import com.example.data.model.EditorFont
import com.example.data.model.TextSpanStyle
import com.example.data.model.colorLongToCompose
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class RichTextVisualTransformation(
    private val formatState: DocumentFormatState
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (formatState.spans.isEmpty() || raw.isEmpty()) {
            return TransformedText(text, OffsetMapping.Identity)
        }
        val builder = AnnotatedString.Builder(raw)
        formatState.spans.forEach { span ->
            val start = span.start.coerceIn(0, raw.length)
            val end = span.end.coerceIn(start, raw.length)
            if (end <= start) return@forEach

            val decorations = buildList {
                if (span.isUnderline == true) add(TextDecoration.Underline)
                if (span.isStrikethrough == true) add(TextDecoration.LineThrough)
            }
            val textDecoration = when {
                span.isUnderline == false && span.isStrikethrough == false -> TextDecoration.None
                decorations.isNotEmpty() -> TextDecoration.combine(decorations)
                else -> null
            }

            builder.addStyle(
                style = SpanStyle(
                    color = span.colorArgb?.let { colorLongToCompose(it) } ?: androidx.compose.ui.graphics.Color.Unspecified,
                    background = span.highlightArgb?.let {
                        val alpha = (it ushr 24) and 0xFFL
                        if (alpha > 0L) colorLongToCompose(it) else androidx.compose.ui.graphics.Color.Transparent
                    } ?: androidx.compose.ui.graphics.Color.Unspecified,
                    fontSize = span.fontSizeSp?.sp ?: androidx.compose.ui.unit.TextUnit.Unspecified,
                    fontFamily = span.fontKey?.let { EditorFont.fromKey(it).composeFamily() },
                    fontWeight = span.isBold?.let { if (it) FontWeight.Bold else FontWeight.Normal },
                    fontStyle = span.isItalic?.let { if (it) FontStyle.Italic else FontStyle.Normal },
                    textDecoration = textDecoration
                ),
                start = start,
                end = end
            )
        }
        return TransformedText(builder.toAnnotatedString(), OffsetMapping.Identity)
    }
}

object RichTextHelper {

    fun shiftSpansForTextEdit(
        oldText: String,
        newText: String,
        spans: List<TextSpanStyle>
    ): List<TextSpanStyle> {
        if (spans.isEmpty() || oldText == newText) return spans

        // Compute minimal diff via common prefix + suffix
        val minLen = minOf(oldText.length, newText.length)
        var prefix = 0
        while (prefix < minLen && oldText[prefix] == newText[prefix]) prefix++

        var suffix = 0
        while (
            suffix < (oldText.length - prefix) &&
            suffix < (newText.length - prefix) &&
            oldText[oldText.length - 1 - suffix] == newText[newText.length - 1 - suffix]
        ) {
            suffix++
        }

        val oldChangeEnd = oldText.length - suffix
        val delta = newText.length - oldText.length

        return spans.mapNotNull { span ->
            val s = span.start
            val e = span.end
            when {
                // Completely before edit
                e <= prefix -> span
                // Completely after edit
                s >= oldChangeEnd -> span.copy(start = s + delta, end = e + delta)
                // Edit happened strictly inside span
                s <= prefix && e >= oldChangeEnd -> {
                    val newEnd = (e + delta).coerceAtLeast(s)
                    if (newEnd > s) span.copy(end = newEnd) else null
                }
                // Span was fully inside deleted/replaced region
                s >= prefix && e <= oldChangeEnd -> null
                // Overlap on the left edge
                s < prefix && e > prefix && e <= oldChangeEnd -> {
                    val newEnd = prefix.coerceAtLeast(s)
                    if (newEnd > s) span.copy(end = newEnd) else null
                }
                // Overlap on the right edge
                else -> {
                    val newStart = (prefix + (newText.length - oldText.length) + (oldChangeEnd - prefix)).coerceIn(0, newText.length)
                    val newEnd = (e + delta).coerceIn(0, newText.length)
                    if (newEnd > newStart) span.copy(start = newStart, end = newEnd) else null
                }
            }
        }.filter { it.end > it.start && it.start >= 0 && it.end <= newText.length && !it.isEmpty() }
    }

    fun applySpanStyle(
        spans: List<TextSpanStyle>,
        rangeStart: Int,
        rangeEnd: Int,
        update: (TextSpanStyle) -> TextSpanStyle
    ): List<TextSpanStyle> {
        val start = minOf(rangeStart, rangeEnd)
        val end = maxOf(rangeStart, rangeEnd)
        if (end <= start) return spans

        val result = mutableListOf<TextSpanStyle>()
        var covered = false

        spans.forEach { span ->
            if (span.end <= start || span.start >= end) {
                result.add(span)
            } else {
                // Left non-overlapping piece
                if (span.start < start) {
                    result.add(span.copy(end = start))
                }
                // Middle overlapping piece
                val midStart = maxOf(span.start, start)
                val midEnd = minOf(span.end, end)
                val updated = update(span.copy(start = midStart, end = midEnd))
                if (!updated.isEmpty()) result.add(updated)
                if (midStart == start && midEnd == end) covered = true
                // Right non-overlapping piece
                if (span.end > end) {
                    result.add(span.copy(start = end))
                }
            }
        }

        if (!covered) {
            // Find any uncovered sub-segments inside [start, end)
            val boundaries = sortedSetOf(start, end)
            spans.forEach { s ->
                if (s.start in start..end) boundaries.add(s.start)
                if (s.end in start..end) boundaries.add(s.end)
            }
            val pts = boundaries.toList()
            for (i in 0 until pts.size - 1) {
                val a = pts[i]
                val b = pts[i + 1]
                if (b <= a) continue
                val alreadyExists = spans.any { it.start <= a && it.end >= b }
                if (!alreadyExists) {
                    val fresh = update(TextSpanStyle(start = a, end = b))
                    if (!fresh.isEmpty()) result.add(fresh)
                }
            }
        }

        return result.sortedBy { it.start }
    }

    fun clearFormattingInRange(
        spans: List<TextSpanStyle>,
        rangeStart: Int,
        rangeEnd: Int
    ): List<TextSpanStyle> {
        val start = minOf(rangeStart, rangeEnd)
        val end = maxOf(rangeStart, rangeEnd)
        if (end <= start) return emptyList()
        val result = mutableListOf<TextSpanStyle>()
        spans.forEach { span ->
            if (span.end <= start || span.start >= end) {
                result.add(span)
            } else {
                if (span.start < start) result.add(span.copy(end = start))
                if (span.end > end) result.add(span.copy(start = end))
            }
        }
        return result
    }

    fun toggleSelectionBoolean(
        spans: List<TextSpanStyle>,
        start: Int,
        end: Int,
        getter: (TextSpanStyle) -> Boolean?,
        defaultVal: Boolean,
        setter: (TextSpanStyle, Boolean) -> TextSpanStyle
    ): List<TextSpanStyle> {
        val s = minOf(start, end)
        val e = maxOf(start, end)
        val overlapping = spans.filter { it.end > s && it.start < e && getter(it) != null }
        val currentlyAllOn = if (overlapping.isNotEmpty()) {
            overlapping.all { getter(it) == true }
        } else {
            defaultVal
        }
        val target = !currentlyAllOn
        return applySpanStyle(spans, s, e) { setter(it, target) }
    }

    fun toTitleCase(input: String): String =
        input.split(Regex("(\\s+)")).joinToString("") { token ->
            if (token.isBlank()) token
            else token.lowercase(Locale.getDefault()).replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
            }
        }

    fun toBulletList(input: String): String =
        input.lines().joinToString("\n") { line ->
            val trimmed = line.trimStart()
            when {
                trimmed.isEmpty() -> ""
                trimmed.startsWith("• ") -> trimmed.removePrefix("• ")
                else -> "• $trimmed"
            }
        }

    fun toNumberedList(input: String): String {
        var idx = 1
        return input.lines().joinToString("\n") { line ->
            val trimmed = line.trimStart()
            if (trimmed.isEmpty()) ""
            else {
                val stripped = trimmed.replace(Regex("^\\d+\\.\\s+"), "")
                "${idx++}. $stripped"
            }
        }
    }

    fun applyTextTransform(
        fullText: String,
        selection: TextRange,
        transform: (String) -> String
    ): Pair<String, TextRange> {
        val s = selection.min.coerceIn(0, fullText.length)
        val e = selection.max.coerceIn(0, fullText.length)
        return if (e > s) {
            val replacement = transform(fullText.substring(s, e))
            val updated = fullText.replaceRange(s, e, replacement)
            updated to TextRange(s, s + replacement.length)
        } else {
            val updated = transform(fullText)
            updated to TextRange(updated.length)
        }
    }

    fun formattedToday(): String =
        SimpleDateFormat("MMMM dd, yyyy", Locale.getDefault()).format(Date())

    fun countWords(text: String): Int =
        if (text.isBlank()) 0 else text.trim().split(Regex("\\s+")).size

    fun estimateReadingMinutes(text: String): Int {
        val words = countWords(text)
        return if (words == 0) 0 else ((words + 199) / 200)
    }
}
