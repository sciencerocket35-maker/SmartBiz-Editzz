package com.example.util

import com.example.data.model.PdfTextAnnotation
import com.example.data.model.PdfVerticalRule
import com.tom_roush.pdfbox.contentstream.operator.Operator
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSFloat
import com.tom_roush.pdfbox.cos.COSInteger
import com.tom_roush.pdfbox.cos.COSNumber
import com.tom_roush.pdfbox.cos.COSString
import com.tom_roush.pdfbox.pdfparser.PDFStreamParser
import com.tom_roush.pdfbox.pdfwriter.ContentStreamWriter
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.common.PDStream
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Pure PDF content-stream inspector & 3 Tr invisible-text suppressor.
 *
 * 1) Extracts exact vector vertical table divider rules directly from PDF drawing operators
 *    (m, l, re, S, s, B, B*, b, b*, f, f*, F) — immune to watermarks and horizontal header borders.
 * 2) Wraps ONLY the edited line's text drawing operators (Tj, TJ, ', ") in `3 Tr ... <prevTr> Tr`
 *    so diagonal watermarks, vertical borders, logos, and shaded rows remain 100% untouched.
 */
object PdfStreamSuppressor {

    private fun mulMat(m1: FloatArray, m2: FloatArray): FloatArray = floatArrayOf(
        m1[0] * m2[0] + m1[1] * m2[2],
        m1[0] * m2[1] + m1[1] * m2[3],
        m1[2] * m2[0] + m1[3] * m2[2],
        m1[2] * m2[1] + m1[3] * m2[3],
        m1[4] * m2[0] + m1[5] * m2[2] + m2[4],
        m1[4] * m2[1] + m1[5] * m2[3] + m2[5]
    )

    private fun applyMat(m: FloatArray, x: Float, y: Float): Pair<Float, Float> =
        (x * m[0] + y * m[2] + m[4]) to (x * m[1] + y * m[3] + m[5])

    private data class VisualPoint(val nx: Float, val ny: Float, val dispW: Float, val dispH: Float)

    private fun pdfPointToVisualNorm(px: Float, py: Float, box: PDRectangle, rotDeg: Int): VisualPoint {
        val x0 = box.lowerLeftX
        val y0 = box.lowerLeftY
        val w = max(1f, box.width)
        val h = max(1f, box.height)
        val ux = px - x0
        val uy = py - y0
        val rot = ((rotDeg % 360) + 360) % 360
        val vx: Float
        val vyTop: Float
        val dispW: Float
        val dispH: Float
        when (rot) {
            90 -> { vx = uy; vyTop = ux; dispW = h; dispH = w }
            180 -> { vx = w - ux; vyTop = uy; dispW = w; dispH = h }
            270 -> { vx = h - uy; vyTop = w - ux; dispW = h; dispH = w }
            else -> { vx = ux; vyTop = h - uy; dispW = w; dispH = h }
        }
        return VisualPoint(vx / dispW, vyTop / dispH, dispW, dispH)
    }

    private fun numVal(obj: Any?): Float? = when (obj) {
        is COSNumber -> obj.floatValue()
        else -> null
    }

