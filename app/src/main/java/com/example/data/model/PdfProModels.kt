package com.example.data.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class PdfFormFieldType(val key: String, val label: String) {
    TEXT("text", "Text Field"),
    CHECKBOX("checkbox", "Checkbox"),
    RADIO("radio", "Radio");

    companion object {
        fun fromKey(key: String?): PdfFormFieldType =
            entries.firstOrNull { it.key == key } ?: TEXT
    }
}

enum class PdfShapeKind(val key: String, val label: String) {
    PENCIL("pencil", "Draw"),
    RECT("rect", "Rect"),
    ELLIPSE("ellipse", "Oval"),
    LINE("line", "Line");

    companion object {
        fun fromKey(key: String?): PdfShapeKind =
            entries.firstOrNull { it.key == key } ?: PENCIL
    }
}

data class PdfNormPoint(val x: Float, val y: Float)

data class PdfVerticalRule(
    val x: Float,
    val y1: Float,
    val y2: Float
)

data class PdfRawGlyphSpan(
    val text: String,
    val leftPx: Float,
    val topPx: Float,
    val widthPx: Float,
    val heightPx: Float,
    val baselinePx: Float,
    val fontSizePt: Float,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val fontKey: String = EditorFont.INTER.key
)

data class PdfDetectedLine(
    val text: String,
    val xFraction: Float,
    val yFraction: Float,
    val widthFraction: Float,
    val heightFraction: Float,
    val fontSizePt: Float,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val sampledBgArgb: Long = 0xFFFFFFFFL,
    val sampledInkArgb: Long = 0xFF14181FL,
    val fontKey: String = EditorFont.INTER.key,
    val cellLeftFraction: Float? = null,
    val cellRightFraction: Float? = null
)

data class PdfFindMatch(
    val pageUid: String,
    val logicalPageIndex: Int,
    val lineIndex: Int,
    val line: PdfDetectedLine,
    val matchStart: Int,
    val matchEnd: Int
)

data class PdfLogicalPage(
    val pageUid: String = UUID.randomUUID().toString(),
    val origPageIndex: Int? = 0, // null = blank A4 page
    val rotationDeg: Int = 0
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("uid", pageUid)
        if (origPageIndex != null) put("orig", origPageIndex) else put("orig", -1)
        put("rot", rotationDeg)
    }

    companion object {
        fun fromJson(obj: JSONObject): PdfLogicalPage {
            val orig = obj.optInt("orig", -1)
            return PdfLogicalPage(
                pageUid = obj.optString("uid", UUID.randomUUID().toString()),
                origPageIndex = if (orig >= 0) orig else null,
                rotationDeg = ((obj.optInt("rot", 0) % 360) + 360) % 360
            )
        }
    }
}

data class PdfImageOverlay(
    val id: String = UUID.randomUUID().toString(),
    val pageUid: String = "",
    val pageIndex: Int = 0,
    val filePath: String = "",
    val xFraction: Float = 0.2f,
    val yFraction: Float = 0.2f,
    val widthFraction: Float = 0.26f,
    val heightFraction: Float = 0.18f,
    val rotationDeg: Int = 0
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("pUid", pageUid)
        put("page", pageIndex)
        put("path", filePath)
        put("x", xFraction.toDouble())
        put("y", yFraction.toDouble())
        put("w", widthFraction.toDouble())
        put("h", heightFraction.toDouble())
        put("rot", rotationDeg)
    }

    companion object {
        fun fromJson(obj: JSONObject): PdfImageOverlay = PdfImageOverlay(
            id = obj.optString("id", UUID.randomUUID().toString()),
            pageUid = obj.optString("pUid", ""),
            pageIndex = obj.optInt("page", 0),
            filePath = obj.optString("path", ""),
            xFraction = obj.optDouble("x", 0.2).toFloat().coerceIn(0f, 0.94f),
            yFraction = obj.optDouble("y", 0.2).toFloat().coerceIn(0f, 0.94f),
            widthFraction = obj.optDouble("w", 0.26).toFloat().coerceIn(0.06f, 0.95f),
            heightFraction = obj.optDouble("h", 0.18).toFloat().coerceIn(0.05f, 0.95f),
            rotationDeg = ((obj.optInt("rot", 0) % 360) + 360) % 360
        )
    }
}

