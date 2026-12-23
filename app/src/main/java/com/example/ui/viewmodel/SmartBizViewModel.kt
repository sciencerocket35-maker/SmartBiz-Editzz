package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.api.FirebaseAuthService
import com.example.data.api.FirebaseUserResult
import com.example.data.api.GeminiClient
import com.example.data.database.DocumentEntity
import com.example.data.database.SmartBizDatabase
import com.example.data.database.UserEntity
import com.example.data.model.DocumentFormatState
import com.example.data.model.EditorAlign
import com.example.data.model.EditorFont
import com.example.data.model.EditorMode
import com.example.data.model.ExportFormat
import com.example.data.model.PageSizePreset
import com.example.data.model.PdfDetectedLine
import com.example.data.model.PdfFindMatch
import com.example.data.model.PdfFormFieldOverlay
import com.example.data.model.PdfFormFieldType
import com.example.data.model.PdfImageOverlay
import com.example.data.model.PdfLogicalPage
import com.example.data.model.PdfProLogic
import com.example.data.model.PdfShapeOverlay
import com.example.data.model.PdfTextAnnotation
import com.example.data.model.PdfTool
import com.example.data.model.PdfToolId
import com.example.data.model.PdfToolSpec
import com.example.data.model.PdfToolsCatalog
import com.example.data.model.WhiteoutRect
import com.example.data.repository.SmartBizRepository
import com.example.util.DocumentExportManager
import com.example.util.DocumentTemplate
import com.example.util.ExportResult
import com.example.util.FileMetricsHelper
import com.example.util.PdfBoxTextExtractor
import com.example.util.RichTextHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

sealed class Screen {
    object Splash : Screen()
    object Login : Screen()
    object Signup : Screen()
    object Dashboard : Screen()
    object DocumentEditor : Screen()
    object ToolRunner : Screen()
    object Guide : Screen()
}

data class EditorSnapshot(
    val text: String,
    val formatState: DocumentFormatState
)

