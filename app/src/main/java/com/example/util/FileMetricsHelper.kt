package com.example.util

import java.util.Locale
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

data class FileSizeComparison(
    val inputBytes: Long,
    val outputBytes: Long,
    val deltaBytes: Long,
    val percentChange: Int,
    val isSmaller: Boolean,
    val isSame: Boolean,
    val beforeLabel: String,
    val afterLabel: String,
    val badgeLabel: String,
    val barRatio: Float
)

data class EstimatedSizeRange(
    val minBytes: Long,
    val maxBytes: Long,
    val label: String
)

object FileMetricsHelper {

    fun formatBytes(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        if (safe < 1024L) return "$safe B"
        val exp = (ln(safe.toDouble()) / ln(1024.0)).toInt().coerceIn(1, 5)
        val unit = listOf("KB", "MB", "GB", "TB", "PB")[exp - 1]
        val value = safe / 1024.0.pow(exp.toDouble())
        return String.format(Locale.US, "%.1f %s", value, unit)
    }

    fun compareSizes(inputBytes: Long, outputBytes: Long): FileSizeComparison {
        val safeIn = inputBytes.coerceAtLeast(0L)
        val safeOut = outputBytes.coerceAtLeast(0L)
        val delta = safeOut - safeIn
        val before = formatBytes(safeIn)
        val after = formatBytes(safeOut)

        if (safeIn == 0L) {
            return FileSizeComparison(
                inputBytes = safeIn,
                outputBytes = safeOut,
                deltaBytes = delta,
                percentChange = 0,
                isSmaller = false,
                isSame = false,
                beforeLabel = before,
                afterLabel = after,
                badgeLabel = "Output $after",
                barRatio = 1f
            )
        }

        val pct = ((safeOut - safeIn).toDouble() / safeIn.toDouble() * 100.0).roundToInt()
        val isSmaller = safeOut < safeIn
        val isSame = safeOut == safeIn || (abs(pct) == 0 && abs(delta) < 512L)
        val badge = when {
            isSame -> "Same size"
            isSmaller -> "${abs(pct)}% smaller (-${formatBytes(abs(delta))})"
            else -> "+${abs(pct)}% larger (+${formatBytes(abs(delta))})"
        }
        val ratio = (safeOut.toFloat() / safeIn.toFloat()).coerceIn(0.05f, 1f)
        return FileSizeComparison(
            inputBytes = safeIn,
            outputBytes = safeOut,
            deltaBytes = delta,
            percentChange = pct,
            isSmaller = isSmaller && !isSame,
            isSame = isSame,
            beforeLabel = before,
            afterLabel = after,
            badgeLabel = badge,
            barRatio = if (isSame) 1f else if (isSmaller) ratio else 1f
        )
    }

    fun estimateCompressedSize(inputBytes: Long, compressionLevel: Int): EstimatedSizeRange {
        val safeIn = inputBytes.coerceAtLeast(0L)
        val (minFactor, maxFactor) = when (compressionLevel) {
            0 -> 0.65 to 0.90 // Light
            2 -> 0.22 to 0.45 // Maximum
            else -> 0.40 to 0.68 // Balanced
        }
        val minB = (safeIn * minFactor).toLong().coerceAtLeast(1024L.coerceAtMost(safeIn))
        val maxB = (safeIn * maxFactor).toLong().coerceAtLeast(minB)
        return EstimatedSizeRange(
            minBytes = minB,
            maxBytes = maxB,
            label = "Est. ${formatBytes(minB)} – ${formatBytes(maxB)}"
        )
    }

    fun estimateJpgOutputSize(inputBytes: Long, quality: Int): EstimatedSizeRange {
        val safeIn = inputBytes.coerceAtLeast(0L)
        val q = quality.coerceIn(40, 95) / 100.0
        val minB = (safeIn * (q * 0.6)).toLong().coerceAtLeast(1024L.coerceAtMost(safeIn))
        val maxB = (safeIn * (q * 1.15)).toLong().coerceAtLeast(minB)
        return EstimatedSizeRange(
            minBytes = minB,
            maxBytes = maxB,
            label = "Est. ${formatBytes(minB)} – ${formatBytes(maxB)}"
        )
    }

    fun sanitizeFileName(raw: String, fallback: String = "SmartBiz_Output"): String {
        val stripped = raw.trim()
            .replace(Regex("\\.(pdf|zip|jpg|jpeg|png|txt|html|htm|md)$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("[^a-zA-Z0-9._\\- ()]"), "_")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim('.')
        return stripped.ifEmpty { fallback }.take(72)
    }

    fun ensureExtension(newName: String, ext: String): String {
        val cleanExt = ext.trim().trimStart('.').lowercase(Locale.US).ifEmpty { "pdf" }
        val base = sanitizeFileName(newName, "Document")
        return "$base.$cleanExt"
    }

    fun safeSingleLinePdfText(input: String): String {
        return input
            .replace("\r", " ")
            .replace("\n", " ")
            .replace(Regex("[^\\x20-\\x7E]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
