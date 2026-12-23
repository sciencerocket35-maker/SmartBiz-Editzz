package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.TipsAndUpdates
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
import com.example.data.model.PdfToolCategory
import com.example.data.model.PdfToolSpec
import com.example.data.model.PdfToolsCatalog
import com.example.ui.components.CreatorCreditFooter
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

@Composable
fun GuideScreen(viewModel: SmartBizViewModel) {
    var query by remember { mutableStateOf("") }
    val favoriteToolIds by viewModel.favoriteToolIds.collectAsState()

    BackHandler { viewModel.navigateTo(Screen.Dashboard) }

    val filtered = remember(query) {
        if (query.isBlank()) PdfToolsCatalog.all
        else PdfToolsCatalog.all.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.description.contains(query, ignoreCase = true) ||
                it.category.title.contains(query, ignoreCase = true) ||
                it.guideSteps.any { s -> s.contains(query, ignoreCase = true) }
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
                        modifier = Modifier.testTag("guide_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to home", tint = LightTextPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "How-To Guide",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = LightTextPrimary
                        )
                        Text(
                            text = "Simple step-by-step instructions for all ${PdfToolsCatalog.all.size} tools",
                            style = MaterialTheme.typography.bodySmall,
                            color = LightTextMuted
                        )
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Quick Start Banner
            item {
                Surface(
                    modifier = Modifier.widthIn(max = 880.dp).fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = StudioEmeraldBg,
                    border = BorderStroke(1.2.dp, StudioEmerald.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Start in 3 Easy Steps",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = StudioEmeraldDark
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            QuickStepChip("1", "Pick a Tool", "Open All Tools or star your favorites.", Modifier.weight(1f))
                            QuickStepChip("2", "Upload & Compare", "See file size & live estimate instantly.", Modifier.weight(1f))
                            QuickStepChip("3", "Rename & Save", "Check % saved, rename & download.", Modifier.weight(1f))
                        }
                    }
                }
            }

            // Pro Features & Shortcuts Guide Card
            item {
                Surface(
                    modifier = Modifier.widthIn(max = 880.dp).fillMaxWidth().testTag("guide_pro_tips_card"),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(1.2.dp, LightOutline)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.TipsAndUpdates, contentDescription = null, tint = StudioEmeraldDark, modifier = Modifier.size(20.dp))
                            Text("Pro Features & Shortcuts", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = LightTextPrimary)
                        }
                        Text("• File Size Comparison: Every document card, Editor status bar, and tool result shows exact bytes plus a Before → After progress bar with % saved.", style = MaterialTheme.typography.bodySmall, color = LightTextSecondary)
                        Text("• Live Size Preview: In Compress PDF and PDF to JPG, switch presets or drag quality to preview the estimated output range before running.", style = MaterialTheme.typography.bodySmall, color = LightTextSecondary)
                        Text("• Rename & Duplicate: Use the ⋮ menu on any document to Rename or Duplicate safely. Rename processed outputs right inside the Result card.", style = MaterialTheme.typography.bodySmall, color = LightTextSecondary)
                        Text("• Favorites & Pinning: Tap ★ on any document or tool to pin it to the top and filter with ★ Starred.", style = MaterialTheme.typography.bodySmall, color = LightTextSecondary)
                        Text("• Permanent Redaction & Text Copy: Redact permanently flattens blacked-out areas so hidden text cannot be copied. PDF to Text includes one-tap Copy Text.", style = MaterialTheme.typography.bodySmall, color = LightTextSecondary)
                        Text("• Web Shortcuts & Drag-Drop: On desktop browsers, drag files directly onto any dropzone and use Ctrl+K (All Tools), Ctrl+S (Save), Ctrl+F (Find), and Esc (Close).", style = MaterialTheme.typography.bodySmall, color = LightTextSecondary)
                    }
                }
            }

            // Search bar
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search how to merge, sign, compress, crop…", color = LightTextMuted) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = LightTextSecondary) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = StudioEmerald,
                        unfocusedBorderColor = LightOutline
                    ),
                    modifier = Modifier
                        .widthIn(max = 880.dp)
                        .fillMaxWidth()
                        .testTag("guide_search_input")
                )
            }

            // Grouped Tool Cards
            val grouped = PdfToolCategory.entries.mapNotNull { cat ->
                val list = filtered.filter { it.category == cat }
                if (list.isEmpty()) null else cat to list
            }

            grouped.forEach { (category, tools) ->
                item {
                    Text(
                        text = category.title,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        ),
                        color = LightTextMuted,
                        modifier = Modifier
                            .widthIn(max = 880.dp)
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                    )
                }
                items(tools, key = { it.id.name }) { spec ->
                    GuideToolCard(
                        spec = spec,
                        isFavorite = favoriteToolIds.contains(spec.id),
                        onToggleFavorite = { viewModel.toggleFavoriteTool(spec.id) },
                        onTryTool = { viewModel.openTool(spec) },
                        modifier = Modifier.widthIn(max = 880.dp).fillMaxWidth()
                    )
                }
            }

            // Guest Mode & Offline Tips
            item {
                Surface(
                    modifier = Modifier.widthIn(max = 880.dp).fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(1.2.dp, LightOutline)
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = StudioEmeraldDark, modifier = Modifier.size(22.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Private, Offline & Guest Friendly", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = LightTextPrimary)
                            Text(
                                text = "All PDF editing, merging, signing, splitting, and compression happens directly on your phone or computer. Nothing is uploaded to external servers. Use Guest Mode anytime, and upgrade to a full account later to keep your workspace synced.",
                                style = MaterialTheme.typography.bodySmall,
                                color = LightTextSecondary
                            )
                        }
                    }
                }
            }

            item {
                CreatorCreditFooter(textColor = LightTextMuted, modifier = Modifier.padding(vertical = 12.dp))
            }
        }
    }
}

@Composable
private fun QuickStepChip(
    num: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, StudioEmerald.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(StudioEmerald),
                contentAlignment = Alignment.Center
            ) {
                Text(num, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Text(title, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = LightTextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp), color = LightTextSecondary)
        }
    }
}

@Composable
private fun GuideToolCard(
    spec: PdfToolSpec,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onTryTool: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.2.dp, if (isFavorite) Color(0xFFB45309).copy(alpha = 0.45f) else LightOutline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(spec.category.circleBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(spec.icon, contentDescription = null, tint = spec.category.iconTint, modifier = Modifier.size(20.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(spec.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = LightTextPrimary)
                    Text(spec.description, style = MaterialTheme.typography.bodySmall, color = LightTextSecondary)
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = if (isFavorite) "Unstar tool" else "Star tool",
                        tint = if (isFavorite) Color(0xFFB45309) else LightTextMuted
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                spec.guideSteps.forEachIndexed { i, step ->
                    Text(
                        text = "${i + 1}. $step",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = LightTextPrimary
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                OutlinedButton(
                    onClick = onTryTool,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.2.dp, StudioEmerald.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = StudioEmeraldBg, contentColor = StudioEmeraldDark),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("guide_try_${spec.id.name.lowercase()}")
                ) {
                    Text("Try Tool", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}
