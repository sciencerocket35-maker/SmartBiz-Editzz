package com.example.ui.editor

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DocumentFormatState
import com.example.data.model.EditorAlign
import com.example.data.model.EditorFont
import com.example.data.model.EditorMode
import com.example.data.model.EditorPalette
import com.example.data.model.ExportFormat
import com.example.data.model.PdfFindMatch
import com.example.data.model.PdfFormFieldOverlay
import com.example.data.model.PdfFormFieldType
import com.example.data.model.PdfTextAnnotation
import com.example.data.model.PdfTool
import com.example.data.model.colorLongToCompose
import com.example.ui.components.GuidedFlowStrip
import com.example.ui.components.StudioFlowStep
import com.example.ui.theme.LightOutline
import com.example.ui.theme.LightOutlineSubtle
import com.example.ui.theme.LightTextMuted
import com.example.ui.theme.LightTextPrimary
import com.example.ui.theme.LightTextSecondary
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioEmeraldBg
import com.example.ui.theme.StudioEmeraldDark
import com.example.ui.viewmodel.Screen
import com.example.ui.viewmodel.SmartBizViewModel
import com.example.util.DocumentExportManager
import com.example.util.RichTextHelper
import com.example.util.RichTextVisualTransformation
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun DocumentEditorScreen(viewModel: SmartBizViewModel) {
    val context = LocalContext.current
    val document by viewModel.selectedDocument.collectAsState()
    val editorTitle by viewModel.editorTitle.collectAsState()
    val editorValue by viewModel.editorValue.collectAsState()
    val formatState by viewModel.formatState.collectAsState()
    val editorMode by viewModel.editorMode.collectAsState()
    val activePdfTool by viewModel.activePdfTool.collectAsState()
    val selectedAnnotationId by viewModel.selectedAnnotationId.collectAsState()
    val currentPdfPage by viewModel.currentPdfPage.collectAsState()
    val zoomPercent by viewModel.zoomPercent.collectAsState()
    val hasUnsavedChanges by viewModel.hasUnsavedChanges.collectAsState()
    val canUndo by viewModel.canUndo.collectAsState()
    val canRedo by viewModel.canRedo.collectAsState()

    val findQuery by viewModel.findQuery.collectAsState()
    val replaceQuery by viewModel.replaceQuery.collectAsState()
    val matchCase by viewModel.matchCase.collectAsState()
    val drawColorArgb by viewModel.pdfDrawColorArgb.collectAsState()
    val drawStrokeWidth by viewModel.pdfDrawStrokeWidth.collectAsState()
    val pdfFindMatches by viewModel.pdfFindMatches.collectAsState()
    val pdfFindActiveIdx by viewModel.pdfFindActiveIdx.collectAsState()
    val isScanningPdfMatches by viewModel.isScanningPdfMatches.collectAsState()

    val isProcessing by viewModel.isProcessingEdit.collectAsState()
    val isExporting by viewModel.isExporting.collectAsState()
    val lastExported by viewModel.lastExportedFile.collectAsState()
    val notification by viewModel.editorNotification.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val hasRealPdf = remember(document?.sourceFilePath) {
        val p = document?.sourceFilePath
        !p.isNullOrBlank() && File(p).exists()
    }
    val selectedAnnotation = remember(formatState.pdfAnnotations, selectedAnnotationId) {
        formatState.pdfAnnotations.firstOrNull { it.id == selectedAnnotationId }
    }
    val activeFindMatch: PdfFindMatch? = remember(pdfFindMatches, pdfFindActiveIdx) {
        pdfFindMatches.getOrNull(pdfFindActiveIdx)
    }

    // Dialog & Inspector States
    var showTextColorDialog by remember { mutableStateOf(false) }
    var showHighlightDialog by remember { mutableStateOf(false) }
    var showLayoutDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var editingAnnotation by remember { mutableStateOf<PdfTextAnnotation?>(null) }
    var editingFormField by remember { mutableStateOf<PdfFormFieldOverlay?>(null) }
    var showInspector by remember { mutableStateOf(false) }
    var showMobilePagesSidebar by remember { mutableStateOf(false) }
    var inspectorTab by remember { mutableIntStateOf(0) } // 0 = Find & Replace, 1 = AI Studio
    var pendingSaveAsFormat by remember { mutableStateOf(ExportFormat.PDF) }
    val isWideState = remember { mutableStateOf(false) }

    val saveAsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        uri?.let { viewModel.exportToSelectedUri(context, it, pendingSaveAsFormat) }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.addImageOverlayFromUri(context, uri)
        } else {
            viewModel.setActivePdfTool(PdfTool.SELECT)
        }
    }

    val handleSelectPdfTool: (PdfTool) -> Unit = { tool ->
        if (tool == PdfTool.IMAGE) {
            viewModel.setActivePdfTool(PdfTool.IMAGE)
            imagePickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } else {
            viewModel.setActivePdfTool(tool)
        }
    }

    LaunchedEffect(notification) {
        notification?.let { msg ->
            scope.launch {
                val res = snackbarHostState.showSnackbar(
                    message = msg,
                    actionLabel = if (msg.startsWith("Downloaded") || msg.startsWith("Saved '")) "Open" else null,
                    duration = SnackbarDuration.Short
                )
                if (res == SnackbarResult.ActionPerformed && lastExported != null) {
                    viewModel.openLastExport(context)
                }
                viewModel.clearEditorNotification()
            }
        }
    }

    BackHandler {
        viewModel.navigateTo(Screen.Dashboard)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && (event.isCtrlPressed || event.isMetaPressed)) {
                    when (event.key) {
                        Key.Z -> {
                            if (event.isShiftPressed) viewModel.redo() else viewModel.undo()
                            true
                        }
                        Key.Y -> { viewModel.redo(); true }
                        Key.S -> { viewModel.saveDocumentChanges(); true }
                        Key.B -> { viewModel.toggleBold(); true }
                        Key.I -> { viewModel.toggleItalic(); true }
                        Key.U -> { viewModel.toggleUnderline(); true }
                        Key.F -> { showInspector = true; inspectorTab = 0; true }
                        Key.D, Key.P -> { showExportDialog = true; true }
                        else -> false
                    }
                } else false
            }
    ) {
        val isWide = maxWidth >= 840.dp
        isWideState.value = isWide

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                EditorTopBar(
                    title = editorTitle,
                    hasUnsavedChanges = hasUnsavedChanges,
                    canUndo = canUndo,
                    canRedo = canRedo,
                    hasRealPdf = hasRealPdf,
                    editorMode = editorMode,
                    zoomPercent = zoomPercent,
                    isWide = isWide,
                    showInspector = showInspector,
                    onBack = { viewModel.navigateTo(Screen.Dashboard) },
                    onRenameClick = { showRenameDialog = true },
                    onUndo = { viewModel.undo() },
                    onRedo = { viewModel.redo() },
                    onModeChange = { viewModel.setEditorMode(it) },
                    onZoomChange = { viewModel.setZoomPercent(it) },
                    onToggleInspector = { showInspector = !showInspector },
                    onSave = { viewModel.saveDocumentChanges() },
                    onDownloadClick = { showExportDialog = true }
                )
            },
            bottomBar = {
                // On mobile/compact screens, dock the formatting ribbon smoothly above keyboard & nav bar
                if (!isWide) {
                    Surface(
                        color = Color.White,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .imePadding()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ProFormattingRibbon(
                            formatState = formatState,
                            editorMode = editorMode,
                            activePdfTool = activePdfTool,
                            selectedAnnotation = selectedAnnotation,
                            hasTextSelection = editorValue.selection.max > editorValue.selection.min,
                            isCompact = true,
                            onSelectFont = { viewModel.applyFont(it) },
                            onStepFontSize = { viewModel.stepFontSize(it) },
                            onSelectFontSize = { viewModel.applyFontSize(it) },
                            onToggleBold = { viewModel.toggleBold() },
                            onToggleItalic = { viewModel.toggleItalic() },
                            onToggleUnderline = { viewModel.toggleUnderline() },
                            onToggleStrikethrough = { viewModel.toggleStrikethrough() },
                            onSelectAlignment = { viewModel.applyAlignment(it) },
                            onOpenTextColorPicker = { showTextColorDialog = true },
                            onOpenHighlightPicker = { showHighlightDialog = true },
                            onOpenLayoutTools = { showLayoutDialog = true },
                            onToggleBulletList = { viewModel.runTextTransform("Bullet list") { RichTextHelper.toBulletList(it) } },
                            onToggleNumberedList = { viewModel.runTextTransform("Numbered list") { RichTextHelper.toNumberedList(it) } },
                            onClearFormatting = { viewModel.clearFormatting() },
                            onSelectPdfTool = handleSelectPdfTool,
                            hasRealPdf = hasRealPdf,
                            onSwitchMode = { viewModel.setEditorMode(it) },
                            drawColorArgb = drawColorArgb,
                            drawStrokeWidth = drawStrokeWidth,
                            onDrawColorChange = { viewModel.setPdfDrawColor(it) },
                            onDrawStrokeWidthChange = { viewModel.setPdfDrawStrokeWidth(it) },
                            onTogglePagesSidebar = { showMobilePagesSidebar = !showMobilePagesSidebar }
                        )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // Guided 3-Step Flow Strip: 1. Upload -> 2. Edit -> 3. Download
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White)
                        .padding(horizontal = if (isWide) 20.dp else 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    GuidedFlowStrip(
                        activeStep = if (showExportDialog) StudioFlowStep.DOWNLOAD else StudioFlowStep.EDIT,
                        onStepClick = { step ->
                            when (step) {
                                StudioFlowStep.UPLOAD -> viewModel.navigateTo(Screen.Dashboard)
                                StudioFlowStep.EDIT -> showExportDialog = false
                                StudioFlowStep.DOWNLOAD -> showExportDialog = true
                            }
                        },
                        modifier = Modifier.widthIn(max = 720.dp)
                    )
                }
                HorizontalDivider(color = LightOutlineSubtle)

                // On desktop/laptop/tablet, show the crisp Sejda ribbon directly below the flow strip
                if (isWide) {
                    ProFormattingRibbon(
                        formatState = formatState,
                        editorMode = editorMode,
                        activePdfTool = activePdfTool,
                        selectedAnnotation = selectedAnnotation,
                        hasTextSelection = editorValue.selection.max > editorValue.selection.min,
                        isCompact = false,
                        onSelectFont = { viewModel.applyFont(it) },
                        onStepFontSize = { viewModel.stepFontSize(it) },
                        onSelectFontSize = { viewModel.applyFontSize(it) },
                        onToggleBold = { viewModel.toggleBold() },
                        onToggleItalic = { viewModel.toggleItalic() },
                        onToggleUnderline = { viewModel.toggleUnderline() },
                        onToggleStrikethrough = { viewModel.toggleStrikethrough() },
                        onSelectAlignment = { viewModel.applyAlignment(it) },
                        onOpenTextColorPicker = { showTextColorDialog = true },
                        onOpenHighlightPicker = { showHighlightDialog = true },
                        onOpenLayoutTools = { showLayoutDialog = true },
                        onToggleBulletList = { viewModel.runTextTransform("Bullet list") { RichTextHelper.toBulletList(it) } },
                        onToggleNumberedList = { viewModel.runTextTransform("Numbered list") { RichTextHelper.toNumberedList(it) } },
                        onClearFormatting = { viewModel.clearFormatting() },
                        onSelectPdfTool = handleSelectPdfTool,
                        drawColorArgb = drawColorArgb,
                        drawStrokeWidth = drawStrokeWidth,
                        onDrawColorChange = { viewModel.setPdfDrawColor(it) },
                        onDrawStrokeWidthChange = { viewModel.setPdfDrawStrokeWidth(it) }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }

                // Main Studio Workspace (Center Canvas + Optional Right Inspector on wide screens)
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        if (editorMode == EditorMode.PDF_CANVAS && hasRealPdf) {
                            PdfCanvasEditor(
                                pdfPath = document?.sourceFilePath.orEmpty(),
                                formatState = formatState,
                                currentPage = currentPdfPage,
                                activeTool = activePdfTool,
                                selectedAnnotationId = selectedAnnotationId,
                                zoomPercent = zoomPercent,
                                onZoomChange = { viewModel.setZoomPercent(it) },
                                showPageRail = isWide || showMobilePagesSidebar,
                                drawColorArgb = drawColorArgb,
                                drawStrokeWidth = drawStrokeWidth,
                                activeFindMatch = activeFindMatch,
                                onEnsureLogicalPages = { count -> viewModel.ensureLogicalPages(count) },
                                onPageChange = { viewModel.setCurrentPdfPage(it) },
                                onInsertBlankPage = { viewModel.insertBlankPdfPage() },
                                onRotatePage = { idx -> viewModel.rotatePdfPage(idx) },
                                onMovePage = { from, to -> viewModel.movePdfPage(from, to) },
                                onDeletePage = { idx -> viewModel.deletePdfPage(idx) },
                                onCloseSidebar = if (!isWide) { { showMobilePagesSidebar = false } } else null,
                                onSelectAnnotation = { viewModel.selectAnnotation(it) },
                                onTapDetectedLine = { line, pUid ->
                                    editingAnnotation = viewModel.openOrCreateReplaceAnnotation(line, pUid)
                                },
                                onAddTextAt = { x, y -> viewModel.addPdfTextAnnotation(x, y) },
                                onAddRectAt = { x, y, hl -> viewModel.addWhiteoutOrHighlight(x, y, hl) },
                                onAddFormFieldAt = { type, x, y -> viewModel.addFormFieldAt(type, x, y) },
                                onMoveFormField = { id, dx, dy -> viewModel.moveFormField(id, dx, dy) },
                                onEditFormField = { fld -> editingFormField = fld },
                                onToggleFormFieldChecked = { id ->
                                    viewModel.updateFormField(id) { f -> f.copy(checked = !f.checked) }
                                },
                                onDeleteFormField = { id -> viewModel.deleteFormField(id) },
                                onMoveImage = { id, dx, dy -> viewModel.moveImageOverlay(id, dx, dy) },
                                onResizeImage = { id, dw, dh -> viewModel.resizeImageOverlay(id, dw, dh) },
                                onRotateImage = { id -> viewModel.rotateImageOverlay(id) },
                                onDeleteImage = { id -> viewModel.deleteImageOverlay(id) },
                                onAddShape = { shape -> viewModel.addShapeOverlay(shape) },
                                onDeleteShape = { id -> viewModel.deleteShapeOverlay(id) },
                                onMoveAnnotation = { id, dx, dy ->
                                    viewModel.updateAnnotationById(id, recordHistory = false) { a ->
                                        a.copy(
                                            xFraction = (a.xFraction + dx).coerceIn(0f, 1f - a.widthFraction),
                                            yFraction = (a.yFraction + dy).coerceIn(0f, 0.94f)
                                        )
                                    }
                                },
                                onDeleteAnnotation = { viewModel.deleteAnnotation(it) },
                                onEditAnnotation = { editingAnnotation = it },
                                onToggleBoldAnnotation = { id ->
                                    viewModel.updateAnnotationById(id, recordHistory = true) { a -> a.copy(isBold = !a.isBold) }
                                },
                                onStepSizeAnnotation = { id, delta ->
                                    viewModel.updateAnnotationById(id, recordHistory = true) { a ->
                                        a.copy(fontSizePt = (a.fontSizePt + delta).coerceIn(8f, 48f))
                                    }
                                },
                                onMoveRect = { id, dx, dy -> viewModel.moveWhiteoutRect(id, dx, dy) },
                                onDeleteRect = { viewModel.deleteWhiteoutRect(it) }
                            )
                        } else {
                            ProTextPaperCanvas(
                                editorValue = editorValue,
                                formatState = formatState,
                                zoomPercent = zoomPercent,
                                isWide = isWide,
                                onValueChange = { viewModel.onEditorValueChange(it) }
                            )
                        }

                        // Processing Overlay for AI Edits
                        if (isProcessing) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.28f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 6.dp
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                                        Text("Polishing document with AI…", style = MaterialTheme.typography.titleSmall)
                                    }
                                }
                            }
                        }

                        // Floating Bottom "Apply & Download" Deep Emerald Pill on wide screens
                        if (isWide) {
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 20.dp)
                                    .clip(RoundedCornerShape(50)),
                                shape = RoundedCornerShape(50),
                                color = StudioEmerald,
                                shadowElevation = 10.dp
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clickable { showExportDialog = true }
                                        .padding(horizontal = 28.dp, vertical = 15.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Download,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(21.dp)
                                    )
                                    Text(
                                        text = "Apply & Download PDF",
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            }
                        }
                    }

                    // Desktop/Laptop Collapsible Right Inspector Panel
                    AnimatedVisibility(visible = isWide && showInspector) {
                        Surface(
                            modifier = Modifier
                                .width(320.dp)
                                .fillMaxHeight(),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            EditorInspectorContent(
                                activeTab = inspectorTab,
                                onTabChange = { inspectorTab = it },
                                isPdfMode = editorMode == EditorMode.PDF_CANVAS && hasRealPdf,
                                findQuery = findQuery,
                                replaceQuery = replaceQuery,
                                matchCase = matchCase,
                                matchCount = if (editorMode == EditorMode.PDF_CANVAS && hasRealPdf) pdfFindMatches.size else viewModel.countFindMatches(),
                                activePdfMatchIdx = pdfFindActiveIdx,
                                isScanningPdf = isScanningPdfMatches,
                                onFindChange = { viewModel.updateEditorFind(it) },
                                onReplaceChange = { viewModel.updateEditorReplace(it) },
                                onToggleMatchCase = { viewModel.toggleMatchCase() },
                                onScanPdf = {
                                    document?.sourceFilePath?.let { p ->
                                        val f = File(p)
                                        if (f.exists()) viewModel.scanPdfFindMatches(f)
                                    }
                                },
                                onPrevPdfMatch = { viewModel.prevPdfFindMatch() },
                                onNextPdfMatch = { viewModel.nextPdfFindMatch() },
                                onReplaceOnePdfMatch = { viewModel.replaceActivePdfMatch() },
                                onReplaceAll = {
                                    if (editorMode == EditorMode.PDF_CANVAS && hasRealPdf) viewModel.replaceAllPdfMatches()
                                    else viewModel.performManualReplaceAll()
                                },
                                onRunAiAction = { viewModel.performAIAction(it) },
                                onClose = { showInspector = false }
                            )
                        }
                    }
                }

                // Subtle Desktop Status Bar (word count, page size, font info)
                if (isWide) {
                    val liveBytes = remember(document, editorValue.text) {
                        document?.sourceFilePath?.let { p -> File(p).takeIf { it.exists() }?.length() }
                            ?: editorValue.text.toByteArray(Charsets.UTF_8).size.toLong()
                    }
                    EditorStatusBar(
                        text = editorValue.text,
                        formatState = formatState,
                        hasUnsavedChanges = hasUnsavedChanges,
                        sizeLabel = viewModel.formatBytes(liveBytes)
                    )
                }
            }
        }
    }

    // Dialogs
    if (showTextColorDialog) {
        val currentColor = selectedAnnotation?.textColorArgb ?: formatState.textColorArgb
        ColorPickerDialog(
            title = "Text Color",
            swatches = EditorPalette.textColors,
            currentArgb = currentColor,
            onSelect = { viewModel.applyTextColor(it) },
            onDismiss = { showTextColorDialog = false }
        )
    }

    if (showHighlightDialog) {
        val currentHighlight = selectedAnnotation?.backgroundColorArgb ?: formatState.highlightColorArgb
        ColorPickerDialog(
            title = if (editorMode == EditorMode.PDF_CANVAS) "Text Box Fill Color" else "Highlight Color",
            swatches = EditorPalette.highlightColors,
            currentArgb = currentHighlight,
            onSelect = { viewModel.applyHighlightColor(it) },
            onDismiss = { showHighlightDialog = false }
        )
    }

    if (showLayoutDialog) {
        LayoutAndTextToolsDialog(
            formatState = formatState,
            onUpdateLineSpacing = { viewModel.updateLineSpacing(it) },
            onUpdateLetterSpacing = { viewModel.updateLetterSpacing(it) },
            onUpdateMargin = { viewModel.updatePageMargin(it) },
            onUpdatePageSize = { viewModel.updatePageSize(it) },
            onUpdatePaperColor = { viewModel.updatePaperColor(it) },
            onUpdateHeaderFooter = { h, f, p -> viewModel.updateHeaderFooter(h, f, p) },
            onTransformText = { label, fn -> viewModel.runTextTransform(label, fn) },
            onInsertSnippet = { viewModel.insertAtCursor(it) },
            onDismiss = { showLayoutDialog = false }
        )
    }

    if (showExportDialog) {
        ExportDownloadDialog(
            fileName = editorTitle,
            isExporting = isExporting,
            lastExported = lastExported,
            isPdfCanvasMode = editorMode == EditorMode.PDF_CANVAS && hasRealPdf,
            onQuickDownload = { fmt ->
                viewModel.downloadDirectly(context, fmt)
            },
            onSaveAsPicker = { fmt ->
                pendingSaveAsFormat = fmt
                val suggested = DocumentExportManager.buildExportFileName(editorTitle, fmt)
                saveAsLauncher.launch(suggested)
                showExportDialog = false
            },
            onShare = { fmt ->
                viewModel.shareExportedDocument(context, fmt)
            },
            onOpenLastExport = {
                viewModel.openLastExport(context)
            },
            onDismiss = { showExportDialog = false }
        )
    }

    if (showRenameDialog) {
        var draftTitle by remember(editorTitle) { mutableStateOf(editorTitle) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename Document") },
            text = {
                OutlinedTextField(
                    value = draftTitle,
                    onValueChange = { draftTitle = it },
                    label = { Text("File name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("rename_doc_input"),
                    shape = RoundedCornerShape(10.dp)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateEditorTitle(draftTitle.trim().ifEmpty { "Untitled Document.pdf" })
                        viewModel.saveDocumentChanges(silent = true)
                        showRenameDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }

    editingAnnotation?.let { ann ->
        EditPdfAnnotationDialog(
            annotation = ann,
            onSave = { newText, newWidth ->
                viewModel.updateAnnotationById(ann.id, recordHistory = true) {
                    it.copy(text = newText, widthFraction = newWidth)
                }
            },
            onDelete = { viewModel.deleteAnnotation(ann.id) },
            onDismiss = { editingAnnotation = null }
        )
    }

    editingFormField?.let { fld ->
        var draftName by remember(fld.id) { mutableStateOf(fld.fieldName) }
        var draftValue by remember(fld.id) { mutableStateOf(fld.value) }
        var draftGroup by remember(fld.id) { mutableStateOf(fld.groupName) }
        AlertDialog(
            onDismissRequest = { editingFormField = null },
            title = { Text("Edit ${fld.type.label}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draftName,
                        onValueChange = { draftName = it },
                        label = { Text("Field name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (fld.type == PdfFormFieldType.TEXT) {
                        OutlinedTextField(
                            value = draftValue,
                            onValueChange = { draftValue = it },
                            label = { Text("Default value") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else if (fld.type == PdfFormFieldType.RADIO) {
                        OutlinedTextField(
                            value = draftGroup,
                            onValueChange = { draftGroup = it },
                            label = { Text("Radio group name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateFormField(fld.id) { cur ->
                            cur.copy(
                                fieldName = draftName.trim().ifBlank { cur.fieldName },
                                value = draftValue,
                                groupName = draftGroup.trim().ifBlank { cur.groupName }
                            )
                        }
                        editingFormField = null
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        viewModel.deleteFormField(fld.id)
                        editingFormField = null
                    }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                    TextButton(onClick = { editingFormField = null }) { Text("Cancel") }
                }
            }
        )
    }

    if (showInspector && !isWideState.value) {
        MobileInspectorHelperDialog(
            activeTab = inspectorTab,
            onTabChange = { inspectorTab = it },
            isPdfMode = editorMode == EditorMode.PDF_CANVAS && hasRealPdf,
            findQuery = findQuery,
            replaceQuery = replaceQuery,
            matchCase = matchCase,
            matchCount = if (editorMode == EditorMode.PDF_CANVAS && hasRealPdf) pdfFindMatches.size else viewModel.countFindMatches(),
            activePdfMatchIdx = pdfFindActiveIdx,
            isScanningPdf = isScanningPdfMatches,
            onFindChange = { viewModel.updateEditorFind(it) },
            onReplaceChange = { viewModel.updateEditorReplace(it) },
            onToggleMatchCase = { viewModel.toggleMatchCase() },
            onScanPdf = {
                document?.sourceFilePath?.let { p ->
                    val f = File(p)
                    if (f.exists()) viewModel.scanPdfFindMatches(f)
                }
            },
            onPrevPdfMatch = { viewModel.prevPdfFindMatch() },
            onNextPdfMatch = { viewModel.nextPdfFindMatch() },
            onReplaceOnePdfMatch = { viewModel.replaceActivePdfMatch() },
            onReplaceAll = {
                if (editorMode == EditorMode.PDF_CANVAS && hasRealPdf) viewModel.replaceAllPdfMatches()
                else viewModel.performManualReplaceAll()
            },
            onRunAiAction = { viewModel.performAIAction(it); showInspector = false },
            onDismiss = { showInspector = false }
        )
    }
}

@Composable
private fun EditorTopBar(
    title: String,
    hasUnsavedChanges: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    hasRealPdf: Boolean,
    editorMode: EditorMode,
    zoomPercent: Int,
    isWide: Boolean,
    showInspector: Boolean,
    onBack: () -> Unit,
    onRenameClick: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onModeChange: (EditorMode) -> Unit,
    onZoomChange: (Int) -> Unit,
    onToggleInspector: () -> Unit,
    onSave: () -> Unit,
    onDownloadClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("editor_back_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to dashboard",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onRenameClick() }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (hasUnsavedChanges) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(MaterialTheme.colorScheme.tertiary, RoundedCornerShape(50))
                            )
                        }
                    }
                    if (!isWide) {
                        Text(
                            text = if (hasUnsavedChanges) "Unsaved • Tap to rename" else "Saved • Tap to rename",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                if (isWide && hasRealPdf) {
                    Spacer(Modifier.width(12.dp))
                    SingleChoiceSegmentedButtonRow {
                        EditorMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = editorMode == mode,
                                onClick = { onModeChange(mode) },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = EditorMode.entries.size),
                                label = { Text(mode.label, style = MaterialTheme.typography.labelMedium) }
                            )
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isWide) 4.dp else 0.dp)
            ) {
                IconButton(
                    onClick = onUndo,
                    enabled = canUndo,
                    modifier = Modifier.testTag("editor_undo_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = onRedo,
                    enabled = canRedo,
                    modifier = Modifier.testTag("editor_redo_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", modifier = Modifier.size(20.dp))
                }

                if (isWide) {
                    Surface(
                        color = Color(0xFFF4F7FA),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onZoomChange(zoomPercent - 15) }) {
                                Icon(Icons.Default.ZoomOut, contentDescription = "Zoom out", modifier = Modifier.size(18.dp))
                            }
                            TextButton(
                                onClick = { onZoomChange(100) },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("zoom_reset_button")
                            ) {
                                Text(
                                    text = "$zoomPercent%",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            IconButton(onClick = { onZoomChange(zoomPercent + 15) }) {
                                Icon(Icons.Default.ZoomIn, contentDescription = "Zoom in", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                IconButton(
                    onClick = onToggleInspector,
                    modifier = Modifier.testTag("editor_tools_toggle")
                ) {
                    Icon(
                        Icons.Default.FindReplace,
                        contentDescription = "Find, Replace & AI Tools",
                        tint = if (showInspector) StudioEmeraldDark else LightTextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                if (isWide) {
                    OutlinedButton(
                        onClick = onSave,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("editor_save_button"),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.2.dp, LightOutline)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp), tint = LightTextPrimary)
                        Spacer(Modifier.width(6.dp))
                        Text("Save", color = LightTextPrimary, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.width(6.dp))
                } else {
                    IconButton(
                        onClick = onSave,
                        modifier = Modifier.testTag("editor_save_button")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = "Save document", tint = LightTextPrimary, modifier = Modifier.size(22.dp))
                    }
                }

                Button(
                    onClick = onDownloadClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudioEmerald,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = if (isWide) 20.dp else 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("editor_download_button")
                ) {
                    Icon(Icons.Default.Download, contentDescription = "Download", modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(if (isWide) 7.dp else 4.dp))
                    Text(
                        text = if (isWide) "Download PDF" else "PDF",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        HorizontalDivider(color = LightOutlineSubtle)
    }
}

@Composable
private fun ProTextPaperCanvas(
    editorValue: androidx.compose.ui.text.input.TextFieldValue,
    formatState: DocumentFormatState,
    zoomPercent: Int,
    isWide: Boolean,
    onValueChange: (androidx.compose.ui.text.input.TextFieldValue) -> Unit
) {
    val activeFont = EditorFont.fromKey(formatState.fontKey)
    val textAlign = when (formatState.alignment) {
        EditorAlign.CENTER -> TextAlign.Center
        EditorAlign.RIGHT -> TextAlign.End
        EditorAlign.JUSTIFY -> TextAlign.Justify
        EditorAlign.LEFT -> TextAlign.Start
    }
    val decorations = buildList {
        if (formatState.isUnderline) add(TextDecoration.Underline)
        if (formatState.isStrikethrough) add(TextDecoration.LineThrough)
    }
    val textDecoration = if (decorations.isEmpty()) TextDecoration.None else TextDecoration.combine(decorations)
    val paperBg = colorLongToCompose(formatState.paperColorArgb)
    val hlAlpha = (formatState.highlightColorArgb ushr 24) and 0xFFL
    val visualTransformation = remember(formatState) { RichTextVisualTransformation(formatState) }

    val pageAspect = formatState.pageSize.heightPt.toFloat() / formatState.pageSize.widthPt.toFloat()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = if (isWide) 28.dp else 12.dp, vertical = if (isWide) 24.dp else 14.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        val baseSheetWidth = if (isWide) {
            minOf(maxWidth - 24.dp, 740.dp).coerceAtLeast(360.dp)
        } else {
            (maxWidth - 4.dp).coerceAtLeast(280.dp)
        }
        val scaledWidth = baseSheetWidth * (zoomPercent / 100f)
        val minSheetHeight = (scaledWidth * pageAspect).coerceAtLeast(520.dp)
        val marginDp = (formatState.pageMarginPt * (if (isWide) 0.9f else 0.45f)).dp

        Surface(
            modifier = Modifier
                .width(scaledWidth)
                .heightIn(min = minSheetHeight)
                .shadow(elevation = if (isWide) 8.dp else 3.dp, shape = RoundedCornerShape(6.dp)),
            shape = RoundedCornerShape(6.dp),
            color = paperBg,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = marginDp, vertical = marginDp * 0.85f)
            ) {
                if (formatState.headerText.isNotBlank()) {
                    Text(
                        text = formatState.headerText,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF64748B),
                        modifier = Modifier.padding(bottom = 14.dp)
                    )
                }

                BasicTextField(
                    value = editorValue,
                    onValueChange = onValueChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 420.dp)
                        .testTag("pro_editor_textfield"),
                    textStyle = TextStyle(
                        fontFamily = activeFont.composeFamily(),
                        fontSize = (formatState.fontSizeSp * (zoomPercent / 100f)).sp,
                        lineHeight = (formatState.fontSizeSp * formatState.lineHeightMultiplier * (zoomPercent / 100f)).sp,
                        letterSpacing = formatState.letterSpacingSp.sp,
                        color = colorLongToCompose(formatState.textColorArgb),
                        background = if (hlAlpha > 0L) colorLongToCompose(formatState.highlightColorArgb) else Color.Transparent,
                        fontWeight = if (formatState.isBold) FontWeight.Bold else FontWeight.Normal,
                        fontStyle = if (formatState.isItalic) FontStyle.Italic else FontStyle.Normal,
                        textDecoration = textDecoration,
                        textAlign = textAlign
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    visualTransformation = visualTransformation,
                    decorationBox = { innerTextField ->
                        Box(modifier = Modifier.fillMaxWidth()) {
                            if (editorValue.text.isEmpty()) {
                                Text(
                                    text = "Start typing your document here…\n\nSelect any words to change their font, size, color, highlight, or style. Use Download anytime for a crisp PDF, HTML, or TXT file.",
                                    style = TextStyle(
                                        fontFamily = activeFont.composeFamily(),
                                        fontSize = formatState.fontSizeSp.sp,
                                        lineHeight = (formatState.fontSizeSp * formatState.lineHeightMultiplier).sp,
                                        color = Color(0xFF94A3B8)
                                    )
                                )
                            }
                            innerTextField()
                        }
                    }
                )

                if (formatState.footerText.isNotBlank() || formatState.showPageNumbers) {
                    Spacer(Modifier.height(28.dp))
                    HorizontalDivider(color = Color(0xFFE2E8F0))
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatState.footerText,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF64748B)
                        )
                        if (formatState.showPageNumbers) {
                            Text(
                                text = "Page 1 • ${formatState.pageSize.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF64748B)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorStatusBar(
    text: String,
    formatState: DocumentFormatState,
    hasUnsavedChanges: Boolean,
    sizeLabel: String
) {
    val words = RichTextHelper.countWords(text)
    val mins = RichTextHelper.estimateReadingMinutes(text)
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("$words words", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${text.length} chars", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "Size: $sizeLabel",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.secondary
                )
                Text("${mins} min read", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    "${EditorFont.fromKey(formatState.fontKey).displayName} • ${formatState.fontSizeSp.toInt()}pt",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    formatState.pageSize.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    if (hasUnsavedChanges) "Unsaved changes" else "All changes saved",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (hasUnsavedChanges) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun EditorInspectorContent(
    activeTab: Int,
    onTabChange: (Int) -> Unit,
    isPdfMode: Boolean,
    findQuery: String,
    replaceQuery: String,
    matchCase: Boolean,
    matchCount: Int,
    activePdfMatchIdx: Int,
    isScanningPdf: Boolean,
    onFindChange: (String) -> Unit,
    onReplaceChange: (String) -> Unit,
    onToggleMatchCase: () -> Unit,
    onScanPdf: () -> Unit,
    onPrevPdfMatch: () -> Unit,
    onNextPdfMatch: () -> Unit,
    onReplaceOnePdfMatch: () -> Unit,
    onReplaceAll: () -> Unit,
    onRunAiAction: (String) -> Unit,
    onClose: () -> Unit
) {
    var aiPrompt by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Editor Tools", style = MaterialTheme.typography.titleSmall)
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "Close tools", modifier = Modifier.size(18.dp))
            }
        }

        TabRow(selectedTabIndex = activeTab, containerColor = Color.Transparent) {
            Tab(selected = activeTab == 0, onClick = { onTabChange(0) }, text = { Text("Find") })
            Tab(selected = activeTab == 1, onClick = { onTabChange(1) }, text = { Text("AI Polish") })
        }

        Spacer(Modifier.height(14.dp))

        if (activeTab == 0) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = findQuery,
                    onValueChange = onFindChange,
                    label = { Text(if (isPdfMode) "Find across all PDF pages" else "Find text") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("find_input"),
                    shape = RoundedCornerShape(10.dp),
                    trailingIcon = {
                        if (findQuery.isNotEmpty()) {
                            Text(
                                if (isPdfMode && matchCount > 0 && activePdfMatchIdx >= 0) "${activePdfMatchIdx + 1}/$matchCount" else "$matchCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(end = 10.dp)
                            )
                        }
                    }
                )
                OutlinedTextField(
                    value = replaceQuery,
                    onValueChange = onReplaceChange,
                    label = { Text("Replace with") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("replace_input"),
                    shape = RoundedCornerShape(10.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Match case", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = matchCase, onCheckedChange = { onToggleMatchCase() })
                }
                if (isPdfMode) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = onScanPdf,
                            enabled = !isScanningPdf && findQuery.isNotEmpty(),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("find_scan_pdf_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(if (isScanningPdf) "Scanning…" else "Scan PDF")
                        }
                        IconButton(onClick = onPrevPdfMatch, enabled = matchCount > 0) {
                            Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Previous match")
                        }
                        IconButton(onClick = onNextPdfMatch, enabled = matchCount > 0) {
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Next match")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onReplaceOnePdfMatch,
                            enabled = matchCount > 0,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("replace_one_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Replace")
                        }
                        Button(
                            onClick = onReplaceAll,
                            enabled = matchCount > 0,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("replace_all_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("All ($matchCount)")
                        }
                    }
                } else {
                    Button(
                        onClick = onReplaceAll,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("replace_all_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Replace All ($matchCount)")
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = aiPrompt,
                    onValueChange = { aiPrompt = it },
                    placeholder = { Text("e.g., Fix grammar, make executive tone, summarize…") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )
                Button(
                    onClick = {
                        if (aiPrompt.isNotBlank()) {
                            onRunAiAction(aiPrompt)
                            aiPrompt = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Apply AI Edit")
                }

                Text("Quick Actions", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                listOf(
                    "Fix spelling & grammar",
                    "Rewrite in concise professional tone",
                    "Summarize into clear bullet points",
                    "Translate to Spanish",
                    "Format as formal business letter"
                ).forEach { prompt ->
                    AssistChip(
                        onClick = { onRunAiAction(prompt) },
                        label = { Text(prompt, style = MaterialTheme.typography.bodySmall) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun MobileInspectorHelperDialog(
    activeTab: Int,
    onTabChange: (Int) -> Unit,
    isPdfMode: Boolean,
    findQuery: String,
    replaceQuery: String,
    matchCase: Boolean,
    matchCount: Int,
    activePdfMatchIdx: Int,
    isScanningPdf: Boolean,
    onFindChange: (String) -> Unit,
    onReplaceChange: (String) -> Unit,
    onToggleMatchCase: () -> Unit,
    onScanPdf: () -> Unit,
    onPrevPdfMatch: () -> Unit,
    onNextPdfMatch: () -> Unit,
    onReplaceOnePdfMatch: () -> Unit,
    onReplaceAll: () -> Unit,
    onRunAiAction: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (activeTab == 0) "Find & Replace" else "AI Document Polish",
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Box(modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp)) {
                EditorInspectorContent(
                    activeTab = activeTab,
                    onTabChange = onTabChange,
                    isPdfMode = isPdfMode,
                    findQuery = findQuery,
                    replaceQuery = replaceQuery,
                    matchCase = matchCase,
                    matchCount = matchCount,
                    activePdfMatchIdx = activePdfMatchIdx,
                    isScanningPdf = isScanningPdf,
                    onFindChange = onFindChange,
                    onReplaceChange = onReplaceChange,
                    onToggleMatchCase = onToggleMatchCase,
                    onScanPdf = onScanPdf,
                    onPrevPdfMatch = onPrevPdfMatch,
                    onNextPdfMatch = onNextPdfMatch,
                    onReplaceOnePdfMatch = onReplaceOnePdfMatch,
                    onReplaceAll = onReplaceAll,
                    onRunAiAction = onRunAiAction,
                    onClose = onDismiss
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}
