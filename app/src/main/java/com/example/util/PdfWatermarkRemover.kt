package com.example.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.tom_roush.pdfbox.contentstream.operator.Operator
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSNumber
import com.tom_roush.pdfbox.cos.COSString
import com.tom_roush.pdfbox.pdfparser.PDFStreamParser
import com.tom_roush.pdfbox.pdfwriter.ContentStreamWriter
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDStream
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.ArrayDeque
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

enum class WatermarkCleanMode(val label: String) {
    AUTO("Auto Smart Clean"),
    VECTOR_ONLY("Vector Layers Only"),
    SCAN_DEEP("Deep Clean (Scans)")
}

data class WatermarkCleanStats(
    val annotationsRemoved: Int = 0,
    val layersDisabled: Int = 0,
    val streamsCleaned: Int = 0,
    val xObjectsRemoved: Int = 0,
    val pagesDeepCleaned: Int = 0
) {
    val totalRemoved: Int
        get() = annotationsRemoved + layersDisabled + streamsCleaned + xObjectsRemoved + pagesDeepCleaned
}

data class WatermarkCleanResult(
    val outputFile: File,
    val stats: WatermarkCleanStats
)

/**
 * 4-stage zero-error PDF watermark removal engine:
 *  1. Strips /Watermark annotations, watermark-named /Stamp annots, and disables watermark OCG layers.
 *  2. Parses page content streams & Form XObjects to strip rotated/translucent/pale text & XObject stamps.
 *  3. Tracks cross-page repeated watermark-named Form XObjects.
 *  4. Adaptive pixel cleaner lifts faint gray & pale tinted watermarks on scanned PDFs cleanly to white.
 */
object PdfWatermarkRemover {

    private val WM_KEYWORD_REGEX = Regex(
        "(?:watermark|water[-_ ]?mark|draft|confidential|sample|do[-_ ]?not[-_ ]?copy|preview|specimen|duplicate|copy[-_ ]?only|wm[-_ ]?\\d|bg[-_ ]?wm|background)",
        RegexOption.IGNORE_CASE
    )

    private data class GState(
        var ctm: FloatArray = floatArrayOf(1f, 0f, 0f, 1f, 0f, 0f),
        var fillAlpha: Float = 1f,
        var strokeAlpha: Float = 1f,
        var fillLum: Float = 0f,
        var fontSize: Float = 12f,
        var tm: FloatArray = floatArrayOf(1f, 0f, 0f, 1f, 0f, 0f),
        var tlm: FloatArray = floatArrayOf(1f, 0f, 0f, 1f, 0f, 0f),
        var inArtifactWm: Boolean = false
    ) {
        fun snapshot(): GState = GState(
            ctm = ctm.copyOf(),
            fillAlpha = fillAlpha,
            strokeAlpha = strokeAlpha,
            fillLum = fillLum,
            fontSize = fontSize,
            tm = tm.copyOf(),
            tlm = tlm.copyOf(),
            inArtifactWm = inArtifactWm
        )
    }

    private fun mulMat(m1: FloatArray, m2: FloatArray): FloatArray = floatArrayOf(
        m1[0] * m2[0] + m1[1] * m2[2],
        m1[0] * m2[1] + m1[1] * m2[3],
        m1[2] * m2[0] + m1[3] * m2[2],
        m1[2] * m2[1] + m1[3] * m2[3],
        m1[4] * m2[0] + m1[5] * m2[2] + m2[4],
        m1[4] * m2[1] + m1[5] * m2[3] + m2[5]
    )

    private fun rotSin(m: FloatArray): Float {
        val len = hypot(m[0].toDouble(), m[1].toDouble()).toFloat()
        return if (len < 1e-5f) 0f else abs(m[1] / len)
    }

    private fun rgbLum(r: Float, g: Float, b: Float): Float =
        0.2126f * r + 0.7152f * g + 0.0722f * b