    /**
     * Extracts normalized [0..1] vector vertical divider segments directly from a PDPage.
     */
    fun extractVerticalRules(pdPage: PDPage): List<PdfVerticalRule> = runCatching {
        val box = pdPage.cropBox ?: pdPage.mediaBox ?: PDRectangle.A4
        val rot = pdPage.rotation
        val parser = PDFStreamParser(pdPage)
        parser.parse()
        val tokens = parser.tokens ?: return@runCatching emptyList<PdfVerticalRule>()

        val rules = mutableListOf<PdfVerticalRule>()
        var ctm = floatArrayOf(1f, 0f, 0f, 1f, 0f, 0f)
        val stack = ArrayDeque<FloatArray>()
        val pendingVerts = mutableListOf<PdfVerticalRule>()
        val pendingRectVerts = mutableListOf<PdfVerticalRule>()
        val operands = mutableListOf<Any>()

        var curX = 0f
        var curY = 0f
        var startX = 0f
        var startY = 0f

        fun pushSeg(target: MutableList<PdfVerticalRule>, x1: Float, y1: Float, x2: Float, y2: Float) {
            val (ux1, uy1) = applyMat(ctm, x1, y1)
            val (ux2, uy2) = applyMat(ctm, x2, y2)
            val v1 = pdfPointToVisualNorm(ux1, uy1, box, rot)
            val v2 = pdfPointToVisualNorm(ux2, uy2, box, rot)
            val dxPt = abs(v2.nx - v1.nx) * v1.dispW
            val dyPt = abs(v2.ny - v1.ny) * v1.dispH
            if (dxPt <= 2.2f && dyPt >= 9f) {
                target.add(PdfVerticalRule((v1.nx + v2.nx) * 0.5f, min(v1.ny, v2.ny), max(v1.ny, v2.ny)))
            }
        }

        fun pushRect(x: Float, y: Float, w: Float, h: Float) {
            val (ux1, uy1) = applyMat(ctm, x, y)
            val (ux2, uy2) = applyMat(ctm, x + w, y + h)
            val v1 = pdfPointToVisualNorm(ux1, uy1, box, rot)
            val v2 = pdfPointToVisualNorm(ux2, uy2, box, rot)
            val rwPt = abs(v2.nx - v1.nx) * v1.dispW
            val rhPt = abs(v2.ny - v1.ny) * v1.dispH
            if (rwPt <= 3.5f && rhPt >= 9f) {
                // Thin filled vertical border bar
                pendingRectVerts.add(PdfVerticalRule((v1.nx + v2.nx) * 0.5f, min(v1.ny, v2.ny), max(v1.ny, v2.ny)))
            } else if (rwPt > 3.5f && rhPt >= 9f) {
                // Table cell outline rectangle -> record left & right vertical edges for stroked paths
                pushSeg(pendingVerts, x, y, x, y + h)
                pushSeg(pendingVerts, x + w, y, x + w, y + h)
            }
        }

        for (tok in tokens) {
            if (tok !is Operator) {
                operands.add(tok)
                continue
            }
            when (tok.name) {
                "q" -> stack.addLast(ctm.copyOf())
                "Q" -> if (stack.isNotEmpty()) ctm = stack.removeLast()
                "cm" -> if (operands.size >= 6) {
                    val m = FloatArray(6) { i -> numVal(operands[operands.size - 6 + i]) ?: 0f }
                    ctm = mulMat(m, ctm)
                }
                "m" -> if (operands.size >= 2) {
                    curX = numVal(operands[operands.size - 2]) ?: curX
                    curY = numVal(operands[operands.size - 1]) ?: curY
                    startX = curX; startY = curY
                }
                "l" -> if (operands.size >= 2) {
                    val nx = numVal(operands[operands.size - 2]) ?: curX
                    val ny = numVal(operands[operands.size - 1]) ?: curY
                    pushSeg(pendingVerts, curX, curY, nx, ny)
                    curX = nx; curY = ny
                }
                "h" -> {
                    pushSeg(pendingVerts, curX, curY, startX, startY)
                    curX = startX; curY = startY
                }
                "re" -> if (operands.size >= 4) {
                    val rx = numVal(operands[operands.size - 4]) ?: 0f
                    val ry = numVal(operands[operands.size - 3]) ?: 0f
                    val rw = numVal(operands[operands.size - 2]) ?: 0f
                    val rh = numVal(operands[operands.size - 1]) ?: 0f
                    pushRect(rx, ry, rw, rh)
                }
                "S", "s", "B", "B*", "b", "b*" -> {
                    rules.addAll(pendingVerts)
                    rules.addAll(pendingRectVerts)
                    pendingVerts.clear()
                    pendingRectVerts.clear()
                }
                "f", "F", "f*" -> {
                    rules.addAll(pendingRectVerts)
                    pendingVerts.clear()
                    pendingRectVerts.clear()
                }
                "n" -> {
                    pendingVerts.clear()
                    pendingRectVerts.clear()
                }
            }
            operands.clear()
        }

        if (rules.size <= 1) return@runCatching rules
        val sorted = rules.sortedWith(compareBy<PdfVerticalRule> { it.x }.thenBy { it.y1 })
        val merged = mutableListOf<PdfVerticalRule>()
        for (r in sorted) {
            val prev = merged.lastOrNull()
            if (prev != null && abs(prev.x - r.x) <= 0.003f && r.y1 <= prev.y2 + 0.004f) {
                merged[merged.lastIndex] = PdfVerticalRule((prev.x + r.x) * 0.5f, prev.y1, max(prev.y2, r.y2))
            } else {
                merged.add(r)
            }
        }
        merged
    }.getOrDefault(emptyList())

