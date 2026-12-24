package com.example.data.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

enum class PdfToolCategory(
    val title: String,
    val circleBg: Color,
    val iconTint: Color
) {
    MERGE("MERGE", Color(0xFFECFDF5), Color(0xFF047857)),
    SPLIT("SPLIT", Color(0xFFF0FDF4), Color(0xFF15803D)),
    EDIT_SIGN("EDIT & SIGN", Color(0xFFEFF6FF), Color(0xFF1D4ED8)),
    COMPRESS("COMPRESS", Color(0xFFECFEFF), Color(0xFF0E7490)),
    SECURITY("SECURITY", Color(0xFFF0FDFA), Color(0xFF0F766E)),
    CONVERT_FROM("CONVERT FROM PDF", Color(0xFFFFF7ED), Color(0xFFC2410C)),
    CONVERT_TO("CONVERT TO PDF", Color(0xFFF5F3FF), Color(0xFF6D28D9)),
    OTHER("OTHER", Color(0xFFFFF1F2), Color(0xFFBE123C))
}

enum class ToolInputMode {
    SINGLE_PDF,
    MULTI_PDF,
    MULTI_IMAGE,
    HTML_OR_TEXT
}

enum class PdfToolId {
    MERGE,
    ALTERNATE_MIX,
    ORGANIZE,
    EXTRACT_PAGES,
    SPLIT_BY_PAGES,
    SPLIT_IN_HALF,
    EDIT_PDF,
    FILL_SIGN,
    DELETE_PAGES,
    COMPRESS,
    WATERMARK,
    REMOVE_WATERMARK,
    REDACT,
    FLATTEN,
    PDF_TO_JPG,
    PDF_TO_TEXT,
    JPG_TO_PDF,
    HTML_TO_PDF,
    ROTATE,
    FLIP,
    GRAYSCALE,
    CROP_MARGINS,
    RESIZE,
    N_UP,
    HEADER_FOOTER,
    PAGE_NUMBERS,
    BATES_NUMBERING,
    RENAME_METADATA,
    REMOVE_ANNOTATIONS
}

data class PdfToolSpec(
    val id: PdfToolId,
    val title: String,
    val shortTitle: String,
    val description: String,
    val category: PdfToolCategory,
    val icon: ImageVector,
    val inputMode: ToolInputMode,
    val guideSteps: List<String>,
    val isShortcut: Boolean = false
)

