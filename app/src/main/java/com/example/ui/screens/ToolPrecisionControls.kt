package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LightOutline
import com.example.ui.theme.LightOutlineSubtle
import com.example.ui.theme.LightTextMuted
import com.example.ui.theme.LightTextPrimary
import com.example.ui.theme.LightTextSecondary
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioEmeraldBg
import com.example.ui.theme.StudioEmeraldDark
import com.example.util.NormalizedCropRect
import com.example.util.SignatureScope
import com.example.util.ToolPrecisionLogic
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun WatermarkLivePreview(
    thumbnail: Bitmap?,
    watermarkText: String,
    opacity: Float,
    modifier: Modifier = Modifier
) {
    val safeText = watermarkText.ifBlank { "CONFIDENTIAL" }
    val density = LocalDensity.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFFF1F5F9))
            .border(1.dp, LightOutline, RoundedCornerShape(12.dp))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Live Centered Preview (35° exact diagonal center)",
            style = MaterialTheme.typography.labelMedium,
            color = LightTextSecondary
        )
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = 260.dp)
                .fillMaxWidth()
                .aspectRatio(
                    if (thumbnail != null && thumbnail.height > 0) {
                        thumbnail.width.toFloat() / thumbnail.height.toFloat()
                    } else 0.707f
                )
                .clip(RoundedCornerShape(6.dp))
                .background(Color.White)
                .border(1.dp, LightOutline, RoundedCornerShape(6.dp))
                .testTag("watermark_live_preview"),
            contentAlignment = Alignment.Center
        ) {
            if (thumbnail != null) {
                Image(
                    bitmap = thumbnail.asImageBitmap(),
                    contentDescription = "Watermark preview page",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            val wPx = with(density) { maxWidth.toPx() }
            val hPx = with(density) { maxHeight.toPx() }
            val diagPx = hypot(wPx, hPx)
            val basePx = (wPx * 0.095f).coerceIn(14f, 44f)
            val estWidth = safeText.length * basePx * 0.62f
            val finalPx = if (estWidth > diagPx * 0.76f && estWidth > 0f) {
                (basePx * (diagPx * 0.76f / estWidth)).coerceAtLeast(10f)
            } else basePx
            val fontSp = with(density) { finalPx.toSp() }

            Text(
                text = safeText,
                color = Color(0xFF64748B).copy(alpha = opacity.coerceIn(0.08f, 0.85f)),
                fontWeight = FontWeight.ExtraBold,
                fontSize = fontSp,
                maxLines = 1,
                softWrap = false,
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer { rotationZ = -35f }
            )
        }
    }
}

private enum class CropDragMode { NW, NE, SW, SE, MOVE }

