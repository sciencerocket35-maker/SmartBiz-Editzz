package com.example.data.model

import android.content.Context
import android.graphics.Typeface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.ui.theme.DancingScriptFamily
import com.example.ui.theme.InterFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MerriweatherFamily
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.PlusJakartaSansFamily
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class EditorFont(
    val key: String,
    val displayName: String,
    val category: String,
    val fontRes: Int,
    val cssFamily: String
) {
    INTER("inter", "Inter", "Sans", R.font.inter, "'Inter', sans-serif"),
    PLUS_JAKARTA("jakarta", "Jakarta", "Modern", R.font.plus_jakarta_sans, "'Plus Jakarta Sans', sans-serif"),
    MERRIWEATHER("merriweather", "Merriweather", "Serif", R.font.merriweather, "'Merriweather', Georgia, serif"),
    PLAYFAIR("playfair", "Playfair", "Display", R.font.playfair_display, "'Playfair Display', Georgia, serif"),
    JETBRAINS_MONO("mono", "Mono", "Code", R.font.jetbrains_mono, "'JetBrains Mono', monospace"),
    DANCING_SCRIPT("script", "Script", "Hand", R.font.dancing_script, "'Dancing Script', cursive");

    fun composeFamily(): FontFamily = when (this) {
        INTER -> InterFamily
        PLUS_JAKARTA -> PlusJakartaSansFamily
        MERRIWEATHER -> MerriweatherFamily
        PLAYFAIR -> PlayfairDisplayFamily
        JETBRAINS_MONO -> JetBrainsMonoFamily
        DANCING_SCRIPT -> DancingScriptFamily
    }

    fun toAndroidTypeface(context: Context, isBold: Boolean = false, isItalic: Boolean = false): Typeface {
        val base = try {
            ResourcesCompat.getFont(context, fontRes)
        } catch (_: Exception) {
            null
        } ?: when (this) {
            MERRIWEATHER, PLAYFAIR -> Typeface.SERIF
            JETBRAINS_MONO -> Typeface.MONOSPACE
            else -> Typeface.SANS_SERIF
        }
        val style = when {
            isBold && isItalic -> Typeface.BOLD_ITALIC
            isBold -> Typeface.BOLD
            isItalic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        return if (style == Typeface.NORMAL) base else Typeface.create(base, style)
    }

    companion object {
        fun fromKey(key: String?): EditorFont =
            entries.firstOrNull { it.key == key } ?: INTER
    }
}

enum class EditorAlign(val key: String, val label: String, val cssValue: String) {
    LEFT("left", "Left", "left"),
    CENTER("center", "Center", "center"),
    RIGHT("right", "Right", "right"),
    JUSTIFY("justify", "Justify", "justify");

    companion object {
        fun fromKey(key: String?): EditorAlign =
            entries.firstOrNull { it.key == key } ?: LEFT
    }
}

enum class PageSizePreset(
    val key: String,
    val label: String,
    val widthPt: Int,
    val heightPt: Int
) {
    A4("a4", "A4", 595, 842),
    LETTER("letter", "Letter", 612, 792),
    LEGAL("legal", "Legal", 612, 1008);

    companion object {
        fun fromKey(key: String?): PageSizePreset =
            entries.firstOrNull { it.key == key } ?: A4
    }
}

enum class EditorMode(val label: String) {
    PRO_TEXT("Pro Text"),
    PDF_CANVAS("PDF Editor")
}

enum class PdfTool(val label: String) {
    EDIT_TEXT("Edit Text"),
    SELECT("Select"),
    ADD_TEXT("Add Text"),
    IMAGE("Image"),
    WHITEOUT("Whiteout"),
    HIGHLIGHT("Highlight"),
    FORM_TEXT("Form Field"),
    FORM_CHECKBOX("Checkbox"),
    FORM_RADIO("Radio"),
    DRAW_PENCIL("Draw"),
    SHAPE_RECT("Rect"),
    SHAPE_ELLIPSE("Oval"),
    SHAPE_LINE("Line")
}

object EditorPalette {
    val textColors: List<Pair<String, Long>> = listOf(
        "Ink Black" to 0xFF14181FL,
        "Charcoal" to 0xFF334155L,
        "Slate" to 0xFF64748BL,
        "Navy" to 0xFF0F2B5CL,
        "Studio Blue" to 0xFF0B63CEL,
        "Teal" to 0xFF0F766EL,
        "Emerald" to 0xFF059669L,
        "Crimson" to 0xFFDC2626L,
        "Burgundy" to 0xFF881337L,
        "Amber" to 0xFFB45309L,
        "Purple" to 0xFF6D28D9L,
        "White" to 0xFFFFFFFFL
    )

    val highlightColors: List<Pair<String, Long>> = listOf(
        "None" to 0x00000000L,
        "Sun Yellow" to 0xFFFEF08AL,
        "Mint" to 0xFFA7F3D0L,
        "Sky" to 0xFFBAE6FDL,
        "Rose" to 0xFFFECDD3L,
        "Lavender" to 0xFFDDD6FEL,
        "Peach" to 0xFFFED7AAL,
        "Pure White" to 0xFFFFFFFFL
    )

    val paperColors: List<Pair<String, Long>> = listOf(
        "Pure White" to 0xFFFFFFFFL,
        "Warm Ivory" to 0xFFFFFBF0L,
        "Soft Gray" to 0xFFF4F6F9L,
        "Mint Paper" to 0xFFF2FBF7L,
        "Night Ink" to 0xFF111827L
    )

    val fontSizePresets: List<Float> = listOf(
        9f, 10f, 11f, 12f, 14f, 15f, 16f, 18f, 20f, 24f, 28f, 32f, 36f, 44f, 56f
    )
}

fun Long.toComposeColor(): Color = Color(this.toULong() shl 32)

fun colorLongToCompose(argb: Long): Color = Color(argb.toInt())

fun colorLongToHex(argb: Long): String {
    val rgb = (argb and 0xFFFFFFL).toInt()
    return String.format("#%06X", rgb)
}

data class TextSpanStyle(
    val start: Int,
    val end: Int,
    val fontSizeSp: Float? = null,
    val colorArgb: Long? = null,
    val highlightArgb: Long? = null,
    val fontKey: String? = null,
    val isBold: Boolean? = null,
    val isItalic: Boolean? = null,
    val isUnderline: Boolean? = null,
    val isStrikethrough: Boolean? = null
) {
    fun isEmpty(): Boolean =
        fontSizeSp == null &&
            colorArgb == null &&
            highlightArgb == null &&
            fontKey == null &&
            isBold == null &&
            isItalic == null &&
            isUnderline == null &&
            isStrikethrough == null

    fun toJson(): JSONObject = JSONObject().apply {
        put("s", start)
        put("e", end)
        fontSizeSp?.let { put("fs", it.toDouble()) }
        colorArgb?.let { put("c", it) }
        highlightArgb?.let { put("h", it) }
        fontKey?.let { put("f", it) }
        isBold?.let { put("b", it) }
        isItalic?.let { put("i", it) }
        isUnderline?.let { put("u", it) }
        isStrikethrough?.let { put("st", it) }
    }

    companion object {
        fun fromJson(obj: JSONObject): TextSpanStyle = TextSpanStyle(
            start = obj.optInt("s", 0),
            end = obj.optInt("e", 0),
            fontSizeSp = if (obj.has("fs")) obj.optDouble("fs").toFloat() else null,
            colorArgb = if (obj.has("c")) obj.optLong("c") else null,
            highlightArgb = if (obj.has("h")) obj.optLong("h") else null,
            fontKey = if (obj.has("f")) obj.optString("f") else null,
            isBold = if (obj.has("b")) obj.optBoolean("b") else null,
            isItalic = if (obj.has("i")) obj.optBoolean("i") else null,
            isUnderline = if (obj.has("u")) obj.optBoolean("u") else null,
            isStrikethrough = if (obj.has("st")) obj.optBoolean("st") else null
        )
    }
}

data class PdfTextAnnotation(
    val id: String = UUID.randomUUID().toString(),
    val pageIndex: Int = 0,
    val pageUid: String = "",
    val isReplace: Boolean = false,
    val xFraction: Float = 0.12f,
    val yFraction: Float = 0.12f,
    val widthFraction: Float = 0.42f,
    val heightFraction: Float = 0f,
    val text: String = "Double-tap to edit text",
    val fontKey: String = EditorFont.INTER.key,
    val fontSizePt: Float = 14f,
    val textColorArgb: Long = 0xFF14181FL,
    val backgroundColorArgb: Long = 0x00000000L,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isUnderline: Boolean = false,
    val alignment: EditorAlign = EditorAlign.LEFT,
    val origText: String? = null,
    val origFontKey: String? = null,
    val origFontSizePt: Float? = null,
    val origTextColorArgb: Long? = null,
    val origIsBold: Boolean? = null,
    val origIsItalic: Boolean? = null,
    val origIsUnderline: Boolean? = null,
    val cellLeftFraction: Float? = null,
    val cellRightFraction: Float? = null
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("page", pageIndex)
        put("pUid", pageUid)
        put("rep", isReplace)
        put("x", xFraction.toDouble())
        put("y", yFraction.toDouble())
        put("w", widthFraction.toDouble())
        put("h", heightFraction.toDouble())
        put("text", text)
        put("font", fontKey)
        put("fs", fontSizePt.toDouble())
        put("c", textColorArgb)
        put("bg", backgroundColorArgb)
        put("b", isBold)
        put("i", isItalic)
        put("u", isUnderline)
        put("align", alignment.key)
        origText?.let { put("oText", it) }
        origFontKey?.let { put("oFont", it) }
        origFontSizePt?.let { put("oFs", it.toDouble()) }
        origTextColorArgb?.let { put("oC", it) }
        origIsBold?.let { put("oB", it) }
        origIsItalic?.let { put("oI", it) }
        origIsUnderline?.let { put("oU", it) }
        cellLeftFraction?.let { put("cL", it.toDouble()) }
        cellRightFraction?.let { put("cR", it.toDouble()) }
    }

    companion object {
        fun fromJson(obj: JSONObject): PdfTextAnnotation = PdfTextAnnotation(
            id = obj.optString("id", UUID.randomUUID().toString()),
            pageIndex = obj.optInt("page", 0),
            pageUid = obj.optString("pUid", ""),
            isReplace = obj.optBoolean("rep", false),
            xFraction = obj.optDouble("x", 0.12).toFloat().coerceIn(0f, 0.96f),
            yFraction = obj.optDouble("y", 0.12).toFloat().coerceIn(0f, 0.96f),
            widthFraction = obj.optDouble("w", 0.42).toFloat().coerceIn(0.03f, 0.98f),
            heightFraction = obj.optDouble("h", 0.0).toFloat().coerceIn(0f, 0.5f),
            text = obj.optString("text", ""),
            fontKey = obj.optString("font", EditorFont.INTER.key),
            fontSizePt = obj.optDouble("fs", 14.0).toFloat().coerceIn(6f, 72f),
            textColorArgb = obj.optLong("c", 0xFF14181FL),
            backgroundColorArgb = obj.optLong("bg", 0x00000000L),
            isBold = obj.optBoolean("b", false),
            isItalic = obj.optBoolean("i", false),
            isUnderline = obj.optBoolean("u", false),
            alignment = EditorAlign.fromKey(obj.optString("align", "left")),
            origText = if (obj.has("oText")) obj.optString("oText") else null,
            origFontKey = if (obj.has("oFont")) obj.optString("oFont") else null,
            origFontSizePt = if (obj.has("oFs")) obj.optDouble("oFs").toFloat() else null,
            origTextColorArgb = if (obj.has("oC")) obj.optLong("oC") else null,
            origIsBold = if (obj.has("oB")) obj.optBoolean("oB") else null,
            origIsItalic = if (obj.has("oI")) obj.optBoolean("oI") else null,
            origIsUnderline = if (obj.has("oU")) obj.optBoolean("oU") else null,
            cellLeftFraction = if (obj.has("cL")) obj.optDouble("cL").toFloat() else null,
            cellRightFraction = if (obj.has("cR")) obj.optDouble("cR").toFloat() else null
        )
    }
}

