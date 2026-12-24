package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix as AndroidMatrix
import com.example.data.model.DocumentFormatState
import com.example.data.model.EditorAlign
import com.example.data.model.EditorFont
import com.example.data.model.PdfDetectedLine
import com.example.data.model.PdfFormFieldType
import com.example.data.model.PdfLogicalPage
import com.example.data.model.PdfProLogic
import com.example.data.model.PdfRawGlyphSpan
import com.example.data.model.PdfShapeKind
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationWidget
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDAcroForm
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDCheckBox
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDRadioButton
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDTextField
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import com.tom_roush.pdfbox.util.Matrix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Real PdfBox-Android text-line detector and Sejda-grade vector PDF exporter.
 * Handles baseline line grouping, median background sampling, page reorder/insert/rotate/delete,
 * rotated image embedding, vector pencil/shapes, and true interactive AcroForm fields.
 */
object PdfBoxTextExtractor {

    private class SpanCollectorStripper : PDFTextStripper() {
        val spans = mutableListOf<PdfRawGlyphSpan>()

        override fun writeString(text: String?, textPositions: MutableList<TextPosition>?) {
            if (textPositions.isNullOrEmpty()) return
            for (tp in textPositions) {
                val ch = tp.unicode ?: continue
                if (ch.isEmpty()) continue
                val fontName = tp.font?.name?.lowercase().orEmpty()
                val fd = runCatching { tp.font?.fontDescriptor }.getOrNull()
                val isBold = Regex("(?:bold|black|heavy|semibold|semi[-_ ]?bold|demibold|demi|extrabold|ultrabold|xbold|boldmt|(?:^|[-_, +])bd(?:$|[-_, +0-9])|(?:^|[-_, ])w[6-9](?:$|[-_, ])|(?:^|[-_, ])[6-9]00(?:$|[-_, ]))")
                    .containsMatchIn(fontName) ||
                    (fd?.isForceBold == true) ||
                    ((fd?.fontWeight ?: 400f) >= 600f)
                val isItalic = fontName.contains("italic") || fontName.contains("oblique") ||
                    (fd?.isItalic == true)
                val h = max(1f, tp.heightDir)
                val w = max(0.5f, tp.widthDirAdj)
                val top = tp.yDirAdj - h
                val fs = tp.fontSizeInPt.takeIf { it > 0f } ?: h
                val detectedFontKey = PdfProLogic.resolveFontKeyFromPdfName(tp.font?.name)
                spans.add(
                    PdfRawGlyphSpan(
                        text = ch,
                        leftPx = tp.xDirAdj,
                        topPx = top,
                        widthPx = w,
                        heightPx = h,
                        baselinePx = tp.yDirAdj,
                        fontSizePt = fs,
                        isBold = isBold,
                        isItalic = isItalic,
                        fontKey = detectedFontKey
                    )
                )
            }
        }
    }

    suspend fun getPdfPageCount(file: File): Int = withContext(Dispatchers.IO) {
        if (!file.exists() || file.length() == 0L) return@withContext 0
        runCatching {
            PDDocument.load(file).use { doc -> doc.numberOfPages }
        }.getOrDefault(0)
    }

