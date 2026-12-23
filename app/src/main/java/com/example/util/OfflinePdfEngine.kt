package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.model.PageSizePreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class ToolOutputResult(
    val file: File,
    val displayName: String,
    val mimeType: String,
    val pageCount: Int,
    val inputBytes: Long,
    val outputBytes: Long,
    val savedLocation: String,
    val previewText: String? = null
)

data class PdfTransformOptions(
    val rotationDeg: Int = 0,
    val perPageRotations: Map<Int, Int> = emptyMap(),
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val grayscale: Boolean = false,
    val cropMarginPercent: Int = 0,
    val cropRectsByPage: Map<Int, NormalizedCropRect> = emptyMap(),
    val targetPageSize: PageSizePreset? = null,
    val compressionQuality: Int = 82,
    val maxRenderWidthPx: Int = 1400,
    val watermarkText: String = "",
    val watermarkOpacity: Float = 0.28f,
    val watermarkColor: Int = AndroidColor.rgb(100, 116, 139),
    val redactPageIndex: Int = -1,
    val redactXFrac: Float = 0.1f,
    val redactYFrac: Float = 0.2f,
    val redactWFrac: Float = 0.5f,
    val redactHFrac: Float = 0.08f,
    val headerText: String = "",
    val footerText: String = "",
    val showPageNumbers: Boolean = false,
    val pageNumberAtTop: Boolean = false,
    val pageNumberAlign: Int = 1, // 0=left,1=center,2=right
    val batesPrefix: String = "",
    val batesStart: Int = 1,
    val signatureBitmap: Bitmap? = null,
    val signaturePageIndex: Int = 0,
    val signatureTargetPages: Set<Int> = emptySet(),
    val signatureXFrac: Float = 0.55f,
    val signatureYFrac: Float = 0.72f,
    val signatureWidthFrac: Float = 0.28f,
    val metadataBanner: String = "",
    val outputBaseName: String = "SmartBiz_Output"
)

object OfflinePdfEngine {

    private fun workDir(context: Context): File {
        val dir = File(context.cacheDir, "pdf_tools_work")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun exportDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    suspend fun copyUriToTempFile(context: Context, uri: Uri, ext: String = "pdf"): File = withContext(Dispatchers.IO) {
        val f = File(workDir(context), "in_${System.nanoTime()}.$ext")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(f).use { output -> input.copyTo(output) }
        }
        f
    }

