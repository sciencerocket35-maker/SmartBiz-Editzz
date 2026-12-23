package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.AbsoluteSizeSpan
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.text.style.UnderlineSpan
import androidx.core.content.FileProvider
import com.example.data.model.DocumentFormatState
import com.example.data.model.EditorAlign
import com.example.data.model.EditorFont
import com.example.data.model.ExportFormat
import com.example.data.model.PdfProLogic
import com.example.data.model.colorLongToHex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

sealed class ExportResult {
    data class Success(val message: String, val fileName: String, val shareFile: File? = null) : ExportResult()
    data class Failure(val error: String) : ExportResult()
}

object DocumentExportManager {

    private fun buildFileName(rawName: String, format: ExportFormat): String {
        val base = rawName.substringBeforeLast(".")
            .replace(Regex("[^a-zA-Z0-9._\\- ]"), "_")
            .trim()
            .ifEmpty { "SmartBiz_Document" }
        return "$base.${format.extension}"
    }

    fun buildExportFileName(rawName: String, format: ExportFormat): String = buildFileName(rawName, format)

    suspend fun generateBytes(
        context: Context,
        title: String,
        text: String,
        formatState: DocumentFormatState,
        sourcePdfPath: String?,
        exportFormat: ExportFormat,
        preferOriginalPdfCanvas: Boolean
    ): ByteArray = withContext(Dispatchers.IO) {
        when (exportFormat) {
            ExportFormat.TXT -> text.toByteArray(Charsets.UTF_8)
            ExportFormat.HTML -> generateHtml(title, text, formatState).toByteArray(Charsets.UTF_8)
            ExportFormat.PDF -> {
                val pdfFile = sourcePdfPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
                if (preferOriginalPdfCanvas && pdfFile != null) {
                    generateAnnotatedPdfBytes(context, pdfFile, formatState)
                } else {
                    generateRichTextPdfBytes(context, text, formatState)
                }
            }
        }
    }

