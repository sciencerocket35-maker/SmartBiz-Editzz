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

data class PdfRawGlyphSpan(
    val text: String,
    val leftPx: Float,
    val topPx: Float,
    val widthPx: Float,
    val heightPx: Float,
    val baselinePx: Float,
    val fontSizePt: Float,
    val isBold: Boolean = false,
    val isItalic: Boolean = false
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
    val sampledBgArgb: Long = 0xFFFFFFFFL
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

    fun groupGlyphsIntoLines(
        spans: List<PdfRawGlyphSpan>,
        pageWidth: Float,
        pageHeight: Float
    ): List<PdfDetectedLine> {
        val totalW = max(1f, pageWidth)
        val totalH = max(1f, pageHeight)
        val valid = spans
            .filter { it.text.isNotBlank() }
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
                    val w = ((maxR - minL + 4f) / totalW).coerceIn(0.02f, 1f - x)
                    val h = ((maxB - minT + 2f) / totalH).coerceIn(0.014f, 1f - y)
                    lines.add(
                        PdfDetectedLine(
                            text = text,
                            xFraction = x,
                            yFraction = y,
                            widthFraction = w,
                            heightFraction = h,
                            fontSizePt = current.first().fontSizePt.coerceIn(7f, 48f),
                            isBold = boldCnt >= (current.size + 1) / 2,
                            isItalic = italicCnt >= (current.size + 1) / 2
                        )
                    )
                }
                current.clear()
            }

            for (sp in sorted) {
                if (current.isEmpty()) {
                    current.add(sp)
                    continue
                }
                val prev = current.last()
                val prevR = current.maxOf { it.leftPx + max(4f, it.widthPx) }
                val refH = max(max(8f, prev.heightPx), max(8f, sp.heightPx))
                val gap = sp.leftPx - prevR
                val sizeRatio = max(prev.fontSizePt, sp.fontSizePt) / max(1f, min(prev.fontSizePt, sp.fontSizePt))
                if (gap > refH * 2.2f || sizeRatio > 1.45f) {
                    flush()
                }
                current.add(sp)
            }
            flush()
        }
        return lines.sortedWith(compareBy<PdfDetectedLine> { it.yFraction }.thenBy { it.xFraction })
    }

    /**
     * Median RGB sampler around a line bbox (excludes dark ink/borders when bright background pixels exist).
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
        if (argbPixels.isEmpty() || width <= 0 || height <= 0) return 0xFFFFFFFFL
        val x0 = (xNorm * width).toInt().coerceIn(0, width - 1)
        val y0 = (yNorm * height).toInt().coerceIn(0, height - 1)
        val x1 = ((xNorm + wNorm) * width).toInt().coerceIn(0, width - 1)
        val y1 = ((yNorm + hNorm) * height).toInt().coerceIn(0, height - 1)
        val pad = max(2, (min(width, height) * 0.004f).toInt())

        val all = mutableListOf<Int>()
        val bright = mutableListOf<Int>()
        fun push(px: Int, py: Int) {
            if (px !in 0 until width || py !in 0 until height) return
            val c = argbPixels[py * width + px]
            val a = (c ushr 24) and 0xFF
            if (a < 200) return
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            val lum = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
            all.add(c)
            if (lum >= 0.52) bright.add(c)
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
        push(min(width - 1, x1 + pad), midY)

        val pool = if (bright.size >= 3) bright else all
        if (pool.isEmpty()) return 0xFFFFFFFFL

        val rs = pool.map { (it ushr 16) and 0xFF }.sorted()
        val gs = pool.map { (it ushr 8) and 0xFF }.sorted()
        val bs = pool.map { it and 0xFF }.sorted()
        val mid = pool.size / 2
        return (0xFFL shl 24) or (rs[mid].toLong() shl 16) or (gs[mid].toLong() shl 8) or bs[mid].toLong()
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
