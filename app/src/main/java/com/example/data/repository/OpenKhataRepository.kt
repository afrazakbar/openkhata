package com.example.data.repository

import com.example.core.DiscountType
import com.example.core.GstCalculator
import com.example.core.LineCalculationInput
import com.example.core.Money
import com.example.core.TaxTreatment
import com.example.data.local.AccountEntity
import com.example.data.local.AuditLogEntity
import com.example.data.local.CashDrawerSessionEntity
import com.example.data.local.DocumentEntity
import com.example.data.local.DocumentLineEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.InventoryMovementEntity
import com.example.data.local.JournalEntryEntity
import com.example.data.local.JournalLineEntity
import com.example.data.local.OrganizationEntity
import com.example.data.local.PartyEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.ProductEntity
import com.example.data.supabase.AuthSessionManager
import com.example.data.supabase.SupabaseClient
import com.example.data.supabase.SupabaseException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.UUID

data class DraftLineItem(
    val productId: Long? = null,
    val description: String,
    val hsnSac: String = "",
    val unit: String = "PCS",
    val qtyMilli: Long = 1000L,
    val unitPricePaise: Long = 0L,
    val discountType: DiscountType = DiscountType.PERCENT,
    val discountValue: Long = 0L,
    val taxRateBps: Int = 1800,
    val cessRateBps: Int = 0,
    val taxInclusive: Boolean = false,
    val isService: Boolean = false,
)

/**
 * Cloud-only OpenKhata repository backed exclusively by Supabase PostgreSQL via PostgREST/RPC.
 * - Zero local database or offline queue.
 * - All reads and writes require live authentication and connectivity.
 * - All mutations commit to Supabase BEFORE updating in-memory UI state.
 * - Failed writes throw SupabaseException and never report false success.
 */
