package com.example.ui.editor

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DocumentFormatState
import com.example.data.model.EditorAlign
import com.example.data.model.EditorFont
import com.example.data.model.PdfTextAnnotation
import com.example.data.model.PdfTool
import com.example.data.model.colorLongToCompose
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private class PdfRenderHolder(file: File) {
    private val mutex = Mutex()
    private val pfd: ParcelFileDescriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer: PdfRenderer = PdfRenderer(pfd)
    val pageCount: Int = renderer.pageCount

    suspend fun renderPage(index: Int, maxWidthPx: Int = 1400): Bitmap? = mutex.withLock {
        if (index !in 0 until pageCount) return null
        withContext(Dispatchers.IO) {
            val page = renderer.openPage(index)
            try {
                val aspect = page.height.toFloat() / page.width.coerceAtLeast(1)
                val targetW = maxWidthPx.coerceIn(200, 1800)
                val targetH = (targetW * aspect).toInt().coerceAtLeast(1)
                val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(AndroidColor.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bmp
            } finally {
                page.close()
            }
        }
    }

    fun close() {
        runCatching { renderer.close() }
        runCatching { pfd.close() }
    }
}

@Composable
fun PdfCanvasEditor(
    pdfPath: String,
    formatState: DocumentFormatState,
    currentPage: Int,
    activeTool: PdfTool,
    selectedAnnotationId: String?,
    zoomPercent: Int,
    showPageRail: Boolean,
    onPageChange: (Int) -> Unit,
    onSelectAnnotation: (String?) -> Unit,
    onAddTextAt: (Float, Float) -> Unit,
    onAddRectAt: (Float, Float, Boolean) -> Unit,
    onMoveAnnotation: (String, Float, Float) -> Unit,
    onDeleteAnnotation: (String) -> Unit,
    onEditAnnotation: (PdfTextAnnotation) -> Unit,
    onMoveRect: (String, Float, Float) -> Unit,
    onDeleteRect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val pdfFile = remember(pdfPath) { File(pdfPath) }
    val holderState = remember(pdfPath) {
        if (pdfFile.exists() && pdfFile.length() > 0L) {
            runCatching { PdfRenderHolder(pdfFile) }.getOrNull()
        } else null
    }

    DisposableEffect(holderState) {
        onDispose { holderState?.close() }
    }

    if (holderState == null || holderState.pageCount <= 0) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                Icon(
                    Icons.Default.PictureAsPdf,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.error
                )
                Spacer(Modifier.height(10.dp))
                Text("Could not preview this PDF file.", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Switch to Pro Text mode to edit and export a fresh PDF.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    val safePage = currentPage.coerceIn(0, holderState.pageCount - 1)
    var pageBitmap by remember(pdfPath, safePage) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(holderState, safePage) {
        pageBitmap = holderState.renderPage(safePage, maxWidthPx = 1320)
    }

    val pageAnnotations = remember(formatState.pdfAnnotations, safePage) {
        formatState.pdfAnnotations.filter { it.pageIndex == safePage }
    }
    val pageRects = remember(formatState.whiteoutRects, safePage) {
        formatState.whiteoutRects.filter { it.pageIndex == safePage }
    }

    Row(modifier = modifier.fillMaxSize()) {
        // Left Page Thumbnail Rail on Desktop/Laptop/Tablet
        if (showPageRail && holderState.pageCount > 1) {
            Surface(
                modifier = Modifier
                    .width(96.dp)
                    .fillMaxHeight(),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    itemsIndexed((0 until holderState.pageCount).toList()) { _, pIdx ->
                        var thumb by remember(holderState, pIdx) { mutableStateOf<Bitmap?>(null) }
                        LaunchedEffect(holderState, pIdx) {
                            thumb = holderState.renderPage(pIdx, maxWidthPx = 180)
                        }
                        val isCurrent = pIdx == safePage
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onPageChange(pIdx) }
                                .padding(2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(68.dp)
                                    .aspectRatio(0.72f)
                                    .background(Color.White, RoundedCornerShape(4.dp))
                                    .border(
                                        width = if (isCurrent) 2.5.dp else 1.dp,
                                        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        shape = RoundedCornerShape(4.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                thumb?.let {
                                    Image(
                                        bitmap = it.asImageBitmap(),
                                        contentDescription = "Page ${pIdx + 1}",
                                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(3.dp)),
                                        contentScale = ContentScale.Fit
                                    )
                                } ?: CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${pIdx + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }

        // Main Interactive PDF Viewport
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            // Compact Page Navigation Bar
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { if (safePage > 0) onPageChange(safePage - 1) },
                            enabled = safePage > 0,
                            modifier = Modifier.testTag("pdf_prev_page")
                        ) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = "Previous page")
                        }
                        Text(
                            text = "Page ${safePage + 1} / ${holderState.pageCount}",
                            style = MaterialTheme.typography.labelLarge
                        )
                        IconButton(
                            onClick = { if (safePage < holderState.pageCount - 1) onPageChange(safePage + 1) },
                            enabled = safePage < holderState.pageCount - 1,
                            modifier = Modifier.testTag("pdf_next_page")
                        ) {
                            Icon(Icons.Default.ChevronRight, contentDescription = "Next page")
                        }
                    }

                    Text(
                        text = when (activeTool) {
                            PdfTool.ADD_TEXT -> "Tap page to add text"
                            PdfTool.WHITEOUT -> "Tap page to whiteout"
                            PdfTool.HIGHLIGHT -> "Tap page to highlight"
                            PdfTool.SELECT -> "${pageAnnotations.size} text • ${pageRects.size} marks"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (activeTool == PdfTool.SELECT) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                }
            }

            // Scrollable Zoomable PDF Page Sheet
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .verticalScroll(rememberScrollState())
                    .horizontalScroll(rememberScrollState())
                    .padding(16.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                val bmp = pageBitmap
                if (bmp == null) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(420.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else {
                    val aspect = bmp.height.toFloat() / bmp.width.coerceAtLeast(1)
                    val baseWidth = minOf(maxWidth - 16.dp, 760.dp).coerceAtLeast(260.dp)
                    val scaledWidth = baseWidth * (zoomPercent / 100f)
                    val scaledHeight = scaledWidth * aspect
                    val density = LocalDensity.current
                    val pageWidthPx = with(density) { scaledWidth.toPx() }.coerceAtLeast(1f)
                    val pageHeightPx = with(density) { scaledHeight.toPx() }.coerceAtLeast(1f)

                    Box(
                        modifier = Modifier
                            .width(scaledWidth)
                            .height(scaledHeight)
                            .shadow(10.dp, RoundedCornerShape(4.dp))
                            .background(Color.White, RoundedCornerShape(4.dp))
                            .pointerInput(activeTool, pageWidthPx, pageHeightPx) {
                                detectTapGestures { offset ->
                                    val xf = (offset.x / pageWidthPx).coerceIn(0f, 0.9f)
                                    val yf = (offset.y / pageHeightPx).coerceIn(0f, 0.92f)
                                    when (activeTool) {
                                        PdfTool.ADD_TEXT -> onAddTextAt(xf, yf)
                                        PdfTool.WHITEOUT -> onAddRectAt(xf, yf, false)
                                        PdfTool.HIGHLIGHT -> onAddRectAt(xf, yf, true)
                                        PdfTool.SELECT -> onSelectAnnotation(null)
                                    }
                                }
                            }
                    ) {
                        // Rendered Original PDF Page
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "PDF Page ${safePage + 1}",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.FillBounds
                        )

                        // Whiteout & Highlighter Rectangles
                        pageRects.forEach { rect ->
                            val xPx = rect.xFraction * pageWidthPx
                            val yPx = rect.yFraction * pageHeightPx
                            val wDp = scaledWidth * rect.widthFraction
                            val hDp = scaledHeight * rect.heightFraction
                            Box(
                                modifier = Modifier
                                    .offset { IntOffset(xPx.roundToInt(), yPx.roundToInt()) }
                                    .width(wDp)
                                    .height(hDp)
                                    .background(
                                        colorLongToCompose(rect.colorArgb).copy(
                                            alpha = if (rect.isHighlighter) 0.38f else 1f
                                        )
                                    )
                                    .border(
                                        width = 0.8.dp,
                                        color = if (rect.isHighlighter) Color(0xFFD97706).copy(alpha = 0.45f)
                                        else Color(0xFF94A3B8).copy(alpha = 0.6f)
                                    )
                                    .pointerInput(rect.id, pageWidthPx, pageHeightPx) {
                                        detectDragGestures { change, drag ->
                                            change.consume()
                                            onMoveRect(rect.id, drag.x / pageWidthPx, drag.y / pageHeightPx)
                                        }
                                    }
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Remove mark",
                                    tint = Color(0xFF475569),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(1.dp)
                                        .size(16.dp)
                                        .background(Color.White.copy(alpha = 0.85f), CircleShape)
                                        .clickable { onDeleteRect(rect.id) }
                                )
                            }
                        }

                        // Editable Rich Text Overlay Annotations
                        pageAnnotations.forEach { ann ->
                            val isSelected = ann.id == selectedAnnotationId
                            val xPx = ann.xFraction * pageWidthPx
                            val yPx = ann.yFraction * pageHeightPx
                            val boxWidthDp = scaledWidth * ann.widthFraction
                            val font = EditorFont.fromKey(ann.fontKey)
                            val bgAlpha = (ann.backgroundColorArgb ushr 24) and 0xFFL
                            val textAlign = when (ann.alignment) {
                                EditorAlign.CENTER -> TextAlign.Center
                                EditorAlign.RIGHT -> TextAlign.End
                                EditorAlign.JUSTIFY -> TextAlign.Justify
                                EditorAlign.LEFT -> TextAlign.Start
                            }

                            Box(
                                modifier = Modifier
                                    .offset { IntOffset(xPx.roundToInt(), yPx.roundToInt()) }
                                    .width(boxWidthDp)
                                    .pointerInput(ann.id) {
                                        detectTapGestures(
                                            onTap = { onSelectAnnotation(ann.id) },
                                            onDoubleTap = {
                                                onSelectAnnotation(ann.id)
                                                onEditAnnotation(ann)
                                            }
                                        )
                                    }
                                    .pointerInput(ann.id, pageWidthPx, pageHeightPx) {
                                        detectDragGestures { change, drag ->
                                            change.consume()
                                            onSelectAnnotation(ann.id)
                                            onMoveAnnotation(ann.id, drag.x / pageWidthPx, drag.y / pageHeightPx)
                                        }
                                    }
                            ) {
                                Column {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(
                                                if (bgAlpha > 0L) colorLongToCompose(ann.backgroundColorArgb)
                                                else Color.Transparent,
                                                RoundedCornerShape(3.dp)
                                            )
                                            .border(
                                                width = if (isSelected) 2.dp else 1.dp,
                                                color = if (isSelected) Color(0xFF047857) else Color(0xFF047857).copy(alpha = 0.35f),
                                                shape = RoundedCornerShape(3.dp)
                                            )
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = ann.text,
                                            fontFamily = font.composeFamily(),
                                            fontSize = (ann.fontSizePt * (zoomPercent / 100f) * 0.9f).sp,
                                            color = colorLongToCompose(ann.textColorArgb),
                                            fontWeight = if (ann.isBold) FontWeight.Bold else FontWeight.Normal,
                                            fontStyle = if (ann.isItalic) FontStyle.Italic else FontStyle.Normal,
                                            textDecoration = if (ann.isUnderline) TextDecoration.Underline else TextDecoration.None,
                                            textAlign = textAlign,
                                            lineHeight = (ann.fontSizePt * 1.25f * (zoomPercent / 100f) * 0.9f).sp,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }

                                    if (isSelected) {
                                        Surface(
                                            modifier = Modifier.padding(top = 6.dp),
                                            color = Color.White,
                                            shape = RoundedCornerShape(10.dp),
                                            shadowElevation = 6.dp,
                                            border = BorderStroke(1.2.dp, Color(0xFFCBD5E1))
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                TextButton(
                                                    onClick = { onEditAnnotation(ann) },
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF065F46))
                                                ) {
                                                    Icon(Icons.Default.Edit, contentDescription = "Edit text", modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(5.dp))
                                                    Text("Edit text", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .width(1.dp)
                                                        .height(20.dp)
                                                        .background(Color(0xFFCBD5E1))
                                                )
                                                IconButton(onClick = { onDeleteAnnotation(ann.id) }) {
                                                    Icon(
                                                        Icons.Default.DeleteOutline,
                                                        contentDescription = "Delete text box",
                                                        tint = Color(0xFFB91C1C),
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
