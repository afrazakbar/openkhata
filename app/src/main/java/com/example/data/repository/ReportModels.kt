package com.example.data.repository

import com.example.data.local.DocumentEntity

data class TrialBalanceRow(
    val accountCode: String,
    val accountName: String,
    val accountType: String,
    val debitTotalPaise: Long,
    val creditTotalPaise: Long,
    val netDebitPaise: Long,
    val netCreditPaise: Long,
)

data class TrialBalanceReport(
    val rows: List<TrialBalanceRow>,
    val totalDebitPaise: Long,
    val totalCreditPaise: Long,
    val isBalanced: Boolean,
)

data class ProfitAndLossReport(
    val salesRevenuePaise: Long,
    val shippingIncomePaise: Long,
    val salesReturnsPaise: Long,
    val netRevenuePaise: Long,
    val cogsPaise: Long,
    val grossProfitPaise: Long,
    val operatingExpensesByCategory: List<Pair<String, Long>>,
    val totalExpensesPaise: Long,
    val estimatedNetProfitPaise: Long,
)

data class BalanceSheetReport(
    val cashInHandPaise: Long,
    val bankBalancePaise: Long,
    val accountsReceivablePaise: Long,
    val inventoryAssetPaise: Long,
    val gstInputCreditPaise: Long,
    val totalAssetsPaise: Long,
    val accountsPayablePaise: Long,
    val gstOutputPayablePaise: Long,
    val totalLiabilitiesPaise: Long,
    val equityAndRetainedPaise: Long,
    val totalLiabilitiesAndEquityPaise: Long,
    val isBalanced: Boolean,
)

data class PartyAgingRow(
    val partyId: Long,
    val partyName: String,
    val role: String,
    val bucket0To30Paise: Long,
    val bucket31To60Paise: Long,
    val bucket61To90Paise: Long,
    val bucket90PlusPaise: Long,
    val totalOutstandingPaise: Long,
)

data class HsnSummaryRow(
    val hsnSac: String,
    val totalQtyMilli: Long,
    val taxablePaise: Long,
    val cgstPaise: Long,
    val sgstPaise: Long,
    val igstPaise: Long,
    val cessPaise: Long,
    val totalTaxPaise: Long,
)

data class GstComplianceSummary(
    val outputTaxablePaise: Long,
    val outputCgstPaise: Long,
    val outputSgstPaise: Long,
    val outputIgstPaise: Long,
    val outputCessPaise: Long,
    val outputTotalTaxPaise: Long,
    val inputTaxablePaise: Long,
    val inputCgstPaise: Long,
    val inputSgstPaise: Long,
    val inputIgstPaise: Long,
    val inputCessPaise: Long,
    val inputTotalItcPaise: Long,
    val netPayableTaxPaise: Long,
    val b2bInvoices: List<DocumentEntity>,
    val b2cInvoices: List<DocumentEntity>,
    val hsnSummary: List<HsnSummaryRow>,
)

data class PartyLedgerEntry(
    val dateMillis: Long,
    val reference: String,
    val description: String,
    val debitPaise: Long,
    val creditPaise: Long,
    val runningBalancePaise: Long,
)

data class InventoryValuationSummary(
    val totalItems: Int,
    val lowStockCount: Int,
    val totalCostValuePaise: Long,
    val estimatedRetailValuePaise: Long,
)

data class DailyTrendPoint(
    val label: String,
    val salesPaise: Long,
    val purchasesPaise: Long,
)

enum class DashboardPeriod(val label: String) {
    TODAY("Today"),
    THIS_MONTH("Month"),
    FINANCIAL_YEAR("FY"),
    ALL_TIME("All"),
}

data class DashboardMetrics(
    val periodSalesPaise: Long,
    val periodPurchasesPaise: Long,
    val periodExpensesPaise: Long,
    val periodCashReceivedPaise: Long,
    val estimatedGrossProfitPaise: Long,
    val receivablesPaise: Long,
    val payablesPaise: Long,
    val cashBalancePaise: Long,
    val bankBalancePaise: Long,
    val lowStockCount: Int,
    val overdueInvoiceCount: Int,
    val trendPoints: List<DailyTrendPoint>,
)

