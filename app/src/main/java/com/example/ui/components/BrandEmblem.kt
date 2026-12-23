package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Minimal studio document & fountain-pen nib emblem rendered crisply via Compose Canvas.
 * Supports smooth staggered animation progress values for the choreographed splash intro.
 */
@Composable
fun BrandEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    badgeAlpha: Float = 1f,
    docProgress: Float = 1f,
    linesProgress: Float = 1f,
    nibProgress: Float = 1f,
    inkPulse: Float = 0f,
    showContainer: Boolean = true
) {
    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "SmartBiz editz logo" }
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = this.size.width
            val h = this.size.height

            // Optional rounded studio blue container
            if (showContainer) {
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF0B63CE).copy(alpha = badgeAlpha),
                            Color(0xFF084B9E).copy(alpha = badgeAlpha)
                        ),
                        start = Offset.Zero,
                        end = Offset(w, h)
                    ),
                    cornerRadius = CornerRadius(w * 0.26f, w * 0.26f)
                )
            }

            // Document sheet with folded top-right corner
            val docLeft = w * 0.24f
            val docTop = h * 0.17f
            val docRight = w * 0.69f
            val docBottom = h * 0.83f
            val fold = w * 0.145f
            val docScale = 0.72f + 0.28f * docProgress.coerceIn(0f, 1f)

            withTransform({
                scale(
                    scaleX = docScale,
                    scaleY = docScale,
                    pivot = Offset((docLeft + docRight) / 2f, (docTop + docBottom) / 2f)
                )
            }) {
                val sheetAlpha = docProgress.coerceIn(0f, 1f)
                val sheetPath = Path().apply {
                    moveTo(docLeft + w * 0.03f, docTop)
                    lineTo(docRight - fold, docTop)
                    lineTo(docRight, docTop + fold)
                    lineTo(docRight, docBottom - w * 0.03f)
                    quadraticTo(docRight, docBottom, docRight - w * 0.03f, docBottom)
                    lineTo(docLeft + w * 0.03f, docBottom)
                    quadraticTo(docLeft, docBottom, docLeft, docBottom - w * 0.03f)
                    lineTo(docLeft, docTop + w * 0.03f)
                    quadraticTo(docLeft, docTop, docLeft + w * 0.03f, docTop)
                    close()
                }
                drawPath(sheetPath, color = Color.White.copy(alpha = sheetAlpha))

                // Crisp folded corner flap
                val foldPath = Path().apply {
                    moveTo(docRight - fold, docTop)
                    lineTo(docRight - fold, docTop + fold)
                    lineTo(docRight, docTop + fold)
                    close()
                }
                drawPath(foldPath, color = Color(0xFFD0DFF2).copy(alpha = sheetAlpha))

                // Subtle ruled ink lines revealing left-to-right
                val lineLeft = docLeft + w * 0.075f
                val maxLineWidths = listOf(0.24f, 0.29f, 0.26f, 0.22f, 0.16f)
                val lineStartYs = listOf(0.35f, 0.44f, 0.53f, 0.62f, 0.71f)
                val strokeW = (w * 0.032f).coerceAtLeast(1.5f)
                lineStartYs.forEachIndexed { idx, yFrac ->
                    val segProgress = ((linesProgress - idx * 0.1f) / 0.5f).coerceIn(0f, 1f)
                    if (segProgress > 0.01f) {
                        val y = h * yFrac
                        drawLine(
                            color = Color(0xFF94A8C3).copy(alpha = 0.72f * segProgress),
                            start = Offset(lineLeft, y),
                            end = Offset(lineLeft + w * maxLineWidths[idx] * segProgress, y),
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            // Sleek angled emerald fountain-pen nib sweeping in over lower-right
            val nibP = nibProgress.coerceIn(0f, 1f)
            if (nibP > 0.01f) {
                val slideOffset = (1f - nibP) * w * 0.18f
                val nibPivot = Offset(w * 0.64f + slideOffset, h * 0.60f - slideOffset)
                withTransform({
                    translate(left = slideOffset, top = -slideOffset)
                    rotate(degrees = 42f - (1f - nibP) * 18f, pivot = nibPivot)
                }) {
                    val cx = w * 0.64f
                    val cy = h * 0.60f

                    // Pen barrel collar
                    drawRoundRect(
                        color = Color(0xFF0F766E).copy(alpha = nibP),
                        topLeft = Offset(cx - w * 0.068f, cy - h * 0.21f),
                        size = Size(w * 0.136f, h * 0.15f),
                        cornerRadius = CornerRadius(w * 0.02f, w * 0.02f)
                    )
                    // Dark ink ring accent
                    drawRect(
                        color = Color(0xFF0B253A).copy(alpha = nibP),
                        topLeft = Offset(cx - w * 0.072f, cy - h * 0.07f),
                        size = Size(w * 0.144f, h * 0.036f)
                    )
                    // Nib body diamond/chevron
                    val nibPath = Path().apply {
                        moveTo(cx - w * 0.062f, cy - h * 0.035f)
                        lineTo(cx + w * 0.062f, cy - h * 0.035f)
                        lineTo(cx + w * 0.088f, cy + h * 0.065f)
                        lineTo(cx, cy + h * 0.19f)
                        lineTo(cx - w * 0.088f, cy + h * 0.065f)
                        close()
                    }
                    drawPath(
                        path = nibPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF14B8A6).copy(alpha = nibP),
                                Color(0xFF0D9488).copy(alpha = nibP)
                            ),
                            startY = cy - h * 0.035f,
                            endY = cy + h * 0.19f
                        )
                    )
                    // Subtle white highlight rim for studio crispness
                    drawPath(
                        path = nibPath,
                        color = Color.White.copy(alpha = 0.28f * nibP),
                        style = Stroke(width = (w * 0.012f).coerceAtLeast(1f))
                    )
                    // Nib slit & breather hole
                    drawLine(
                        color = Color(0xFF0B253A).copy(alpha = nibP),
                        start = Offset(cx, cy + h * 0.055f),
                        end = Offset(cx, cy + h * 0.185f),
                        strokeWidth = (w * 0.02f).coerceAtLeast(1.2f),
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = Color(0xFF0B253A).copy(alpha = nibP),
                        radius = w * 0.028f,
                        center = Offset(cx, cy + h * 0.055f)
                    )
                    // Optional gentle emerald tip pulse on splash reveal
                    if (inkPulse > 0.01f) {
                        drawCircle(
                            color = Color(0xFF2DD4BF).copy(alpha = 0.45f * (1f - inkPulse)),
                            radius = w * (0.04f + 0.11f * inkPulse),
                            center = Offset(cx, cy + h * 0.19f)
                        )
                    }
                }
            }
        }
    }
}
