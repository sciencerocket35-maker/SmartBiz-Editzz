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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.data.model.PdfToolsCatalog
import com.example.ui.components.AllToolsMegaMenuDialog
import com.example.ui.components.BrandEmblem
import com.example.ui.components.CreatorCreditFooter
import com.example.ui.components.GuidedFlowStrip
import com.example.ui.components.StudioFlowStep
import com.example.ui.theme.BusinessRed
import com.example.ui.theme.DocAccentBg
import com.example.ui.theme.DocAccentBlue
import com.example.ui.theme.LightOutline
import com.example.ui.theme.LightOutlineSubtle
import com.example.ui.theme.LightTextMuted
import com.example.ui.theme.LightTextPrimary
import com.example.ui.theme.LightTextSecondary
import com.example.ui.theme.PdfAccentBg
import com.example.ui.theme.PdfAccentRed
import com.example.ui.theme.SheetAccentBg
import com.example.ui.theme.SheetAccentGreen
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioAmberBg
import com.example.ui.theme.StudioBlue
import com.example.ui.theme.StudioBlueBg
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioEmeraldBg
import com.example.ui.theme.StudioEmeraldDark
import com.example.ui.theme.StudioPurple
import com.example.ui.theme.StudioPurpleBg
import com.example.ui.theme.StudioRose
import com.example.ui.theme.StudioRoseBg
import com.example.ui.viewmodel.SmartBizViewModel
import com.example.util.DocumentTemplates
import java.io.File

private data class SejdaToolTile(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val iconTint: Color,
    val iconBg: Color,
    val tag: String,
    val onClick: () -> Unit
)

