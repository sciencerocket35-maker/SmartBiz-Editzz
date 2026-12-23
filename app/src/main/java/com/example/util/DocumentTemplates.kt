package com.example.util

import com.example.data.model.DocumentFormatState
import com.example.data.model.EditorAlign
import com.example.data.model.EditorFont
import com.example.data.model.TextSpanStyle

data class DocumentTemplate(
    val id: String,
    val title: String,
    val subtitle: String,
    val fileName: String,
    val content: String,
    val formatState: DocumentFormatState
)

object DocumentTemplates {
    val all: List<DocumentTemplate> by lazy {
        listOf(
            DocumentTemplate(
                id = "blank",
                title = "Blank Pro Document",
                subtitle = "Clean A4 sheet ready to type & style",
                fileName = "Untitled Document.pdf",
                content = "",
                formatState = DocumentFormatState(
                    fontKey = EditorFont.INTER.key,
                    fontSizeSp = 15f,
                    lineHeightMultiplier = 1.5f
                )
            ),
            DocumentTemplate(
                id = "invoice",
                title = "Business Invoice",
                subtitle = "Crisp billing sheet with styled totals",
                fileName = "Invoice_2026_001.pdf",
                content = buildString {
                    appendLine("INVOICE")
                    appendLine("SmartBiz Studio LLC")
                    appendLine("120 Market Street, Suite 400 • billing@smartbiz.studio")
                    appendLine()
                    appendLine("BILL TO:")
                    appendLine("Acme Global Partners")
                    appendLine("Attn: Accounts Payable")
                    appendLine()
                    appendLine("Invoice No: INV-2026-001")
                    appendLine("Date Issued: December 21, 2026")
                    appendLine("Due Date: January 20, 2027")
                    appendLine()
                    appendLine("DESCRIPTION                              QTY       AMOUNT")
                    appendLine("----------------------------------------------------------")
                    appendLine("Executive Document Design & PDF Pack      1       $850.00")
                    appendLine("Brand Typography & Template Setup         2       $400.00")
                    appendLine("Express Cloud Delivery                    1       $120.00")
                    appendLine()
                    appendLine("TOTAL DUE: $1,370.00")
                    appendLine()
                    appendLine("Thank you for your business. Please remit payment within 30 days.")
                }.trimEnd(),
                formatState = DocumentFormatState(
                    fontKey = EditorFont.INTER.key,
                    fontSizeSp = 13f,
                    headerText = "SmartBiz Studio LLC • Official Invoice",
                    footerText = "Confidential Billing Document",
                    spans = listOf(
                        TextSpanStyle(start = 0, end = 7, fontSizeSp = 28f, colorArgb = 0xFF0B63CEL, isBold = true, fontKey = EditorFont.PLUS_JAKARTA.key),
                        TextSpanStyle(start = 8, end = 27, fontSizeSp = 15f, isBold = true, colorArgb = 0xFF0F2B5CL)
                    )
                )
            ),
            DocumentTemplate(
                id = "memo",
                title = "Executive Letterhead",
                subtitle = "Serif editorial tone for client letters",
                fileName = "Executive_Memo.pdf",
                content = buildString {
                    appendLine("QUARTERLY PROJECT UPDATE")
                    appendLine("December 21, 2026")
                    appendLine()
                    appendLine("Dear Leadership Team,")
                    appendLine()
                    appendLine("I am pleased to share that our Q4 document workflow upgrade is complete and ready for distribution across mobile and desktop workstations.")
                    appendLine()
                    appendLine("Key Highlights:")
                    appendLine("• Unified rich text styling with custom fonts, sizes, colors, and highlights")
                    appendLine("• Direct in-place PDF editing with whiteout cover blocks and text overlays")
                    appendLine("• Instant one-tap PDF, HTML, and TXT downloads for effortless sharing")
                    appendLine()
                    appendLine("Please feel free to edit any paragraph above, customize your typography, and download a print-ready PDF copy directly from the top toolbar.")
                    appendLine()
                    appendLine("Warm regards,")
                    appendLine("Operations Director")
                }.trimEnd(),
                formatState = DocumentFormatState(
                    fontKey = EditorFont.MERRIWEATHER.key,
                    fontSizeSp = 14f,
                    lineHeightMultiplier = 1.6f,
                    headerText = "EXECUTIVE MEMORANDUM",
                    spans = listOf(
                        TextSpanStyle(start = 0, end = 24, fontSizeSp = 22f, colorArgb = 0xFF0F2B5CL, isBold = true, fontKey = EditorFont.PLAYFAIR.key),
                        TextSpanStyle(start = 25, end = 42, fontSizeSp = 12f, colorArgb = 0xFF64748BL, isItalic = true)
                    )
                )
            ),
            DocumentTemplate(
                id = "proposal",
                title = "Creative Brief",
                subtitle = "Modern typography with accent highlights",
                fileName = "Project_Brief.pdf",
                content = buildString {
                    appendLine("Product Launch Brief")
                    appendLine("Client: Horizon Labs   |   Version: 1.0")
                    appendLine()
                    appendLine("Objective")
                    appendLine("Deliver a crisp, modern document suite that works smoothly on both laptops and mobile devices with zero friction.")
                    appendLine()
                    appendLine("Core Deliverables")
                    appendLine("1. Editable PDF & rich text studio canvas")
                    appendLine("2. Full typography palette (font, size, color, highlight, alignment)")
                    appendLine("3. Instant export to PDF, HTML, and plain text")
                }.trimEnd(),
                formatState = DocumentFormatState(
                    fontKey = EditorFont.PLUS_JAKARTA.key,
                    fontSizeSp = 14f,
                    alignment = EditorAlign.LEFT,
                    spans = listOf(
                        TextSpanStyle(start = 0, end = 20, fontSizeSp = 26f, colorArgb = 0xFF0F766EL, isBold = true),
                        TextSpanStyle(start = 21, end = 58, fontSizeSp = 12f, colorArgb = 0xFF526071L, highlightArgb = 0xFFCCFBF1L)
                    )
                )
            )
        )
    }
}
