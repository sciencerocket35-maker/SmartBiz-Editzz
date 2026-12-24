package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PageSizePreset
import com.example.data.model.PdfToolId
import com.example.data.model.PdfToolSpec
import com.example.ui.theme.BusinessRed
import com.example.ui.theme.LightOutline
import com.example.ui.theme.LightOutlineSubtle
import com.example.ui.theme.LightTextMuted
import com.example.ui.theme.LightTextPrimary
import com.example.ui.theme.LightTextSecondary
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioEmeraldBg
import com.example.ui.theme.StudioEmeraldDark
import com.example.util.FileMetricsHelper
import com.example.util.NormalizedCropRect
import com.example.util.SignatureScope
import com.example.util.ToolPrecisionLogic
import kotlin.math.roundToInt

data class ToolRunnerOptionsState(
    val pageRanges: String = "",
    val splitChunkSize: Int = 2,
    val compressionLevel: Int = 1, // 0=Light, 1=Balanced, 2=Max
    val rotationDeg: Int = 0,
    val perPageRotations: Map<Int, Int> = emptyMap(),
    val flipHorizontal: Boolean = true,
    val flipVertical: Boolean = false,
    val cropMarginPercent: Int = 0,
    val cropRectsByPage: Map<Int, NormalizedCropRect> = emptyMap(),
    val activeCropPage: Int = 0,
    val targetPageSize: PageSizePreset = PageSizePreset.A4,
    val nUpCount: Int = 2,
    val watermarkText: String = "CONFIDENTIAL",
    val watermarkOpacity: Float = 0.30f,
    val removeWmMode: com.example.util.WatermarkCleanMode = com.example.util.WatermarkCleanMode.AUTO,
    val removeWmSensitivity: Float = 55f,
    val removeWmTargetText: String = "",
    val redactPageIndex: Int = 0,
    val redactXFrac: Float = 0.10f,
    val redactYFrac: Float = 0.22f,
    val redactWFrac: Float = 0.55f,
    val redactHFrac: Float = 0.08f,
    val headerText: String = "",
    val footerText: String = "",
    val pageNumberAtTop: Boolean = false,
    val pageNumberAlign: Int = 1, // 0=Left, 1=Center, 2=Right
    val batesPrefix: String = "INV-",
    val batesStart: Int = 1,
    val jpgQuality: Int = 88,
    val outputBaseName: String = "SmartBiz_Output",
    val metaTitle: String = "",
    val metaAuthor: String = "",
    val signaturePageIndex: Int = 0,
    val signatureScope: SignatureScope = SignatureScope.FIRST,
    val signaturePageSpec: String = "1",
    val signatureSelectedPages: Set<Int> = setOf(0),
    val signatureXFrac: Float = 0.55f,
    val signatureYFrac: Float = 0.72f,
    val signatureWidthFrac: Float = 0.28f
)

