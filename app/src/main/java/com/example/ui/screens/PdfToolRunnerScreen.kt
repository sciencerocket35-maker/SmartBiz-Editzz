package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PdfToolId
import com.example.data.model.ToolInputMode
import com.example.ui.components.CreatorCreditFooter
import com.example.ui.components.GuidedFlowStrip
import com.example.ui.components.SignaturePadDialog
import com.example.ui.components.StudioFlowStep
import com.example.ui.theme.BusinessRed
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
import com.example.util.FileMetricsHelper
import com.example.util.OfflinePdfEngine
import com.example.util.PdfTransformOptions
import com.example.util.SignatureScope
import com.example.util.ToolOutputResult
import com.example.util.ToolPrecisionLogic
import kotlinx.coroutines.launch
import java.io.File

private data class PickedPdfEntry(
    val uri: Uri,
    val name: String,
    val tempFile: File,
    val pageCount: Int
)

@Composable
fun PdfToolRunnerScreen(viewModel: SmartBizViewModel) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val toolSpec by viewModel.activeToolSpec.collectAsState()
    val favoriteToolIds by viewModel.favoriteToolIds.collectAsState()
    val isFavorite = favoriteToolIds.contains(toolSpec.id)
    var renameDraft by remember(toolSpec.id) { mutableStateOf("") }
    var statusNote by remember(toolSpec.id) { mutableStateOf<String?>(null) }

    var pickedPdfs by remember(toolSpec.id) { mutableStateOf<List<PickedPdfEntry>>(emptyList()) }
    var pickedImageUris by remember(toolSpec.id) { mutableStateOf<List<Uri>>(emptyList()) }
    var htmlInput by remember(toolSpec.id) { mutableStateOf("<h1>Project Summary</h1>\n<p>Write or paste HTML or plain text here to turn it into a crisp paginated PDF.</p>") }
    var thumbnails by remember(toolSpec.id) { mutableStateOf<Map<Int, Bitmap>>(emptyMap()) }
    var pageOrder by remember(toolSpec.id) { mutableStateOf<List<Int>>(emptyList()) }
    var deletedPages by remember(toolSpec.id) { mutableStateOf<Set<Int>>(emptySet()) }
    var signatureBitmap by remember(toolSpec.id) { mutableStateOf<Bitmap?>(null) }
    var showSignaturePad by remember { mutableStateOf(false) }

    var options by remember(toolSpec.id) {
        mutableStateOf(
            ToolRunnerOptionsState(
                outputBaseName = "SmartBiz_${toolSpec.shortTitle.replace(" ", "_").replace("→", "to")}"
            )
        )
    }

    var isLoadingInput by remember { mutableStateOf(false) }
    var isProcessing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var result by remember(toolSpec.id) { mutableStateOf<ToolOutputResult?>(null) }
    var compressionPreviews by remember(toolSpec.id) { mutableStateOf<Map<Int, ToolOutputResult>>(emptyMap()) }
    var measuringCompressionLevels by remember(toolSpec.id) { mutableStateOf<Set<Int>>(emptySet()) }
    var removeWmAfterBmp by remember(toolSpec.id) { mutableStateOf<Bitmap?>(null) }
    var removeWmStatus by remember(toolSpec.id) { mutableStateOf<String?>(null) }

    BackHandler { viewModel.navigateTo(Screen.Dashboard) }

    // Measure exact compressed byte sizes automatically after uploading a PDF in Compress mode
    val compressFileKey = if (toolSpec.id == PdfToolId.COMPRESS) pickedPdfs.firstOrNull()?.tempFile?.absolutePath else null
    LaunchedEffect(toolSpec.id, compressFileKey) {
        if (toolSpec.id != PdfToolId.COMPRESS || compressFileKey == null) return@LaunchedEffect
        val entry = pickedPdfs.firstOrNull() ?: return@LaunchedEffect
        compressionPreviews = emptyMap()
        val ordered = listOf(options.compressionLevel, 0, 1, 2).distinct()
        ordered.forEach { lvl ->
            measuringCompressionLevels = measuringCompressionLevels + lvl
            val res = runCatching {
                OfflinePdfEngine.previewCompressPdf(context, entry.tempFile, lvl)
            }.getOrNull()
            measuringCompressionLevels = measuringCompressionLevels - lvl
            if (res != null) {
                compressionPreviews = compressionPreviews + (lvl to res)
            }
        }
    }

    // Generate live Before/After watermark removal preview automatically
    val rwmFileKey = if (toolSpec.id == PdfToolId.REMOVE_WATERMARK) pickedPdfs.firstOrNull()?.tempFile?.absolutePath else null
    LaunchedEffect(toolSpec.id, rwmFileKey, options.removeWmMode, options.removeWmSensitivity, options.removeWmTargetText) {
        if (toolSpec.id != PdfToolId.REMOVE_WATERMARK || rwmFileKey == null) return@LaunchedEffect
        val entry = pickedPdfs.firstOrNull() ?: return@LaunchedEffect
        removeWmAfterBmp = null
        removeWmStatus = "Analyzing page 1 preview…"
        kotlinx.coroutines.delay(220)
        val pair = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.example.util.PdfWatermarkRemover.renderPreviewAfterBitmap(
                inputFile = entry.tempFile,
                pageIndex = 0,
                mode = options.removeWmMode,
                sensitivity = options.removeWmSensitivity.toInt(),
                targetText = options.removeWmTargetText,
                cacheDir = context.cacheDir
            )
        }
        removeWmAfterBmp = pair.first
        val total = pair.second.totalRemoved
        removeWmStatus = if (total > 0) {
            "Preview ready — cleaned $total watermark item${if (total == 1) "" else "s"} (text & borders preserved)."
        } else {
            "Preview ready — no obvious watermarks found. Try Deep Clean (Scans) or higher Strength."
        }
    }

    fun queryDisplayName(uri: Uri, fallback: String): String {
        return runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx != -1 && c.moveToFirst()) c.getString(idx) else null
            } ?: fallback
        }.getOrDefault(fallback)
    }

    fun loadSinglePdf(uri: Uri) {
        scope.launch {
            isLoadingInput = true
            errorMessage = null
            result = null
            try {
                val file = OfflinePdfEngine.copyUriToTempFile(context, uri, "pdf")
                val count = OfflinePdfEngine.getPageCount(file)
                if (count <= 0) {
                    errorMessage = "Could not open this PDF. It may be corrupted or password-protected."
                    return@launch
                }
                val name = queryDisplayName(uri, "document.pdf")
                pickedPdfs = listOf(PickedPdfEntry(uri, name, file, count))
                pageOrder = (0 until count).toList()
                deletedPages = emptySet()
                options = options.copy(
                    outputBaseName = name.substringBeforeLast(".") + "_${toolSpec.shortTitle.replace(" ", "_").replace("→", "to")}",
                    signaturePageIndex = 0,
                    signatureScope = SignatureScope.FIRST,
                    signaturePageSpec = "1",
                    signatureSelectedPages = setOf(0),
                    cropRectsByPage = emptyMap(),
                    activeCropPage = 0,
                    perPageRotations = emptyMap(),
                    redactPageIndex = 0
                )
                val needsThumbnails = toolSpec.id in setOf(
                    PdfToolId.ORGANIZE,
                    PdfToolId.DELETE_PAGES,
                    PdfToolId.ROTATE,
                    PdfToolId.CROP_MARGINS,
                    PdfToolId.FILL_SIGN,
                    PdfToolId.WATERMARK,
                    PdfToolId.REMOVE_WATERMARK
                )
                if (needsThumbnails) {
                    val map = mutableMapOf<Int, Bitmap>()
                    val maxPages = if (toolSpec.id == PdfToolId.WATERMARK || toolSpec.id == PdfToolId.REMOVE_WATERMARK) 1 else count.coerceAtMost(30)
                    val maxW = when (toolSpec.id) {
                        PdfToolId.CROP_MARGINS, PdfToolId.FILL_SIGN, PdfToolId.WATERMARK, PdfToolId.REMOVE_WATERMARK -> 720
                        PdfToolId.ROTATE -> 280
                        else -> 200
                    }
                    for (i in 0 until maxPages) {
                        OfflinePdfEngine.renderThumbnail(file, i, maxW)?.let { map[i] = it }
                    }
                    thumbnails = map
                }
            } catch (e: Exception) {
                errorMessage = "Failed to load PDF: ${e.message ?: "Unknown error"}"
            } finally {
                isLoadingInput = false
            }
        }
    }

    fun loadMultiPdfs(uris: List<Uri>) {
        if (uris.isEmpty()) return
        scope.launch {
            isLoadingInput = true
            errorMessage = null
            result = null
            try {
                val loaded = uris.mapIndexed { idx, uri ->
                    val f = OfflinePdfEngine.copyUriToTempFile(context, uri, "pdf")
                    val cnt = OfflinePdfEngine.getPageCount(f)
                    PickedPdfEntry(uri, queryDisplayName(uri, "doc_${idx + 1}.pdf"), f, cnt)
                }.filter { it.pageCount > 0 }
                if (loaded.isEmpty()) {
                    errorMessage = "No valid PDF files could be opened."
                    return@launch
                }
                pickedPdfs = pickedPdfs + loaded
            } catch (e: Exception) {
                errorMessage = "Failed to load PDFs: ${e.message ?: "Unknown error"}"
            } finally {
                isLoadingInput = false
            }
        }
    }

    val singlePdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { loadSinglePdf(it) }
    }
    val multiPdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        loadMultiPdfs(uris)
    }
    val multiImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(20)) { uris ->
        if (uris.isNotEmpty()) {
            pickedImageUris = pickedImageUris + uris
            result = null
        }
    }

    val triggerUpload = {
        when (toolSpec.inputMode) {
            ToolInputMode.SINGLE_PDF -> singlePdfPicker.launch(arrayOf("application/pdf"))
            ToolInputMode.MULTI_PDF -> multiPdfPicker.launch(arrayOf("application/pdf"))
            ToolInputMode.MULTI_IMAGE -> multiImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            ToolInputMode.HTML_OR_TEXT -> Unit
        }
    }

    val hasInput = when (toolSpec.inputMode) {
        ToolInputMode.SINGLE_PDF -> pickedPdfs.isNotEmpty()
        ToolInputMode.MULTI_PDF -> pickedPdfs.size >= 2
        ToolInputMode.MULTI_IMAGE -> pickedImageUris.isNotEmpty()
        ToolInputMode.HTML_OR_TEXT -> htmlInput.isNotBlank()
    }

    val activeStep = when {
        result != null -> StudioFlowStep.DOWNLOAD
        hasInput -> StudioFlowStep.EDIT
        else -> StudioFlowStep.UPLOAD
    }

    val canProcess = hasInput && !isProcessing && (toolSpec.id != PdfToolId.FILL_SIGN || signatureBitmap != null)

    fun runTool() {
        scope.launch {
            isProcessing = true
            errorMessage = null
            try {
                val baseName = options.outputBaseName.ifBlank { "SmartBiz_Output" }
                val res = when (toolSpec.id) {
                    PdfToolId.MERGE -> OfflinePdfEngine.mergePdfs(
                        context, pickedPdfs.map { it.tempFile }, alternateMix = false, outputBaseName = baseName
                    )
                    PdfToolId.ALTERNATE_MIX -> OfflinePdfEngine.mergePdfs(
                        context, pickedPdfs.map { it.tempFile }, alternateMix = true, outputBaseName = baseName
                    )
                    PdfToolId.ORGANIZE -> {
                        val entry = pickedPdfs.first()
                        OfflinePdfEngine.transformPdf(
                            context, entry.tempFile, orderedPages = pageOrder.ifEmpty { (0 until entry.pageCount).toList() },
                            opts = PdfTransformOptions(compressionQuality = 90, outputBaseName = baseName)
                        )
                    }
                    PdfToolId.DELETE_PAGES -> {
                        val entry = pickedPdfs.first()
                        val kept = (0 until entry.pageCount).filterNot { deletedPages.contains(it) }
                        if (kept.isEmpty()) error("Keep at least one page in the PDF.")
                        OfflinePdfEngine.transformPdf(
                            context, entry.tempFile, orderedPages = kept,
                            opts = PdfTransformOptions(compressionQuality = 90, outputBaseName = baseName)
                        )
                    }
                    PdfToolId.EXTRACT_PAGES -> {
                        val entry = pickedPdfs.first()
                        val pages = OfflinePdfEngine.parsePageRanges(options.pageRanges, entry.pageCount)
                        OfflinePdfEngine.transformPdf(
                            context, entry.tempFile, orderedPages = pages,
                            opts = PdfTransformOptions(compressionQuality = 90, outputBaseName = baseName)
                        )
                    }
                    PdfToolId.SPLIT_BY_PAGES -> OfflinePdfEngine.splitByPages(
                        context, pickedPdfs.first().tempFile, options.splitChunkSize, baseName
                    )
                    PdfToolId.SPLIT_IN_HALF -> OfflinePdfEngine.splitInHalf(
                        context, pickedPdfs.first().tempFile, baseName
                    )
                    PdfToolId.COMPRESS -> {
                        val entry = pickedPdfs.first()
                        val cached = compressionPreviews[options.compressionLevel]
                        if (cached != null && cached.file.exists()) {
                            OfflinePdfEngine.exportCachedPdf(
                                context, cached.file, entry.tempFile.length(), cached.pageCount, baseName
                            )
                        } else {
                            val (q, maxW) = OfflinePdfEngine.compressionPresetParams(options.compressionLevel)
                            OfflinePdfEngine.transformPdf(
                                context, entry.tempFile,
                                opts = PdfTransformOptions(compressionQuality = q, maxRenderWidthPx = maxW, outputBaseName = baseName)
                            )
                        }
                    }
                    PdfToolId.FILL_SIGN -> {
                        val entry = pickedPdfs.first()
                        val targetPages = ToolPrecisionLogic.resolveSignaturePages(
                            scope = options.signatureScope,
                            specificSpec = options.signaturePageSpec,
                            selectedPages = options.signatureSelectedPages,
                            pageCount = entry.pageCount
                        )
                        OfflinePdfEngine.transformPdf(
                            context, entry.tempFile,
                            opts = PdfTransformOptions(
                                compressionQuality = 90,
                                signatureBitmap = signatureBitmap,
                                signaturePageIndex = targetPages.firstOrNull() ?: 0,
                                signatureTargetPages = targetPages,
                                signatureXFrac = options.signatureXFrac,
                                signatureYFrac = options.signatureYFrac,
                                signatureWidthFrac = options.signatureWidthFrac,
                                outputBaseName = baseName
                            )
                        )
                    }
                    PdfToolId.WATERMARK -> OfflinePdfEngine.transformPdf(
                        context, pickedPdfs.first().tempFile,
                        opts = PdfTransformOptions(
                            compressionQuality = 90,
                            watermarkText = options.watermarkText.ifBlank { "CONFIDENTIAL" },
                            watermarkOpacity = options.watermarkOpacity,
                            outputBaseName = baseName
                        )
                    )
                    PdfToolId.REMOVE_WATERMARK -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        val src = pickedPdfs.first()
                        val safeName = baseName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "Cleaned" }
                        val outDir = java.io.File(context.cacheDir, "smartbiz_exports").apply { mkdirs() }
                        val outFile = java.io.File(outDir, "$safeName.pdf")
                        val res = com.example.util.PdfWatermarkRemover.removeWatermarks(
                            inputFile = src.tempFile,
                            outputFile = outFile,
                            mode = options.removeWmMode,
                            sensitivity = options.removeWmSensitivity.toInt(),
                            targetText = options.removeWmTargetText
                        )
                        removeWmStatus = if (res.stats.totalRemoved > 0) {
                            "Done — cleaned ${res.stats.totalRemoved} watermark item${if (res.stats.totalRemoved == 1) "" else "s"} with 0 errors."
                        } else {
                            "No watermarks detected — original file preserved cleanly."
                        }
                        val loc = OfflinePdfEngine.saveToDownloads(context, outFile, "application/pdf", "$safeName.pdf")
                        ToolOutputResult(
                            file = outFile,
                            displayName = "$safeName.pdf",
                            mimeType = "application/pdf",
                            pageCount = src.pageCount,
                            inputBytes = src.tempFile.length(),
                            outputBytes = outFile.length(),
                            savedLocation = loc
                        )
                    }
                    PdfToolId.REDACT -> OfflinePdfEngine.transformPdf(
                        context, pickedPdfs.first().tempFile,
                        opts = PdfTransformOptions(
                            compressionQuality = 90,
                            redactPageIndex = options.redactPageIndex,
                            redactXFrac = options.redactXFrac,
                            redactYFrac = options.redactYFrac,
                            redactWFrac = options.redactWFrac,
                            redactHFrac = options.redactHFrac,
                            outputBaseName = baseName
                        )
                    )
                    PdfToolId.FLATTEN, PdfToolId.REMOVE_ANNOTATIONS -> OfflinePdfEngine.transformPdf(
                        context, pickedPdfs.first().tempFile,
                        opts = PdfTransformOptions(compressionQuality = 92, outputBaseName = baseName)
                    )
                    PdfToolId.PDF_TO_JPG -> OfflinePdfEngine.pdfToJpg(
                        context, pickedPdfs.first().tempFile, options.jpgQuality, baseName
                    )
                    PdfToolId.PDF_TO_TEXT -> OfflinePdfEngine.extractReadableText(
                        context, pickedPdfs.first().tempFile, baseName
                    )
                    PdfToolId.JPG_TO_PDF -> OfflinePdfEngine.imagesToPdf(
                        context, pickedImageUris, options.targetPageSize, baseName
                    )
                    PdfToolId.HTML_TO_PDF -> OfflinePdfEngine.htmlOrTextToPdf(
                        context, htmlInput, options.targetPageSize, baseName
                    )
                    PdfToolId.ROTATE -> OfflinePdfEngine.transformPdf(
                        context, pickedPdfs.first().tempFile,
                        opts = PdfTransformOptions(
                            rotationDeg = 0,
                            perPageRotations = options.perPageRotations,
                            compressionQuality = 90,
                            outputBaseName = baseName
                        )
                    )
                    PdfToolId.FLIP -> OfflinePdfEngine.transformPdf(
                        context, pickedPdfs.first().tempFile,
                        opts = PdfTransformOptions(
                            flipHorizontal = options.flipHorizontal,
                            flipVertical = options.flipVertical,
                            compressionQuality = 90,
                            outputBaseName = baseName
                        )
                    )
                    PdfToolId.GRAYSCALE -> OfflinePdfEngine.transformPdf(
                        context, pickedPdfs.first().tempFile,
                        opts = PdfTransformOptions(grayscale = true, compressionQuality = 86, outputBaseName = baseName)
                    )
                    PdfToolId.CROP_MARGINS -> OfflinePdfEngine.transformPdf(
                        context, pickedPdfs.first().tempFile,
                        opts = PdfTransformOptions(
                            cropMarginPercent = 0,
                            cropRectsByPage = options.cropRectsByPage,
                            compressionQuality = 90,
                            outputBaseName = baseName
                        )
                    )
                    PdfToolId.RESIZE -> OfflinePdfEngine.transformPdf(
                        context, pickedPdfs.first().tempFile,
                        opts = PdfTransformOptions(targetPageSize = options.targetPageSize, compressionQuality = 90, outputBaseName = baseName)
                    )
                    PdfToolId.N_UP -> OfflinePdfEngine.nUpPdf(
                        context, pickedPdfs.first().tempFile, options.nUpCount, baseName
                    )
                    PdfToolId.HEADER_FOOTER -> OfflinePdfEngine.transformPdf(
                        context, pickedPdfs.first().tempFile,
                        opts = PdfTransformOptions(
                            headerText = options.headerText,
                            footerText = options.footerText,
                            compressionQuality = 90,
                            outputBaseName = baseName
                        )
                    )
                    PdfToolId.PAGE_NUMBERS -> OfflinePdfEngine.transformPdf(
                        context, pickedPdfs.first().tempFile,
                        opts = PdfTransformOptions(
                            showPageNumbers = true,
                            pageNumberAtTop = options.pageNumberAtTop,
                            pageNumberAlign = options.pageNumberAlign,
                            compressionQuality = 90,
                            outputBaseName = baseName
                        )
                    )
                    PdfToolId.BATES_NUMBERING -> OfflinePdfEngine.transformPdf(
                        context, pickedPdfs.first().tempFile,
                        opts = PdfTransformOptions(
                            batesPrefix = options.batesPrefix.ifBlank { "DOC-" },
                            batesStart = options.batesStart,
                            compressionQuality = 90,
                            outputBaseName = baseName
                        )
                    )
                    PdfToolId.RENAME_METADATA -> OfflinePdfEngine.transformPdf(
                        context, pickedPdfs.first().tempFile,
                        opts = PdfTransformOptions(
                            metadataBanner = listOf(options.metaTitle, options.metaAuthor).filter { it.isNotBlank() }.joinToString(" • "),
                            compressionQuality = 92,
                            outputBaseName = baseName
                        )
                    )
                    PdfToolId.EDIT_PDF -> OfflinePdfEngine.transformPdf(
                        context, pickedPdfs.first().tempFile,
                        opts = PdfTransformOptions(outputBaseName = baseName)
                    )
                }
                result = res
                renameDraft = res.displayName.substringBeforeLast(".")
                statusNote = null
            } catch (e: Exception) {
                errorMessage = e.message ?: "Processing failed. Please check your input file and try again."
            } finally {
                isProcessing = false
            }
        }
    }

    Scaffold(
        containerColor = Color.White,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = { viewModel.navigateTo(Screen.Dashboard) },
                        modifier = Modifier.testTag("tool_runner_back")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to workspace", tint = LightTextPrimary)
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(toolSpec.category.circleBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(toolSpec.icon, contentDescription = null, tint = toolSpec.category.iconTint, modifier = Modifier.size(20.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = toolSpec.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = LightTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = toolSpec.category.title,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = LightTextMuted
                        )
                    }
                    IconButton(
                        onClick = { viewModel.toggleFavoriteTool(toolSpec.id) },
                        modifier = Modifier.testTag("tool_runner_favorite")
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = if (isFavorite) "Remove favorite tool" else "Star favorite tool",
                            tint = if (isFavorite) Color(0xFFB45309) else LightTextMuted
                        )
                    }
                    TextButton(
                        onClick = { viewModel.openGuide() },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp), tint = StudioEmeraldDark)
                        Spacer(Modifier.width(4.dp))
                        Text("Guide", color = StudioEmeraldDark, fontWeight = FontWeight.Bold)
                    }
                }
                HorizontalDivider(color = LightOutlineSubtle)
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                GuidedFlowStrip(
                    activeStep = activeStep,
                    onStepClick = { step ->
                        if (step == StudioFlowStep.UPLOAD && toolSpec.inputMode != ToolInputMode.HTML_OR_TEXT) triggerUpload()
                    },
                    modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()
                )
            }

            item {
                Column(
                    modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = toolSpec.description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = LightTextSecondary
                    )
                }
            }

            // Step 1: Input Upload Area
            item {
                Surface(
                    modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFF6FCF9),
                    border = BorderStroke(1.5.dp, StudioEmerald.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (toolSpec.inputMode == ToolInputMode.HTML_OR_TEXT) {
                            OutlinedTextField(
                                value = htmlInput,
                                onValueChange = { htmlInput = it },
                                label = { Text("Paste HTML or plain text") },
                                minLines = 7,
                                maxLines = 14,
                                modifier = Modifier.fillMaxWidth().testTag("html_input_field"),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Color.White,
                                    unfocusedContainerColor = Color.White
                                )
                            )
                        } else {
                            Button(
                                onClick = triggerUpload,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = StudioEmerald, contentColor = Color.White),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 400.dp)
                                    .heightIn(min = 60.dp)
                                    .testTag("tool_upload_button")
                            ) {
                                Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(24.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = when (toolSpec.inputMode) {
                                        ToolInputMode.MULTI_PDF -> if (pickedPdfs.isEmpty()) "Upload 2+ PDF Files" else "Add More PDF Files"
                                        ToolInputMode.MULTI_IMAGE -> if (pickedImageUris.isEmpty()) "Upload Images (JPG/PNG)" else "Add More Images"
                                        else -> if (pickedPdfs.isEmpty()) "Upload PDF File" else "Choose Different PDF"
                                    },
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            if (isLoadingInput) {
                                CircularProgressIndicator(color = StudioEmerald, modifier = Modifier.size(28.dp))
                            }

                            if (pickedPdfs.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    pickedPdfs.forEachIndexed { idx, entry ->
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = Color.White,
                                            border = BorderStroke(1.dp, LightOutline)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = BusinessRed)
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(entry.name, fontWeight = FontWeight.SemiBold, color = LightTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text("${entry.pageCount} pages • ${viewModel.formatBytes(entry.tempFile.length())}", style = MaterialTheme.typography.bodySmall, color = LightTextMuted)
                                                }
                                                if (toolSpec.inputMode == ToolInputMode.MULTI_PDF) {
                                                    IconButton(
                                                        enabled = idx > 0,
                                                        onClick = {
                                                            val list = pickedPdfs.toMutableList()
                                                            val item = list.removeAt(idx)
                                                            list.add(idx - 1, item)
                                                            pickedPdfs = list
                                                        }
                                                    ) { Icon(Icons.Default.ArrowUpward, contentDescription = "Move up") }
                                                    IconButton(
                                                        enabled = idx < pickedPdfs.lastIndex,
                                                        onClick = {
                                                            val list = pickedPdfs.toMutableList()
                                                            val item = list.removeAt(idx)
                                                            list.add(idx + 1, item)
                                                            pickedPdfs = list
                                                        }
                                                    ) { Icon(Icons.Default.ArrowDownward, contentDescription = "Move down") }
                                                    IconButton(
                                                        onClick = { pickedPdfs = pickedPdfs.toMutableList().apply { removeAt(idx) } }
                                                    ) { Icon(Icons.Default.Close, contentDescription = "Remove file", tint = BusinessRed) }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (pickedImageUris.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, LightOutline),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("${pickedImageUris.size} image(s) ready", fontWeight = FontWeight.Bold, color = LightTextPrimary)
                                        TextButton(onClick = { pickedImageUris = emptyList() }) {
                                            Text("Clear", color = BusinessRed)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Step 2: Options Panel
            if (hasInput) {
                item {
                    val totalInBytes = pickedPdfs.sumOf { it.tempFile.length() }
                    ToolOptionsPanel(
                        toolSpec = toolSpec,
                        pageCount = pickedPdfs.firstOrNull()?.pageCount ?: 1,
                        inputBytes = totalInBytes,
                        thumbnails = thumbnails,
                        pageOrder = pageOrder,
                        deletedPages = deletedPages,
                        signatureBitmap = signatureBitmap,
                        options = options,
                        compressionPreviews = compressionPreviews,
                        measuringCompressionLevels = measuringCompressionLevels,
                        removeWmAfterBitmap = removeWmAfterBmp,
                        removeWmStatusText = removeWmStatus,
                        onOptionsChange = { options = it },
                        onPageOrderChange = { pageOrder = it },
                        onToggleDeletePage = { pIdx ->
                            deletedPages = if (deletedPages.contains(pIdx)) deletedPages - pIdx else deletedPages + pIdx
                        },
                        onOpenSignaturePad = { showSignaturePad = true },
                        modifier = Modifier.widthIn(max = 760.dp)
                    )
                }

                // Process & Download CTA
                item {
                    Button(
                        enabled = canProcess,
                        onClick = { runTool() },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StudioEmerald, contentColor = Color.White),
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .fillMaxWidth()
                            .heightIn(min = 58.dp)
                            .testTag("tool_process_button")
                    ) {
                        if (isProcessing) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("Processing offline…", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("Process & Download", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (errorMessage != null) {
                item {
                    Surface(
                        color = Color(0xFFFEF2F2),
                        border = BorderStroke(1.dp, BusinessRed.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            color = BusinessRed,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            // Step 3: Result Summary Card with Animated Size Comparison Bar & Inline Rename
            result?.let { res ->
                item {
                    val cmp = remember(res.inputBytes, res.outputBytes) {
                        FileMetricsHelper.compareSizes(res.inputBytes, res.outputBytes)
                    }
                    val animRatio by animateFloatAsState(
                        targetValue = cmp.barRatio,
                        animationSpec = tween(480),
                        label = "sizeBarFill"
                    )
                    Surface(
                        modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth().testTag("tool_result_card"),
                        shape = RoundedCornerShape(16.dp),
                        color = StudioEmeraldBg,
                        border = BorderStroke(1.5.dp, StudioEmerald)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StudioEmerald, modifier = Modifier.size(28.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Ready & Saved to Device!", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = StudioEmeraldDark)
                                    Text(res.displayName, style = MaterialTheme.typography.bodySmall, color = LightTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Surface(
                                    color = if (cmp.isSmaller) StudioEmerald else Color.White,
                                    shape = RoundedCornerShape(50),
                                    border = if (cmp.isSmaller) null else BorderStroke(1.dp, LightOutline)
                                ) {
                                    Text(
                                        text = cmp.badgeLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = if (cmp.isSmaller) Color.White else LightTextPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            // Visual Before -> After Size Comparison Bar
                            Surface(
                                color = Color.White,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, StudioEmerald.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth().testTag("result_size_comparison_bar")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Before: ${cmp.beforeLabel}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                            color = LightTextMuted
                                        )
                                        Text(
                                            text = "After: ${cmp.afterLabel} • ${res.pageCount} page(s)",
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = StudioEmeraldDark
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(10.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(Color(0xFFE2E8F0))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(animRatio)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(50))
                                                .background(if (cmp.isSmaller) StudioEmerald else Color(0xFF0E7490))
                                        )
                                    }
                                    Text(
                                        text = "Saved to: ${res.savedLocation}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LightTextSecondary
                                    )
                                }
                            }

                            // Inline Output Rename Control
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = renameDraft,
                                    onValueChange = { renameDraft = it },
                                    label = { Text("Change output file name") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = Color.White,
                                        unfocusedContainerColor = Color.White
                                    ),
                                    modifier = Modifier.weight(1f).testTag("result_rename_input")
                                )
                                Button(
                                    enabled = renameDraft.isNotBlank(),
                                    onClick = {
                                        scope.launch {
                                            val updated = OfflinePdfEngine.renameExportedFile(
                                                context, res.file, renameDraft, res.mimeType
                                            )
                                            if (updated != null) {
                                                result = updated.copy(
                                                    pageCount = res.pageCount,
                                                    inputBytes = res.inputBytes,
                                                    previewText = res.previewText
                                                )
                                                statusNote = "Saved new copy as ${updated.displayName}"
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = StudioEmeraldDark, contentColor = Color.White),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.heightIn(min = 52.dp).testTag("result_rename_button")
                                ) {
                                    Text("Rename", fontWeight = FontWeight.Bold)
                                }
                            }

                            statusNote?.let { note ->
                                Text(note, style = MaterialTheme.typography.labelMedium, color = StudioEmeraldDark, fontWeight = FontWeight.SemiBold)
                            }

                            res.previewText?.let { preview ->
                                Surface(
                                    color = Color.White,
                                    border = BorderStroke(1.dp, LightOutline),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = preview.take(1200),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = LightTextPrimary
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(preview))
                                                statusNote = "Extracted text copied to clipboard!"
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.heightIn(min = 48.dp).testTag("result_copy_text_button")
                                        ) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Copy Text", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { OfflinePdfEngine.shareFile(context, res.file, res.mimeType) },
                                    colors = ButtonDefaults.buttonColors(containerColor = StudioEmerald, contentColor = Color.White),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("tool_share_button")
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Share", fontWeight = FontWeight.Bold)
                                }
                                if (res.mimeType == "application/pdf") {
                                    OutlinedButton(
                                        onClick = { viewModel.openPdfFileInEditor(context, res.file, res.displayName) },
                                        border = BorderStroke(1.2.dp, StudioEmerald),
                                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White, contentColor = StudioEmeraldDark),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("tool_open_editor_button")
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Open in Editor", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                CreatorCreditFooter(textColor = LightTextMuted, modifier = Modifier.padding(vertical = 12.dp))
            }
        }
    }

    if (showSignaturePad) {
        SignaturePadDialog(
            onSaveSignature = { bmp -> signatureBitmap = bmp },
            onDismiss = { showSignaturePad = false }
        )
    }
}