    private fun estimateStringGlyphs(cosStr: COSString): Int {
        val bytes = cosStr.bytes ?: return 0
        if (bytes.isEmpty()) return 0
        // Detect 2-byte Identity-H CID strings where high bytes are mostly 0x00
        if (bytes.size >= 4 && bytes.size % 2 == 0) {
            var zeroHigh = 0
            val pairs = bytes.size / 2
            for (p in 0 until pairs) {
                if (bytes[p * 2] == 0.toByte()) zeroHigh++
            }
            if (zeroHigh >= pairs / 2) return pairs
        }
        return bytes.size
    }

    private fun matchesTarget(nx: Float, ny: Float, target: PdfTextAnnotation): Boolean {
        val ty = target.yFraction
        val th = max(0.012f, target.heightFraction.takeIf { it > 0f } ?: 0.02f)
        val padY = max(0.004f, th * 0.35f)
        if (ny < ty - padY * 0.5f || ny > ty + th + padY) return false

        val tx = target.xFraction
        val tw = max(0.012f, target.widthFraction)
        val minAllowedX = target.cellLeftFraction?.let { cl ->
            if (cl > 0f) max(cl - 0.003f, tx - 0.012f) else tx - 0.010f
        } ?: (tx - 0.010f)
        val maxAllowedX = target.cellRightFraction?.let { cr ->
            if (cr > tx) min(cr + 0.002f, tx + tw + 0.010f) else tx + tw + 0.010f
        } ?: (tx + tw + 0.010f)

        return nx in minAllowedX..maxAllowedX
    }

    private fun splitTjArrayByGap(arr: COSArray): List<List<COSBase>> {
        val segs = mutableListOf<List<COSBase>>()
        val cur = mutableListOf<COSBase>()
        for (i in 0 until arr.size()) {
            val item = arr.get(i)
            val isJump = item is COSNumber && item.floatValue() <= -180f &&
                cur.any { it is COSString }
            if (isJump) {
                segs.add(cur.toList())
                cur.clear()
            }
            cur.add(item)
        }
        if (cur.isNotEmpty()) segs.add(cur.toList())
        return segs
    }