@Composable
fun VisualCropStudio(
    pageCount: Int,
    thumbnails: Map<Int, Bitmap>,
    cropRectsByPage: Map<Int, NormalizedCropRect>,
    activePage: Int,
    onActivePageChange: (Int) -> Unit,
    onUpdatePageCrop: (Int, NormalizedCropRect) -> Unit,
    onCropAllPages: (NormalizedCropRect) -> Unit,
    onResetPage: (Int) -> Unit,
    onResetAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val total = pageCount.coerceAtLeast(1)
    val safePage = activePage.coerceIn(0, total - 1)
    val activeRect = cropRectsByPage[safePage] ?: NormalizedCropRect()
    val latestRect by rememberUpdatedState(activeRect)
    val latestUpdate by rememberUpdatedState(onUpdatePageCrop)
    val thumb = thumbnails[safePage]
    val customCount = (0 until total).count { ToolPrecisionLogic.isCustomCrop(cropRectsByPage[it]) }
    val density = LocalDensity.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFFF1F5F9))
            .border(1.dp, LightOutline, RoundedCornerShape(12.dp))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Drag the 4 green corners to crop Page ${safePage + 1}. Custom cropped: $customCount/$total",
            style = MaterialTheme.typography.bodySmall,
            color = LightTextSecondary,
            textAlign = TextAlign.Center
        )

        // Page Switcher Pills with custom-crop dot indicator
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            items((0 until total).toList()) { idx ->
                val selected = idx == safePage
                val hasCustom = ToolPrecisionLogic.isCustomCrop(cropRectsByPage[idx])
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (selected) StudioEmeraldBg else Color.White,
                    border = BorderStroke(
                        if (selected) 1.6.dp else 1.dp,
                        if (selected) StudioEmerald else LightOutline
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable { onActivePageChange(idx) }
                        .testTag("crop_page_pill_$idx")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "P${idx + 1}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (selected) StudioEmeraldDark else LightTextPrimary
                        )
                        if (hasCustom) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(StudioEmerald)
                            )
                        }
                    }
                }
            }
        }

        // Interactive Crop Viewport
        var boxSize by remember { mutableStateOf(IntSize.Zero) }
        Box(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .fillMaxWidth()
                .aspectRatio(
                    if (thumb != null && thumb.height > 0) {
                        thumb.width.toFloat() / thumb.height.toFloat()
                    } else 0.707f
                )
                .clip(RoundedCornerShape(6.dp))
                .background(Color.White)
                .border(1.dp, LightOutline, RoundedCornerShape(6.dp))
                .onSizeChanged { boxSize = it }
                .testTag("crop_interactive_viewport")
        ) {
            if (thumb != null) {
                Image(
                    bitmap = thumb.asImageBitmap(),
                    contentDescription = "Page ${safePage + 1} crop preview",
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(strokeWidth = 2.dp, color = StudioEmerald)
                }
            }

            // Shaded mask + emerald frame + rule-of-thirds grid
            Canvas(modifier = Modifier.fillMaxSize()) {
                val l = latestRect.left * size.width
                val t = latestRect.top * size.height
                val r = latestRect.right * size.width
                val b = latestRect.bottom * size.height
                val cw = (r - l).coerceAtLeast(1f)
                val ch = (b - t).coerceAtLeast(1f)
                val shade = Color(0x7A0F172A)

                // Outside dimmed strips
                drawRect(shade, Offset(0f, 0f), Size(size.width, t))
                drawRect(shade, Offset(0f, b), Size(size.width, (size.height - b).coerceAtLeast(0f)))
                drawRect(shade, Offset(0f, t), Size(l, ch))
                drawRect(shade, Offset(r, t), Size((size.width - r).coerceAtLeast(0f), ch))

                // Rule-of-thirds guides
                val guide = Color.White.copy(alpha = 0.55f)
                drawLine(guide, Offset(l + cw / 3f, t), Offset(l + cw / 3f, b), strokeWidth = 1.5f)
                drawLine(guide, Offset(l + 2f * cw / 3f, t), Offset(l + 2f * cw / 3f, b), strokeWidth = 1.5f)
                drawLine(guide, Offset(l, t + ch / 3f), Offset(r, t + ch / 3f), strokeWidth = 1.5f)
                drawLine(guide, Offset(l, t + 2f * ch / 3f), Offset(r, t + 2f * ch / 3f), strokeWidth = 1.5f)

                // Active crop border
                drawRect(
                    color = StudioEmerald,
                    topLeft = Offset(l, t),
                    size = Size(cw, ch),
                    style = Stroke(width = with(density) { 2.5.dp.toPx() })
                )
            }

            // Whole-box drag handle overlay + 4 corner drag handles (48.dp touch targets)
            if (boxSize.width > 0 && boxSize.height > 0) {
                val halfTouchPx = with(density) { 24.dp.toPx() }
                val activeDrag = remember { mutableStateOf<CropDragMode?>(null) }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(safePage, boxSize) {
                            detectDragGestures(
                                onDragStart = { startPos ->
                                    val w = boxSize.width.toFloat().coerceAtLeast(1f)
                                    val h = boxSize.height.toFloat().coerceAtLeast(1f)
                                    val r = latestRect
                                    val corners = listOf(
                                        CropDragMode.NW to Offset(r.left * w, r.top * h),
                                        CropDragMode.NE to Offset(r.right * w, r.top * h),
                                        CropDragMode.SW to Offset(r.left * w, r.bottom * h),
                                        CropDragMode.SE to Offset(r.right * w, r.bottom * h)
                                    )
                                    val hitRadius = with(density) { 38.dp.toPx() }
                                    val nearest = corners.minByOrNull { (it.second - startPos).getDistance() }
                                    activeDrag.value = when {
                                        nearest != null && (nearest.second - startPos).getDistance() <= hitRadius -> nearest.first
                                        startPos.x in (r.left * w)..(r.right * w) &&
                                            startPos.y in (r.top * h)..(r.bottom * h) -> CropDragMode.MOVE
                                        else -> null
                                    }
                                },
                                onDragEnd = { activeDrag.value = null },
                                onDragCancel = { activeDrag.value = null },
                                onDrag = { change, dragAmount ->
                                    val mode = activeDrag.value ?: return@detectDragGestures
                                    change.consume()
                                    val dx = dragAmount.x / boxSize.width.toFloat().coerceAtLeast(1f)
                                    val dy = dragAmount.y / boxSize.height.toFloat().coerceAtLeast(1f)
                                    val cur = latestRect
                                    val next = when (mode) {
                                        CropDragMode.MOVE -> {
                                            val sx = cur.widthFrac
                                            val sy = cur.heightFrac
                                            val nl = (cur.left + dx).coerceIn(0f, (1f - sx).coerceAtLeast(0f))
                                            val nt = (cur.top + dy).coerceIn(0f, (1f - sy).coerceAtLeast(0f))
                                            NormalizedCropRect(nl, nt, nl + sx, nt + sy)
                                        }
                                        CropDragMode.NW -> cur.copy(left = cur.left + dx, top = cur.top + dy)
                                        CropDragMode.NE -> cur.copy(right = cur.right + dx, top = cur.top + dy)
                                        CropDragMode.SW -> cur.copy(left = cur.left + dx, bottom = cur.bottom + dy)
                                        CropDragMode.SE -> cur.copy(right = cur.right + dx, bottom = cur.bottom + dy)
                                    }
                                    latestUpdate(safePage, ToolPrecisionLogic.clampCropRect(next))
                                }
                            )
                        }
                )

                val corners = listOf(
                    activeRect.left to activeRect.top,
                    activeRect.right to activeRect.top,
                    activeRect.left to activeRect.bottom,
                    activeRect.right to activeRect.bottom
                )
                corners.forEach { (fx, fy) ->
                    val ox = (fx * boxSize.width - halfTouchPx).roundToInt()
                        .coerceIn((-halfTouchPx / 2).roundToInt(), (boxSize.width - halfTouchPx * 1.5f).roundToInt())
                    val oy = (fy * boxSize.height - halfTouchPx).roundToInt()
                        .coerceIn((-halfTouchPx / 2).roundToInt(), (boxSize.height - halfTouchPx * 1.5f).roundToInt())
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(ox, oy) }
                            .size(48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(StudioEmerald)
                                .border(2.5.dp, Color.White, CircleShape)
                        )
                    }
                }
            }
        }

        Text(
            text = "Crop area: ${(activeRect.widthFrac * 100).roundToInt()}% × ${(activeRect.heightFrac * 100).roundToInt()}%",
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = LightTextMuted
        )

        // Primary Crop All button + Reset controls
        Button(
            onClick = { onCropAllPages(activeRect) },
            colors = ButtonDefaults.buttonColors(containerColor = StudioEmerald, contentColor = Color.White),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("crop_all_pages_button")
        ) {
            Icon(Icons.Default.Crop, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Crop All $total Pages with Same Box", fontWeight = FontWeight.Bold)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { onResetPage(safePage) },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("crop_reset_page_button")
            ) {
                Text("Reset Page", maxLines = 1)
            }
            OutlinedButton(
                onClick = onResetAll,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("crop_reset_all_button")
            ) {
                Text("Reset All", maxLines = 1)
            }
        }
    }
}

