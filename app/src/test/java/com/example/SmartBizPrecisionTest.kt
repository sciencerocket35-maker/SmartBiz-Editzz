package com.example

import com.example.data.model.PdfToolId
import com.example.data.model.PdfToolsCatalog
import com.example.util.FileMetricsHelper
import com.example.util.OfflinePdfEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartBizPrecisionTest {

    @Test
    fun catalogHasAll29UniqueToolsWithCompleteGuides() {
        val all = PdfToolsCatalog.all
        assertEquals("Expected all 29 PDF tools", 29, all.size)
        assertEquals("Tool IDs must be unique", 29, all.map { it.id }.toSet().size)
        assertEquals("Catalog must cover every PdfToolId enum value", PdfToolId.entries.toSet(), all.map { it.id }.toSet())
        assertTrue("Shortcuts must be populated", PdfToolsCatalog.shortcuts.isNotEmpty())

        all.forEach { spec ->
            assertTrue("Blank title for ${spec.id}", spec.title.isNotBlank())
            assertTrue("Blank shortTitle for ${spec.id}", spec.shortTitle.isNotBlank())
            assertTrue("Blank description for ${spec.id}", spec.description.isNotBlank())
            assertEquals("Expected 3 guide steps for ${spec.id}", 3, spec.guideSteps.size)
            spec.guideSteps.forEach { step ->
                assertTrue("Blank guide step for ${spec.id}", step.isNotBlank())
            }
        }
    }

    @Test
    fun formatBytesHandlesEdgeCasesAccurately() {
        assertEquals("0 B", FileMetricsHelper.formatBytes(0L))
        assertEquals("0 B", FileMetricsHelper.formatBytes(-50L))
        assertEquals("512 B", FileMetricsHelper.formatBytes(512L))
        assertEquals("1.0 KB", FileMetricsHelper.formatBytes(1024L))
        assertEquals("1.5 MB", FileMetricsHelper.formatBytes((1.5 * 1024 * 1024).toLong()))
        assertEquals("2.0 GB", FileMetricsHelper.formatBytes(2L * 1024 * 1024 * 1024))
    }

    @Test
    fun compareSizesReportsReductionGrowthSameAndZeroInput() {
        val smaller = FileMetricsHelper.compareSizes(1_000_000L, 400_000L)
        assertTrue(smaller.isSmaller)
        assertFalse(smaller.isSame)
        assertEquals(-60, smaller.percentChange)
        assertTrue(smaller.badgeLabel.contains("60% smaller"))
        assertEquals(0.4f, smaller.barRatio, 0.001f)

        val same = FileMetricsHelper.compareSizes(10_000L, 10_000L)
        assertTrue(same.isSame)
        assertFalse(same.isSmaller)
        assertEquals("Same size", same.badgeLabel)
        assertEquals(1f, same.barRatio, 0.001f)

        val larger = FileMetricsHelper.compareSizes(10_000L, 15_000L)
        assertFalse(larger.isSmaller)
        assertFalse(larger.isSame)
        assertEquals(50, larger.percentChange)
        assertTrue(larger.badgeLabel.contains("+50% larger"))
        assertEquals(1f, larger.barRatio, 0.001f)

        val zeroIn = FileMetricsHelper.compareSizes(0L, 2048L)
        assertEquals("Output 2.0 KB", zeroIn.badgeLabel)
        assertEquals(1f, zeroIn.barRatio, 0.001f)

        val tinyRatio = FileMetricsHelper.compareSizes(100_000L, 1_000L)
        assertEquals(0.05f, tinyRatio.barRatio, 0.001f)
    }

    @Test
    fun sizeEstimatesOrderProperlyAndNeverInvertBounds() {
        val input = 2_000_000L
        val light = FileMetricsHelper.estimateCompressedSize(input, 0)
        val balanced = FileMetricsHelper.estimateCompressedSize(input, 1)
        val max = FileMetricsHelper.estimateCompressedSize(input, 2)

        assertTrue(light.minBytes <= light.maxBytes)
        assertTrue(balanced.minBytes <= balanced.maxBytes)
        assertTrue(max.minBytes <= max.maxBytes)
        assertTrue("Max compression must estimate smaller than balanced", max.maxBytes < balanced.maxBytes)
        assertTrue("Balanced compression must estimate smaller than light", balanced.maxBytes < light.maxBytes)

        val jpgLow = FileMetricsHelper.estimateJpgOutputSize(input, 40)
        val jpgHigh = FileMetricsHelper.estimateJpgOutputSize(input, 95)
        assertTrue(jpgLow.minBytes <= jpgLow.maxBytes)
        assertTrue(jpgHigh.minBytes <= jpgHigh.maxBytes)
        assertTrue(jpgLow.maxBytes < jpgHigh.maxBytes)
    }

    @Test
    fun sanitizeAndEnsureExtensionStripUnsafeCharacters() {
        assertEquals("Invoice_2026", FileMetricsHelper.sanitizeFileName("Invoice/2026.pdf"))
        assertEquals("My Report (Final)", FileMetricsHelper.sanitizeFileName("My Report (Final).PDF"))
        assertEquals("SmartBiz_Output", FileMetricsHelper.sanitizeFileName("   ...   "))
        assertEquals("CustomFallback", FileMetricsHelper.sanitizeFileName(".pdf", "CustomFallback"))
        assertEquals("Quarterly.pdf", FileMetricsHelper.ensureExtension("Quarterly.PDF", "pdf"))
        assertEquals("Notes.txt", FileMetricsHelper.ensureExtension("Notes.pdf", ".TXT"))
        assertEquals(
            FileMetricsHelper.sanitizeFileName("A:B*C?.pdf"),
            OfflinePdfEngine.sanitizeName("A:B*C?.pdf")
        )
    }

    @Test
    fun safeSingleLinePdfTextRemovesNewlinesAndNonAscii() {
        val cleaned = FileMetricsHelper.safeSingleLinePdfText("Hello\nWorld 😀  ©2026!\r\nDone")
        assertEquals("Hello World 2026! Done", cleaned)
    }

    @Test
    fun parsePageRangesHandlesAllValidAndEdgeInputs() {
        assertEquals(emptyList<Int>(), OfflinePdfEngine.parsePageRanges("1-3", 0))
        assertEquals(listOf(0, 1, 2, 3, 4), OfflinePdfEngine.parsePageRanges("", 5))
        assertEquals(listOf(0, 2, 3, 4), OfflinePdfEngine.parsePageRanges("1, 3-5", 6))
        assertEquals(listOf(4, 3, 2), OfflinePdfEngine.parsePageRanges("5-3", 6))
        assertEquals(listOf(0, 1, 2, 3, 4), OfflinePdfEngine.parsePageRanges("0-99", 5))
        assertEquals(listOf(0, 1, 2, 3), OfflinePdfEngine.parsePageRanges("abc, 99", 4))
    }

    @Test
    fun compressionPresetParamsOrdersQualityAndWidthProperly() {
        val (lightQ, lightW) = OfflinePdfEngine.compressionPresetParams(0)
        val (balQ, balW) = OfflinePdfEngine.compressionPresetParams(1)
        val (maxQ, maxW) = OfflinePdfEngine.compressionPresetParams(2)
        assertTrue("Expected max quality < balanced < light", maxQ < balQ && balQ < lightQ)
        assertTrue("Expected max width < balanced < light", maxW < balW && balW < lightW)
        assertEquals(balQ to balW, OfflinePdfEngine.compressionPresetParams(99))
    }
}