@Composable
fun ToolOptionsPanel(
    toolSpec: PdfToolSpec,
    pageCount: Int,
    inputBytes: Long,
    thumbnails: Map<Int, Bitmap>,
    pageOrder: List<Int>,
    deletedPages: Set<Int>,
    signatureBitmap: Bitmap?,
    options: ToolRunnerOptionsState,
    compressionPreviews: Map<Int, com.example.util.ToolOutputResult> = emptyMap(),
    measuringCompressionLevels: Set<Int> = emptySet(),
    removeWmAfterBitmap: Bitmap? = null,
    removeWmStatusText: String? = null,
    onOptionsChange: (ToolRunnerOptionsState) -> Unit,
    onPageOrderChange: (List<Int>) -> Unit,
    onToggleDeletePage: (Int) -> Unit,
    onOpenSignaturePad: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.2.dp, LightOutline)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Tool Options",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = LightTextPrimary
            )

            when (toolSpec.id) {
                PdfToolId.MERGE -> {
                    Text(
                        text = "Files will be combined in the order shown above. Use the Up/Down buttons to reorder before processing.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LightTextSecondary
                    )
                }

                PdfToolId.ALTERNATE_MIX -> {
                    Text(
                        text = "Pages from your uploaded PDFs will be interleaved automatically (A1, B1, A2, B2…) for clean duplex scanning.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LightTextSecondary
                    )
                }

                PdfToolId.ORGANIZE -> {
                    Text(
                        text = "Use arrows to reorder pages, or tap the trash icon to remove unwanted pages.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LightTextSecondary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        itemsIndexed(pageOrder) { idx, origPage ->
                            val bmp = thumbnails[origPage]
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, LightOutline),
                                modifier = Modifier.width(126.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "Page ${origPage + 1}",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(100.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color.White)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(100.dp)
                                                .background(Color.White, RoundedCornerShape(6.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("P${origPage + 1}", color = LightTextMuted, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Text("Page ${origPage + 1}", style = MaterialTheme.typography.labelMedium, color = LightTextPrimary)
                                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                        IconButton(
                                            enabled = idx > 0,
                                            onClick = {
                                                val list = pageOrder.toMutableList()
                                                val item = list.removeAt(idx)
                                                list.add(idx - 1, item)
                                                onPageOrderChange(list)
                                            }
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Move left", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            enabled = pageOrder.size > 1,
                                            onClick = {
                                                val list = pageOrder.toMutableList()
                                                list.removeAt(idx)
                                                onPageOrderChange(list)
                                            }
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Remove page", tint = BusinessRed, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            enabled = idx < pageOrder.lastIndex,
                                            onClick = {
                                                val list = pageOrder.toMutableList()
                                                val item = list.removeAt(idx)
                                                list.add(idx + 1, item)
                                                onPageOrderChange(list)
                                            }
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Move right", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                PdfToolId.DELETE_PAGES -> {
                    Text(
                        text = "Tap pages to mark them for removal (${deletedPages.size} selected).",
                        style = MaterialTheme.typography.bodySmall,
                        color = LightTextSecondary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        itemsIndexed((0 until pageCount).toList()) { _, pIdx ->
                            val isDeleted = deletedPages.contains(pIdx)
                            val bmp = thumbnails[pIdx]
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isDeleted) Color(0xFFFEF2F2) else Color.White,
                                border = BorderStroke(
                                    if (isDeleted) 2.dp else 1.dp,
                                    if (isDeleted) BusinessRed else LightOutline
                                ),
                                modifier = Modifier
                                    .width(106.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onToggleDeletePage(pIdx) }
                                    .testTag("delete_page_$pIdx")
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "Page ${pIdx + 1}",
                                            contentScale = ContentScale.Fit,
                                            alpha = if (isDeleted) 0.4f else 1f,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(92.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(92.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("P${pIdx + 1}", fontWeight = FontWeight.Bold, color = LightTextMuted)
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(
                                            imageVector = if (isDeleted) Icons.Default.Restore else Icons.Default.Delete,
                                            contentDescription = null,
                                            tint = if (isDeleted) BusinessRed else LightTextSecondary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = if (isDeleted) "Remove" else "Page ${pIdx + 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isDeleted) BusinessRed else LightTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                PdfToolId.EXTRACT_PAGES -> {
                    OutlinedTextField(
                        value = options.pageRanges,
                        onValueChange = { onOptionsChange(options.copy(pageRanges = it)) },
                        label = { Text("Pages to extract (e.g. 1, 3-5)") },
                        supportingText = { Text("Leave blank to keep all $pageCount pages.") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("extract_ranges_input"),
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                PdfToolId.SPLIT_BY_PAGES -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Pages per PDF file:", style = MaterialTheme.typography.bodyMedium, color = LightTextPrimary, modifier = Modifier.weight(1f))
                        IconButton(onClick = { onOptionsChange(options.copy(splitChunkSize = (options.splitChunkSize - 1).coerceAtLeast(1))) }) {
                            Icon(Icons.Default.Remove, contentDescription = "Decrease pages per split")
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = StudioEmeraldBg,
                            border = BorderStroke(1.dp, StudioEmerald.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "${options.splitChunkSize}",
                                fontWeight = FontWeight.Bold,
                                color = StudioEmeraldDark,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                        IconButton(onClick = { onOptionsChange(options.copy(splitChunkSize = (options.splitChunkSize + 1).coerceAtMost(pageCount.coerceAtLeast(2)))) }) {
                            Icon(Icons.Default.Add, contentDescription = "Increase pages per split")
                        }
                    }
                }

                PdfToolId.SPLIT_IN_HALF -> {
                    Text(
                        text = "Each double-page spread will be cleanly cut down the vertical center into Left and Right reading-order pages.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LightTextSecondary
                    )
                }

                PdfToolId.COMPRESS -> {
                    val activePreview = compressionPreviews[options.compressionLevel]
                    val activeMeasuring = measuringCompressionLevels.contains(options.compressionLevel)
                    Text("Compression strength (exact measured size):", style = MaterialTheme.typography.labelLarge, color = LightTextPrimary)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0 to "Light (High Q)", 1 to "Balanced", 2 to "Maximum").forEach { (lvl, label) ->
                            val isSelected = options.compressionLevel == lvl
                            val prev = compressionPreviews[lvl]
                            val isBusy = measuringCompressionLevels.contains(lvl)
                            val cmp = prev?.let { FileMetricsHelper.compareSizes(inputBytes, it.outputBytes) }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) StudioEmeraldBg else Color.White,
                                border = BorderStroke(if (isSelected) 1.8.dp else 1.dp, if (isSelected) StudioEmerald else LightOutline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onOptionsChange(options.copy(compressionLevel = lvl)) }
                                    .testTag("compress_preset_$lvl")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = label,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) StudioEmeraldDark else LightTextPrimary
                                    )
                                    if (prev != null && cmp != null) {
                                        Text(
                                            text = "${FileMetricsHelper.formatBytes(prev.outputBytes)}  (${cmp.badgeLabel})",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = when {
                                                cmp.isSmaller -> StudioEmeraldDark
                                                cmp.isSame -> LightTextSecondary
                                                else -> Color(0xFFB45309)
                                            }
                                        )
                                    } else if (isBusy) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            CircularProgressIndicator(strokeWidth = 2.dp, color = StudioEmerald, modifier = Modifier.size(14.dp))
                                            Text("Measuring…", style = MaterialTheme.typography.labelSmall, color = LightTextMuted)
                                        }
                                    } else {
                                        Text("Queued", style = MaterialTheme.typography.labelSmall, color = LightTextMuted)
                                    }
                                }
                            }
                        }
                    }
                    if (inputBytes > 0L) {
                        val cmp = activePreview?.let { FileMetricsHelper.compareSizes(inputBytes, it.outputBytes) }
                        val isLarger = cmp != null && !cmp.isSmaller && !cmp.isSame
                        Surface(
                            color = if (isLarger) Color(0xFFFFFBEB) else StudioEmeraldBg,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (isLarger) Color(0xFFF59E0B) else StudioEmerald.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth().testTag("compress_estimate_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Original: ${FileMetricsHelper.formatBytes(inputBytes)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = LightTextSecondary
                                )
                                Text(
                                    text = when {
                                        activePreview != null && cmp != null ->
                                            if (isLarger) "Already compact • ${FileMetricsHelper.formatBytes(activePreview.outputBytes)}"
                                            else "Exact: ${FileMetricsHelper.formatBytes(activePreview.outputBytes)}"
                                        activeMeasuring -> "Computing exact size…"
                                        else -> "Ready to measure"
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (isLarger) Color(0xFFB45309) else StudioEmeraldDark
                                )
                            }
                        }
                    }
                }

                PdfToolId.FILL_SIGN -> {
                    Button(
                        onClick = onOpenSignaturePad,
                        colors = ButtonDefaults.buttonColors(containerColor = StudioEmeraldBg, contentColor = StudioEmeraldDark),
                        border = BorderStroke(1.2.dp, StudioEmerald.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("open_signature_pad_button")
                    ) {
                        Icon(Icons.Default.Draw, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (signatureBitmap == null) "Create Signature (Draw or Type)" else "Replace Signature", fontWeight = FontWeight.Bold)
                    }
                    SmartSignatureScopeControls(
                        pageCount = pageCount,
                        thumbnails = thumbnails,
                        signatureBitmap = signatureBitmap,
                        scope = options.signatureScope,
                        pageSpec = options.signaturePageSpec,
                        selectedPages = options.signatureSelectedPages,
                        sigXFrac = options.signatureXFrac,
                        sigYFrac = options.signatureYFrac,
                        sigWidthFrac = options.signatureWidthFrac,
                        onScopeChange = { newScope -> onOptionsChange(options.copy(signatureScope = newScope)) },
                        onSpecChange = { newSpec ->
                            val parsed = ToolPrecisionLogic.parseTargetPages(newSpec, pageCount)
                            onOptionsChange(options.copy(signaturePageSpec = newSpec, signatureSelectedPages = parsed))
                        },
                        onTogglePage = { idx ->
                            val cur = ToolPrecisionLogic.resolveSignaturePages(
                                SignatureScope.SPECIFIC, options.signaturePageSpec, options.signatureSelectedPages, pageCount
                            ).toMutableSet()
                            if (idx in cur && cur.size > 1) cur.remove(idx) else cur.add(idx)
                            val sorted = cur.sorted()
                            onOptionsChange(
                                options.copy(
                                    signatureSelectedPages = sorted.toSet(),
                                    signaturePageSpec = sorted.joinToString(", ") { (it + 1).toString() }
                                )
                            )
                        }
                    )
                    SliderRow(
                        label = "Horizontal position: ${(options.signatureXFrac * 100).roundToInt()}%",
                        value = options.signatureXFrac,
                        range = 0.02f..0.78f,
                        onValueChange = { onOptionsChange(options.copy(signatureXFrac = it)) }
                    )
                    SliderRow(
                        label = "Vertical position: ${(options.signatureYFrac * 100).roundToInt()}%",
                        value = options.signatureYFrac,
                        range = 0.05f..0.88f,
                        onValueChange = { onOptionsChange(options.copy(signatureYFrac = it)) }
                    )
                    SliderRow(
                        label = "Signature width: ${(options.signatureWidthFrac * 100).roundToInt()}%",
                        value = options.signatureWidthFrac,
                        range = 0.14f..0.52f,
                        onValueChange = { onOptionsChange(options.copy(signatureWidthFrac = it)) }
                    )
                }

                PdfToolId.WATERMARK -> {
                    OutlinedTextField(
                        value = options.watermarkText,
                        onValueChange = { onOptionsChange(options.copy(watermarkText = it)) },
                        label = { Text("Watermark text") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("watermark_text_input"),
                        shape = RoundedCornerShape(10.dp)
                    )
                    SliderRow(
                        label = "Opacity: ${(options.watermarkOpacity * 100).roundToInt()}%",
                        value = options.watermarkOpacity,
                        range = 0.1f..0.8f,
                        onValueChange = { onOptionsChange(options.copy(watermarkOpacity = it)) }
                    )
                    WatermarkLivePreview(
                        thumbnail = thumbnails[0],
                        watermarkText = options.watermarkText,
                        opacity = options.watermarkOpacity
                    )
                }

                PdfToolId.REMOVE_WATERMARK -> {
                    Text(
                        text = "Mode",
                        style = MaterialTheme.typography.labelLarge,
                        color = LightTextPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        com.example.util.WatermarkCleanMode.entries.forEach { m ->
                            FilterChip(
                                selected = options.removeWmMode == m,
                                onClick = { onOptionsChange(options.copy(removeWmMode = m)) },
                                label = { Text(m.label, maxLines = 1) },
                                modifier = Modifier.testTag("rwm_mode_${m.name.lowercase()}")
                            )
                        }
                    }
                    SliderRow(
                        label = "Strength: ${options.removeWmSensitivity.roundToInt()}%",
                        value = options.removeWmSensitivity,
                        range = 15f..95f,
                        onValueChange = { onOptionsChange(options.copy(removeWmSensitivity = it)) }
                    )
                    OutlinedTextField(
                        value = options.removeWmTargetText,
                        onValueChange = { onOptionsChange(options.copy(removeWmTargetText = it)) },
                        label = { Text("Specific watermark word (optional)") },
                        placeholder = { Text("e.g. CONFIDENTIAL or DRAFT") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("rwm_target_input"),
                        shape = RoundedCornerShape(10.dp)
                    )
                    if (!removeWmStatusText.isNullOrBlank()) {
                        Surface(
                            color = StudioEmeraldBg,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, StudioEmerald.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = removeWmStatusText,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = StudioEmeraldDark,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                    val beforeBmp = thumbnails[0]
                    if (beforeBmp != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("Before", style = MaterialTheme.typography.labelSmall, color = LightTextSecondary)
                                Spacer(Modifier.height(4.dp))
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, LightOutline),
                                    color = Color.White
                                ) {
                                    Image(
                                        bitmap = beforeBmp.asImageBitmap(),
                                        contentDescription = "Page before watermark removal",
                                        modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp),
                                        contentScale = ContentScale.Fit
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("After", style = MaterialTheme.typography.labelSmall, color = StudioEmeraldDark, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp))
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.5.dp, StudioEmerald.copy(alpha = 0.6f)),
                                    color = Color.White
                                ) {
                                    val afterBmp = removeWmAfterBitmap
                                    if (afterBmp != null) {
                                        Image(
                                            bitmap = afterBmp.asImageBitmap(),
                                            contentDescription = "Page after watermark removal",
                                            modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp),
                                            contentScale = ContentScale.Fit
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier.fillMaxWidth().height(160.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                PdfToolId.REDACT -> {
                    Text(
                        text = "A permanent solid-black block will be flattened onto the selected page.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LightTextSecondary
                    )
                    if (pageCount > 1) {
                        SliderRow(
                            label = "Page: ${options.redactPageIndex + 1} of $pageCount",
                            value = options.redactPageIndex.toFloat(),
                            range = 0f..(pageCount - 1).toFloat(),
                            onValueChange = { onOptionsChange(options.copy(redactPageIndex = it.roundToInt())) }
                        )
                    }
                    SliderRow("Left offset: ${(options.redactXFrac * 100).roundToInt()}%", options.redactXFrac, 0f..0.8f) {
                        onOptionsChange(options.copy(redactXFrac = it))
                    }
                    SliderRow("Top offset: ${(options.redactYFrac * 100).roundToInt()}%", options.redactYFrac, 0f..0.9f) {
                        onOptionsChange(options.copy(redactYFrac = it))
                    }
                    SliderRow("Box width: ${(options.redactWFrac * 100).roundToInt()}%", options.redactWFrac, 0.1f..0.95f) {
                        onOptionsChange(options.copy(redactWFrac = it))
                    }
                    SliderRow("Box height: ${(options.redactHFrac * 100).roundToInt()}%", options.redactHFrac, 0.03f..0.35f) {
                        onOptionsChange(options.copy(redactHFrac = it))
                    }
                }

                PdfToolId.FLATTEN, PdfToolId.REMOVE_ANNOTATIONS -> {
                    Text(
                        text = "Pages will be re-rendered cleanly into static, print-ready PDF sheets with no editable overlay layers.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LightTextSecondary
                    )
                }

                PdfToolId.PDF_TO_JPG -> {
                    SliderRow(
                        label = "JPG image quality: ${options.jpgQuality}%",
                        value = options.jpgQuality.toFloat(),
                        range = 40f..95f,
                        onValueChange = { onOptionsChange(options.copy(jpgQuality = it.roundToInt())) }
                    )
                    if (inputBytes > 0L) {
                        val est = FileMetricsHelper.estimateJpgOutputSize(inputBytes, options.jpgQuality)
                        Text(
                            text = "${est.label} (from ${FileMetricsHelper.formatBytes(inputBytes)})",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = StudioEmeraldDark
                        )
                    }
                }

                PdfToolId.PDF_TO_TEXT -> {
                    Text(
                        text = "Extracts readable plain text into a .txt file. Tip: For scanned or compressed PDFs, open the Web Studio (uses pdf.js text layer).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LightTextSecondary
                    )
                }

                PdfToolId.JPG_TO_PDF, PdfToolId.HTML_TO_PDF, PdfToolId.RESIZE -> {
                    Text("Target page size:", style = MaterialTheme.typography.labelLarge, color = LightTextPrimary)
                    ChoiceChipRow(
                        items = PageSizePreset.entries.map { it to it.label },
                        selected = options.targetPageSize,
                        onSelect = { onOptionsChange(options.copy(targetPageSize = it)) }
                    )
                }

                PdfToolId.ROTATE -> {
                    VisualRotateStudio(
                        pageCount = pageCount,
                        thumbnails = thumbnails,
                        perPageRotations = options.perPageRotations,
                        onRotateAll = { delta ->
                            onOptionsChange(
                                options.copy(
                                    perPageRotations = ToolPrecisionLogic.rotateAllPagesMap(options.perPageRotations, pageCount, delta)
                                )
                            )
                        },
                        onResetAll = {
                            onOptionsChange(options.copy(perPageRotations = emptyMap()))
                        },
                        onRotateSingle = { idx, delta ->
                            onOptionsChange(
                                options.copy(
                                    perPageRotations = ToolPrecisionLogic.rotateSinglePageMap(options.perPageRotations, idx, delta)
                                )
                            )
                        }
                    )
                }

                PdfToolId.FLIP -> {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("Mirror horizontally (left ↔ right)", modifier = Modifier.weight(1f), color = LightTextPrimary)
                        Switch(checked = options.flipHorizontal, onCheckedChange = { onOptionsChange(options.copy(flipHorizontal = it)) })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("Mirror vertically (top ↕ bottom)", modifier = Modifier.weight(1f), color = LightTextPrimary)
                        Switch(checked = options.flipVertical, onCheckedChange = { onOptionsChange(options.copy(flipVertical = it)) })
                    }
                }

                PdfToolId.GRAYSCALE -> {
                    Text(
                        text = "Converts every page into crisp, ink-saving black-and-white grayscale.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LightTextSecondary
                    )
                }

                PdfToolId.CROP_MARGINS -> {
                    VisualCropStudio(
                        pageCount = pageCount,
                        thumbnails = thumbnails,
                        cropRectsByPage = options.cropRectsByPage,
                        activePage = options.activeCropPage,
                        onActivePageChange = { idx -> onOptionsChange(options.copy(activeCropPage = idx)) },
                        onUpdatePageCrop = { idx, rect ->
                            onOptionsChange(options.copy(cropRectsByPage = options.cropRectsByPage + (idx to rect)))
                        },
                        onCropAllPages = { rect ->
                            onOptionsChange(options.copy(cropRectsByPage = ToolPrecisionLogic.cloneCropToAllPages(rect, pageCount)))
                        },
                        onResetPage = { idx ->
                            onOptionsChange(options.copy(cropRectsByPage = options.cropRectsByPage - idx))
                        },
                        onResetAll = {
                            onOptionsChange(options.copy(cropRectsByPage = emptyMap()))
                        }
                    )
                }

                PdfToolId.N_UP -> {
                    Text("Pages per sheet:", style = MaterialTheme.typography.labelLarge, color = LightTextPrimary)
                    ChoiceChipRow(
                        items = listOf(2 to "2-up (Landscape)", 4 to "4-up (Portrait)"),
                        selected = options.nUpCount,
                        onSelect = { onOptionsChange(options.copy(nUpCount = it)) }
                    )
                }

                PdfToolId.HEADER_FOOTER -> {
                    OutlinedTextField(
                        value = options.headerText,
                        onValueChange = { onOptionsChange(options.copy(headerText = it)) },
                        label = { Text("Header text (top of every page)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )
                    OutlinedTextField(
                        value = options.footerText,
                        onValueChange = { onOptionsChange(options.copy(footerText = it)) },
                        label = { Text("Footer text (bottom of every page)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                PdfToolId.PAGE_NUMBERS -> {
                    Text("Vertical position:", style = MaterialTheme.typography.labelLarge, color = LightTextPrimary)
                    ChoiceChipRow(
                        items = listOf(false to "Bottom", true to "Top"),
                        selected = options.pageNumberAtTop,
                        onSelect = { onOptionsChange(options.copy(pageNumberAtTop = it)) }
                    )
                    Text("Alignment:", style = MaterialTheme.typography.labelLarge, color = LightTextPrimary)
                    ChoiceChipRow(
                        items = listOf(0 to "Left", 1 to "Center", 2 to "Right"),
                        selected = options.pageNumberAlign,
                        onSelect = { onOptionsChange(options.copy(pageNumberAlign = it)) }
                    )
                }

                PdfToolId.BATES_NUMBERING -> {
                    OutlinedTextField(
                        value = options.batesPrefix,
                        onValueChange = { onOptionsChange(options.copy(batesPrefix = it)) },
                        label = { Text("Prefix (e.g. INV- or CASE-)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )
                    OutlinedTextField(
                        value = options.batesStart.toString(),
                        onValueChange = { v -> onOptionsChange(options.copy(batesStart = v.filter { it.isDigit() }.toIntOrNull()?.coerceAtLeast(1) ?: 1)) },
                        label = { Text("Starting number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                PdfToolId.RENAME_METADATA -> {
                    OutlinedTextField(
                        value = options.metaTitle,
                        onValueChange = { onOptionsChange(options.copy(metaTitle = it)) },
                        label = { Text("Document title (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )
                    OutlinedTextField(
                        value = options.metaAuthor,
                        onValueChange = { onOptionsChange(options.copy(metaAuthor = it)) },
                        label = { Text("Author name (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                PdfToolId.EDIT_PDF -> Unit
            }

            HorizontalDivider(color = LightOutlineSubtle)
            OutlinedTextField(
                value = options.outputBaseName,
                onValueChange = { onOptionsChange(options.copy(outputBaseName = it)) },
                label = { Text("Output file name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("tool_output_name_input"),
                shape = RoundedCornerShape(10.dp)
            )
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = label, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = LightTextPrimary)
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = StudioEmerald,
                activeTrackColor = StudioEmerald,
                inactiveTrackColor = LightOutline
            )
        )
    }
}

@Composable
private fun <T> ChoiceChipRow(
    items: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { (value, label) ->
            val isSelected = value == selected
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isSelected) StudioEmeraldBg else Color.White,
                border = BorderStroke(1.2.dp, if (isSelected) StudioEmerald else LightOutline),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelect(value) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isSelected) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = null,
                            tint = StudioEmeraldDark,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 12.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                        ),
                        color = if (isSelected) StudioEmeraldDark else LightTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