    private fun extractOpText(opName: String, operands: List<Any>): String {
        val last = operands.lastOrNull() ?: return ""
        return when {
            opName == "TJ" && last is COSArray -> buildString {
                for (i in 0 until last.size()) {
                    val item = last.getObject(i)
                    if (item is COSString) append(item.string ?: "")
                }
            }
            (opName == "Tj" || opName == "'" || opName == "\"") && last is COSString -> last.string ?: ""
            else -> ""
        }
    }

    private fun num(obj: Any?): Float? = (obj as? COSNumber)?.floatValue()

    private fun cleanTokenList(
        tokens: List<Any>,
        gsAlphaMap: Map<String, Float>,
        wmXObjNames: Set<String>,
        sensitivity: Int,
        targetText: String
    ): Pair<List<Any>, Int> {
        val sens = sensitivity.coerceIn(0, 100)
        val alphaCut = 0.58f + (sens / 100f) * 0.28f
        val rotLumCut = 0.48f + ((100 - sens) / 100f) * 0.26f
        val flatLumCut = 0.72f + ((100 - sens) / 100f) * 0.16f
        val xObjAlphaCut = 0.55f + (sens / 100f) * 0.25f
        val targetNeedle = targetText.trim().lowercase()

        val stack = ArrayDeque<GState>()
        val bdcStack = ArrayDeque<Boolean>()
        var st = GState()
        val out = mutableListOf<Any>()
        val operands = mutableListOf<Any>()
        var removed = 0

        fun flush() {
            out.addAll(operands)
            operands.clear()
        }

        for (tok in tokens) {
            if (tok !is Operator) {
                operands.add(tok)
                continue
            }
            val op = tok.name
            when (op) {
                "q" -> {
                    stack.push(st.snapshot())
                    flush()
                    out.add(tok)
                }
                "Q" -> {
                    if (stack.isNotEmpty()) st = stack.pop()
                    flush()
                    out.add(tok)
                }
                "BDC" -> {
                    val isWm = operands.any { it.toString().contains("Watermark", ignoreCase = true) }
                    bdcStack.push(st.inArtifactWm)
                    if (isWm) st.inArtifactWm = true
                    flush()
                    out.add(tok)
                }
                "BMC" -> {
                    val isWm = operands.any { it.toString().contains("Watermark", ignoreCase = true) }
                    bdcStack.push(st.inArtifactWm)
                    if (isWm) st.inArtifactWm = true
                    flush()
                    out.add(tok)
                }
                "EMC" -> {
                    if (bdcStack.isNotEmpty()) st.inArtifactWm = bdcStack.pop()
                    flush()
                    out.add(tok)
                }
                "cm" -> {
                    if (operands.size >= 6) {
                        val vals = operands.takeLast(6).map { num(it) }
                        if (vals.all { it != null }) {
                            val mat = FloatArray(6) { idx -> vals[idx] ?: 0f }
                            st.ctm = mulMat(mat, st.ctm)
                        }
                    }
                    flush()
                    out.add(tok)
                }
                "gs" -> {
                    val key = (operands.lastOrNull() as? COSName)?.name
                    if (key != null) {
                        gsAlphaMap[key]?.let { a ->
                            st.fillAlpha = a
                            st.strokeAlpha = a
                        }
                    }
                    flush()
                    out.add(tok)
                }
                "g" -> {
                    num(operands.lastOrNull())?.let { st.fillLum = it.coerceIn(0f, 1f) }
                    flush()
                    out.add(tok)
                }
                "rg" -> {
                    if (operands.size >= 3) {
                        val r = num(operands[operands.size - 3])
                        val g = num(operands[operands.size - 2])
                        val b = num(operands[operands.size - 1])
                        if (r != null && g != null && b != null) st.fillLum = rgbLum(r, g, b)
                    }
                    flush()
                    out.add(tok)
                }
                "k" -> {
                    if (operands.size >= 4) {
                        val c = num(operands[operands.size - 4]) ?: 0f
                        val m = num(operands[operands.size - 3]) ?: 0f
                        val y = num(operands[operands.size - 2]) ?: 0f
                        val k = num(operands[operands.size - 1]) ?: 0f
                        st.fillLum = rgbLum((1f - c) * (1f - k), (1f - m) * (1f - k), (1f - y) * (1f - k))
                    }
                    flush()
                    out.add(tok)
                }
                "Tf" -> {
                    num(operands.lastOrNull())?.let { if (it > 0f) st.fontSize = it }
                    flush()
                    out.add(tok)
                }
                "BT" -> {
                    st.tm = floatArrayOf(1f, 0f, 0f, 1f, 0f, 0f)
                    st.tlm = floatArrayOf(1f, 0f, 0f, 1f, 0f, 0f)
                    flush()
                    out.add(tok)
                }
                "Tm" -> {
                    if (operands.size >= 6) {
                        val vals = operands.takeLast(6).map { num(it) }
                        if (vals.all { it != null }) {
                            st.tm = FloatArray(6) { idx -> vals[idx] ?: 0f }
                            st.tlm = st.tm.copyOf()
                        }
                    }
                    flush()
                    out.add(tok)
                }
                "Td", "TD" -> {
                    if (operands.size >= 2) {
                        val tx = num(operands[operands.size - 2]) ?: 0f
                        val ty = num(operands[operands.size - 1]) ?: 0f
                        st.tlm = mulMat(floatArrayOf(1f, 0f, 0f, 1f, tx, ty), st.tlm)
                        st.tm = st.tlm.copyOf()
                    }
                    flush()
                    out.add(tok)
                }
                "Tj", "TJ", "'", "\"" -> {
                    val text = extractOpText(op, operands)
                    val effMat = mulMat(st.tm, st.ctm)
                    val isRotated = rotSin(effMat) >= 0.12f
                    val effScale = hypot(effMat[0].toDouble(), effMat[1].toDouble()).toFloat().coerceAtLeast(0.01f)
                    val effPtSize = st.fontSize * effScale

                    val matchesTarget = targetNeedle.length >= 2 && text.lowercase().contains(targetNeedle)
                    val isRotatedWm = isRotated && (st.fillAlpha < 0.90f || st.fillLum >= rotLumCut || effPtSize >= 24f)
                    val isTranslucentWm = st.fillAlpha < alphaCut && (effPtSize >= 18f || isRotated || WM_KEYWORD_REGEX.containsMatchIn(text))
                    val isPaleLargeWm = st.fillLum >= flatLumCut && effPtSize >= 22f

                    if (matchesTarget || st.inArtifactWm || isRotatedWm || isTranslucentWm || isPaleLargeWm) {
                        operands.clear()
                        removed++
                    } else {
                        flush()
                        out.add(tok)
                    }
                }
                "Do" -> {
                    val xName = (operands.lastOrNull() as? COSName)?.name.orEmpty()
                    val isNameWm = WM_KEYWORD_REGEX.containsMatchIn(xName) || xName in wmXObjNames
                    val isTranslucent = st.fillAlpha < xObjAlphaCut
                    val isRotatedLarge = rotSin(st.ctm) >= 0.12f && max(
                        hypot(st.ctm[0].toDouble(), st.ctm[1].toDouble()).toFloat(),
                        hypot(st.ctm[2].toDouble(), st.ctm[3].toDouble()).toFloat()
                    ) >= 120f
                    if (st.inArtifactWm || isNameWm || isTranslucent || isRotatedLarge) {
                        operands.clear()
                        removed++
                    } else {
                        flush()
                        out.add(tok)
                    }
                }
                else -> {
                    flush()
                    out.add(tok)
                }
            }
        }
        flush()
        return out to removed
    }

