package com.example.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DocumentFormatState
import com.example.data.model.EditorPalette
import com.example.data.model.ExportFormat
import com.example.data.model.PageSizePreset
import com.example.data.model.PdfTextAnnotation
import com.example.data.model.colorLongToCompose
import com.example.data.model.colorLongToHex
import com.example.util.RichTextHelper
import java.io.File
import kotlin.math.roundToInt

@Composable
fun ColorPickerDialog(
    title: String,
    swatches: List<Pair<String, Long>>,
    currentArgb: Long,
    onSelect: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var hexInput by remember(currentArgb) {
        mutableStateOf(
            if (((currentArgb ushr 24) and 0xFFL) == 0L) ""
            else colorLongToHex(currentArgb)
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // Curated 4-column swatch grid
                val chunked = swatches.chunked(4)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    chunked.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            row.forEach { (name, argb) ->
                                val isNone = ((argb ushr 24) and 0xFFL) == 0L
                                val selected = currentArgb == argb
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            onSelect(argb)
                                            onDismiss()
                                        }
                                        .padding(vertical = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isNone) MaterialTheme.colorScheme.surfaceVariant
                                                else colorLongToCompose(argb)
                                            )
                                            .border(
                                                width = if (selected) 3.dp else 1.dp,
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                                shape = CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isNone) {
                                            Icon(Icons.Default.Block, contentDescription = name, modifier = Modifier.size(16.dp))
                                        } else if (selected) {
                                            val light = argb == 0xFFFFFFFFL || argb == 0xFFFEF08AL || argb == 0xFFBAE6FDL || argb == 0xFFA7F3D0L
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = name,
                                                modifier = Modifier.size(16.dp),
                                                tint = if (light) Color(0xFF14181F) else Color.White
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = name.substringBefore(" "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { if (it.length <= 7) hexInput = it },
                        label = { Text("Custom Hex") },
                        placeholder = { Text("#0B63CE") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_hex_input"),
                        shape = RoundedCornerShape(10.dp)
                    )
                    Button(
                        onClick = {
                            val clean = hexInput.trim().removePrefix("#")
                            if (clean.length == 6) {
                                clean.toLongOrNull(16)?.let { rgb ->
                                    onSelect(0xFF000000L or rgb)
                                    onDismiss()
                                }
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("apply_hex_button")
                    ) {
                        Text("Apply")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun LayoutAndTextToolsDialog(
    formatState: DocumentFormatState,
    onUpdateLineSpacing: (Float) -> Unit,
    onUpdateLetterSpacing: (Float) -> Unit,
    onUpdateMargin: (Float) -> Unit,
    onUpdatePageSize: (PageSizePreset) -> Unit,
    onUpdatePaperColor: (Long) -> Unit,
    onUpdateHeaderFooter: (String, String, Boolean) -> Unit,
    onTransformText: (String, (String) -> String) -> Unit,
    onInsertSnippet: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var header by remember(formatState.headerText) { mutableStateOf(formatState.headerText) }
    var footer by remember(formatState.footerText) { mutableStateOf(formatState.footerText) }
    var showPageNum by remember(formatState.showPageNumbers) { mutableStateOf(formatState.showPageNumbers) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Typography & Page Setup", style = MaterialTheme.typography.titleMedium)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Spacing Sliders
                Text("Line Spacing: ${String.format("%.2f", formatState.lineHeightMultiplier)}x", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = formatState.lineHeightMultiplier,
                    onValueChange = onUpdateLineSpacing,
                    valueRange = 1.0f..2.4f
                )

                Text("Letter Spacing: ${String.format("%.1f", formatState.letterSpacingSp)} sp", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = formatState.letterSpacingSp,
                    onValueChange = onUpdateLetterSpacing,
                    valueRange = -0.5f..4.0f
                )

                Text("Page Margins: ${formatState.pageMarginPt.roundToInt()} pt", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = formatState.pageMarginPt,
                    onValueChange = onUpdateMargin,
                    valueRange = 20f..80f
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Page Size
                Text("Page Size", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PageSizePreset.entries.forEach { preset ->
                        FilterChip(
                            selected = formatState.pageSize == preset,
                            onClick = { onUpdatePageSize(preset) },
                            label = { Text(preset.label) }
                        )
                    }
                }

                // Paper Tint
                Text("Paper Background", style = MaterialTheme.typography.labelLarge)
                QuickColorSwatchRow(
                    swatches = EditorPalette.paperColors,
                    selectedArgb = formatState.paperColorArgb,
                    onSelect = onUpdatePaperColor
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Pro Text Case & Cleanup
                Text("Quick Text Tools (selection or whole doc)", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { onTransformText("UPPERCASE") { it.uppercase() } },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                    ) { Text("ABC", fontSize = 11.sp) }
                    OutlinedButton(
                        onClick = { onTransformText("lowercase") { it.lowercase() } },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                    ) { Text("abc", fontSize = 11.sp) }
                    OutlinedButton(
                        onClick = { onTransformText("Title Case") { RichTextHelper.toTitleCase(it) } },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                    ) { Text("Title", fontSize = 11.sp) }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { onTransformText("Clean Spaces") { it.replace(Regex("[ \\t]{2,}"), " ").replace(Regex("\\n{3,}"), "\n\n") } },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                    ) { Text("Trim Spaces", fontSize = 11.sp) }
                    OutlinedButton(
                        onClick = { onInsertSnippet("\n${RichTextHelper.formattedToday()}\n") },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                    ) { Text("+ Date", fontSize = 11.sp) }
                    OutlinedButton(
                        onClick = { onInsertSnippet("\n____________________________\nSignature / Date\n") },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                    ) { Text("+ Sign Line", fontSize = 11.sp) }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Header & Footer
                Text("PDF Header & Footer", style = MaterialTheme.typography.labelLarge)
                OutlinedTextField(
                    value = header,
                    onValueChange = { header = it },
                    label = { Text("Header text") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )
                OutlinedTextField(
                    value = footer,
                    onValueChange = { footer = it },
                    label = { Text("Footer text") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Show Page Numbers", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = showPageNum, onCheckedChange = { showPageNum = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onUpdateHeaderFooter(header.trim(), footer.trim(), showPageNum)
                    onDismiss()
                },
                modifier = Modifier.testTag("save_layout_settings_button")
            ) {
                Text("Done")
            }
        }
    )
}

@Composable
fun ExportDownloadDialog(
    fileName: String,
    isExporting: Boolean,
    lastExported: Pair<File, ExportFormat>?,
    isPdfCanvasMode: Boolean,
    onQuickDownload: (ExportFormat) -> Unit,
    onSaveAsPicker: (ExportFormat) -> Unit,
    onShare: (ExportFormat) -> Unit,
    onOpenLastExport: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedFormat by remember { mutableStateOf(ExportFormat.PDF) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Download, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Text("Download Document", style = MaterialTheme.typography.titleMedium)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isPdfCanvasMode && selectedFormat == ExportFormat.PDF) {
                        "Exports your PDF with all text boxes, whiteouts, and highlights flattened cleanly."
                    } else {
                        "Choose a format to download '$fileName' instantly:"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                ExportFormat.entries.forEach { fmt ->
                    val selected = selectedFormat == fmt
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_format_${fmt.extension}")
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedFormat = fmt },
                        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = when (fmt) {
                                    ExportFormat.PDF -> Icons.Default.PictureAsPdf
                                    ExportFormat.HTML -> Icons.Default.Language
                                    ExportFormat.TXT -> Icons.Default.Description
                                },
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(fmt.label, style = MaterialTheme.typography.titleSmall)
                                Text(fmt.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (selected) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                // Primary instant download action
                Button(
                    onClick = { onQuickDownload(selectedFormat) },
                    enabled = !isExporting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("export_quick_download_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                ) {
                    if (isExporting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onSecondary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Generating…")
                    } else {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Download to Device", fontWeight = FontWeight.Bold)
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onSaveAsPicker(selectedFormat) },
                        enabled = !isExporting,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_save_as_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save As…", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { onShare(selectedFormat) },
                        enabled = !isExporting,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_share_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share", maxLines = 1)
                    }
                }

                if (lastExported != null) {
                    TextButton(
                        onClick = onOpenLastExport,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open '${lastExported.first.name}'", maxLines = 1)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun EditPdfAnnotationDialog(
    annotation: PdfTextAnnotation,
    onSave: (String, Float) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember(annotation.id) { mutableStateOf(annotation.text) }
    var widthFrac by remember(annotation.id) { mutableStateOf(annotation.widthFraction) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit PDF Text Box", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text("Text content") },
                    minLines = 2,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pdf_annotation_text_input"),
                    shape = RoundedCornerShape(10.dp)
                )
                Text("Box Width: ${(widthFrac * 100).roundToInt()}% of page", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = widthFrac,
                    onValueChange = { widthFrac = it },
                    valueRange = 0.16f..0.92f
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    onDelete()
                    onDismiss()
                },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Delete")
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(draft.ifBlank { " " }, widthFrac)
                    onDismiss()
                },
                modifier = Modifier.testTag("pdf_annotation_save_button")
            ) {
                Text("Apply")
            }
        }
    )
}
