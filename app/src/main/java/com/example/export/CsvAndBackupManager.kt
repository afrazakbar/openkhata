package com.example.export

import android.content.Context
import com.example.core.Money
import com.example.data.local.DocumentEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.PartyEntity
import com.example.data.local.ProductEntity
import java.io.File

/**
 * Open CSV export utilities for cloud data fetched from Supabase.
 * Local SQLite database backup/restore has been replaced because Supabase PostgreSQL
 * is now the single authoritative source of truth.
 */
object CsvAndBackupManager {

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return if (escaped.contains(',') || escaped.contains('"') || escaped.contains('\n')) "\"$escaped\"" else escaped
    }

    fun writeCsvFile(context: Context, fileName: String, content: String): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, fileName)
        file.writeText(content, Charsets.UTF_8)
        return file
    }

    fun exportSalesRegisterCsv(docs: List<DocumentEntity>): String = buildString {
        appendLine("Doc Number,Type,Status,Date,Party,GSTIN,Tax Treatment,Taxable (INR),CGST,SGST,IGST,Cess,Shipping,Round Off,Grand Total,Paid,Balance")
        docs.forEach { d ->
            val bal = (d.grandTotalPaise - d.paidAmountPaise).coerceAtLeast(0L)
            appendLine(
                listOf(
                    d.docNumber, d.docType, d.status, Money.formatDate(d.docDateMillis, "yyyy-MM-dd"),
                    d.partyName, d.partyGstin, d.taxTreatment,
                    Money.paiseToPlainRupees(d.taxableTotalPaise),
                    Money.paiseToPlainRupees(d.cgstTotalPaise),
                    Money.paiseToPlainRupees(d.sgstTotalPaise),
                    Money.paiseToPlainRupees(d.igstTotalPaise),
                    Money.paiseToPlainRupees(d.cessTotalPaise),
                    Money.paiseToPlainRupees(d.shippingPaise),
                    Money.paiseToPlainRupees(d.roundOffPaise),
                    Money.paiseToPlainRupees(d.grandTotalPaise),
                    Money.paiseToPlainRupees(d.paidAmountPaise),
                    Money.paiseToPlainRupees(bal),
                ).joinToString(",") { csvEscape(it) },
            )
        }
    }

    fun exportProductsCsv(products: List<ProductEntity>): String = buildString {
        appendLine("Name,SKU,Barcode,HSN/SAC,Category,Unit,Is Service,Purchase Price,Sales Price,MRP,GST %,Current Stock,Weighted Avg Cost,Reorder Threshold")
        products.forEach { p ->
            appendLine(
                listOf(
                    p.name, p.sku, p.barcode, p.hsnSac, p.category, p.unit,
                    p.isService.toString(),
                    Money.paiseToPlainRupees(p.purchasePricePaise),
                    Money.paiseToPlainRupees(p.salesPricePaise),
                    Money.paiseToPlainRupees(p.mrpPaise),
                    Money.bpsToPercentString(p.taxRateBps),
                    Money.qtyMilliToString(p.currentStockMilli),
                    Money.paiseToPlainRupees(p.avgCostPaise),
                    Money.qtyMilliToString(p.reorderThresholdMilli),
                ).joinToString(",") { csvEscape(it) },
            )
        }
    }

    fun exportPartiesCsv(parties: List<PartyEntity>): String = buildString {
        appendLine("Name,Role,Phone,Email,GSTIN,State Code,Billing Address,Payment Terms Days,Credit Limit,Opening Balance")
        parties.forEach { p ->
            appendLine(
                listOf(
                    p.name, p.role, p.phone, p.email, p.gstin, p.stateCode,
                    p.billingAddress, p.paymentTermsDays.toString(),
                    Money.paiseToPlainRupees(p.creditLimitPaise),
                    Money.paiseToPlainRupees(p.openingBalancePaise),
                ).joinToString(",") { csvEscape(it) },
            )
        }
    }

    fun exportExpensesCsv(expenses: List<ExpenseEntity>): String = buildString {
        appendLine("Expense No,Date,Category,Description,Payment Method,Base Amount,Tax/ITC,Total Amount,Reference")
        expenses.forEach { e ->
            appendLine(
                listOf(
                    e.expenseNumber, Money.formatDate(e.dateMillis, "yyyy-MM-dd"),
                    e.category, e.description, e.paymentMethod,
                    Money.paiseToPlainRupees(e.baseAmountPaise),
                    Money.paiseToPlainRupees(e.taxPaise),
                    Money.paiseToPlainRupees(e.totalAmountPaise),
                    e.reference,
                ).joinToString(",") { csvEscape(it) },
            )
        }
    }
}