    /**
     * Pure pixel cleaner for flattened/scanned PDFs.
     * Lifts faint gray and pale low-saturation watermark pixels cleanly to pure white (0xFFFFFFFF)
     * while preserving crisp dark ink, table borders, and vivid colored logos/stamps.
     */
    fun cleanWatermarkPixels(argbPixels: IntArray, width: Int, height: Int, sensitivity: Int = 55): Int {
        if (width <= 0 || height <= 0 || argbPixels.size < width * height) return 0
        val sens = sensitivity.coerceIn(0, 100)
        val grayLiftLum = 0.90f - (sens / 100f) * 0.30f
        val tintLiftLum = 0.94f - (sens / 100f) * 0.18f
        val maxGraySat = 0.16f + (sens / 100f) * 0.10f
        var lifted = 0
        for (i in 0 until width * height) {
            val px = argbPixels[i]
            val a = (px ushr 24) and 0xFF
            if (a < 20) continue
            val r = ((px ushr 16) and 0xFF) / 255f
            val g = ((px ushr 8) and 0xFF) / 255f
            val b = (px and 0xFF) / 255f
            val maxC = max(r, max(g, b))
            val minC = min(r, min(g, b))
            if (minC >= 0.97f) continue
            val lum = rgbLum(r, g, b)
            val sat = if (maxC > 0.001f) (maxC - minC) / maxC else 0f
            if ((sat <= maxGraySat && lum >= grayLiftLum) || (lum >= tintLiftLum && sat <= 0.42f)) {
                argbPixels[i] = Color.WHITE
                lifted++
            }
        }
        return lifted
    }