@Composable
fun SmartSignatureScopeControls(
    pageCount: Int,
    thumbnails: Map<Int, Bitmap>,
    signatureBitmap: Bitmap?,
    scope: SignatureScope,
    pageSpec: String,
    selectedPages: Set<Int>,
    sigXFrac: Float,
    sigYFrac: Float,
    sigWidthFrac: Float,
    onScopeChange: (SignatureScope) -> Unit,
    onSpecChange: (String) -> Unit,
    onTogglePage: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val total = pageCount.coerceAtLeast(1)
    val targets = ToolPrecisionLogic.resolveSignaturePages(scope, pageSpec, selectedPages, total)
    val previewIdx = targets.firstOrNull() ?: 0
    val previewThumb = thumbnails[previewIdx]
    val summary = when (scope) {
        SignatureScope.ALL -> "All $total pages"
        SignatureScope.FIRST -> "1st Page Only"
        SignatureScope.SPECIFIC -> "Pages: ${targets.sorted().joinToString(", ") { (it + 1).toString() }}"
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Where should this signature appear?",
            style = MaterialTheme.typography.labelLarge,
            color = LightTextPrimary
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SignatureScope.entries.forEach { item ->
                val isSelected = scope == item
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) StudioEmeraldBg else Color.White,
                    border = BorderStroke(
                        if (isSelected) 1.6.dp else 1.dp,
                        if (isSelected) StudioEmerald else LightOutline
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onScopeChange(item) }
                        .testTag("sig_scope_${item.name.lowercase()}")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)) {
                        Text(
                            text = when (item) {
                                SignatureScope.FIRST -> "1st Page"
                                SignatureScope.SPECIFIC -> "Specific"
                                SignatureScope.ALL -> "All ($total)"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (isSelected) StudioEmeraldDark else LightTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (scope == SignatureScope.SPECIFIC) {
            OutlinedTextField(
                value = pageSpec,
                onValueChange = onSpecChange,
                label = { Text("Page numbers or range (e.g. 1, 3-5)") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().testTag("sig_page_spec_input")
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items((0 until total).toList()) { idx ->
                    val isActive = idx in targets
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isActive) StudioEmeraldBg else Color.White,
                        border = BorderStroke(
                            if (isActive) 1.6.dp else 1.dp,
                            if (isActive) StudioEmerald else LightOutline
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable { onTogglePage(idx) }
                            .testTag("sig_page_chip_$idx")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "P${idx + 1}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (isActive) StudioEmeraldDark else LightTextPrimary
                            )
                        }
                    }
                }
            }
        }

        Text(
            text = "Signature will be stamped on: $summary",
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = StudioEmeraldDark
        )

        if (signatureBitmap != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFF1F5F9))
                    .border(1.dp, LightOutline, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Live placement preview (Page ${previewIdx + 1})",
                    style = MaterialTheme.typography.labelMedium,
                    color = LightTextSecondary
                )
                BoxWithConstraints(
                    modifier = Modifier
                        .widthIn(max = 240.dp)
                        .fillMaxWidth()
                        .aspectRatio(
                            if (previewThumb != null && previewThumb.height > 0) {
                                previewThumb.width.toFloat() / previewThumb.height.toFloat()
                            } else 0.707f
                        )
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.White)
                        .border(1.dp, LightOutline, RoundedCornerShape(6.dp))
                ) {
                    if (previewThumb != null) {
                        Image(
                            bitmap = previewThumb.asImageBitmap(),
                            contentDescription = "Page ${previewIdx + 1} preview",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    val sigAspect = signatureBitmap.height.toFloat() / signatureBitmap.width.coerceAtLeast(1)
                    val targetW = maxWidth * sigWidthFrac.coerceIn(0.12f, 0.55f)
                    val targetH = targetW * sigAspect
                    val leftDp = (maxWidth * sigXFrac).coerceIn(0.dp, (maxWidth - targetW).coerceAtLeast(0.dp))
                    val topDp = (maxHeight * sigYFrac).coerceIn(0.dp, (maxHeight - targetH).coerceAtLeast(0.dp))

                    Image(
                        bitmap = signatureBitmap.asImageBitmap(),
                        contentDescription = "Signature placement overlay",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .offset(x = leftDp, y = topDp)
                            .width(targetW)
                            .height(targetH)
                    )
                }
            }
        }
    }
}

