package com.example

import com.example.data.model.DocumentFormatState
import com.example.data.model.PdfDetectedLine
import com.example.data.model.PdfFormFieldOverlay
import com.example.data.model.PdfFormFieldType
import com.example.data.model.PdfImageOverlay
import com.example.data.model.PdfLogicalPage
import com.example.data.model.PdfNormPoint
import com.example.data.model.PdfProLogic
import com.example.data.model.PdfRawGlyphSpan
import com.example.data.model.PdfShapeKind
import com.example.data.model.PdfShapeOverlay
import com.example.data.model.PdfTextAnnotation
import com.example.data.model.WhiteoutRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class SmartBizSejdaProTest {

    @Test
    fun groupGlyphsIntoLines_mergesSameLineAndSplitsColumns() {
        val spans = listOf(
            PdfRawGlyphSpan("Customer", leftPx = 40f, topPx = 100f, widthPx = 45f, heightPx = 12f, baselinePx = 112f, fontSizePt = 12f, isBold = true),
            PdfRawGlyphSpan("Details", leftPx = 90f, topPx = 100f, widthPx = 38f, heightPx = 12f, baselinePx = 112f, fontSizePt = 12f, isBold = true),
            // Large horizontal gap -> separate column
            PdfRawGlyphSpan("Date:18.12.2026", leftPx = 320f, topPx = 100f, widthPx = 80f, heightPx = 12f, baselinePx = 112f, fontSizePt = 12f, isBold = false)
        )
        val lines = PdfProLogic.groupGlyphsIntoLines(spans, pageWidth = 595f, pageHeight = 842f)
        assertEquals(2, lines.size)
        assertEquals("Customer Details", lines[0].text)
        assertTrue(lines[0].isBold)
        assertEquals("Date:18.12.2026", lines[1].text)
        assertFalse(lines[1].isBold)
    }

    @Test
    fun groupGlyphsIntoLines_splitsDifferentFontSizes() {
        val spans = listOf(
            PdfRawGlyphSpan("TITLE", leftPx = 40f, topPx = 50f, widthPx = 60f, heightPx = 22f, baselinePx = 72f, fontSizePt = 22f, isBold = true),
            PdfRawGlyphSpan("note", leftPx = 108f, topPx = 62f, widthPx = 24f, heightPx = 10f, baselinePx = 72f, fontSizePt = 10f, isBold = false)
        )
        val lines = PdfProLogic.groupGlyphsIntoLines(spans, pageWidth = 595f, pageHeight = 842f)
        assertEquals(2, lines.size)
        assertEquals("TITLE", lines[0].text)
        assertEquals("note", lines[1].text)
    }

    @Test
    fun sampleMedianBackgroundArgb_matchesGrayHeaderAndIgnoresDarkInk() {
        val w = 100
        val h = 40
        val gray = 0xFFD8D8D8.toInt()
        val ink = 0xFF111111.toInt()
        val pixels = IntArray(w * h) { gray }
        // Paint dark text strokes inside the center region
        for (x in 20..80 step 4) {
            pixels[20 * w + x] = ink
        }
        val sampled = PdfProLogic.sampleMedianBackgroundArgb(
            argbPixels = pixels,
            width = w,
            height = h,
            xNorm = 0.2f,
            yNorm = 0.35f,
            wNorm = 0.6f,
            hNorm = 0.3f
        )
        assertEquals(0xFFD8D8D8L, sampled)
    }

    @Test
    fun findAndReplaceAcrossPages_respectsCaseSensitivity() {
        val p1 = "pg_0" to listOf(
            PdfDetectedLine("Invoice ACME Corp", 0.1f, 0.1f, 0.4f, 0.03f, 12f),
            PdfDetectedLine("acme billing address", 0.1f, 0.2f, 0.4f, 0.03f, 11f)
        )
        val p2 = "pg_1" to listOf(
            PdfDetectedLine("Thank you, ACME", 0.1f, 0.1f, 0.3f, 0.03f, 12f)
        )
        val insensitive = PdfProLogic.findMatchesAcrossPages(listOf(p1, p2), "acme", caseSensitive = false)
        assertEquals(3, insensitive.size)
        assertEquals(0, insensitive[0].logicalPageIndex)
        assertEquals(1, insensitive[2].logicalPageIndex)

        val sensitive = PdfProLogic.findMatchesAcrossPages(listOf(p1, p2), "ACME", caseSensitive = true)
        assertEquals(2, sensitive.size)

        val replaced = PdfProLogic.replaceLineText("Invoice ACME Corp", "acme", "SmartBiz", caseSensitive = false)
        assertEquals("Invoice SmartBiz Corp", replaced)
    }

    @Test
    fun logicalPageOperations_insertRotateMoveDeleteGuardLastPage() {
        var pages = PdfProLogic.createInitialPages(2)
        assertEquals(2, pages.size)
        val firstUid = pages[0].pageUid

        pages = PdfProLogic.insertBlankPage(pages, afterIndex = 0)
        assertEquals(3, pages.size)
        assertNull(pages[1].origPageIndex)

        pages = PdfProLogic.rotatePage(pages, index = 0, deltaDeg = 90)
        assertEquals(90, pages[0].rotationDeg)
        pages = PdfProLogic.rotatePage(pages, index = 0, deltaDeg = 270)
        assertEquals(0, pages[0].rotationDeg)

        pages = PdfProLogic.movePage(pages, fromIndex = 0, toIndex = 2)
        assertEquals(firstUid, pages[2].pageUid)

        pages = PdfProLogic.deletePage(pages, 0)
        pages = PdfProLogic.deletePage(pages, 0)
        assertEquals(1, pages.size)
        // Guard against deleting the final remaining page
        pages = PdfProLogic.deletePage(pages, 0)
        assertEquals(1, pages.size)
    }

    @Test
    fun deduplicateFieldName_sanitizesAndAppendsSuffix() {
        val used = mutableSetOf<String>()
        assertEquals("Full_Name", PdfProLogic.deduplicateFieldName("Full Name", used))
        assertEquals("Full_Name_2", PdfProLogic.deduplicateFieldName("Full Name", used))
        assertEquals("Full_Name_3", PdfProLogic.deduplicateFieldName("Full-Name", used))
    }

    @Test
    fun documentFormatState_jsonRoundTripPreservesAllSejdaOverlays() {
        val original = DocumentFormatState(
            logicalPages = listOf(
                PdfLogicalPage(pageUid = "p1", origPageIndex = 0, rotationDeg = 90),
                PdfLogicalPage(pageUid = "b1", origPageIndex = null, rotationDeg = 0)
            ),
            pdfAnnotations = listOf(
                PdfTextAnnotation(
                    id = "a1", pageIndex = 0, pageUid = "p1", isReplace = true,
                    xFraction = 0.1f, yFraction = 0.2f, widthFraction = 0.4f, heightFraction = 0.03f,
                    text = "Updated Header", backgroundColorArgb = 0xFFD8D8D8L, isBold = true
                )
            ),
            whiteoutRects = listOf(
                WhiteoutRect(id = "w1", pageIndex = 0, pageUid = "p1", isHighlighter = true)
            ),
            imageOverlays = listOf(
                PdfImageOverlay(id = "i1", pageUid = "p1", pageIndex = 0, filePath = "/tmp/logo.png", rotationDeg = 180)
            ),
            formFields = listOf(
                PdfFormFieldOverlay(id = "f1", pageUid = "p1", pageIndex = 0, type = PdfFormFieldType.CHECKBOX, fieldName = "agree", checked = true)
            ),
            shapes = listOf(
                PdfShapeOverlay(
                    id = "s1", pageUid = "p1", pageIndex = 0, kind = PdfShapeKind.PENCIL,
                    colorArgb = 0xFF047857L, strokeWidth = 4f,
                    points = listOf(PdfNormPoint(0.1f, 0.1f), PdfNormPoint(0.5f, 0.3f))
                )
            )
        )

        val json = original.toJsonString()
        val restored = DocumentFormatState.fromJsonString(json)

        assertEquals(2, restored.logicalPages.size)
        assertEquals(90, restored.logicalPages[0].rotationDeg)
        assertNull(restored.logicalPages[1].origPageIndex)
        assertEquals(1, restored.pdfAnnotations.size)
        assertTrue(restored.pdfAnnotations[0].isReplace)
        assertEquals("p1", restored.pdfAnnotations[0].pageUid)
        assertEquals(0xFFD8D8D8L, restored.pdfAnnotations[0].backgroundColorArgb)
        assertEquals(180, restored.imageOverlays[0].rotationDeg)
        assertEquals(PdfFormFieldType.CHECKBOX, restored.formFields[0].type)
        assertTrue(restored.formFields[0].checked)
        assertEquals(2, restored.shapes[0].points.size)
    }

    @Test
    fun sampleMedianBackgroundArgb_transparentAndShortBufferReturnWhite() {
        val transparent = IntArray(40 * 20) { 0x00000000 }
        val res = PdfProLogic.sampleMedianBackgroundArgb(transparent, 40, 20, 0.2f, 0.2f, 0.6f, 0.5f)
        assertEquals(0xFFFFFFFFL, res)

        val tooShort = IntArray(5) { 0xFF000000.toInt() }
        val resShort = PdfProLogic.sampleMedianBackgroundArgb(tooShort, 40, 20, 0.2f, 0.2f, 0.6f, 0.5f)
        assertEquals(0xFFFFFFFFL, resShort)
    }

    @Test
    fun sampleMedianBackgroundArgb_grayRowWithDarkBordersReturnsGray() {
        val w = 120
        val h = 40
        val gray = 0xFFD8D8D8.toInt()
        val border = 0xFF000000.toInt()
        val pixels = IntArray(w * h) { gray }
        // Heavy dark border strokes near left/right/top edges
        for (x in 0 until w) {
            pixels[0 * w + x] = border
            pixels[(h - 1) * w + x] = border
        }
        val sampled = PdfProLogic.sampleMedianBackgroundArgb(pixels, w, h, 0.15f, 0.25f, 0.7f, 0.5f)
        assertEquals(0xFFD8D8D8L, sampled)
    }

    @Test
    fun sampleTextInkArgb_recoversPurpleHeadingOnWhite() {
        val w = 100
        val h = 30
        val white = 0xFFFFFFFF.toInt()
        val purple = 0xFF7B5B9A.toInt()
        val pixels = IntArray(w * h) { white }
        for (y in 8..22) {
            for (x in 15..85 step 3) {
                pixels[y * w + x] = purple
            }
        }
        val ink = PdfProLogic.sampleTextInkArgb(pixels, w, h, 0.05f, 0.1f, 0.9f, 0.8f, 0xFFFFFFFFL)
        assertEquals(0xFF7B5B9AL, ink)
    }

    @Test
    fun isReplaceAnnotationModified_discardsUntouchedAndDetectsChanges() {
        val untouched = PdfTextAnnotation(
            id = "u1",
            isReplace = true,
            text = "Hello World",
            fontKey = "inter",
            fontSizePt = 12f,
            textColorArgb = 0xFF7B5B9AL,
            backgroundColorArgb = 0xFFFFFFFFL,
            isBold = false,
            isItalic = false,
            isUnderline = false,
            origText = "Hello World",
            origFontKey = "inter",
            origFontSizePt = 12f,
            origTextColorArgb = 0xFF7B5B9AL,
            origIsBold = false,
            origIsItalic = false,
            origIsUnderline = false
        )
        assertFalse(PdfProLogic.isReplaceAnnotationModified(untouched))
        assertTrue(PdfProLogic.isReplaceAnnotationModified(untouched.copy(text = "Hello SmartBiz")))
        assertTrue(PdfProLogic.isReplaceAnnotationModified(untouched.copy(isBold = true)))
        assertTrue(PdfProLogic.isReplaceAnnotationModified(untouched.copy(fontSizePt = 14f)))
        assertTrue(PdfProLogic.isReplaceAnnotationModified(untouched.copy(textColorArgb = 0xFF000000L)))
        assertTrue(PdfProLogic.isReplaceAnnotationModified(untouched.copy(origText = null))) // legacy kept
    }

    @Test
    fun pdfTextAnnotation_jsonRoundTripPreservesOrigSnapshot() {
        val original = DocumentFormatState(
            pdfAnnotations = listOf(
                PdfTextAnnotation(
                    id = "snap1",
                    isReplace = true,
                    text = "ANALYSIS REPORT",
                    fontKey = "inter",
                    fontSizePt = 16f,
                    textColorArgb = 0xFF7B5B9AL,
                    backgroundColorArgb = 0xFFFFFFFFL,
                    isBold = true,
                    origText = "ANALYSIS REPORT",
                    origFontKey = "inter",
                    origFontSizePt = 16f,
                    origTextColorArgb = 0xFF7B5B9AL,
                    origIsBold = true,
                    origIsItalic = false,
                    origIsUnderline = false
                )
            )
        )
        val restored = DocumentFormatState.fromJsonString(original.toJsonString()).pdfAnnotations.first()
        assertEquals("ANALYSIS REPORT", restored.origText)
        assertEquals(0xFF7B5B9AL, restored.origTextColorArgb)
        assertEquals(true, restored.origIsBold)
        assertFalse(PdfProLogic.isReplaceAnnotationModified(restored))
    }

    @Test
    fun resolveFontKeyFromPdfName_neverConfusesSansSerifWithSerif() {
        assertEquals("inter", PdfProLogic.resolveFontKeyFromPdfName("Inter, sans-serif"))
        assertEquals("inter", PdfProLogic.resolveFontKeyFromPdfName("Helvetica, Arial, sans-serif"))
        assertEquals("inter", PdfProLogic.resolveFontKeyFromPdfName("BCDFEE+Calibri-Bold"))
        assertEquals("merriweather", PdfProLogic.resolveFontKeyFromPdfName("Times-Roman"))
        assertEquals("merriweather", PdfProLogic.resolveFontKeyFromPdfName("Georgia, serif"))
        assertEquals("mono", PdfProLogic.resolveFontKeyFromPdfName("Courier New, monospace"))
    }

    @Test
    fun groupGlyphsIntoLines_splitsNarrowGapAcrossVerticalTableDivider() {
        val w = 300
        val h = 100
        val white = 0xFFFFFFFF.toInt()
        val lineCol = 0xFF333333.toInt()
        val pixels = IntArray(w * h) { white }
        // Draw a crisp vertical table divider at x = 36 spanning rows y = 5..95
        for (y in 5..95) {
            pixels[y * w + 36] = lineCol
        }
        val spans = listOf(
            // Narrow gap of only 12px (well below 2.2 * 12 = 26.4px), separated by vertical line at x=36!
            PdfRawGlyphSpan("1", leftPx = 16f, topPx = 40f, widthPx = 12f, heightPx = 12f, baselinePx = 52f, fontSizePt = 11f),
            PdfRawGlyphSpan("ESSTEE-Hydraulic", leftPx = 40f, topPx = 40f, widthPx = 95f, heightPx = 12f, baselinePx = 52f, fontSizePt = 11f, isBold = true),
            PdfRawGlyphSpan("shock", leftPx = 140f, topPx = 40f, widthPx = 32f, heightPx = 12f, baselinePx = 52f, fontSizePt = 11f, isBold = true),
            PdfRawGlyphSpan("Absorbers", leftPx = 177f, topPx = 40f, widthPx = 55f, heightPx = 12f, baselinePx = 52f, fontSizePt = 11f, isBold = true)
        )
        val lines = PdfProLogic.groupGlyphsIntoLines(spans, w.toFloat(), h.toFloat(), pixels, w, h)
        assertEquals(2, lines.size)
        assertEquals("1", lines[0].text)
        assertEquals("ESSTEE-Hydraulic shock Absorbers", lines[1].text)
        assertTrue((lines[0].cellRightFraction ?: 1f) < 36f / w)
        assertTrue((lines[1].cellLeftFraction ?: 0f) > 36f / w)
    }

    @Test
    fun clampCoverBounds_stopsStrictlyBeforeVerticalDivider() {
        val (clX, clW) = PdfProLogic.clampCoverBounds(
            xPx = 10f,
            desiredWidthPx = 220f,
            cellLeftNorm = 0.01f,
            cellRightNorm = 0.12f,
            pageWidthPx = 500f
        )
        assertEquals(10f, clX, 0.01f)
        // Right edge must stop before 0.12 * 500 = 60px
        assertTrue(clX + clW < 60f)
    }

    @Test
    fun pdfTextAnnotation_jsonRoundTripPreservesCellBounds() {
        val original = DocumentFormatState(
            pdfAnnotations = listOf(
                PdfTextAnnotation(
                    id = "cell1",
                    isReplace = true,
                    text = "2",
                    cellLeftFraction = 0.04f,
                    cellRightFraction = 0.11f
                )
            )
        )
        val restored = DocumentFormatState.fromJsonString(original.toJsonString()).pdfAnnotations.first()
        assertEquals(0.04f, restored.cellLeftFraction ?: -1f, 0.0001f)
        assertEquals(0.11f, restored.cellRightFraction ?: -1f, 0.0001f)
    }

    @Test
    fun findVerticalDividerX_rejectsSolidDarkBannerEdge() {
        val w = 200
        val h = 80
        val pixels = IntArray(w * h) { 0xFFFFFFFF.toInt() }
        for (y in 10..70) {
            for (x in 40..60) {
                pixels[y * w + x] = 0xFF141414.toInt()
            }
        }
        assertEquals(-1, PdfProLogic.findVerticalDividerX(pixels, w, h, 38f, 62f, 30f, 45f))
    }

    @Test
    fun groupGlyphsIntoLines_detectsVerticalRuleDirectlyUnderHorizontalHeaderBorder() {
        val w = 320
        val h = 100
        val white = 0xFFFFFFFF.toInt()
        val border = 0xFF222222.toInt()
        val pixels = IntArray(w * h) { white }
        // Solid horizontal table header border at y = 24..26 (just above row 1 text at y = 30..44!)
        for (y in 24..26) {
            for (x in 10 until w - 10) {
                pixels[y * w + x] = border
            }
        }
        // Continuous vertical rule separating HSN/SAC and Tax columns at x = 160
        for (y in 5..90) {
            pixels[y * w + 160] = border
        }
        val spans = listOf(
            PdfRawGlyphSpan("996819", leftPx = 110f, topPx = 30f, widthPx = 42f, heightPx = 14f, baselinePx = 42f, fontSizePt = 11f),
            PdfRawGlyphSpan("18%", leftPx = 166f, topPx = 30f, widthPx = 28f, heightPx = 14f, baselinePx = 42f, fontSizePt = 11f)
        )
        val lines = PdfProLogic.groupGlyphsIntoLines(spans, w.toFloat(), h.toFloat(), pixels, w, h)
        assertEquals(2, lines.size)
        assertEquals("996819", lines[0].text)
        assertEquals("18%", lines[1].text)
        assertTrue((lines[0].cellRightFraction ?: 1f) < 160f / w)
        assertTrue((lines[1].cellLeftFraction ?: 0f) > 160f / w)
    }

    @Test
    fun groupGlyphsIntoLines_splitsUsingExactVectorRulesEvenWithTrailingAdvance() {
        val vRules = listOf(
            com.example.data.model.PdfVerticalRule(x = 0.50f, y1 = 0.10f, y2 = 0.80f)
        )
        val spans = listOf(
            // Simulated padded width reaching right up to/past the divider
            PdfRawGlyphSpan("HSN", leftPx = 220f, topPx = 100f, widthPx = 85f, heightPx = 12f, baselinePx = 110f, fontSizePt = 11f),
            PdfRawGlyphSpan("Tax", leftPx = 305f, topPx = 100f, widthPx = 40f, heightPx = 12f, baselinePx = 110f, fontSizePt = 11f)
        )
        val lines = PdfProLogic.groupGlyphsIntoLines(spans, pageWidth = 600f, pageHeight = 800f, vectorRulesNorm = vRules)
        assertEquals(2, lines.size)
        assertEquals("HSN", lines[0].text)
        assertEquals("Tax", lines[1].text)
        assertTrue((lines[0].cellRightFraction ?: 1f) < 0.50f)
        assertTrue((lines[1].cellLeftFraction ?: 0f) > 0.50f)
    }

    @Test
    fun sampleMedianBackgroundArgb_watermarkDiagonalReturnsPureWhiteNotGray() {
        val w = 120
        val h = 60
        val white = 0xFFFFFFFF.toInt()
        val watermarkGray = 0xFFE5E5E5.toInt()
        val pixels = IntArray(w * h) { white }
        // Paint a wide diagonal gray watermark band covering ~60% of the halo around the text box
        for (y in 0 until h) {
            for (x in 0 until w) {
                if ((x + y) % 100 < 62) {
                    pixels[y * w + x] = watermarkGray
                }
            }
        }
        val sampled = PdfProLogic.sampleMedianBackgroundArgb(pixels, w, h, 0.15f, 0.30f, 0.70f, 0.40f)
        assertEquals(0xFFFFFFFFL, sampled)
    }

    @Test
    fun groupGlyphsIntoLines_splitsMediumGapAroundOneFontHeight() {
        val spans = listOf(
            PdfRawGlyphSpan("Part description :", leftPx = 40f, topPx = 100f, widthPx = 110f, heightPx = 12f, baselinePx = 110f, fontSizePt = 11f),
            // Gap is 16px = 1.33x font height (previously merged under 2.2x!)
            PdfRawGlyphSpan("Incremental Encoder.", leftPx = 166f, topPx = 100f, widthPx = 120f, heightPx = 12f, baselinePx = 110f, fontSizePt = 11f)
        )
        val lines = PdfProLogic.groupGlyphsIntoLines(spans, pageWidth = 600f, pageHeight = 800f)
        assertEquals(2, lines.size)
        assertEquals("Part description :", lines[0].text)
        assertEquals("Incremental Encoder.", lines[1].text)
    }

    @Test
    fun groupGlyphsIntoLines_splitsEmbeddedMultiSpaceOrTabInSingleSpan() {
        val spans = listOf(
            PdfRawGlyphSpan("Part description :    Incremental Encoder.", leftPx = 40f, topPx = 100f, widthPx = 260f, heightPx = 12f, baselinePx = 110f, fontSizePt = 11f)
        )
        val lines = PdfProLogic.groupGlyphsIntoLines(spans, pageWidth = 600f, pageHeight = 800f)
        assertEquals(2, lines.size)
        assertEquals("Part description :", lines[0].text)
        assertEquals("Incremental Encoder.", lines[1].text)
        assertTrue(lines[1].xFraction > lines[0].xFraction + lines[0].widthFraction * 0.5f)
    }

    @Test
    fun groupGlyphsIntoLines_splitsOnBoldToRegularWeightChange() {
        val spans = listOf(
            PdfRawGlyphSpan("Serial No.:", leftPx = 40f, topPx = 120f, widthPx = 62f, heightPx = 12f, baselinePx = 130f, fontSizePt = 11f, isBold = true),
            PdfRawGlyphSpan("92528902745", leftPx = 108f, topPx = 120f, widthPx = 76f, heightPx = 12f, baselinePx = 130f, fontSizePt = 11f, isBold = false)
        )
        val lines = PdfProLogic.groupGlyphsIntoLines(spans, pageWidth = 600f, pageHeight = 800f)
        assertEquals(2, lines.size)
        assertEquals("Serial No.:", lines[0].text)
        assertTrue(lines[0].isBold)
        assertEquals("92528902745", lines[1].text)
        assertFalse(lines[1].isBold)
    }

    @Test
    fun groupGlyphsIntoLines_splitsAfterColonGapButKeepsCompactDateColon() {
        val spans = listOf(
            PdfRawGlyphSpan("Further Serial No.:", leftPx = 40f, topPx = 140f, widthPx = 110f, heightPx = 12f, baselinePx = 150f, fontSizePt = 11f),
            PdfRawGlyphSpan("No.", leftPx = 158f, topPx = 140f, widthPx = 22f, heightPx = 12f, baselinePx = 150f, fontSizePt = 11f),
            // Compact colon with zero gap stays together
            PdfRawGlyphSpan("Date:", leftPx = 40f, topPx = 180f, widthPx = 30f, heightPx = 12f, baselinePx = 190f, fontSizePt = 11f),
            PdfRawGlyphSpan("18.12.2026", leftPx = 71f, topPx = 180f, widthPx = 60f, heightPx = 12f, baselinePx = 190f, fontSizePt = 11f)
        )
        val lines = PdfProLogic.groupGlyphsIntoLines(spans, pageWidth = 600f, pageHeight = 800f)
        assertEquals(3, lines.size)
        assertEquals("Further Serial No.:", lines[0].text)
        assertEquals("No.", lines[1].text)
        assertEquals("Date:18.12.2026", lines[2].text)
    }

    @Test
    fun cleanWatermarkPixels_liftsFaintGrayAndPaleTintWhilePreservingDarkInkAndVividLogo() {
        val w = 4
        val h = 1
        val faintGray = 0xFFE5E5E5.toInt()
        val paleTint = 0xFFF2ECEC.toInt()
        val darkInk = 0xFF111827.toInt()
        val vividEmerald = 0xFF047857.toInt()
        val pixels = intArrayOf(faintGray, paleTint, darkInk, vividEmerald)

        val lifted = com.example.util.PdfWatermarkRemover.cleanWatermarkPixels(pixels, w, h, sensitivity = 55)

        assertEquals(2, lifted)
        assertEquals(0xFFFFFFFF.toInt(), pixels[0]) // faint gray watermark lifted to pure white
        assertEquals(0xFFFFFFFF.toInt(), pixels[1]) // pale tinted watermark lifted to pure white
        assertEquals(darkInk, pixels[2])            // crisp dark ink/border preserved
        assertEquals(vividEmerald, pixels[3])       // vivid colored logo/stamp preserved
    }

    @Test
    fun cleanWatermarkPixels_handlesEmptyOrShortBuffersSafely() {
        val empty = IntArray(0)
        assertEquals(0, com.example.util.PdfWatermarkRemover.cleanWatermarkPixels(empty, 0, 0, 55))
        val shortBuf = intArrayOf(0xFFE5E5E5.toInt())
        assertEquals(0, com.example.util.PdfWatermarkRemover.cleanWatermarkPixels(shortBuf, 4, 4, 55))
    }
}