object DocTypes {
    const val TAX_INVOICE = "TAX_INVOICE"
    const val NON_GST_INVOICE = "NON_GST_INVOICE"
    const val BILL_OF_SUPPLY = "BILL_OF_SUPPLY"
    const val QUOTATION = "QUOTATION"
    const val ESTIMATE = "ESTIMATE"
    const val PROFORMA = "PROFORMA"
    const val DELIVERY_CHALLAN = "DELIVERY_CHALLAN"
    const val SALES_ORDER = "SALES_ORDER"
    const val PURCHASE_ORDER = "PURCHASE_ORDER"
    const val PURCHASE_INVOICE = "PURCHASE_INVOICE"
    const val CREDIT_NOTE = "CREDIT_NOTE"
    const val DEBIT_NOTE = "DEBIT_NOTE"
    const val SALES_RETURN = "SALES_RETURN"
    const val PURCHASE_RETURN = "PURCHASE_RETURN"

    val SALES_INVOICES = setOf(TAX_INVOICE, NON_GST_INVOICE, BILL_OF_SUPPLY)
    val QUOTES_AND_ESTIMATES = setOf(QUOTATION, ESTIMATE, PROFORMA)
    val ORDERS_AND_CHALLANS = setOf(SALES_ORDER, PURCHASE_ORDER, DELIVERY_CHALLAN)
    val RETURNS_AND_NOTES = setOf(CREDIT_NOTE, DEBIT_NOTE, SALES_RETURN, PURCHASE_RETURN)

    fun displayName(type: String): String = when (type) {
        TAX_INVOICE -> "Tax Invoice"
        NON_GST_INVOICE -> "Non-GST Invoice"
        BILL_OF_SUPPLY -> "Bill of Supply"
        QUOTATION -> "Quotation"
        ESTIMATE -> "Estimate"
        PROFORMA -> "Proforma Invoice"
        DELIVERY_CHALLAN -> "Delivery Challan"
        SALES_ORDER -> "Sales Order"
        PURCHASE_ORDER -> "Purchase Order"
        PURCHASE_INVOICE -> "Purchase Bill"
        CREDIT_NOTE -> "Credit Note"
        DEBIT_NOTE -> "Debit Note"
        SALES_RETURN -> "Sales Return"
        PURCHASE_RETURN -> "Purchase Return"
        else -> type
    }

    fun defaultPrefix(type: String): String = when (type) {
        TAX_INVOICE -> "INV"
        NON_GST_INVOICE -> "BILL"
        BILL_OF_SUPPLY -> "BOS"
        QUOTATION -> "QTN"
        ESTIMATE -> "EST"
        PROFORMA -> "PI"
        DELIVERY_CHALLAN -> "DC"
        SALES_ORDER -> "SO"
        PURCHASE_ORDER -> "PO"
        PURCHASE_INVOICE -> "PUR"
        CREDIT_NOTE -> "CN"
        DEBIT_NOTE -> "DN"
        SALES_RETURN -> "SR"
        PURCHASE_RETURN -> "PR"
        else -> "DOC"
    }

    fun affectsStock(type: String): Boolean = type in setOf(
        TAX_INVOICE, NON_GST_INVOICE, BILL_OF_SUPPLY,
        PURCHASE_INVOICE, SALES_RETURN, CREDIT_NOTE, PURCHASE_RETURN, DEBIT_NOTE,
    )

    fun postsToLedger(type: String): Boolean = affectsStock(type)

    fun isSalesSide(type: String): Boolean = type in setOf(
        TAX_INVOICE, NON_GST_INVOICE, BILL_OF_SUPPLY, QUOTATION, ESTIMATE,
        PROFORMA, DELIVERY_CHALLAN, SALES_ORDER, CREDIT_NOTE, SALES_RETURN,
    )
}

object AccountCodes {
    const val CASH = "1000"
    const val BANK = "1010"
    const val AR = "1100"
    const val INVENTORY = "1200"
    const val GST_INPUT = "1300"
    const val AP = "2000"
    const val CGST_OUTPUT = "2110"
    const val SGST_OUTPUT = "2120"
    const val IGST_OUTPUT = "2130"
    const val CESS_OUTPUT = "2140"
    const val EQUITY = "3000"
    const val SALES = "4000"
    const val SHIPPING_INCOME = "4010"
    const val SALES_RETURNS = "4100"
    const val COGS = "5000"
    const val PURCHASES = "5100"
    const val EXP_RENT = "5200"
    const val EXP_UTILITIES = "5210"
    const val EXP_SALARIES = "5220"
    const val EXP_TRAVEL = "5230"
    const val EXP_TRANSPORT = "5240"
    const val EXP_MISC = "5250"
    const val ROUNDING_AND_SHRINKAGE = "5260"
}