@Composable
fun VisualRotateStudio(
    pageCount: Int,
    thumbnails: Map<Int, Bitmap>,
    perPageRotations: Map<Int, Int>,
    onRotateAll: (Int) -> Unit,
    onResetAll: () -> Unit,
    onRotateSingle: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val total = pageCount.coerceAtLeast(0)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Rotate all pages together, or rotate any single page independently without reordering.",
            style = MaterialTheme.typography.bodySmall,
            color = LightTextSecondary
        )

        // Batch rotate controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = { onRotateAll(-90) },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("rotate_all_left")
            ) {
                Text("All ↺", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
            }
            OutlinedButton(
                onClick = { onRotateAll(90) },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("rotate_all_right")
            ) {
                Text("All ↻", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
            }
            OutlinedButton(
                onClick = { onRotateAll(180) },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("rotate_all_180")
            ) {
                Text("180°", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
            }
            OutlinedButton(
                onClick = onResetAll,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.heightIn(min = 48.dp).testTag("rotate_reset_all")
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "Reset all rotations", modifier = Modifier.size(18.dp))
            }
        }

        // Responsive 2-column thumbnail grid using plain Rows to avoid nested scroll crashes inside LazyColumn
        val rows = (0 until total).chunked(2)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { idx ->
                        val deg = ToolPrecisionLogic.normalizeAngle(perPageRotations[idx] ?: 0)
                        val animRot by animateFloatAsState(
                            targetValue = deg.toFloat(),
                            animationSpec = tween(durationMillis = 220),
                            label = "page_rot_$idx"
                        )
                        val thumb = thumbnails[idx]
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (deg != 0) StudioEmeraldBg.copy(alpha = 0.55f) else Color(0xFFF8FAFC),
                            border = BorderStroke(
                                if (deg != 0) 1.5.dp else 1.dp,
                                if (deg != 0) StudioEmerald else LightOutline
                            ),
                            modifier = Modifier.weight(1f).testTag("rotate_page_card_$idx")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(132.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.White)
                                        .border(1.dp, LightOutlineSubtle, RoundedCornerShape(8.dp))
                                        .padding(6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (thumb != null) {
                                        Image(
                                            bitmap = thumb.asImageBitmap(),
                                            contentDescription = "Page ${idx + 1} preview",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .graphicsLayer { rotationZ = animRot }
                                        )
                                    } else {
                                        Text("P${idx + 1}", fontWeight = FontWeight.Bold, color = LightTextMuted)
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Page ${idx + 1}",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = LightTextPrimary
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (deg != 0) StudioEmerald else Color.White,
                                        border = BorderStroke(1.dp, if (deg != 0) StudioEmerald else LightOutline)
                                    ) {
                                        Text(
                                            text = "${deg}°",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = if (deg != 0) Color.White else LightTextSecondary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    FilledTonalIconButton(
                                        onClick = { onRotateSingle(idx, -90) },
                                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                                            containerColor = Color.White,
                                            contentColor = StudioEmeraldDark
                                        ),
                                        modifier = Modifier.testTag("rotate_page_${idx}_left")
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.RotateLeft,
                                            contentDescription = "Rotate page ${idx + 1} left 90 degrees"
                                        )
                                    }
                                    FilledTonalIconButton(
                                        onClick = { onRotateSingle(idx, 90) },
                                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                                            containerColor = Color.White,
                                            contentColor = StudioEmeraldDark
                                        ),
                                        modifier = Modifier.testTag("rotate_page_${idx}_right")
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.RotateRight,
                                            contentDescription = "Rotate page ${idx + 1} right 90 degrees"
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