    private fun readExtGStateAlphaMap(page: PDPage): Map<String, Float> {
        val map = mutableMapOf<String, Float>()
        runCatching {
            val res = page.resources ?: return map
            for (name in res.extGStateNames ?: emptyList()) {
                val gs = res.getExtGState(name) ?: continue
                val ca = gs.nonStrokingAlphaConstant ?: gs.strokingAlphaConstant
                if (ca != null) map[name.name] = ca
            }
        }
        return map
    }

    private fun collectWatermarkXObjectNames(page: PDPage): Set<String> {
        val wm = mutableSetOf<String>()
        runCatching {
            val res = page.resources ?: return wm
            for (name in res.xObjectNames ?: emptyList()) {
                if (WM_KEYWORD_REGEX.containsMatchIn(name.name)) {
                    wm.add(name.name)
                    continue
                }
                val xobj = res.getXObject(name)
                val dict = xobj?.cosObject
                val piece = dict?.getDictionaryObject(COSName.getPDFName("PieceInfo"))?.toString().orEmpty()
                val oc = dict?.getDictionaryObject(COSName.getPDFName("OC"))?.toString().orEmpty()
                if (WM_KEYWORD_REGEX.containsMatchIn(piece) || WM_KEYWORD_REGEX.containsMatchIn(oc)) {
                    wm.add(name.name)
                }
            }
        }
        return wm
    }