data class PdfFormFieldOverlay(
    val id: String = UUID.randomUUID().toString(),
    val pageUid: String = "",
    val pageIndex: Int = 0,
    val type: PdfFormFieldType = PdfFormFieldType.TEXT,
    val fieldName: String = "field_1",
    val label: String = "Option",
    val value: String = "",
    val checked: Boolean = false,
    val groupName: String = "radio_group_1",
    val xFraction: Float = 0.15f,
    val yFraction: Float = 0.2f,
    val widthFraction: Float = 0.28f,
    val heightFraction: Float = 0.045f
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("pUid", pageUid)
        put("page", pageIndex)
        put("type", type.key)
        put("name", fieldName)
        put("label", label)
        put("val", value)
        put("chk", checked)
        put("grp", groupName)
        put("x", xFraction.toDouble())
        put("y", yFraction.toDouble())
        put("w", widthFraction.toDouble())
        put("h", heightFraction.toDouble())
    }

    companion object {
        fun fromJson(obj: JSONObject): PdfFormFieldOverlay = PdfFormFieldOverlay(
            id = obj.optString("id", UUID.randomUUID().toString()),
            pageUid = obj.optString("pUid", ""),
            pageIndex = obj.optInt("page", 0),
            type = PdfFormFieldType.fromKey(obj.optString("type", "text")),
            fieldName = obj.optString("name", "field_1"),
            label = obj.optString("label", "Option"),
            value = obj.optString("val", ""),
            checked = obj.optBoolean("chk", false),
            groupName = obj.optString("grp", "radio_group_1"),
            xFraction = obj.optDouble("x", 0.15).toFloat().coerceIn(0f, 0.94f),
            yFraction = obj.optDouble("y", 0.2).toFloat().coerceIn(0f, 0.94f),
            widthFraction = obj.optDouble("w", 0.28).toFloat().coerceIn(0.06f, 0.92f),
            heightFraction = obj.optDouble("h", 0.045).toFloat().coerceIn(0.025f, 0.3f)
        )
    }
}

data class PdfShapeOverlay(
    val id: String = UUID.randomUUID().toString(),
    val pageUid: String = "",
    val pageIndex: Int = 0,
    val kind: PdfShapeKind = PdfShapeKind.PENCIL,
    val colorArgb: Long = 0xFF047857L,
    val strokeWidth: Float = 3f,
    val x1: Float = 0.2f,
    val y1: Float = 0.2f,
    val x2: Float = 0.4f,
    val y2: Float = 0.3f,
    val points: List<PdfNormPoint> = emptyList()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("pUid", pageUid)
        put("page", pageIndex)
        put("kind", kind.key)
        put("c", colorArgb)
        put("sw", strokeWidth.toDouble())
        put("x1", x1.toDouble())
        put("y1", y1.toDouble())
        put("x2", x2.toDouble())
        put("y2", y2.toDouble())
        put("pts", JSONArray().apply {
            points.forEach { p ->
                put(JSONObject().apply {
                    put("x", p.x.toDouble())
                    put("y", p.y.toDouble())
                })
            }
        })
    }

    companion object {
        fun fromJson(obj: JSONObject): PdfShapeOverlay {
            val ptsArr = obj.optJSONArray("pts") ?: JSONArray()
            val pts = (0 until ptsArr.length()).mapNotNull { i ->
                ptsArr.optJSONObject(i)?.let {
                    PdfNormPoint(it.optDouble("x", 0.0).toFloat(), it.optDouble("y", 0.0).toFloat())
                }
            }
            return PdfShapeOverlay(
                id = obj.optString("id", UUID.randomUUID().toString()),
                pageUid = obj.optString("pUid", ""),
                pageIndex = obj.optInt("page", 0),
                kind = PdfShapeKind.fromKey(obj.optString("kind", "pencil")),
                colorArgb = obj.optLong("c", 0xFF047857L),
                strokeWidth = obj.optDouble("sw", 3.0).toFloat().coerceIn(1f, 16f),
                x1 = obj.optDouble("x1", 0.2).toFloat(),
                y1 = obj.optDouble("y1", 0.2).toFloat(),
                x2 = obj.optDouble("x2", 0.4).toFloat(),
                y2 = obj.optDouble("y2", 0.3).toFloat(),
                points = pts
            )
        }
    }
}

/**
 * Pure, testable PDF editing algorithms matching Web pdf_pro.js behavior 1:1.
 */
object PdfProLogic {

    /**
     * Resolves a PDF font name or CSS font string to an EditorFont key.
     * Checks sans-serif BEFORE serif so "Inter, sans-serif" never maps to Times/serif.
     */
    fun resolveFontKeyFromPdfName(rawFontName: String?): String {
        val f = rawFontName.orEmpty().lowercase()
        if (f.isBlank()) return EditorFont.INTER.key
        if (f.contains("mono") || f.contains("courier") || f.contains("consolas") || f.contains("menlo")) {
            return EditorFont.JETBRAINS_MONO.key
        }
        if (
            f.contains("sans-serif") || f.contains("sans") || f.contains("helvetica") ||
            f.contains("arial") || f.contains("inter") || f.contains("roboto") ||
            f.contains("calibri") || f.contains("verdana") || f.contains("tahoma") ||
            f.contains("segoe") || f.contains("noto")
        ) {
            return EditorFont.INTER.key
        }
        if (
            f.contains("merriweather") || f.contains("playfair") || f.contains("georgia") ||
            f.contains("times") || f.contains("garamond") || f.contains("cambria") ||
            f.contains("palatino") || f.contains("serif")
        ) {
            return EditorFont.MERRIWEATHER.key
        }
        return EditorFont.INTER.key
    }