    suspend fun extractLinesFromPage(
        file: File,
        pageIndex: Int,
        pageBitmap: Bitmap? = null
    ): List<PdfDetectedLine> = withContext(Dispatchers.IO) {
        if (!file.exists() || file.length() == 0L || pageIndex < 0) return@withContext emptyList()
        val bmpPixels: IntArray?
        val bmpW: Int
        val bmpH: Int
        if (pageBitmap != null && !pageBitmap.isRecycled) {
            bmpW = pageBitmap.width
            bmpH = pageBitmap.height
            bmpPixels = runCatching {
                IntArray(bmpW * bmpH).also { pageBitmap.getPixels(it, 0, bmpW, 0, 0, bmpW, bmpH) }
            }.getOrNull()
        } else {
            bmpPixels = null
            bmpW = 0
            bmpH = 0
        }

        var vectorRules = emptyList<com.example.data.model.PdfVerticalRule>()
        val lines = runCatching {
            PDDocument.load(file).use { doc ->
                if (pageIndex >= doc.numberOfPages) return@use emptyList<PdfDetectedLine>()
                val pdPage = doc.getPage(pageIndex)
                val box = pdPage.cropBox ?: pdPage.mediaBox
                val rot = ((pdPage.rotation % 360) + 360) % 360
                val dispW = if (rot % 180 != 0) box.height else box.width
                val dispH = if (rot % 180 != 0) box.width else box.height
                vectorRules = PdfStreamSuppressor.extractVerticalRules(pdPage)
                val stripper = SpanCollectorStripper().apply {
                    sortByPosition = true
                    startPage = pageIndex + 1
                    endPage = pageIndex + 1
                }
                stripper.getText(doc)
                PdfProLogic.groupGlyphsIntoLines(stripper.spans, dispW, dispH, bmpPixels, bmpW, bmpH, vectorRules)
            }
        }.getOrDefault(emptyList())

        if (lines.isEmpty()) return@withContext lines

        runCatching {
            lines.map { line ->
                val (boundL, boundR) = PdfProLogic.findCellHorizontalBounds(
                    bmpPixels, bmpW, bmpH,
                    line.xFraction, line.yFraction, line.widthFraction, line.heightFraction,
                    vectorRules
                )
                val sampledBg = if (bmpPixels != null) {
                    PdfProLogic.sampleMedianBackgroundArgb(
                        argbPixels = bmpPixels,
                        width = bmpW,
                        height = bmpH,
                        xNorm = line.xFraction,
                        yNorm = line.yFraction,
                        wNorm = line.widthFraction,
                        hNorm = line.heightFraction
                    )
                } else 0xFFFFFFFFL
                val sampledInk = if (bmpPixels != null) {
                    PdfProLogic.sampleTextInkArgb(
                        argbPixels = bmpPixels,
                        width = bmpW,
                        height = bmpH,
                        xNorm = line.xFraction,
                        yNorm = line.yFraction,
                        wNorm = line.widthFraction,
                        hNorm = line.heightFraction,
                        bgArgb = sampledBg
                    )
                } else 0xFF14181FL
                line.copy(
                    sampledBgArgb = sampledBg,
                    sampledInkArgb = sampledInk,
                    cellLeftFraction = line.cellLeftFraction ?: boundL,
                    cellRightFraction = line.cellRightFraction ?: boundR
                )
            }
        }.getOrDefault(lines)
    }

    suspend fun extractLinesAllPages(file: File): Map<Int, List<PdfDetectedLine>> = withContext(Dispatchers.IO) {
        if (!file.exists() || file.length() == 0L) return@withContext emptyMap()
        runCatching {
            PDDocument.load(file).use { doc ->
                val result = mutableMapOf<Int, List<PdfDetectedLine>>()
                for (idx in 0 until doc.numberOfPages) {
                    val pdPage = doc.getPage(idx)
                    val box = pdPage.cropBox ?: pdPage.mediaBox
                    val rot = ((pdPage.rotation % 360) + 360) % 360
                    val dispW = if (rot % 180 != 0) box.height else box.width
                    val dispH = if (rot % 180 != 0) box.width else box.height
                    val vRules = PdfStreamSuppressor.extractVerticalRules(pdPage)
                    val stripper = SpanCollectorStripper().apply {
                        sortByPosition = true
                        startPage = idx + 1
                        endPage = idx + 1
                    }
                    stripper.getText(doc)
                    result[idx] = PdfProLogic.groupGlyphsIntoLines(stripper.spans, dispW, dispH, vectorRulesNorm = vRules)
                }
                result
            }
        }.getOrDefault(emptyMap())
    }