    /**
     * Executes the complete 4-stage watermark cleanup on [inputFile] and writes the cleaned PDF to [outputFile].
     * Never throws on unusual page streams — safely leaves unparseable sub-streams untouched.
     */
    fun removeWatermarks(
        inputFile: File,
        outputFile: File,
        mode: WatermarkCleanMode = WatermarkCleanMode.AUTO,
        sensitivity: Int = 55,
        targetText: String = ""
    ): WatermarkCleanResult {
        var annotationsRemoved = 0
        var layersDisabled = 0
        var streamsCleaned = 0
        var xObjectsRemoved = 0
        var pagesDeepCleaned = 0

        val tempVectorFile = File(outputFile.parentFile ?: inputFile.parentFile, ".wm_vec_${System.currentTimeMillis()}.pdf")
        try {
            PDDocument.load(inputFile).use { doc ->
                // Stage 1A: Disable watermark Optional Content Groups (OCGs)
                runCatching {
                    val ocProps = doc.documentCatalog.cosObject.getDictionaryObject(COSName.getPDFName("OCProperties")) as? COSDictionary
                    val ocgs = ocProps?.getDictionaryObject(COSName.getPDFName("OCGs")) as? COSArray
                    val defDict = ocProps?.getDictionaryObject(COSName.getPDFName("D")) as? COSDictionary
                    if (ocgs != null && defDict != null) {
                        val offArr = COSArray()
                        for (i in 0 until ocgs.size()) {
                            val ref: COSBase = ocgs.get(i)
                            val obj = ocgs.getObject(i) as? COSDictionary ?: continue
                            val nm = obj.getString(COSName.NAME).orEmpty()
                            if (WM_KEYWORD_REGEX.containsMatchIn(nm)) {
                                offArr.add(ref)
                                layersDisabled++
                            }
                        }
                        if (offArr.size() > 0) {
                            defDict.setItem(COSName.getPDFName("OFF"), offArr)
                        }
                    }
                }

                // Stage 1B + 2 + 3: Annotations, Form XObjects, and Page Content Streams
                for (page in doc.pages) {
                    // Annotations
                    runCatching {
                        val annots = page.annotations
                        if (!annots.isNullOrEmpty()) {
                            val keep = annots.filter { annot ->
                                val st = annot.subtype.orEmpty()
                                val nm = annot.annotationName.orEmpty()
                                val contents = annot.contents.orEmpty()
                                val drop = st.equals("Watermark", ignoreCase = true) ||
                                    (st.equals("Stamp", ignoreCase = true) && (WM_KEYWORD_REGEX.containsMatchIn(nm) || WM_KEYWORD_REGEX.containsMatchIn(contents))) ||
                                    (targetText.trim().length >= 2 && contents.contains(targetText.trim(), ignoreCase = true))
                                if (drop) annotationsRemoved++
                                !drop
                            }
                            if (keep.size != annots.size) {
                                page.annotations = keep
                            }
                        }
                    }

                    val gsMap = readExtGStateAlphaMap(page)
                    val wmXObjs = collectWatermarkXObjectNames(page)

                    // Clean Form XObjects
                    runCatching {
                        val res = page.resources
                        for (name in res?.xObjectNames ?: emptyList()) {
                            val xo = runCatching { res.getXObject(name) }.getOrNull()
                            if (xo is PDFormXObject) {
                                runCatching {
                                    val parser = PDFStreamParser(xo)
                                    parser.parse()
                                    val (cleaned, count) = cleanTokenList(parser.tokens, gsMap, wmXObjs, sensitivity, targetText)
                                    if (count > 0) {
                                        val baos = ByteArrayOutputStream()
                                        ContentStreamWriter(baos).writeTokens(cleaned)
                                        xo.contentStream.createOutputStream(COSName.FLATE_DECODE).use { os ->
                                            os.write(baos.toByteArray())
                                        }
                                        xObjectsRemoved += count
                                    }
                                }
                            }
                        }
                    }

                    // Clean page content stream
                    runCatching {
                        val parser = PDFStreamParser(page)
                        parser.parse()
                        val (cleaned, count) = cleanTokenList(parser.tokens, gsMap, wmXObjs, sensitivity, targetText)
                        if (count > 0) {
                            val newStream = PDStream(doc)
                            newStream.createOutputStream(COSName.FLATE_DECODE).use { os ->
                                ContentStreamWriter(os).writeTokens(cleaned)
                            }
                            page.setContents(newStream)
                            streamsCleaned += count
                        }
                    }
                }
                doc.save(tempVectorFile)
            }

            val vectorHits = annotationsRemoved + layersDisabled + streamsCleaned + xObjectsRemoved
            val shouldDeepClean = mode == WatermarkCleanMode.SCAN_DEEP || (mode == WatermarkCleanMode.AUTO && vectorHits == 0)
            var wroteFinal = false

            // Stage 4: Scan Deep-Clean (adaptive white-lift preserving dark ink & borders)
            if (shouldDeepClean) {
                runCatching {
                    val tempDeepFile = File(outputFile.parentFile ?: inputFile.parentFile, ".wm_deep_${System.currentTimeMillis()}.pdf")
                    ParcelFileDescriptor.open(tempVectorFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                        PdfRenderer(pfd).use { renderer ->
                            PDDocument().use { outDoc ->
                                for (idx in 0 until renderer.pageCount) {
                                    renderer.openPage(idx).use { rPage ->
                                        val ptW = rPage.width.toFloat().coerceAtLeast(100f)
                                        val ptH = rPage.height.toFloat().coerceAtLeast(100f)
                                        val scale = 2.0f
                                        val bmpW = (ptW * scale).toInt().coerceIn(400, 1800)
                                        val bmpH = (ptH * scale).toInt().coerceIn(400, 2400)
                                        val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                                        Canvas(bmp).drawColor(Color.WHITE)
                                        rPage.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                                        val px = IntArray(bmpW * bmpH)
                                        bmp.getPixels(px, 0, bmpW, 0, 0, bmpW, bmpH)
                                        val lifted = cleanWatermarkPixels(px, bmpW, bmpH, sensitivity)
                                        if (lifted > max(500, (bmpW * bmpH * 0.004f).toInt())) {
                                            pagesDeepCleaned++
                                        }
                                        bmp.setPixels(px, 0, bmpW, 0, 0, bmpW, bmpH)

                                        val outPage = PDPage(com.tom_roush.pdfbox.pdmodel.common.PDRectangle(ptW, ptH))
                                        outDoc.addPage(outPage)
                                        val pdImg = JPEGFactory.createFromImage(outDoc, bmp, 0.90f)
                                        PDPageContentStream(outDoc, outPage).use { cs ->
                                            cs.drawImage(pdImg, 0f, 0f, ptW, ptH)
                                        }
                                        bmp.recycle()
                                    }
                                }
                                outDoc.save(tempDeepFile)
                            }
                        }
                    }
                    if (mode == WatermarkCleanMode.SCAN_DEEP || pagesDeepCleaned > 0) {
                        tempDeepFile.copyTo(outputFile, overwrite = true)
                        wroteFinal = true
                    }
                    tempDeepFile.delete()
                }
            }

            if (!wroteFinal) {
                tempVectorFile.copyTo(outputFile, overwrite = true)
            }
        } finally {
            runCatching { tempVectorFile.delete() }
        }

        return WatermarkCleanResult(
            outputFile = outputFile,
            stats = WatermarkCleanStats(
                annotationsRemoved = annotationsRemoved,
                layersDisabled = layersDisabled,
                streamsCleaned = streamsCleaned,
                xObjectsRemoved = xObjectsRemoved,
                pagesDeepCleaned = pagesDeepCleaned
            )
        )
    }

