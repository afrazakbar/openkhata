package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.core.IndianStates
import com.example.core.Money
import com.example.core.TaxTreatment
import com.example.data.local.DocumentEntity
import com.example.data.local.DocumentLineEntity
import com.example.data.local.OrganizationEntity
import com.example.data.local.PartyEntity
import com.example.data.repository.DocTypes
import com.example.data.repository.PartyLedgerEntry
import java.io.File
import java.io.FileOutputStream

object InvoicePdfGenerator {

    private val FOREST = Color.parseColor("#143A2C")
    private val LIME = Color.parseColor("#84CC16")
    private val INK = Color.parseColor("#16211B")
    private val MUTED = Color.parseColor("#53635A")
    private val BORDER = Color.parseColor("#D6DCD0")
    private val TINT_BG = Color.parseColor("#F2F5EE")

    fun generateInvoiceA4Pdf(
        context: Context,
        org: OrganizationEntity,
        doc: DocumentEntity,
        lines: List<DocumentLineEntity>,
        party: PartyEntity?,
    ): File {
        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyWhite = Paint().apply {
            color = Color.parseColor("#E3ECE7")
            textSize = 9.5f
            isAntiAlias = true
        }
        val heading = Paint().apply {
            color = INK
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        val text = Paint().apply {
            color = INK
            textSize = 9.5f
            isAntiAlias = true
        }
        val textRight = Paint(text).apply { textAlign = Paint.Align.RIGHT }
        val boldRight = Paint(heading).apply { textSize = 9.5f; textAlign = Paint.Align.RIGHT }
        val muted = Paint().apply { color = MUTED; textSize = 8.5f; isAntiAlias = true }
        val linePaint = Paint().apply { color = BORDER; strokeWidth = 1f }
        val fillPaint = Paint().apply { style = Paint.Style.FILL }

        // Header banner
        fillPaint.color = FOREST
        canvas.drawRect(0f, 0f, 595f, 108f, fillPaint)
        fillPaint.color = LIME
        canvas.drawRect(0f, 104f, 595f, 108f, fillPaint)

        canvas.drawText(org.name, 36f, 40f, titlePaint)
        var hy = 56f
        if (org.address.isNotBlank()) {
            canvas.drawText(org.address.take(65), 36f, hy, bodyWhite); hy += 13f
        }
        val orgMeta = buildList {
            if (org.gstin.isNotBlank()) add("GSTIN: ${org.gstin}")
            if (org.pan.isNotBlank()) add("PAN: ${org.pan}")
            add("State: ${IndianStates.nameFor(org.stateCode)} (${org.stateCode})")
        }.joinToString("  |  ")
        canvas.drawText(orgMeta, 36f, hy, bodyWhite); hy += 13f
        if (org.phone.isNotBlank() || org.email.isNotBlank()) {
            canvas.drawText(listOf(org.phone, org.email).filter { it.isNotBlank() }.joinToString("  •  "), 36f, hy, bodyWhite)
        }

        val docTitlePaint = Paint(titlePaint).apply { textAlign = Paint.Align.RIGHT; textSize = 15f }
        canvas.drawText(DocTypes.displayName(doc.docType).uppercase(), 559f, 40f, docTitlePaint)
        val metaRight = Paint(bodyWhite).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("No: ${doc.docNumber}", 559f, 58f, metaRight)
        canvas.drawText("Date: ${Money.formatDate(doc.docDateMillis)}", 559f, 72f, metaRight)
        doc.dueDateMillis?.let {
            canvas.drawText("Due: ${Money.formatDate(it)}", 559f, 86f, metaRight)
        }

        // Party & Supply details box
        var y = 128f
        fillPaint.color = TINT_BG
        canvas.drawRoundRect(36f, y, 559f, y + 66f, 6f, 6f, fillPaint)
        canvas.drawText("BILL TO", 48f, y + 18f, muted)
        canvas.drawText(doc.partyName, 48f, y + 34f, heading)
        val pAddr = party?.billingAddress.orEmpty()
        if (pAddr.isNotBlank()) canvas.drawText(pAddr.take(55), 48f, y + 48f, text)
        val pMeta = buildList {
            if (doc.partyGstin.isNotBlank()) add("GSTIN: ${doc.partyGstin}")
            if (doc.partyStateCode.isNotBlank()) add("Place of Supply: ${IndianStates.nameFor(doc.partyStateCode)} (${doc.partyStateCode})")
        }.joinToString("  |  ")
        if (pMeta.isNotBlank()) canvas.drawText(pMeta, 48f, y + 60f, muted)

        val statusRight = Paint(heading).apply { textAlign = Paint.Align.RIGHT; textSize = 9.5f; color = FOREST }
        canvas.drawText("STATUS: ${doc.status}", 547f, y + 20f, statusRight)
        canvas.drawText(TaxTreatment.fromKey(doc.taxTreatment).label, 547f, y + 36f, Paint(muted).apply { textAlign = Paint.Align.RIGHT })

        // Items Table Header
        y = 216f
        fillPaint.color = FOREST
        canvas.drawRect(36f, y, 559f, y + 24f, fillPaint)
        val th = Paint(bodyWhite).apply { typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); color = Color.WHITE; textSize = 8.5f }
        val thRight = Paint(th).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("#", 42f, y + 16f, th)
        canvas.drawText("Item / Description", 58f, y + 16f, th)
        canvas.drawText("HSN", 252f, y + 16f, th)
        canvas.drawText("Qty", 320f, y + 16f, thRight)
        canvas.drawText("Rate", 378f, y + 16f, thRight)
        canvas.drawText("Taxable", 446f, y + 16f, thRight)
        canvas.drawText("Tax", 495f, y + 16f, thRight)
        canvas.drawText("Total", 553f, y + 16f, thRight)

        y += 24f
        lines.take(18).forEachIndexed { idx, line ->
            if (idx % 2 == 1) {
                fillPaint.color = Color.parseColor("#FAFAF7")
                canvas.drawRect(36f, y, 559f, y + 22f, fillPaint)
            }
            val taxAmt = line.cgstPaise + line.sgstPaise + line.igstPaise + line.cessPaise
            canvas.drawText("${idx + 1}", 42f, y + 15f, muted)
            canvas.drawText(line.description.take(32), 58f, y + 15f, text)
            canvas.drawText(line.hsnSac.ifBlank { "-" }, 252f, y + 15f, muted)
            canvas.drawText("${Money.qtyMilliToString(line.qtyMilli)} ${line.unit}", 320f, y + 15f, textRight)
            canvas.drawText(Money.paiseToPlainRupees(line.unitPricePaise), 378f, y + 15f, textRight)
            canvas.drawText(Money.paiseToPlainRupees(line.taxablePaise), 446f, y + 15f, textRight)
            canvas.drawText(Money.paiseToPlainRupees(taxAmt), 495f, y + 15f, textRight)
            canvas.drawText(Money.formatInr(line.lineTotalPaise, symbol = "", showDecimals = true), 553f, y + 15f, textRight)
            y += 22f
            canvas.drawLine(36f, y, 559f, y, linePaint)
        }

        // Totals section
        y += 16f
        val leftX = 330f
        fun totalRow(label: String, value: Long, bold: Boolean = false) {
            canvas.drawText(label, leftX, y, if (bold) heading else text)
            canvas.drawText(
                Money.formatInr(value, org.currencySymbol, true, org.indianNumberGrouping),
                553f, y,
                if (bold) boldRight else textRight,
            )
            y += 15f
        }
        totalRow("Subtotal (Taxable)", doc.taxableTotalPaise)
        if (doc.itemDiscountPaise + doc.docDiscountPaise > 0L) {
            canvas.drawText("Total Discounts", leftX, y, muted)
            canvas.drawText("-${Money.formatInr(doc.itemDiscountPaise + doc.docDiscountPaise, org.currencySymbol)}", 553f, y, Paint(muted).apply { textAlign = Paint.Align.RIGHT })
            y += 15f
        }
        if (doc.cgstTotalPaise > 0L) totalRow("CGST", doc.cgstTotalPaise)
        if (doc.sgstTotalPaise > 0L) totalRow("SGST", doc.sgstTotalPaise)
        if (doc.igstTotalPaise > 0L) totalRow("IGST", doc.igstTotalPaise)
        if (doc.cessTotalPaise > 0L) totalRow("Cess", doc.cessTotalPaise)
        if (doc.shippingPaise > 0L) totalRow("Shipping / Charges", doc.shippingPaise)
        if (doc.roundOffPaise != 0L) totalRow("Round Off", doc.roundOffPaise)

        fillPaint.color = FOREST
        canvas.drawRoundRect(leftX - 8f, y - 10f, 559f, y + 14f, 4f, 4f, fillPaint)
        val grandLabel = Paint(heading).apply { color = Color.WHITE; textSize = 11f }
        val grandValue = Paint(grandLabel).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("GRAND TOTAL", leftX, y + 6f, grandLabel)
        canvas.drawText(Money.formatInr(doc.grandTotalPaise, org.currencySymbol, true, org.indianNumberGrouping), 553f, y + 6f, grandValue)
        y += 28f

        if (doc.paidAmountPaise > 0L) {
            totalRow("Paid Amount", doc.paidAmountPaise)
            val bal = (doc.grandTotalPaise - doc.paidAmountPaise).coerceAtLeast(0L)
            totalRow("Balance Due", bal, bold = true)
        }

        // Amount in words
        val wordsY = y.coerceAtLeast(420f)
        fillPaint.color = TINT_BG
        canvas.drawRoundRect(36f, wordsY, 310f, wordsY + 46f, 6f, 6f, fillPaint)
        canvas.drawText("AMOUNT IN WORDS", 46f, wordsY + 14f, muted)
        val words = Money.toIndianWords(doc.grandTotalPaise)
        canvas.drawText(words.take(46), 46f, wordsY + 28f, text)
        if (words.length > 46) canvas.drawText(words.drop(46).take(46), 46f, wordsY + 40f, text)

        // Bank & Terms
        var footY = 660f
        canvas.drawLine(36f, footY - 12f, 559f, footY - 12f, linePaint)
        canvas.drawText("BANK & PAYMENT DETAILS", 36f, footY, heading)
        footY += 14f
        if (org.bankName.isNotBlank()) { canvas.drawText("Bank: ${org.bankName}", 36f, footY, text); footY += 13f }
        if (org.bankAccountNo.isNotBlank()) { canvas.drawText("A/C: ${org.bankAccountNo}  |  IFSC: ${org.bankIfsc}", 36f, footY, text); footY += 13f }
        if (org.upiId.isNotBlank()) { canvas.drawText("UPI ID: ${org.upiId}", 36f, footY, text); footY += 13f }
        if (doc.terms.isNotBlank()) {
            footY += 6f
            canvas.drawText("Terms: ${doc.terms.take(80)}", 36f, footY, muted)
        }

        canvas.drawText("For ${org.name}", 559f, 668f, boldRight)
        canvas.drawLine(410f, 720f, 559f, 720f, linePaint)
        canvas.drawText(org.authorizedSignatory.ifBlank { "Authorized Signatory" }, 559f, 734f, Paint(muted).apply { textAlign = Paint.Align.RIGHT })

        // Footer
        val footerPaint = Paint(muted).apply { textAlign = Paint.Align.CENTER; textSize = 8f }
        canvas.drawText("Generated locally & privately by OpenKhata — Offline-first open-source accounting.", 297.5f, 816f, footerPaint)

        pdf.finishPage(page)
        val dir = File(context.filesDir, "pdfs").apply { mkdirs() }
        val file = File(dir, "${doc.docNumber.replace('/', '_')}.pdf")
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return file
    }