data class WhiteoutRect(
    val id: String = UUID.randomUUID().toString(),
    val pageIndex: Int = 0,
    val pageUid: String = "",
    val xFraction: Float = 0.1f,
    val yFraction: Float = 0.2f,
    val widthFraction: Float = 0.35f,
    val heightFraction: Float = 0.06f,
    val colorArgb: Long = 0xFFFFFFFFL,
    val isHighlighter: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("page", pageIndex)
        put("pUid", pageUid)
        put("x", xFraction.toDouble())
        put("y", yFraction.toDouble())
        put("w", widthFraction.toDouble())
        put("h", heightFraction.toDouble())
        put("c", colorArgb)
        put("hl", isHighlighter)
    }

    companion object {
        fun fromJson(obj: JSONObject): WhiteoutRect = WhiteoutRect(
            id = obj.optString("id", UUID.randomUUID().toString()),
            pageIndex = obj.optInt("page", 0),
            pageUid = obj.optString("pUid", ""),
            xFraction = obj.optDouble("x", 0.1).toFloat().coerceIn(0f, 0.95f),
            yFraction = obj.optDouble("y", 0.2).toFloat().coerceIn(0f, 0.95f),
            widthFraction = obj.optDouble("w", 0.35).toFloat().coerceIn(0.05f, 0.98f),
            heightFraction = obj.optDouble("h", 0.06).toFloat().coerceIn(0.02f, 0.6f),
            colorArgb = obj.optLong("c", 0xFFFFFFFFL),
            isHighlighter = obj.optBoolean("hl", false)
        )
    }
}