    suspend fun getPageCount(file: File): Int = withContext(Dispatchers.IO) {
        runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { it.pageCount }
            }
        }.getOrDefault(0)
    }

    suspend fun renderThumbnail(file: File, pageIndex: Int, maxWidthPx: Int = 220): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (pageIndex !in 0 until renderer.pageCount) return@withContext null
                    val page = renderer.openPage(pageIndex)
                    try {
                        val aspect = page.height.toFloat() / page.width.coerceAtLeast(1)
                        val w = maxWidthPx.coerceIn(100, 960)
                        val h = (w * aspect).toInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(AndroidColor.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    } finally {
                        page.close()
                    }
                }
            }
        }.getOrNull()
    }

    fun parsePageRanges(spec: String, totalPages: Int): List<Int> {
        if (totalPages <= 0) return emptyList()
        if (spec.isBlank()) return (0 until totalPages).toList()
        val result = mutableListOf<Int>()
        spec.split(",", ";").map { it.trim() }.filter { it.isNotEmpty() }.forEach { token ->
            if (token.contains("-")) {
                val parts = token.split("-").mapNotNull { it.trim().toIntOrNull() }
                if (parts.size == 2) {
                    val start = parts[0].coerceIn(1, totalPages)
                    val end = parts[1].coerceIn(1, totalPages)
                    val range = if (start <= end) start..end else start downTo end
                    range.forEach { result.add(it - 1) }
                }
            } else {
                token.toIntOrNull()?.let { n ->
                    if (n in 1..totalPages) result.add(n - 1)
                }
            }
        }
        return result.ifEmpty { (0 until totalPages).toList() }
    }

    private fun renderPageBitmap(
        renderer: PdfRenderer,
        index: Int,
        maxWidthPx: Int,
        jpegQuality: Int,
        grayscale: Boolean
    ): Bitmap {
        val page = renderer.openPage(index)
        try {
            val aspect = page.height.toFloat() / page.width.coerceAtLeast(1)
            val targetW = maxWidthPx.coerceIn(300, 1800)
            val targetH = (targetW * aspect).toInt().coerceAtLeast(1)
            val raw = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            raw.eraseColor(AndroidColor.WHITE)
            page.render(raw, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

            val processed = if (grayscale) {
                val gray = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                val c = Canvas(gray)
                val cm = ColorMatrix().apply { setSaturation(0f) }
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { colorFilter = ColorMatrixColorFilter(cm) }
                c.drawBitmap(raw, 0f, 0f, p)
                raw.recycle()
                gray
            } else raw

            if (jpegQuality < 95) {
                val bos = ByteArrayOutputStream()
                processed.compress(Bitmap.CompressFormat.JPEG, jpegQuality.coerceIn(15, 95), bos)
                val bytes = bos.toByteArray()
                processed.recycle()
                return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
            return processed
        } finally {
            page.close()
        }
    }

    private fun cropBitmap(src: Bitmap, cropPercent: Int): Bitmap {
        if (cropPercent <= 0) return src
        val frac = (cropPercent.coerceIn(1, 35)) / 100f
        val dx = (src.width * frac).toInt()
        val dy = (src.height * frac).toInt()
        val nw = (src.width - dx * 2).coerceAtLeast(50)
        val nh = (src.height - dy * 2).coerceAtLeast(50)
        val cropped = Bitmap.createBitmap(src, dx, dy, nw, nh)
        src.recycle()
        return cropped
    }

    private fun cropBitmapByRect(src: Bitmap, rawRect: NormalizedCropRect): Bitmap {
        val rect = ToolPrecisionLogic.clampCropRect(rawRect)
        if (!ToolPrecisionLogic.isCustomCrop(rect)) return src
        val dx = (src.width * rect.left).toInt().coerceIn(0, (src.width - 50).coerceAtLeast(0))
        val dy = (src.height * rect.top).toInt().coerceIn(0, (src.height - 50).coerceAtLeast(0))
        val nw = (src.width * rect.widthFrac).toInt().coerceIn(50.coerceAtMost(src.width - dx), src.width - dx)
        val nh = (src.height * rect.heightFrac).toInt().coerceIn(50.coerceAtMost(src.height - dy), src.height - dy)
        val cropped = Bitmap.createBitmap(src, dx, dy, nw, nh)
        if (cropped !== src) src.recycle()
        return cropped
    }

    private fun transformBitmap(src: Bitmap, rotationDeg: Int, flipH: Boolean, flipV: Boolean): Bitmap {
        val rot = ((rotationDeg % 360) + 360) % 360
        if (rot == 0 && !flipH && !flipV) return src
        val m = Matrix()
        if (rot != 0) m.postRotate(rot.toFloat())
        if (flipH || flipV) m.postScale(if (flipH) -1f else 1f, if (flipV) -1f else 1f)
        val out = Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
        if (out !== src) src.recycle()
        return out
    }

    private fun stampOverlays(
        canvas: Canvas,
        pageW: Int,
        pageH: Int,
        pageNum1Based: Int,
        totalPages: Int,
        opts: PdfTransformOptions
    ) {
        if (opts.redactPageIndex == pageNum1Based - 1) {
            val rp = Paint().apply {
                color = AndroidColor.BLACK
                style = Paint.Style.FILL
            }
            val left = opts.redactXFrac * pageW
            val top = opts.redactYFrac * pageH
            canvas.drawRect(
                left,
                top,
                (left + opts.redactWFrac * pageW).coerceAtMost(pageW.toFloat()),
                (top + opts.redactHFrac * pageH).coerceAtMost(pageH.toFloat()),
                rp
            )
        }

        if (opts.watermarkText.isNotBlank()) {
            val wp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = opts.watermarkColor
                alpha = (opts.watermarkOpacity.coerceIn(0.08f, 0.85f) * 255).toInt()
                textAlign = Paint.Align.CENTER
                isFakeBoldText = true
            }
            val placement = ToolPrecisionLogic.computeCenteredWatermark(
                pageWidth = pageW.toFloat(),
                pageHeight = pageH.toFloat(),
                text = opts.watermarkText,
                angleDeg = 35f,
                measureWidth = { txt, sz ->
                    wp.textSize = sz
                    wp.measureText(txt)
                },
                ascentForSize = { sz ->
                    wp.textSize = sz
                    wp.ascent()
                },
                descentForSize = { sz ->
                    wp.textSize = sz
                    wp.descent()
                }
            )
            wp.textSize = placement.textSize
            canvas.save()
            canvas.translate(placement.centerX, placement.centerY)
            canvas.rotate(-placement.angleDeg)
            canvas.drawText(opts.watermarkText, 0f, placement.baselineOffsetY, wp)
            canvas.restore()
        }

        val sigTargets = if (opts.signatureTargetPages.isNotEmpty()) {
            opts.signatureTargetPages
        } else {
            setOf(opts.signaturePageIndex)
        }
        if (opts.signatureBitmap != null && (pageNum1Based - 1) in sigTargets) {
            val sig = opts.signatureBitmap
            val targetW = (pageW * opts.signatureWidthFrac.coerceIn(0.12f, 0.55f))
            val aspect = sig.height.toFloat() / sig.width.coerceAtLeast(1)
            val targetH = targetW * aspect
            val sx = (opts.signatureXFrac * pageW).coerceIn(0f, (pageW - targetW).coerceAtLeast(0f))
            val sy = (opts.signatureYFrac * pageH).coerceIn(0f, (pageH - targetH).coerceAtLeast(0f))
            canvas.drawBitmap(sig, null, RectF(sx, sy, sx + targetW, sy + targetH), Paint(Paint.FILTER_BITMAP_FLAG))
        }

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.rgb(55, 65, 81)
            textSize = (pageW * 0.019f).coerceIn(9f, 14f)
        }
        val margin = pageW * 0.045f

        if (opts.headerText.isNotBlank()) {
            labelPaint.textAlign = Paint.Align.LEFT
            canvas.drawText(opts.headerText, margin, margin * 0.85f, labelPaint)
        }
        if (opts.footerText.isNotBlank()) {
            labelPaint.textAlign = Paint.Align.LEFT
            canvas.drawText(opts.footerText, margin, pageH - margin * 0.5f, labelPaint)
        }
        if (opts.showPageNumbers) {
            val txt = "Page $pageNum1Based of $totalPages"
            labelPaint.textAlign = when (opts.pageNumberAlign) {
                0 -> Paint.Align.LEFT
                2 -> Paint.Align.RIGHT
                else -> Paint.Align.CENTER
            }
            val x = when (opts.pageNumberAlign) {
                0 -> margin
                2 -> pageW - margin
                else -> pageW / 2f
            }
            val y = if (opts.pageNumberAtTop) margin * 0.85f else pageH - margin * 0.5f
            canvas.drawText(txt, x, y, labelPaint)
        }
        if (opts.batesPrefix.isNotBlank()) {
            val num = opts.batesStart + (pageNum1Based - 1)
            val stamp = String.format(Locale.US, "%s%04d", opts.batesPrefix.trim(), num)
            labelPaint.textAlign = Paint.Align.RIGHT
            labelPaint.isFakeBoldText = true
            labelPaint.color = AndroidColor.rgb(4, 120, 87)
            canvas.drawText(stamp, pageW - margin, pageH - margin * 0.5f, labelPaint)
        }
    }

    private fun drawBitmapToPage(doc: PdfDocument, bmp: Bitmap, pageNum: Int, totalPages: Int, opts: PdfTransformOptions) {
        val targetW = opts.targetPageSize?.widthPt ?: 595
        val targetH = if (opts.targetPageSize != null) {
            opts.targetPageSize.heightPt
        } else {
            val aspect = bmp.height.toFloat() / bmp.width.coerceAtLeast(1)
            (targetW * aspect).toInt().coerceIn(200, 1200)
        }
        val info = PdfDocument.PageInfo.Builder(targetW, targetH, pageNum).create()
        val page = doc.startPage(info)
        val canvas = page.canvas
        canvas.drawColor(AndroidColor.WHITE)

        val scale = minOf(targetW.toFloat() / bmp.width.coerceAtLeast(1), targetH.toFloat() / bmp.height.coerceAtLeast(1))
        val drawW = bmp.width * scale
        val drawH = bmp.height * scale
        val left = (targetW - drawW) / 2f
        val top = (targetH - drawH) / 2f
        canvas.drawBitmap(bmp, null, RectF(left, top, left + drawW, top + drawH), Paint(Paint.FILTER_BITMAP_FLAG))

        stampOverlays(canvas, targetW, targetH, pageNum, totalPages, opts)
        doc.finishPage(page)
    }

    suspend fun transformPdf(
        context: Context,
        inputFile: File,
        orderedPages: List<Int>? = null,
        opts: PdfTransformOptions
    ): ToolOutputResult = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        var outPages = 0
        try {
            ParcelFileDescriptor.open(inputFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val pages = (orderedPages ?: (0 until renderer.pageCount).toList())
                        .filter { it in 0 until renderer.pageCount }
                    outPages = pages.size
                    pages.forEachIndexed { idx, pIdx ->
                        var bmp = renderPageBitmap(renderer, pIdx, opts.maxRenderWidthPx, opts.compressionQuality, opts.grayscale)
                        val customRect = opts.cropRectsByPage[pIdx]
                        if (customRect != null && ToolPrecisionLogic.isCustomCrop(customRect)) {
                            bmp = cropBitmapByRect(bmp, customRect)
                        } else if (opts.cropMarginPercent > 0) {
                            bmp = cropBitmap(bmp, opts.cropMarginPercent)
                        }
                        val pageRot = opts.perPageRotations[pIdx] ?: opts.rotationDeg
                        bmp = transformBitmap(bmp, pageRot, opts.flipHorizontal, opts.flipVertical)
                        drawBitmapToPage(doc, bmp, idx + 1, pages.size, opts)
                        bmp.recycle()
                    }
                }
            }
            val safeName = sanitizeName(opts.outputBaseName) + ".pdf"
            val outFile = File(exportDir(context), safeName)
            FileOutputStream(outFile).use { doc.writeTo(it) }
            val loc = saveToDownloads(context, outFile, "application/pdf", safeName)
            ToolOutputResult(outFile, safeName, "application/pdf", outPages, inputFile.length(), outFile.length(), loc)
        } finally {
            doc.close()
        }
    }

    fun compressionPresetParams(level: Int): Pair<Int, Int> = when (level) {
        0 -> 82 to 1350 // Light (High Quality)
        2 -> 42 to 900  // Maximum (Smallest)
        else -> 62 to 1120 // Balanced
    }

    suspend fun previewCompressPdf(
        context: Context,
        inputFile: File,
        level: Int
    ): ToolOutputResult = withContext(Dispatchers.IO) {
        val (q, maxW) = compressionPresetParams(level)
        val doc = PdfDocument()
        var outPages = 0
        try {
            ParcelFileDescriptor.open(inputFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    outPages = renderer.pageCount
                    val opts = PdfTransformOptions(compressionQuality = q, maxRenderWidthPx = maxW)
                    for (pIdx in 0 until renderer.pageCount) {
                        val bmp = renderPageBitmap(renderer, pIdx, opts.maxRenderWidthPx, opts.compressionQuality, false)
                        drawBitmapToPage(doc, bmp, pIdx + 1, renderer.pageCount, opts)
                        bmp.recycle()
                    }
                }
            }
            val cacheFile = File(workDir(context), "comp_preview_${level}_${inputFile.nameWithoutExtension}.pdf")
            FileOutputStream(cacheFile).use { doc.writeTo(it) }
            ToolOutputResult(
                file = cacheFile,
                displayName = cacheFile.name,
                mimeType = "application/pdf",
                pageCount = outPages,
                inputBytes = inputFile.length(),
                outputBytes = cacheFile.length(),
                savedLocation = "Preview cache"
            )
        } finally {
            doc.close()
        }
    }

    suspend fun exportCachedPdf(
        context: Context,
        cachedFile: File,
        inputBytes: Long,
        pageCount: Int,
        outputBaseName: String
    ): ToolOutputResult = withContext(Dispatchers.IO) {
        val safeName = sanitizeName(outputBaseName) + ".pdf"
        val outFile = File(exportDir(context), safeName)
        cachedFile.copyTo(outFile, overwrite = true)
        val loc = saveToDownloads(context, outFile, "application/pdf", safeName)
        ToolOutputResult(outFile, safeName, "application/pdf", pageCount, inputBytes, outFile.length(), loc)
    }

    suspend fun mergePdfs(
        context: Context,
        files: List<File>,
        alternateMix: Boolean,
        outputBaseName: String
    ): ToolOutputResult = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        val inputBytes = files.sumOf { it.length() }
        val renderers = mutableListOf<Pair<ParcelFileDescriptor, PdfRenderer>>()
        try {
            files.forEach { file ->
                val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                renderers.add(pfd to PdfRenderer(pfd))
            }
            val queue = mutableListOf<Pair<PdfRenderer, Int>>()
            if (alternateMix && renderers.size >= 2) {
                val maxPages = renderers.maxOf { it.second.pageCount }
                for (p in 0 until maxPages) {
                    renderers.forEach { (_, r) ->
                        if (p < r.pageCount) queue.add(r to p)
                    }
                }
            } else {
                renderers.forEach { (_, r) ->
                    for (p in 0 until r.pageCount) queue.add(r to p)
                }
            }
            val opts = PdfTransformOptions(compressionQuality = 90)
            queue.forEachIndexed { idx, (r, pIdx) ->
                val bmp = renderPageBitmap(r, pIdx, 1300, 90, false)
                drawBitmapToPage(doc, bmp, idx + 1, queue.size, opts)
                bmp.recycle()
            }
            val safeName = sanitizeName(outputBaseName) + ".pdf"
            val outFile = File(exportDir(context), safeName)
            FileOutputStream(outFile).use { doc.writeTo(it) }
            val loc = saveToDownloads(context, outFile, "application/pdf", safeName)
            ToolOutputResult(outFile, safeName, "application/pdf", queue.size, inputBytes, outFile.length(), loc)
        } finally {
            doc.close()
            renderers.forEach { (pfd, r) ->
                runCatching { r.close() }
                runCatching { pfd.close() }
            }
        }
    }

    suspend fun splitByPages(
        context: Context,
        inputFile: File,
        pagesPerChunk: Int,
        outputBaseName: String
    ): ToolOutputResult = withContext(Dispatchers.IO) {
        val chunk = pagesPerChunk.coerceAtLeast(1)
        val safeBase = sanitizeName(outputBaseName)
        val zipName = "${safeBase}_split.zip"
        val zipFile = File(exportDir(context), zipName)
        var totalPages = 0
        ParcelFileDescriptor.open(inputFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                totalPages = renderer.pageCount
                ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
                    var part = 1
                    var i = 0
                    while (i < renderer.pageCount) {
                        val end = (i + chunk).coerceAtMost(renderer.pageCount)
                        val partDoc = PdfDocument()
                        val opts = PdfTransformOptions(compressionQuality = 90)
                        for (p in i until end) {
                            val bmp = renderPageBitmap(renderer, p, 1280, 90, false)
                            drawBitmapToPage(partDoc, bmp, (p - i) + 1, end - i, opts)
                            bmp.recycle()
                        }
                        val bos = ByteArrayOutputStream()
                        partDoc.writeTo(bos)
                        partDoc.close()
                        zos.putNextEntry(ZipEntry("${safeBase}_part_${part}.pdf"))
                        zos.write(bos.toByteArray())
                        zos.closeEntry()
                        part++
                        i = end
                    }
                }
            }
        }
        val loc = saveToDownloads(context, zipFile, "application/zip", zipName)
        ToolOutputResult(zipFile, zipName, "application/zip", totalPages, inputFile.length(), zipFile.length(), loc)
    }

    suspend fun splitInHalf(
        context: Context,
        inputFile: File,
        outputBaseName: String
    ): ToolOutputResult = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        var outPages = 0
        try {
            ParcelFileDescriptor.open(inputFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val opts = PdfTransformOptions(compressionQuality = 90)
                    for (p in 0 until renderer.pageCount) {
                        val full = renderPageBitmap(renderer, p, 1600, 90, false)
                        val halfW = (full.width / 2).coerceAtLeast(1)
                        val left = Bitmap.createBitmap(full, 0, 0, halfW, full.height)
                        val right = Bitmap.createBitmap(full, halfW, 0, (full.width - halfW).coerceAtLeast(1), full.height)
                        full.recycle()
                        outPages++
                        drawBitmapToPage(doc, left, outPages, renderer.pageCount * 2, opts)
                        left.recycle()
                        outPages++
                        drawBitmapToPage(doc, right, outPages, renderer.pageCount * 2, opts)
                        right.recycle()
                    }
                }
            }
            val safeName = sanitizeName(outputBaseName) + "_halved.pdf"
            val outFile = File(exportDir(context), safeName)
            FileOutputStream(outFile).use { doc.writeTo(it) }
            val loc = saveToDownloads(context, outFile, "application/pdf", safeName)
            ToolOutputResult(outFile, safeName, "application/pdf", outPages, inputFile.length(), outFile.length(), loc)
        } finally {
            doc.close()
        }
    }

    suspend fun nUpPdf(
        context: Context,
        inputFile: File,
        perSheet: Int,
        outputBaseName: String
    ): ToolOutputResult = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        val sheetCount: Int
        val cols = 2
        val rows = if (perSheet >= 4) 2 else 1
        val sheetW = if (perSheet >= 4) 595 else 842
        val sheetH = if (perSheet >= 4) 842 else 595
        try {
            ParcelFileDescriptor.open(inputFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val slots = cols * rows
                    sheetCount = (renderer.pageCount + slots - 1) / slots
                    val pad = 16f
                    val cellW = (sheetW - pad * (cols + 1)) / cols
                    val cellH = (sheetH - pad * (rows + 1)) / rows
                    var idx = 0
                    for (s in 0 until sheetCount) {
                        val info = PdfDocument.PageInfo.Builder(sheetW, sheetH, s + 1).create()
                        val page = doc.startPage(info)
                        val c = page.canvas
                        c.drawColor(AndroidColor.WHITE)
                        val borderP = Paint().apply {
                            color = AndroidColor.rgb(203, 213, 225)
                            style = Paint.Style.STROKE
                            strokeWidth = 1f
                        }
                        for (slot in 0 until slots) {
                            if (idx >= renderer.pageCount) break
                            val bmp = renderPageBitmap(renderer, idx, 900, 86, false)
                            val col = slot % cols
                            val row = slot / cols
                            val x = pad + col * (cellW + pad)
                            val y = pad + row * (cellH + pad)
                            val scale = minOf(cellW / bmp.width.coerceAtLeast(1), cellH / bmp.height.coerceAtLeast(1))
                            val dw = bmp.width * scale
                            val dh = bmp.height * scale
                            val dst = RectF(x + (cellW - dw) / 2f, y + (cellH - dh) / 2f, x + (cellW + dw) / 2f, y + (cellH + dh) / 2f)
                            c.drawBitmap(bmp, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
                            c.drawRect(dst, borderP)
                            bmp.recycle()
                            idx++
                        }
                        doc.finishPage(page)
                    }
                }
            }
            val safeName = sanitizeName(outputBaseName) + "_${perSheet}up.pdf"
            val outFile = File(exportDir(context), safeName)
            FileOutputStream(outFile).use { doc.writeTo(it) }
            val loc = saveToDownloads(context, outFile, "application/pdf", safeName)
            ToolOutputResult(outFile, safeName, "application/pdf", sheetCount, inputFile.length(), outFile.length(), loc)
        } finally {
            doc.close()
        }
    }

    suspend fun pdfToJpg(
        context: Context,
        inputFile: File,
        quality: Int,
        outputBaseName: String
    ): ToolOutputResult = withContext(Dispatchers.IO) {
        val safeBase = sanitizeName(outputBaseName)
        ParcelFileDescriptor.open(inputFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                if (renderer.pageCount == 1) {
                    val bmp = renderPageBitmap(renderer, 0, 1400, quality, false)
                    val outName = "${safeBase}_page1.jpg"
                    val outFile = File(exportDir(context), outName)
                    FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(30, 96), it) }
                    bmp.recycle()
                    val loc = saveToDownloads(context, outFile, "image/jpeg", outName)
                    return@withContext ToolOutputResult(outFile, outName, "image/jpeg", 1, inputFile.length(), outFile.length(), loc)
                } else {
                    val zipName = "${safeBase}_images.zip"
                    val zipFile = File(exportDir(context), zipName)
                    ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
                        for (p in 0 until renderer.pageCount) {
                            val bmp = renderPageBitmap(renderer, p, 1280, quality, false)
                            val bos = ByteArrayOutputStream()
                            bmp.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(30, 96), bos)
                            bmp.recycle()
                            zos.putNextEntry(ZipEntry("${safeBase}_page_${p + 1}.jpg"))
                            zos.write(bos.toByteArray())
                            zos.closeEntry()
                        }
                    }
                    val loc = saveToDownloads(context, zipFile, "application/zip", zipName)
                    return@withContext ToolOutputResult(zipFile, zipName, "application/zip", renderer.pageCount, inputFile.length(), zipFile.length(), loc)
                }
            }
        }
    }

    suspend fun imagesToPdf(
        context: Context,
        imageUris: List<Uri>,
        pageSize: PageSizePreset,
        outputBaseName: String
    ): ToolOutputResult = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        var totalIn = 0L
        try {
            imageUris.forEachIndexed { idx, uri ->
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@forEachIndexed
                totalIn += bytes.size
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@forEachIndexed
                val opts = PdfTransformOptions(targetPageSize = pageSize)
                drawBitmapToPage(doc, bmp, idx + 1, imageUris.size, opts)
                bmp.recycle()
            }
            val safeName = sanitizeName(outputBaseName) + ".pdf"
            val outFile = File(exportDir(context), safeName)
            FileOutputStream(outFile).use { doc.writeTo(it) }
            val loc = saveToDownloads(context, outFile, "application/pdf", safeName)
            ToolOutputResult(outFile, safeName, "application/pdf", imageUris.size, totalIn, outFile.length(), loc)
        } finally {
            doc.close()
        }
    }

    suspend fun htmlOrTextToPdf(
        context: Context,
        rawInput: String,
        pageSize: PageSizePreset,
        outputBaseName: String
    ): ToolOutputResult = withContext(Dispatchers.IO) {
        val plain = rawInput
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)</p>|</div>|</li>|</h[1-6]>"), "\n\n")
            .replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .trim()
            .ifEmpty { "Empty document" }

        val doc = PdfDocument()
        val pageW = pageSize.widthPt
        val pageH = pageSize.heightPt
        val pad = 44
        val contentW = pageW - pad * 2
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.rgb(17, 24, 39)
            textSize = 12f
        }
        val layout = StaticLayout.Builder.obtain(plain, 0, plain.length, tp, contentW)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(4f, 1.25f)
            .build()

        val maxLineH = pageH - pad * 2
        var line = 0
        var pageNum = 0
        while (line < layout.lineCount) {
            pageNum++
            val info = PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create()
            val page = doc.startPage(info)
            val c = page.canvas
            c.drawColor(AndroidColor.WHITE)
            val startY = layout.getLineTop(line)
            var endLine = line
            while (endLine < layout.lineCount && (layout.getLineBottom(endLine) - startY) <= maxLineH) {
                endLine++
            }
            if (endLine == line) endLine++
            val endY = layout.getLineBottom(endLine - 1)
            c.save()
            c.translate(pad.toFloat(), pad.toFloat() - startY.toFloat())
            c.clipRect(Rect(0, startY, contentW, endY))
            layout.draw(c)
            c.restore()
            doc.finishPage(page)
            line = endLine
        }
        val safeName = sanitizeName(outputBaseName) + ".pdf"
        val outFile = File(exportDir(context), safeName)
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        val loc = saveToDownloads(context, outFile, "application/pdf", safeName)
        ToolOutputResult(outFile, safeName, "application/pdf", pageNum, rawInput.toByteArray().size.toLong(), outFile.length(), loc)
    }

    suspend fun extractReadableText(
        context: Context,
        inputFile: File,
        outputBaseName: String
    ): ToolOutputResult = withContext(Dispatchers.IO) {
        val raw = runCatching { inputFile.readText(Charsets.ISO_8859_1) }.getOrDefault("")
        val matches = Regex("\\(([^()\\\\]{3,200})\\)").findAll(raw)
            .map { it.groupValues[1].trim() }
            .filter { s -> s.any { it.isLetter() } && s.count { it.code in 32..126 } >= s.length * 0.85 }
            .toList()
        val text = if (matches.isNotEmpty()) {
            matches.joinToString("\n")
        } else {
            "Note: This PDF appears to be compressed or scanned images. For full text extraction on any PDF, open this file in the SmartBiz editz Web Studio (uses pdf.js text layer) or retype inside Edit PDF mode."
        }
        val safeName = sanitizeName(outputBaseName) + ".txt"
        val outFile = File(exportDir(context), safeName)
        outFile.writeText(text)
        val loc = saveToDownloads(context, outFile, "text/plain", safeName)
        ToolOutputResult(outFile, safeName, "text/plain", getPageCount(inputFile), inputFile.length(), outFile.length(), loc, previewText = text)
    }

    fun sanitizeName(raw: String): String = FileMetricsHelper.sanitizeFileName(raw, "SmartBiz_Output")

    fun renameExportedFile(context: Context, file: File, desiredBaseName: String, mimeType: String): ToolOutputResult? {
        if (!file.exists()) return null
        val ext = file.extension.ifEmpty {
            when (mimeType) {
                "application/zip" -> "zip"
                "image/jpeg" -> "jpg"
                "text/plain" -> "txt"
                else -> "pdf"
            }
        }
        val newDisplayName = FileMetricsHelper.ensureExtension(desiredBaseName, ext)
        val target = File(exportDir(context), newDisplayName)
        if (file.absolutePath != target.absolutePath) {
            file.copyTo(target, overwrite = true)
        }
        val loc = saveToDownloads(context, target, mimeType, newDisplayName)
        return ToolOutputResult(target, newDisplayName, mimeType, 0, file.length(), target.length(), loc)
    }

    fun saveToDownloads(context: Context, file: File, mimeType: String, fileName: String): String {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/SmartBizEditz")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        file.inputStream().use { inp -> inp.copyTo(out) }
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    context.contentResolver.update(uri, values, null, null)
                    return "Downloads/SmartBizEditz/$fileName"
                }
            }
            "App Storage/${file.name}"
        }.getOrElse { "App Storage/${file.name}" }
    }

    fun shareFile(context: Context, file: File, mimeType: String) {
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share ${file.name}"))
        }
    }
}
