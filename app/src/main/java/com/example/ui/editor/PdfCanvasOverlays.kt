package com.example.ui.editor

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PdfFormFieldOverlay
import com.example.data.model.PdfFormFieldType
import com.example.data.model.PdfImageOverlay
import com.example.data.model.PdfShapeKind
import com.example.data.model.PdfShapeOverlay
import com.example.data.model.colorLongToCompose
import com.example.ui.theme.StudioEmerald
import java.io.File
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun PdfShapesCanvasLayer(
    shapes: List<PdfShapeOverlay>,
    draftShape: PdfShapeOverlay?,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val all = if (draftShape != null) shapes + draftShape else shapes
        all.forEach { s ->
            val color = colorLongToCompose(s.colorArgb)
            val stroke = Stroke(width = s.strokeWidth * 1.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            when (s.kind) {
                PdfShapeKind.PENCIL -> {
                    if (s.points.size >= 2) {
                        val path = Path().apply {
                            moveTo(s.points.first().x * size.width, s.points.first().y * size.height)
                            for (i in 1 until s.points.size) {
                                lineTo(s.points[i].x * size.width, s.points[i].y * size.height)
                            }
                        }
                        drawPath(path, color = color, style = stroke)
                    }
                }
                PdfShapeKind.RECT -> {
                    val left = min(s.x1, s.x2) * size.width
                    val top = min(s.y1, s.y2) * size.height
                    val w = abs(s.x2 - s.x1) * size.width
                    val h = abs(s.y2 - s.y1) * size.height
                    drawRect(color = color, topLeft = Offset(left, top), size = Size(w, h), style = stroke)
                }
                PdfShapeKind.ELLIPSE -> {
                    val left = min(s.x1, s.x2) * size.width
                    val top = min(s.y1, s.y2) * size.height
                    val w = abs(s.x2 - s.x1) * size.width
                    val h = abs(s.y2 - s.y1) * size.height
                    drawOval(color = color, topLeft = Offset(left, top), size = Size(w, h), style = stroke)
                }
                PdfShapeKind.LINE -> {
                    drawLine(
                        color = color,
                        start = Offset(s.x1 * size.width, s.y1 * size.height),
                        end = Offset(s.x2 * size.width, s.y2 * size.height),
                        strokeWidth = stroke.width,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

@Composable
fun PdfImageOverlayWidget(
    overlay: PdfImageOverlay,
    pageWidthPx: Float,
    pageHeightPx: Float,
    scaledWidth: Dp,
    scaledHeight: Dp,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onMove: (Float, Float) -> Unit,
    onResize: (Float, Float) -> Unit,
    onRotate: () -> Unit,
    onDelete: () -> Unit
) {
    val bmp = remember(overlay.filePath) {
        val f = File(overlay.filePath)
        if (f.exists()) runCatching { BitmapFactory.decodeFile(f.absolutePath) }.getOrNull() else null
    }
    val xPx = overlay.xFraction * pageWidthPx
    val yPx = overlay.yFraction * pageHeightPx
    val wDp = scaledWidth * overlay.widthFraction
    val hDp = scaledHeight * overlay.heightFraction

    Box(
        modifier = Modifier
            .offset { IntOffset(xPx.roundToInt(), yPx.roundToInt()) }
            .width(wDp)
            .height(hDp)
            .pointerInput(overlay.id) {
                detectTapGestures { onSelect() }
            }
            .pointerInput(overlay.id, pageWidthPx, pageHeightPx) {
                detectDragGestures { change, drag ->
                    change.consume()
                    onSelect()
                    onMove(drag.x / pageWidthPx, drag.y / pageHeightPx)
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) StudioEmerald else StudioEmerald.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(3.dp)
                )
        ) {
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Inserted image",
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { rotationZ = overlay.rotationDeg.toFloat() }
                )
            } else {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color(0xFFF1F5F9)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Image", fontSize = 11.sp, color = Color(0xFF64748B))
                }
            }
        }

        if (isSelected) {
            // Top control bar: rotate 90° and delete
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color.White,
                shadowElevation = 4.dp,
                border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                modifier = Modifier.align(Alignment.TopEnd).padding(2.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onRotate,
                        modifier = Modifier.testTag("pdf_img_rotate_${overlay.id}")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.RotateRight,
                            contentDescription = "Rotate image 90 degrees",
                            tint = StudioEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("pdf_img_delete_${overlay.id}")
                    ) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Delete image",
                            tint = Color(0xFFB91C1C),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Bottom-right corner resize handle
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(22.dp)
                    .background(StudioEmerald, CircleShape)
                    .border(1.5.dp, Color.White, CircleShape)
                    .pointerInput(overlay.id, pageWidthPx, pageHeightPx) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            onResize(drag.x / pageWidthPx, drag.y / pageHeightPx)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.OpenWith,
                    contentDescription = "Resize image",
                    tint = Color.White,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

@Composable
fun PdfFormFieldWidget(
    field: PdfFormFieldOverlay,
    pageWidthPx: Float,
    pageHeightPx: Float,
    scaledWidth: Dp,
    scaledHeight: Dp,
    onMove: (Float, Float) -> Unit,
    onEdit: () -> Unit,
    onToggleChecked: () -> Unit,
    onDelete: () -> Unit
) {
    val xPx = field.xFraction * pageWidthPx
    val yPx = field.yFraction * pageHeightPx
    val wDp = (scaledWidth * field.widthFraction).coerceAtLeast(30.dp)
    val hDp = (scaledHeight * field.heightFraction).coerceAtLeast(24.dp)

    Box(
        modifier = Modifier
            .offset { IntOffset(xPx.roundToInt(), yPx.roundToInt()) }
            .pointerInput(field.id) {
                detectTapGestures(
                    onTap = {
                        if (field.type != PdfFormFieldType.TEXT) onToggleChecked() else onEdit()
                    },
                    onDoubleTap = { onEdit() }
                )
            }
            .pointerInput(field.id, pageWidthPx, pageHeightPx) {
                detectDragGestures { change, drag ->
                    change.consume()
                    onMove(drag.x / pageWidthPx, drag.y / pageHeightPx)
                }
            }
    ) {
        when (field.type) {
            PdfFormFieldType.TEXT -> {
                Surface(
                    modifier = Modifier.width(wDp).height(hDp),
                    color = Color(0xFFECFDF5).copy(alpha = 0.85f),
                    shape = RoundedCornerShape(3.dp),
                    border = BorderStroke(1.2.dp, StudioEmerald)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = field.value.ifBlank { field.fieldName },
                            fontSize = 11.sp,
                            color = if (field.value.isBlank()) Color(0xFF047857) else Color(0xFF111827),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Delete form field",
                            tint = Color(0xFFB91C1C),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(15.dp)
                                .clickable { onDelete() }
                        )
                    }
                }
            }
            PdfFormFieldType.CHECKBOX -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .background(if (field.checked) StudioEmerald else Color.White, RoundedCornerShape(4.dp))
                            .border(1.5.dp, StudioEmerald, RoundedCornerShape(4.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (field.checked) Text("✓", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Delete checkbox",
                        tint = Color(0xFF64748B),
                        modifier = Modifier
                            .size(14.dp)
                            .background(Color.White.copy(alpha = 0.9f), CircleShape)
                            .clickable { onDelete() }
                    )
                }
            }
            PdfFormFieldType.RADIO -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .background(Color.White, CircleShape)
                            .border(1.5.dp, StudioEmerald, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (field.checked) {
                            Box(
                                Modifier
                                    .size(11.dp)
                                    .background(StudioEmerald, CircleShape)
                            )
                        }
                    }
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Delete radio button",
                        tint = Color(0xFF64748B),
                        modifier = Modifier
                            .size(14.dp)
                            .background(Color.White.copy(alpha = 0.9f), CircleShape)
                            .clickable { onDelete() }
                    )
                }
            }
        }
    }
}