    fun exportSejdaPdfWithPdfBox(
        context: Context,
        sourcePdf: File,
        formatState: DocumentFormatState
    ): ByteArray {
        val srcDoc = PDDocument.load(sourcePdf)
        val outDoc = PDDocument()
        try {
            val logicalPages: List<PdfLogicalPage> = formatState.logicalPages.ifEmpty {
                (0 until srcDoc.numberOfPages).map { PdfLogicalPage(pageUid = "pg_$it", origPageIndex = it, rotationDeg = 0) }
            }

            val acroForm = PDAcroForm(outDoc)
            val formResources = PDResources()
            formResources.put(COSName.getPDFName("Helv"), PDType1Font.HELVETICA)
            acroForm.defaultResources = formResources
            acroForm.defaultAppearance = "/Helv 11 Tf 0.08 0.09 0.12 rg"
            var hasFormFields = false
            val usedFieldNames = mutableSetOf<String>()
            val radioGroups = mutableMapOf<String, PDRadioButton>()

            logicalPages.forEachIndexed { logicalIdx, lp ->
                val origIdx = lp.origPageIndex
                val outPage: PDPage
                val baseBox: PDRectangle
                val totalRot: Int
                if (origIdx != null && origIdx in 0 until srcDoc.numberOfPages) {
                    val srcPage = srcDoc.getPage(origIdx)
                    outPage = outDoc.importPage(srcPage)
                    baseBox = outPage.cropBox ?: outPage.mediaBox
                    totalRot = (((outPage.rotation + lp.rotationDeg) % 360) + 360) % 360
                    outPage.rotation = totalRot
                } else {
                    outPage = PDPage(PDRectangle.A4)
                    outDoc.addPage(outPage)
                    baseBox = PDRectangle.A4
                    totalRot = ((lp.rotationDeg % 360) + 360) % 360
                    outPage.rotation = totalRot
                }

                val dispW = if (totalRot % 180 != 0) baseBox.height else baseBox.width
                val dispH = if (totalRot % 180 != 0) baseBox.width else baseBox.height
                val visualMatrix = buildVisualToUnrotatedMatrix(baseBox, totalRot)

                fun matchesPage(pUid: String, pIdx: Int): Boolean =
                    if (pUid.isNotEmpty()) pUid == lp.pageUid else pIdx == logicalIdx

                val pageRects = formatState.whiteoutRects.filter { matchesPage(it.pageUid, it.pageIndex) }
                val pageAnns = formatState.pdfAnnotations.filter { matchesPage(it.pageUid, it.pageIndex) }
                val pageImgs = formatState.imageOverlays.filter { matchesPage(it.pageUid, it.pageIndex) }
                val pageShapes = formatState.shapes.filter { matchesPage(it.pageUid, it.pageIndex) }
                val pageForms = formatState.formFields.filter { matchesPage(it.pageUid, it.pageIndex) }

                // 0. True Sejda-grade text suppression: hide ONLY the edited line's original text glyphs
                // via `3 Tr` so diagonal watermarks, vertical table borders, and shaded rows stay 100% intact.
                val replaceTargets = pageAnns.filter { it.isReplace && PdfProLogic.isReplaceAnnotationModified(it) }
                val suppressedIds = if (origIdx != null && replaceTargets.isNotEmpty()) {
                    PdfStreamSuppressor.suppressPageText(outDoc, outPage, replaceTargets, totalRot)
                } else emptySet()

                if (pageRects.isNotEmpty() || pageAnns.isNotEmpty() || pageImgs.isNotEmpty() || pageShapes.isNotEmpty()) {
                    val cs = PDPageContentStream(outDoc, outPage, PDPageContentStream.AppendMode.APPEND, true, true)
                    try {
                        cs.saveGraphicsState()
                        cs.transform(visualMatrix)

                        // 1. Whiteout & Highlight rectangles
                        pageRects.forEach { rect ->
                            val x = rect.xFraction * dispW
                            val w = rect.widthFraction * dispW
                            val h = rect.heightFraction * dispH
                            val y = dispH - (rect.yFraction * dispH) - h
                            val (r, g, b) = argbToRgbFloats(rect.colorArgb)
                            cs.saveGraphicsState()
                            if (rect.isHighlighter) {
                                val gs = PDExtendedGraphicsState().apply { nonStrokingAlphaConstant = 0.38f }
                                cs.setGraphicsStateParameters(gs)
                            }
                            cs.setNonStrokingColor(r, g, b)
                            cs.addRect(x, y, w, h)
                            cs.fill()
                            cs.restoreGraphicsState()
                        }

                        // 2. Vector Pencil & Shapes
                        pageShapes.forEach { shape ->
                            val (r, g, b) = argbToRgbFloats(shape.colorArgb)
                            cs.saveGraphicsState()
                            cs.setStrokingColor(r, g, b)
                            cs.setLineWidth(shape.strokeWidth.coerceIn(0.8f, 14f))
                            cs.setLineCapStyle(1)
                            cs.setLineJoinStyle(1)
                            when (shape.kind) {
                                PdfShapeKind.PENCIL -> {
                                    if (shape.points.size >= 2) {
                                        val first = shape.points.first()
                                        cs.moveTo(first.x * dispW, dispH - first.y * dispH)
                                        for (i in 1 until shape.points.size) {
                                            val pt = shape.points[i]
                                            cs.lineTo(pt.x * dispW, dispH - pt.y * dispH)
                                        }
                                        cs.stroke()
                                    }
                                }
                                PdfShapeKind.RECT -> {
                                    val x = min(shape.x1, shape.x2) * dispW
                                    val yTop = min(shape.y1, shape.y2) * dispH
                                    val w = abs(shape.x2 - shape.x1) * dispW
                                    val h = abs(shape.y2 - shape.y1) * dispH
                                    cs.addRect(x, dispH - yTop - h, w, h)
                                    cs.stroke()
                                }
                                PdfShapeKind.ELLIPSE -> {
                                    val x = min(shape.x1, shape.x2) * dispW
                                    val yTop = min(shape.y1, shape.y2) * dispH
                                    val w = abs(shape.x2 - shape.x1) * dispW
                                    val h = abs(shape.y2 - shape.y1) * dispH
                                    strokeEllipse(cs, x + w / 2f, dispH - yTop - h / 2f, w / 2f, h / 2f)
                                }
                                PdfShapeKind.LINE -> {
                                    cs.moveTo(shape.x1 * dispW, dispH - shape.y1 * dispH)
                                    cs.lineTo(shape.x2 * dispW, dispH - shape.y2 * dispH)
                                    cs.stroke()
                                }
                            }
                            cs.restoreGraphicsState()
                        }

                        // 3. Embedded Images (with optional rotation)
                        pageImgs.forEach { img ->
                            val imgFile = File(img.filePath)
                            if (!imgFile.exists()) return@forEach
                            val decoded = BitmapFactory.decodeFile(imgFile.absolutePath) ?: return@forEach
                            val bmpToEmbed = if (img.rotationDeg % 360 != 0) {
                                val m = AndroidMatrix().apply { postRotate(img.rotationDeg.toFloat()) }
                                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, m, true)
                                    .also { if (it !== decoded) decoded.recycle() }
                            } else decoded
                            try {
                                val pdImg = LosslessFactory.createFromImage(outDoc, bmpToEmbed)
                                val x = img.xFraction * dispW
                                val w = img.widthFraction * dispW
                                val h = img.heightFraction * dispH
                                val y = dispH - (img.yFraction * dispH) - h
                                cs.drawImage(pdImg, x, y, w, h)
                            } finally {
                                if (!bmpToEmbed.isRecycled) bmpToEmbed.recycle()
                            }
                        }

                        // 4. Text Annotations (inline replacements with bg-matched cover + added text boxes)
                        pageAnns.forEach { ann ->
                            if (ann.isReplace && !PdfProLogic.isReplaceAnnotationModified(ann)) {
                                return@forEach
                            }
                            val x = ann.xFraction * dispW
                            val boxW = (ann.widthFraction * dispW).coerceAtLeast(32f)
                            val font = resolvePdfFont(ann.fontKey, ann.isBold, ann.isItalic)
                            val fs = ann.fontSizePt.coerceIn(6f, 72f)
                            val lineHeight = fs * 1.24f
                            val wrapped = wrapTextLines(ann.text, font, fs, (boxW - 2f).coerceAtLeast(24f))
                            val textBlockH = max(
                                lineHeight,
                                wrapped.size * lineHeight + 1f
                            )
                            val coverH = if (ann.isReplace) {
                                if (wrapped.size > 1) max(ann.heightFraction * dispH, textBlockH)
                                else max(ann.heightFraction * dispH, fs * 1.15f)
                            } else {
                                if (ann.heightFraction > 0f) max(ann.heightFraction * dispH, textBlockH) else textBlockH
                            }
                            val topVisual = ann.yFraction * dispH
                            val bgAlpha = (ann.backgroundColorArgb ushr 24) and 0xFFL
                            val safeBgArgb = if (ann.isReplace && ann.id in suppressedIds) 0x00000000L
                                else if (bgAlpha > 0L) ann.backgroundColorArgb
                                else if (ann.isReplace) 0xFFFFFFFFL else 0x00000000L

                            if (((safeBgArgb ushr 24) and 0xFFL) > 0L) {
                                val (br, bg, bb) = argbToRgbFloats(safeBgArgb)
                                cs.setNonStrokingColor(br, bg, bb)
                                if (ann.isReplace) {
                                    val (clX, clW) = PdfProLogic.clampCoverBounds(
                                        xPx = x - 0.5f,
                                        desiredWidthPx = boxW + 1f,
                                        cellLeftNorm = ann.cellLeftFraction,
                                        cellRightNorm = ann.cellRightFraction,
                                        pageWidthPx = dispW
                                    )
                                    cs.addRect(clX, dispH - topVisual - coverH - 0.4f, clW, coverH + 0.8f)
                                } else {
                                    cs.addRect(x - 1f, dispH - topVisual - coverH - 1f, boxW + 2f, coverH + 2f)
                                }
                                cs.fill()
                            }

                            val (tr, tg, tb) = argbToRgbFloats(ann.textColorArgb)
                            cs.setNonStrokingColor(tr, tg, tb)
                            val boxBottom = dispH - topVisual - coverH
                            wrapped.forEachIndexed { lineIdx, rawLine ->
                                val safe = sanitizeForWinAnsi(rawLine)
                                if (safe.isEmpty()) return@forEachIndexed
                                val textW = runCatching { font.getStringWidth(safe) / 1000f * fs }.getOrDefault(0f)
                                val lineX = when (ann.alignment) {
                                    EditorAlign.CENTER -> x + ((boxW - textW) / 2f).coerceAtLeast(0f)
                                    EditorAlign.RIGHT -> x + (boxW - textW).coerceAtLeast(0f)
                                    else -> x + 0.5f
                                }
                                val baselineY = if (ann.isReplace && wrapped.size == 1) {
                                    boxBottom + max(fs * 0.20f, (coverH - fs * 0.72f) * 0.45f)
                                } else {
                                    dispH - topVisual - fs * 0.90f - lineIdx * lineHeight
                                }
                                cs.beginText()
                                cs.setFont(font, fs)
                                cs.newLineAtOffset(lineX, baselineY)
                                cs.showText(safe)
                                cs.endText()

                                if (ann.isUnderline && textW > 0f) {
                                    cs.setStrokingColor(tr, tg, tb)
                                    cs.setLineWidth(max(0.5f, fs * 0.06f))
                                    cs.moveTo(lineX, baselineY - fs * 0.14f)
                                    cs.lineTo(lineX + textW, baselineY - fs * 0.14f)
                                    cs.stroke()
                                }
                            }
                        }

                        cs.restoreGraphicsState()
                    } finally {
                        cs.close()
                    }
                }

                // 5. True Interactive AcroForm Fields
                pageForms.forEach { fld ->
                    hasFormFields = true
                    val x = fld.xFraction * dispW
                    val w = fld.widthFraction * dispW
                    val h = fld.heightFraction * dispH
                    val y = dispH - (fld.yFraction * dispH) - h
                    val rect = mapVisualRectToUnrotated(x, y, w, h, baseBox, totalRot)

                    when (fld.type) {
                        PdfFormFieldType.TEXT -> {
                            val name = PdfProLogic.deduplicateFieldName(fld.fieldName, usedFieldNames)
                            val tf = PDTextField(acroForm).apply {
                                partialName = name
                                if (fld.value.isNotEmpty()) setValue(sanitizeForWinAnsi(fld.value))
                            }
                            val widget = tf.widgets.firstOrNull() ?: PDAnnotationWidget().also { tf.widgets.add(it) }
                            widget.rectangle = rect
                            widget.page = outPage
                            outPage.annotations.add(widget)
                            acroForm.fields.add(tf)
                        }
                        PdfFormFieldType.CHECKBOX -> {
                            val name = PdfProLogic.deduplicateFieldName(fld.fieldName, usedFieldNames)
                            val cb = PDCheckBox(acroForm).apply { partialName = name }
                            val widget = cb.widgets.firstOrNull() ?: PDAnnotationWidget().also { cb.widgets.add(it) }
                            widget.rectangle = rect
                            widget.page = outPage
                            outPage.annotations.add(widget)
                            acroForm.fields.add(cb)
                            if (fld.checked) runCatching { cb.check() }
                        }
                        PdfFormFieldType.RADIO -> {
                            val grpKey = fld.groupName.ifBlank { "radio_group" }
                            val radioGroup = radioGroups.getOrPut(grpKey) {
                                val gName = PdfProLogic.deduplicateFieldName(grpKey, usedFieldNames)
                                PDRadioButton(acroForm).apply {
                                    partialName = gName
                                    acroForm.fields.add(this)
                                }
                            }
                            val widget = PDAnnotationWidget().apply {
                                rectangle = rect
                                page = outPage
                            }
                            radioGroup.widgets.add(widget)
                            outPage.annotations.add(widget)
                        }
                    }
                }
            }

            if (hasFormFields) {
                acroForm.needAppearances = true
                outDoc.documentCatalog.acroForm = acroForm
            }

            val baos = ByteArrayOutputStream()
            outDoc.save(baos)
            return baos.toByteArray()
        } finally {
            runCatching { outDoc.close() }
            runCatching { srcDoc.close() }
        }
    }

    private fun buildVisualToUnrotatedMatrix(box: PDRectangle, totalRot: Int): Matrix {
        val x0 = box.lowerLeftX
        val y0 = box.lowerLeftY
        val origW = box.width
        val origH = box.height
        return when (((totalRot % 360) + 360) % 360) {
            90 -> Matrix(0f, 1f, -1f, 0f, x0 + origW, y0)
            180 -> Matrix(-1f, 0f, 0f, -1f, x0 + origW, y0 + origH)
            270 -> Matrix(0f, -1f, 1f, 0f, x0, y0 + origH)
            else -> Matrix(1f, 0f, 0f, 1f, x0, y0)
        }
    }

    private fun mapVisualRectToUnrotated(
        vx: Float,
        vy: Float,
        vw: Float,
        vh: Float,
        box: PDRectangle,
        totalRot: Int
    ): PDRectangle {
        val m = buildVisualToUnrotatedMatrix(box, totalRot)
        val p1 = m.transformPoint(vx, vy)
        val p2 = m.transformPoint(vx + vw, vy + vh)
        val minX = min(p1.x, p2.x)
        val minY = min(p1.y, p2.y)
        val maxX = max(p1.x, p2.x)
        val maxY = max(p1.y, p2.y)
        return PDRectangle(minX, minY, max(4f, maxX - minX), max(4f, maxY - minY))
    }

    private fun strokeEllipse(cs: PDPageContentStream, cx: Float, cy: Float, rx: Float, ry: Float) {
        val k = 0.55228475f
        val ox = rx * k
        val oy = ry * k
        cs.moveTo(cx - rx, cy)
        cs.curveTo(cx - rx, cy + oy, cx - ox, cy + ry, cx, cy + ry)
        cs.curveTo(cx + ox, cy + ry, cx + rx, cy + oy, cx + rx, cy)
        cs.curveTo(cx + rx, cy - oy, cx + ox, cy - ry, cx, cy - ry)
        cs.curveTo(cx - ox, cy - ry, cx - rx, cy - oy, cx - rx, cy)
        cs.stroke()
    }

    private fun resolvePdfFont(fontKey: String, bold: Boolean, italic: Boolean): PDFont {
        val editorFont = EditorFont.fromKey(fontKey)
        return when (editorFont) {
            EditorFont.MERRIWEATHER, EditorFont.PLAYFAIR -> when {
                bold && italic -> PDType1Font.TIMES_BOLD_ITALIC
                bold -> PDType1Font.TIMES_BOLD
                italic -> PDType1Font.TIMES_ITALIC
                else -> PDType1Font.TIMES_ROMAN
            }
            EditorFont.JETBRAINS_MONO -> when {
                bold && italic -> PDType1Font.COURIER_BOLD_OBLIQUE
                bold -> PDType1Font.COURIER_BOLD
                italic -> PDType1Font.COURIER_OBLIQUE
                else -> PDType1Font.COURIER
            }
            else -> when {
                bold && italic -> PDType1Font.HELVETICA_BOLD_OBLIQUE
                bold -> PDType1Font.HELVETICA_BOLD
                italic -> PDType1Font.HELVETICA_OBLIQUE
                else -> PDType1Font.HELVETICA
            }
        }
    }

    private fun wrapTextLines(rawText: String, font: PDFont, fontSize: Float, maxWidth: Float): List<String> {
        val result = mutableListOf<String>()
        rawText.split('\n').forEach { para ->
            val words = para.split(' ')
            var cur = ""
            words.forEach { w ->
                val candidate = if (cur.isEmpty()) w else "$cur $w"
                val safe = sanitizeForWinAnsi(candidate)
                val width = runCatching { font.getStringWidth(safe) / 1000f * fontSize }.getOrDefault(0f)
                if (width > maxWidth && cur.isNotEmpty()) {
                    result.add(cur)
                    cur = w
                } else {
                    cur = candidate
                }
            }
            result.add(cur)
        }
        return result
    }

    private fun sanitizeForWinAnsi(input: String): String = buildString(input.length) {
        for (ch in input) {
            when {
                ch.code in 0x20..0x7E -> append(ch)
                ch == '\u2018' || ch == '\u2019' -> append('\'')
                ch == '\u201C' || ch == '\u201D' -> append('"')
                ch == '\u2013' || ch == '\u2014' -> append('-')
                ch == '\u2022' -> append('*')
                ch == '\u2026' -> append("...")
                ch == '\u00A0' -> append(' ')
                ch.code in 0xA1..0xFF -> append(ch)
                else -> append('?')
            }
        }
    }

    private fun argbToRgbFloats(argb: Long): Triple<Float, Float, Float> {
        val r = ((argb ushr 16) and 0xFFL) / 255f
        val g = ((argb ushr 8) and 0xFFL) / 255f
        val b = (argb and 0xFFL) / 255f
        return Triple(r, g, b)
    }
}