data class DocumentFormatState(
    val fontKey: String = EditorFont.INTER.key,
    val fontSizeSp: Float = 15f,
    val textColorArgb: Long = 0xFF14181FL,
    val highlightColorArgb: Long = 0x00000000L,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isUnderline: Boolean = false,
    val isStrikethrough: Boolean = false,
    val alignment: EditorAlign = EditorAlign.LEFT,
    val lineHeightMultiplier: Float = 1.45f,
    val letterSpacingSp: Float = 0f,
    val pageMarginPt: Float = 44f,
    val pageSize: PageSizePreset = PageSizePreset.A4,
    val paperColorArgb: Long = 0xFFFFFFFFL,
    val showPageNumbers: Boolean = true,
    val headerText: String = "",
    val footerText: String = "",
    val spans: List<TextSpanStyle> = emptyList(),
    val pdfAnnotations: List<PdfTextAnnotation> = emptyList(),
    val whiteoutRects: List<WhiteoutRect> = emptyList(),
    val logicalPages: List<PdfLogicalPage> = emptyList(),
    val imageOverlays: List<PdfImageOverlay> = emptyList(),
    val formFields: List<PdfFormFieldOverlay> = emptyList(),
    val shapes: List<PdfShapeOverlay> = emptyList()
) {
    fun toJsonString(): String {
        val root = JSONObject().apply {
            put("fontKey", fontKey)
            put("fontSizeSp", fontSizeSp.toDouble())
            put("textColorArgb", textColorArgb)
            put("highlightColorArgb", highlightColorArgb)
            put("isBold", isBold)
            put("isItalic", isItalic)
            put("isUnderline", isUnderline)
            put("isStrikethrough", isStrikethrough)
            put("alignment", alignment.key)
            put("lineHeightMultiplier", lineHeightMultiplier.toDouble())
            put("letterSpacingSp", letterSpacingSp.toDouble())
            put("pageMarginPt", pageMarginPt.toDouble())
            put("pageSize", pageSize.key)
            put("paperColorArgb", paperColorArgb)
            put("showPageNumbers", showPageNumbers)
            put("headerText", headerText)
            put("footerText", footerText)
            put("spans", JSONArray().apply { spans.forEach { put(it.toJson()) } })
            put("pdfAnnotations", JSONArray().apply { pdfAnnotations.forEach { put(it.toJson()) } })
            put("whiteoutRects", JSONArray().apply { whiteoutRects.forEach { put(it.toJson()) } })
            put("logicalPages", JSONArray().apply { logicalPages.forEach { put(it.toJson()) } })
            put("imageOverlays", JSONArray().apply { imageOverlays.forEach { put(it.toJson()) } })
            put("formFields", JSONArray().apply { formFields.forEach { put(it.toJson()) } })
            put("shapes", JSONArray().apply { shapes.forEach { put(it.toJson()) } })
        }
        return root.toString()
    }

    companion object {
        fun fromJsonString(raw: String?): DocumentFormatState {
            if (raw.isNullOrBlank()) return DocumentFormatState()
            return try {
                val obj = JSONObject(raw)
                val spansArr = obj.optJSONArray("spans") ?: JSONArray()
                val spans = (0 until spansArr.length()).mapNotNull { idx ->
                    spansArr.optJSONObject(idx)?.let { TextSpanStyle.fromJson(it) }
                }
                val annArr = obj.optJSONArray("pdfAnnotations") ?: JSONArray()
                val anns = (0 until annArr.length()).mapNotNull { idx ->
                    annArr.optJSONObject(idx)?.let { PdfTextAnnotation.fromJson(it) }
                }
                val rectArr = obj.optJSONArray("whiteoutRects") ?: JSONArray()
                val rects = (0 until rectArr.length()).mapNotNull { idx ->
                    rectArr.optJSONObject(idx)?.let { WhiteoutRect.fromJson(it) }
                }
                val lpArr = obj.optJSONArray("logicalPages") ?: JSONArray()
                val lps = (0 until lpArr.length()).mapNotNull { idx ->
                    lpArr.optJSONObject(idx)?.let { PdfLogicalPage.fromJson(it) }
                }
                val imgArr = obj.optJSONArray("imageOverlays") ?: JSONArray()
                val imgs = (0 until imgArr.length()).mapNotNull { idx ->
                    imgArr.optJSONObject(idx)?.let { PdfImageOverlay.fromJson(it) }
                }
                val frmArr = obj.optJSONArray("formFields") ?: JSONArray()
                val frms = (0 until frmArr.length()).mapNotNull { idx ->
                    frmArr.optJSONObject(idx)?.let { PdfFormFieldOverlay.fromJson(it) }
                }
                val shpArr = obj.optJSONArray("shapes") ?: JSONArray()
                val shps = (0 until shpArr.length()).mapNotNull { idx ->
                    shpArr.optJSONObject(idx)?.let { PdfShapeOverlay.fromJson(it) }
                }
                DocumentFormatState(
                    fontKey = obj.optString("fontKey", EditorFont.INTER.key),
                    fontSizeSp = obj.optDouble("fontSizeSp", 15.0).toFloat().coerceIn(8f, 72f),
                    textColorArgb = obj.optLong("textColorArgb", 0xFF14181FL),
                    highlightColorArgb = obj.optLong("highlightColorArgb", 0x00000000L),
                    isBold = obj.optBoolean("isBold", false),
                    isItalic = obj.optBoolean("isItalic", false),
                    isUnderline = obj.optBoolean("isUnderline", false),
                    isStrikethrough = obj.optBoolean("isStrikethrough", false),
                    alignment = EditorAlign.fromKey(obj.optString("alignment", "left")),
                    lineHeightMultiplier = obj.optDouble("lineHeightMultiplier", 1.45).toFloat().coerceIn(1.0f, 2.5f),
                    letterSpacingSp = obj.optDouble("letterSpacingSp", 0.0).toFloat().coerceIn(-1f, 6f),
                    pageMarginPt = obj.optDouble("pageMarginPt", 44.0).toFloat().coerceIn(16f, 84f),
                    pageSize = PageSizePreset.fromKey(obj.optString("pageSize", "a4")),
                    paperColorArgb = obj.optLong("paperColorArgb", 0xFFFFFFFFL),
                    showPageNumbers = obj.optBoolean("showPageNumbers", true),
                    headerText = obj.optString("headerText", ""),
                    footerText = obj.optString("footerText", ""),
                    spans = spans,
                    pdfAnnotations = anns,
                    whiteoutRects = rects,
                    logicalPages = lps,
                    imageOverlays = imgs,
                    formFields = frms,
                    shapes = shps
                )
            } catch (_: Exception) {
                DocumentFormatState()
            }
        }
    }
}

enum class ExportFormat(
    val extension: String,
    val mimeType: String,
    val label: String,
    val subtitle: String
) {
    PDF("pdf", "application/pdf", "PDF Document (.pdf)", "Print-ready with fonts, colors & overlays"),
    HTML("html", "text/html", "Rich Web Page (.html)", "Keeps all formatting for Word / browsers"),
    TXT("txt", "text/plain", "Plain Text (.txt)", "Lightweight universal text copy")
}
