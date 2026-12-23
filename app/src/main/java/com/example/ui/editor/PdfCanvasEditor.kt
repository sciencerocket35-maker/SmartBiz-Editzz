package com.example.ui.editor

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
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
import com.example.data.model.PdfDetectedLine
import com.example.data.model.PdfFindMatch
import com.example.data.model.PdfFormFieldOverlay
import com.example.data.model.PdfFormFieldType
import com.example.data.model.PdfLogicalPage
import com.example.data.model.PdfNormPoint
import com.example.data.model.PdfShapeKind
import com.example.data.model.PdfShapeOverlay
import com.example.data.model.PdfTextAnnotation
import com.example.data.model.PdfTool
import com.example.data.model.colorLongToCompose
import com.example.ui.theme.StudioEmerald
import com.example.util.PdfBoxTextExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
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

private fun rotateBitmapIfNeeded(src: Bitmap, deg: Int): Bitmap {
    val norm = ((deg % 360) + 360) % 360
    if (norm == 0) return src
    val m = Matrix().apply { postRotate(norm.toFloat()) }
    return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
}

@Composable
fun PdfCanvasEditor(
    pdfPath: String,
    formatState: DocumentFormatState,
    currentPage: Int,
    activeTool: PdfTool,
    selectedAnnotationId: String?,
    zoomPercent: Int,
    onZoomChange: (Int) -> Unit = {},
    showPageRail: Boolean,
    drawColorArgb: Long = 0xFF047857L,
    drawStrokeWidth: Float = 3f,
    activeFindMatch: PdfFindMatch? = null,
    onEnsureLogicalPages: (Int) -> Unit = {},
    onPageChange: (Int) -> Unit,
    onInsertBlankPage: () -> Unit = {},
    onRotatePage: (Int) -> Unit = {},
    onMovePage: (Int, Int) -> Unit = { _, _ -> },
    onDeletePage: (Int) -> Unit = {},
    onCloseSidebar: (() -> Unit)? = null,
    onSelectAnnotation: (String?) -> Unit,
    onTapDetectedLine: (PdfDetectedLine, String) -> Unit = { _, _ -> },
    onAddTextAt: (Float, Float) -> Unit,
    onAddRectAt: (Float, Float, Boolean) -> Unit,
    onAddFormFieldAt: (PdfFormFieldType, Float, Float) -> Unit = { _, _, _ -> },
    onMoveFormField: (String, Float, Float) -> Unit = { _, _, _ -> },
    onEditFormField: (PdfFormFieldOverlay) -> Unit = {},
    onToggleFormFieldChecked: (String) -> Unit = {},
    onDeleteFormField: (String) -> Unit = {},
    onMoveImage: (String, Float, Float) -> Unit = { _, _, _ -> },
    onResizeImage: (String, Float, Float) -> Unit = { _, _, _ -> },
    onRotateImage: (String) -> Unit = {},
    onDeleteImage: (String) -> Unit = {},
    onAddShape: (PdfShapeOverlay) -> Unit = {},
    onDeleteShape: (String) -> Unit = {},
    onMoveAnnotation: (String, Float, Float) -> Unit,
    onDeleteAnnotation: (String) -> Unit,
    onEditAnnotation: (PdfTextAnnotation) -> Unit,
    onToggleBoldAnnotation: (String) -> Unit = {},
    onStepSizeAnnotation: (String, Float) -> Unit = { _, _ -> },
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

    LaunchedEffect(holderState.pageCount, formatState.logicalPages.isEmpty()) {
        if (formatState.logicalPages.isEmpty()) {
            onEnsureLogicalPages(holderState.pageCount)
        }
    }

    val logicalPages: List<PdfLogicalPage> = remember(formatState.logicalPages, holderState.pageCount) {
        formatState.logicalPages.ifEmpty {
            (0 until holderState.pageCount).map { PdfLogicalPage(pageUid = "pg_$it", origPageIndex = it, rotationDeg = 0) }
        }
    }

    val safePage = currentPage.coerceIn(0, (logicalPages.size - 1).coerceAtLeast(0))
    val activeLp = logicalPages[safePage]
    val activePageUid = activeLp.pageUid

    var baseBitmap by remember(pdfPath, activeLp.origPageIndex, activeLp.pageUid) { mutableStateOf<Bitmap?>(null) }
    var detectedLines by remember(pdfPath, activeLp.origPageIndex, activeLp.rotationDeg) { mutableStateOf<List<PdfDetectedLine>>(emptyList()) }
    var selectedImageId by remember { mutableStateOf<String?>(null) }
    var draftShape by remember { mutableStateOf<PdfShapeOverlay?>(null) }

    LaunchedEffect(holderState, activeLp.origPageIndex, activeLp.rotationDeg) {
        val orig = activeLp.origPageIndex
        if (orig == null) {
            baseBitmap = Bitmap.createBitmap(800, 1131, Bitmap.Config.ARGB_8888).apply { eraseColor(AndroidColor.WHITE) }
            detectedLines = emptyList()
        } else {
            val raw = holderState.renderPage(orig, maxWidthPx = 1280)
            val rotated = raw?.let { rotateBitmapIfNeeded(it, activeLp.rotationDeg) }
            baseBitmap = rotated
            detectedLines = PdfBoxTextExtractor.extractLinesFromPage(pdfFile, orig, rotated)
        }
    }

    fun matchesCurrent(pUid: String, pIdx: Int): Boolean =
        if (pUid.isNotEmpty()) pUid == activePageUid else pIdx == safePage

    val pageAnnotations = remember(formatState.pdfAnnotations, activePageUid, safePage) {
        formatState.pdfAnnotations.filter { matchesCurrent(it.pageUid, it.pageIndex) }
    }
    val pageRects = remember(formatState.whiteoutRects, activePageUid, safePage) {
        formatState.whiteoutRects.filter { matchesCurrent(it.pageUid, it.pageIndex) }
    }
    val pageImages = remember(formatState.imageOverlays, activePageUid, safePage) {
        formatState.imageOverlays.filter { matchesCurrent(it.pageUid, it.pageIndex) }
    }
    val pageForms = remember(formatState.formFields, activePageUid, safePage) {
        formatState.formFields.filter { matchesCurrent(it.pageUid, it.pageIndex) }
    }
    val pageShapes = remember(formatState.shapes, activePageUid, safePage) {
        formatState.shapes.filter { matchesCurrent(it.pageUid, it.pageIndex) }
    }

    val isDrawTool = activeTool in setOf(
        PdfTool.DRAW_PENCIL, PdfTool.SHAPE_RECT, PdfTool.SHAPE_ELLIPSE, PdfTool.SHAPE_LINE
    )

    Row(modifier = modifier.fillMaxSize()) {
        // Sejda Page Management Sidebar (Insert Blank, Rotate, Reorder, Delete)
        if (showPageRail) {
            PdfPageSidebar(
                logicalPages = logicalPages,
                currentPageIndex = safePage,
                renderThumbnail = { origIdx -> holderState.renderPage(origIdx, maxWidthPx = 180) },
                onSelectPage = onPageChange,
                onInsertBlankPage = onInsertBlankPage,
                onRotatePage = onRotatePage,
                onMovePage = onMovePage,
                onDeletePage = onDeletePage,
                onClose = onCloseSidebar
            )
        }

        // Main Interactive PDF Viewport
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            // Compact Page Navigation & Tool Hint Bar
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 2.dp),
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
                            text = "Page ${safePage + 1} / ${logicalPages.size}",
                            style = MaterialTheme.typography.labelLarge
                        )
                        IconButton(
                            onClick = { if (safePage < logicalPages.lastIndex) onPageChange(safePage + 1) },
                            enabled = safePage < logicalPages.lastIndex,
                            modifier = Modifier.testTag("pdf_next_page")
                        ) {
                            Icon(Icons.Default.ChevronRight, contentDescription = "Next page")
                        }
                    }

                    Text(
                        text = when (activeTool) {
                            PdfTool.EDIT_TEXT -> "Tap any text line to edit inline"
                            PdfTool.ADD_TEXT -> "Tap page to place text box"
                            PdfTool.IMAGE -> "Pick an image to place on page"
                            PdfTool.WHITEOUT -> "Tap page to whiteout"
                            PdfTool.HIGHLIGHT -> "Tap page to highlight"
                            PdfTool.FORM_TEXT -> "Tap page to place fillable text field"
                            PdfTool.FORM_CHECKBOX -> "Tap page to place checkbox"
                            PdfTool.FORM_RADIO -> "Tap page to place radio button"
                            PdfTool.DRAW_PENCIL -> "Drag on page to draw freehand"
                            PdfTool.SHAPE_RECT -> "Drag to draw rectangle"
                            PdfTool.SHAPE_ELLIPSE -> "Drag to draw oval"
                            PdfTool.SHAPE_LINE -> "Drag to draw line"
                            PdfTool.SELECT -> "Drag items • Double-tap text to edit"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (activeTool == PdfTool.SELECT) MaterialTheme.colorScheme.onSurfaceVariant else StudioEmerald,
                        maxLines = 1
                    )
                }
            }

            // Scrollable Zoomable PDF Page Sheet (supports two-finger pinch zoom + single-finger pan)
            val currentZoom by rememberUpdatedState(zoomPercent)
            val currentOnZoomChange by rememberUpdatedState(onZoomChange)
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .imePadding()
                    .testTag("pdf_pinch_zoom_container")
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            var pinchZoom = currentZoom.toFloat()
                            do {
                                val event = awaitPointerEvent()
                                val pressedCount = event.changes.count { it.pressed }
                                if (pressedCount >= 2) {
                                    val zoomFactor = event.calculateZoom()
                                    if (zoomFactor != 1f && zoomFactor.isFinite()) {
                                        pinchZoom = (pinchZoom * zoomFactor).coerceIn(50f, 250f)
                                        currentOnZoomChange(pinchZoom.roundToInt())
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                    .verticalScroll(rememberScrollState(), enabled = !isDrawTool)
                    .horizontalScroll(rememberScrollState(), enabled = !isDrawTool)
                    .padding(12.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                val bmp = baseBitmap
                if (bmp == null) {
                    Box(modifier = Modifier.fillMaxWidth().height(420.dp), contentAlignment = Alignment.Center) {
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
                                    val xf = (offset.x / pageWidthPx).coerceIn(0f, 0.92f)
                                    val yf = (offset.y / pageHeightPx).coerceIn(0f, 0.94f)
                                    when (activeTool) {
                                        PdfTool.ADD_TEXT -> onAddTextAt(xf, yf)
                                        PdfTool.WHITEOUT -> onAddRectAt(xf, yf, false)
                                        PdfTool.HIGHLIGHT -> onAddRectAt(xf, yf, true)
                                        PdfTool.FORM_TEXT -> onAddFormFieldAt(PdfFormFieldType.TEXT, xf, yf)
                                        PdfTool.FORM_CHECKBOX -> onAddFormFieldAt(PdfFormFieldType.CHECKBOX, xf, yf)
                                        PdfTool.FORM_RADIO -> onAddFormFieldAt(PdfFormFieldType.RADIO, xf, yf)
                                        else -> {
                                            onSelectAnnotation(null)
                                            selectedImageId = null
                                        }
                                    }
                                }
                            }
                            .pointerInput(activeTool, drawColorArgb, drawStrokeWidth, activePageUid, safePage, pageWidthPx, pageHeightPx) {
                                if (!isDrawTool) return@pointerInput
                                val kind = when (activeTool) {
                                    PdfTool.SHAPE_RECT -> PdfShapeKind.RECT
                                    PdfTool.SHAPE_ELLIPSE -> PdfShapeKind.ELLIPSE
                                    PdfTool.SHAPE_LINE -> PdfShapeKind.LINE
                                    else -> PdfShapeKind.PENCIL
                                }
                                detectDragGestures(
                                    onDragStart = { start ->
                                        val nx = (start.x / pageWidthPx).coerceIn(0f, 1f)
                                        val ny = (start.y / pageHeightPx).coerceIn(0f, 1f)
                                        draftShape = PdfShapeOverlay(
                                            id = UUID.randomUUID().toString(),
                                            pageUid = activePageUid,
                                            pageIndex = safePage,
                                            kind = kind,
                                            colorArgb = drawColorArgb,
                                            strokeWidth = drawStrokeWidth,
                                            x1 = nx, y1 = ny, x2 = nx, y2 = ny,
                                            points = listOf(PdfNormPoint(nx, ny))
                                        )
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val nx = (change.position.x / pageWidthPx).coerceIn(0f, 1f)
                                        val ny = (change.position.y / pageHeightPx).coerceIn(0f, 1f)
                                        draftShape = draftShape?.let { d ->
                                            if (d.kind == PdfShapeKind.PENCIL) d.copy(points = d.points + PdfNormPoint(nx, ny))
                                            else d.copy(x2 = nx, y2 = ny)
                                        }
                                    },
                                    onDragEnd = {
                                        draftShape?.let { onAddShape(it) }
                                        draftShape = null
                                    },
                                    onDragCancel = { draftShape = null }
                                )
                            }
                    ) {
                        // Rendered Original or Blank PDF Page
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "PDF Page ${safePage + 1}",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.FillBounds
                        )

                        // Detected PDF Text Line Hitboxes (Sejda inline click-to-edit)
                        if (activeTool == PdfTool.EDIT_TEXT && activeLp.rotationDeg == 0) {
                            detectedLines.forEach { line ->
                                val lx = line.xFraction * pageWidthPx
                                val ly = line.yFraction * pageHeightPx
                                val lw = scaledWidth * line.widthFraction
                                val lh = (scaledHeight * line.heightFraction).coerceAtLeast(16.dp)
                                Box(
                                    modifier = Modifier
                                        .offset { IntOffset(lx.roundToInt(), ly.roundToInt()) }
                                        .width(lw)
                                        .height(lh)
                                        .border(0.6.dp, StudioEmerald.copy(alpha = 0.22f), RoundedCornerShape(2.dp))
                                        .pointerInput(line, activePageUid) {
                                            detectTapGestures(
                                                onTap = { onTapDetectedLine(line, activePageUid) },
                                                onDoubleTap = { onTapDetectedLine(line, activePageUid) }
                                            )
                                        }
                                )
                            }
                        }

                        // Pulsing Find & Replace Match Highlight
                        if (activeFindMatch != null && activeFindMatch.logicalPageIndex == safePage) {
                            val transition = rememberInfiniteTransition(label = "find_pulse")
                            val pulseAlpha by transition.animateFloat(
                                initialValue = 0.22f,
                                targetValue = 0.52f,
                                animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
                                label = "find_pulse_alpha"
                            )
                            val l = activeFindMatch.line
                            Box(
                                modifier = Modifier
                                    .offset {
                                        IntOffset((l.xFraction * pageWidthPx).roundToInt(), (l.yFraction * pageHeightPx).roundToInt())
                                    }
                                    .width(scaledWidth * l.widthFraction)
                                    .height((scaledHeight * l.heightFraction).coerceAtLeast(18.dp))
                                    .background(Color(0xFFFACC15).copy(alpha = pulseAlpha), RoundedCornerShape(3.dp))
                                    .border(1.5.dp, Color(0xFFD97706), RoundedCornerShape(3.dp))
                            )
                        }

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
                                        colorLongToCompose(rect.colorArgb).copy(alpha = if (rect.isHighlighter) 0.38f else 1f)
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

                        // Vector Freehand Pencil & Shapes Layer
                        PdfShapesCanvasLayer(shapes = pageShapes, draftShape = draftShape)

                        // Quick Delete Badges for shapes (shown in Select mode)
                        if (activeTool == PdfTool.SELECT) {
                            pageShapes.forEach { shape ->
                                val anchorX = if (shape.kind == PdfShapeKind.PENCIL) shape.points.firstOrNull()?.x ?: shape.x1 else shape.x2
                                val anchorY = if (shape.kind == PdfShapeKind.PENCIL) shape.points.firstOrNull()?.y ?: shape.y1 else shape.y1
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Delete drawing",
                                    tint = Color.White,
                                    modifier = Modifier
                                        .offset { IntOffset((anchorX * pageWidthPx).roundToInt(), (anchorY * pageHeightPx).roundToInt()) }
                                        .size(18.dp)
                                        .background(Color(0xFFB91C1C).copy(alpha = 0.85f), CircleShape)
                                        .clickable { onDeleteShape(shape.id) }
                                )
                            }
                        }

                        // Image Overlays
                        pageImages.forEach { img ->
                            PdfImageOverlayWidget(
                                overlay = img,
                                pageWidthPx = pageWidthPx,
                                pageHeightPx = pageHeightPx,
                                scaledWidth = scaledWidth,
                                scaledHeight = scaledHeight,
                                isSelected = selectedImageId == img.id,
                                onSelect = {
                                    selectedImageId = img.id
                                    onSelectAnnotation(null)
                                },
                                onMove = { dx, dy -> onMoveImage(img.id, dx, dy) },
                                onResize = { dw, dh -> onResizeImage(img.id, dw, dh) },
                                onRotate = { onRotateImage(img.id) },
                                onDelete = {
                                    onDeleteImage(img.id)
                                    selectedImageId = null
                                }
                            )
                        }

                        // Fillable AcroForm Field Overlays
                        pageForms.forEach { field ->
                            PdfFormFieldWidget(
                                field = field,
                                pageWidthPx = pageWidthPx,
                                pageHeightPx = pageHeightPx,
                                scaledWidth = scaledWidth,
                                scaledHeight = scaledHeight,
                                onMove = { dx, dy -> onMoveFormField(field.id, dx, dy) },
                                onEdit = { onEditFormField(field) },
                                onToggleChecked = { onToggleFormFieldChecked(field.id) },
                                onDelete = { onDeleteFormField(field.id) }
                            )
                        }

                        // Editable Rich Text Overlay Annotations (including bg-matched inline replacements)
                        pageAnnotations.forEach { ann ->
                            val isSelected = ann.id == selectedAnnotationId
                            val xPx = ann.xFraction * pageWidthPx
                            val yPx = ann.yFraction * pageHeightPx
                            val maxCellWFrac = ann.cellRightFraction?.let { cr ->
                                if (cr > ann.xFraction) (cr - ann.xFraction).coerceAtLeast(0.015f) else null
                            }
                            val clampedWFrac = if (ann.isReplace && maxCellWFrac != null) {
                                ann.widthFraction.coerceAtMost(maxCellWFrac)
                            } else ann.widthFraction
                            val boxWidthDp = scaledWidth * clampedWFrac
                            val minHeightDp = if (ann.heightFraction > 0f) scaledHeight * ann.heightFraction else 0.dp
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
                                            onTap = {
                                                onSelectAnnotation(ann.id)
                                                selectedImageId = null
                                            },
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
                                            .heightIn(min = minHeightDp)
                                            .background(
                                                if (bgAlpha > 0L) colorLongToCompose(ann.backgroundColorArgb) else Color.Transparent,
                                                RoundedCornerShape(if (ann.isReplace) 0.dp else 2.dp)
                                            )
                                            .border(
                                                width = if (isSelected) 1.5.dp else if (ann.isReplace) 0.dp else 1.dp,
                                                color = if (isSelected) StudioEmerald else StudioEmerald.copy(alpha = 0.35f),
                                                shape = RoundedCornerShape(if (ann.isReplace) 0.dp else 2.dp)
                                            )
                                            .padding(horizontal = if (ann.isReplace) 0.dp else 4.dp, vertical = if (ann.isReplace) 0.dp else 2.dp),
                                        contentAlignment = Alignment.CenterStart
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
                                            lineHeight = (ann.fontSizePt * (if (ann.isReplace) 1.08f else 1.24f) * (zoomPercent / 100f) * 0.9f).sp,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }

                                    if (isSelected) {
                                        Surface(
                                            modifier = Modifier
                                                .align(if (ann.xFraction > 0.50f) Alignment.End else Alignment.Start)
                                                .padding(top = 6.dp),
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
                                                    modifier = Modifier.heightIn(min = 48.dp),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF065F46))
                                                ) {
                                                    Icon(Icons.Default.Edit, contentDescription = "Edit text", modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Edit", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                                }
                                                Box(Modifier.width(1.dp).height(20.dp).background(Color(0xFFCBD5E1)))
                                                TextButton(
                                                    onClick = { onToggleBoldAnnotation(ann.id) },
                                                    modifier = Modifier.heightIn(min = 48.dp),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                                    colors = ButtonDefaults.textButtonColors(
                                                        contentColor = if (ann.isBold) StudioEmerald else Color(0xFF334155)
                                                    )
                                                ) {
                                                    Text("B", fontSize = 14.sp, fontWeight = if (ann.isBold) FontWeight.ExtraBold else FontWeight.Medium)
                                                }
                                                TextButton(
                                                    onClick = { onStepSizeAnnotation(ann.id, -1f) },
                                                    modifier = Modifier.heightIn(min = 48.dp),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF334155))
                                                ) {
                                                    Text("A-", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                                }
                                                TextButton(
                                                    onClick = { onStepSizeAnnotation(ann.id, 1f) },
                                                    modifier = Modifier.heightIn(min = 48.dp),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF334155))
                                                ) {
                                                    Text("A+", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                                }
                                                Box(Modifier.width(1.dp).height(20.dp).background(Color(0xFFCBD5E1)))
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