    /**
     * Rewrites the PDPage content stream so matching edited text lines are rendered with
     * `3 Tr` (invisible). Returns the set of annotation IDs successfully suppressed.
     */
    fun suppressPageText(
        outDoc: PDDocument,
        outPage: PDPage,
        targets: List<PdfTextAnnotation>,
        totalRot: Int
    ): Set<String> {
        if (targets.isEmpty()) return emptySet()
        return runCatching {
            val box = outPage.cropBox ?: outPage.mediaBox ?: PDRectangle.A4
            val parser = PDFStreamParser(outPage)
            parser.parse()
            val tokens = parser.tokens ?: return@runCatching emptySet<String>()

            val matchedIds = mutableSetOf<String>()
            val newTokens = mutableListOf<Any>()
            val operands = mutableListOf<Any>()

            data class Gs(
                val ctm: FloatArray,
                val textMode: Int,
                val fontSize: Float,
                val hScale: Float,
                val charSpace: Float,
                val leading: Float
            )
            var ctm = floatArrayOf(1f, 0f, 0f, 1f, 0f, 0f)
            var textMode = 0
            var fontSize = 12f
            var hScale = 1f
            var charSpace = 0f
            var leading = 0f
            var tm = floatArrayOf(1f, 0f, 0f, 1f, 0f, 0f)
            var tlm = floatArrayOf(1f, 0f, 0f, 1f, 0f, 0f)
            val stack = ArrayDeque<Gs>()
            var changed = false

            fun flushOperands() {
                newTokens.addAll(operands)
                operands.clear()
            }

            fun advanceTextX(glyphs: Int, tjAdj: Float) {
                val dx = (glyphs * (fontSize * 0.50f + charSpace) + (-tjAdj / 1000f) * fontSize) * hScale
                tm = mulMat(floatArrayOf(1f, 0f, 0f, 1f, dx, 0f), tm)
            }

            fun curPos(): VisualPoint {
                val trm = mulMat(tm, ctm)
                return pdfPointToVisualNorm(trm[4], trm[5], box, totalRot)
            }

            fun emitTr(mode: Int) {
                newTokens.add(COSInteger.get(mode.toLong()))
                newTokens.add(Operator.getOperator("Tr"))
            }

            fun matchingIdsAt(pos: VisualPoint): List<String> =
                targets.filter { matchesTarget(pos.nx, pos.ny, it) }.map { it.id }

            for (tok in tokens) {
                if (tok !is Operator) {
                    operands.add(tok)
                    continue
                }
                val op = tok.name
                when (op) {
                    "q" -> {
                        stack.addLast(Gs(ctm.copyOf(), textMode, fontSize, hScale, charSpace, leading))
                        flushOperands(); newTokens.add(tok)
                    }
                    "Q" -> {
                        if (stack.isNotEmpty()) {
                            val st = stack.removeLast()
                            ctm = st.ctm; textMode = st.textMode; fontSize = st.fontSize
                            hScale = st.hScale; charSpace = st.charSpace; leading = st.leading
                        }
                        flushOperands(); newTokens.add(tok)
                    }
                    "cm" -> {
                        if (operands.size >= 6) {
                            val m = FloatArray(6) { i -> numVal(operands[operands.size - 6 + i]) ?: 0f }
                            ctm = mulMat(m, ctm)
                        }
                        flushOperands(); newTokens.add(tok)
                    }
                    "BT" -> {
                        tm = floatArrayOf(1f, 0f, 0f, 1f, 0f, 0f)
                        tlm = floatArrayOf(1f, 0f, 0f, 1f, 0f, 0f)
                        flushOperands(); newTokens.add(tok)
                    }
                    "ET" -> {
                        flushOperands(); newTokens.add(tok)
                    }
                    "Tf" -> {
                        if (operands.size >= 2) {
                            val sz = numVal(operands.last())
                            if (sz != null && sz > 0f) fontSize = sz
                        }
                        flushOperands(); newTokens.add(tok)
                    }
                    "Tr" -> {
                        if (operands.isNotEmpty()) {
                            numVal(operands.last())?.let { textMode = it.toInt() }
                        }
                        flushOperands(); newTokens.add(tok)
                    }
                    "Tz" -> {
                        if (operands.isNotEmpty()) {
                            numVal(operands.last())?.let { if (it > 0f) hScale = it / 100f }
                        }
                        flushOperands(); newTokens.add(tok)
                    }
                    "Tc" -> {
                        if (operands.isNotEmpty()) {
                            numVal(operands.last())?.let { charSpace = it }
                        }
                        flushOperands(); newTokens.add(tok)
                    }
                    "TL" -> {
                        if (operands.isNotEmpty()) {
                            numVal(operands.last())?.let { leading = it }
                        }
                        flushOperands(); newTokens.add(tok)
                    }
                    "Tm" -> {
                        if (operands.size >= 6) {
                            val m = FloatArray(6) { i -> numVal(operands[operands.size - 6 + i]) ?: 0f }
                            tm = m.copyOf(); tlm = m.copyOf()
                        }
                        flushOperands(); newTokens.add(tok)
                    }
                    "Td" -> {
                        if (operands.size >= 2) {
                            val tx = numVal(operands[operands.size - 2]) ?: 0f
                            val ty = numVal(operands[operands.size - 1]) ?: 0f
                            tlm = mulMat(floatArrayOf(1f, 0f, 0f, 1f, tx, ty), tlm)
                            tm = tlm.copyOf()
                        }
                        flushOperands(); newTokens.add(tok)
                    }
                    "TD" -> {
                        if (operands.size >= 2) {
                            val tx = numVal(operands[operands.size - 2]) ?: 0f
                            val ty = numVal(operands[operands.size - 1]) ?: 0f
                            leading = -ty
                            tlm = mulMat(floatArrayOf(1f, 0f, 0f, 1f, tx, ty), tlm)
                            tm = tlm.copyOf()
                        }
                        flushOperands(); newTokens.add(tok)
                    }
                    "T*" -> {
                        tlm = mulMat(floatArrayOf(1f, 0f, 0f, 1f, 0f, -leading), tlm)
                        tm = tlm.copyOf()
                        flushOperands(); newTokens.add(tok)
                    }
                    "Tj" -> {
                        val strTok = operands.lastOrNull() as? COSString
                        if (strTok == null) {
                            flushOperands(); newTokens.add(tok)
                        } else {
                            for (p in 0 until operands.size - 1) newTokens.add(operands[p])
                            operands.clear()
                            val pos = curPos()
                            val hits = matchingIdsAt(pos)
                            advanceTextX(estimateStringGlyphs(strTok), 0f)
                            if (hits.isNotEmpty()) {
                                matchedIds.addAll(hits)
                                if (textMode != 3) emitTr(3)
                                newTokens.add(strTok); newTokens.add(tok)
                                if (textMode != 3) emitTr(textMode)
                                changed = true
                            } else {
                                newTokens.add(strTok); newTokens.add(tok)
                            }
                        }
                    }
                    "'" -> {
                        val strTok = operands.lastOrNull() as? COSString
                        tlm = mulMat(floatArrayOf(1f, 0f, 0f, 1f, 0f, -leading), tlm)
                        tm = tlm.copyOf()
                        if (strTok == null) {
                            flushOperands(); newTokens.add(tok)
                        } else {
                            operands.clear()
                            val pos = curPos()
                            val hits = matchingIdsAt(pos)
                            advanceTextX(estimateStringGlyphs(strTok), 0f)
                            if (hits.isNotEmpty()) {
                                matchedIds.addAll(hits)
                                if (textMode != 3) emitTr(3)
                                newTokens.add(strTok); newTokens.add(tok)
                                if (textMode != 3) emitTr(textMode)
                                changed = true
                            } else {
                                newTokens.add(strTok); newTokens.add(tok)
                            }
                        }
                    }
                    "\"" -> {
                        val strTok = operands.lastOrNull() as? COSString
                        if (operands.size >= 3) numVal(operands[operands.size - 2])?.let { charSpace = it }
                        tlm = mulMat(floatArrayOf(1f, 0f, 0f, 1f, 0f, -leading), tlm)
                        tm = tlm.copyOf()
                        if (strTok == null || operands.size < 3) {
                            flushOperands(); newTokens.add(tok)
                        } else {
                            val aw = operands[operands.size - 3]
                            val ac = operands[operands.size - 2]
                            operands.clear()
                            val pos = curPos()
                            val hits = matchingIdsAt(pos)
                            advanceTextX(estimateStringGlyphs(strTok), 0f)
                            if (hits.isNotEmpty()) {
                                matchedIds.addAll(hits)
                                if (textMode != 3) emitTr(3)
                                newTokens.add(aw); newTokens.add(ac); newTokens.add(strTok); newTokens.add(tok)
                                if (textMode != 3) emitTr(textMode)
                                changed = true
                            } else {
                                newTokens.add(aw); newTokens.add(ac); newTokens.add(strTok); newTokens.add(tok)
                            }
                        }
                    }
                    "TJ" -> {
                        val arr = operands.lastOrNull() as? COSArray
                        if (arr == null) {
                            flushOperands(); newTokens.add(tok)
                        } else {
                            for (p in 0 until operands.size - 1) newTokens.add(operands[p])
                            operands.clear()
                            val segs = splitTjArrayByGap(arr)
                            if (segs.size <= 1) {
                                val pos = curPos()
                                var glyphs = 0
                                var adj = 0f
                                for (k in 0 until arr.size()) {
                                    when (val it = arr.get(k)) {
                                        is COSString -> glyphs += estimateStringGlyphs(it)
                                        is COSNumber -> adj += it.floatValue()
                                    }
                                }
                                val hits = matchingIdsAt(pos)
                                advanceTextX(glyphs, adj)
                                if (hits.isNotEmpty()) {
                                    matchedIds.addAll(hits)
                                    if (textMode != 3) emitTr(3)
                                    newTokens.add(arr); newTokens.add(tok)
                                    if (textMode != 3) emitTr(textMode)
                                    changed = true
                                } else {
                                    newTokens.add(arr); newTokens.add(tok)
                                }
                            } else {
                                var anyHit = false
                                val segResults = mutableListOf<Pair<List<COSBase>, Boolean>>()
                                for (seg in segs) {
                                    var sIdx = 0
                                    if (seg.firstOrNull() is COSNumber) {
                                        advanceTextX(0, (seg.first() as COSNumber).floatValue())
                                        sIdx = 1
                                    }
                                    val pos = curPos()
                                    var glyphs = 0
                                    var restAdj = 0f
                                    for (k in sIdx until seg.size) {
                                        when (val it = seg[k]) {
                                            is COSString -> glyphs += estimateStringGlyphs(it)
                                            is COSNumber -> restAdj += it.floatValue()
                                        }
                                    }
                                    val hits = matchingIdsAt(pos)
                                    advanceTextX(glyphs, restAdj)
                                    if (hits.isNotEmpty()) {
                                        anyHit = true
                                        matchedIds.addAll(hits)
                                    }
                                    segResults.add(seg to hits.isNotEmpty())
                                }
                                if (!anyHit) {
                                    newTokens.add(arr); newTokens.add(tok)
                                } else {
                                    for ((seg, hit) in segResults) {
                                        val subArr = COSArray()
                                        seg.forEach { subArr.add(it) }
                                        if (hit && textMode != 3) emitTr(3)
                                        newTokens.add(subArr); newTokens.add(tok)
                                        if (hit && textMode != 3) emitTr(textMode)
                                    }
                                    changed = true
                                }
                            }
                        }
                    }
                    else -> {
                        flushOperands()
                        newTokens.add(tok)
                    }
                }
            }
            flushOperands()

            if (changed && matchedIds.isNotEmpty()) {
                val newStream = PDStream(outDoc)
                newStream.createOutputStream(com.tom_roush.pdfbox.cos.COSName.FLATE_DECODE).use { os ->
                    ContentStreamWriter(os).writeTokens(newTokens)
                }
                outPage.setContents(newStream)
            }
            matchedIds
        }.getOrDefault(emptySet())
    }
}
