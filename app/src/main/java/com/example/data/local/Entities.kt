package com.example.data.local

/**
 * Pure Kotlin domain models mapped directly to Supabase PostgreSQL tables.
 * Local Room/SQLite annotations and database persistence have been removed;
 * Supabase is the single authoritative source of truth.
 */
data class OrganizationEntity(
    val id: Long = 1L,
    val remoteId: String = "",
    val name: String,
    val ownerName: String = "",
    val tagline: String = "Your business. Your books. Your control.",
    val gstin: String = "",
    val pan: String = "",
    val isGstEnabled: Boolean = true,
    val stateCode: String = "29",
    val address: String = "",
    val phone: String = "",
    val email: String = "",
    val bankName: String = "",
    val bankAccountNo: String = "",
    val bankIfsc: String = "",
    val upiId: String = "",
    val currencyCode: String = "INR",
    val currencySymbol: String = "₹",
    val financialYearLabel: String = "2627",
    val invoiceTerms: String = "Thank you for your business. Subject to local jurisdiction.",
    val authorizedSignatory: String = "",
    val allowNegativeStock: Boolean = false,
    val autoRoundOff: Boolean = true,
    val indianNumberGrouping: Boolean = true,
    val themeMode: String = "SYSTEM",
    val createdAtMillis: Long = System.currentTimeMillis(),
)

data class AccountEntity(
    val code: String,
    val name: String,
    val type: String,
    val isSystem: Boolean = true,
    val openingBalancePaise: Long = 0L,
)

data class NumberSequenceEntity(
    val docType: String,
    val fyLabel: String,
    val prefix: String,
    val nextNumber: Int,
)

data class PartyEntity(
    val id: Long = 0L,
    val name: String,
    val role: String = "CUSTOMER",
    val phone: String = "",
    val email: String = "",
    val gstin: String = "",
    val stateCode: String = "29",
    val billingAddress: String = "",
    val shippingAddress: String = "",
    val paymentTermsDays: Int = 15,
    val creditLimitPaise: Long = 0L,
    val openingBalancePaise: Long = 0L,
    val tags: String = "",
    val notes: String = "",
    val isArchived: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
)

data class ProductEntity(
    val id: Long = 0L,
    val name: String,
    val description: String = "",
    val sku: String = "",
    val barcode: String = "",
    val hsnSac: String = "",
    val category: String = "General",
    val brand: String = "",
    val unit: String = "PCS",
    val purchasePricePaise: Long = 0L,
    val salesPricePaise: Long = 0L,
    val mrpPaise: Long = 0L,
    val taxRateBps: Int = 1800,
    val cessRateBps: Int = 0,
    val taxInclusive: Boolean = false,
    val isService: Boolean = false,
    val currentStockMilli: Long = 0L,
    val avgCostPaise: Long = 0L,
    val reorderThresholdMilli: Long = 5000L,
    val batchNumber: String = "",
    val expiryDateMillis: Long? = null,
    val isArchived: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
)

data class DocumentEntity(
    val id: Long = 0L,
    val docNumber: String,
    val docType: String,
    val status: String,
    val docDateMillis: Long,
    val dueDateMillis: Long? = null,
    val partyId: Long? = null,
    val partyName: String = "Walk-in Customer",
    val partyGstin: String = "",
    val partyStateCode: String = "",
    val taxTreatment: String = "INTRA_STATE",
    val sourceDocId: Long? = null,
    val idempotencyKey: String,
    val isPosSale: Boolean = false,
    val grossSubtotalPaise: Long = 0L,
    val itemDiscountPaise: Long = 0L,
    val docDiscountType: String = "FIXED",
    val docDiscountValue: Long = 0L,
    val docDiscountPaise: Long = 0L,
    val taxableTotalPaise: Long = 0L,
    val cgstTotalPaise: Long = 0L,
    val sgstTotalPaise: Long = 0L,
    val igstTotalPaise: Long = 0L,
    val cessTotalPaise: Long = 0L,
    val totalTaxPaise: Long = 0L,
    val shippingPaise: Long = 0L,
    val roundOffPaise: Long = 0L,
    val grandTotalPaise: Long = 0L,
    val paidAmountPaise: Long = 0L,
    val currencyCode: String = "INR",
    val notes: String = "",
    val terms: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
)