    private fun pixelLum(argbPixels: IntArray, w: Int, h: Int, x: Int, y: Int): Double {
        if (x !in 0 until w || y !in 0 until h) return 1.0
        val c = argbPixels[y * w + x]
        val a = (c ushr 24) and 0xFF
        if (a < 180) return 1.0
        val r = (c ushr 16) and 0xFF
        val g = (c ushr 8) and 0xFF
        val b = c and 0xFF
        return (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
    }

    private fun isRuleInk(argbPixels: IntArray, w: Int, h: Int, x: Int, y: Int): Boolean {
        if (x !in 0 until w || y !in 0 until h) return false
        val lum = pixelLum(argbPixels, w, h, x, y)
        if (lum <= 0.72) return true
        val leftLum = pixelLum(argbPixels, w, h, max(0, x - 3), y)
        val rightLum = pixelLum(argbPixels, w, h, min(w - 1, x + 3), y)
        return lum <= 0.84 && (min(leftLum, rightLum) - lum) >= 0.13
    }

    private fun isVerticalRuleAt(argbPixels: IntArray, w: Int, h: Int, x: Int, yTopPx: Float, yBotPx: Float): Boolean {
        if (x < 1 || x >= w - 1) return false
        val rowH = max(8f, yBotPx - yTopPx)
        val rTop = yTopPx.toInt().coerceIn(0, h - 1)
        val rBot = kotlin.math.ceil(yBotPx).toInt().coerceIn(0, h - 1)
        if (rBot <= rTop) return false

        val extLen = max(5, (rowH * 0.6f).toInt())
        val aTop = max(0, rTop - extLen)
        val aBot = max(0, rTop - 1)
        val bTop = min(h - 1, rBot + 1)
        val bBot = min(h - 1, rBot + extLen)

        val leftOff = max(0, x - 6)
        val rightOff = min(w - 1, x + 6)
        var inHits = 0
        var inTotal = 0
        var thinOk = 0
        for (y in rTop..rBot) {
            inTotal++
            if (isRuleInk(argbPixels, w, h, x, y)) inHits++
            // Check thinness row-by-row inside the text band so horizontal header borders above/below never cause false rejection
            if (!isRuleInk(argbPixels, w, h, leftOff, y) && !isRuleInk(argbPixels, w, h, rightOff, y)) {
                thinOk++
            }
        }
        if (inTotal == 0 || inHits.toFloat() / inTotal < 0.72f) return false
        if (thinOk.toFloat() / inTotal < 0.58f) return false

        var upHits = 0
        var upTotal = 0
        for (y in aTop..aBot) {
            upTotal++
            if (isRuleInk(argbPixels, w, h, x, y)) upHits++
        }
        var dnHits = 0
        var dnTotal = 0
        for (y in bTop..bBot) {
            dnTotal++
            if (isRuleInk(argbPixels, w, h, x, y)) dnHits++
        }
        val upSolid = upTotal >= 3 && upHits.toFloat() / upTotal >= 0.65f
        val dnSolid = dnTotal >= 3 && dnHits.toFloat() / dnTotal >= 0.65f
        if (!upSolid && !dnSolid) return false

        var extThinOk = 0
        var extTotal = 0
        fun checkBand(startY: Int, endY: Int) {
            for (y in startY..endY) {
                extTotal++
                if (!isRuleInk(argbPixels, w, h, leftOff, y) && !isRuleInk(argbPixels, w, h, rightOff, y)) {
                    extThinOk++
                }
            }
        }
        if (upSolid) checkBand(aTop, aBot)
        if (dnSolid) checkBand(bTop, bBot)
        if (extTotal >= 3 && extThinOk.toFloat() / extTotal < 0.45f) return false

        return true
    }

    fun findVectorDividerX(
        vectorRules: List<PdfVerticalRule>?,
        xStart: Float,
        xEnd: Float,
        yTop: Float,
        yBot: Float
    ): Float {
        if (vectorRules.isNullOrEmpty()) return -1f
        val rowMid = (yTop + yBot) * 0.5f
        val minOverlap = max(2f, (yBot - yTop) * 0.45f)
        var bestX = -1f
        for (r in vectorRules) {
            if (r.x < xStart || r.x > xEnd) continue
            val overlap = min(r.y2, yBot + 2f) - max(r.y1, yTop - 2f)
            if (overlap >= minOverlap || (r.y1 <= rowMid && r.y2 >= rowMid)) {
                if (bestX < 0f || r.x < bestX) bestX = r.x
            }
        }
        return bestX
    }

    fun findVerticalDividerX(
        argbPixels: IntArray,
        width: Int,
        height: Int,
        xStartPx: Float,
        xEndPx: Float,
        yTopPx: Float,
        yBotPx: Float
    ): Int {
        if (argbPixels.isEmpty() || width <= 2 || height <= 2 || argbPixels.size < width * height) return -1
        val sx = max(1, kotlin.math.floor(xStartPx).toInt())
        val ex = min(width - 2, kotlin.math.ceil(xEndPx).toInt())
        if (ex < sx) return -1
        for (x in sx..ex) {
            if (isVerticalRuleAt(argbPixels, width, height, x, yTopPx, yBotPx)) return x
        }
        return -1
    }

    fun findCellHorizontalBounds(
        argbPixels: IntArray?,
        width: Int,
        height: Int,
        xNorm: Float,
        yNorm: Float,
        wNorm: Float,
        hNorm: Float,
        vectorRulesNorm: List<PdfVerticalRule>? = null
    ): Pair<Float?, Float?> {
        var cellLeft: Float? = null
        var cellRight: Float? = null

        // 1. Exact vector vertical rules (in normalized [0..1] display coords)
        if (!vectorRulesNorm.isNullOrEmpty()) {
            val x0 = xNorm
            val x1 = xNorm + wNorm
            val y0 = yNorm
            val y1 = yNorm + hNorm
            val rowMid = (y0 + y1) * 0.5f
            val minOverlap = max(0.004f, (y1 - y0) * 0.45f)
            for (r in vectorRulesNorm) {
                val overlap = min(r.y2, y1 + 0.004f) - max(r.y1, y0 - 0.004f)
                if (overlap < minOverlap && !(r.y1 <= rowMid && r.y2 >= rowMid)) continue
                if (r.x <= x0 + 0.006f && r.x >= x0 - 0.35f) {
                    val cand = (r.x + 0.002f).coerceIn(0f, 1f)
                    if (cellLeft == null || cand > cellLeft) cellLeft = cand
                }
                if (r.x >= x1 - 0.006f && r.x <= x1 + 0.50f) {
                    val cand = (r.x - 0.002f).coerceIn(0f, 1f)
                    if (cellRight == null || cand < cellRight) cellRight = cand
                }
            }
            if (cellLeft != null && cellRight != null && cellRight < cellLeft) {
                cellRight = null
            }
        }

        // 2. Pixel fallback for scanned PDFs or any missing border
        if (argbPixels != null && argbPixels.isNotEmpty() && width > 2 && height > 2 && argbPixels.size >= width * height) {
            val x0 = (xNorm * width).toInt().coerceIn(1, width - 2)
            val x1 = kotlin.math.ceil((xNorm + wNorm) * width).toInt().coerceIn(x0, width - 2)
            val y0 = (yNorm * height).coerceIn(0f, (height - 1).toFloat())
            val y1 = ((yNorm + hNorm) * height).coerceIn(y0, (height - 1).toFloat())

            if (cellLeft == null) {
                val leftLimit = max(1, x0 - (width * 0.30f).toInt())
                for (x in (x0 - 1) downTo leftLimit) {
                    if (isVerticalRuleAt(argbPixels, width, height, x, y0, y1)) {
                        cellLeft = (x + 1.2f) / width
                        break
                    }
                }
            }

            if (cellRight == null) {
                val rightLimit = min(width - 2, x1 + (width * 0.45f).toInt())
                for (x in (x1 + 1)..rightLimit) {
                    if (isVerticalRuleAt(argbPixels, width, height, x, y0, y1)) {
                        val cand = (x - 1.2f) / width
                        cellRight = if (cellLeft != null) max(cellLeft, cand) else cand
                        break
                    }
                }
            }
        }
        return cellLeft to cellRight
    }

    fun clampCoverBounds(
        xPx: Float,
        desiredWidthPx: Float,
        cellLeftNorm: Float?,
        cellRightNorm: Float?,
        pageWidthPx: Float
    ): Pair<Float, Float> {
        val pw = max(1f, pageWidthPx)
        var left = xPx.coerceAtLeast(0f)
        var right = min(pw, left + max(0f, desiredWidthPx))
        if (cellLeftNorm != null && cellLeftNorm > 0f) {
            val minLeft = cellLeftNorm * pw + 0.8f
            if (left < minLeft) left = min(minLeft, right)
        }
        if (cellRightNorm != null && cellRightNorm > 0f) {
            val maxRight = cellRightNorm * pw - 1.0f
            if (maxRight > left) {
                right = min(right, maxRight)
            }
        }
        return left to max(0f, right - left)
    }

    private val WIDE_SPACE_REGEX = Regex("[ \\u00A0]{2,}|\\t+")

    /**
     * Trims leading/trailing whitespace proportionally from a glyph span's bounding box
     * and splits embedded runs of 2+ consecutive spaces or tabs into separate spans.
     */
    internal fun splitSpanByWideSpaces(raw: PdfRawGlyphSpan): List<PdfRawGlyphSpan> {
        val str = raw.text
        if (str.isBlank()) return emptyList()
        val totalLen = max(1, str.length).toFloat()
        val width0 = max(4f, raw.widthPx)

        val segments = mutableListOf<Triple<Int, Int, String>>()
        var cursor = 0
        for (match in WIDE_SPACE_REGEX.findAll(str)) {
            if (match.range.first > cursor) {
                segments.add(Triple(cursor, match.range.first, str.substring(cursor, match.range.first)))
            }
            cursor = match.range.last + 1
        }
        if (cursor < str.length) {
            segments.add(Triple(cursor, str.length, str.substring(cursor)))
        }

        val out = mutableListOf<PdfRawGlyphSpan>()
        for ((sIdx, eIdx, segText) in segments) {
            val leadWs = segText.indexOfFirst { !it.isWhitespace() }
            if (leadWs < 0) continue
            val trailWs = segText.length - 1 - segText.indexOfLast { !it.isWhitespace() }
            val trimmed = segText.trim()
            if (trimmed.isEmpty()) continue
            val fracStart = (sIdx + leadWs) / totalLen
            val fracEnd = max(fracStart + 0.001f, (eIdx - trailWs) / totalLen)
            val spLeft = raw.leftPx + width0 * fracStart
            val spWidth = max(4f, width0 * (fracEnd - fracStart))
            out.add(
                raw.copy(
                    text = trimmed,
                    leftPx = spLeft,
                    widthPx = spWidth
                )
            )
        }
        return out
    }

    fun groupGlyphsIntoLines(
        spans: List<PdfRawGlyphSpan>,
        pageWidth: Float,
        pageHeight: Float,
        argbPixels: IntArray? = null,
        pixWidth: Int = 0,
        pixHeight: Int = 0,
        vectorRulesNorm: List<PdfVerticalRule>? = null
    ): List<PdfDetectedLine> {
        val totalW = max(1f, pageWidth)
        val totalH = max(1f, pageHeight)
        val hasPixels = argbPixels != null && pixWidth > 2 && pixHeight > 2 && argbPixels.size >= pixWidth * pixHeight
        val valid = spans
            .flatMap { splitSpanByWideSpaces(it) }
            .sortedWith(compareBy<PdfRawGlyphSpan> { it.baselinePx }.thenBy { it.leftPx })

        class BaselineRow(var avgBaseline: Float, var maxH: Float, val items: MutableList<PdfRawGlyphSpan>)
        val rows = mutableListOf<BaselineRow>()
        for (sp in valid) {
            var best: BaselineRow? = null
            var bestDist = Float.MAX_VALUE
            for (row in rows) {
                val tol = max(row.maxH, max(8f, sp.heightPx)) * 0.45f
                val dist = abs(row.avgBaseline - sp.baselinePx)
                if (dist <= tol && dist < bestDist) {
                    bestDist = dist
                    best = row
                }
            }
            if (best != null) {
                best.items.add(sp)
                val n = best.items.size
                best.avgBaseline = (best.avgBaseline * (n - 1) + sp.baselinePx) / n
                best.maxH = max(best.maxH, max(8f, sp.heightPx))
            } else {
                rows.add(BaselineRow(sp.baselinePx, max(8f, sp.heightPx), mutableListOf(sp)))
            }
        }

        val lines = mutableListOf<PdfDetectedLine>()
        for (row in rows) {
            val sorted = row.items.sortedBy { it.leftPx }
            val current = mutableListOf<PdfRawGlyphSpan>()
            var curLeftDivNorm: Float? = null
            var curRightDivNorm: Float? = null
            fun flush() {
                if (current.isEmpty()) return
                val sb = StringBuilder()
                var minL = current.first().leftPx
                var minT = current.first().topPx
                var maxR = current.first().leftPx + max(4f, current.first().widthPx)
                var maxB = current.first().topPx + max(8f, current.first().heightPx)
                var boldCnt = 0
                var italicCnt = 0
                current.forEachIndexed { idx, part ->
                    if (idx > 0) {
                        val prev = current[idx - 1]
                        val prevR = prev.leftPx + max(4f, prev.widthPx)
                        val gap = part.leftPx - prevR
                        if (gap > max(1.5f, prev.heightPx * 0.16f) &&
                            !sb.endsWith(" ") && !part.text.startsWith(" ")
                        ) {
                            sb.append(' ')
                        }
                    }
                    sb.append(part.text)
                    minL = min(minL, part.leftPx)
                    minT = min(minT, part.topPx)
                    maxR = max(maxR, part.leftPx + max(4f, part.widthPx))
                    maxB = max(maxB, part.topPx + max(8f, part.heightPx))
                    if (part.isBold) boldCnt++
                    if (part.isItalic) italicCnt++
                }
                val text = sb.toString().replace(Regex("\\s{2,}"), " ").trim()
                if (text.isNotEmpty()) {
                    val x = (minL / totalW).coerceIn(0f, 0.96f)
                    val y = (minT / totalH).coerceIn(0f, 0.96f)
                    var w = ((maxR - minL + 1f) / totalW).coerceIn(0.015f, 1f - x)
                    val rDiv = curRightDivNorm
                    if (rDiv != null && rDiv > x) {
                        w = max(0.012f, min(w, rDiv - x))
                    }
                    val h = ((maxB - minT) / totalH).coerceIn(0.014f, 1f - y)
                    lines.add(
                        PdfDetectedLine(
                            text = text,
                            xFraction = x,
                            yFraction = y,
                            widthFraction = w,
                            heightFraction = h,
                            fontSizePt = current.first().fontSizePt.coerceIn(7f, 48f),
                            isBold = boldCnt >= (current.size + 1) / 2,
                            isItalic = italicCnt >= (current.size + 1) / 2,
                            fontKey = current.first().fontKey,
                            cellLeftFraction = curLeftDivNorm,
                            cellRightFraction = curRightDivNorm
                        )
                    )
                }
                current.clear()
                curLeftDivNorm = null
                curRightDivNorm = null
            }

            for (sp in sorted) {
                if (current.isEmpty()) {
                    current.add(sp)
                    continue
                }
                val prev = current.last()
                val prevR = current.maxOf { it.leftPx + max(4f, it.widthPx) }
                val minTop = min(current.minOf { it.topPx }, sp.topPx)
                val maxBot = max(current.maxOf { it.topPx + max(8f, it.heightPx) }, sp.topPx + max(8f, sp.heightPx))
                val refH = max(max(8f, prev.heightPx), max(8f, sp.heightPx))
                val gap = sp.leftPx - prevR
                val sizeRatio = max(prev.fontSizePt, sp.fontSizePt) / max(1f, min(prev.fontSizePt, sp.fontSizePt))
                var divXNorm = -1f
                val prevAnchor = (current.first().leftPx + min(6f, (prevR - current.first().leftPx) * 0.45f)) / totalW
                val nextAnchor = (sp.leftPx + min(6f, max(4f, sp.widthPx) * 0.55f)) / totalW
                if (!vectorRulesNorm.isNullOrEmpty() && nextAnchor > prevAnchor + 0.003f) {
                    val vDiv = findVectorDividerX(
                        vectorRulesNorm,
                        prevAnchor,
                        nextAnchor,
                        minTop / totalH,
                        maxBot / totalH
                    )
                    if (vDiv >= 0f) divXNorm = vDiv
                }
                if (divXNorm < 0f && hasPixels && argbPixels != null && sp.leftPx > current.first().leftPx + 3f) {
                    val scaleX = pixWidth.toFloat() / totalW
                    val scaleY = pixHeight.toFloat() / totalH
                    val scanPad = min(4f, max(1f, refH * 0.2f))
                    val scanStart = max(1f, (prevR - scanPad) * scaleX)
                    val scanEnd = min((pixWidth - 2).toFloat(), (sp.leftPx + scanPad) * scaleX)
                    if (scanEnd >= scanStart) {
                        val pDiv = findVerticalDividerX(
                            argbPixels, pixWidth, pixHeight,
                            scanStart, scanEnd,
                            minTop * scaleY, maxBot * scaleY
                        )
                        if (pDiv >= 0) divXNorm = pDiv.toFloat() / pixWidth
                    }
                }
                val prevTrimmed = prev.text.trim()
                val hasSpaceBoundary = gap > refH * 0.08f || prev.text.lastOrNull()?.isWhitespace() == true || sp.text.firstOrNull()?.isWhitespace() == true
                val colonSplit = prevTrimmed.endsWith(':') && gap > refH * 0.52f
                val weightSplit = prev.isBold != sp.isBold && hasSpaceBoundary
                val gapSplit = gap > refH * 1.0f
                if (divXNorm >= 0f || gapSplit || colonSplit || weightSplit || sizeRatio > 1.45f) {
                    if (divXNorm >= 0f) {
                        curRightDivNorm = max(0f, divXNorm - 0.002f)
                    }
                    flush()
                    if (divXNorm >= 0f) {
                        curLeftDivNorm = min(1f, divXNorm + 0.002f)
                    }
                }
                current.add(sp)
            }
            flush()
        }
        return lines.sortedWith(compareBy<PdfDetectedLine> { it.yFraction }.thenBy { it.xFraction })
    }

    /**
     * Median RGB sampler around a line bbox (treats transparent pixels as white paper and
     * rejects dark table borders/glyph ink so patches never turn black).
     */
    fun sampleMedianBackgroundArgb(
        argbPixels: IntArray,
        width: Int,
        height: Int,
        xNorm: Float,
        yNorm: Float,
        wNorm: Float,
        hNorm: Float
    ): Long {
        if (argbPixels.isEmpty() || width <= 0 || height <= 0 || argbPixels.size < width * height) {
            return 0xFFFFFFFFL
        }
        val x0 = (xNorm * width).toInt().coerceIn(0, width - 1)
        val y0 = (yNorm * height).toInt().coerceIn(0, height - 1)
        val x1 = ((xNorm + wNorm) * width).toInt().coerceIn(x0, width - 1)
        val y1 = ((yNorm + hNorm) * height).toInt().coerceIn(y0, height - 1)
        val pad = max(2, (min(width, height) * 0.004f).toInt())

        val all = mutableListOf<Int>()
        val bright = mutableListOf<Int>()
        var darkCount = 0
        fun push(px: Int, py: Int) {
            if (px !in 0 until width || py !in 0 until height) return
            val c = argbPixels[py * width + px]
            val a = (c ushr 24) and 0xFF
            if (a < 180) {
                all.add(0xFFFFFFFF.toInt())
                bright.add(0xFFFFFFFF.toInt())
                return
            }
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            val lum = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
            all.add(c)
            if (lum >= 0.45) bright.add(c)
            if (lum < 0.35) darkCount++
        }

        val stepX = max(1, (x1 - x0) / 24)
        val topY = max(0, y0 - pad)
        val botY = min(height - 1, y1 + pad)
        var x = max(0, x0 - pad)
        val endX = min(width - 1, x1 + pad)
        while (x <= endX) {
            push(x, topY)
            push(x, botY)
            x += stepX
        }
        val midY = (y0 + y1) / 2
        push(max(0, x0 - pad), midY)
        push(max(0, x0 - pad - 1), midY)
        push(min(width - 1, x1 + pad), midY)
        push(min(width - 1, x1 + pad + 1), midY)

        if (all.isEmpty()) return 0xFFFFFFFFL
        val pool = if (bright.size >= 3) {
            bright
        } else {
            // Only accept a genuinely dark background when >= 85% of halo pixels are uniformly dark
            if (darkCount.toFloat() / all.size < 0.85f) return 0xFFFFFFFFL
            all
        }

        // Watermark protection: diagonal gray watermarks over white paper mix pure white (>= 0.94 lum)
        // with light gray instead of being uniformly shaded like a solid table header row.
        val lums = pool.map { c ->
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
        }.sorted()
        val whiteCount = lums.count { it >= 0.94 }
        val p10 = lums[(lums.size * 0.10).toInt()]
        val p90 = lums[(lums.size * 0.90).toInt().coerceAtMost(lums.lastIndex)]
        if (whiteCount.toDouble() / lums.size >= 0.15 || (p90 - p10) > 0.10) {
            return 0xFFFFFFFFL
        }

        val rs = pool.map { (it ushr 16) and 0xFF }.sorted()
        val gs = pool.map { (it ushr 8) and 0xFF }.sorted()
        val bs = pool.map { it and 0xFF }.sorted()
        val mid = pool.size / 2
        return (0xFFL shl 24) or (rs[mid].toLong() shl 16) or (gs[mid].toLong() shl 8) or bs[mid].toLong()
    }

    /**
     * Interior ink-color sampler relative to bgArgb, preserving colored headings (purple/blue/orange).
     */
    fun sampleTextInkArgb(
        argbPixels: IntArray,
        width: Int,
        height: Int,
        xNorm: Float,
        yNorm: Float,
        wNorm: Float,
        hNorm: Float,
        bgArgb: Long = 0xFFFFFFFFL
    ): Long {
        if (argbPixels.isEmpty() || width <= 0 || height <= 0 || argbPixels.size < width * height) {
            return 0xFF14181FL
        }
        val bgR = ((bgArgb ushr 16) and 0xFFL).toInt()
        val bgG = ((bgArgb ushr 8) and 0xFFL).toInt()
        val bgB = (bgArgb and 0xFFL).toInt()

        val x0 = ((xNorm + wNorm * 0.04f) * width).toInt().coerceIn(0, width - 1)
        val x1 = ((xNorm + wNorm * 0.96f) * width).toInt().coerceIn(x0, width - 1)
        val y0 = ((yNorm + hNorm * 0.14f) * height).toInt().coerceIn(0, height - 1)
        val y1 = ((yNorm + hNorm * 0.86f) * height).toInt().coerceIn(y0, height - 1)

        val stepX = max(1, (x1 - x0) / 48)
        val stepY = max(1, (y1 - y0) / 14)
        val candidates = mutableListOf<Pair<Double, Int>>()

        var y = y0
        while (y <= y1) {
            var x = x0
            while (x <= x1) {
                val c = argbPixels[y * width + x]
                val a = (c ushr 24) and 0xFF
                if (a >= 200) {
                    val r = (c ushr 16) and 0xFF
                    val g = (c ushr 8) and 0xFF
                    val b = c and 0xFF
                    val dist = kotlin.math.sqrt(
                        ((r - bgR) * (r - bgR) + (g - bgG) * (g - bgG) + (b - bgB) * (b - bgB)).toDouble()
                    )
                    if (dist >= 65.0) candidates.add(dist to c)
                }
                x += stepX
            }
            y += stepY
        }

        if (candidates.size < 4) return 0xFF14181FL
        val sorted = candidates.sortedByDescending { it.first }
        val core = sorted.take(max(4, (sorted.size * 0.4f).toInt())).map { it.second }
        val rs = core.map { (it ushr 16) and 0xFF }.sorted()
        val gs = core.map { (it ushr 8) and 0xFF }.sorted()
        val bs = core.map { it and 0xFF }.sorted()
        val mid = core.size / 2
        return (0xFFL shl 24) or (rs[mid].toLong() shl 16) or (gs[mid].toLong() shl 8) or bs[mid].toLong()
    }

    fun isReplaceAnnotationModified(ann: PdfTextAnnotation): Boolean {
        if (!ann.isReplace) return true
        val orig = ann.origText ?: return true // Legacy annotation without snapshot: keep
        if (ann.text.trim() != orig.trim()) return true
        if (ann.origFontSizePt != null && abs(ann.fontSizePt - ann.origFontSizePt) > 0.25f) return true
        if (ann.origIsBold != null && ann.isBold != ann.origIsBold) return true
        if (ann.origIsItalic != null && ann.isItalic != ann.origIsItalic) return true
        if (ann.origIsUnderline != null && ann.isUnderline != ann.origIsUnderline) return true
        if (ann.origTextColorArgb != null && ann.textColorArgb != ann.origTextColorArgb) return true
        if (ann.origFontKey != null && ann.fontKey != ann.origFontKey) return true
        return false
    }

    fun findMatchesAcrossPages(
        pages: List<Pair<String, List<PdfDetectedLine>>>,
        query: String,
        caseSensitive: Boolean
    ): List<PdfFindMatch> {
        if (query.isEmpty()) return emptyList()
        val opts = if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
        val regex = Regex(Regex.escape(query), opts)
        val out = mutableListOf<PdfFindMatch>()
        pages.forEachIndexed { pageIdx, (uid, lines) ->
            lines.forEachIndexed { lineIdx, line ->
                regex.findAll(line.text).forEach { m ->
                    out.add(PdfFindMatch(uid, pageIdx, lineIdx, line, m.range.first, m.range.last + 1))
                }
            }
        }
        return out
    }

    fun replaceLineText(lineText: String, query: String, replacement: String, caseSensitive: Boolean): String {
        if (query.isEmpty()) return lineText
        val opts = if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
        return Regex(Regex.escape(query), opts).replace(lineText) { replacement }
    }

    fun createInitialPages(pageCount: Int): List<PdfLogicalPage> =
        (0 until max(1, pageCount)).map { idx -> PdfLogicalPage(pageUid = "pg_${idx}_${UUID.randomUUID().toString().take(6)}", origPageIndex = idx, rotationDeg = 0) }

    fun insertBlankPage(pages: List<PdfLogicalPage>, afterIndex: Int): List<PdfLogicalPage> {
        val list = pages.toMutableList()
        val pos = (afterIndex + 1).coerceIn(0, list.size)
        list.add(pos, PdfLogicalPage(pageUid = "blank_${UUID.randomUUID().toString().take(8)}", origPageIndex = null, rotationDeg = 0))
        return list
    }

    fun rotatePage(pages: List<PdfLogicalPage>, index: Int, deltaDeg: Int = 90): List<PdfLogicalPage> {
        if (index !in pages.indices) return pages
        return pages.mapIndexed { idx, pg ->
            if (idx == index) pg.copy(rotationDeg = ((pg.rotationDeg + deltaDeg) % 360 + 360) % 360)
            else pg
        }
    }

    fun movePage(pages: List<PdfLogicalPage>, fromIndex: Int, toIndex: Int): List<PdfLogicalPage> {
        if (fromIndex !in pages.indices || toIndex !in pages.indices || fromIndex == toIndex) return pages
        val list = pages.toMutableList()
        val item = list.removeAt(fromIndex)
        list.add(toIndex, item)
        return list
    }

    fun deletePage(pages: List<PdfLogicalPage>, index: Int): List<PdfLogicalPage> {
        if (pages.size <= 1 || index !in pages.indices) return pages
        return pages.toMutableList().apply { removeAt(index) }
    }

    fun deduplicateFieldName(raw: String, used: MutableSet<String>): String {
        val base = raw.replace(Regex("[^a-zA-Z0-9_]"), "_").ifBlank { "field" }
        if (used.add(base)) return base
        var i = 2
        while (!used.add("${base}_$i")) i++
        return "${base}_$i"
    }
}