    fun generateThermalReceiptPdf(
        context: Context,
        org: OrganizationEntity,
        doc: DocumentEntity,
        lines: List<DocumentLineEntity>,
    ): File {
        val width = 226 // ~80mm at 72dpi
        val height = (260 + lines.size * 26).coerceAtLeast(320)
        val pdf = PdfDocument()
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(width, height, 1).create())
        val canvas = page.canvas

        val centerBold = Paint().apply {
            color = INK; textSize = 11f; textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); isAntiAlias = true
        }
        val center = Paint().apply {
            color = INK; textSize = 7.5f; textAlign = Paint.Align.CENTER
            typeface = Typeface.MONOSPACE; isAntiAlias = true
        }
        val left = Paint().apply {
            color = INK; textSize = 7.5f; typeface = Typeface.MONOSPACE; isAntiAlias = true
        }
        val right = Paint(left).apply { textAlign = Paint.Align.RIGHT }
        val dash = Paint().apply { color = Color.GRAY; strokeWidth = 0.8f }

        var y = 20f
        canvas.drawText(org.name, width / 2f, y, centerBold); y += 12f
        if (org.gstin.isNotBlank()) { canvas.drawText("GSTIN: ${org.gstin}", width / 2f, y, center); y += 10f }
        if (org.phone.isNotBlank()) { canvas.drawText(org.phone, width / 2f, y, center); y += 10f }
        canvas.drawLine(10f, y, width - 10f, y, dash); y += 12f
        canvas.drawText("${doc.docNumber}  ${Money.formatDate(doc.docDateMillis, "dd/MM/yy")}", width / 2f, y, center); y += 11f
        canvas.drawText("Cust: ${doc.partyName.take(26)}", 10f, y, left); y += 10f
        canvas.drawLine(10f, y, width - 10f, y, dash); y += 12f

        lines.forEach { l ->
            canvas.drawText(l.description.take(24), 10f, y, left); y += 10f
            val qtyStr = "${Money.qtyMilliToString(l.qtyMilli)} x ${Money.paiseToPlainRupees(l.unitPricePaise)}"
            canvas.drawText(qtyStr, 14f, y, left)
            canvas.drawText(Money.formatInr(l.lineTotalPaise, "", true), width - 10f, y, right)
            y += 14f
        }
        canvas.drawLine(10f, y, width - 10f, y, dash); y += 12f
        canvas.drawText("Taxable", 10f, y, left)
        canvas.drawText(Money.formatInr(doc.taxableTotalPaise, org.currencySymbol), width - 10f, y, right); y += 11f
        if (doc.totalTaxPaise > 0L) {
            canvas.drawText("GST Total", 10f, y, left)
            canvas.drawText(Money.formatInr(doc.totalTaxPaise, org.currencySymbol), width - 10f, y, right); y += 11f
        }
        if (doc.roundOffPaise != 0L) {
            canvas.drawText("Round Off", 10f, y, left)
            canvas.drawText(Money.formatInr(doc.roundOffPaise, org.currencySymbol), width - 10f, y, right); y += 11f
        }
        val boldL = Paint(left).apply { typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textSize = 9.5f }
        val boldR = Paint(boldL).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("TOTAL", 10f, y + 3f, boldL)
        canvas.drawText(Money.formatInr(doc.grandTotalPaise, org.currencySymbol), width - 10f, y + 3f, boldR); y += 16f
        canvas.drawText("Paid: ${Money.formatInr(doc.paidAmountPaise, org.currencySymbol)}", width / 2f, y, center); y += 14f
        canvas.drawText("Thank you! Visit again.", width / 2f, y, center); y += 10f
        canvas.drawText("Powered by OpenKhata", width / 2f, y, center)

        pdf.finishPage(page)
        val dir = File(context.filesDir, "pdfs").apply { mkdirs() }
        val file = File(dir, "${doc.docNumber.replace('/', '_')}_80mm.pdf")
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return file
    }

    fun generatePartyStatementPdf(
        context: Context,
        org: OrganizationEntity,
        party: PartyEntity,
        entries: List<PartyLedgerEntry>,
    ): File {
        val pdf = PdfDocument()
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        val canvas = page.canvas
        val title = Paint().apply { color = Color.WHITE; textSize = 16f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); isAntiAlias = true }
        val fill = Paint().apply { color = FOREST; style = Paint.Style.FILL }
        canvas.drawRect(0f, 0f, 595f, 80f, fill)
        canvas.drawText("${org.name} — Party Statement", 36f, 38f, title)
        val sub = Paint().apply { color = Color.parseColor("#E3ECE7"); textSize = 9.5f; isAntiAlias = true }
        canvas.drawText("Party: ${party.name}  |  GSTIN: ${party.gstin.ifBlank { "Unregistered" }}", 36f, 58f, sub)

        val text = Paint().apply { color = INK; textSize = 9f; isAntiAlias = true }
        val right = Paint(text).apply { textAlign = Paint.Align.RIGHT }
        var y = 112f
        val head = Paint(text).apply { typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
        val headR = Paint(head).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("Date", 36f, y, head)
        canvas.drawText("Ref", 110f, y, head)
        canvas.drawText("Particulars", 200f, y, head)
        canvas.drawText("Debit", 400f, y, headR)
        canvas.drawText("Credit", 475f, y, headR)
        canvas.drawText("Balance", 559f, y, headR)
        y += 8f
        canvas.drawLine(36f, y, 559f, y, Paint().apply { color = FOREST; strokeWidth = 1.2f })
        y += 16f

        entries.take(35).forEach { e ->
            canvas.drawText(Money.formatDate(e.dateMillis, "dd/MM/yy"), 36f, y, text)
            canvas.drawText(e.reference.take(14), 110f, y, text)
            canvas.drawText(e.description.take(26), 200f, y, text)
            canvas.drawText(if (e.debitPaise > 0L) Money.paiseToPlainRupees(e.debitPaise) else "-", 400f, y, right)
            canvas.drawText(if (e.creditPaise > 0L) Money.paiseToPlainRupees(e.creditPaise) else "-", 475f, y, right)
            val suffix = if (e.runningBalancePaise >= 0L) " Dr" else " Cr"
            canvas.drawText(Money.formatInr(kotlin.math.abs(e.runningBalancePaise), "") + suffix, 559f, y, right)
            y += 18f
        }
        pdf.finishPage(page)
        val dir = File(context.filesDir, "pdfs").apply { mkdirs() }
        val file = File(dir, "Statement_${party.name.replace(Regex("[^A-Za-z0-9]"), "_")}.pdf")
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return file
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}