    suspend fun saveDirectlyToDownloads(
        context: Context,
        rawFileName: String,
        text: String,
        formatState: DocumentFormatState,
        sourcePdfPath: String?,
        exportFormat: ExportFormat,
        preferOriginalPdfCanvas: Boolean
    ): ExportResult = withContext(Dispatchers.IO) {
        try {
            val fileName = buildFileName(rawFileName, exportFormat)
            val bytes = generateBytes(
                context = context,
                title = rawFileName,
                text = text,
                formatState = formatState,
                sourcePdfPath = sourcePdfPath,
                exportFormat = exportFormat,
                preferOriginalPdfCanvas = preferOriginalPdfCanvas
            )

            // Also mirror to cache for instant one-tap Share/Open action
            val cacheFile = writeBytesToCache(context, fileName, bytes)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, exportFormat.mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/SmartBizEditz")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Could not create download entry.")
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(bytes)
                    out.flush()
                }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                ExportResult.Success(
                    message = "Downloaded '$fileName' to Downloads/SmartBizEditz",
                    fileName = fileName,
                    shareFile = cacheFile
                )
            } else {
                ExportResult.Success(
                    message = "Prepared '$fileName' — tap Save As or Share to store it.",
                    fileName = fileName,
                    shareFile = cacheFile
                )
            }
        } catch (e: Exception) {
            ExportResult.Failure("Download failed: ${e.localizedMessage ?: "Unknown error"}")
        }
    }

    suspend fun writeToUri(
        context: Context,
        targetUri: Uri,
        rawFileName: String,
        text: String,
        formatState: DocumentFormatState,
        sourcePdfPath: String?,
        exportFormat: ExportFormat,
        preferOriginalPdfCanvas: Boolean
    ): ExportResult = withContext(Dispatchers.IO) {
        try {
            val fileName = buildFileName(rawFileName, exportFormat)
            val bytes = generateBytes(
                context = context,
                title = rawFileName,
                text = text,
                formatState = formatState,
                sourcePdfPath = sourcePdfPath,
                exportFormat = exportFormat,
                preferOriginalPdfCanvas = preferOriginalPdfCanvas
            )
            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: return@withContext ExportResult.Failure("Could not open selected destination.")

            val cacheFile = writeBytesToCache(context, fileName, bytes)
            ExportResult.Success("Saved '$fileName' successfully!", fileName, cacheFile)
        } catch (e: Exception) {
            ExportResult.Failure("Export failed: ${e.localizedMessage ?: "Unknown error"}")
        }
    }

    suspend fun prepareShareFile(
        context: Context,
        rawFileName: String,
        text: String,
        formatState: DocumentFormatState,
        sourcePdfPath: String?,
        exportFormat: ExportFormat,
        preferOriginalPdfCanvas: Boolean
    ): File = withContext(Dispatchers.IO) {
        val fileName = buildFileName(rawFileName, exportFormat)
        val bytes = generateBytes(context, rawFileName, text, formatState, sourcePdfPath, exportFormat, preferOriginalPdfCanvas)
        writeBytesToCache(context, fileName, bytes)
    }

    private fun writeBytesToCache(context: Context, fileName: String, bytes: ByteArray): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { it.write(bytes) }
        return file
    }

    fun launchShareIntent(context: Context, file: File, format: ExportFormat) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = format.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Share ${file.name}").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun launchOpenIntent(context: Context, file: File, format: ExportFormat) {
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, format.mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            launchShareIntent(context, file, format)
        }
    }

    private fun generateRichTextPdfBytes(
        context: Context,
        text: String,
        formatState: DocumentFormatState
    ): ByteArray {
        val pdfDocument = PdfDocument()
        try {
            val pageW = formatState.pageSize.widthPt
            val pageH = formatState.pageSize.heightPt
            val margin = formatState.pageMarginPt.toInt().coerceIn(20, 96)
            val headerReserve = if (formatState.headerText.isNotBlank()) 24 else 0
            val footerReserve = if (formatState.showPageNumbers || formatState.footerText.isNotBlank()) 24 else 0
            val contentW = (pageW - margin * 2).coerceAtLeast(100)
            val contentH = (pageH - margin * 2 - headerReserve - footerReserve).coerceAtLeast(120)

            val baseFont = EditorFont.fromKey(formatState.fontKey)
            val baseTypeface = baseFont.toAndroidTypeface(context, formatState.isBold, formatState.isItalic)
            val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = formatState.textColorArgb.toInt()
                textSize = formatState.fontSizeSp
                typeface = baseTypeface
                letterSpacing = if (formatState.fontSizeSp > 0f) formatState.letterSpacingSp / formatState.fontSizeSp else 0f
                isUnderlineText = formatState.isUnderline
                isStrikeThruText = formatState.isStrikethrough
            }

            val spannable = SpannableStringBuilder(text.ifEmpty { " " })

            // Apply document-level highlight if enabled
            if (((formatState.highlightColorArgb ushr 24) and 0xFFL) > 0L) {
                spannable.setSpan(
                    BackgroundColorSpan(formatState.highlightColorArgb.toInt()),
                    0,
                    spannable.length,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }

            // Apply per-selection rich spans
            formatState.spans.forEach { span ->
                val start = span.start.coerceIn(0, spannable.length)
                val end = span.end.coerceIn(start, spannable.length)
                if (end <= start) return@forEach

                span.fontSizeSp?.let { fs ->
                    spannable.setSpan(AbsoluteSizeSpan(fs.toInt(), false), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                span.colorArgb?.let { c ->
                    spannable.setSpan(ForegroundColorSpan(c.toInt()), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                span.highlightArgb?.let { h ->
                    val alpha = (h ushr 24) and 0xFFL
                    if (alpha > 0L) {
                        spannable.setSpan(BackgroundColorSpan(h.toInt()), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                }
                span.fontKey?.let { fk ->
                    val tf = EditorFont.fromKey(fk).toAndroidTypeface(
                        context,
                        span.isBold ?: formatState.isBold,
                        span.isItalic ?: formatState.isItalic
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        spannable.setSpan(TypefaceSpan(tf), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                }
                if (span.isBold != null || span.isItalic != null) {
                    val b = span.isBold ?: formatState.isBold
                    val it = span.isItalic ?: formatState.isItalic
                    val style = when {
                        b && it -> Typeface.BOLD_ITALIC
                        b -> Typeface.BOLD
                        it -> Typeface.ITALIC
                        else -> Typeface.NORMAL
                    }
                    spannable.setSpan(StyleSpan(style), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                if (span.isUnderline == true) {
                    spannable.setSpan(UnderlineSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                if (span.isStrikethrough == true) {
                    spannable.setSpan(StrikethroughSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }

            val alignment = when (formatState.alignment) {
                EditorAlign.CENTER -> Layout.Alignment.ALIGN_CENTER
                EditorAlign.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
                else -> Layout.Alignment.ALIGN_NORMAL
            }

            val fullLayout = StaticLayout.Builder.obtain(spannable, 0, spannable.length, textPaint, contentW)
                .setAlignment(alignment)
                .setLineSpacing(0f, formatState.lineHeightMultiplier)
                .setIncludePad(true)
                .apply {
                    if (formatState.alignment == EditorAlign.JUSTIFY && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        setJustificationMode(Layout.JUSTIFICATION_MODE_INTER_WORD)
                    }
                }
                .build()

            // Slice lines cleanly into pages
            val pageRanges = mutableListOf<Pair<Int, Int>>() // firstLine to lastLine (inclusive)
            var currentStartLine = 0
            var pageStartTop = 0
            for (line in 0 until fullLayout.lineCount) {
                val lineBottom = fullLayout.getLineBottom(line)
                if (line > currentStartLine && (lineBottom - pageStartTop) > contentH) {
                    pageRanges.add(currentStartLine to (line - 1))
                    currentStartLine = line
                    pageStartTop = fullLayout.getLineTop(line)
                }
            }
            if (currentStartLine < fullLayout.lineCount) {
                pageRanges.add(currentStartLine to (fullLayout.lineCount - 1))
            }
            if (pageRanges.isEmpty()) {
                pageRanges.add(0 to 0)
            }

            val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDarkColor(formatState.paperColorArgb)) Color.LTGRAY else Color.parseColor("#64748B")
                textSize = 9f
                typeface = Typeface.SANS_SERIF
            }

            val totalPages = pageRanges.size
            pageRanges.forEachIndexed { idx, (firstLine, lastLine) ->
                val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, idx + 1).create()
                val page = pdfDocument.startPage(pageInfo)
                val canvas = page.canvas

                // Paper background
                canvas.drawColor(formatState.paperColorArgb.toInt())

                // Header
                if (formatState.headerText.isNotBlank()) {
                    canvas.drawText(formatState.headerText, margin.toFloat(), (margin - 8).coerceAtLeast(18).toFloat(), metaPaint)
                }

                // Body slice
                val sliceTop = fullLayout.getLineTop(firstLine)
                val sliceBottom = fullLayout.getLineBottom(lastLine)
                canvas.save()
                canvas.clipRect(
                    margin.toFloat(),
                    (margin + headerReserve).toFloat(),
                    (pageW - margin).toFloat(),
                    (margin + headerReserve + (sliceBottom - sliceTop)).toFloat()
                )
                canvas.translate(margin.toFloat(), (margin + headerReserve - sliceTop).toFloat())
                fullLayout.draw(canvas)
                canvas.restore()

                // Footer & page number
                val footerY = (pageH - margin / 2).toFloat()
                if (formatState.footerText.isNotBlank()) {
                    metaPaint.textAlign = Paint.Align.LEFT
                    canvas.drawText(formatState.footerText, margin.toFloat(), footerY, metaPaint)
                }
                if (formatState.showPageNumbers) {
                    metaPaint.textAlign = Paint.Align.RIGHT
                    canvas.drawText("Page ${idx + 1} of $totalPages", (pageW - margin).toFloat(), footerY, metaPaint)
                    metaPaint.textAlign = Paint.Align.LEFT
                }

                pdfDocument.finishPage(page)
            }

            val out = ByteArrayOutputStream()
            pdfDocument.writeTo(out)
            return out.toByteArray()
        } finally {
            pdfDocument.close()
        }
    }

    private fun generateAnnotatedPdfBytes(
        context: Context,
        sourcePdf: File,
        formatState: DocumentFormatState
    ): ByteArray {
        runCatching {
            return PdfBoxTextExtractor.exportSejdaPdfWithPdfBox(context, sourcePdf, formatState)
        }
        val pfd = ParcelFileDescriptor.open(sourcePdf, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = PdfRenderer(pfd)
        val outDoc = PdfDocument()
        try {
            val scale = 2f // Crisp 144 DPI export rendering
            for (pageIndex in 0 until renderer.pageCount) {
                val srcPage = renderer.openPage(pageIndex)
                val pageW = srcPage.width
                val pageH = srcPage.height
                val bitmap = Bitmap.createBitmap(
                    (pageW * scale).toInt().coerceAtLeast(1),
                    (pageH * scale).toInt().coerceAtLeast(1),
                    Bitmap.Config.ARGB_8888
                )
                bitmap.eraseColor(Color.WHITE)
                srcPage.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                srcPage.close()

                val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageIndex + 1).create()
                val outPage = outDoc.startPage(pageInfo)
                val canvas = outPage.canvas

                canvas.drawBitmap(bitmap, null, RectF(0f, 0f, pageW.toFloat(), pageH.toFloat()), null)
                bitmap.recycle()

                // Draw whiteout & highlight rectangles
                formatState.whiteoutRects
                    .filter { it.pageIndex == pageIndex }
                    .forEach { rect ->
                        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = rect.colorArgb.toInt()
                            if (rect.isHighlighter) alpha = 95
                            style = Paint.Style.FILL
                        }
                        val left = rect.xFraction * pageW
                        val top = rect.yFraction * pageH
                        val right = left + rect.widthFraction * pageW
                        val bottom = top + rect.heightFraction * pageH
                        canvas.drawRect(left, top, right, bottom, paint)
                    }

                // Draw rich text annotations
                formatState.pdfAnnotations
                    .filter { it.pageIndex == pageIndex }
                    .forEach { ann ->
                        if (ann.isReplace && !PdfProLogic.isReplaceAnnotationModified(ann)) {
                            return@forEach
                        }
                        val left = ann.xFraction * pageW
                        val top = ann.yFraction * pageH
                        val boxW = (ann.widthFraction * pageW).toInt().coerceAtLeast(48)
                        val font = EditorFont.fromKey(ann.fontKey)
                        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = ann.textColorArgb.toInt()
                            textSize = ann.fontSizePt
                            typeface = font.toAndroidTypeface(context, ann.isBold, ann.isItalic)
                            isUnderlineText = ann.isUnderline
                        }
                        val layoutAlign = when (ann.alignment) {
                            EditorAlign.CENTER -> Layout.Alignment.ALIGN_CENTER
                            EditorAlign.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
                            else -> Layout.Alignment.ALIGN_NORMAL
                        }
                        val layout = StaticLayout.Builder.obtain(ann.text, 0, ann.text.length, textPaint, boxW)
                            .setAlignment(layoutAlign)
                            .setLineSpacing(0f, 1.25f)
                            .setIncludePad(false)
                            .build()

                        val bgAlpha = (ann.backgroundColorArgb ushr 24) and 0xFFL
                        val safeBg = if (bgAlpha > 0L) ann.backgroundColorArgb
                            else if (ann.isReplace) 0xFFFFFFFFL else 0x00000000L
                        if (((safeBg ushr 24) and 0xFFL) > 0L) {
                            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = safeBg.toInt()
                                style = Paint.Style.FILL
                            }
                            val padX = if (ann.isReplace) 0.5f else 3f
                            val padY = if (ann.isReplace) 0.5f else 2f
                            if (ann.isReplace) {
                                val (clLeft, clW) = PdfProLogic.clampCoverBounds(
                                    xPx = left - 0.5f,
                                    desiredWidthPx = boxW + 1f,
                                    cellLeftNorm = ann.cellLeftFraction,
                                    cellRightNorm = ann.cellRightFraction,
                                    pageWidthPx = pageW.toFloat()
                                )
                                canvas.drawRect(
                                    clLeft,
                                    top - padY,
                                    clLeft + clW,
                                    top + layout.height + padY,
                                    bgPaint
                                )
                            } else {
                                canvas.drawRoundRect(
                                    left - padX,
                                    top - padY,
                                    left + boxW + padX,
                                    top + layout.height + padY,
                                    3f,
                                    3f,
                                    bgPaint
                                )
                            }
                        }
                        canvas.save()
                        canvas.translate(left, top)
                        layout.draw(canvas)
                        canvas.restore()
                    }

                outDoc.finishPage(outPage)
            }

            val out = ByteArrayOutputStream()
            outDoc.writeTo(out)
            return out.toByteArray()
        } finally {
            outDoc.close()
            renderer.close()
            pfd.close()
        }
    }

    private fun generateHtml(title: String, text: String, formatState: DocumentFormatState): String {
        val font = EditorFont.fromKey(formatState.fontKey)
        val fg = colorLongToHex(formatState.textColorArgb)
        val bg = colorLongToHex(formatState.paperColorArgb)
        val hl = if (((formatState.highlightColorArgb ushr 24) and 0xFFL) > 0L) {
            "background-color:${colorLongToHex(formatState.highlightColorArgb)};"
        } else ""
        val decs = buildList {
            if (formatState.isUnderline) add("underline")
            if (formatState.isStrikethrough) add("line-through")
        }.joinToString(" ").ifEmpty { "none" }

        val styledBody = buildHtmlWithSpans(text, formatState)

        return """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>${escapeHtml(title)}</title>
              <style>
                body {
                  margin: 0;
                  padding: 32px;
                  background: #eef2f6;
                  font-family: ${font.cssFamily};
                }
                .page {
                  max-width: ${formatState.pageSize.widthPt}pt;
                  min-height: ${formatState.pageSize.heightPt}pt;
                  margin: 0 auto;
                  background: $bg;
                  color: $fg;
                  padding: ${formatState.pageMarginPt}pt;
                  box-shadow: 0 8px 30px rgba(15, 23, 42, 0.10);
                  font-size: ${formatState.fontSizeSp}pt;
                  line-height: ${formatState.lineHeightMultiplier};
                  letter-spacing: ${formatState.letterSpacingSp}px;
                  text-align: ${formatState.alignment.cssValue};
                  font-weight: ${if (formatState.isBold) "700" else "400"};
                  font-style: ${if (formatState.isItalic) "italic" else "normal"};
                  text-decoration: $decs;
                  $hl
                  white-space: pre-wrap;
                  box-sizing: border-box;
                }
                .meta {
                  font-size: 9pt;
                  color: #64748b;
                  margin-bottom: 18px;
                }
                @media print {
                  body { background: #fff; padding: 0; }
                  .page { box-shadow: none; margin: 0; }
                }
              </style>
            </head>
            <body>
              <div class="page">
                ${if (formatState.headerText.isNotBlank()) "<div class=\"meta\">${escapeHtml(formatState.headerText)}</div>" else ""}
                <div>$styledBody</div>
                ${if (formatState.footerText.isNotBlank()) "<div class=\"meta\" style=\"margin-top:24px\">${escapeHtml(formatState.footerText)}</div>" else ""}
              </div>
            </body>
            </html>
        """.trimIndent()
    }

    private fun buildHtmlWithSpans(text: String, formatState: DocumentFormatState): String {
        if (formatState.spans.isEmpty()) return escapeHtml(text)
        val boundaries = sortedSetOf(0, text.length)
        formatState.spans.forEach { s ->
            boundaries.add(s.start.coerceIn(0, text.length))
            boundaries.add(s.end.coerceIn(0, text.length))
        }
        val pts = boundaries.toList()
        val sb = StringBuilder()
        for (i in 0 until pts.size - 1) {
            val a = pts[i]
            val b = pts[i + 1]
            if (b <= a) continue
            val segment = escapeHtml(text.substring(a, b))
            val active = formatState.spans.filter { it.start <= a && it.end >= b }
            if (active.isEmpty()) {
                sb.append(segment)
                continue
            }
            val css = StringBuilder()
            active.forEach { sp ->
                sp.fontSizeSp?.let { css.append("font-size:${it}pt;") }
                sp.colorArgb?.let { css.append("color:${colorLongToHex(it)};") }
                sp.highlightArgb?.let {
                    if (((it ushr 24) and 0xFFL) > 0L) {
                        css.append("background-color:${colorLongToHex(it)};")
                    }
                }
                sp.fontKey?.let { css.append("font-family:${EditorFont.fromKey(it).cssFamily};") }
                if (sp.isBold == true) css.append("font-weight:700;")
                if (sp.isBold == false) css.append("font-weight:400;")
                if (sp.isItalic == true) css.append("font-style:italic;")
                if (sp.isItalic == false) css.append("font-style:normal;")
                if (sp.isUnderline == true && sp.isStrikethrough == true) {
                    css.append("text-decoration:underline line-through;")
                } else if (sp.isUnderline == true) {
                    css.append("text-decoration:underline;")
                } else if (sp.isStrikethrough == true) {
                    css.append("text-decoration:line-through;")
                }
            }
            sb.append("<span style=\"$css\">$segment</span>")
        }
        return sb.toString()
    }

    private fun escapeHtml(raw: String): String =
        raw.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

    private fun isDarkColor(argb: Long): Boolean {
        val r = ((argb shr 16) and 0xFFL) / 255.0
        val g = ((argb shr 8) and 0xFFL) / 255.0
        val b = (argb and 0xFFL) / 255.0
        val lum = 0.299 * r + 0.587 * g + 0.114 * b
        return lum < 0.45
    }
}