@OptIn(ExperimentalCoroutinesApi::class)
class SmartBizViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        const val GUEST_EMAIL = "workspace@smartbiz.local"
    }

    private val repository: SmartBizRepository

    // Navigation
    private val _currentScreen = MutableStateFlow<Screen>(Screen.Splash)
    val currentScreen: StateFlow<Screen> = _currentScreen.asStateFlow()

    // Auth States
    private val _currentUser = MutableStateFlow<UserEntity?>(null)
    val currentUser: StateFlow<UserEntity?> = _currentUser.asStateFlow()

    private val _isGuestMode = MutableStateFlow(false)
    val isGuestMode: StateFlow<Boolean> = _isGuestMode.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _signupSuccess = MutableStateFlow(false)
    val signupSuccess: StateFlow<Boolean> = _signupSuccess.asStateFlow()

    // Documents List
    val userDocuments: StateFlow<List<DocumentEntity>> = _currentUser
        .flatMapLatest { user ->
            if (user != null) repository.getDocumentsForUser(user.id)
            else flowOf(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Active Editor State
    private val _selectedDocument = MutableStateFlow<DocumentEntity?>(null)
    val selectedDocument: StateFlow<DocumentEntity?> = _selectedDocument.asStateFlow()

    private val _editorTitle = MutableStateFlow("Untitled Document.pdf")
    val editorTitle: StateFlow<String> = _editorTitle.asStateFlow()

    private val _editorValue = MutableStateFlow(TextFieldValue(""))
    val editorValue: StateFlow<TextFieldValue> = _editorValue.asStateFlow()

    private val _formatState = MutableStateFlow(DocumentFormatState())
    val formatState: StateFlow<DocumentFormatState> = _formatState.asStateFlow()

    private val _editorMode = MutableStateFlow(EditorMode.PRO_TEXT)
    val editorMode: StateFlow<EditorMode> = _editorMode.asStateFlow()

    private val _activePdfTool = MutableStateFlow(PdfTool.SELECT)
    val activePdfTool: StateFlow<PdfTool> = _activePdfTool.asStateFlow()

    private val _selectedAnnotationId = MutableStateFlow<String?>(null)
    val selectedAnnotationId: StateFlow<String?> = _selectedAnnotationId.asStateFlow()

    private val _currentPdfPage = MutableStateFlow(0)
    val currentPdfPage: StateFlow<Int> = _currentPdfPage.asStateFlow()

    private val _zoomPercent = MutableStateFlow(100)
    val zoomPercent: StateFlow<Int> = _zoomPercent.asStateFlow()

    private val _hasUnsavedChanges = MutableStateFlow(false)
    val hasUnsavedChanges: StateFlow<Boolean> = _hasUnsavedChanges.asStateFlow()

    // History Stack (Undo / Redo snapshots preserving both text & styles!)
    private val editorHistory = mutableListOf<EditorSnapshot>()
    private var historyPointer = -1

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    // Find & Replace
    private val _findQuery = MutableStateFlow("")
    val findQuery: StateFlow<String> = _findQuery.asStateFlow()

    private val _replaceQuery = MutableStateFlow("")
    val replaceQuery: StateFlow<String> = _replaceQuery.asStateFlow()

    private val _matchCase = MutableStateFlow(false)
    val matchCase: StateFlow<Boolean> = _matchCase.asStateFlow()

    // Sejda Pro PDF Editor State
    private val _pdfDrawColorArgb = MutableStateFlow(0xFF047857L)
    val pdfDrawColorArgb: StateFlow<Long> = _pdfDrawColorArgb.asStateFlow()

    private val _pdfDrawStrokeWidth = MutableStateFlow(3f)
    val pdfDrawStrokeWidth: StateFlow<Float> = _pdfDrawStrokeWidth.asStateFlow()

    private val _pdfFindMatches = MutableStateFlow<List<PdfFindMatch>>(emptyList())
    val pdfFindMatches: StateFlow<List<PdfFindMatch>> = _pdfFindMatches.asStateFlow()

    private val _pdfFindActiveIdx = MutableStateFlow(-1)
    val pdfFindActiveIdx: StateFlow<Int> = _pdfFindActiveIdx.asStateFlow()

    private val _isScanningPdfMatches = MutableStateFlow(false)
    val isScanningPdfMatches: StateFlow<Boolean> = _isScanningPdfMatches.asStateFlow()

    private val _detectedPdfLinesByOrigPage = MutableStateFlow<Map<Int, List<PdfDetectedLine>>>(emptyMap())
    val detectedPdfLinesByOrigPage: StateFlow<Map<Int, List<PdfDetectedLine>>> = _detectedPdfLinesByOrigPage.asStateFlow()

    // Status / Export / AI
    private val _isProcessingEdit = MutableStateFlow(false)
    val isProcessingEdit: StateFlow<Boolean> = _isProcessingEdit.asStateFlow()

    private val _isExporting = MutableStateFlow(false)
    val isExporting: StateFlow<Boolean> = _isExporting.asStateFlow()

    private val _lastExportedFile = MutableStateFlow<Pair<File, ExportFormat>?>(null)
    val lastExportedFile: StateFlow<Pair<File, ExportFormat>?> = _lastExportedFile.asStateFlow()

    private val _editorNotification = MutableStateFlow<String?>(null)
    val editorNotification: StateFlow<String?> = _editorNotification.asStateFlow()

    // Cloud syncing state
    private val _connectedClouds = MutableStateFlow<Set<String>>(emptySet())
    val connectedClouds: StateFlow<Set<String>> = _connectedClouds.asStateFlow()

    private val _isSyncingCloudId = MutableStateFlow<Int?>(null)
    val isSyncingCloudId: StateFlow<Int?> = _isSyncingCloudId.asStateFlow()

    // Firebase state
    private val _isFirebaseActive = MutableStateFlow(false)
    val isFirebaseActive: StateFlow<Boolean> = _isFirebaseActive.asStateFlow()

    private val _firebaseApiKey = MutableStateFlow("")
    val firebaseApiKey: StateFlow<String> = _firebaseApiKey.asStateFlow()

    private val _firebaseProjectId = MutableStateFlow("")
    val firebaseProjectId: StateFlow<String> = _firebaseProjectId.asStateFlow()

    private val _firebaseAppId = MutableStateFlow("")
    val firebaseAppId: StateFlow<String> = _firebaseAppId.asStateFlow()

    // All PDF Tools & Guide state
    private val prefs = application.getSharedPreferences("smartbiz_prefs", Context.MODE_PRIVATE)

    private val _activeToolSpec = MutableStateFlow(PdfToolsCatalog.byId(PdfToolId.MERGE))
    val activeToolSpec: StateFlow<PdfToolSpec> = _activeToolSpec.asStateFlow()

    private val _recentToolIds = MutableStateFlow<List<PdfToolId>>(emptyList())
    val recentToolIds: StateFlow<List<PdfToolId>> = _recentToolIds.asStateFlow()

    private val _favoriteToolIds = MutableStateFlow<Set<PdfToolId>>(emptySet())
    val favoriteToolIds: StateFlow<Set<PdfToolId>> = _favoriteToolIds.asStateFlow()

    private val _favoriteDocIds = MutableStateFlow<Set<Int>>(emptySet())
    val favoriteDocIds: StateFlow<Set<Int>> = _favoriteDocIds.asStateFlow()

    init {
        val database = SmartBizDatabase.getDatabase(application)
        repository = SmartBizRepository(database.smartBizDao())
        _isFirebaseActive.value = FirebaseAuthService.initialize(application)
        val savedRecent = prefs.getString("recent_tools", "").orEmpty()
        _recentToolIds.value = savedRecent.split(",")
            .mapNotNull { name -> PdfToolId.entries.firstOrNull { it.name == name.trim() } }
            .take(5)
        val savedFavTools = prefs.getString("favorite_tools", "").orEmpty()
        _favoriteToolIds.value = savedFavTools.split(",")
            .mapNotNull { name -> PdfToolId.entries.firstOrNull { it.name == name.trim() } }
            .toSet()
        val savedFavDocs = prefs.getString("favorite_docs", "").orEmpty()
        _favoriteDocIds.value = savedFavDocs.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .toSet()
    }

    fun toggleFavoriteTool(id: PdfToolId) {
        val next = _favoriteToolIds.value.toMutableSet().apply {
            if (!add(id)) remove(id)
        }
        _favoriteToolIds.value = next
        prefs.edit().putString("favorite_tools", next.joinToString(",") { it.name }).apply()
    }

    fun toggleFavoriteDoc(docId: Int) {
        val next = _favoriteDocIds.value.toMutableSet().apply {
            if (!add(docId)) remove(docId)
        }
        _favoriteDocIds.value = next
        prefs.edit().putString("favorite_docs", next.joinToString(",")).apply()
    }

    fun renameDocument(doc: DocumentEntity, newNameRaw: String) {
        val cleanName = FileMetricsHelper.ensureExtension(newNameRaw, doc.extension)
        viewModelScope.launch {
            val updated = doc.copy(fileName = cleanName, lastModified = System.currentTimeMillis())
            repository.updateDocument(updated)
            if (_selectedDocument.value?.id == doc.id) {
                _selectedDocument.value = updated
                _editorTitle.value = cleanName
            }
            _editorNotification.value = "Renamed to '$cleanName'."
        }
    }

    fun duplicateDocument(doc: DocumentEntity) {
        val user = _currentUser.value ?: return
        viewModelScope.launch {
            val base = doc.fileName.substringBeforeLast(".")
            val copyName = FileMetricsHelper.ensureExtension("$base (Copy)", doc.extension)
            val newPdfPath = doc.sourceFilePath?.let { srcPath ->
                withContext(Dispatchers.IO) {
                    val src = File(srcPath)
                    if (src.exists()) {
                        val dest = File(src.parentFile, "${System.currentTimeMillis()}_${FileMetricsHelper.sanitizeFileName(copyName)}.pdf")
                        src.copyTo(dest, overwrite = true)
                        dest.absolutePath
                    } else null
                }
            }
            val copyEntity = doc.copy(
                id = 0,
                userId = user.id,
                fileName = copyName,
                uploadDate = System.currentTimeMillis(),
                lastModified = System.currentTimeMillis(),
                sourceFilePath = newPdfPath
            )
            repository.saveDocument(copyEntity)
            _editorNotification.value = "Duplicated as '$copyName'."
        }
    }

    fun openTool(spec: PdfToolSpec) {
        val updated = (listOf(spec.id) + _recentToolIds.value.filterNot { it == spec.id }).take(5)
        _recentToolIds.value = updated
        prefs.edit().putString("recent_tools", updated.joinToString(",") { it.name }).apply()
        if (spec.id == PdfToolId.EDIT_PDF) {
            createFromTemplate(com.example.util.DocumentTemplates.all.first())
        } else {
            _activeToolSpec.value = spec
            _currentScreen.value = Screen.ToolRunner
        }
    }

    fun openGuide() {
        _currentScreen.value = Screen.Guide
    }

    fun openPdfFileInEditor(context: Context, file: File, displayName: String) {
        val user = _currentUser.value ?: return
        viewModelScope.launch {
            val savedFile = withContext(Dispatchers.IO) {
                val pdfDir = File(context.filesDir, "imported_pdfs").apply { mkdirs() }
                val safeName = "${System.currentTimeMillis()}_${displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")}"
                val target = File(pdfDir, safeName)
                file.copyTo(target, overwrite = true)
                target
            }
            val entity = DocumentEntity(
                userId = user.id,
                fileName = displayName,
                fileSize = savedFile.length(),
                textContent = "Processed with SmartBiz editz offline tools. Switch to PDF Editor mode to add text, whiteout, or highlights.",
                extension = "pdf",
                formatJson = DocumentFormatState().toJsonString(),
                sourceFilePath = savedFile.absolutePath
            )
            val newId = repository.saveDocument(entity).toInt()
            selectDocument(entity.copy(id = newId), openInPdfMode = true)
        }
    }

    fun configureFirebaseCredentials(apiKey: String, projectId: String, appId: String) {
        FirebaseAuthService.customApiKey = apiKey.trim()
        FirebaseAuthService.customProjectId = projectId.trim()
        FirebaseAuthService.customAppId = appId.trim()

        val success = FirebaseAuthService.initialize(getApplication())
        _isFirebaseActive.value = success
        _firebaseApiKey.value = apiKey
        _firebaseProjectId.value = projectId
        _firebaseAppId.value = appId

        if (success) {
            _editorNotification.value = "Firebase Authentication is now active!"
        } else {
            _authError.value = "Firebase failed to initialize. Check your credentials."
        }
    }

    fun navigateTo(screen: Screen) {
        _authError.value = null
        if (screen == Screen.Dashboard && _selectedDocument.value != null && _hasUnsavedChanges.value) {
            // Auto-save quietly so edits are never lost when navigating back
            saveDocumentChanges(silent = true)
        }
        _currentScreen.value = screen
    }

    // --- Authentication ---

    fun signIn(email: String, passwordPlain: String) {
        viewModelScope.launch {
            _authError.value = null
            if (email.isBlank() || passwordPlain.isBlank()) {
                _authError.value = "Email and password cannot be empty."
                return@launch
            }

            if (FirebaseAuthService.isReady()) {
                FirebaseAuthService.signIn(email.trim().lowercase(), passwordPlain) { result ->
                    viewModelScope.launch {
                        when (result) {
                            is FirebaseUserResult.Success -> {
                                var localUser = repository.getUserByEmail(result.email)
                                if (localUser == null) {
                                    repository.registerUser(
                                        UserEntity(
                                            email = result.email,
                                            passwordHash = sha256(passwordPlain),
                                            fullName = result.email.substringBefore("@")
                                                .replaceFirstChar { it.uppercase() }
                                        )
                                    )
                                    localUser = repository.getUserByEmail(result.email)
                                }
                                _currentUser.value = localUser
                                _isGuestMode.value = false
                                _currentScreen.value = Screen.Dashboard
                            }
                            is FirebaseUserResult.Failure -> _authError.value = result.message
                        }
                    }
                }
            } else {
                val user = repository.getUserByEmail(email.trim().lowercase())
                if (user == null) {
                    _authError.value = "Account not found. Create one below or use Quick Workspace."
                    return@launch
                }
                if (user.passwordHash == sha256(passwordPlain)) {
                    _currentUser.value = user
                    _isGuestMode.value = user.email == GUEST_EMAIL
                    _currentScreen.value = Screen.Dashboard
                } else {
                    _authError.value = "Incorrect password. Try again."
                }
            }
        }
    }

    fun finishSplash() {
        if (_currentScreen.value is Screen.Splash) {
            _currentScreen.value = Screen.Login
        }
    }

    fun continueAsLocalWorkspace() = continueAsGuest()

    fun continueAsGuest() {
        viewModelScope.launch {
            _authError.value = null
            var user = repository.getUserByEmail(GUEST_EMAIL)
            if (user == null) {
                repository.registerUser(
                    UserEntity(
                        email = GUEST_EMAIL,
                        passwordHash = sha256("local-workspace"),
                        fullName = "Guest"
                    )
                )
                user = repository.getUserByEmail(GUEST_EMAIL)
            }
            _currentUser.value = user
            _isGuestMode.value = true
            _currentScreen.value = Screen.Dashboard
        }
    }

    fun upgradeGuestAccount(
        fullName: String,
        email: String,
        passwordPlain: String,
        onError: (String) -> Unit,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            val guestUser = _currentUser.value
            if (guestUser == null || !_isGuestMode.value) {
                onError("Not currently in Guest Mode.")
                return@launch
            }
            val cleanName = fullName.trim()
            val normalizedEmail = email.trim().lowercase()
            if (cleanName.isBlank() || normalizedEmail.isBlank() || passwordPlain.isBlank()) {
                onError("Please fill in your name, email, and password.")
                return@launch
            }
            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(normalizedEmail).matches()) {
                onError("Enter a valid email address.")
                return@launch
            }
            if (passwordPlain.length < 6) {
                onError("Password must be at least 6 characters.")
                return@launch
            }
            if (normalizedEmail == GUEST_EMAIL) {
                onError("Please use your personal or work email address.")
                return@launch
            }

            suspend fun completeMigration(targetEmail: String) {
                try {
                    val existing = repository.getUserByEmail(targetEmail)
                    if (existing != null) {
                        onError("An account with this email already exists.")
                        return
                    }
                    val newId = repository.registerUser(
                        UserEntity(
                            email = targetEmail,
                            passwordHash = sha256(passwordPlain),
                            fullName = cleanName
                        )
                    ).toInt()
                    val movedCount = repository.reassignDocuments(guestUser.id, newId)
                    val newUser = repository.getUserById(newId)
                    _currentUser.value = newUser
                    _isGuestMode.value = false
                    _editorNotification.value = if (movedCount > 0) {
                        "Account created! Moved $movedCount guest document${if (movedCount == 1) "" else "s"} safely."
                    } else {
                        "Account created! Welcome, $cleanName."
                    }
                    onSuccess()
                } catch (e: Exception) {
                    onError("Could not upgrade account: ${e.localizedMessage ?: "Unknown error"}")
                }
            }

            if (FirebaseAuthService.isReady()) {
                FirebaseAuthService.signUp(normalizedEmail, passwordPlain) { result ->
                    viewModelScope.launch {
                        when (result) {
                            is FirebaseUserResult.Success -> completeMigration(result.email.lowercase())
                            is FirebaseUserResult.Failure -> onError(result.message)
                        }
                    }
                }
            } else {
                completeMigration(normalizedEmail)
            }
        }
    }

    fun signUp(fullName: String, email: String, passwordPlain: String) {
        viewModelScope.launch {
            _authError.value = null
            _signupSuccess.value = false

            if (fullName.isBlank() || email.isBlank() || passwordPlain.isBlank()) {
                _authError.value = "All fields are required."
                return@launch
            }
            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                _authError.value = "Enter a valid email address."
                return@launch
            }
            if (passwordPlain.length < 6) {
                _authError.value = "Password must be at least 6 characters."
                return@launch
            }

            if (FirebaseAuthService.isReady()) {
                FirebaseAuthService.signUp(email.trim().lowercase(), passwordPlain) { result ->
                    viewModelScope.launch {
                        when (result) {
                            is FirebaseUserResult.Success -> {
                                try {
                                    if (repository.getUserByEmail(result.email) == null) {
                                        repository.registerUser(
                                            UserEntity(
                                                email = result.email,
                                                passwordHash = sha256(passwordPlain),
                                                fullName = fullName.trim()
                                            )
                                        )
                                    }
                                    _signupSuccess.value = true
                                    _currentScreen.value = Screen.Login
                                } catch (e: Exception) {
                                    _authError.value = "Local profile sync failed: ${e.localizedMessage}"
                                }
                            }
                            is FirebaseUserResult.Failure -> _authError.value = result.message
                        }
                    }
                }
            } else {
                try {
                    val normalized = email.trim().lowercase()
                    if (repository.getUserByEmail(normalized) != null) {
                        _authError.value = "An account with this email already exists."
                        return@launch
                    }
                    repository.registerUser(
                        UserEntity(
                            email = normalized,
                            passwordHash = sha256(passwordPlain),
                            fullName = fullName.trim()
                        )
                    )
                    _signupSuccess.value = true
                    _currentScreen.value = Screen.Login
                } catch (e: Exception) {
                    _authError.value = "Registration failed: ${e.localizedMessage}"
                }
            }
        }
    }

    fun signOut() {
        val wasGuest = _isGuestMode.value
        FirebaseAuthService.signOut()
        _currentUser.value = null
        _isGuestMode.value = false
        _selectedDocument.value = null
        _editorValue.value = TextFieldValue("")
        _formatState.value = DocumentFormatState()
        editorHistory.clear()
        historyPointer = -1
        updateUndoRedoFlags()
        if (wasGuest) {
            _editorNotification.value = "Guest files stay saved on this device for your next visit."
        }
        _currentScreen.value = Screen.Login
    }

    // --- Document Management & Real PDF Import ---

    fun createFromTemplate(template: DocumentTemplate) {
        val user = _currentUser.value ?: return
        viewModelScope.launch {
            val doc = DocumentEntity(
                userId = user.id,
                fileName = template.fileName,
                fileSize = template.content.toByteArray(Charsets.UTF_8).size.toLong(),
                textContent = template.content,
                extension = template.fileName.substringAfterLast(".", "pdf"),
                formatJson = template.formatState.toJsonString(),
                sourceFilePath = null
            )
            val newId = repository.saveDocument(doc).toInt()
            val saved = doc.copy(id = newId)
            selectDocument(saved)
        }
    }

    fun importFileFromUri(context: Context, uri: Uri) {
        val user = _currentUser.value ?: return
        viewModelScope.launch {
            try {
                val imported = withContext(Dispatchers.IO) {
                    val resolver = context.contentResolver
                    var name = "Imported_Document.txt"
                    resolver.query(uri, null, null, null, null)?.use { cursor ->
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIdx != -1 && cursor.moveToFirst()) {
                            name = cursor.getString(nameIdx) ?: name
                        }
                    }
                    val mime = resolver.getType(uri) ?: ""
                    val ext = name.substringAfterLast(".", if (mime.contains("pdf")) "pdf" else "txt").lowercase()
                    val isPdf = ext == "pdf" || mime.equals("application/pdf", ignoreCase = true)

                    val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                    val fileSize = bytes.size.toLong()

                    if (isPdf) {
                        val pdfDir = File(context.filesDir, "imported_pdfs").apply { mkdirs() }
                        val safeName = "${System.currentTimeMillis()}_${name.replace(Regex("[^a-zA-Z0-9._-]"), "_")}"
                        val targetFile = File(pdfDir, safeName)
                        FileOutputStream(targetFile).use { it.write(bytes) }

                        Triple(
                            DocumentEntity(
                                userId = user.id,
                                fileName = name,
                                fileSize = fileSize,
                                textContent = "Add notes or switch to PDF Editor mode to place styled text boxes, whiteout cover blocks, and highlights directly on your PDF pages.",
                                extension = "pdf",
                                formatJson = DocumentFormatState().toJsonString(),
                                sourceFilePath = targetFile.absolutePath
                            ),
                            true,
                            null as String?
                        )
                    } else {
                        val text = String(bytes, Charsets.UTF_8)
                        val cleanText = if (text.any { it.code == 0 }) {
                            "Imported file: $name (${formatBytes(fileSize)})\n\nBinary content detected. Use Pro Text mode to draft and export a styled PDF, HTML, or TXT version."
                        } else text
                        Triple(
                            DocumentEntity(
                                userId = user.id,
                                fileName = name,
                                fileSize = fileSize,
                                textContent = cleanText,
                                extension = ext,
                                formatJson = DocumentFormatState().toJsonString(),
                                sourceFilePath = null
                            ),
                            false,
                            null as String?
                        )
                    }
                }

                val (entity, isPdf, err) = imported
                if (err != null) {
                    _editorNotification.value = err
                    return@launch
                }
                val newId = repository.saveDocument(entity).toInt()
                val saved = entity.copy(id = newId)
                selectDocument(saved, openInPdfMode = isPdf)
                _editorNotification.value = if (isPdf) {
                    "PDF loaded! Use Add Text, Whiteout & Highlight tools to edit directly."
                } else {
                    "Opened '${entity.fileName}' in Pro Text Editor."
                }
            } catch (e: Exception) {
                _editorNotification.value = "Could not open file: ${e.localizedMessage}"
            }
        }
    }

    fun deleteDocument(docId: Int) {
        viewModelScope.launch {
            val doc = repository.getDocumentById(docId)
            doc?.sourceFilePath?.let { path ->
                runCatching { File(path).takeIf { it.exists() }?.delete() }
            }
            repository.deleteDocumentById(docId)
            if (_selectedDocument.value?.id == docId) {
                _selectedDocument.value = null
                _currentScreen.value = Screen.Dashboard
            }
        }
    }

    fun selectDocument(document: DocumentEntity, openInPdfMode: Boolean = false) {
        val rawFormat = DocumentFormatState.fromJsonString(document.formatJson)
        val healedAnns = rawFormat.pdfAnnotations
            .filter { !it.isReplace || PdfProLogic.isReplaceAnnotationModified(it) }
            .map { ann ->
                val bgAlpha = (ann.backgroundColorArgb ushr 24) and 0xFFL
                if (ann.isReplace && bgAlpha == 0L) ann.copy(backgroundColorArgb = 0xFFFFFFFFL) else ann
            }
        val loadedFormat = if (healedAnns.size != rawFormat.pdfAnnotations.size || healedAnns != rawFormat.pdfAnnotations) {
            rawFormat.copy(pdfAnnotations = healedAnns)
        } else rawFormat
        val hasRealPdf = !document.sourceFilePath.isNullOrBlank() && File(document.sourceFilePath).exists()

        _selectedDocument.value = document
        _editorTitle.value = document.fileName
        _editorValue.value = TextFieldValue(document.textContent, TextRange(document.textContent.length))
        _formatState.value = loadedFormat
        _editorMode.value = if (hasRealPdf && (openInPdfMode || document.extension.equals("pdf", true))) {
            EditorMode.PDF_CANVAS
        } else {
            EditorMode.PRO_TEXT
        }
        _activePdfTool.value = if (hasRealPdf && (openInPdfMode || document.extension.equals("pdf", true))) {
            PdfTool.EDIT_TEXT
        } else {
            PdfTool.SELECT
        }
        _selectedAnnotationId.value = null
        _currentPdfPage.value = 0
        _zoomPercent.value = 100
        _findQuery.value = ""
        _replaceQuery.value = ""
        _pdfFindMatches.value = emptyList()
        _pdfFindActiveIdx.value = -1
        _detectedPdfLinesByOrigPage.value = emptyMap()
        _hasUnsavedChanges.value = false
        _lastExportedFile.value = null

        editorHistory.clear()
        editorHistory.add(EditorSnapshot(document.textContent, loadedFormat))
        historyPointer = 0
        updateUndoRedoFlags()

        _currentScreen.value = Screen.DocumentEditor
    }

    // --- Core Pro Text Editing ---

    fun updateEditorTitle(newTitle: String) {
        _editorTitle.value = newTitle
        _hasUnsavedChanges.value = true
    }

    fun setEditorMode(mode: EditorMode) {
        _editorMode.value = mode
    }

    fun setZoomPercent(zoom: Int) {
        _zoomPercent.value = zoom.coerceIn(50, 250)
    }

    fun onEditorValueChange(newValue: TextFieldValue) {
        val oldText = _editorValue.value.text
        val newText = newValue.text
        _editorValue.value = newValue

        if (oldText != newText) {
            val shiftedSpans = RichTextHelper.shiftSpansForTextEdit(oldText, newText, _formatState.value.spans)
            val updatedFormat = _formatState.value.copy(spans = shiftedSpans)
            _formatState.value = updatedFormat
            pushHistory(newText, updatedFormat)
            _hasUnsavedChanges.value = true
        }
    }

    private fun updateFormatAndRecord(newFormat: DocumentFormatState) {
        _formatState.value = newFormat
        pushHistory(_editorValue.value.text, newFormat)
        _hasUnsavedChanges.value = true
    }

    private fun hasSelection(): Boolean {
        val sel = _editorValue.value.selection
        return sel.max > sel.min
    }

    fun applyFont(font: EditorFont) {
        val cur = _formatState.value
        val sel = _editorValue.value.selection
        if (_editorMode.value == EditorMode.PDF_CANVAS && _selectedAnnotationId.value != null) {
            updateSelectedAnnotation { it.copy(fontKey = font.key) }
            return
        }
        val next = if (hasSelection()) {
            cur.copy(
                fontKey = cur.fontKey,
                spans = RichTextHelper.applySpanStyle(cur.spans, sel.min, sel.max) { it.copy(fontKey = font.key) }
            )
        } else {
            cur.copy(fontKey = font.key)
        }
        updateFormatAndRecord(next)
    }

    fun applyFontSize(sizeSp: Float) {
        val clamped = sizeSp.coerceIn(8f, 72f)
        if (_editorMode.value == EditorMode.PDF_CANVAS && _selectedAnnotationId.value != null) {
            updateSelectedAnnotation { it.copy(fontSizePt = clamped) }
            return
        }
        val cur = _formatState.value
        val sel = _editorValue.value.selection
        val next = if (hasSelection()) {
            cur.copy(
                spans = RichTextHelper.applySpanStyle(cur.spans, sel.min, sel.max) { it.copy(fontSizeSp = clamped) }
            )
        } else {
            cur.copy(fontSizeSp = clamped)
        }
        updateFormatAndRecord(next)
    }

    fun stepFontSize(delta: Float) {
        val base = if (_editorMode.value == EditorMode.PDF_CANVAS && _selectedAnnotationId.value != null) {
            _formatState.value.pdfAnnotations.firstOrNull { it.id == _selectedAnnotationId.value }?.fontSizePt
                ?: _formatState.value.fontSizeSp
        } else {
            _formatState.value.fontSizeSp
        }
        applyFontSize((base + delta).coerceIn(8f, 72f))
    }

    fun applyTextColor(colorArgb: Long) {
        if (_editorMode.value == EditorMode.PDF_CANVAS && _selectedAnnotationId.value != null) {
            updateSelectedAnnotation { it.copy(textColorArgb = colorArgb) }
            return
        }
        val cur = _formatState.value
        val sel = _editorValue.value.selection
        val next = if (hasSelection()) {
            cur.copy(
                spans = RichTextHelper.applySpanStyle(cur.spans, sel.min, sel.max) { it.copy(colorArgb = colorArgb) }
            )
        } else {
            cur.copy(textColorArgb = colorArgb)
        }
        updateFormatAndRecord(next)
    }

    fun applyHighlightColor(colorArgb: Long) {
        if (_editorMode.value == EditorMode.PDF_CANVAS && _selectedAnnotationId.value != null) {
            updateSelectedAnnotation { it.copy(backgroundColorArgb = colorArgb) }
            return
        }
        val cur = _formatState.value
        val sel = _editorValue.value.selection
        val next = if (hasSelection()) {
            cur.copy(
                spans = RichTextHelper.applySpanStyle(cur.spans, sel.min, sel.max) { it.copy(highlightArgb = colorArgb) }
            )
        } else {
            cur.copy(highlightColorArgb = colorArgb)
        }
        updateFormatAndRecord(next)
    }

    fun toggleBold() {
        if (_editorMode.value == EditorMode.PDF_CANVAS && _selectedAnnotationId.value != null) {
            updateSelectedAnnotation { it.copy(isBold = !it.isBold) }
            return
        }
        val cur = _formatState.value
        val sel = _editorValue.value.selection
        val next = if (hasSelection()) {
            cur.copy(
                spans = RichTextHelper.toggleSelectionBoolean(
                    cur.spans, sel.min, sel.max,
                    getter = { it.isBold },
                    defaultVal = cur.isBold,
                    setter = { sp, v -> sp.copy(isBold = v) }
                )
            )
        } else cur.copy(isBold = !cur.isBold)
        updateFormatAndRecord(next)
    }

    fun toggleItalic() {
        if (_editorMode.value == EditorMode.PDF_CANVAS && _selectedAnnotationId.value != null) {
            updateSelectedAnnotation { it.copy(isItalic = !it.isItalic) }
            return
        }
        val cur = _formatState.value
        val sel = _editorValue.value.selection
        val next = if (hasSelection()) {
            cur.copy(
                spans = RichTextHelper.toggleSelectionBoolean(
                    cur.spans, sel.min, sel.max,
                    getter = { it.isItalic },
                    defaultVal = cur.isItalic,
                    setter = { sp, v -> sp.copy(isItalic = v) }
                )
            )
        } else cur.copy(isItalic = !cur.isItalic)
        updateFormatAndRecord(next)
    }

    fun toggleUnderline() {
        if (_editorMode.value == EditorMode.PDF_CANVAS && _selectedAnnotationId.value != null) {
            updateSelectedAnnotation { it.copy(isUnderline = !it.isUnderline) }
            return
        }
        val cur = _formatState.value
        val sel = _editorValue.value.selection
        val next = if (hasSelection()) {
            cur.copy(
                spans = RichTextHelper.toggleSelectionBoolean(
                    cur.spans, sel.min, sel.max,
                    getter = { it.isUnderline },
                    defaultVal = cur.isUnderline,
                    setter = { sp, v -> sp.copy(isUnderline = v) }
                )
            )
        } else cur.copy(isUnderline = !cur.isUnderline)
        updateFormatAndRecord(next)
    }

    fun toggleStrikethrough() {
        val cur = _formatState.value
        val sel = _editorValue.value.selection
        val next = if (hasSelection()) {
            cur.copy(
                spans = RichTextHelper.toggleSelectionBoolean(
                    cur.spans, sel.min, sel.max,
                    getter = { it.isStrikethrough },
                    defaultVal = cur.isStrikethrough,
                    setter = { sp, v -> sp.copy(isStrikethrough = v) }
                )
            )
        } else cur.copy(isStrikethrough = !cur.isStrikethrough)
        updateFormatAndRecord(next)
    }

    fun applyAlignment(align: EditorAlign) {
        if (_editorMode.value == EditorMode.PDF_CANVAS && _selectedAnnotationId.value != null) {
            updateSelectedAnnotation { it.copy(alignment = align) }
            return
        }
        updateFormatAndRecord(_formatState.value.copy(alignment = align))
    }

    fun updateLineSpacing(multiplier: Float) {
        updateFormatAndRecord(_formatState.value.copy(lineHeightMultiplier = multiplier.coerceIn(1.0f, 2.5f)))
    }

    fun updateLetterSpacing(sp: Float) {
        updateFormatAndRecord(_formatState.value.copy(letterSpacingSp = sp.coerceIn(-1f, 6f)))
    }

    fun updatePageSize(preset: PageSizePreset) {
        updateFormatAndRecord(_formatState.value.copy(pageSize = preset))
    }

    fun updatePageMargin(marginPt: Float) {
        updateFormatAndRecord(_formatState.value.copy(pageMarginPt = marginPt.coerceIn(16f, 84f)))
    }

    fun updatePaperColor(argb: Long) {
        updateFormatAndRecord(_formatState.value.copy(paperColorArgb = argb))
    }

    fun updateHeaderFooter(header: String, footer: String, showPageNumbers: Boolean) {
        updateFormatAndRecord(
            _formatState.value.copy(
                headerText = header,
                footerText = footer,
                showPageNumbers = showPageNumbers
            )
        )
    }

    fun clearFormatting() {
        val cur = _formatState.value
        val sel = _editorValue.value.selection
        val next = if (hasSelection()) {
            cur.copy(spans = RichTextHelper.clearFormattingInRange(cur.spans, sel.min, sel.max))
        } else {
            DocumentFormatState(
                pageSize = cur.pageSize,
                pageMarginPt = cur.pageMarginPt,
                pdfAnnotations = cur.pdfAnnotations,
                whiteoutRects = cur.whiteoutRects,
                logicalPages = cur.logicalPages,
                imageOverlays = cur.imageOverlays,
                formFields = cur.formFields,
                shapes = cur.shapes
            )
        }
        updateFormatAndRecord(next)
        _editorNotification.value = "Formatting reset."
    }

    fun runTextTransform(label: String, transform: (String) -> String) {
        val (newText, newSel) = RichTextHelper.applyTextTransform(
            _editorValue.value.text,
            _editorValue.value.selection,
            transform
        )
        _editorValue.value = TextFieldValue(newText, newSel)
        pushHistory(newText, _formatState.value)
        _hasUnsavedChanges.value = true
        _editorNotification.value = "Applied: $label"
    }

    fun insertAtCursor(snippet: String) {
        val cur = _editorValue.value
        val s = cur.selection.min.coerceIn(0, cur.text.length)
        val e = cur.selection.max.coerceIn(0, cur.text.length)
        val updated = cur.text.replaceRange(s, e, snippet)
        val shifted = RichTextHelper.shiftSpansForTextEdit(cur.text, updated, _formatState.value.spans)
        val newFormat = _formatState.value.copy(spans = shifted)
        _editorValue.value = TextFieldValue(updated, TextRange(s + snippet.length))
        _formatState.value = newFormat
        pushHistory(updated, newFormat)
        _hasUnsavedChanges.value = true
    }

    // --- Sejda-style PDF Canvas Overlay Tools ---

    fun setActivePdfTool(tool: PdfTool) {
        _activePdfTool.value = tool
    }

    private fun cleanupUntouchedReplaceAnnotations(keepId: String? = null) {
        val cur = _formatState.value
        val pruned = cur.pdfAnnotations.filter { ann ->
            !ann.isReplace || ann.id == keepId || PdfProLogic.isReplaceAnnotationModified(ann)
        }
        if (pruned.size != cur.pdfAnnotations.size) {
            _formatState.value = cur.copy(pdfAnnotations = pruned)
        }
    }

    private fun sanitizedFormatForExport(keepUntouched: Boolean = false): DocumentFormatState {
        val cur = _formatState.value
        if (keepUntouched) return cur
        val cleaned = cur.pdfAnnotations.filter { !it.isReplace || PdfProLogic.isReplaceAnnotationModified(it) }
        return if (cleaned.size != cur.pdfAnnotations.size) cur.copy(pdfAnnotations = cleaned) else cur
    }

    fun setCurrentPdfPage(pageIndex: Int) {
        cleanupUntouchedReplaceAnnotations(keepId = null)
        _currentPdfPage.value = pageIndex.coerceAtLeast(0)
        _selectedAnnotationId.value = null
    }

    fun selectAnnotation(id: String?) {
        cleanupUntouchedReplaceAnnotations(keepId = id)
        _selectedAnnotationId.value = id
    }

    fun setPdfDrawColor(colorArgb: Long) {
        _pdfDrawColorArgb.value = colorArgb
    }

    fun setPdfDrawStrokeWidth(width: Float) {
        _pdfDrawStrokeWidth.value = width.coerceIn(1.5f, 12f)
    }

    fun currentLogicalPageUid(): String {
        val pages = _formatState.value.logicalPages
        val idx = _currentPdfPage.value
        return pages.getOrNull(idx)?.pageUid ?: ""
    }

    fun ensureLogicalPages(sourcePageCount: Int) {
        if (sourcePageCount <= 0) return
        val cur = _formatState.value
        if (cur.logicalPages.isNotEmpty()) return
        val initialized = PdfProLogic.createInitialPages(sourcePageCount)
        val firstUid = initialized.firstOrNull()?.pageUid.orEmpty()
        val patchedAnns = cur.pdfAnnotations.map { ann ->
            if (ann.pageUid.isEmpty()) {
                ann.copy(pageUid = initialized.getOrNull(ann.pageIndex)?.pageUid ?: firstUid)
            } else ann
        }
        val patchedRects = cur.whiteoutRects.map { r ->
            if (r.pageUid.isEmpty()) {
                r.copy(pageUid = initialized.getOrNull(r.pageIndex)?.pageUid ?: firstUid)
            } else r
        }
        _formatState.value = cur.copy(
            logicalPages = initialized,
            pdfAnnotations = patchedAnns,
            whiteoutRects = patchedRects
        )
    }

    fun insertBlankPdfPage() {
        val cur = _formatState.value
        val base = cur.logicalPages.ifEmpty { PdfProLogic.createInitialPages(1) }
        val next = PdfProLogic.insertBlankPage(base, _currentPdfPage.value)
        updateFormatAndRecord(cur.copy(logicalPages = next))
        _currentPdfPage.value = (_currentPdfPage.value + 1).coerceIn(0, next.lastIndex)
        _selectedAnnotationId.value = null
        _editorNotification.value = "Inserted blank page."
    }

    fun rotatePdfPage(index: Int) {
        val cur = _formatState.value
        val base = cur.logicalPages.ifEmpty { return }
        val next = PdfProLogic.rotatePage(base, index, 90)
        updateFormatAndRecord(cur.copy(logicalPages = next))
    }

    fun movePdfPage(fromIndex: Int, toIndex: Int) {
        val cur = _formatState.value
        val base = cur.logicalPages.ifEmpty { return }
        if (fromIndex !in base.indices || toIndex !in base.indices || fromIndex == toIndex) return
        val next = PdfProLogic.movePage(base, fromIndex, toIndex)
        updateFormatAndRecord(cur.copy(logicalPages = next))
        if (_currentPdfPage.value == fromIndex) _currentPdfPage.value = toIndex
        else if (_currentPdfPage.value == toIndex) _currentPdfPage.value = fromIndex
    }

    fun deletePdfPage(index: Int) {
        val cur = _formatState.value
        val base = cur.logicalPages.ifEmpty { return }
        if (base.size <= 1 || index !in base.indices) return
        val removedUid = base[index].pageUid
        val next = PdfProLogic.deletePage(base, index)
        updateFormatAndRecord(
            cur.copy(
                logicalPages = next,
                pdfAnnotations = cur.pdfAnnotations.filterNot { it.pageUid == removedUid },
                whiteoutRects = cur.whiteoutRects.filterNot { it.pageUid == removedUid },
                imageOverlays = cur.imageOverlays.filterNot { it.pageUid == removedUid },
                formFields = cur.formFields.filterNot { it.pageUid == removedUid },
                shapes = cur.shapes.filterNot { it.pageUid == removedUid }
            )
        )
        _currentPdfPage.value = _currentPdfPage.value.coerceIn(0, next.lastIndex)
        _selectedAnnotationId.value = null
    }

    fun openOrCreateReplaceAnnotation(line: PdfDetectedLine, pageUid: String): PdfTextAnnotation {
        cleanupUntouchedReplaceAnnotations(keepId = null)
        val cur = _formatState.value
        val existing = cur.pdfAnnotations.firstOrNull { ann ->
            ann.isReplace &&
                (if (pageUid.isNotEmpty()) ann.pageUid == pageUid else ann.pageIndex == _currentPdfPage.value) &&
                kotlin.math.abs(ann.xFraction - line.xFraction) < 0.02f &&
                kotlin.math.abs(ann.yFraction - line.yFraction) < 0.015f
        }
        if (existing != null) {
            _selectedAnnotationId.value = existing.id
            return existing
        }
        val initialSize = line.fontSizePt.coerceIn(7f, 44f)
        val safeBg = if (((line.sampledBgArgb ushr 24) and 0xFFL) > 0L) line.sampledBgArgb else 0xFFFFFFFFL
        val safeInk = if (((line.sampledInkArgb ushr 24) and 0xFFL) > 0L) line.sampledInkArgb else 0xFF14181FL
        val newAnn = PdfTextAnnotation(
            id = UUID.randomUUID().toString(),
            pageIndex = _currentPdfPage.value,
            pageUid = pageUid,
            isReplace = true,
            xFraction = line.xFraction,
            yFraction = line.yFraction,
            widthFraction = line.cellRightFraction?.let { cr ->
                (line.widthFraction + 0.004f).coerceIn(0.015f, (cr - line.xFraction).coerceAtLeast(0.015f))
            } ?: (line.widthFraction + 0.01f).coerceIn(0.02f, 1f - line.xFraction),
            heightFraction = line.heightFraction.coerceAtLeast(0.018f),
            text = line.text,
            fontKey = line.fontKey,
            fontSizePt = initialSize,
            textColorArgb = safeInk,
            backgroundColorArgb = safeBg,
            isBold = line.isBold,
            isItalic = line.isItalic,
            isUnderline = false,
            alignment = EditorAlign.LEFT,
            origText = line.text,
            origFontKey = line.fontKey,
            origFontSizePt = initialSize,
            origTextColorArgb = safeInk,
            origIsBold = line.isBold,
            origIsItalic = line.isItalic,
            origIsUnderline = false,
            cellLeftFraction = line.cellLeftFraction,
            cellRightFraction = line.cellRightFraction
        )
        _formatState.value = cur.copy(pdfAnnotations = cur.pdfAnnotations + newAnn)
        _selectedAnnotationId.value = newAnn.id
        return newAnn
    }

    fun addPdfTextAnnotation(xFraction: Float, yFraction: Float) {
        val cur = _formatState.value
        val newAnn = PdfTextAnnotation(
            id = UUID.randomUUID().toString(),
            pageIndex = _currentPdfPage.value,
            pageUid = currentLogicalPageUid(),
            isReplace = false,
            xFraction = xFraction.coerceIn(0.02f, 0.72f),
            yFraction = yFraction.coerceIn(0.02f, 0.88f),
            widthFraction = 0.42f,
            text = "Edit text here",
            fontKey = cur.fontKey,
            fontSizePt = cur.fontSizeSp.coerceIn(10f, 36f),
            textColorArgb = cur.textColorArgb,
            backgroundColorArgb = if (((cur.highlightColorArgb ushr 24) and 0xFFL) > 0L) cur.highlightColorArgb else 0xFFFFFFFFL,
            isBold = cur.isBold,
            isItalic = cur.isItalic,
            isUnderline = cur.isUnderline,
            alignment = cur.alignment
        )
        updateFormatAndRecord(cur.copy(pdfAnnotations = cur.pdfAnnotations + newAnn))
        _selectedAnnotationId.value = newAnn.id
        _activePdfTool.value = PdfTool.EDIT_TEXT
    }

    fun updateSelectedAnnotation(transform: (PdfTextAnnotation) -> PdfTextAnnotation) {
        val targetId = _selectedAnnotationId.value ?: return
        val cur = _formatState.value
        val updatedList = cur.pdfAnnotations.map { if (it.id == targetId) transform(it) else it }
        updateFormatAndRecord(cur.copy(pdfAnnotations = updatedList))
    }

    fun updateAnnotationById(id: String, recordHistory: Boolean = false, transform: (PdfTextAnnotation) -> PdfTextAnnotation) {
        val cur = _formatState.value
        val updated = cur.copy(pdfAnnotations = cur.pdfAnnotations.map { if (it.id == id) transform(it) else it })
        if (recordHistory) updateFormatAndRecord(updated)
        else {
            _formatState.value = updated
            _hasUnsavedChanges.value = true
        }
    }

    fun deleteAnnotation(id: String) {
        val cur = _formatState.value
        updateFormatAndRecord(cur.copy(pdfAnnotations = cur.pdfAnnotations.filterNot { it.id == id }))
        if (_selectedAnnotationId.value == id) _selectedAnnotationId.value = null
    }

    fun addWhiteoutOrHighlight(
        xFraction: Float,
        yFraction: Float,
        isHighlighter: Boolean,
        colorArgb: Long = if (isHighlighter) 0xFFFEF08AL else 0xFFFFFFFFL
    ) {
        val rect = WhiteoutRect(
            id = UUID.randomUUID().toString(),
            pageIndex = _currentPdfPage.value,
            pageUid = currentLogicalPageUid(),
            xFraction = xFraction.coerceIn(0.02f, 0.72f),
            yFraction = yFraction.coerceIn(0.02f, 0.90f),
            widthFraction = 0.34f,
            heightFraction = if (isHighlighter) 0.042f else 0.055f,
            colorArgb = colorArgb,
            isHighlighter = isHighlighter
        )
        updateFormatAndRecord(_formatState.value.copy(whiteoutRects = _formatState.value.whiteoutRects + rect))
    }

    fun deleteWhiteoutRect(id: String) {
        updateFormatAndRecord(_formatState.value.copy(whiteoutRects = _formatState.value.whiteoutRects.filterNot { it.id == id }))
    }

    fun moveWhiteoutRect(id: String, dxFraction: Float, dyFraction: Float) {
        val cur = _formatState.value
        _formatState.value = cur.copy(
            whiteoutRects = cur.whiteoutRects.map { r ->
                if (r.id == id) {
                    r.copy(
                        xFraction = (r.xFraction + dxFraction).coerceIn(0f, 1f - r.widthFraction),
                        yFraction = (r.yFraction + dyFraction).coerceIn(0f, 1f - r.heightFraction)
                    )
                } else r
            }
        )
        _hasUnsavedChanges.value = true
    }

    // --- Image Overlays (zero-permission PickVisualMedia) ---

    fun addImageOverlayFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val savedFile = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(context.filesDir, "editor_images").apply { mkdirs() }
                    val outFile = File(dir, "img_${UUID.randomUUID().toString().take(8)}.png")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(outFile).use { output -> input.copyTo(output) }
                    }
                    outFile.takeIf { it.exists() && it.length() > 0L }
                }.getOrNull()
            }
            if (savedFile == null) {
                _editorNotification.value = "Could not load selected image."
                return@launch
            }
            val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeFile(savedFile.absolutePath, bounds)
            val ratio = if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                bounds.outHeight.toFloat() / bounds.outWidth.toFloat()
            } else 0.7f
            val wFrac = 0.28f
            val hFrac = (wFrac * ratio * 0.72f).coerceIn(0.08f, 0.45f)
            val overlay = PdfImageOverlay(
                id = UUID.randomUUID().toString(),
                pageUid = currentLogicalPageUid(),
                pageIndex = _currentPdfPage.value,
                filePath = savedFile.absolutePath,
                xFraction = 0.18f,
                yFraction = 0.18f,
                widthFraction = wFrac,
                heightFraction = hFrac,
                rotationDeg = 0
            )
            updateFormatAndRecord(_formatState.value.copy(imageOverlays = _formatState.value.imageOverlays + overlay))
            _activePdfTool.value = PdfTool.SELECT
            _editorNotification.value = "Image added — drag, resize, or rotate."
        }
    }

    fun moveImageOverlay(id: String, dxFraction: Float, dyFraction: Float) {
        val cur = _formatState.value
        _formatState.value = cur.copy(
            imageOverlays = cur.imageOverlays.map { img ->
                if (img.id == id) {
                    img.copy(
                        xFraction = (img.xFraction + dxFraction).coerceIn(0f, 1f - img.widthFraction),
                        yFraction = (img.yFraction + dyFraction).coerceIn(0f, 1f - img.heightFraction)
                    )
                } else img
            }
        )
        _hasUnsavedChanges.value = true
    }

    fun resizeImageOverlay(id: String, dwFraction: Float, dhFraction: Float) {
        val cur = _formatState.value
        _formatState.value = cur.copy(
            imageOverlays = cur.imageOverlays.map { img ->
                if (img.id == id) {
                    val nw = (img.widthFraction + dwFraction).coerceIn(0.08f, 1f - img.xFraction)
                    val nh = (img.heightFraction + dhFraction).coerceIn(0.06f, 1f - img.yFraction)
                    img.copy(widthFraction = nw, heightFraction = nh)
                } else img
            }
        )
        _hasUnsavedChanges.value = true
    }

    fun rotateImageOverlay(id: String) {
        val cur = _formatState.value
        updateFormatAndRecord(
            cur.copy(
                imageOverlays = cur.imageOverlays.map { img ->
                    if (img.id == id) img.copy(rotationDeg = (img.rotationDeg + 90) % 360) else img
                }
            )
        )
    }

    fun deleteImageOverlay(id: String) {
        val cur = _formatState.value
        updateFormatAndRecord(cur.copy(imageOverlays = cur.imageOverlays.filterNot { it.id == id }))
    }

    // --- Interactive Fillable AcroForm Fields ---

    fun addFormFieldAt(type: PdfFormFieldType, xFraction: Float, yFraction: Float) {
        val cur = _formatState.value
        val count = cur.formFields.size + 1
        val isText = type == PdfFormFieldType.TEXT
        val field = PdfFormFieldOverlay(
            id = UUID.randomUUID().toString(),
            pageUid = currentLogicalPageUid(),
            pageIndex = _currentPdfPage.value,
            type = type,
            fieldName = "${type.key}_$count",
            label = when (type) {
                PdfFormFieldType.TEXT -> "Text Field"
                PdfFormFieldType.CHECKBOX -> "Check"
                PdfFormFieldType.RADIO -> "Option $count"
            },
            value = "",
            checked = false,
            groupName = "radio_group_1",
            xFraction = xFraction.coerceIn(0.02f, 0.72f),
            yFraction = yFraction.coerceIn(0.02f, 0.90f),
            widthFraction = if (isText) 0.28f else 0.045f,
            heightFraction = if (isText) 0.042f else 0.032f
        )
        updateFormatAndRecord(cur.copy(formFields = cur.formFields + field))
        _activePdfTool.value = PdfTool.SELECT
    }

    fun moveFormField(id: String, dxFraction: Float, dyFraction: Float) {
        val cur = _formatState.value
        _formatState.value = cur.copy(
            formFields = cur.formFields.map { f ->
                if (f.id == id) {
                    f.copy(
                        xFraction = (f.xFraction + dxFraction).coerceIn(0f, 1f - f.widthFraction),
                        yFraction = (f.yFraction + dyFraction).coerceIn(0f, 1f - f.heightFraction)
                    )
                } else f
            }
        )
        _hasUnsavedChanges.value = true
    }

    fun updateFormField(id: String, transform: (PdfFormFieldOverlay) -> PdfFormFieldOverlay) {
        val cur = _formatState.value
        updateFormatAndRecord(cur.copy(formFields = cur.formFields.map { if (it.id == id) transform(it) else it }))
    }

    fun deleteFormField(id: String) {
        val cur = _formatState.value
        updateFormatAndRecord(cur.copy(formFields = cur.formFields.filterNot { it.id == id }))
    }

    // --- Freehand Pencil & Shapes ---

    fun addShapeOverlay(shape: PdfShapeOverlay) {
        val cur = _formatState.value
        updateFormatAndRecord(cur.copy(shapes = cur.shapes + shape))
    }

    fun deleteShapeOverlay(id: String) {
        val cur = _formatState.value
        updateFormatAndRecord(cur.copy(shapes = cur.shapes.filterNot { it.id == id }))
    }

    // --- Multi-Page PDF Find & Replace ---

    fun scanPdfFindMatches(pdfFile: File) {
        val q = _findQuery.value
        if (q.isEmpty()) {
            _pdfFindMatches.value = emptyList()
            _pdfFindActiveIdx.value = -1
            return
        }
        viewModelScope.launch {
            _isScanningPdfMatches.value = true
            val cache = _detectedPdfLinesByOrigPage.value.ifEmpty {
                PdfBoxTextExtractor.extractLinesAllPages(pdfFile).also {
                    _detectedPdfLinesByOrigPage.value = it
                }
            }
            val logicalPages = _formatState.value.logicalPages.ifEmpty {
                PdfProLogic.createInitialPages(cache.size.coerceAtLeast(1))
            }
            val pagesWithLines = logicalPages.map { lp ->
                val lines = lp.origPageIndex?.let { cache[it] }.orEmpty()
                lp.pageUid to lines
            }
            val matches = PdfProLogic.findMatchesAcrossPages(pagesWithLines, q, _matchCase.value)
            _pdfFindMatches.value = matches
            _pdfFindActiveIdx.value = if (matches.isNotEmpty()) 0 else -1
            if (matches.isNotEmpty()) {
                _currentPdfPage.value = matches.first().logicalPageIndex
            }
            _isScanningPdfMatches.value = false
        }
    }

    fun nextPdfFindMatch() {
        val list = _pdfFindMatches.value
        if (list.isEmpty()) return
        val next = (_pdfFindActiveIdx.value + 1) % list.size
        _pdfFindActiveIdx.value = next
        _currentPdfPage.value = list[next].logicalPageIndex
    }

    fun prevPdfFindMatch() {
        val list = _pdfFindMatches.value
        if (list.isEmpty()) return
        val prev = if (_pdfFindActiveIdx.value <= 0) list.lastIndex else _pdfFindActiveIdx.value - 1
        _pdfFindActiveIdx.value = prev
        _currentPdfPage.value = list[prev].logicalPageIndex
    }

    fun replaceActivePdfMatch() {
        val list = _pdfFindMatches.value
        val idx = _pdfFindActiveIdx.value
        val q = _findQuery.value
        val rep = _replaceQuery.value
        if (idx !in list.indices || q.isEmpty()) return
        val m = list[idx]
        val replaced = PdfProLogic.replaceLineText(m.line.text, q, rep, _matchCase.value)
        _currentPdfPage.value = m.logicalPageIndex
        val ann = openOrCreateReplaceAnnotation(m.line, m.pageUid)
        updateAnnotationById(ann.id, recordHistory = true) { it.copy(text = replaced) }
        val nextList = list.filterNot { it.pageUid == m.pageUid && it.lineIndex == m.lineIndex }
        _pdfFindMatches.value = nextList
        _pdfFindActiveIdx.value = if (nextList.isEmpty()) -1 else idx.coerceAtMost(nextList.lastIndex)
        _editorNotification.value = "Replaced match on page ${m.logicalPageIndex + 1}."
    }

    fun replaceAllPdfMatches() {
        val list = _pdfFindMatches.value
        val q = _findQuery.value
        val rep = _replaceQuery.value
        if (list.isEmpty() || q.isEmpty()) {
            _editorNotification.value = "Scan matches first."
            return
        }
        val grouped = list.distinctBy { "${it.pageUid}_${it.lineIndex}" }
        val cur = _formatState.value
        val nextAnns = cur.pdfAnnotations.toMutableList()
        grouped.forEach { m ->
            val replaced = PdfProLogic.replaceLineText(m.line.text, q, rep, _matchCase.value)
            val existingIdx = nextAnns.indexOfFirst { ann ->
                ann.isReplace &&
                    (if (m.pageUid.isNotEmpty()) ann.pageUid == m.pageUid else ann.pageIndex == m.logicalPageIndex) &&
                    kotlin.math.abs(ann.xFraction - m.line.xFraction) < 0.02f &&
                    kotlin.math.abs(ann.yFraction - m.line.yFraction) < 0.015f
            }
            if (existingIdx >= 0) {
                nextAnns[existingIdx] = nextAnns[existingIdx].copy(text = replaced)
            } else {
                val initialSize = m.line.fontSizePt.coerceIn(7f, 44f)
                val safeBg = if (((m.line.sampledBgArgb ushr 24) and 0xFFL) > 0L) m.line.sampledBgArgb else 0xFFFFFFFFL
                val safeInk = if (((m.line.sampledInkArgb ushr 24) and 0xFFL) > 0L) m.line.sampledInkArgb else 0xFF14181FL
                nextAnns.add(
                    PdfTextAnnotation(
                        id = UUID.randomUUID().toString(),
                        pageIndex = m.logicalPageIndex,
                        pageUid = m.pageUid,
                        isReplace = true,
                        xFraction = m.line.xFraction,
                        yFraction = m.line.yFraction,
                        widthFraction = m.line.cellRightFraction?.let { cr ->
                            (m.line.widthFraction + 0.004f).coerceIn(0.015f, (cr - m.line.xFraction).coerceAtLeast(0.015f))
                        } ?: (m.line.widthFraction + 0.01f).coerceIn(0.02f, 1f - m.line.xFraction),
                        heightFraction = m.line.heightFraction.coerceAtLeast(0.018f),
                        text = replaced,
                        fontKey = m.line.fontKey,
                        fontSizePt = initialSize,
                        textColorArgb = safeInk,
                        backgroundColorArgb = safeBg,
                        isBold = m.line.isBold,
                        isItalic = m.line.isItalic,
                        origText = m.line.text,
                        origFontKey = m.line.fontKey,
                        origFontSizePt = initialSize,
                        origTextColorArgb = safeInk,
                        origIsBold = m.line.isBold,
                        origIsItalic = m.line.isItalic,
                        origIsUnderline = false,
                        cellLeftFraction = m.line.cellLeftFraction,
                        cellRightFraction = m.line.cellRightFraction
                    )
                )
            }
        }
        updateFormatAndRecord(cur.copy(pdfAnnotations = nextAnns))
        _pdfFindMatches.value = emptyList()
        _pdfFindActiveIdx.value = -1
        _editorNotification.value = "Replaced ${grouped.size} line${if (grouped.size == 1) "" else "s"} across PDF."
    }

    // --- Find & Replace ---

    fun updateEditorFind(query: String) { _findQuery.value = query }
    fun updateEditorReplace(query: String) { _replaceQuery.value = query }
    fun toggleMatchCase() { _matchCase.value = !_matchCase.value }

    fun countFindMatches(): Int {
        val q = _findQuery.value
        if (q.isEmpty()) return 0
        val txt = _editorValue.value.text
        return Regex(Regex.escape(q), if (_matchCase.value) emptySet() else setOf(RegexOption.IGNORE_CASE))
            .findAll(txt).count()
    }

    fun performManualReplaceAll() {
        val toFind = _findQuery.value
        val toReplace = _replaceQuery.value
        val currentText = _editorValue.value.text

        if (toFind.isEmpty()) {
            _editorNotification.value = "Enter text to find first."
            return
        }
        val regex = Regex(Regex.escape(toFind), if (_matchCase.value) emptySet() else setOf(RegexOption.IGNORE_CASE))
        val count = regex.findAll(currentText).count()
        if (count == 0) {
            _editorNotification.value = "No matches found for '$toFind'."
            return
        }
        val newText = regex.replace(currentText, Regex.escapeReplacement(toReplace))
        val shifted = RichTextHelper.shiftSpansForTextEdit(currentText, newText, _formatState.value.spans)
        val newFormat = _formatState.value.copy(spans = shifted)
        _editorValue.value = TextFieldValue(newText, TextRange(newText.length))
        _formatState.value = newFormat
        pushHistory(newText, newFormat)
        _hasUnsavedChanges.value = true
        _editorNotification.value = "Replaced $count match${if (count == 1) "" else "es"}."
    }

    // --- AI Smart Edit (preserves existing GeminiClient setup) ---

    fun performAIAction(instruction: String) {
        val docText = _editorValue.value.text
        if (docText.isBlank()) {
            _editorNotification.value = "Add some text before running AI edit."
            return
        }
        viewModelScope.launch {
            _isProcessingEdit.value = true
            val result = GeminiClient.performSmartEdit(docText, instruction)
            _isProcessingEdit.value = false
            if (result.startsWith("Error:") || result.startsWith("Connectivity Error:") || result.startsWith("Edit failed.")) {
                _editorNotification.value = result
            } else {
                _editorValue.value = TextFieldValue(result, TextRange(result.length))
                pushHistory(result, _formatState.value)
                _hasUnsavedChanges.value = true
                _editorNotification.value = "AI edit applied!"
            }
        }
    }

    // --- Persistence & Download / Export ---

    fun saveDocumentChanges(silent: Boolean = false) {
        val doc = _selectedDocument.value ?: return
        viewModelScope.launch {
            val cleanTitle = _editorTitle.value.trim().ifEmpty { doc.fileName }
            val currentText = _editorValue.value.text
            val cleanFormat = sanitizedFormatForExport()
            val updatedDoc = doc.copy(
                fileName = cleanTitle,
                textContent = currentText,
                fileSize = maxOf(doc.fileSize, currentText.toByteArray(Charsets.UTF_8).size.toLong()),
                lastModified = System.currentTimeMillis(),
                formatJson = cleanFormat.toJsonString()
            )
            repository.updateDocument(updatedDoc)
            _selectedDocument.value = updatedDoc
            _hasUnsavedChanges.value = false
            if (!silent) {
                _editorNotification.value = "Saved '$cleanTitle'."
            }
        }
    }

    fun downloadDirectly(context: Context, exportFormat: ExportFormat) {
        val doc = _selectedDocument.value ?: return
        viewModelScope.launch {
            cleanupUntouchedReplaceAnnotations(keepId = null)
            saveDocumentChanges(silent = true)
            _isExporting.value = true
            val result = DocumentExportManager.saveDirectlyToDownloads(
                context = context,
                rawFileName = _editorTitle.value.ifBlank { doc.fileName },
                text = _editorValue.value.text,
                formatState = sanitizedFormatForExport(),
                sourcePdfPath = doc.sourceFilePath,
                exportFormat = exportFormat,
                preferOriginalPdfCanvas = _editorMode.value == EditorMode.PDF_CANVAS
            )
            _isExporting.value = false
            when (result) {
                is ExportResult.Success -> {
                    result.shareFile?.let { _lastExportedFile.value = it to exportFormat }
                    _editorNotification.value = result.message
                }
                is ExportResult.Failure -> _editorNotification.value = result.error
            }
        }
    }

    fun exportToSelectedUri(context: Context, targetUri: Uri, exportFormat: ExportFormat) {
        val doc = _selectedDocument.value ?: return
        viewModelScope.launch {
            cleanupUntouchedReplaceAnnotations(keepId = null)
            saveDocumentChanges(silent = true)
            _isExporting.value = true
            val result = DocumentExportManager.writeToUri(
                context = context,
                targetUri = targetUri,
                rawFileName = _editorTitle.value.ifBlank { doc.fileName },
                text = _editorValue.value.text,
                formatState = sanitizedFormatForExport(),
                sourcePdfPath = doc.sourceFilePath,
                exportFormat = exportFormat,
                preferOriginalPdfCanvas = _editorMode.value == EditorMode.PDF_CANVAS
            )
            _isExporting.value = false
            when (result) {
                is ExportResult.Success -> {
                    result.shareFile?.let { _lastExportedFile.value = it to exportFormat }
                    _editorNotification.value = result.message
                }
                is ExportResult.Failure -> _editorNotification.value = result.error
            }
        }
    }

    fun shareExportedDocument(context: Context, exportFormat: ExportFormat) {
        val doc = _selectedDocument.value ?: return
        viewModelScope.launch {
            cleanupUntouchedReplaceAnnotations(keepId = null)
            _isExporting.value = true
            try {
                val file = DocumentExportManager.prepareShareFile(
                    context = context,
                    rawFileName = _editorTitle.value.ifBlank { doc.fileName },
                    text = _editorValue.value.text,
                    formatState = sanitizedFormatForExport(),
                    sourcePdfPath = doc.sourceFilePath,
                    exportFormat = exportFormat,
                    preferOriginalPdfCanvas = _editorMode.value == EditorMode.PDF_CANVAS
                )
                _lastExportedFile.value = file to exportFormat
                DocumentExportManager.launchShareIntent(context, file, exportFormat)
            } catch (e: Exception) {
                _editorNotification.value = "Share failed: ${e.localizedMessage}"
            } finally {
                _isExporting.value = false
            }
        }
    }

    fun openLastExport(context: Context) {
        val (file, format) = _lastExportedFile.value ?: return
        DocumentExportManager.launchOpenIntent(context, file, format)
    }

    // --- Undo / Redo History ---

    private fun pushHistory(text: String, format: DocumentFormatState) {
        val snapshot = EditorSnapshot(text, format)
        if (historyPointer >= 0 && editorHistory[historyPointer] == snapshot) return
        while (editorHistory.size > historyPointer + 1) {
            editorHistory.removeAt(editorHistory.size - 1)
        }
        editorHistory.add(snapshot)
        historyPointer++
        if (editorHistory.size > 40) {
            editorHistory.removeAt(0)
            historyPointer--
        }
        updateUndoRedoFlags()
    }

    private fun updateUndoRedoFlags() {
        _canUndo.value = historyPointer > 0
        _canRedo.value = historyPointer < editorHistory.size - 1
    }

    fun undo() {
        if (historyPointer > 0) {
            historyPointer--
            val snap = editorHistory[historyPointer]
            _editorValue.value = TextFieldValue(snap.text, TextRange(snap.text.length))
            _formatState.value = snap.formatState
            _hasUnsavedChanges.value = true
            updateUndoRedoFlags()
        }
    }

    fun redo() {
        if (historyPointer < editorHistory.size - 1) {
            historyPointer++
            val snap = editorHistory[historyPointer]
            _editorValue.value = TextFieldValue(snap.text, TextRange(snap.text.length))
            _formatState.value = snap.formatState
            _hasUnsavedChanges.value = true
            updateUndoRedoFlags()
        }
    }

    fun clearEditorNotification() { _editorNotification.value = null }

    // --- Cloud Helpers ---

    fun toggleCloudConnection(cloudType: String) {
        val current = _connectedClouds.value.toMutableSet()
        if (!current.add(cloudType)) current.remove(cloudType)
        _connectedClouds.value = current
    }

    fun syncDocumentToCloud(document: DocumentEntity, cloudType: String) {
        if (!_connectedClouds.value.contains(cloudType)) {
            _editorNotification.value = "Connect to $cloudType first from the dashboard."
            return
        }
        viewModelScope.launch {
            _isSyncingCloudId.value = document.id
            kotlinx.coroutines.delay(1200)
            val updated = document.copy(
                isSyncedToCloud = true,
                syncedCloudType = cloudType,
                lastModified = System.currentTimeMillis()
            )
            repository.updateDocument(updated)
            if (_selectedDocument.value?.id == document.id) _selectedDocument.value = updated
            _isSyncingCloudId.value = null
            _editorNotification.value = "Synced '${document.fileName}' to $cloudType."
        }
    }

    // --- Utility ---

    private fun sha256(input: String): String = try {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.digest(input.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    } catch (_: Exception) {
        input.hashCode().toString()
    }

    fun formatBytes(bytes: Long): String = FileMetricsHelper.formatBytes(bytes)

    fun formatDate(timestamp: Long): String =
        SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(timestamp))
}
