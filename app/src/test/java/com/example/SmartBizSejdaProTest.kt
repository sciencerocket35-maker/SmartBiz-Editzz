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
}
