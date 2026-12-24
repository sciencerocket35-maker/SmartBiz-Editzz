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
import com.example.ui.theme.LightOutline
import com.example.ui.theme.LightOutlineSubtle
import com.example.ui.theme.LightTextPrimary
import com.example.ui.theme.LightTextSecondary
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioEmeraldBg
import com.example.ui.theme.StudioEmeraldDark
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
    drawColorArgb: Long = 0xFF047857L,
    drawStrokeWidth: Float = 3f,
    onDrawColorChange: (Long) -> Unit = {},
    onDrawStrokeWidthChange: (Float) -> Unit = {},
    onTogglePagesSidebar: (() -> Unit)? = null,
    onOpenCleanWatermark: (() -> Unit)? = null,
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
        color = Color.White,
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Sejda-style Centered PDF Tool Bar (Text / Whiteout / Highlight / Select)
            if (editorMode == EditorMode.PDF_CANVAS || (isCompact && hasRealPdf && onSwitchMode != null)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isCompact && hasRealPdf && onSwitchMode != null) {
                            SejdaToolPill(
                                label = if (editorMode == EditorMode.PDF_CANVAS) "Pro Text" else "PDF View",
                                icon = if (editorMode == EditorMode.PDF_CANVAS) Icons.Default.Description else Icons.Default.PictureAsPdf,
                                selected = false,
                                onClick = {
                                    onSwitchMode(
                                        if (editorMode == EditorMode.PDF_CANVAS) EditorMode.PRO_TEXT
                                        else EditorMode.PDF_CANVAS
                                    )
                                },
                                tag = "pdf_mode_toggle_compact"
                            )
                            RibbonDivider()
                        }
                        if (editorMode == EditorMode.PDF_CANVAS) {
                            if (onTogglePagesSidebar != null) {
                                SejdaToolPill(
                                    label = "Pages",
                                    icon = Icons.Default.ViewSidebar,
                                    selected = false,
                                    onClick = onTogglePagesSidebar,
                                    tag = "pdf_pages_toggle"
                                )
                                RibbonDivider()
                            }
                            SejdaToolPill(
                                label = "Edit Text",
                                icon = Icons.Default.EditNote,
                                selected = activePdfTool == PdfTool.EDIT_TEXT,
                                onClick = { onSelectPdfTool(PdfTool.EDIT_TEXT) },
                                tag = "pdf_tool_edit_text"
                            )
                            SejdaToolPill(
                                label = "Select",
                                icon = Icons.Default.NearMe,
                                selected = activePdfTool == PdfTool.SELECT,
                                onClick = { onSelectPdfTool(PdfTool.SELECT) },
                                tag = "pdf_tool_select"
                            )
                            SejdaToolPill(
                                label = "Add Text",
                                icon = Icons.Default.TextFields,
                                selected = activePdfTool == PdfTool.ADD_TEXT,
                                onClick = { onSelectPdfTool(PdfTool.ADD_TEXT) },
                                tag = "pdf_tool_add_text"
                            )
                            SejdaToolPill(
                                label = "Image",
                                icon = Icons.Default.Image,
                                selected = activePdfTool == PdfTool.IMAGE,
                                onClick = { onSelectPdfTool(PdfTool.IMAGE) },
                                tag = "pdf_tool_image"
                            )
                            SejdaToolPill(
                                label = "Whiteout",
                                icon = Icons.Default.AutoFixNormal,
                                selected = activePdfTool == PdfTool.WHITEOUT,
                                onClick = { onSelectPdfTool(PdfTool.WHITEOUT) },
                                tag = "pdf_tool_whiteout"
                            )
                            SejdaToolPill(
                                label = "Highlight",
                                icon = Icons.Default.BorderColor,
                                selected = activePdfTool == PdfTool.HIGHLIGHT,
                                onClick = { onSelectPdfTool(PdfTool.HIGHLIGHT) },
                                tag = "pdf_tool_highlight"
                            )
                            if (onOpenCleanWatermark != null) {
                                SejdaToolPill(
                                    label = "Clean WM",
                                    icon = Icons.Default.AutoFixHigh,
                                    selected = false,
                                    onClick = onOpenCleanWatermark,
                                    tag = "pdf_tool_clean_wm"
                                )
                            }
                            RibbonDivider()
                            SejdaToolPill(
                                label = "Form",
                                icon = Icons.Default.Input,
                                selected = activePdfTool == PdfTool.FORM_TEXT,
                                onClick = { onSelectPdfTool(PdfTool.FORM_TEXT) },
                                tag = "pdf_tool_form_text"
                            )
                            SejdaToolPill(
                                label = "Check",
                                icon = Icons.Default.CheckBox,
                                selected = activePdfTool == PdfTool.FORM_CHECKBOX,
                                onClick = { onSelectPdfTool(PdfTool.FORM_CHECKBOX) },
                                tag = "pdf_tool_form_checkbox"
                            )
                            SejdaToolPill(
                                label = "Radio",
                                icon = Icons.Default.RadioButtonChecked,
                                selected = activePdfTool == PdfTool.FORM_RADIO,
                                onClick = { onSelectPdfTool(PdfTool.FORM_RADIO) },
                                tag = "pdf_tool_form_radio"
                            )
                            RibbonDivider()
                            SejdaToolPill(
                                label = "Draw",
                                icon = Icons.Default.Gesture,
                                selected = activePdfTool == PdfTool.DRAW_PENCIL,
                                onClick = { onSelectPdfTool(PdfTool.DRAW_PENCIL) },
                                tag = "pdf_tool_draw_pencil"
                            )
                            SejdaToolPill(
                                label = "Rect",
                                icon = Icons.Default.CropSquare,
                                selected = activePdfTool == PdfTool.SHAPE_RECT,
                                onClick = { onSelectPdfTool(PdfTool.SHAPE_RECT) },
                                tag = "pdf_tool_shape_rect"
                            )
                            SejdaToolPill(
                                label = "Oval",
                                icon = Icons.Default.RadioButtonUnchecked,
                                selected = activePdfTool == PdfTool.SHAPE_ELLIPSE,
                                onClick = { onSelectPdfTool(PdfTool.SHAPE_ELLIPSE) },
                                tag = "pdf_tool_shape_ellipse"
                            )
                            SejdaToolPill(
                                label = "Line",
                                icon = Icons.Default.HorizontalRule,
                                selected = activePdfTool == PdfTool.SHAPE_LINE,
                                onClick = { onSelectPdfTool(PdfTool.SHAPE_LINE) },
                                tag = "pdf_tool_shape_line"
                            )
                            val isDrawTool = activePdfTool in setOf(
                                PdfTool.DRAW_PENCIL, PdfTool.SHAPE_RECT, PdfTool.SHAPE_ELLIPSE, PdfTool.SHAPE_LINE
                            )
                            if (isDrawTool) {
                                RibbonDivider()
                                val palette = listOf(0xFF047857L, 0xFF111827L, 0xFFDC2626L, 0xFF0B63CEL, 0xFFD97706L)
                                palette.forEach { argb ->
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(colorLongToCompose(argb))
                                            .border(
                                                width = if (drawColorArgb == argb) 2.5.dp else 1.dp,
                                                color = if (drawColorArgb == argb) Color(0xFF0F172A) else Color(0xFFCBD5E1),
                                                shape = CircleShape
                                            )
                                            .clickable { onDrawColorChange(argb) }
                                    )
                                }
                                listOf(2f to "S", 4f to "M", 7f to "L").forEach { (w, lbl) ->
                                    FilterChip(
                                        selected = kotlin.math.abs(drawStrokeWidth - w) < 0.8f,
                                        onClick = { onDrawStrokeWidthChange(w) },
                                        label = { Text(lbl, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                        modifier = Modifier.heightIn(min = 36.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            // Clean Centered Sejda Formatting Strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White),
                contentAlignment = if (isCompact) Alignment.CenterStart else Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (!isCompact) {
                        val scopeText = when {
                            editorMode == EditorMode.PDF_CANVAS && selectedAnnotation != null -> "Text Box"
                            hasTextSelection -> "Selection"
                            else -> "Document"
                        }
                        Surface(
                            color = if (hasTextSelection || selectedAnnotation != null) StudioEmeraldBg else Color(0xFFF4F7FA),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = scopeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hasTextSelection || selectedAnnotation != null) StudioEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                        RibbonDivider()
                    }

                    // Font Family Picker
                    Box {
                        Surface(
                            modifier = Modifier
                                .testTag("toolbar_font_family")
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showFontMenu = true },
                            color = Color.White,
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.2.dp, LightOutline)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = activeFont.displayName,
                                    fontFamily = activeFont.composeFamily(),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = LightTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 98.dp)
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
                            onDismissRequest = { showFontMenu = false },
                            containerColor = Color.White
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
                                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp), tint = StudioEmerald) }
                                    } else null,
                                    onClick = {
                                        onSelectFont(font)
                                        showFontMenu = false
                                    }
                                )
                            }
                        }
                    }

                    // Font Size Stepper (- 15 +)
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onStepFontSize(-1f) },
                                modifier = Modifier.testTag("toolbar_font_size_minus")
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = "Decrease font size", modifier = Modifier.size(17.dp))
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
                                        .padding(horizontal = 4.dp, vertical = 10.dp)
                                )
                                DropdownMenu(
                                    expanded = showSizeMenu,
                                    onDismissRequest = { showSizeMenu = false },
                                    containerColor = Color.White
                                ) {
                                    EditorPalette.fontSizePresets.forEach { pt ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "${pt.roundToInt()} pt",
                                                    fontWeight = if (pt.roundToInt() == activeSize.roundToInt()) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (pt.roundToInt() == activeSize.roundToInt()) StudioEmerald else MaterialTheme.colorScheme.onSurface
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
                                Icon(Icons.Default.Add, contentDescription = "Increase font size", modifier = Modifier.size(17.dp))
                            }
                        }
                    }

                    RibbonDivider()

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

                    ColorIndicatorButton(
                        icon = Icons.Default.FormatColorText,
                        indicatorColor = colorLongToCompose(activeTextColor),
                        contentDescription = "Text color",
                        onClick = onOpenTextColorPicker,
                        tag = "toolbar_text_color"
                    )

                    val hlAlpha = (activeHighlight ushr 24) and 0xFFL
                    ColorIndicatorButton(
                        icon = Icons.Default.BorderColor,
                        indicatorColor = if (hlAlpha > 0L) colorLongToCompose(activeHighlight) else Color.Transparent,
                        contentDescription = if (editorMode == EditorMode.PDF_CANVAS) "Text box fill color" else "Highlight color",
                        onClick = onOpenHighlightPicker,
                        tag = "toolbar_highlight_color"
                    )

                    RibbonDivider()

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
                            onDismissRequest = { showAlignMenu = false },
                            containerColor = Color.White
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
                                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp), tint = StudioEmerald) }
                                    } else null,
                                    onClick = {
                                        onSelectAlignment(align)
                                        showAlignMenu = false
                                    }
                                )
                            }
                        }
                    }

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

                    Surface(
                        modifier = Modifier
                            .testTag("toolbar_layout_more")
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(9.dp))
                            .clickable { onOpenLayoutTools() },
                        color = StudioEmeraldBg,
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.2.dp, StudioEmerald.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                Icons.Default.Tune,
                                contentDescription = "Page & text settings",
                                modifier = Modifier.size(18.dp),
                                tint = StudioEmeraldDark
                            )
                            Text(
                                text = "Page",
                                style = MaterialTheme.typography.labelLarge,
                                color = StudioEmeraldDark
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SejdaToolPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        modifier = Modifier
            .testTag(tag)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() },
        color = if (selected) StudioEmeraldBg else Color.White,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = 1.2.dp,
            color = if (selected) StudioEmerald else LightOutline
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = if (selected) StudioEmeraldDark else LightTextSecondary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) StudioEmeraldDark else LightTextPrimary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
            )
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
            .background(if (active) StudioEmeraldBg else Color.Transparent)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(20.dp),
            tint = if (active) StudioEmerald else MaterialTheme.colorScheme.onSurface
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
private fun RibbonDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .width(1.dp)
            .height(22.dp)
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
                        color = if (isSelected) StudioEmerald else MaterialTheme.colorScheme.outline,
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
