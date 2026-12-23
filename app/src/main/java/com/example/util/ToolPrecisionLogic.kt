package com.example.util

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class SignatureScope(val label: String) {
    FIRST("1st Page Only"),
    SPECIFIC("Specific Pages"),
    ALL("All Pages")
}

data class NormalizedCropRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
) {
    val widthFrac: Float get() = (right - left).coerceAtLeast(0f)
    val heightFrac: Float get() = (bottom - top).coerceAtLeast(0f)
}

data class WatermarkPlacement(
    val textSize: Float,
    val baselineOffsetY: Float,
    val centerX: Float,
    val centerY: Float,
    val angleDeg: Float
)

object ToolPrecisionLogic {
    const val MIN_CROP_SPAN: Float = 0.10f

    fun computeCenteredWatermark(
        pageWidth: Float,
        pageHeight: Float,
        text: String,
        angleDeg: Float = 35f,
        measureWidth: (text: String, size: Float) -> Float,
        ascentForSize: (size: Float) -> Float,
        descentForSize: (size: Float) -> Float
    ): WatermarkPlacement {
        val w = pageWidth.coerceAtLeast(1f)
        val h = pageHeight.coerceAtLeast(1f)
        val safeText = text.ifBlank { "CONFIDENTIAL" }
        val diagonal = hypot(w, h)
        var size = (w * 0.085f).coerceIn(22f, 68f)

        val maxAllowed = diagonal * 0.76f
        val measured = measureWidth(safeText, size)
        if (measured > maxAllowed && measured > 0f) {
            size = (size * (maxAllowed / measured)).coerceAtLeast(12f)
        }
        val baselineOffsetY = -(descentForSize(size) + ascentForSize(size)) / 2f
        return WatermarkPlacement(
            textSize = size,
            baselineOffsetY = baselineOffsetY,
            centerX = w / 2f,
            centerY = h / 2f,
            angleDeg = angleDeg
        )
    }

    fun clampCropRect(rect: NormalizedCropRect, minSpan: Float = MIN_CROP_SPAN): NormalizedCropRect {
        val span = minSpan.coerceIn(0.05f, 0.5f)
        val left = rect.left.coerceIn(0f, 1f - span)
        val top = rect.top.coerceIn(0f, 1f - span)
        var right = rect.right.coerceIn(left + span, 1f)
        var bottom = rect.bottom.coerceIn(top + span, 1f)
        if (right - left < span) right = min(1f, left + span)
        if (bottom - top < span) bottom = min(1f, top + span)
        return NormalizedCropRect(
            left = (left * 10000f).roundToInt() / 10000f,
            top = (top * 10000f).roundToInt() / 10000f,
            right = (right * 10000f).roundToInt() / 10000f,
            bottom = (bottom * 10000f).roundToInt() / 10000f
        )
    }

    fun isCustomCrop(rect: NormalizedCropRect?): Boolean {
        if (rect == null) return false
        return rect.left > 0.002f || rect.top > 0.002f || rect.right < 0.998f || rect.bottom < 0.998f
    }

    fun cloneCropToAllPages(rect: NormalizedCropRect, pageCount: Int): Map<Int, NormalizedCropRect> {
        if (pageCount <= 0) return emptyMap()
        val clamped = clampCropRect(rect)
        return (0 until pageCount).associateWith { clamped.copy() }
    }

    fun parseTargetPages(spec: String, pageCount: Int): Set<Int> {
        if (pageCount <= 0 || spec.isBlank()) return emptySet()
        val out = sortedSetOf<Int>()
        spec.split(",", ";").map { it.trim() }.filter { it.isNotEmpty() }.forEach { token ->
            if (token.contains("-")) {
                val bounds = token.split("-").mapNotNull { it.trim().toIntOrNull() }
                if (bounds.size == 2) {
                    val a = bounds[0].coerceIn(1, pageCount)
                    val b = bounds[1].coerceIn(1, pageCount)
                    val lo = min(a, b)
                    val hi = max(a, b)
                    for (p in lo..hi) out.add(p - 1)
                }
            } else {
                val n = token.toIntOrNull()
                if (n != null && n in 1..pageCount) out.add(n - 1)
            }
        }
        return out
    }

    fun resolveSignaturePages(
        scope: SignatureScope,
        specificSpec: String,
        selectedPages: Set<Int>,
        pageCount: Int
    ): Set<Int> {
        val total = pageCount.coerceAtLeast(1)
        return when (scope) {
            SignatureScope.ALL -> (0 until total).toSet()
            SignatureScope.SPECIFIC -> {
                val combined = sortedSetOf<Int>()
                combined.addAll(parseTargetPages(specificSpec, total))
                selectedPages.filter { it in 0 until total }.forEach { combined.add(it) }
                if (combined.isEmpty()) setOf(0) else combined
            }
            SignatureScope.FIRST -> setOf(0)
        }
    }

    fun normalizeAngle(deg: Int): Int = ((deg % 360) + 360) % 360

    fun rotateAllPagesMap(current: Map<Int, Int>, pageCount: Int, deltaDeg: Int): Map<Int, Int> {
        if (pageCount <= 0) return emptyMap()
        return (0 until pageCount).associateWith { idx ->
            normalizeAngle((current[idx] ?: 0) + deltaDeg)
        }
    }

    fun rotateSinglePageMap(current: Map<Int, Int>, pageIdx: Int, deltaDeg: Int): Map<Int, Int> {
        val next = current.toMutableMap()
        next[pageIdx] = normalizeAngle((next[pageIdx] ?: 0) + deltaDeg)
        return next
    }
}