object PdfToolsCatalog {
    val all: List<PdfToolSpec> = listOf(
        // MERGE
        PdfToolSpec(
            id = PdfToolId.MERGE,
            title = "Merge PDF",
            shortTitle = "Merge",
            description = "Combine multiple PDFs into one clean document",
            category = PdfToolCategory.MERGE,
            icon = Icons.Default.MergeType,
            inputMode = ToolInputMode.MULTI_PDF,
            guideSteps = listOf(
                "Tap Upload and pick 2 or more PDF files from your device.",
                "Reorder the files using the Up/Down buttons if needed.",
                "Tap Process & Download to save one combined PDF."
            ),
            isShortcut = true
        ),
        PdfToolSpec(
            id = PdfToolId.ALTERNATE_MIX,
            title = "Alternate & Mix",
            shortTitle = "Mix",
            description = "Interleave pages from two PDFs (A1, B1, A2, B2…)",
            category = PdfToolCategory.MERGE,
            icon = Icons.AutoMirrored.Filled.CompareArrows,
            inputMode = ToolInputMode.MULTI_PDF,
            guideSteps = listOf(
                "Upload two PDFs (for example front scans and back scans).",
                "Pages are automatically alternated in A1, B1, A2, B2 order.",
                "Download the single interleaved PDF instantly."
            )
        ),
        PdfToolSpec(
            id = PdfToolId.ORGANIZE,
            title = "Organize Pages",
            shortTitle = "Organize",
            description = "Reorder PDF pages and remove unwanted ones",
            category = PdfToolCategory.MERGE,
            icon = Icons.Default.ViewModule,
            inputMode = ToolInputMode.SINGLE_PDF,
            guideSteps = listOf(
                "Upload a PDF file to view thumbnails of every page.",
                "Use the arrow buttons to move pages up or down, or remove extras.",
                "Download your freshly organized PDF."
            )
        ),

        // SPLIT
        PdfToolSpec(
            id = PdfToolId.EXTRACT_PAGES,
            title = "Extract Pages",
            shortTitle = "Extract",
            description = "Save specific pages or ranges into a new PDF",
            category = PdfToolCategory.SPLIT,
            icon = Icons.Default.ContentCut,
            inputMode = ToolInputMode.SINGLE_PDF,
            guideSteps = listOf(
                "Upload the PDF you want to extract pages from.",
                "Enter page numbers or ranges such as 1, 3-5, 8.",
                "Tap Process & Download to save only those pages."
            )
        ),
        PdfToolSpec(
            id = PdfToolId.SPLIT_BY_PAGES,
            title = "Split by Pages",
            shortTitle = "Split",
            description = "Break a PDF into separate smaller PDF files",
            category = PdfToolCategory.SPLIT,
            icon = Icons.AutoMirrored.Filled.CallSplit,
            inputMode = ToolInputMode.SINGLE_PDF,
            guideSteps = listOf(
                "Upload a multi-page PDF document.",
                "Choose how many pages should go inside each output PDF.",
                "Download a clean ZIP pack containing all split PDFs."
            ),
            isShortcut = true
        ),
        PdfToolSpec(
            id = PdfToolId.SPLIT_IN_HALF,
            title = "Split in Half",
            shortTitle = "Halve",
            description = "Cut wide two-page spreads vertically down the middle",
            category = PdfToolCategory.SPLIT,
            icon = Icons.Default.VerticalSplit,
            inputMode = ToolInputMode.SINGLE_PDF,
            guideSteps = listOf(
                "Upload a scanned book or landscape double-page spread PDF.",
                "Each page is automatically sliced into crisp Left and Right pages.",
                "Download the reading-order single-page PDF."
            )
        ),

        // EDIT & SIGN
        PdfToolSpec(
            id = PdfToolId.EDIT_PDF,
            title = "Edit PDF & Text",
            shortTitle = "Edit",
            description = "Edit text, fonts, colors, whiteout & highlights",
            category = PdfToolCategory.EDIT_SIGN,
            icon = Icons.Default.Edit,
            inputMode = ToolInputMode.SINGLE_PDF,
            guideSteps = listOf(
                "Open any PDF or blank document in the Pro Studio editor.",
                "Use the centered ribbon to style text, add whiteout, or highlight.",
                "Tap Apply & Download PDF when finished."
            ),
            isShortcut = true
        ),
        PdfToolSpec(
            id = PdfToolId.FILL_SIGN,
            title = "Fill & Sign",
            shortTitle = "Fill & Sign",
            description = "Draw or type a signature and stamp it onto any page",
            category = PdfToolCategory.EDIT_SIGN,
            icon = Icons.Default.Draw,
            inputMode = ToolInputMode.SINGLE_PDF,
            guideSteps = listOf(
                "Upload the PDF document you need to sign.",
                "Tap Create Signature to draw with your finger/mouse or type your name.",
                "Pick the page, adjust position & size, and download your signed PDF."
            ),
            isShortcut = true
        ),
        PdfToolSpec(
            id = PdfToolId.DELETE_PAGES,
            title = "Delete Pages",
            shortTitle = "Delete",
            description = "Remove blank or unwanted pages from a PDF",
            category = PdfToolCategory.EDIT_SIGN,
            icon = Icons.Default.DeleteSweep,
            inputMode = ToolInputMode.SINGLE_PDF,
            guideSteps = listOf(
                "Upload your PDF to preview all page numbers.",
                "Tap any page card to mark it for removal (shown in red).",
                "Download the cleaned PDF with those pages removed."
            )
        ),

        // COMPRESS
        PdfToolSpec(
            id = PdfToolId.COMPRESS,
            title = "Compress PDF",
            shortTitle = "Compress",
            description = "Shrink PDF file size with before & after preview",
            category = PdfToolCategory.COMPRESS,
            icon = Icons.Default.Compress,
            inputMode = ToolInputMode.SINGLE_PDF,
            guideSteps = listOf(
                "Upload a large PDF file.",
                "Pick Light, Balanced, or Maximum compression level.",
                "Check the real file size savings and download the smaller PDF."
            ),
            isShortcut = true
        ),

        // SECURITY
        PdfToolSpec(
            id = PdfToolId.WATERMARK,
            title = "Watermark",
            shortTitle = "Watermark",
            description = "Stamp angled text watermarks across every page",
            category = PdfToolCategory.SECURITY,
            icon = Icons.Default.BrandingWatermark,
            inputMode = ToolInputMode.SINGLE_PDF,
            guideSteps = listOf(
                "Upload your PDF file.",
                "Enter watermark text (e.g. CONFIDENTIAL) and tune opacity & size.",
                "Download the watermarked PDF."
            )
        ),
        PdfToolSpec(
            id = PdfToolId.REMOVE_WATERMARK,
            title = "Remove Watermark",
            shortTitle = "Clean WM",
            description = "Remove text, stamps, transparent layers & light scan watermarks",
            category = PdfToolCategory.SECURITY,
            icon = Icons.Default.AutoFixHigh,
            inputMode = ToolInputMode.SINGLE_PDF,
            guideSteps = listOf(
                "Upload any watermarked PDF file.",
                "Pick Auto Smart Clean, Vector Layers Only, or Deep Clean for Scans.",
                "Review the live Before / After preview and download the clean PDF."
            ),
            isShortcut = true
        ),
        PdfToolSpec(
            id = PdfToolId.REDACT,
            title = "Redact",
            shortTitle = "Redact",
            description = "Permanently black out private areas on PDF pages",
            category = PdfToolCategory.SECURITY,
            icon = Icons.Default.VisibilityOff,
            inputMode = ToolInputMode.SINGLE_PDF,
            guideSteps = listOf(
                "Upload the PDF containing sensitive details.",
                "Choose the page and adjust the solid black redaction box position.",
                "Download a permanently flattened PDF with the box baked in."
            )
        ),
        PdfToolSpec(
            id = PdfToolId.FLATTEN,
            title = "Flatten",
            shortTitle = "Flatten",
            description = "Bake all edits & annotations into non-editable pages",
            category = PdfToolCategory.SECURITY,
            icon = Icons.Default.LayersClear,
            inputMode = ToolInputMode.SINGLE_PDF,
            guideSteps = listOf(
                "Upload any PDF with forms, markups, or notes.",
                "SmartBiz editz rasterizes each page cleanly into static print sheets.",
                "Download your locked, print-ready flattened PDF."
            )
        ),

        // CONVERT FROM PDF
        PdfToolSpec(
            id = PdfToolId.PDF_TO_JPG,
            title = "PDF to JPG",
            shortTitle = "To JPG",
            description = "Save every PDF page as a crisp high-res JPG image",
            category = PdfToolCategory.CONVERT_FROM,
            icon = Icons.Default.Image,
            inputMode = ToolInputMode.SINGLE_PDF,
            guideSteps = listOf(
                "Upload the PDF you want to convert into images.",
                "Select output quality for sharp sharing or compact size.",
                "Download a single JPG (1-page PDF) or a ZIP of all page images."
            )
        ),
        PdfToolSpec(
            id = PdfToolId.PDF_TO_TEXT,
            title = "PDF to Text",
            shortTitle = "To Text",
            description = "Extract readable plain text into a clean .txt file",
            category = PdfToolCategory.CONVERT_FROM,
            icon = Icons.Default.TextSnippet,
            inputMode = ToolInputMode.SINGLE_PDF,
            guideSteps = listOf(
                "Upload a text-based PDF document.",
                "Review the extracted plain text preview on screen.",
                "Download as a lightweight .txt file or copy straight into the editor."
            )
        ),

        // CONVERT TO PDF
        PdfToolSpec(
            id = PdfToolId.JPG_TO_PDF,
            title = "JPG to PDF",
            shortTitle = "JPG→PDF",
            description = "Convert photos and scans into a neat multi-page PDF",
            category = PdfToolCategory.CONVERT_TO,
            icon = Icons.Default.Collections,
            inputMode = ToolInputMode.MULTI_IMAGE,
            guideSteps = listOf(
                "Tap Upload Images and pick one or multiple photos/screenshots.",
                "Choose A4, Letter, or Legal page size.",
                "Download one clean PDF with every image neatly fitted."
            )
        ),
        PdfToolSpec(
            id = PdfToolId.HTML_TO_PDF,
            title = "HTML to PDF",
            shortTitle = "HTML→PDF",
            description = "Turn HTML or formatted notes into a crisp PDF",
            category = PdfToolCategory.CONVERT_TO,
            icon = Icons.Default.Code,
            inputMode = ToolInputMode.HTML_OR_TEXT,
            guideSteps = listOf(
                "Paste your HTML or plain text into the studio box.",
                "Set a document title and choose A4, Letter, or Legal paper.",
                "Tap Process & Download to generate a clean paginated PDF."
            )
        ),

        // OTHER
        PdfToolSpec(
            id = PdfToolId.ROTATE,
            title = "Rotate Pages",
            shortTitle = "Rotate",
            description = "Rotate sideways PDF pages 90°, 180°, or 270°",
            category = PdfToolCategory.OTHER,
            icon = Icons.AutoMirrored.Filled.RotateRight,
            inputMode = ToolInputMode.SINGLE_PDF,
            guideSteps = listOf(
                "Upload the PDF whose orientation needs fixing.",
                "Select 90° Right, 180°, or 270° Left rotation.",
                "Download the properly oriented PDF."
            )
        ),
        PdfToolSpec(
            id = PdfToolId.FLIP,
            title = "Flip Pages",
            shortTitle = "Flip",
            description = "Mirror PDF pages horizontally or vertically",
            category = PdfToolCategory.OTHER,
            icon = Icons.Default.Flip,
            inputMode = ToolInputMode.SINGLE_PDF,
            guideSteps = listOf(
                "Upload a PDF file.",
                "Toggle Horizontal (left-right) or Vertical (top-bottom) mirror.",
                "Download the flipped PDF."
            )
        ),
        PdfToolSpec(
            id = PdfToolId.GRAYSCALE,
            title = "Grayscale",
            shortTitle = "Grayscale",
            description = "Convert color PDFs to crisp black-and-white print",
            category = PdfToolCategory.OTHER,
            icon = Icons.Default.Contrast,
            inputMode = ToolInputMode.SINGLE_PDF,
            guideSteps = listOf(
                "Upload any full-color PDF.",
                "Every page is converted to clean print-saving grayscale.",
                "Download your ink-friendly B&W PDF."
            )
        ),
        PdfToolSpec(
            id = PdfToolId.CROP_MARGINS,
            title = "Crop & Margins",
            shortTitle = "Crop",
            description = "Trim extra whitespace around every PDF page",
            category = PdfToolCategory.OTHER,
            icon = Icons.Default.Crop,
            inputMode = ToolInputMode.SINGLE_PDF,
            guideSteps = listOf(
                "Upload a PDF with wide outer margins.",
                "Drag the trim slider to crop evenly from every side.",
                "Download the neatly cropped PDF."
            )
        ),
        PdfToolSpec(
            id = PdfToolId.RESIZE,
            title = "Resize Page",
            shortTitle = "Resize",
            description = "Standardize PDF pages to A4, Letter, or Legal",
            category = PdfToolCategory.OTHER,
            icon = Icons.Default.AspectRatio,
            inputMode = ToolInputMode.SINGLE_PDF,
            guideSteps = listOf(
                "Upload a PDF with mismatched or odd page sizes.",
                "Select A4, Letter, or Legal target paper size.",
                "Download a cleanly standardized PDF ready to print."
            )
        ),
        PdfToolSpec(
            id = PdfToolId.N_UP,
            title = "N-up Layout",
            shortTitle = "N-up",
            description = "Fit 2 or 4 pages on a single sheet for handouts",
            category = PdfToolCategory.OTHER,
            icon = Icons.Default.GridView,
            inputMode = ToolInputMode.SINGLE_PDF,
            guideSteps = listOf(
                "Upload a slide deck or multi-page document.",
                "Choose 2 pages per sheet or 4 pages per sheet.",
                "Download your paper-saving handout PDF."
            )
        ),
        PdfToolSpec(
            id = PdfToolId.HEADER_FOOTER,
            title = "Header & Footer",
            shortTitle = "Header",
            description = "Stamp custom top headers and bottom footers",
            category = PdfToolCategory.OTHER,
            icon = Icons.Default.ViewAgenda,
            inputMode = ToolInputMode.SINGLE_PDF,
            guideSteps = listOf(
                "Upload your PDF file.",
                "Enter your header text (top) and/or footer text (bottom).",
                "Download your branded PDF with headers/footers on every page."
            )
        ),
        PdfToolSpec(
            id = PdfToolId.PAGE_NUMBERS,
            title = "Page Numbers",
            shortTitle = "Numbers",
            description = "Add crisp 'Page 1 of N' labels to every page",
            category = PdfToolCategory.OTHER,
            icon = Icons.Default.FormatListNumbered,
            inputMode = ToolInputMode.SINGLE_PDF,
            guideSteps = listOf(
                "Upload any PDF document.",
                "Choose Top or Bottom position and Left, Center, or Right alignment.",
                "Download the clearly numbered PDF."
            )
        ),
        PdfToolSpec(
            id = PdfToolId.BATES_NUMBERING,
            title = "Bates Numbering",
            shortTitle = "Bates",
            description = "Stamp legal or invoice IDs (e.g. INV-0001…)",
            category = PdfToolCategory.OTHER,
            icon = Icons.Default.ConfirmationNumber,
            inputMode = ToolInputMode.SINGLE_PDF,
            guideSteps = listOf(
                "Upload your contract, legal bundle, or invoice pack.",
                "Enter a prefix (like INV-) and starting number (like 1).",
                "Download the sequentially stamped PDF."
            )
        ),
        PdfToolSpec(
            id = PdfToolId.RENAME_METADATA,
            title = "Rename & Metadata",
            shortTitle = "Rename",
            description = "Set a clean file name, title, and author label",
            category = PdfToolCategory.OTHER,
            icon = Icons.Default.DriveFileRenameOutline,
            inputMode = ToolInputMode.SINGLE_PDF,
            guideSteps = listOf(
                "Upload a PDF file with a messy filename.",
                "Enter the new filename, optional Title, and Author tag.",
                "Download the cleanly renamed PDF."
            )
        ),
        PdfToolSpec(
            id = PdfToolId.REMOVE_ANNOTATIONS,
            title = "Remove Annotations",
            shortTitle = "Clean",
            description = "Strip extra overlays back to crisp plain pages",
            category = PdfToolCategory.OTHER,
            icon = Icons.Default.CleaningServices,
            inputMode = ToolInputMode.SINGLE_PDF,
            guideSteps = listOf(
                "Upload an annotated PDF.",
                "SmartBiz editz renders clean static pages without interactive markup.",
                "Download your clean copy."
            )
        )
    )

    fun byId(id: PdfToolId): PdfToolSpec = all.first { it.id == id }

    fun byCategory(category: PdfToolCategory): List<PdfToolSpec> = all.filter { it.category == category }

    val shortcuts: List<PdfToolSpec> = all.filter { it.isShortcut }
}