class OpenKhataRepository(
    private val client: SupabaseClient,
    private val auth: AuthSessionManager,
) {
    private val _organization = MutableStateFlow<OrganizationEntity?>(null)
    val organization: StateFlow<OrganizationEntity?> = _organization.asStateFlow()

    private val _accounts = MutableStateFlow<List<AccountEntity>>(emptyList())
    val accounts: StateFlow<List<AccountEntity>> = _accounts.asStateFlow()

    private val _parties = MutableStateFlow<List<PartyEntity>>(emptyList())
    val parties: StateFlow<List<PartyEntity>> = _parties.asStateFlow()

    private val _products = MutableStateFlow<List<ProductEntity>>(emptyList())
    val products: StateFlow<List<ProductEntity>> = _products.asStateFlow()

    private val _documents = MutableStateFlow<List<DocumentEntity>>(emptyList())
    val documents: StateFlow<List<DocumentEntity>> = _documents.asStateFlow()

    private val _documentLines = MutableStateFlow<List<DocumentLineEntity>>(emptyList())
    val documentLines: StateFlow<List<DocumentLineEntity>> = _documentLines.asStateFlow()

    private val _payments = MutableStateFlow<List<PaymentEntity>>(emptyList())
    val payments: StateFlow<List<PaymentEntity>> = _payments.asStateFlow()

    private val _inventoryMovements = MutableStateFlow<List<InventoryMovementEntity>>(emptyList())
    val inventoryMovements: StateFlow<List<InventoryMovementEntity>> = _inventoryMovements.asStateFlow()

    private val _journalEntries = MutableStateFlow<List<JournalEntryEntity>>(emptyList())
    val journalEntries: StateFlow<List<JournalEntryEntity>> = _journalEntries.asStateFlow()

    private val _journalLines = MutableStateFlow<List<JournalLineEntity>>(emptyList())
    val journalLines: StateFlow<List<JournalLineEntity>> = _journalLines.asStateFlow()

    private val _expenses = MutableStateFlow<List<ExpenseEntity>>(emptyList())
    val expenses: StateFlow<List<ExpenseEntity>> = _expenses.asStateFlow()

    private val _drawerSessions = MutableStateFlow<List<CashDrawerSessionEntity>>(emptyList())
    val drawerSessions: StateFlow<List<CashDrawerSessionEntity>> = _drawerSessions.asStateFlow()

    private val _auditLogs = MutableStateFlow<List<AuditLogEntity>>(emptyList())
    val auditLogs: StateFlow<List<AuditLogEntity>> = _auditLogs.asStateFlow()

    fun clearSessionData() {
        _organization.value = null
        _accounts.value = emptyList()
        _parties.value = emptyList()
        _products.value = emptyList()
        _documents.value = emptyList()
        _documentLines.value = emptyList()
        _payments.value = emptyList()
        _inventoryMovements.value = emptyList()
        _journalEntries.value = emptyList()
        _journalLines.value = emptyList()
        _expenses.value = emptyList()
        _drawerSessions.value = emptyList()
        _auditLogs.value = emptyList()
    }

    private fun requireBusinessId(): String =
        _organization.value?.remoteId?.takeIf { it.isNotBlank() }
            ?: throw SupabaseException("No active business profile found.")

    private suspend fun withTokenRetry(block: suspend (String) -> Unit) {
        val token = auth.requireAccessToken()
        try {
            block(token)
        } catch (e: SupabaseException) {
            if (e.isUnauthorized) {
                auth.signOutLocal()
            }
            throw e
        }
    }

    /**
     * Checks whether the signed-in user already belongs to a business in Supabase.
     * Returns the business if found, or null when onboarding is required.
     */
    suspend fun loadUserBusiness(): OrganizationEntity? {
        val token = auth.requireAccessToken()
        val uid = auth.currentSession?.userId
            ?: throw SupabaseException("Session missing user identity.", isUnauthorized = true)
        val memberships = client.restSelect(
            accessToken = token,
            table = "business_members",
            query = "select=business_id,role&user_id=eq.$uid&limit=1",
        )
        if (memberships.length() == 0) {
            clearSessionData()
            return null
        }
        val businessId = memberships.getJSONObject(0).getString("business_id")
        val businesses = client.restSelect(
            accessToken = token,
            table = "businesses",
            query = "select=*&id=eq.$businessId&limit=1",
        )
        if (businesses.length() == 0) {
            clearSessionData()
            return null
        }
        val org = parseBusiness(businesses.getJSONObject(0))
        _organization.value = org
        refreshAll(businessId)
        return org
    }

    /** Fetches all authoritative business records straight from Supabase PostgreSQL. */
    suspend fun refreshAll(businessIdOverride: String? = null) {
        val token = auth.requireAccessToken()
        val bid = businessIdOverride ?: requireBusinessId()
        val filter = "business_id=eq.$bid"

        val bArr = client.restSelect(token, "businesses", "select=*&id=eq.$bid&limit=1")
        if (bArr.length() > 0) _organization.value = parseBusiness(bArr.getJSONObject(0))

        _accounts.value = client.restSelect(token, "accounts", "$filter&order=code.asc").toList { parseAccount(it) }
        _parties.value = client.restSelect(token, "parties", "$filter&is_archived=eq.false&order=name.asc").toList { parseParty(it) }
        _products.value = client.restSelect(token, "products", "$filter&is_archived=eq.false&order=name.asc").toList { parseProduct(it) }
        _documents.value = client.restSelect(token, "documents", "$filter&order=doc_date_millis.desc,id.desc").toList { parseDocument(it) }
        _documentLines.value = client.restSelect(token, "document_lines", "$filter&order=id.asc").toList { parseDocumentLine(it) }
        _payments.value = client.restSelect(token, "payments", "$filter&order=date_millis.desc,id.desc").toList { parsePayment(it) }
        _inventoryMovements.value = client.restSelect(token, "inventory_movements", "$filter&order=date_millis.desc,id.desc").toList { parseMovement(it) }
        _journalEntries.value = client.restSelect(token, "journal_entries", "$filter&order=date_millis.desc,id.desc").toList { parseJournalEntry(it) }
        _journalLines.value = client.restSelect(token, "journal_lines", "$filter&order=id.asc").toList { parseJournalLine(it) }
        _expenses.value = client.restSelect(token, "expenses", "$filter&order=date_millis.desc,id.desc").toList { parseExpense(it) }
        _drawerSessions.value = client.restSelect(token, "cash_drawer_sessions", "$filter&order=opened_at_millis.desc").toList { parseDrawer(it) }
        _auditLogs.value = client.restSelect(token, "audit_logs", "$filter&order=timestamp_millis.desc&limit=200").toList { parseAudit(it) }
    }

    suspend fun getDocumentLines(docId: Long): List<DocumentLineEntity> {
        val token = auth.requireAccessToken()
        val bid = requireBusinessId()
        return client.restSelect(
            token, "document_lines", "business_id=eq.$bid&document_id=eq.$docId&order=id.asc",
        ).toList { parseDocumentLine(it) }
    }

    suspend fun getJournalLines(entryId: Long): List<JournalLineEntity> {
        val token = auth.requireAccessToken()
        val bid = requireBusinessId()
        return client.restSelect(
            token, "journal_lines", "business_id=eq.$bid&entry_id=eq.$entryId&order=id.asc",
        ).toList { parseJournalLine(it) }
    }

    suspend fun createBusinessWithOwner(org: OrganizationEntity): OrganizationEntity {
        val cleanGstin = org.gstin.trim().uppercase()
        if (cleanGstin.isNotEmpty()) {
            val check = GstCalculator.validateGstin(cleanGstin)
            require(check.isValid) { check.error ?: "Invalid GSTIN" }
        }
        val token = auth.requireAccessToken()
        val fy = org.financialYearLabel.ifBlank { Money.currentIndianFinancialYearLabel() }
        val args = JSONObject().apply {
            put("p_name", org.name.trim())
            put("p_owner_name", org.ownerName.trim())
            put("p_phone", org.phone.trim())
            put("p_email", org.email.trim())
            put("p_address", org.address.trim())
            put("p_state_code", org.stateCode.ifBlank { "29" })
            put("p_is_gst_enabled", org.isGstEnabled)
            put("p_gstin", cleanGstin)
            put("p_pan", if (cleanGstin.length == 15) cleanGstin.substring(2, 12) else org.pan.trim().uppercase())
            put("p_upi_id", org.upiId.trim())
            put("p_currency_code", org.currencyCode.ifBlank { "INR" })
            put("p_currency_symbol", org.currencySymbol.ifBlank { "₹" })
            put("p_fy_label", fy)
        }
        val raw = client.restRpcRaw(token, "create_business_with_owner", args)
        val obj = JSONObject(raw)
        val saved = parseBusiness(obj)
        _organization.value = saved
        refreshAll(saved.remoteId)
        return saved
    }

    suspend fun updateBusinessProfile(org: OrganizationEntity) {
        val cleanGstin = org.gstin.trim().uppercase()
        if (cleanGstin.isNotEmpty()) {
            val check = GstCalculator.validateGstin(cleanGstin)
            require(check.isValid) { check.error ?: "Invalid GSTIN" }
        }
        val token = auth.requireAccessToken()
        val bid = requireBusinessId()
        val body = JSONObject().apply {
            put("name", org.name.trim())
            put("owner_name", org.ownerName.trim())
            put("gstin", cleanGstin)
            put("pan", if (cleanGstin.length == 15) cleanGstin.substring(2, 12) else org.pan.trim().uppercase())
            put("is_gst_enabled", org.isGstEnabled)
            put("state_code", org.stateCode)
            put("address", org.address.trim())
            put("phone", org.phone.trim())
            put("email", org.email.trim())
            put("bank_name", org.bankName.trim())
            put("bank_account_no", org.bankAccountNo.trim())
            put("bank_ifsc", org.bankIfsc.trim())
            put("upi_id", org.upiId.trim())
            put("allow_negative_stock", org.allowNegativeStock)
            put("auto_round_off", org.autoRoundOff)
            put("indian_number_grouping", org.indianNumberGrouping)
        }
        val updated = client.restUpdate(token, "businesses", "id=eq.$bid", body)
        if (updated.length() > 0) _organization.value = parseBusiness(updated.getJSONObject(0))
        logAudit(token, bid, "ORG_UPDATED", "BUSINESS", null, "Updated profile for ${org.name}")
        refreshAll(bid)
    }

    private suspend fun nextNumber(token: String, bid: String, docType: String): String {
        val fy = _organization.value?.financialYearLabel?.ifBlank { null } ?: Money.currentIndianFinancialYearLabel()
        val prefix = when (docType) {
            "PAYMENT_IN" -> "RCPT"
            "PAYMENT_OUT" -> "PAY"
            "REFUND" -> "REF"
            "EXPENSE" -> "EXP"
            "JOURNAL" -> "JRN"
            else -> DocTypes.defaultPrefix(docType)
        }
        val raw = client.restRpcRaw(
            token,
            "next_document_number",
            JSONObject().apply {
                put("p_business_id", bid)
                put("p_doc_type", docType)
                put("p_fy_label", fy)
                put("p_default_prefix", prefix)
            },
        )
        return raw.trim().removeSurrounding("\"")
    }

    private suspend fun logAudit(token: String, bid: String, action: String, entityType: String, entityId: Long?, summary: String) {
        runCatching {
            client.restInsertReturning(
                token,
                "audit_logs",
                JSONObject().apply {
                    put("business_id", bid)
                    put("action", action)
                    put("entity_type", entityType)
                    if (entityId != null) put("entity_id", entityId)
                    put("summary", summary)
                    put("timestamp_millis", System.currentTimeMillis())
                },
            )
        }
    }

    private suspend fun postBalancedJournal(
        token: String,
        bid: String,
        dateMillis: Long,
        referenceType: String,
        referenceId: Long?,
        description: String,
        idempotencyKey: String,
        rawLines: List<Pair<String, Pair<Long, Long>>>,
    ): Long {
        val nonZero = rawLines.filter { it.second.first != 0L || it.second.second != 0L }
        if (nonZero.isEmpty()) return -1L
        val totalDr = nonZero.sumOf { it.second.first }
        val totalCr = nonZero.sumOf { it.second.second }
        check(totalDr == totalCr && totalDr > 0L) {
            "Unbalanced journal rejected ($description): Dr=$totalDr, Cr=$totalCr"
        }

        // Idempotency check
        val existing = client.restSelect(
            token, "journal_entries", "business_id=eq.$bid&idempotency_key=eq.$idempotencyKey&select=id&limit=1",
        )
        if (existing.length() > 0) return existing.getJSONObject(0).getLong("id")

        val entryNo = nextNumber(token, bid, "JOURNAL")
        val entryObj = client.restInsertReturning(
            token,
            "journal_entries",
            JSONObject().apply {
                put("business_id", bid)
                put("entry_number", entryNo)
                put("date_millis", dateMillis)
                put("reference_type", referenceType)
                if (referenceId != null) put("reference_id", referenceId)
                put("description", description)
                put("idempotency_key", idempotencyKey)
                put("total_debit_paise", totalDr)
                put("total_credit_paise", totalCr)
            },
        )
        val entryId = entryObj.getLong("id")
        val accMap = _accounts.value.associateBy { it.code }
        val linesArr = JSONArray().apply {
            nonZero.forEach { (code, drCr) ->
                put(JSONObject().apply {
                    put("business_id", bid)
                    put("entry_id", entryId)
                    put("account_code", code)
                    put("account_name", accMap[code]?.name ?: code)
                    put("debit_paise", drCr.first)
                    put("credit_paise", drCr.second)
                })
            }
        }
        client.restInsertBatch(token, "journal_lines", linesArr)
        return entryId
    }

    suspend fun saveParty(party: PartyEntity): Long {
        require(party.name.isNotBlank()) { "Party name is required" }
        val cleanGstin = party.gstin.trim().uppercase()
        val finalState = if (cleanGstin.isNotEmpty()) {
            val check = GstCalculator.validateGstin(cleanGstin)
            require(check.isValid) { check.error ?: "Invalid GSTIN" }
            check.stateCode ?: party.stateCode
        } else party.stateCode

        val token = auth.requireAccessToken()
        val bid = requireBusinessId()
        val body = JSONObject().apply {
            put("business_id", bid)
            put("name", party.name.trim())
            put("role", party.role)
            put("phone", party.phone.trim())
            put("email", party.email.trim())
            put("gstin", cleanGstin)
            put("state_code", finalState)
            put("billing_address", party.billingAddress.trim())
            put("shipping_address", party.shippingAddress.trim())
            put("payment_terms_days", party.paymentTermsDays)
            put("credit_limit_paise", party.creditLimitPaise)
            put("opening_balance_paise", party.openingBalancePaise)
            put("tags", party.tags)
            put("notes", party.notes)
        }
        val id = if (party.id == 0L) {
            client.restInsertReturning(token, "parties", body).getLong("id")
        } else {
            client.restUpdate(token, "parties", "id=eq.${party.id}&business_id=eq.$bid", body)
            party.id
        }
        logAudit(token, bid, if (party.id == 0L) "PARTY_CREATED" else "PARTY_UPDATED", "PARTY", id, "${party.role}: ${party.name.trim()}")
        refreshAll(bid)
        return id
    }

    suspend fun saveProduct(product: ProductEntity, openingStockMilli: Long = 0L): Long {
        require(product.name.isNotBlank()) { "Product name is required" }
        val token = auth.requireAccessToken()
        val bid = requireBusinessId()
        val isNew = product.id == 0L
        val avgCost = if (isNew) product.purchasePricePaise else product.avgCostPaise.takeIf { it > 0L } ?: product.purchasePricePaise
        val body = JSONObject().apply {
            put("business_id", bid)
            put("name", product.name.trim())
            put("description", product.description.trim())
            put("sku", product.sku.trim().uppercase())
            put("barcode", product.barcode.trim())
            put("hsn_sac", product.hsnSac.trim())
            put("category", product.category.ifBlank { "General" })
            put("brand", product.brand.trim())
            put("unit", product.unit.ifBlank { "PCS" }.uppercase())
            put("purchase_price_paise", product.purchasePricePaise)
            put("sales_price_paise", product.salesPricePaise)
            put("mrp_paise", product.mrpPaise)
            put("tax_rate_bps", product.taxRateBps)
            put("cess_rate_bps", product.cessRateBps)
            put("tax_inclusive", product.taxInclusive)
            put("is_service", product.isService)
            put("avg_cost_paise", avgCost)
            put("reorder_threshold_milli", product.reorderThresholdMilli)
            if (isNew) put("current_stock_milli", 0L)
        }
        val id = if (isNew) {
            client.restInsertReturning(token, "products", body).getLong("id")
        } else {
            client.restUpdate(token, "products", "id=eq.${product.id}&business_id=eq.$bid", body)
            product.id
        }
        if (isNew && !product.isService && openingStockMilli > 0L) {
            applyStockMovement(
                token = token, bid = bid,
                productId = id, productName = product.name.trim(),
                movementType = "OPENING", qtyDeltaMilli = openingStockMilli,
                unitCostPaise = product.purchasePricePaise,
                referenceDocId = null, referenceLabel = "Opening Stock",
                notes = "Initial stock balance", dateMillis = System.currentTimeMillis(),
                idempotencyKey = "opening-stock-$id", postJournal = true,
            )
        }
        logAudit(token, bid, if (isNew) "PRODUCT_CREATED" else "PRODUCT_UPDATED", "PRODUCT", id, product.name.trim())
        refreshAll(bid)
        return id
    }

    suspend fun adjustStock(productId: Long, qtyDeltaMilli: Long, reason: String, isDamage: Boolean) {
        val token = auth.requireAccessToken()
        val bid = requireBusinessId()
        val product = _products.value.firstOrNull { it.id == productId }
            ?: throw SupabaseException("Product not found")
        require(!product.isService) { "Cannot adjust stock for a service" }
        require(qtyDeltaMilli != 0L) { "Adjustment quantity cannot be zero" }
        val allowNeg = _organization.value?.allowNegativeStock == true
        if (!allowNeg && product.currentStockMilli + qtyDeltaMilli < 0L) {
            throw SupabaseException("Insufficient stock for ${product.name}.")
        }
        val unitCost = product.avgCostPaise.takeIf { it > 0L } ?: product.purchasePricePaise
        applyStockMovement(
            token = token, bid = bid,
            productId = product.id, productName = product.name,
            movementType = if (isDamage) "DAMAGE" else "ADJUSTMENT",
            qtyDeltaMilli = qtyDeltaMilli, unitCostPaise = unitCost,
            referenceDocId = null, referenceLabel = reason.ifBlank { "Manual Adjustment" },
            notes = reason, dateMillis = System.currentTimeMillis(),
            idempotencyKey = "adj-$productId-${UUID.randomUUID()}", postJournal = true,
        )
        refreshAll(bid)
    }

    private suspend fun applyStockMovement(
        token: String,
        bid: String,
        productId: Long,
        productName: String,
        movementType: String,
        qtyDeltaMilli: Long,
        unitCostPaise: Long,
        referenceDocId: Long?,
        referenceLabel: String,
        notes: String,
        dateMillis: Long,
        idempotencyKey: String,
        postJournal: Boolean,
    ) {
        val existing = client.restSelect(
            token, "inventory_movements", "business_id=eq.$bid&idempotency_key=eq.$idempotencyKey&select=id&limit=1",
        )
        if (existing.length() > 0) return

        val prodArr = client.restSelect(token, "products", "business_id=eq.$bid&id=eq.$productId&limit=1")
        if (prodArr.length() == 0) return
        val prod = parseProduct(prodArr.getJSONObject(0))
        val newStock = prod.currentStockMilli + qtyDeltaMilli
        val prevAvg = prod.avgCostPaise.takeIf { it > 0L } ?: prod.purchasePricePaise
        val newAvg = if (qtyDeltaMilli > 0L && (movementType == "PURCHASE" || movementType == "OPENING")) {
            val prevVal = BigDecimal.valueOf(prod.currentStockMilli.coerceAtLeast(0L)).multiply(BigDecimal.valueOf(prevAvg))
            val addVal = BigDecimal.valueOf(qtyDeltaMilli).multiply(BigDecimal.valueOf(unitCostPaise))
            val totalQty = prod.currentStockMilli.coerceAtLeast(0L) + qtyDeltaMilli
            if (totalQty > 0L) prevVal.add(addVal).divide(BigDecimal.valueOf(totalQty), 0, RoundingMode.HALF_UP).longValueExact()
            else unitCostPaise
        } else prevAvg

        client.restInsertReturning(
            token,
            "inventory_movements",
            JSONObject().apply {
                put("business_id", bid)
                put("product_id", productId)
                put("product_name", productName)
                put("movement_type", movementType)
                put("qty_delta_milli", qtyDeltaMilli)
                put("unit_cost_paise", unitCostPaise)
                if (referenceDocId != null) put("reference_doc_id", referenceDocId)
                put("reference_label", referenceLabel)
                put("notes", notes)
                put("date_millis", dateMillis)
                put("idempotency_key", idempotencyKey)
            },
        )
        client.restUpdate(
            token,
            "products",
            "id=eq.$productId&business_id=eq.$bid",
            JSONObject().apply {
                put("current_stock_milli", newStock)
                put("avg_cost_paise", newAvg)
            },
        )
        if (postJournal) {
            val valuePaise = BigDecimal.valueOf(kotlin.math.abs(qtyDeltaMilli))
                .multiply(BigDecimal.valueOf(unitCostPaise))
                .divide(BigDecimal.valueOf(1000L), 0, RoundingMode.HALF_UP)
                .longValueExact()
            if (valuePaise > 0L) {
                val lines = when {
                    movementType == "OPENING" -> listOf(
                        AccountCodes.INVENTORY to (valuePaise to 0L),
                        AccountCodes.EQUITY to (0L to valuePaise),
                    )
                    qtyDeltaMilli > 0L -> listOf(
                        AccountCodes.INVENTORY to (valuePaise to 0L),
                        AccountCodes.ROUNDING_AND_SHRINKAGE to (0L to valuePaise),
                    )
                    else -> listOf(
                        AccountCodes.ROUNDING_AND_SHRINKAGE to (valuePaise to 0L),
                        AccountCodes.INVENTORY to (0L to valuePaise),
                    )
                }
                postBalancedJournal(token, bid, dateMillis, "INVENTORY_$movementType", productId, "$movementType: $productName", "jrn-$idempotencyKey", lines)
            }
        }
    }

    suspend fun createDocument(
        docType: String,
        partyId: Long?,
        partyNameFallback: String = "Walk-in Customer",
        taxTreatment: TaxTreatment,
        lineInputs: List<DraftLineItem>,
        docDiscountType: DiscountType = DiscountType.FIXED,
        docDiscountValue: Long = 0L,
        shippingPaise: Long = 0L,
        docDateMillis: Long = System.currentTimeMillis(),
        dueDateMillis: Long? = null,
        notes: String = "",
        terms: String = "",
        finalizeImmediately: Boolean = true,
        isPosSale: Boolean = false,
        sourceDocId: Long? = null,
        idempotencyKey: String = UUID.randomUUID().toString(),
    ): Long {
        require(lineInputs.isNotEmpty()) { "Add at least one item line" }
        val token = auth.requireAccessToken()
        val bid = requireBusinessId()
        val org = _organization.value ?: throw SupabaseException("Business profile not loaded")

        val dup = client.restSelect(token, "documents", "business_id=eq.$bid&idempotency_key=eq.$idempotencyKey&select=id&limit=1")
        if (dup.length() > 0) return dup.getJSONObject(0).getLong("id")

        val party = partyId?.let { id -> _parties.value.firstOrNull { it.id == id } }
        val resolvedPartyName = party?.name ?: partyNameFallback.ifBlank { "Walk-in Customer" }

        val calc = GstCalculator.calculateDocument(
            items = lineInputs.map {
                LineCalculationInput(
                    it.description, it.hsnSac, it.qtyMilli, it.unitPricePaise,
                    it.discountType, it.discountValue, it.taxRateBps, it.cessRateBps, it.taxInclusive,
                )
            },
            taxTreatment = taxTreatment,
            docDiscountType = docDiscountType,
            docDiscountValue = docDiscountValue,
            shippingPaise = shippingPaise,
            autoRoundOff = org.autoRoundOff,
        )

        if (finalizeImmediately && docType in DocTypes.SALES_INVOICES && !org.allowNegativeStock) {
            lineInputs.forEach { item ->
                if (!item.isService && item.productId != null) {
                    val p = _products.value.firstOrNull { it.id == item.productId }
                    if (p != null && !p.isService && p.currentStockMilli < item.qtyMilli) {
                        throw SupabaseException("Insufficient stock for ${p.name}.")
                    }
                }
            }
        }

        val docNumber = nextNumber(token, bid, docType)
        val status = if (finalizeImmediately) "FINALIZED" else "DRAFT"
        val docObj = client.restInsertReturning(
            token,
            "documents",
            JSONObject().apply {
                put("business_id", bid)
                put("doc_number", docNumber)
                put("doc_type", docType)
                put("status", status)
                put("doc_date_millis", docDateMillis)
                put("due_date_millis", dueDateMillis ?: (docDateMillis + ((party?.paymentTermsDays ?: 15) * 86_400_000L)))
                if (party != null) put("party_id", party.id)
                put("party_name", resolvedPartyName)
                put("party_gstin", party?.gstin.orEmpty())
                put("party_state_code", party?.stateCode.orEmpty().ifBlank { org.stateCode })
                put("tax_treatment", taxTreatment.name)
                if (sourceDocId != null) put("source_doc_id", sourceDocId)
                put("idempotency_key", idempotencyKey)
                put("is_pos_sale", isPosSale)
                put("gross_subtotal_paise", calc.grossSubtotalPaise)
                put("item_discount_paise", calc.totalItemDiscountPaise)
                put("doc_discount_type", docDiscountType.name)
                put("doc_discount_value", docDiscountValue)
                put("doc_discount_paise", calc.docDiscountPaise)
                put("taxable_total_paise", calc.taxableTotalPaise)
                put("cgst_total_paise", calc.cgstTotalPaise)
                put("sgst_total_paise", calc.sgstTotalPaise)
                put("igst_total_paise", calc.igstTotalPaise)
                put("cess_total_paise", calc.cessTotalPaise)
                put("total_tax_paise", calc.totalTaxPaise)
                put("shipping_paise", calc.shippingPaise)
                put("round_off_paise", calc.roundOffPaise)
                put("grand_total_paise", calc.grandTotalPaise)
                put("paid_amount_paise", 0L)
                put("currency_code", org.currencyCode)
                put("notes", notes)
                put("terms", terms.ifBlank { org.invoiceTerms })
            },
        )
        val docId = docObj.getLong("id")

        var totalCogs = 0L
        var stockPurchaseTaxable = 0L
        var servicePurchaseTaxable = 0L
        val linesArr = JSONArray()
        val lineEntities = lineInputs.mapIndexed { idx, input ->
            val r = calc.lines[idx]
            val p = input.productId?.let { id -> _products.value.firstOrNull { it.id == id } }
            val unitCost = p?.avgCostPaise?.takeIf { it > 0L } ?: p?.purchasePricePaise ?: 0L
            val isStock = !input.isService && p != null && !p.isService
            if (isStock) {
                val effCost = if (docType == DocTypes.PURCHASE_INVOICE && input.qtyMilli > 0L) {
                    BigDecimal.valueOf(r.taxablePaise).multiply(BigDecimal.valueOf(1000L))
                        .divide(BigDecimal.valueOf(input.qtyMilli), 0, RoundingMode.HALF_UP).longValueExact()
                } else unitCost
                val lineCost = BigDecimal.valueOf(effCost).multiply(BigDecimal.valueOf(input.qtyMilli))
                    .divide(BigDecimal.valueOf(1000L), 0, RoundingMode.HALF_UP).longValueExact()
                if (docType in DocTypes.SALES_INVOICES || docType == DocTypes.CREDIT_NOTE || docType == DocTypes.SALES_RETURN) totalCogs += lineCost
                if (docType == DocTypes.PURCHASE_INVOICE || docType == DocTypes.PURCHASE_RETURN || docType == DocTypes.DEBIT_NOTE) stockPurchaseTaxable += r.taxablePaise
            } else if (docType == DocTypes.PURCHASE_INVOICE || docType == DocTypes.PURCHASE_RETURN || docType == DocTypes.DEBIT_NOTE) {
                servicePurchaseTaxable += r.taxablePaise
            }

            linesArr.put(JSONObject().apply {
                put("business_id", bid)
                put("document_id", docId)
                if (input.productId != null) put("product_id", input.productId)
                put("description", input.description)
                put("hsn_sac", input.hsnSac)
                put("unit", input.unit)
                put("qty_milli", input.qtyMilli)
                put("unit_price_paise", input.unitPricePaise)
                put("unit_cost_snapshot_paise", unitCost)
                put("discount_type", input.discountType.name)
                put("discount_value", input.discountValue)
                put("tax_rate_bps", input.taxRateBps)
                put("cess_rate_bps", input.cessRateBps)
                put("tax_inclusive", input.taxInclusive)
                put("is_service", input.isService || p?.isService == true)
                put("gross_amount_paise", r.grossAmountPaise)
                put("item_discount_paise", r.itemDiscountPaise)
                put("doc_discount_share_paise", r.docDiscountSharePaise)
                put("taxable_paise", r.taxablePaise)
                put("cgst_paise", r.cgstPaise)
                put("sgst_paise", r.sgstPaise)
                put("igst_paise", r.igstPaise)
                put("cess_paise", r.cessPaise)
                put("line_total_paise", r.lineTotalPaise)
            })
            DocumentLineEntity(
                documentId = docId, productId = input.productId, description = input.description,
                hsnSac = input.hsnSac, unit = input.unit, qtyMilli = input.qtyMilli,
                unitPricePaise = input.unitPricePaise, unitCostSnapshotPaise = unitCost,
                isService = input.isService || p?.isService == true,
                taxablePaise = r.taxablePaise, cgstPaise = r.cgstPaise, sgstPaise = r.sgstPaise,
                igstPaise = r.igstPaise, cessPaise = r.cessPaise, lineTotalPaise = r.lineTotalPaise,
            )
        }
        client.restInsertBatch(token, "document_lines", linesArr)

        if (finalizeImmediately && DocTypes.postsToLedger(docType)) {
            postInventoryAndJournal(
                token, bid, docId, docNumber, docType, resolvedPartyName, docDateMillis,
                calc.taxableTotalPaise, calc.cgstTotalPaise, calc.sgstTotalPaise, calc.igstTotalPaise,
                calc.cessTotalPaise, calc.shippingPaise, calc.roundOffPaise, calc.grandTotalPaise,
                totalCogs, stockPurchaseTaxable, servicePurchaseTaxable, lineEntities,
            )
        }
        if (sourceDocId != null) {
            client.restUpdate(token, "documents", "id=eq.$sourceDocId&business_id=eq.$bid", JSONObject().apply { put("status", "CONVERTED") })
        }
        logAudit(token, bid, if (finalizeImmediately) "DOC_FINALIZED" else "DOC_DRAFT", "DOCUMENT", docId, "${DocTypes.displayName(docType)} $docNumber")
        refreshAll(bid)
        return docId
    }

    private suspend fun postInventoryAndJournal(
        token: String,
        bid: String,
        docId: Long,
        docNumber: String,
        docType: String,
        partyName: String,
        docDateMillis: Long,
        taxableTotal: Long,
        cgst: Long,
        sgst: Long,
        igst: Long,
        cess: Long,
        shipping: Long,
        roundOff: Long,
        grandTotal: Long,
        totalCogs: Long,
        stockPurchaseTaxable: Long,
        servicePurchaseTaxable: Long,
        lines: List<DocumentLineEntity>,
    ) {
        lines.forEachIndexed { idx, line ->
            val pid = line.productId ?: return@forEachIndexed
            if (line.isService) return@forEachIndexed
            val delta = when (docType) {
                in DocTypes.SALES_INVOICES -> -line.qtyMilli
                DocTypes.PURCHASE_INVOICE -> line.qtyMilli
                DocTypes.SALES_RETURN, DocTypes.CREDIT_NOTE -> line.qtyMilli
                DocTypes.PURCHASE_RETURN, DocTypes.DEBIT_NOTE -> -line.qtyMilli
                else -> 0L
            }
            if (delta != 0L) {
                val moveType = when (docType) {
                    in DocTypes.SALES_INVOICES -> "SALE"
                    DocTypes.PURCHASE_INVOICE -> "PURCHASE"
                    DocTypes.SALES_RETURN, DocTypes.CREDIT_NOTE -> "SALES_RETURN"
                    else -> "PURCHASE_RETURN"
                }
                val unitCost = if (docType == DocTypes.PURCHASE_INVOICE && line.qtyMilli > 0L) {
                    BigDecimal.valueOf(line.taxablePaise).multiply(BigDecimal.valueOf(1000L))
                        .divide(BigDecimal.valueOf(line.qtyMilli), 0, RoundingMode.HALF_UP).longValueExact()
                } else line.unitCostSnapshotPaise
                applyStockMovement(
                    token, bid, pid, line.description, moveType, delta, unitCost,
                    docId, docNumber, "$moveType via $docNumber", docDateMillis, "mov-$docId-$idx", false,
                )
            }
        }

        val jLines = mutableListOf<Pair<String, Pair<Long, Long>>>()
        when (docType) {
            in DocTypes.SALES_INVOICES -> {
                jLines += AccountCodes.AR to (grandTotal to 0L)
                jLines += AccountCodes.SALES to (0L to taxableTotal)
                if (cgst > 0L) jLines += AccountCodes.CGST_OUTPUT to (0L to cgst)
                if (sgst > 0L) jLines += AccountCodes.SGST_OUTPUT to (0L to sgst)
                if (igst > 0L) jLines += AccountCodes.IGST_OUTPUT to (0L to igst)
                if (cess > 0L) jLines += AccountCodes.CESS_OUTPUT to (0L to cess)
                if (shipping > 0L) jLines += AccountCodes.SHIPPING_INCOME to (0L to shipping)
                if (roundOff > 0L) jLines += AccountCodes.ROUNDING_AND_SHRINKAGE to (0L to roundOff)
                if (roundOff < 0L) jLines += AccountCodes.ROUNDING_AND_SHRINKAGE to (-roundOff to 0L)
                if (totalCogs > 0L) {
                    jLines += AccountCodes.COGS to (totalCogs to 0L)
                    jLines += AccountCodes.INVENTORY to (0L to totalCogs)
                }
            }
            DocTypes.PURCHASE_INVOICE -> {
                if (stockPurchaseTaxable > 0L) jLines += AccountCodes.INVENTORY to (stockPurchaseTaxable to 0L)
                if (servicePurchaseTaxable > 0L) jLines += AccountCodes.PURCHASES to (servicePurchaseTaxable to 0L)
                val tax = cgst + sgst + igst + cess
                if (tax > 0L) jLines += AccountCodes.GST_INPUT to (tax to 0L)
                if (shipping > 0L) jLines += AccountCodes.EXP_TRANSPORT to (shipping to 0L)
                if (roundOff > 0L) jLines += AccountCodes.ROUNDING_AND_SHRINKAGE to (roundOff to 0L)
                if (roundOff < 0L) jLines += AccountCodes.ROUNDING_AND_SHRINKAGE to (0L to -roundOff)
                jLines += AccountCodes.AP to (0L to grandTotal)
            }
            DocTypes.SALES_RETURN, DocTypes.CREDIT_NOTE -> {
                jLines += AccountCodes.SALES_RETURNS to (taxableTotal to 0L)
                if (cgst > 0L) jLines += AccountCodes.CGST_OUTPUT to (cgst to 0L)
                if (sgst > 0L) jLines += AccountCodes.SGST_OUTPUT to (sgst to 0L)
                if (igst > 0L) jLines += AccountCodes.IGST_OUTPUT to (igst to 0L)
                if (cess > 0L) jLines += AccountCodes.CESS_OUTPUT to (cess to 0L)
                jLines += AccountCodes.AR to (0L to grandTotal)
            }
            DocTypes.PURCHASE_RETURN, DocTypes.DEBIT_NOTE -> {
                jLines += AccountCodes.AP to (grandTotal to 0L)
                if (stockPurchaseTaxable > 0L) jLines += AccountCodes.INVENTORY to (0L to stockPurchaseTaxable)
                if (servicePurchaseTaxable > 0L) jLines += AccountCodes.PURCHASES to (0L to servicePurchaseTaxable)
                val tax = cgst + sgst + igst + cess
                if (tax > 0L) jLines += AccountCodes.GST_INPUT to (0L to tax)
            }
        }
        postBalancedJournal(token, bid, docDateMillis, docType, docId, "${DocTypes.displayName(docType)} $docNumber — $partyName", "jrn-doc-$docId", jLines)
    }

    suspend fun finalizeDraft(docId: Long) {
        val token = auth.requireAccessToken()
        val bid = requireBusinessId()
        val doc = _documents.value.firstOrNull { it.id == docId } ?: throw SupabaseException("Document not found")
        if (doc.status != "DRAFT") return
        val lines = getDocumentLines(docId)
        client.restUpdate(token, "documents", "id=eq.$docId&business_id=eq.$bid", JSONObject().apply { put("status", "FINALIZED") })
        if (DocTypes.postsToLedger(doc.docType)) {
            var totalCogs = 0L; var stockPur = 0L; var srvPur = 0L
            for (l in lines) {
                if (!l.isService && l.productId != null) {
                    val cost = BigDecimal.valueOf(l.unitCostSnapshotPaise).multiply(BigDecimal.valueOf(l.qtyMilli))
                        .divide(BigDecimal.valueOf(1000L), 0, RoundingMode.HALF_UP).longValueExact()
                    if (doc.docType in DocTypes.SALES_INVOICES || doc.docType == DocTypes.CREDIT_NOTE || doc.docType == DocTypes.SALES_RETURN) totalCogs += cost
                    else stockPur += l.taxablePaise
                } else srvPur += l.taxablePaise
            }
            postInventoryAndJournal(
                token, bid, doc.id, doc.docNumber, doc.docType, doc.partyName, doc.docDateMillis,
                doc.taxableTotalPaise, doc.cgstTotalPaise, doc.sgstTotalPaise, doc.igstTotalPaise,
                doc.cessTotalPaise, doc.shippingPaise, doc.roundOffPaise, doc.grandTotalPaise,
                totalCogs, stockPur, srvPur, lines,
            )
        }
        refreshAll(bid)
    }

    suspend fun deleteDraft(docId: Long) {
        val token = auth.requireAccessToken()
        val bid = requireBusinessId()
        client.restDelete(token, "documents", "id=eq.$docId&business_id=eq.$bid&status=eq.DRAFT")
        refreshAll(bid)
    }

    suspend fun convertDocument(sourceDocId: Long, targetDocType: String): Long {
        val src = _documents.value.firstOrNull { it.id == sourceDocId } ?: throw SupabaseException("Source document not found")
        val srcLines = getDocumentLines(sourceDocId)
        return createDocument(
            docType = targetDocType,
            partyId = src.partyId,
            partyNameFallback = src.partyName,
            taxTreatment = TaxTreatment.fromKey(src.taxTreatment),
            lineInputs = srcLines.map {
                DraftLineItem(
                    productId = it.productId, description = it.description, hsnSac = it.hsnSac,
                    unit = it.unit, qtyMilli = it.qtyMilli, unitPricePaise = it.unitPricePaise,
                    discountType = DiscountType.fromKey(it.discountType), discountValue = it.discountValue,
                    taxRateBps = it.taxRateBps, cessRateBps = it.cessRateBps,
                    taxInclusive = it.taxInclusive, isService = it.isService,
                )
            },
            docDiscountType = DiscountType.fromKey(src.docDiscountType),
            docDiscountValue = src.docDiscountValue,
            shippingPaise = src.shippingPaise,
            notes = "Converted from ${src.docNumber}. ${src.notes}".trim(),
            terms = src.terms,
            finalizeImmediately = true,
            sourceDocId = src.id,
            idempotencyKey = "convert-$sourceDocId-$targetDocType",
        )
    }

    suspend fun recordPayment(
        direction: String,
        partyId: Long?,
        partyNameFallback: String = "Walk-in Customer",
        method: String,
        amountPaise: Long,
        targetDocumentId: Long? = null,
        reference: String = "",
        dateMillis: Long = System.currentTimeMillis(),
        notes: String = "",
        idempotencyKey: String = UUID.randomUUID().toString(),
    ): Long {
        require(amountPaise > 0L) { "Payment amount must be greater than zero" }
        val token = auth.requireAccessToken()
        val bid = requireBusinessId()

        val dup = client.restSelect(token, "payments", "business_id=eq.$bid&idempotency_key=eq.$idempotencyKey&select=id&limit=1")
        if (dup.length() > 0) return dup.getJSONObject(0).getLong("id")

        val cashOrBank = if (method == "CASH") AccountCodes.CASH else AccountCodes.BANK
        val doc = targetDocumentId?.let { id -> _documents.value.firstOrNull { it.id == id } }
        val party = partyId?.let { id -> _parties.value.firstOrNull { it.id == id } }
        val resolvedName = doc?.partyName ?: party?.name ?: partyNameFallback.ifBlank { "Walk-in Customer" }
        val allocated = if (doc != null) amountPaise.coerceAtMost((doc.grandTotalPaise - doc.paidAmountPaise).coerceAtLeast(0L)) else 0L
        val seqKey = when (direction) { "MADE" -> "PAYMENT_OUT"; "REFUND" -> "REFUND"; else -> "PAYMENT_IN" }
        val receiptNo = nextNumber(token, bid, seqKey)

        val payObj = client.restInsertReturning(
            token,
            "payments",
            JSONObject().apply {
                put("business_id", bid)
                put("receipt_number", receiptNo)
                put("direction", direction)
                if (party?.id ?: doc?.partyId != null) put("party_id", party?.id ?: doc?.partyId)
                put("party_name", resolvedName)
                put("method", method)
                put("account_code", cashOrBank)
                put("amount_paise", amountPaise)
                put("unallocated_paise", (amountPaise - allocated).coerceAtLeast(0L))
                put("reference", reference.trim())
                put("date_millis", dateMillis)
                put("notes", notes.trim())
                put("idempotency_key", idempotencyKey)
            },
        )
        val payId = payObj.getLong("id")
        if (doc != null && allocated > 0L) {
            client.restInsertReturning(
                token,
                "payment_allocations",
                JSONObject().apply {
                    put("business_id", bid)
                    put("payment_id", payId)
                    put("document_id", doc.id)
                    put("allocated_paise", allocated)
                },
            )
            val newPaid = doc.paidAmountPaise + allocated
            val newStatus = if (newPaid >= doc.grandTotalPaise) "PAID" else "PARTIAL"
            client.restUpdate(
                token, "documents", "id=eq.${doc.id}&business_id=eq.$bid",
                JSONObject().apply { put("paid_amount_paise", newPaid); put("status", newStatus) },
            )
        }
        val jLines = when (direction) {
            "RECEIVED" -> listOf(cashOrBank to (amountPaise to 0L), AccountCodes.AR to (0L to amountPaise))
            "MADE" -> listOf(AccountCodes.AP to (amountPaise to 0L), cashOrBank to (0L to amountPaise))
            else -> listOf(AccountCodes.AR to (amountPaise to 0L), cashOrBank to (0L to amountPaise))
        }
        postBalancedJournal(token, bid, dateMillis, "PAYMENT_$direction", payId, "$receiptNo ($method) — $resolvedName", "jrn-pay-$payId", jLines)
        logAudit(token, bid, "PAYMENT_$direction", "PAYMENT", payId, "$receiptNo ${Money.formatInr(amountPaise)} via $method")
        refreshAll(bid)
        return payId
    }

    suspend fun recordExpense(
        category: String,
        description: String,
        baseAmountPaise: Long,
        taxPaise: Long = 0L,
        paymentMethod: String = "CASH",
        partyId: Long? = null,
        reference: String = "",
        dateMillis: Long = System.currentTimeMillis(),
        notes: String = "",
        idempotencyKey: String = UUID.randomUUID().toString(),
    ): Long {
        require(baseAmountPaise > 0L) { "Expense amount must be greater than zero" }
        val token = auth.requireAccessToken()
        val bid = requireBusinessId()
        val expCode = when (category) {
            "Rent" -> AccountCodes.EXP_RENT; "Utilities" -> AccountCodes.EXP_UTILITIES
            "Salaries" -> AccountCodes.EXP_SALARIES; "Travel" -> AccountCodes.EXP_TRAVEL
            "Transport" -> AccountCodes.EXP_TRANSPORT; else -> AccountCodes.EXP_MISC
        }
        val paidCode = if (paymentMethod == "CASH") AccountCodes.CASH else AccountCodes.BANK
        val total = baseAmountPaise + taxPaise.coerceAtLeast(0L)
        val expNo = nextNumber(token, bid, "EXPENSE")

        val obj = client.restInsertReturning(
            token,
            "expenses",
            JSONObject().apply {
                put("business_id", bid)
                put("expense_number", expNo)
                put("category", category)
                put("expense_account_code", expCode)
                put("description", description.trim())
                if (partyId != null) put("party_id", partyId)
                put("base_amount_paise", baseAmountPaise)
                put("tax_paise", taxPaise.coerceAtLeast(0L))
                put("total_amount_paise", total)
                put("payment_method", paymentMethod)
                put("paid_account_code", paidCode)
                put("reference", reference.trim())
                put("date_millis", dateMillis)
                put("notes", notes.trim())
                put("idempotency_key", idempotencyKey)
            },
        )
        val id = obj.getLong("id")
        val jLines = mutableListOf(expCode to (baseAmountPaise to 0L))
        if (taxPaise > 0L) jLines += AccountCodes.GST_INPUT to (taxPaise to 0L)
        jLines += paidCode to (0L to total)
        postBalancedJournal(token, bid, dateMillis, "EXPENSE", id, "$expNo [$category] $description", "jrn-exp-$id", jLines)
        refreshAll(bid)
        return id
    }

    suspend fun reverseJournalEntry(entryId: Long) {
        val token = auth.requireAccessToken()
        val bid = requireBusinessId()
        val original = _journalEntries.value.firstOrNull { it.id == entryId } ?: throw SupabaseException("Journal entry not found")
        require(original.reversedByEntryId == null) { "Entry already reversed" }
        val lines = getJournalLines(entryId)
        val revId = postBalancedJournal(
            token, bid, System.currentTimeMillis(), "REVERSAL", original.id,
            "Reversal of ${original.entryNumber}: ${original.description}", "rev-${original.id}",
            lines.map { it.accountCode to (it.creditPaise to it.debitPaise) },
        )
        client.restUpdate(token, "journal_entries", "id=eq.$entryId&business_id=eq.$bid", JSONObject().apply { put("reversed_by_entry_id", revId) })
        refreshAll(bid)
    }

    suspend fun openCashDrawer(cashierName: String, openingCashPaise: Long) {
        val token = auth.requireAccessToken()
        val bid = requireBusinessId()
        client.restInsertReturning(
            token,
            "cash_drawer_sessions",
            JSONObject().apply {
                put("business_id", bid)
                put("cashier_name", cashierName.ifBlank { "Cashier" })
                put("opened_at_millis", System.currentTimeMillis())
                put("opening_cash_paise", openingCashPaise.coerceAtLeast(0L))
                put("status", "OPEN")
            },
        )
        refreshAll(bid)
    }

    suspend fun closeCashDrawer(sessionId: Long, closingCashPaise: Long, notes: String) {
        val token = auth.requireAccessToken()
        val bid = requireBusinessId()
        client.restUpdate(
            token, "cash_drawer_sessions", "id=eq.$sessionId&business_id=eq.$bid",
            JSONObject().apply {
                put("closed_at_millis", System.currentTimeMillis())
                put("closing_cash_paise", closingCashPaise.coerceAtLeast(0L))
                put("status", "CLOSED")
                put("notes", notes.trim())
            },
        )
        refreshAll(bid)
    }

    // ==================== JSON PARSERS ====================

    private fun <T> JSONArray.toList(mapper: (JSONObject) -> T): List<T> =
        (0 until length()).map { mapper(getJSONObject(it)) }

    private fun parseBusiness(o: JSONObject) = OrganizationEntity(
        id = 1L,
        remoteId = o.getString("id"),
        name = o.optString("name"),
        ownerName = o.optString("owner_name"),
        tagline = o.optString("tagline", "Your business. Your books. Your control."),
        gstin = o.optString("gstin"),
        pan = o.optString("pan"),
        isGstEnabled = o.optBoolean("is_gst_enabled", true),
        stateCode = o.optString("state_code", "29"),
        address = o.optString("address"),
        phone = o.optString("phone"),
        email = o.optString("email"),
        bankName = o.optString("bank_name"),
        bankAccountNo = o.optString("bank_account_no"),
        bankIfsc = o.optString("bank_ifsc"),
        upiId = o.optString("upi_id"),
        currencyCode = o.optString("currency_code", "INR"),
        currencySymbol = o.optString("currency_symbol", "₹"),
        financialYearLabel = o.optString("financial_year_label", Money.currentIndianFinancialYearLabel()),
        invoiceTerms = o.optString("invoice_terms"),
        authorizedSignatory = o.optString("authorized_signatory"),
        allowNegativeStock = o.optBoolean("allow_negative_stock", false),
        autoRoundOff = o.optBoolean("auto_round_off", true),
        indianNumberGrouping = o.optBoolean("indian_number_grouping", true),
    )

    private fun parseAccount(o: JSONObject) = AccountEntity(
        code = o.getString("code"), name = o.getString("name"), type = o.getString("type"),
        isSystem = o.optBoolean("is_system", true), openingBalancePaise = o.optLong("opening_balance_paise", 0L),
    )

    private fun parseParty(o: JSONObject) = PartyEntity(
        id = o.getLong("id"), name = o.optString("name"), role = o.optString("role", "CUSTOMER"),
        phone = o.optString("phone"), email = o.optString("email"), gstin = o.optString("gstin"),
        stateCode = o.optString("state_code", "29"), billingAddress = o.optString("billing_address"),
        shippingAddress = o.optString("shipping_address"), paymentTermsDays = o.optInt("payment_terms_days", 15),
        creditLimitPaise = o.optLong("credit_limit_paise", 0L), openingBalancePaise = o.optLong("opening_balance_paise", 0L),
        tags = o.optString("tags"), notes = o.optString("notes"), isArchived = o.optBoolean("is_archived", false),
        createdAtMillis = o.optLong("created_at_millis", System.currentTimeMillis()),
    )

    private fun parseProduct(o: JSONObject) = ProductEntity(
        id = o.getLong("id"), name = o.optString("name"), description = o.optString("description"),
        sku = o.optString("sku"), barcode = o.optString("barcode"), hsnSac = o.optString("hsn_sac"),
        category = o.optString("category", "General"), brand = o.optString("brand"), unit = o.optString("unit", "PCS"),
        purchasePricePaise = o.optLong("purchase_price_paise"), salesPricePaise = o.optLong("sales_price_paise"),
        mrpPaise = o.optLong("mrp_paise"), taxRateBps = o.optInt("tax_rate_bps", 1800),
        cessRateBps = o.optInt("cess_rate_bps", 0), taxInclusive = o.optBoolean("tax_inclusive", false),
        isService = o.optBoolean("is_service", false), currentStockMilli = o.optLong("current_stock_milli"),
        avgCostPaise = o.optLong("avg_cost_paise"), reorderThresholdMilli = o.optLong("reorder_threshold_milli", 5000L),
        batchNumber = o.optString("batch_number"), expiryDateMillis = if (o.isNull("expiry_date_millis")) null else o.optLong("expiry_date_millis"),
        isArchived = o.optBoolean("is_archived", false), createdAtMillis = o.optLong("created_at_millis", System.currentTimeMillis()),
    )

    private fun parseDocument(o: JSONObject) = DocumentEntity(
        id = o.getLong("id"), docNumber = o.getString("doc_number"), docType = o.getString("doc_type"),
        status = o.getString("status"), docDateMillis = o.getLong("doc_date_millis"),
        dueDateMillis = if (o.isNull("due_date_millis")) null else o.optLong("due_date_millis"),
        partyId = if (o.isNull("party_id")) null else o.optLong("party_id"),
        partyName = o.optString("party_name", "Walk-in Customer"), partyGstin = o.optString("party_gstin"),
        partyStateCode = o.optString("party_state_code"), taxTreatment = o.optString("tax_treatment", "INTRA_STATE"),
        sourceDocId = if (o.isNull("source_doc_id")) null else o.optLong("source_doc_id"),
        idempotencyKey = o.getString("idempotency_key"), isPosSale = o.optBoolean("is_pos_sale", false),
        grossSubtotalPaise = o.optLong("gross_subtotal_paise"), itemDiscountPaise = o.optLong("item_discount_paise"),
        docDiscountType = o.optString("doc_discount_type", "FIXED"), docDiscountValue = o.optLong("doc_discount_value"),
        docDiscountPaise = o.optLong("doc_discount_paise"), taxableTotalPaise = o.optLong("taxable_total_paise"),
        cgstTotalPaise = o.optLong("cgst_total_paise"), sgstTotalPaise = o.optLong("sgst_total_paise"),
        igstTotalPaise = o.optLong("igst_total_paise"), cessTotalPaise = o.optLong("cess_total_paise"),
        totalTaxPaise = o.optLong("total_tax_paise"), shippingPaise = o.optLong("shipping_paise"),
        roundOffPaise = o.optLong("round_off_paise"), grandTotalPaise = o.optLong("grand_total_paise"),
        paidAmountPaise = o.optLong("paid_amount_paise"), currencyCode = o.optString("currency_code", "INR"),
        notes = o.optString("notes"), terms = o.optString("terms"), createdAtMillis = o.optLong("created_at_millis", System.currentTimeMillis()),
    )

    private fun parseDocumentLine(o: JSONObject) = DocumentLineEntity(
        id = o.getLong("id"), documentId = o.getLong("document_id"),
        productId = if (o.isNull("product_id")) null else o.optLong("product_id"),
        description = o.optString("description"), hsnSac = o.optString("hsn_sac"), unit = o.optString("unit", "PCS"),
        qtyMilli = o.optLong("qty_milli"), unitPricePaise = o.optLong("unit_price_paise"),
        unitCostSnapshotPaise = o.optLong("unit_cost_snapshot_paise"),
        discountType = o.optString("discount_type", "PERCENT"), discountValue = o.optLong("discount_value"),
        taxRateBps = o.optInt("tax_rate_bps"), cessRateBps = o.optInt("cess_rate_bps"),
        taxInclusive = o.optBoolean("tax_inclusive"), isService = o.optBoolean("is_service"),
        grossAmountPaise = o.optLong("gross_amount_paise"), itemDiscountPaise = o.optLong("item_discount_paise"),
        docDiscountSharePaise = o.optLong("doc_discount_share_paise"), taxablePaise = o.optLong("taxable_paise"),
        cgstPaise = o.optLong("cgst_paise"), sgstPaise = o.optLong("sgst_paise"),
        igstPaise = o.optLong("igst_paise"), cessPaise = o.optLong("cess_paise"), lineTotalPaise = o.optLong("line_total_paise"),
    )

    private fun parsePayment(o: JSONObject) = PaymentEntity(
        id = o.getLong("id"), receiptNumber = o.optString("receipt_number"), direction = o.getString("direction"),
        partyId = if (o.isNull("party_id")) null else o.optLong("party_id"), partyName = o.optString("party_name"),
        method = o.optString("method", "CASH"), accountCode = o.optString("account_code", "1000"),
        amountPaise = o.optLong("amount_paise"), unallocatedPaise = o.optLong("unallocated_paise"),
        reference = o.optString("reference"), dateMillis = o.optLong("date_millis"),
        notes = o.optString("notes"), idempotencyKey = o.getString("idempotency_key"),
    )

    private fun parseMovement(o: JSONObject) = InventoryMovementEntity(
        id = o.getLong("id"), productId = o.getLong("product_id"), productName = o.optString("product_name"),
        movementType = o.getString("movement_type"), qtyDeltaMilli = o.optLong("qty_delta_milli"),
        unitCostPaise = o.optLong("unit_cost_paise"),
        referenceDocId = if (o.isNull("reference_doc_id")) null else o.optLong("reference_doc_id"),
        referenceLabel = o.optString("reference_label"), notes = o.optString("notes"),
        dateMillis = o.optLong("date_millis"), idempotencyKey = o.getString("idempotency_key"),
    )

    private fun parseJournalEntry(o: JSONObject) = JournalEntryEntity(
        id = o.getLong("id"), entryNumber = o.getString("entry_number"), dateMillis = o.optLong("date_millis"),
        referenceType = o.optString("reference_type"),
        referenceId = if (o.isNull("reference_id")) null else o.optLong("reference_id"),
        description = o.optString("description"), idempotencyKey = o.getString("idempotency_key"),
        reversedByEntryId = if (o.isNull("reversed_by_entry_id")) null else o.optLong("reversed_by_entry_id"),
        totalDebitPaise = o.optLong("total_debit_paise"), totalCreditPaise = o.optLong("total_credit_paise"),
    )

    private fun parseJournalLine(o: JSONObject) = JournalLineEntity(
        id = o.getLong("id"), entryId = o.getLong("entry_id"), accountCode = o.getString("account_code"),
        accountName = o.optString("account_name"), debitPaise = o.optLong("debit_paise"),
        creditPaise = o.optLong("credit_paise"), partyId = if (o.isNull("party_id")) null else o.optLong("party_id"),
    )

    private fun parseExpense(o: JSONObject) = ExpenseEntity(
        id = o.getLong("id"), expenseNumber = o.optString("expense_number"), category = o.optString("category"),
        expenseAccountCode = o.optString("expense_account_code"), description = o.optString("description"),
        partyId = if (o.isNull("party_id")) null else o.optLong("party_id"), partyName = o.optString("party_name"),
        baseAmountPaise = o.optLong("base_amount_paise"), taxPaise = o.optLong("tax_paise"),
        totalAmountPaise = o.optLong("total_amount_paise"), paymentMethod = o.optString("payment_method", "CASH"),
        paidAccountCode = o.optString("paid_account_code", "1000"), reference = o.optString("reference"),
        dateMillis = o.optLong("date_millis"), notes = o.optString("notes"), idempotencyKey = o.getString("idempotency_key"),
    )

    private fun parseDrawer(o: JSONObject) = CashDrawerSessionEntity(
        id = o.getLong("id"), cashierName = o.optString("cashier_name", "Owner"),
        openedAtMillis = o.optLong("opened_at_millis"),
        closedAtMillis = if (o.isNull("closed_at_millis")) null else o.optLong("closed_at_millis"),
        openingCashPaise = o.optLong("opening_cash_paise"),
        closingCashPaise = if (o.isNull("closing_cash_paise")) null else o.optLong("closing_cash_paise"),
        status = o.optString("status", "OPEN"), notes = o.optString("notes"),
    )

    private fun parseAudit(o: JSONObject) = AuditLogEntity(
        id = o.getLong("id"), action = o.optString("action"), entityType = o.optString("entity_type"),
        entityId = if (o.isNull("entity_id")) null else o.optLong("entity_id"),
        summary = o.optString("summary"), timestampMillis = o.optLong("timestamp_millis", System.currentTimeMillis()),
    )

    // ==================== REPORT COMPUTATIONS (DERIVED FROM CLOUD DATA) ====================

    fun computeTrialBalance(accounts: List<AccountEntity>, journalLines: List<JournalLineEntity>): TrialBalanceReport {
        val grouped = journalLines.groupBy { it.accountCode }
        val rows = accounts.mapNotNull { acc ->
            val lines = grouped[acc.code].orEmpty()
            if (lines.isEmpty() && acc.openingBalancePaise == 0L) return@mapNotNull null
            val dr = lines.sumOf { it.debitPaise }
            val cr = lines.sumOf { it.creditPaise }
            val diff = dr - cr
            TrialBalanceRow(acc.code, acc.name, acc.type, dr, cr, if (diff > 0L) diff else 0L, if (diff < 0L) -diff else 0L)
        }
        val tDr = rows.sumOf { it.netDebitPaise }
        val tCr = rows.sumOf { it.netCreditPaise }
        return TrialBalanceReport(rows, tDr, tCr, tDr == tCr)
    }

    fun computeProfitAndLoss(accounts: List<AccountEntity>, journalLines: List<JournalLineEntity>): ProfitAndLossReport {
        val byCode = journalLines.groupBy { it.accountCode }
        fun netCredit(code: String) = byCode[code].orEmpty().sumOf { it.creditPaise - it.debitPaise }
        fun netDebit(code: String) = byCode[code].orEmpty().sumOf { it.debitPaise - it.creditPaise }
        val sales = netCredit(AccountCodes.SALES)
        val shipping = netCredit(AccountCodes.SHIPPING_INCOME)
        val returns = netDebit(AccountCodes.SALES_RETURNS)
        val netRev = sales + shipping - returns
        val cogs = netDebit(AccountCodes.COGS)
        val gross = netRev - cogs
        val expByCat = accounts.filter { it.type == "EXPENSE" && it.code != AccountCodes.COGS }
            .mapNotNull { acc -> netDebit(acc.code).takeIf { it != 0L }?.let { acc.name to it } }
        val totalExp = expByCat.sumOf { it.second }
        return ProfitAndLossReport(sales, shipping, returns, netRev, cogs, gross, expByCat, totalExp, gross - totalExp)
    }

    fun computeBalanceSheet(accounts: List<AccountEntity>, journalLines: List<JournalLineEntity>): BalanceSheetReport {
        val byCode = journalLines.groupBy { it.accountCode }
        fun netDebit(code: String) = byCode[code].orEmpty().sumOf { it.debitPaise - it.creditPaise }
        fun netCredit(code: String) = byCode[code].orEmpty().sumOf { it.creditPaise - it.debitPaise }
        val cash = netDebit(AccountCodes.CASH)
        val bank = netDebit(AccountCodes.BANK)
        val ar = netDebit(AccountCodes.AR)
        val inv = netDebit(AccountCodes.INVENTORY)
        val gstIn = netDebit(AccountCodes.GST_INPUT)
        val totalAssets = cash + bank + ar + inv + gstIn
        val ap = netCredit(AccountCodes.AP)
        val gstOut = netCredit(AccountCodes.CGST_OUTPUT) + netCredit(AccountCodes.SGST_OUTPUT) +
            netCredit(AccountCodes.IGST_OUTPUT) + netCredit(AccountCodes.CESS_OUTPUT)
        val totalLiab = ap + gstOut
        val pnl = computeProfitAndLoss(accounts, journalLines)
        val equity = netCredit(AccountCodes.EQUITY) + pnl.estimatedNetProfitPaise
        val totalLE = totalLiab + equity
        return BalanceSheetReport(cash, bank, ar, inv, gstIn, totalAssets, ap, gstOut, totalLiab, equity, totalLE, totalAssets == totalLE)
    }

    fun computeGstSummary(docs: List<DocumentEntity>, lines: List<DocumentLineEntity>): GstComplianceSummary {
        val postedSales = docs.filter { it.status != "DRAFT" && it.status != "CANCELLED" && it.docType in DocTypes.SALES_INVOICES }
        val postedPurchases = docs.filter { it.status != "DRAFT" && it.status != "CANCELLED" && it.docType == DocTypes.PURCHASE_INVOICE }
        val saleIds = postedSales.map { it.id }.toSet()
        val hsnMap = mutableMapOf<String, HsnSummaryRow>()
        for (l in lines) {
            if (l.documentId !in saleIds) continue
            val hsn = l.hsnSac.ifBlank { "UNSET" }
            val prev = hsnMap[hsn]
            val lineTax = l.cgstPaise + l.sgstPaise + l.igstPaise + l.cessPaise
            hsnMap[hsn] = HsnSummaryRow(
                hsn, (prev?.totalQtyMilli ?: 0L) + l.qtyMilli,
                (prev?.taxablePaise ?: 0L) + l.taxablePaise,
                (prev?.cgstPaise ?: 0L) + l.cgstPaise,
                (prev?.sgstPaise ?: 0L) + l.sgstPaise,
                (prev?.igstPaise ?: 0L) + l.igstPaise,
                (prev?.cessPaise ?: 0L) + l.cessPaise,
                (prev?.totalTaxPaise ?: 0L) + lineTax,
            )
        }
        val outTotal = postedSales.sumOf { it.cgstTotalPaise + it.sgstTotalPaise + it.igstTotalPaise + it.cessTotalPaise }
        val inTotal = postedPurchases.sumOf { it.cgstTotalPaise + it.sgstTotalPaise + it.igstTotalPaise + it.cessTotalPaise }
        return GstComplianceSummary(
            postedSales.sumOf { it.taxableTotalPaise }, postedSales.sumOf { it.cgstTotalPaise },
            postedSales.sumOf { it.sgstTotalPaise }, postedSales.sumOf { it.igstTotalPaise },
            postedSales.sumOf { it.cessTotalPaise }, outTotal,
            postedPurchases.sumOf { it.taxableTotalPaise }, postedPurchases.sumOf { it.cgstTotalPaise },
            postedPurchases.sumOf { it.sgstTotalPaise }, postedPurchases.sumOf { it.igstTotalPaise },
            postedPurchases.sumOf { it.cessTotalPaise }, inTotal,
            outTotal - inTotal,
            postedSales.filter { it.partyGstin.isNotBlank() },
            postedSales.filter { it.partyGstin.isBlank() },
            hsnMap.values.sortedByDescending { it.taxablePaise },
        )
    }

    fun computePartyLedger(party: PartyEntity, docs: List<DocumentEntity>, payments: List<PaymentEntity>): List<PartyLedgerEntry> {
        val items = mutableListOf<Triple<Long, String, Pair<String, Pair<Long, Long>>>>()
        if (party.openingBalancePaise != 0L) {
            val dr = if (party.openingBalancePaise > 0L) party.openingBalancePaise else 0L
            val cr = if (party.openingBalancePaise < 0L) -party.openingBalancePaise else 0L
            items += Triple(party.createdAtMillis, "OPENING", "Opening Balance" to (dr to cr))
        }
        docs.filter { it.partyId == party.id && it.status != "DRAFT" && it.status != "CANCELLED" && DocTypes.postsToLedger(it.docType) }
            .forEach { d ->
                val (dr, cr) = if (d.docType in DocTypes.SALES_INVOICES || d.docType == DocTypes.PURCHASE_RETURN || d.docType == DocTypes.DEBIT_NOTE)
                    d.grandTotalPaise to 0L else 0L to d.grandTotalPaise
                items += Triple(d.docDateMillis, d.docNumber, DocTypes.displayName(d.docType) to (dr to cr))
            }
        payments.filter { it.partyId == party.id }.forEach { p ->
            val (dr, cr) = if (p.direction == "RECEIVED") 0L to p.amountPaise else p.amountPaise to 0L
            items += Triple(p.dateMillis, p.receiptNumber, "Payment ${p.method}" to (dr to cr))
        }
        var running = 0L
        return items.sortedBy { it.first }.map { (date, ref, pair) ->
            running += (pair.second.first - pair.second.second)
            PartyLedgerEntry(date, ref, pair.first, pair.second.first, pair.second.second, running)
        }
    }

    fun computePartyAging(parties: List<PartyEntity>, docs: List<DocumentEntity>, nowMillis: Long = System.currentTimeMillis()): List<PartyAgingRow> {
        val day = 86_400_000L
        val openDocs = docs.filter {
            it.partyId != null && it.status != "DRAFT" && it.status != "PAID" && it.status != "CANCELLED" &&
                (it.docType in DocTypes.SALES_INVOICES || it.docType == DocTypes.PURCHASE_INVOICE)
        }
        return parties.mapNotNull { party ->
            var b0 = 0L; var b31 = 0L; var b61 = 0L; var b90 = 0L
            for (d in openDocs.filter { it.partyId == party.id }) {
                val out = (d.grandTotalPaise - d.paidAmountPaise).coerceAtLeast(0L)
                if (out == 0L) continue
                val age = ((nowMillis - d.docDateMillis) / day).toInt().coerceAtLeast(0)
                when { age <= 30 -> b0 += out; age <= 60 -> b31 += out; age <= 90 -> b61 += out; else -> b90 += out }
            }
            val total = b0 + b31 + b61 + b90
            if (total == 0L) null else PartyAgingRow(party.id, party.name, party.role, b0, b31, b61, b90, total)
        }.sortedByDescending { it.totalOutstandingPaise }
    }

    fun computeInventoryValuation(products: List<ProductEntity>): InventoryValuationSummary {
        val goods = products.filter { !it.isService }
        var costVal = 0L; var retailVal = 0L; var lowCount = 0
        for (p in goods) {
            val qty = p.currentStockMilli.coerceAtLeast(0L)
            val cost = p.avgCostPaise.takeIf { it > 0L } ?: p.purchasePricePaise
            costVal += BigDecimal.valueOf(qty).multiply(BigDecimal.valueOf(cost)).divide(BigDecimal.valueOf(1000L), 0, RoundingMode.HALF_UP).longValueExact()
            retailVal += BigDecimal.valueOf(qty).multiply(BigDecimal.valueOf(p.salesPricePaise)).divide(BigDecimal.valueOf(1000L), 0, RoundingMode.HALF_UP).longValueExact()
            if (p.currentStockMilli <= p.reorderThresholdMilli) lowCount++
        }
        return InventoryValuationSummary(goods.size, lowCount, costVal, retailVal)
    }

    fun computeDashboardMetrics(
        period: DashboardPeriod,
        docs: List<DocumentEntity>,
        payments: List<PaymentEntity>,
        expenses: List<ExpenseEntity>,
        products: List<ProductEntity>,
        journalLines: List<JournalLineEntity>,
        nowMillis: Long = System.currentTimeMillis(),
    ): DashboardMetrics {
        val cutoff = when (period) {
            DashboardPeriod.TODAY -> Money.startOfTodayMillis(nowMillis)
            DashboardPeriod.THIS_MONTH -> Money.startOfMonthMillis(nowMillis)
            DashboardPeriod.FINANCIAL_YEAR -> nowMillis - (365L * 86_400_000L)
            DashboardPeriod.ALL_TIME -> 0L
        }
        val activeSales = docs.filter { it.status != "DRAFT" && it.status != "CANCELLED" && it.docType in DocTypes.SALES_INVOICES }
        val activePurchases = docs.filter { it.status != "DRAFT" && it.status != "CANCELLED" && it.docType == DocTypes.PURCHASE_INVOICE }
        val byCode = journalLines.groupBy { it.accountCode }
        val cashBal = byCode[AccountCodes.CASH].orEmpty().sumOf { it.debitPaise - it.creditPaise }
        val bankBal = byCode[AccountCodes.BANK].orEmpty().sumOf { it.debitPaise - it.creditPaise }
        val totalRev = byCode[AccountCodes.SALES].orEmpty().sumOf { it.creditPaise - it.debitPaise } +
            byCode[AccountCodes.SHIPPING_INCOME].orEmpty().sumOf { it.creditPaise - it.debitPaise } -
            byCode[AccountCodes.SALES_RETURNS].orEmpty().sumOf { it.debitPaise - it.creditPaise }
        val totalCogs = byCode[AccountCodes.COGS].orEmpty().sumOf { it.debitPaise - it.creditPaise }
        val startToday = Money.startOfTodayMillis(nowMillis)
        val day = 86_400_000L
        val trend = (6 downTo 0).map { offset ->
            val dStart = startToday - offset * day
            val dEnd = dStart + day
            DailyTrendPoint(
                Money.formatDate(dStart, "dd MMM"),
                activeSales.filter { it.docDateMillis in dStart until dEnd }.sumOf { it.grandTotalPaise },
                activePurchases.filter { it.docDateMillis in dStart until dEnd }.sumOf { it.grandTotalPaise },
            )
        }
        return DashboardMetrics(
            activeSales.filter { it.docDateMillis >= cutoff }.sumOf { it.grandTotalPaise },
            activePurchases.filter { it.docDateMillis >= cutoff }.sumOf { it.grandTotalPaise },
            expenses.filter { it.dateMillis >= cutoff }.sumOf { it.totalAmountPaise },
            payments.filter { it.direction == "RECEIVED" && it.dateMillis >= cutoff }.sumOf { it.amountPaise },
            totalRev - totalCogs,
            activeSales.sumOf { (it.grandTotalPaise - it.paidAmountPaise).coerceAtLeast(0L) },
            activePurchases.sumOf { (it.grandTotalPaise - it.paidAmountPaise).coerceAtLeast(0L) },
            cashBal, bankBal,
            products.count { !it.isService && it.currentStockMilli <= it.reorderThresholdMilli },
            activeSales.count { it.dueDateMillis != null && it.dueDateMillis < nowMillis && it.paidAmountPaise < it.grandTotalPaise },
            trend,
        )
    }
}