data class DocumentLineEntity(
    val id: Long = 0L,
    val documentId: Long,
    val productId: Long? = null,
    val description: String,
    val hsnSac: String = "",
    val unit: String = "PCS",
    val qtyMilli: Long,
    val unitPricePaise: Long,
    val unitCostSnapshotPaise: Long = 0L,
    val discountType: String = "PERCENT",
    val discountValue: Long = 0L,
    val taxRateBps: Int = 0,
    val cessRateBps: Int = 0,
    val taxInclusive: Boolean = false,
    val isService: Boolean = false,
    val grossAmountPaise: Long = 0L,
    val itemDiscountPaise: Long = 0L,
    val docDiscountSharePaise: Long = 0L,
    val taxablePaise: Long = 0L,
    val cgstPaise: Long = 0L,
    val sgstPaise: Long = 0L,
    val igstPaise: Long = 0L,
    val cessPaise: Long = 0L,
    val lineTotalPaise: Long = 0L,
)

data class PaymentEntity(
    val id: Long = 0L,
    val receiptNumber: String,
    val direction: String,
    val partyId: Long? = null,
    val partyName: String = "Walk-in Customer",
    val method: String = "CASH",
    val accountCode: String = "1000",
    val amountPaise: Long,
    val unallocatedPaise: Long = 0L,
    val reference: String = "",
    val dateMillis: Long,
    val notes: String = "",
    val idempotencyKey: String,
)

data class PaymentAllocationEntity(
    val id: Long = 0L,
    val paymentId: Long,
    val documentId: Long,
    val allocatedPaise: Long,
)

data class InventoryMovementEntity(
    val id: Long = 0L,
    val productId: Long,
    val productName: String,
    val movementType: String,
    val qtyDeltaMilli: Long,
    val unitCostPaise: Long,
    val referenceDocId: Long? = null,
    val referenceLabel: String = "",
    val notes: String = "",
    val dateMillis: Long,
    val idempotencyKey: String,
)

data class JournalEntryEntity(
    val id: Long = 0L,
    val entryNumber: String,
    val dateMillis: Long,
    val referenceType: String,
    val referenceId: Long? = null,
    val description: String,
    val idempotencyKey: String,
    val reversedByEntryId: Long? = null,
    val totalDebitPaise: Long,
    val totalCreditPaise: Long,
)

data class JournalLineEntity(
    val id: Long = 0L,
    val entryId: Long,
    val accountCode: String,
    val accountName: String,
    val debitPaise: Long = 0L,
    val creditPaise: Long = 0L,
    val partyId: Long? = null,
)

data class ExpenseEntity(
    val id: Long = 0L,
    val expenseNumber: String,
    val category: String,
    val expenseAccountCode: String,
    val description: String,
    val partyId: Long? = null,
    val partyName: String = "",
    val baseAmountPaise: Long,
    val taxPaise: Long = 0L,
    val totalAmountPaise: Long,
    val paymentMethod: String = "CASH",
    val paidAccountCode: String = "1000",
    val reference: String = "",
    val dateMillis: Long,
    val notes: String = "",
    val idempotencyKey: String,
)

data class CashDrawerSessionEntity(
    val id: Long = 0L,
    val cashierName: String = "Owner",
    val openedAtMillis: Long,
    val closedAtMillis: Long? = null,
    val openingCashPaise: Long,
    val closingCashPaise: Long? = null,
    val status: String = "OPEN",
    val notes: String = "",
)

data class AuditLogEntity(
    val id: Long = 0L,
    val action: String,
    val entityType: String,
    val entityId: Long? = null,
    val summary: String,
    val timestampMillis: Long = System.currentTimeMillis(),
)