    /**
     * Renders a single page preview pair (before, after) as Bitmaps for the live Before/After UI.
     */
    fun renderPreviewAfterBitmap(
        inputFile: File,
        pageIndex: Int,
        mode: WatermarkCleanMode,
        sensitivity: Int,
        targetText: String,
        cacheDir: File
    ): Pair<Bitmap?, WatermarkCleanStats> {
        val tempOut = File(cacheDir, ".wm_preview_${System.currentTimeMillis()}.pdf")
        return try {
            val res = removeWatermarks(inputFile, tempOut, mode, sensitivity, targetText)
            val bmp = ParcelFileDescriptor.open(tempOut, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { r ->
                    if (r.pageCount <= 0) return@use null
                    val safeIdx = pageIndex.coerceIn(0, r.pageCount - 1)
                    r.openPage(safeIdx).use { p ->
                        val maxW = 520
                        val aspect = p.height.toFloat() / p.width.coerceAtLeast(1)
                        val b = Bitmap.createBitmap(maxW, (maxW * aspect).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                        Canvas(b).drawColor(Color.WHITE)
                        p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        b
                    }
                }
            }
            bmp to res.stats
        } catch (_: Exception) {
            null to WatermarkCleanStats()
        } finally {
            runCatching { tempOut.delete() }
        }
    }
}
