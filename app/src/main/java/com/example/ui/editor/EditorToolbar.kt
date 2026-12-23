package com.example.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DocumentFormatState
import com.example.data.model.EditorAlign
import com.example.data.model.EditorFont
import com.example.data.model.EditorMode
import com.example.data.model.EditorPalette
import com.example.data.model.PdfTextAnnotation
import com.example.data.model.PdfTool
import com.example.data.model.colorLongToCompose
import kotlin.math.roundToInt

@Composable
fun ProFormattingRibbon(
    formatState: DocumentFormatState,
    editorMode: EditorMode,
    activePdfTool: PdfTool,
    selectedAnnotation: PdfTextAnnotation?,
    hasTextSelection: Boolean,
    isCompact: Boolean,
    onSelectFont: (EditorFont) -> Unit,
    onStepFontSize: (Float) -> Unit,
    onSelectFontSize: (Float) -> Unit,
    onToggleBold: () -> Unit,
    onToggleItalic: () -> Unit,
    onToggleUnderline: () -> Unit,
    onToggleStrikethrough: () -> Unit,
    onSelectAlignment: (EditorAlign) -> Unit,
    onOpenTextColorPicker: () -> Unit,
    onOpenHighlightPicker: () -> Unit,
    onOpenLayoutTools: () -> Unit,
    onToggleBulletList: () -> Unit,
    onToggleNumberedList: () -> Unit,
    onClearFormatting: () -> Unit,
    onSelectPdfTool: (PdfTool) -> Unit,
    hasRealPdf: Boolean = false,
    onSwitchMode: ((EditorMode) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val activeFontKey = if (editorMode == EditorMode.PDF_CANVAS && selectedAnnotation != null) {
        selectedAnnotation.fontKey
    } else formatState.fontKey
    val activeFont = EditorFont.fromKey(activeFontKey)

    val activeSize = if (editorMode == EditorMode.PDF_CANVAS && selectedAnnotation != null) {
        selectedAnnotation.fontSizePt
    } else formatState.fontSizeSp

    val activeTextColor = if (editorMode == EditorMode.PDF_CANVAS && selectedAnnotation != null) {
        selectedAnnotation.textColorArgb
    } else formatState.textColorArgb

    val activeHighlight = if (editorMode == EditorMode.PDF_CANVAS && selectedAnnotation != null) {
        selectedAnnotation.backgroundColorArgb
    } else formatState.highlightColorArgb

    val isBold = if (editorMode == EditorMode.PDF_CANVAS && selectedAnnotation != null) {
        selectedAnnotation.isBold
    } else formatState.isBold

    val isItalic = if (editorMode == EditorMode.PDF_CANVAS && selectedAnnotation != null) {
        selectedAnnotation.isItalic
    } else formatState.isItalic

    val isUnderline = if (editorMode == EditorMode.PDF_CANVAS && selectedAnnotation != null) {
        selectedAnnotation.isUnderline
    } else formatState.isUnderline

    val activeAlign = if (editorMode == EditorMode.PDF_CANVAS && selectedAnnotation != null) {
        selectedAnnotation.alignment
    } else formatState.alignment

    var showFontMenu by remember { mutableStateOf(false) }
    var showSizeMenu by remember { mutableStateOf(false) }
    var showAlignMenu by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Optional PDF Tool Strip when editing a real PDF
            if (editorMode == EditorMode.PDF_CANVAS || (isCompact && hasRealPdf && onSwitchMode != null)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isCompact && hasRealPdf && onSwitchMode != null) {
                        FilterChip(
                            selected = false,
                            onClick = {
                                onSwitchMode(
                                    if (editorMode == EditorMode.PDF_CANVAS) EditorMode.PRO_TEXT
                                    else EditorMode.PDF_CANVAS
                                )
                            },
                            label = {
                                Text(
                                    if (editorMode == EditorMode.PDF_CANVAS) "Pro Text" else "PDF Canvas",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    if (editorMode == EditorMode.PDF_CANVAS) Icons.Default.Description else Icons.Default.PictureAsPdf,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                    if (editorMode == EditorMode.PDF_CANVAS) {
                    PdfToolChip(
                        label = "Select",
                        icon = Icons.Default.TouchApp,
                        selected = activePdfTool == PdfTool.SELECT,
                        onClick = { onSelectPdfTool(PdfTool.SELECT) },
                        tag = "pdf_tool_select"
                    )
                    PdfToolChip(
                        label = "Add Text",
                        icon = Icons.Default.TextFields,
                        selected = activePdfTool == PdfTool.ADD_TEXT,
                        onClick = { onSelectPdfTool(PdfTool.ADD_TEXT) },
                        tag = "pdf_tool_add_text"
                    )
                    PdfToolChip(
                        label = "Whiteout",
                        icon = Icons.Default.AutoFixNormal,
                        selected = activePdfTool == PdfTool.WHITEOUT,
                        onClick = { onSelectPdfTool(PdfTool.WHITEOUT) },
                        tag = "pdf_tool_whiteout"
                    )
                    PdfToolChip(
                        label = "Highlight",
                        icon = Icons.Default.BorderColor,
                        selected = activePdfTool == PdfTool.HIGHLIGHT,
                        onClick = { onSelectPdfTool(PdfTool.HIGHLIGHT) },
                        tag = "pdf_tool_highlight"
                    )
                    if (!isCompact && activePdfTool != PdfTool.SELECT) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when (activePdfTool) {
                                PdfTool.ADD_TEXT -> "Tap anywhere on the PDF page to place editable text"
                                PdfTool.WHITEOUT -> "Tap the page to drop a white cover block"
                                PdfTool.HIGHLIGHT -> "Tap the page to drop a highlight bar"
                                else -> ""
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            // Main Pro Typography Ribbon
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Scope indicator badge on wide screens
                if (!isCompact) {
                    Surface(
                        color = if (hasTextSelection || selectedAnnotation != null) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = when {
                                editorMode == EditorMode.PDF_CANVAS && selectedAnnotation != null -> "Text Box"
                                hasTextSelection -> "Selection"
                                else -> "Document"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasTextSelection || selectedAnnotation != null) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                    RibbonDivider()
                }

                // Font Family Dropdown
                Box {
                    Surface(
                        modifier = Modifier
                            .testTag("toolbar_font_family")
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showFontMenu = true },
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = activeFont.displayName,
                                fontFamily = activeFont.composeFamily(),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 92.dp)
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Choose font",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showFontMenu,
                        onDismissRequest = { showFontMenu = false }
                    ) {
                        EditorFont.entries.forEach { font ->
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = font.displayName,
                                            fontFamily = font.composeFamily(),
                                            fontSize = 15.sp,
                                            fontWeight = if (font == activeFont) FontWeight.Bold else FontWeight.Normal
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            text = font.category,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                },
                                leadingIcon = if (font == activeFont) {
                                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                onClick = {
                                    onSelectFont(font)
                                    showFontMenu = false
                                }
                            )
                        }
                    }
                }

                // Font Size Stepper (- 15 +) with dropdown presets
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onStepFontSize(-1f) },
                            modifier = Modifier.testTag("toolbar_font_size_minus")
                        ) {
                            Icon(
                                Icons.Default.Remove,
                                contentDescription = "Decrease font size",
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Box {
                            Text(
                                text = "${activeSize.roundToInt()}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .testTag("toolbar_font_size_value")
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { showSizeMenu = true }
                                    .padding(horizontal = 6.dp, vertical = 10.dp)
                            )
                            DropdownMenu(
                                expanded = showSizeMenu,
                                onDismissRequest = { showSizeMenu = false }
                            ) {
                                EditorPalette.fontSizePresets.forEach { pt ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "${pt.roundToInt()} pt",
                                                fontWeight = if (pt.roundToInt() == activeSize.roundToInt()) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            onSelectFontSize(pt)
                                            showSizeMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = { onStepFontSize(1f) },
                            modifier = Modifier.testTag("toolbar_font_size_plus")
                        ) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = "Increase font size",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                RibbonDivider()

                // Bold / Italic / Underline / Strike
                ToggleFormatButton(
                    icon = Icons.Default.FormatBold,
                    contentDescription = "Bold",
                    active = isBold,
                    onClick = onToggleBold,
                    tag = "toolbar_bold"
                )
                ToggleFormatButton(
                    icon = Icons.Default.FormatItalic,
                    contentDescription = "Italic",
                    active = isItalic,
                    onClick = onToggleItalic,
                    tag = "toolbar_italic"
                )
                ToggleFormatButton(
                    icon = Icons.Default.FormatUnderlined,
                    contentDescription = "Underline",
                    active = isUnderline,
                    onClick = onToggleUnderline,
                    tag = "toolbar_underline"
                )
                if (editorMode == EditorMode.PRO_TEXT) {
                    ToggleFormatButton(
                        icon = Icons.Default.FormatStrikethrough,
                        contentDescription = "Strikethrough",
                        active = formatState.isStrikethrough,
                        onClick = onToggleStrikethrough,
                        tag = "toolbar_strike"
                    )
                }

                RibbonDivider()

                // Text Color Button with live swatch bar
                ColorIndicatorButton(
                    icon = Icons.Default.FormatColorText,
                    indicatorColor = colorLongToCompose(activeTextColor),
                    contentDescription = "Text color",
                    onClick = onOpenTextColorPicker,
                    tag = "toolbar_text_color"
                )

                // Highlight / Fill Color Button
                val hlAlpha = (activeHighlight ushr 24) and 0xFFL
                ColorIndicatorButton(
                    icon = Icons.Default.BorderColor,
                    indicatorColor = if (hlAlpha > 0L) colorLongToCompose(activeHighlight) else Color.Transparent,
                    contentDescription = if (editorMode == EditorMode.PDF_CANVAS) "Text box fill color" else "Highlight color",
                    onClick = onOpenHighlightPicker,
                    tag = "toolbar_highlight_color"
                )

                RibbonDivider()

                // Alignment dropdown
                Box {
                    val alignIcon = when (activeAlign) {
                        EditorAlign.LEFT -> Icons.AutoMirrored.Filled.FormatAlignLeft
                        EditorAlign.CENTER -> Icons.Default.FormatAlignCenter
                        EditorAlign.RIGHT -> Icons.AutoMirrored.Filled.FormatAlignRight
                        EditorAlign.JUSTIFY -> Icons.Default.FormatAlignJustify
                    }
                    IconButton(
                        onClick = { showAlignMenu = true },
                        modifier = Modifier.testTag("toolbar_align")
                    ) {
                        Icon(
                            imageVector = alignIcon,
                            contentDescription = "Text alignment",
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    DropdownMenu(
                        expanded = showAlignMenu,
                        onDismissRequest = { showAlignMenu = false }
                    ) {
                        EditorAlign.entries.forEach { align ->
                            val itemIcon = when (align) {
                                EditorAlign.LEFT -> Icons.AutoMirrored.Filled.FormatAlignLeft
                                EditorAlign.CENTER -> Icons.Default.FormatAlignCenter
                                EditorAlign.RIGHT -> Icons.AutoMirrored.Filled.FormatAlignRight
                                EditorAlign.JUSTIFY -> Icons.Default.FormatAlignJustify
                            }
                            DropdownMenuItem(
                                text = { Text(align.label) },
                                leadingIcon = { Icon(itemIcon, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                trailingIcon = if (align == activeAlign) {
                                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                onClick = {
                                    onSelectAlignment(align)
                                    showAlignMenu = false
                                }
                            )
                        }
                    }
                }

                // Lists & Clear Formatting in Pro Text mode
                if (editorMode == EditorMode.PRO_TEXT) {
                    IconButton(
                        onClick = onToggleBulletList,
                        modifier = Modifier.testTag("toolbar_bullets")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.FormatListBulleted,
                            contentDescription = "Bullet list",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onToggleNumberedList,
                        modifier = Modifier.testTag("toolbar_numbered")
                    ) {
                        Icon(
                            Icons.Default.FormatListNumbered,
                            contentDescription = "Numbered list",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onClearFormatting,
                        modifier = Modifier.testTag("toolbar_clear_format")
                    ) {
                        Icon(
                            Icons.Default.FormatClear,
                            contentDescription = "Clear formatting",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                RibbonDivider()

                // More / Spacing / Page Layout button
                Surface(
                    modifier = Modifier
                        .testTag("toolbar_layout_more")
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onOpenLayoutTools() },
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Default.Tune,
                            contentDescription = "Page & text settings",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "Style",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleFormatButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .testTag(tag)
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (active) MaterialTheme.colorScheme.primaryContainer
                else Color.Transparent
            )
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(20.dp),
            tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ColorIndicatorButton(
    icon: ImageVector,
    indicatorColor: Color,
    contentDescription: String,
    onClick: () -> Unit,
    tag: String
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.testTag(tag)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(19.dp),
                tint = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(1.dp))
            Box(
                modifier = Modifier
                    .width(20.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (indicatorColor == Color.Transparent) Color.Transparent else indicatorColor)
                    .border(
                        width = if (indicatorColor == Color.Transparent || indicatorColor == Color.White) 1.dp else 0.dp,
                        color = MaterialTheme.colorScheme.outline,
                        shape = RoundedCornerShape(2.dp)
                    )
            )
        }
    }
}

@Composable
private fun PdfToolChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        leadingIcon = {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
        },
        modifier = Modifier.testTag(tag),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedLeadingIconColor = MaterialTheme.colorScheme.primary
        )
    )
}

@Composable
private fun RibbonDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .width(1.dp)
            .height(24.dp)
            .background(MaterialTheme.colorScheme.outlineVariant)
    )
}

@Composable
fun QuickColorSwatchRow(
    swatches: List<Pair<String, Long>>,
    selectedArgb: Long,
    onSelect: (Long) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        swatches.forEach { (name, argb) ->
            val isNone = ((argb ushr 24) and 0xFFL) == 0L
            val isSelected = selectedArgb == argb
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (isNone) MaterialTheme.colorScheme.surfaceVariant else colorLongToCompose(argb))
                    .border(
                        width = if (isSelected) 2.5.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        shape = CircleShape
                    )
                    .clickable { onSelect(argb) },
                contentAlignment = Alignment.Center
            ) {
                if (isNone) {
                    Icon(
                        Icons.Default.Block,
                        contentDescription = name,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (isSelected) {
                    val isWhite = argb == 0xFFFFFFFFL || argb == 0xFFFEF08AL
                    Icon(
                        Icons.Default.Check,
                        contentDescription = name,
                        modifier = Modifier.size(16.dp),
                        tint = if (isWhite) Color(0xFF14181F) else Color.White
                    )
                }
            }
        }
    }
}
