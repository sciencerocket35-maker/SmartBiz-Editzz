package com.example

import com.example.util.NormalizedCropRect
import com.example.util.SignatureScope
import com.example.util.ToolPrecisionLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class SmartBizToolPrecisionTest {

    @Test
    fun watermarkCenteredAndAutoScaledForLongPhrases() {
        val pageW = 595.28f
        val pageH = 841.89f
        val shortPlacement = ToolPrecisionLogic.computeCenteredWatermark(
            pageWidth = pageW,
            pageHeight = pageH,
            text = "CONFIDENTIAL",
            angleDeg = 35f,
            measureWidth = { txt, sz -> txt.length * sz * 0.6f },
            ascentForSize = { sz -> -sz * 0.8f },
            descentForSize = { sz -> sz * 0.2f }
        )
        assertEquals(pageW / 2f, shortPlacement.centerX, 0.01f)
        assertEquals(pageH / 2f, shortPlacement.centerY, 0.01f)
        assertEquals(35f, shortPlacement.angleDeg, 0.001f)
        // Baseline offset compensates ascent+descent so glyph center sits at y=0
        val expectedOffset = -((shortPlacement.textSize * 0.2f) + (-shortPlacement.textSize * 0.8f)) / 2f
        assertEquals(expectedOffset, shortPlacement.baselineOffsetY, 0.01f)

        val longText = "INTERNAL PROPERTY OF SMARTBIZ EDITZ DO NOT DISTRIBUTE"
        val longPlacement = ToolPrecisionLogic.computeCenteredWatermark(
            pageWidth = pageW,
            pageHeight = pageH,
            text = longText,
            angleDeg = 35f,
            measureWidth = { txt, sz -> txt.length * sz * 0.6f },
            ascentForSize = { sz -> -sz * 0.8f },
            descentForSize = { sz -> sz * 0.2f }
        )
        val diag = hypot(pageW, pageH)
        val renderedWidth = longText.length * longPlacement.textSize * 0.6f
        assertTrue("Long watermark must fit inside diagonal safe zone", renderedWidth <= diag * 0.77f)
        assertTrue("Long watermark should scale down relative to short watermark", longPlacement.textSize < shortPlacement.textSize)
    }

    @Test
    fun cropClampAndCloneAllPagesWorkAccurately() {
        val outOfBounds = NormalizedCropRect(left = -0.2f, top = 0.8f, right = 0.02f, bottom = 1.4f)
        val clamped = ToolPrecisionLogic.clampCropRect(outOfBounds)
        assertTrue(clamped.left >= 0f && clamped.top >= 0f)
        assertTrue(clamped.right <= 1f && clamped.bottom <= 1f)
        assertTrue(clamped.widthFrac >= ToolPrecisionLogic.MIN_CROP_SPAN - 0.001f)
        assertTrue(clamped.heightFrac >= ToolPrecisionLogic.MIN_CROP_SPAN - 0.001f)

        assertFalse(ToolPrecisionLogic.isCustomCrop(NormalizedCropRect()))
        val custom = NormalizedCropRect(0.1f, 0.15f, 0.9f, 0.85f)
        assertTrue(ToolPrecisionLogic.isCustomCrop(custom))

        val cloned = ToolPrecisionLogic.cloneCropToAllPages(custom, 4)
        assertEquals(4, cloned.size)
        for (i in 0 until 4) {
            assertEquals(custom, cloned[i])
        }
    }

    @Test
    fun signatureScopeResolvesFirstSpecificAndAllPages() {
        assertEquals(setOf(0), ToolPrecisionLogic.resolveSignaturePages(SignatureScope.FIRST, "3-5", setOf(2), 6))
        assertEquals(setOf(0, 1, 2, 3, 4, 5), ToolPrecisionLogic.resolveSignaturePages(SignatureScope.ALL, "", emptySet(), 6))
        assertEquals(
            setOf(0, 2, 3, 4),
            ToolPrecisionLogic.resolveSignaturePages(SignatureScope.SPECIFIC, "1, 3-5", emptySet(), 6)
        )
        assertEquals(
            setOf(1, 3, 4),
            ToolPrecisionLogic.resolveSignaturePages(SignatureScope.SPECIFIC, "4-5", setOf(1, 99), 6)
        )
        assertEquals(setOf(0), ToolPrecisionLogic.resolveSignaturePages(SignatureScope.SPECIFIC, "invalid", emptySet(), 5))
    }

    @Test
    fun rotateAllAndSinglePageKeepIndependentAngles() {
        val afterAllRight = ToolPrecisionLogic.rotateAllPagesMap(emptyMap(), 3, 90)
        assertEquals(mapOf(0 to 90, 1 to 90, 2 to 90), afterAllRight)

        val afterSingleLeft = ToolPrecisionLogic.rotateSinglePageMap(afterAllRight, 1, -90)
        assertEquals(mapOf(0 to 90, 1 to 0, 2 to 90), afterSingleLeft)

        val afterSingleWrap = ToolPrecisionLogic.rotateSinglePageMap(afterSingleLeft, 2, -180)
        assertEquals(mapOf(0 to 90, 1 to 0, 2 to 270), afterSingleWrap)

        val afterAllFlip = ToolPrecisionLogic.rotateAllPagesMap(afterSingleWrap, 3, 180)
        assertEquals(mapOf(0 to 270, 1 to 180, 2 to 90), afterAllFlip)
    }
}
