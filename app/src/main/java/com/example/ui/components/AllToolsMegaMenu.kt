package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.PdfToolCategory
import com.example.data.model.PdfToolId
import com.example.data.model.PdfToolSpec
import com.example.data.model.PdfToolsCatalog
import com.example.ui.theme.LightOutline
import com.example.ui.theme.LightOutlineSubtle
import com.example.ui.theme.LightTextMuted
import com.example.ui.theme.LightTextPrimary
import com.example.ui.theme.LightTextSecondary
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioEmeraldBg
import com.example.ui.theme.StudioEmeraldDark

@Composable
fun AllToolsMegaMenuDialog(
    recentToolIds: List<PdfToolId>,
    favoriteToolIds: Set<PdfToolId> = emptySet(),
    onToggleFavorite: ((PdfToolId) -> Unit)? = null,
    onSelectTool: (PdfToolSpec) -> Unit,
    onOpenGuide: () -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }

    val filteredTools = remember(query) {
        if (query.isBlank()) PdfToolsCatalog.all
        else PdfToolsCatalog.all.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.description.contains(query, ignoreCase = true) ||
                it.category.title.contains(query, ignoreCase = true)
        }
    }

    val recentTools = remember(recentToolIds) {
        recentToolIds.mapNotNull { id -> PdfToolsCatalog.all.firstOrNull { it.id == id } }.take(5)
    }

    val favoriteTools = remember(favoriteToolIds) {
        PdfToolsCatalog.all.filter { favoriteToolIds.contains(it.id) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x66111827))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.TopCenter
        ) {
            val isWide = maxWidth >= 820.dp
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 1140.dp)
                    .padding(horizontal = if (isWide) 24.dp else 10.dp, vertical = if (isWide) 20.dp else 12.dp)
                    .heightIn(max = maxHeight * 0.9f)
                    .clickable(enabled = false) {},
                shape = RoundedCornerShape(18.dp),
                color = Color.White,
                shadowElevation = 14.dp,
                border = BorderStroke(1.2.dp, LightOutline)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Top Search + Close Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = if (isWide) 20.dp else 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "All PDF Tools (${PdfToolsCatalog.all.size})",
                                style = if (isWide) {
                                    MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                } else {
                                    MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                },
                                color = LightTextPrimary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isWide) "Every tool runs 100% locally & offline on your device" else "100% local & offline",
                                style = MaterialTheme.typography.bodySmall,
                                color = LightTextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onOpenGuide()
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.2.dp, StudioEmerald.copy(alpha = 0.5f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = StudioEmeraldBg,
                                contentColor = StudioEmeraldDark
                            ),
                            contentPadding = PaddingValues(horizontal = if (isWide) 14.dp else 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("mega_menu_guide_button")
                        ) {
                            Icon(Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = if (isWide) "How-To Guide" else "Guide",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("mega_menu_close")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close all tools menu", tint = LightTextPrimary)
                        }
                    }

                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search tools (merge, sign, compress, watermark, rotate…)", color = LightTextMuted) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = LightTextSecondary) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear search", tint = LightTextSecondary)
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = StudioEmerald,
                            unfocusedBorderColor = LightOutline,
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color(0xFFF8FAFC)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .testTag("mega_menu_search")
                    )

                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = LightOutlineSubtle)

                    // Multi-Column Categorized Grid matching user's Sejda screenshot
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        if (isWide && query.isBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(18.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                // Column 1: FAVORITES + RECENT
                                Column(
                                    modifier = Modifier.weight(0.95f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (favoriteTools.isNotEmpty()) {
                                        Text(
                                            "FAVORITES ★",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.8.sp
                                            ),
                                            color = Color(0xFFB45309),
                                            modifier = Modifier.padding(bottom = 2.dp)
                                        )
                                        favoriteTools.forEach { tool ->
                                            MegaMenuToolRow(
                                                tool = tool,
                                                isFavorite = true,
                                                onToggleFavorite = onToggleFavorite?.let { fn -> { fn(tool.id) } },
                                                onClick = { onSelectTool(tool) }
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.padding(bottom = 4.dp)
                                    ) {
                                        Text(
                                            "RECENT",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.8.sp
                                            ),
                                            color = LightTextMuted
                                        )
                                        Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(14.dp), tint = LightTextMuted)
                                    }
                                    val recents = if (recentTools.isNotEmpty()) recentTools else PdfToolsCatalog.shortcuts.take(5)
                                    recents.forEach { tool ->
                                        MegaMenuToolRow(
                                            tool = tool,
                                            isFavorite = favoriteToolIds.contains(tool.id),
                                            onToggleFavorite = onToggleFavorite?.let { fn -> { fn(tool.id) } },
                                            onClick = { onSelectTool(tool) }
                                        )
                                    }
                                }

                                // Column 2: MERGE + SPLIT
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    MegaCategoryBlock(PdfToolCategory.MERGE, favoriteToolIds, onToggleFavorite, onSelectTool)
                                    MegaCategoryBlock(PdfToolCategory.SPLIT, favoriteToolIds, onToggleFavorite, onSelectTool)
                                }

                                // Column 3: EDIT & SIGN + COMPRESS + SECURITY
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    MegaCategoryBlock(PdfToolCategory.EDIT_SIGN, favoriteToolIds, onToggleFavorite, onSelectTool)
                                    MegaCategoryBlock(PdfToolCategory.COMPRESS, favoriteToolIds, onToggleFavorite, onSelectTool)
                                    MegaCategoryBlock(PdfToolCategory.SECURITY, favoriteToolIds, onToggleFavorite, onSelectTool)
                                }

                                // Column 4: CONVERT FROM + CONVERT TO
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    MegaCategoryBlock(PdfToolCategory.CONVERT_FROM, favoriteToolIds, onToggleFavorite, onSelectTool)
                                    MegaCategoryBlock(PdfToolCategory.CONVERT_TO, favoriteToolIds, onToggleFavorite, onSelectTool)
                                }

                                // Column 5: OTHER
                                Column(
                                    modifier = Modifier.weight(1.1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    MegaCategoryBlock(PdfToolCategory.OTHER, favoriteToolIds, onToggleFavorite, onSelectTool)
                                }
                            }
                        } else {
                            // Compact mobile / search results view
                            if (query.isBlank() && favoriteTools.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        "FAVORITES ★",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                        color = Color(0xFFB45309)
                                    )
                                    favoriteTools.forEach { tool ->
                                        MegaMenuToolRow(
                                            tool = tool,
                                            isFavorite = true,
                                            onToggleFavorite = onToggleFavorite?.let { fn -> { fn(tool.id) } },
                                            onClick = { onSelectTool(tool) }
                                        )
                                    }
                                }
                                HorizontalDivider(color = LightOutlineSubtle)
                            }
                            if (query.isBlank() && recentTools.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        "RECENT",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                        color = LightTextMuted
                                    )
                                    recentTools.forEach { tool ->
                                        MegaMenuToolRow(
                                            tool = tool,
                                            isFavorite = favoriteToolIds.contains(tool.id),
                                            onToggleFavorite = onToggleFavorite?.let { fn -> { fn(tool.id) } },
                                            onClick = { onSelectTool(tool) }
                                        )
                                    }
                                }
                                HorizontalDivider(color = LightOutlineSubtle)
                            }
                            val categories = filteredTools.map { it.category }.distinct()
                            if (categories.isEmpty()) {
                                Text(
                                    text = "No tools matched \"$query\".",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = LightTextSecondary,
                                    modifier = Modifier.padding(vertical = 20.dp)
                                )
                            } else {
                                categories.forEach { cat ->
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = cat.title,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.8.sp
                                            ),
                                            color = LightTextMuted,
                                            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                                        )
                                        filteredTools.filter { it.category == cat }.forEach { tool ->
                                            MegaMenuToolRow(
                                                tool = tool,
                                                isFavorite = favoriteToolIds.contains(tool.id),
                                                onToggleFavorite = onToggleFavorite?.let { fn -> { fn(tool.id) } },
                                                onClick = { onSelectTool(tool) }
                                            )
                                        }
                                    }
                                }
                            }

                            if (!isWide) {
                                Button(
                                    onClick = {
                                        onDismiss()
                                        onOpenGuide()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = StudioEmerald, contentColor = Color.White),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 50.dp)
                                ) {
                                    Icon(Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Open How-To Guide", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MegaCategoryBlock(
    category: PdfToolCategory,
    favoriteToolIds: Set<PdfToolId>,
    onToggleFavorite: ((PdfToolId) -> Unit)?,
    onSelectTool: (PdfToolSpec) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = category.title,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            ),
            color = LightTextMuted,
            modifier = Modifier.padding(bottom = 3.dp)
        )
        PdfToolsCatalog.byCategory(category).forEach { tool ->
            MegaMenuToolRow(
                tool = tool,
                isFavorite = favoriteToolIds.contains(tool.id),
                onToggleFavorite = onToggleFavorite?.let { fn -> { fn(tool.id) } },
                onClick = { onSelectTool(tool) }
            )
        }
    }
}

@Composable
private fun MegaMenuToolRow(
    tool: PdfToolSpec,
    isFavorite: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(start = 6.dp, end = 0.dp, top = 4.dp, bottom = 4.dp)
            .testTag("mega_tool_${tool.id.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(tool.category.circleBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = tool.icon,
                contentDescription = null,
                tint = tool.category.iconTint,
                modifier = Modifier.size(17.dp)
            )
        }
        Text(
            text = tool.title,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = LightTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (onToggleFavorite != null) {
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.testTag("mega_fav_${tool.id.name.lowercase()}")
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = if (isFavorite) "Unstar ${tool.title}" else "Star ${tool.title}",
                    tint = if (isFavorite) Color(0xFFB45309) else LightTextMuted.copy(alpha = 0.6f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