@Composable
fun DashboardScreen(viewModel: SmartBizViewModel) {
    val context = LocalContext.current
    val user by viewModel.currentUser.collectAsState()
    val isGuestMode by viewModel.isGuestMode.collectAsState()
    val documents by viewModel.userDocuments.collectAsState()
    val notification by viewModel.editorNotification.collectAsState()
    val recentToolIds by viewModel.recentToolIds.collectAsState()
    val favoriteToolIds by viewModel.favoriteToolIds.collectAsState()
    val favoriteDocIds by viewModel.favoriteDocIds.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf("All") }
    var showUpgradeDialog by remember { mutableStateOf(false) }
    var dismissUpgradeBanner by remember { mutableStateOf(false) }
    var showAllToolsMenu by remember { mutableStateOf(false) }
    var docToRename by remember { mutableStateOf<DocumentEntity?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(notification) {
        notification?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearEditorNotification()
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importFileFromUri(context, it) }
    }

    val openPicker = {
        filePicker.launch(arrayOf("application/pdf", "text/*", "application/octet-stream"))
    }

    val filteredDocs = remember(documents, searchQuery, activeFilter, favoriteDocIds) {
        documents.filter { doc ->
            val matchesQuery = searchQuery.isBlank() ||
                doc.fileName.contains(searchQuery, ignoreCase = true) ||
                doc.textContent.contains(searchQuery, ignoreCase = true)
            val isPdf = doc.extension.equals("pdf", ignoreCase = true)
            val matchesFilter = when (activeFilter) {
                "Starred" -> favoriteDocIds.contains(doc.id)
                "PDF" -> isPdf
                "Text" -> !isPdf
                else -> true
            }
            matchesQuery && matchesFilter
        }.sortedByDescending { favoriteDocIds.contains(it.id) }
    }
    val totalWorkspaceBytes = remember(documents) { documents.sumOf { it.fileSize } }

    val toolTiles = remember(viewModel) {
        buildList {
            DocumentTemplates.all.forEach { tpl ->
                val (icon, tint, bg) = when (tpl.id) {
                    "invoice" -> Triple(Icons.Default.Receipt, StudioAmber, StudioAmberBg)
                    "memo" -> Triple(Icons.Default.Description, StudioPurple, StudioPurpleBg)
                    "proposal" -> Triple(Icons.Default.AutoAwesome, StudioRose, StudioRoseBg)
                    else -> Triple(Icons.Default.EditNote, StudioBlue, StudioBlueBg)
                }
                add(
                    SejdaToolTile(
                        id = tpl.id,
                        title = tpl.title,
                        subtitle = tpl.subtitle,
                        icon = icon,
                        iconTint = tint,
                        iconBg = bg,
                        tag = "template_${tpl.id}",
                        onClick = { viewModel.createFromTemplate(tpl) }
                    )
                )
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        val isWide = maxWidth >= 840.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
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
                            .padding(horizontal = if (isWide) 28.dp else 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            BrandEmblem(size = if (isWide) 38.dp else 34.dp)
                            Text(
                                text = "SmartBiz editz",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = if (isWide) 18.sp else 16.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = LightTextPrimary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (isGuestMode) {
                                Surface(
                                    color = StudioEmeraldBg,
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, StudioEmerald.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(50))
                                        .clickable { showUpgradeDialog = true }
                                        .testTag("guest_mode_badge")
                                ) {
                                    Text(
                                        text = if (isWide) stringResource(R.string.guest_mode_label) else "Guest",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                        color = StudioEmeraldDark,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isWide) {
                                OutlinedButton(
                                    onClick = { showAllToolsMenu = true },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.2.dp, StudioEmerald.copy(alpha = 0.55f)),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = StudioEmeraldBg,
                                        contentColor = StudioEmeraldDark
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("header_all_tools_button")
                                ) {
                                    Text("All Tools", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                            if (isWide) {
                                PdfToolsCatalog.shortcuts.forEach { sc ->
                                    TextButton(
                                        onClick = { viewModel.openTool(sc) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("shortcut_${sc.id.name.lowercase()}")
                                    ) {
                                        Text(
                                            text = sc.shortTitle,
                                            color = LightTextPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = { viewModel.openGuide() },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("header_guide_button")
                                ) {
                                    Icon(Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(17.dp), tint = StudioEmeraldDark)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Guide", color = StudioEmeraldDark, fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    onClick = openPicker,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = StudioEmerald,
                                        contentColor = Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("header_import_button")
                                ) {
                                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Upload", fontWeight = FontWeight.Bold)
                                }
                            }
                            if (isWide) {
                                TextButton(
                                    onClick = { viewModel.signOut() },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Logout,
                                        contentDescription = if (isGuestMode) "Exit Guest" else "Sign out",
                                        modifier = Modifier.size(19.dp),
                                        tint = LightTextSecondary
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = if (isGuestMode) "Exit Guest" else "Sign out",
                                        color = LightTextSecondary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            } else {
                                IconButton(
                                    onClick = { viewModel.signOut() },
                                    modifier = Modifier.testTag("header_exit_button")
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Logout,
                                        contentDescription = if (isGuestMode) "Exit Guest" else "Sign out",
                                        modifier = Modifier.size(20.dp),
                                        tint = LightTextSecondary
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = LightOutlineSubtle)
                }
            },
            bottomBar = {
                if (!isWide) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White)
                    ) {
                        HorizontalDivider(color = LightOutlineSubtle)
                        NavigationBar(
                            containerColor = Color.White,
                            tonalElevation = 0.dp
                        ) {
                            NavigationBarItem(
                                selected = true,
                                onClick = { },
                                icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                                label = { Text("Home", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false) },
                                colors = NavigationBarItemDefaults.colors(
                                    indicatorColor = StudioEmeraldBg,
                                    selectedIconColor = StudioEmeraldDark,
                                    selectedTextColor = StudioEmeraldDark,
                                    unselectedIconColor = LightTextSecondary,
                                    unselectedTextColor = LightTextSecondary
                                )
                            )
                            NavigationBarItem(
                                selected = false,
                                onClick = { showAllToolsMenu = true },
                                icon = { Icon(Icons.Default.Apps, contentDescription = "All PDF Tools") },
                                label = { Text("Tools", fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false) },
                                colors = NavigationBarItemDefaults.colors(
                                    unselectedIconColor = LightTextSecondary,
                                    unselectedTextColor = LightTextSecondary
                                ),
                                modifier = Modifier.testTag("mobile_nav_tools")
                            )
                            NavigationBarItem(
                                selected = false,
                                onClick = { viewModel.openGuide() },
                                icon = { Icon(Icons.Default.MenuBook, contentDescription = "How-To Guide") },
                                label = { Text("Guide", fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false) },
                                colors = NavigationBarItemDefaults.colors(
                                    unselectedIconColor = LightTextSecondary,
                                    unselectedTextColor = LightTextSecondary
                                ),
                                modifier = Modifier.testTag("mobile_nav_guide")
                            )
                            NavigationBarItem(
                                selected = false,
                                onClick = openPicker,
                                icon = { Icon(Icons.Default.UploadFile, contentDescription = "Upload PDF") },
                                label = { Text("Upload", fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false) },
                                colors = NavigationBarItemDefaults.colors(
                                    unselectedIconColor = LightTextSecondary,
                                    unselectedTextColor = LightTextSecondary
                                ),
                                modifier = Modifier.testTag("mobile_nav_upload")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(
                    horizontal = if (isWide) 32.dp else 16.dp,
                    vertical = if (isWide) 22.dp else 16.dp
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                // Guided 3-Step Flow Strip: 1. Upload -> 2. Edit -> 3. Download
                item {
                    GuidedFlowStrip(
                        activeStep = StudioFlowStep.UPLOAD,
                        onStepClick = { step ->
                            when (step) {
                                StudioFlowStep.UPLOAD -> openPicker()
                                StudioFlowStep.EDIT -> {
                                    val firstDoc = documents.firstOrNull()
                                    if (firstDoc != null) {
                                        val hasPdf = !firstDoc.sourceFilePath.isNullOrBlank() && File(firstDoc.sourceFilePath).exists()
                                        viewModel.selectDocument(firstDoc, openInPdfMode = hasPdf)
                                    } else {
                                        viewModel.createFromTemplate(DocumentTemplates.all.first())
                                    }
                                }
                                StudioFlowStep.DOWNLOAD -> openPicker()
                            }
                        },
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .fillMaxWidth()
                    )
                }

                // Hero Headline + Extra-Large High-Contrast Upload Dropzone
                item {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 840.dp)
                            .fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Edit PDF & Business Documents",
                            style = MaterialTheme.typography.displayMedium.copy(
                                fontSize = if (isWide) 38.sp else 26.sp,
                                lineHeight = if (isWide) 44.sp else 32.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = LightTextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Upload any file to edit text, whiteout, highlight, adjust fonts & colors, and download a crisp PDF.",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = if (isWide) 16.sp else 14.sp,
                                lineHeight = 20.sp
                            ),
                            color = LightTextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(18.dp))

                        val dashColor = StudioEmerald.copy(alpha = 0.58f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFFF6FCF9))
                                .drawBehind {
                                    drawRoundRect(
                                        color = dashColor,
                                        cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
                                        style = Stroke(
                                            width = 1.6.dp.toPx(),
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 9f), 0f)
                                        )
                                    )
                                }
                                .padding(horizontal = if (isWide) 32.dp else 16.dp, vertical = if (isWide) 34.dp else 22.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Primary Upload PDF / File Button
                                Button(
                                    onClick = openPicker,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = StudioEmerald,
                                        contentColor = Color.White
                                    ),
                                    elevation = ButtonDefaults.buttonElevation(
                                        defaultElevation = 3.dp,
                                        pressedElevation = 1.dp
                                    ),
                                    contentPadding = PaddingValues(
                                        horizontal = if (isWide) 36.dp else 20.dp,
                                        vertical = 13.dp
                                    ),
                                    modifier = Modifier
                                        .widthIn(min = if (isWide) 340.dp else 250.dp, max = 440.dp)
                                        .fillMaxWidth(if (isWide) 0.68f else 1f)
                                        .heightIn(min = 64.dp)
                                        .testTag("card_import_pdf")
                                ) {
                                    Icon(
                                        Icons.Default.CloudUpload,
                                        contentDescription = null,
                                        modifier = Modifier.size(26.dp)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(horizontalAlignment = Alignment.Start) {
                                        Text(
                                            text = "Upload PDF or File",
                                            fontSize = if (isWide) 18.sp else 16.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Text(
                                            text = "PDF, TXT, or HTML • Stays on device",
                                            fontSize = 11.5.sp,
                                            color = Color.White.copy(alpha = 0.92f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                // Secondary Blank Document Button
                                OutlinedButton(
                                    onClick = { viewModel.createFromTemplate(DocumentTemplates.all.first()) },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.2.dp, LightOutline),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = Color.White,
                                        contentColor = LightTextPrimary
                                    ),
                                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp),
                                    modifier = Modifier
                                        .widthIn(min = 220.dp, max = 340.dp)
                                        .fillMaxWidth(if (isWide) 0.5f else 1f)
                                        .heightIn(min = 50.dp)
                                        .testTag("card_new_doc")
                                ) {
                                    Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(19.dp), tint = StudioEmeraldDark)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "Create Blank Document",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = LightTextPrimary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }

                                // Trust Row
                                Row(
                                    modifier = Modifier.padding(top = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TrustPill(icon = Icons.Default.Lock, text = "Private & local")
                                    TrustPill(icon = Icons.Default.Verified, text = "No watermarks")
                                    if (isWide) {
                                        TrustPill(icon = Icons.Default.Devices, text = "Phone, tablet & PC")
                                    }
                                }
                            }
                        }
                    }
                }

                // Dismissible Guest Upgrade Banner (calmly below hero)
                if (isGuestMode && !dismissUpgradeBanner) {
                    item {
                        AnimatedVisibility(
                            visible = true,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            Surface(
                                modifier = Modifier
                                    .widthIn(max = 960.dp)
                                    .fillMaxWidth()
                                    .testTag("guest_upgrade_banner"),
                                shape = RoundedCornerShape(12.dp),
                                color = StudioEmeraldBg,
                                border = BorderStroke(1.dp, StudioEmerald.copy(alpha = 0.28f))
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
                                        tint = StudioEmeraldDark,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.guest_upgrade_title),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = LightTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = stringResource(R.string.guest_upgrade_subtitle),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = LightTextSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Button(
                                        onClick = { showUpgradeDialog = true },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = StudioEmerald,
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(9.dp),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("guest_upgrade_button")
                                    ) {
                                        Text(
                                            stringResource(R.string.action_upgrade_account),
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    IconButton(
                                        onClick = { dismissUpgradeBanner = true },
                                        modifier = Modifier.testTag("guest_upgrade_dismiss")
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Dismiss upgrade banner",
                                            modifier = Modifier.size(19.dp),
                                            tint = LightTextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Quick Start Templates Grid
                item {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 960.dp)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Quick Start Templates",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = LightTextPrimary
                            )
                            Text(
                                text = if (isGuestMode) "Local guest workspace" else user?.fullName.orEmpty(),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = LightTextMuted
                            )
                        }

                        if (isWide) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                toolTiles.forEach { tile ->
                                    SejdaToolCard(
                                        tile = tile,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        } else {
                            toolTiles.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    pair.forEach { tile ->
                                        SejdaToolCard(
                                            tile = tile,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                // Recent Documents Header & High-Contrast Search
                item {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 960.dp)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Recent Documents (${filteredDocs.size})",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = LightTextPrimary
                                )
                                Text(
                                    text = "Total stored: ${viewModel.formatBytes(totalWorkspaceBytes)}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 11.5.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = LightTextMuted
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("All", "Starred", "PDF", "Text").forEach { filter ->
                                    val selected = activeFilter == filter
                                    Surface(
                                        color = if (selected) StudioEmeraldBg else Color.White,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(
                                            1.2.dp,
                                            if (selected) StudioEmerald else LightOutline
                                        ),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { activeFilter = filter }
                                    ) {
                                        Text(
                                            text = if (filter == "Starred") "★ Starred" else filter,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) StudioEmeraldDark else LightTextSecondary,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = {
                                Text("Search documents by name or text…", color = LightTextMuted)
                            },
                            leadingIcon = {
                                Icon(Icons.Default.Search, contentDescription = null, tint = LightTextSecondary)
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear search", tint = LightTextSecondary)
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dashboard_search_input"),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = Color.White,
                                focusedBorderColor = StudioEmerald,
                                unfocusedBorderColor = LightOutline
                            )
                        )
                    }
                }

                // Document Rows
                if (filteredDocs.isEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier
                                .widthIn(max = 960.dp)
                                .fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White,
                            border = BorderStroke(1.2.dp, LightOutline)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp, horizontal = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .background(StudioEmeraldBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.FolderOpen,
                                        contentDescription = null,
                                        modifier = Modifier.size(26.dp),
                                        tint = StudioEmeraldDark
                                    )
                                }
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = if (searchQuery.isBlank()) "No documents yet" else "No matching documents",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = LightTextPrimary
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (searchQuery.isBlank()) {
                                        "Tap Upload PDF or File above, or pick a quick template to begin."
                                    } else {
                                        "Try another keyword or clear your active filter."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = LightTextSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(filteredDocs, key = { it.id }) { doc ->
                        DocumentListRow(
                            doc = doc,
                            isWide = isWide,
                            isFavorite = favoriteDocIds.contains(doc.id),
                            onToggleFavorite = { viewModel.toggleFavoriteDoc(doc.id) },
                            onRename = { docToRename = doc },
                            onDuplicate = { viewModel.duplicateDocument(doc) },
                            viewModel = viewModel,
                            modifier = Modifier
                                .widthIn(max = 960.dp)
                                .fillMaxWidth()
                        )
                    }
                }

                // Bottom Creator Attribution
                item {
                    CreatorCreditFooter(
                        textColor = LightTextMuted,
                        modifier = Modifier.padding(top = 10.dp, bottom = 12.dp)
                    )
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

    if (showAllToolsMenu) {
        AllToolsMegaMenuDialog(
            recentToolIds = recentToolIds,
            favoriteToolIds = favoriteToolIds,
            onToggleFavorite = { id -> viewModel.toggleFavoriteTool(id) },
            onSelectTool = { spec ->
                showAllToolsMenu = false
                viewModel.openTool(spec)
            },
            onOpenGuide = {
                showAllToolsMenu = false
                viewModel.openGuide()
            },
            onDismiss = { showAllToolsMenu = false }
        )
    }

    docToRename?.let { target ->
        RenameDocumentDialog(
            currentName = target.fileName,
            extension = target.extension,
            onConfirm = { newName ->
                viewModel.renameDocument(target, newName)
                docToRename = null
            },
            onDismiss = { docToRename = null }
        )
    }
}

@Composable
private fun TrustPill(icon: ImageVector, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = StudioEmeraldDark,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
            color = LightTextSecondary
        )
    }
}

@Composable
private fun SejdaToolCard(
    tile: SejdaToolTile,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .testTag(tile.tag)
            .clip(RoundedCornerShape(14.dp))
            .clickable { tile.onClick() },
        color = Color.White,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.2.dp, LightOutline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(tile.iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = tile.icon,
                    contentDescription = null,
                    tint = tile.iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Text(
                text = tile.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = LightTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = tile.subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = LightTextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DocumentListRow(
    doc: DocumentEntity,
    isWide: Boolean,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    viewModel: SmartBizViewModel,
    modifier: Modifier = Modifier
) {
    val ext = doc.extension.lowercase()
    val hasRealPdf = !doc.sourceFilePath.isNullOrBlank() && File(doc.sourceFilePath).exists()
    var showMenu by remember { mutableStateOf(false) }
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
        color = Color.White,
        border = BorderStroke(1.2.dp, if (isFavorite) StudioAmber.copy(alpha = 0.55f) else LightOutline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = doc.fileName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = LightTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        color = StudioEmeraldBg,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(0.8.dp, StudioEmerald.copy(alpha = 0.3f))
                    ) {
                        Text(
                            text = viewModel.formatBytes(doc.fileSize),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = StudioEmeraldDark,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = viewModel.formatDate(doc.lastModified) + if (hasRealPdf) " • PDF" else " • Document",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = LightTextMuted,
                    maxLines = 1
                )
            }

            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.testTag("doc_star_${doc.id}")
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = if (isFavorite) "Remove favorite" else "Star favorite",
                    tint = if (isFavorite) Color(0xFFB45309) else LightTextMuted,
                    modifier = Modifier.size(21.dp)
                )
            }

            Button(
                onClick = { viewModel.selectDocument(doc, openInPdfMode = hasRealPdf) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudioEmeraldBg,
                    contentColor = StudioEmeraldDark
                ),
                shape = RoundedCornerShape(9.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("doc_edit_${doc.id}")
            ) {
                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                if (isWide) {
                    Spacer(Modifier.width(5.dp))
                    Text("Edit", fontWeight = FontWeight.Bold)
                }
            }

            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.testTag("doc_more_${doc.id}")
                ) {
                    Icon(Icons.Default.MoreVert, contentDescription = "More document actions", tint = LightTextSecondary)
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    containerColor = Color.White
                ) {
                    DropdownMenuItem(
                        text = { Text("Rename file") },
                        leadingIcon = { Icon(Icons.Default.DriveFileRenameOutline, contentDescription = null) },
                        onClick = { showMenu = false; onRename() }
                    )
                    DropdownMenuItem(
                        text = { Text("Duplicate copy") },
                        leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                        onClick = { showMenu = false; onDuplicate() }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = BusinessRed) },
                        leadingIcon = { Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = BusinessRed) },
                        onClick = { showMenu = false; viewModel.deleteDocument(doc.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun RenameDocumentDialog(
    currentName: String,
    extension: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(currentName.substringBeforeLast(".")) }
    val cleanExt = extension.lowercase().ifEmpty { "pdf" }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Text("Rename File", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = LightTextPrimary)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("New name (.$cleanExt)") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("rename_dialog_input")
                )
                Text(
                    text = "Saved as: ${name.trim().ifEmpty { "Document" }}.$cleanExt",
                    style = MaterialTheme.typography.bodySmall,
                    color = LightTextMuted
                )
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = { onConfirm(name) },
                colors = ButtonDefaults.buttonColors(containerColor = StudioEmerald, contentColor = Color.White),
                modifier = Modifier.heightIn(min = 48.dp).testTag("rename_dialog_confirm")
            ) {
                Text("Save Name", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = LightTextSecondary) }
        }
    )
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
        containerColor = Color.White,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = StudioEmerald)
                Text("Upgrade Guest Account", style = MaterialTheme.typography.titleMedium, color = LightTextPrimary)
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
                    color = LightTextSecondary
                )
                errorMsg?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = BusinessRed)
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
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text("Maybe Later", color = LightTextSecondary)
            }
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
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudioEmerald,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("upgrade_submit_button")
            ) {
                Text(if (isSubmitting) "Upgrading…" else "Create & Keep Files", fontWeight = FontWeight.Bold)
            }
        }
    )
}
