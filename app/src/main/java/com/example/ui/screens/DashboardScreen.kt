package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.database.DocumentEntity
import com.example.ui.components.BrandEmblem
import com.example.ui.components.CreatorCreditFooter
import com.example.ui.theme.DocAccentBg
import com.example.ui.theme.DocAccentBlue
import com.example.ui.theme.PdfAccentBg
import com.example.ui.theme.PdfAccentRed
import com.example.ui.theme.SheetAccentBg
import com.example.ui.theme.SheetAccentGreen
import com.example.ui.viewmodel.SmartBizViewModel
import com.example.util.DocumentTemplates
import java.io.File

@Composable
fun DashboardScreen(viewModel: SmartBizViewModel) {
    val context = LocalContext.current
    val user by viewModel.currentUser.collectAsState()
    val isGuestMode by viewModel.isGuestMode.collectAsState()
    val documents by viewModel.userDocuments.collectAsState()
    val notification by viewModel.editorNotification.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf("All") } // All, PDF, Text
    var showUpgradeDialog by remember { mutableStateOf(false) }
    var dismissUpgradeBanner by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(notification) {
        notification?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearEditorNotification()
        }
    }

    // Zero-permission SAF document opener (works cleanly on mobile, tablet, laptop/Chromebook)
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importFileFromUri(context, it) }
    }

    val filteredDocs = remember(documents, searchQuery, activeFilter) {
        documents.filter { doc ->
            val matchesQuery = searchQuery.isBlank() ||
                doc.fileName.contains(searchQuery, ignoreCase = true) ||
                doc.textContent.contains(searchQuery, ignoreCase = true)
            val isPdf = doc.extension.equals("pdf", ignoreCase = true)
            val matchesFilter = when (activeFilter) {
                "PDF" -> isPdf
                "Text" -> !isPdf
                else -> true
            }
            matchesQuery && matchesFilter
        }
    }

    val openPicker = {
        filePicker.launch(arrayOf("application/pdf", "text/*", "application/octet-stream"))
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 840.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!isWide) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        NavigationBarItem(
                            selected = true,
                            onClick = { },
                            icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                            label = { Text("Studio") }
                        )
                        NavigationBarItem(
                            selected = false,
                            onClick = { viewModel.createFromTemplate(DocumentTemplates.all.first()) },
                            icon = { Icon(Icons.Default.NoteAdd, contentDescription = "New Document") },
                            label = { Text("New Doc") }
                        )
                        NavigationBarItem(
                            selected = false,
                            onClick = openPicker,
                            icon = { Icon(Icons.Default.UploadFile, contentDescription = "Import PDF") },
                            label = { Text("Import") }
                        )
                        NavigationBarItem(
                            selected = false,
                            onClick = { viewModel.signOut() },
                            icon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign Out") },
                            label = { Text(if (isGuestMode) "Exit Guest" else "Exit") }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // Adaptive Navigation Rail on Laptop / Tablet
                if (isWide) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        header = {
                            BrandEmblem(
                                size = 44.dp,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        }
                    ) {
                        NavigationRailItem(
                            selected = true,
                            onClick = { },
                            icon = { Icon(Icons.Default.Home, contentDescription = "Studio") },
                            label = { Text("Studio") }
                        )
                        NavigationRailItem(
                            selected = false,
                            onClick = { viewModel.createFromTemplate(DocumentTemplates.all.first()) },
                            icon = { Icon(Icons.Default.NoteAdd, contentDescription = "New Doc") },
                            label = { Text("New Doc") }
                        )
                        NavigationRailItem(
                            selected = false,
                            onClick = openPicker,
                            icon = { Icon(Icons.Default.UploadFile, contentDescription = "Import PDF") },
                            label = { Text("Import") }
                        )
                        Spacer(Modifier.weight(1f))
                        NavigationRailItem(
                            selected = false,
                            onClick = { viewModel.signOut() },
                            icon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign Out") },
                            label = { Text(if (isGuestMode) "Exit Guest" else "Sign Out") }
                        )
                    }
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }

                // Main Scrollable Workspace
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    // Top Header Bar
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = if (isWide) 28.dp else 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (!isWide) {
                                    BrandEmblem(size = 40.dp)
                                }
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "SmartBiz editz",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (isGuestMode) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                                shape = RoundedCornerShape(50),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(50))
                                                    .clickable { showUpgradeDialog = true }
                                                    .testTag("guest_mode_badge")
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.guest_mode_label),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = if (isGuestMode) "Local Workspace • Saved on device"
                                        else "Pro Text & PDF Studio • ${user?.fullName ?: "Member"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (isWide) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(
                                        onClick = openPicker,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.testTag("header_import_button")
                                    ) {
                                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Import PDF / File")
                                    }
                                    Button(
                                        onClick = { viewModel.createFromTemplate(DocumentTemplates.all.first()) },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.testTag("header_new_doc_button")
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("New Document")
                                    }
                                }
                            } else {
                                val initials = user?.fullName?.split(" ")?.let { parts ->
                                    if (parts.size > 1) "${parts[0].firstOrNull() ?: ""}${parts[1].firstOrNull() ?: ""}"
                                    else parts.firstOrNull()?.take(2) ?: "SB"
                                }?.uppercase() ?: "SB"
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { viewModel.signOut() }
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = initials,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Body Content
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = if (isWide) 28.dp else 16.dp),
                        contentPadding = PaddingValues(vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Guest Upgrade Banner (with smooth animated dismissal)
                        if (isGuestMode && !dismissUpgradeBanner) {
                            item {
                                AnimatedVisibility(
                                    visible = true,
                                    enter = fadeIn() + expandVertically(),
                                    exit = fadeOut() + shrinkVertically()
                                ) {
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("guest_upgrade_banner"),
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.VerifiedUser,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = stringResource(R.string.guest_upgrade_title),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                                Text(
                                                    text = stringResource(R.string.guest_upgrade_subtitle),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                                )
                                            }
                                            Button(
                                                onClick = { showUpgradeDialog = true },
                                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                modifier = Modifier.testTag("guest_upgrade_button")
                                            ) {
                                                Text(stringResource(R.string.action_upgrade_account), style = MaterialTheme.typography.labelMedium)
                                            }
                                            IconButton(
                                                onClick = { dismissUpgradeBanner = true },
                                                modifier = Modifier.testTag("guest_upgrade_dismiss")
                                            ) {
                                                Icon(
                                                    Icons.Default.Close,
                                                    contentDescription = "Dismiss upgrade banner",
                                                    modifier = Modifier.size(18.dp),
                                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Hero Action Cards (New Pro Text Doc + Import PDF to Edit)
                        item {
                            if (isWide) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    HeroActionCard(
                                        title = "Create Pro Document",
                                        subtitle = "Edit text with custom fonts, colors, sizes, highlights & instant PDF download",
                                        icon = Icons.Default.EditNote,
                                        accentPrimary = MaterialTheme.colorScheme.primary,
                                        accentBg = MaterialTheme.colorScheme.primaryContainer,
                                        onClick = { viewModel.createFromTemplate(DocumentTemplates.all.first()) },
                                        tag = "card_new_doc",
                                        modifier = Modifier.weight(1f)
                                    )
                                    HeroActionCard(
                                        title = "Open & Edit PDF",
                                        subtitle = "Import any PDF to add text boxes, whiteout cover blocks, highlights & re-export",
                                        icon = Icons.Default.PictureAsPdf,
                                        accentPrimary = MaterialTheme.colorScheme.secondary,
                                        accentBg = MaterialTheme.colorScheme.secondaryContainer,
                                        onClick = openPicker,
                                        tag = "card_import_pdf",
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    HeroActionCard(
                                        title = "Create Pro Document",
                                        subtitle = "Fonts, sizes, colors, highlights & 1-tap PDF download",
                                        icon = Icons.Default.EditNote,
                                        accentPrimary = MaterialTheme.colorScheme.primary,
                                        accentBg = MaterialTheme.colorScheme.primaryContainer,
                                        onClick = { viewModel.createFromTemplate(DocumentTemplates.all.first()) },
                                        tag = "card_new_doc",
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    HeroActionCard(
                                        title = "Open & Edit PDF",
                                        subtitle = "Add text, whiteout & highlight directly on PDF pages",
                                        icon = Icons.Default.PictureAsPdf,
                                        accentPrimary = MaterialTheme.colorScheme.secondary,
                                        accentBg = MaterialTheme.colorScheme.secondaryContainer,
                                        onClick = openPicker,
                                        tag = "card_import_pdf",
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        // Starter Templates Strip
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "Quick Templates",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    DocumentTemplates.all.forEach { template ->
                                        Surface(
                                            modifier = Modifier
                                                .width(196.dp)
                                                .testTag("template_${template.id}")
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable { viewModel.createFromTemplate(template) },
                                            color = MaterialTheme.colorScheme.surface,
                                            shape = RoundedCornerShape(14.dp),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = when (template.id) {
                                                        "invoice" -> Icons.Default.ReceiptLong
                                                        "memo" -> Icons.Default.Article
                                                        "proposal" -> Icons.Default.AutoAwesome
                                                        else -> Icons.Default.Description
                                                    },
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                                Text(
                                                    text = template.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = template.subtitle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Search & Filter Header
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Your Documents (${filteredDocs.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf("All", "PDF", "Text").forEach { filter ->
                                            FilterChip(
                                                selected = activeFilter == filter,
                                                onClick = { activeFilter = filter },
                                                label = { Text(filter, style = MaterialTheme.typography.labelMedium) }
                                            )
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text("Search documents by name or content…") },
                                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                    trailingIcon = {
                                        if (searchQuery.isNotEmpty()) {
                                            IconButton(onClick = { searchQuery = "" }) {
                                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("dashboard_search_input"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                                    )
                                )
                            }
                        }

                        // Document List / Adaptive Grid
                        if (filteredDocs.isEmpty()) {
                            item {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(32.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            Icons.Default.FolderOpen,
                                            contentDescription = null,
                                            modifier = Modifier.size(40.dp),
                                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                                        )
                                        Spacer(Modifier.height(10.dp))
                                        Text(
                                            text = if (searchQuery.isBlank()) "Your studio is ready" else "No matching documents",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = if (searchQuery.isBlank()) {
                                                "Tap Create Pro Document, choose a template, or import a PDF above to start editing."
                                            } else {
                                                "Try a different search keyword or clear your filter."
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        } else if (isWide) {
                            val rows = filteredDocs.chunked(2)
                            items(rows) { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    pair.forEach { doc ->
                                        DocumentRowCard(
                                            doc = doc,
                                            viewModel = viewModel,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        } else {
                            items(filteredDocs, key = { it.id }) { doc ->
                                DocumentRowCard(
                                    doc = doc,
                                    viewModel = viewModel,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        // Bottom Creator Attribution Footer
                        item {
                            CreatorCreditFooter(
                                modifier = Modifier.padding(top = 12.dp, bottom = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showUpgradeDialog) {
        UpgradeGuestAccountDialog(
            docCount = documents.size,
            onSubmit = { name, email, pass, onError, onSuccess ->
                viewModel.upgradeGuestAccount(name, email, pass, onError, onSuccess)
            },
            onDismiss = { showUpgradeDialog = false }
        )
    }
}

@Composable
private fun UpgradeGuestAccountDialog(
    docCount: Int,
    onSubmit: (String, String, String, (String) -> Unit, () -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Text("Upgrade Guest Account", style = MaterialTheme.typography.titleMedium)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (docCount > 0) {
                        "All $docCount saved guest document${if (docCount == 1) "" else "s"} will move directly into your new account."
                    } else {
                        "Create your personal profile to keep your studio organized across sessions."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                errorMsg?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it; errorMsg = null },
                    label = { Text("Full Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("upgrade_name_input"),
                    shape = RoundedCornerShape(10.dp)
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it; errorMsg = null },
                    label = { Text("Email Address") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth().testTag("upgrade_email_input"),
                    shape = RoundedCornerShape(10.dp)
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; errorMsg = null },
                    label = { Text("Password (6+ chars)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth().testTag("upgrade_password_input"),
                    shape = RoundedCornerShape(10.dp)
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Maybe Later") }
        },
        confirmButton = {
            Button(
                enabled = !isSubmitting,
                onClick = {
                    isSubmitting = true
                    onSubmit(
                        fullName, email, password,
                        { err ->
                            isSubmitting = false
                            errorMsg = err
                        },
                        {
                            isSubmitting = false
                            onDismiss()
                        }
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                modifier = Modifier.testTag("upgrade_submit_button")
            ) {
                Text(if (isSubmitting) "Upgrading…" else "Create & Keep Files")
            }
        }
    )
}

@Composable
private fun HeroActionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentPrimary: Color,
    accentBg: Color,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .testTag(tag)
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accentPrimary.copy(alpha = 0.25f)),
        tonalElevation = 1.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(accentBg.copy(alpha = 0.55f), Color.Transparent)
                    )
                )
                .padding(18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accentPrimary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                }
                Icon(
                    Icons.Default.ArrowForward,
                    contentDescription = null,
                    tint = accentPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun DocumentRowCard(
    doc: DocumentEntity,
    viewModel: SmartBizViewModel,
    modifier: Modifier = Modifier
) {
    val ext = doc.extension.lowercase()
    val hasRealPdf = !doc.sourceFilePath.isNullOrBlank() && File(doc.sourceFilePath).exists()
    val (badgeBg, badgeFg) = when {
        ext == "pdf" -> PdfAccentBg to PdfAccentRed
        ext == "csv" || ext == "xlsx" -> SheetAccentBg to SheetAccentGreen
        else -> DocAccentBg to DocAccentBlue
    }

    Surface(
        modifier = modifier
            .testTag("doc_card_${doc.id}")
            .clip(RoundedCornerShape(14.dp))
            .clickable { viewModel.selectDocument(doc, openInPdfMode = hasRealPdf) },
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = ext.uppercase().take(4),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = badgeFg
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = doc.fileName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${viewModel.formatBytes(doc.fileSize)} • ${viewModel.formatDate(doc.lastModified)}" +
                        if (hasRealPdf) " • PDF Canvas" else " • Pro Text",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }

            IconButton(
                onClick = { viewModel.selectDocument(doc, openInPdfMode = hasRealPdf) },
                modifier = Modifier.testTag("doc_edit_${doc.id}")
            ) {
                Icon(Icons.Default.Edit, contentDescription = "Edit document", tint = MaterialTheme.colorScheme.primary)
            }

            IconButton(
                onClick = { viewModel.deleteDocument(doc.id) },
                modifier = Modifier.testTag("doc_delete_${doc.id}")
            ) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete document", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}
