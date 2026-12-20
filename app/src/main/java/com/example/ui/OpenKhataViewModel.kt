package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.DiscountType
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
import com.example.data.repository.BalanceSheetReport
import com.example.data.repository.DashboardMetrics
import com.example.data.repository.DashboardPeriod
import com.example.data.repository.DocTypes
import com.example.data.repository.DraftLineItem
import com.example.data.repository.GstComplianceSummary
import com.example.data.repository.InventoryValuationSummary
import com.example.data.repository.OpenKhataRepository
import com.example.data.repository.PartyAgingRow
import com.example.data.repository.PartyLedgerEntry
import com.example.data.repository.ProfitAndLossReport
import com.example.data.repository.TrialBalanceReport
import com.example.data.supabase.AuthSessionManager
import com.example.data.supabase.AuthState
import com.example.data.supabase.AuthValidators
import com.example.data.supabase.SecureSessionStore
import com.example.data.supabase.SupabaseClient
import com.example.data.supabase.SupabaseException
import com.example.export.CsvAndBackupManager
import com.example.export.InvoicePdfGenerator
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PosCartItem(
    val product: ProductEntity,
    val qtyMilli: Long = 1000L,
    val discountPercentBps: Int = 0,
)

data class HeldSale(
    val id: String,
    val label: String,
    val items: List<PosCartItem>,
    val partyId: Long?,
    val createdAtMillis: Long = System.currentTimeMillis(),
)

sealed interface UiToast {
    data class Success(val message: String) : UiToast
    data class Error(val message: String) : UiToast
}

class OpenKhataViewModel(app: Application) : AndroidViewModel(app) {

    private val supabaseClient = SupabaseClient(app)
    private val sessionStore = SecureSessionStore(app)
    val authManager = AuthSessionManager(supabaseClient, sessionStore)
    val repo = OpenKhataRepository(supabaseClient, authManager)

    val authState: StateFlow<AuthState> = authManager.authState

    private val _authLoading = MutableStateFlow(false)
    val authLoading: StateFlow<Boolean> = _authLoading.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _authBanner = MutableStateFlow<String?>(null)
    val authBanner: StateFlow<String?> = _authBanner.asStateFlow()

    private val _isCheckingBusiness = MutableStateFlow(false)
    val isCheckingBusiness: StateFlow<Boolean> = _isCheckingBusiness.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _cloudError = MutableStateFlow<String?>(null)
    val cloudError: StateFlow<String?> = _cloudError.asStateFlow()

    private val _toasts = MutableSharedFlow<UiToast>(extraBufferCapacity = 8)
    val toasts: SharedFlow<UiToast> = _toasts.asSharedFlow()

    private val _themeMode = MutableStateFlow(sessionStore.loadThemeMode())
    val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

    val organization: StateFlow<OrganizationEntity?> = repo.organization
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val accounts: StateFlow<List<AccountEntity>> = repo.accounts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val parties: StateFlow<List<PartyEntity>> = repo.parties
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val products: StateFlow<List<ProductEntity>> = repo.products
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val documents: StateFlow<List<DocumentEntity>> = repo.documents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val documentLines: StateFlow<List<DocumentLineEntity>> = repo.documentLines
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val payments: StateFlow<List<PaymentEntity>> = repo.payments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val inventoryMovements: StateFlow<List<InventoryMovementEntity>> = repo.inventoryMovements
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val journalEntries: StateFlow<List<JournalEntryEntity>> = repo.journalEntries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val journalLines: StateFlow<List<JournalLineEntity>> = repo.journalLines
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val expenses: StateFlow<List<ExpenseEntity>> = repo.expenses
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val drawerSessions: StateFlow<List<CashDrawerSessionEntity>> = repo.drawerSessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val auditLogs: StateFlow<List<AuditLogEntity>> = repo.auditLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Dashboard Period Filter
    private val _dashboardPeriod = MutableStateFlow(DashboardPeriod.ALL_TIME)
    val dashboardPeriod: StateFlow<DashboardPeriod> = _dashboardPeriod.asStateFlow()

    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(
        dashboardPeriod,
        documents,
        payments,
        expenses,
        products,
    ) { period, docs, pays, exps, prods ->
        Triple(period, Triple(docs, pays, exps), prods)
    }.combine(journalLines) { bundle, jLines ->
        val (period, triple, prods) = bundle
        repo.computeDashboardMetrics(period, triple.first, triple.second, triple.third, prods, jLines)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        DashboardMetrics(0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0, 0, emptyList()),
    )

    // Reactive Derived Reports (computed purely from live Supabase data)
    val trialBalance: StateFlow<TrialBalanceReport> = combine(accounts, journalLines) { accs, lines ->
        repo.computeTrialBalance(accs, lines)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TrialBalanceReport(emptyList(), 0L, 0L, true))

    val profitAndLoss: StateFlow<ProfitAndLossReport> = combine(accounts, journalLines) { accs, lines ->
        repo.computeProfitAndLoss(accs, lines)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ProfitAndLossReport(0, 0, 0, 0, 0, 0, emptyList(), 0, 0))

    val balanceSheet: StateFlow<BalanceSheetReport> = combine(accounts, journalLines) { accs, lines ->
        repo.computeBalanceSheet(accs, lines)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BalanceSheetReport(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, true))

    val gstSummary: StateFlow<GstComplianceSummary> = combine(documents, documentLines) { docs, lines ->
        repo.computeGstSummary(docs, lines)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GstComplianceSummary(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, emptyList(), emptyList(), emptyList()))

    val inventoryValuation: StateFlow<InventoryValuationSummary> = products
        .map { repo.computeInventoryValuation(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), InventoryValuationSummary(0, 0, 0, 0))

    val partyAging: StateFlow<List<PartyAgingRow>> = combine(parties, documents) { ps, ds ->
        repo.computePartyAging(ps, ds)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // POS State (session-scoped cart + hold/resume; checkout commits straight to Supabase)
    private val _posCart = MutableStateFlow<List<PosCartItem>>(emptyList())
    val posCart: StateFlow<List<PosCartItem>> = _posCart.asStateFlow()

    private val _posPartyId = MutableStateFlow<Long?>(null)
    val posPartyId: StateFlow<Long?> = _posPartyId.asStateFlow()

    private val _heldSales = MutableStateFlow<List<HeldSale>>(emptyList())
    val heldSales: StateFlow<List<HeldSale>> = _heldSales.asStateFlow()

    private var loadedUserId: String? = null

    init {
        viewModelScope.launch {
            authManager.restoreSessionOnLaunch()
        }
        viewModelScope.launch {
            authManager.authState.collectLatest { state ->
                when (state) {
                    is AuthState.Authenticated -> {
                        if (loadedUserId != state.session.userId || repo.organization.value == null) {
                            loadedUserId = state.session.userId
                            loadUserBusinessInternal()
                        }
                    }
                    is AuthState.CheckingSession -> Unit
                    else -> {
                        loadedUserId = null
                        repo.clearSessionData()
                        clearPosCart()
                        _heldSales.value = emptyList()
                        _cloudError.value = null
                        _isCheckingBusiness.value = false
                    }
                }
            }
        }
    }

    // ==================== AUTH ACTIONS ====================

    fun clearAuthMessages() {
        _authError.value = null
        _authBanner.value = null
    }

    fun signIn(email: String, password: String) {
        if (_authLoading.value) return
        viewModelScope.launch {
            _authLoading.value = true
            _authError.value = null
            _authBanner.value = null
            try {
                authManager.signIn(email, password)
            } catch (e: SupabaseException) {
                _authError.value = e.userMessage
            } catch (e: Exception) {
                _authError.value = e.message ?: "Unable to sign in. Please try again."
            } finally {
                _authLoading.value = false
            }
        }
    }

    fun signUp(fullName: String, email: String, password: String) {
        if (_authLoading.value) return
        viewModelScope.launch {
            _authLoading.value = true
            _authError.value = null
            _authBanner.value = null
            try {
                authManager.signUp(fullName, email, password)
            } catch (e: SupabaseException) {
                _authError.value = e.userMessage
            } catch (e: Exception) {
                _authError.value = e.message ?: "Unable to create account. Please try again."
            } finally {
                _authLoading.value = false
            }
        }
    }

    fun resendVerification(email: String) {
        if (_authLoading.value) return
        viewModelScope.launch {
            _authLoading.value = true
            _authError.value = null
            _authBanner.value = null
            try {
                authManager.resendVerification(email)
                _authBanner.value = "Verification email sent again. Check your inbox and spam folder."
            } catch (e: SupabaseException) {
                _authError.value = e.userMessage
            } catch (e: Exception) {
                _authError.value = e.message ?: "Failed to resend email."
            } finally {
                _authLoading.value = false
            }
        }
    }

    fun sendPasswordReset(email: String) {
        if (_authLoading.value) return
        viewModelScope.launch {
            _authLoading.value = true
            _authError.value = null
            _authBanner.value = null
            try {
                authManager.sendPasswordReset(email)
                _authBanner.value = "Password reset link sent to $email. Open the link on this device to choose a new password."
            } catch (e: SupabaseException) {
                _authError.value = e.userMessage
            } catch (e: Exception) {
                _authError.value = e.message ?: "Unable to send reset link."
            } finally {
                _authLoading.value = false
            }
        }
    }

    fun completePasswordReset(recoveryToken: String, newPassword: String) {
        if (_authLoading.value) return
        viewModelScope.launch {
            _authLoading.value = true
            _authError.value = null
            _authBanner.value = null
            try {
                authManager.completePasswordReset(recoveryToken, newPassword)
                _authBanner.value = "Password updated successfully. Please sign in with your new password."
            } catch (e: SupabaseException) {
                _authError.value = e.userMessage
            } catch (e: Exception) {
                _authError.value = e.message ?: "Unable to update password."
            } finally {
                _authLoading.value = false
            }
        }
    }

    fun returnToSignIn() {
        clearAuthMessages()
        authManager.moveToUnauthenticated()
    }

    fun handleAuthDeepLink(uri: Uri?) {
        val link = AuthValidators.parseDeepLink(uri) ?: return
        viewModelScope.launch {
            _authError.value = null
            val message = authManager.handleDeepLink(link)
            if (!message.isNullOrBlank()) {
                when (link) {
                    is com.example.data.supabase.AuthDeepLink.Error -> _authError.value = message
                    is com.example.data.supabase.AuthDeepLink.Verification -> {
                        if (authManager.authState.value is AuthState.Authenticated) {
                            _toasts.tryEmit(UiToast.Success(message))
                        } else {
                            _authError.value = message
                        }
                    }
                    is com.example.data.supabase.AuthDeepLink.Recovery -> Unit
                }
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            authManager.signOut()
            loadedUserId = null
            repo.clearSessionData()
            clearPosCart()
            _heldSales.value = emptyList()
            _cloudError.value = null
            _authBanner.value = null
            _authError.value = null
        }
    }

    // ==================== CLOUD BUSINESS LOADING ====================

    private suspend fun loadUserBusinessInternal() {
        _isCheckingBusiness.value = true
        _cloudError.value = null
        try {
            repo.loadUserBusiness()
        } catch (e: SupabaseException) {
            if (e.isUnauthorized) {
                authManager.signOutLocal()
                _authError.value = e.userMessage
            } else {
                _cloudError.value = e.userMessage
            }
        } catch (e: Exception) {
            _cloudError.value = e.message ?: "Unable to reach Supabase right now."
        } finally {
            _isCheckingBusiness.value = false
        }
    }

    fun retryLoadBusiness() {
        if (_isCheckingBusiness.value) return
        viewModelScope.launch {
            loadUserBusinessInternal()
        }
    }

    fun refreshData() {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            _cloudError.value = null
            try {
                repo.refreshAll()
                _toasts.tryEmit(UiToast.Success("Synced with Supabase"))
            } catch (e: SupabaseException) {
                if (e.isUnauthorized) {
                    authManager.signOutLocal()
                    _authError.value = e.userMessage
                } else {
                    _cloudError.value = e.userMessage
                    _toasts.tryEmit(UiToast.Error(e.userMessage))
                }
            } catch (e: Exception) {
                val msg = e.message ?: "Sync failed"
                _cloudError.value = msg
                _toasts.tryEmit(UiToast.Error(msg))
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun setDashboardPeriod(period: DashboardPeriod) {
        _dashboardPeriod.value = period
    }

    fun updateThemeMode(mode: AppThemeMode) {
        sessionStore.saveThemeMode(mode)
        _themeMode.value = mode
    }

    private fun runCloudAction(successMsg: String? = null, block: suspend () -> Unit) {
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                block()
                _cloudError.value = null
                if (successMsg != null) _toasts.tryEmit(UiToast.Success(successMsg))
            } catch (e: SupabaseException) {
                if (e.isUnauthorized) {
                    authManager.signOutLocal()
                    _authError.value = e.userMessage
                } else {
                    _cloudError.value = e.userMessage
                    _toasts.tryEmit(UiToast.Error(e.userMessage))
                }
            } catch (e: Exception) {
                _toasts.tryEmit(UiToast.Error(e.message ?: "Cloud request failed"))
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun createBusinessWithOwner(org: OrganizationEntity, onDone: () -> Unit = {}) {
        if (_isSyncing.value) return
        runCloudAction("Business created in Supabase") {
            repo.createBusinessWithOwner(org)
            onDone()
        }
    }

    fun updateBusinessProfile(org: OrganizationEntity, onDone: () -> Unit = {}) {
        runCloudAction("Business profile updated") {
            repo.updateBusinessProfile(org)
            onDone()
        }
    }

    fun saveParty(party: PartyEntity, onDone: () -> Unit = {}) {
        runCloudAction(if (party.id == 0L) "Party saved to cloud" else "Party updated") {
            repo.saveParty(party)
            onDone()
        }
    }

    fun saveProduct(product: ProductEntity, openingStockMilli: Long, onDone: () -> Unit = {}) {
        runCloudAction(if (product.id == 0L) "Item saved to cloud" else "Item updated") {
            repo.saveProduct(product, openingStockMilli)
            onDone()
        }
    }

    fun adjustStock(productId: Long, qtyDeltaMilli: Long, reason: String, isDamage: Boolean, onDone: () -> Unit = {}) {
        runCloudAction("Stock updated & ledger posted") {
            repo.adjustStock(productId, qtyDeltaMilli, reason, isDamage)
            onDone()
        }
    }

    fun createDocument(
        docType: String,
        partyId: Long?,
        partyNameFallback: String,
        taxTreatment: TaxTreatment,
        lineInputs: List<DraftLineItem>,
        docDiscountType: DiscountType,
        docDiscountValue: Long,
        shippingPaise: Long,
        notes: String,
        finalizeImmediately: Boolean,
        onCreated: (Long) -> Unit,
    ) {
        runCloudAction(if (finalizeImmediately) "${DocTypes.displayName(docType)} finalized" else "Draft saved") {
            val id = repo.createDocument(
                docType = docType,
                partyId = partyId,
                partyNameFallback = partyNameFallback,
                taxTreatment = taxTreatment,
                lineInputs = lineInputs,
                docDiscountType = docDiscountType,
                docDiscountValue = docDiscountValue,
                shippingPaise = shippingPaise,
                notes = notes,
                finalizeImmediately = finalizeImmediately,
            )
            onCreated(id)
        }
    }

    fun finalizeDraft(docId: Long, onDone: () -> Unit = {}) {
        runCloudAction("Document finalized & posted to ledger") {
            repo.finalizeDraft(docId)
            onDone()
        }
    }

    fun deleteDraft(docId: Long, onDone: () -> Unit = {}) {
        runCloudAction("Draft deleted") {
            repo.deleteDraft(docId)
            onDone()
        }
    }

    fun convertDocument(sourceDocId: Long, targetDocType: String, onConverted: (Long) -> Unit) {
        runCloudAction("Converted to ${DocTypes.displayName(targetDocType)}") {
            val newId = repo.convertDocument(sourceDocId, targetDocType)
            onConverted(newId)
        }
    }

    fun recordPayment(
        direction: String,
        partyId: Long?,
        partyNameFallback: String,
        method: String,
        amountPaise: Long,
        targetDocId: Long?,
        reference: String,
        notes: String,
        onDone: () -> Unit = {},
    ) {
        runCloudAction("Payment recorded & posted") {
            repo.recordPayment(
                direction = direction,
                partyId = partyId,
                partyNameFallback = partyNameFallback,
                method = method,
                amountPaise = amountPaise,
                targetDocumentId = targetDocId,
                reference = reference,
                notes = notes,
            )
            onDone()
        }
    }

    fun recordExpense(
        category: String,
        description: String,
        baseAmountPaise: Long,
        taxPaise: Long,
        paymentMethod: String,
        reference: String,
        notes: String,
        onDone: () -> Unit = {},
    ) {
        runCloudAction("Expense recorded & posted") {
            repo.recordExpense(category, description, baseAmountPaise, taxPaise, paymentMethod, null, reference, notes = notes)
            onDone()
        }
    }

    fun reverseJournalEntry(entryId: Long) {
        runCloudAction("Reversing journal entry created") {
            repo.reverseJournalEntry(entryId)
        }
    }

    // POS Actions
    fun addToPosCart(product: ProductEntity) {
        val current = _posCart.value.toMutableList()
        val idx = current.indexOfFirst { it.product.id == product.id }
        if (idx >= 0) {
            current[idx] = current[idx].copy(qtyMilli = current[idx].qtyMilli + 1000L)
        } else {
            current += PosCartItem(product = product, qtyMilli = 1000L)
        }
        _posCart.value = current
    }

    fun updatePosQty(productId: Long, deltaMilli: Long) {
        val current = _posCart.value.mapNotNull { item ->
            if (item.product.id == productId) {
                val next = item.qtyMilli + deltaMilli
                if (next <= 0L) null else item.copy(qtyMilli = next)
            } else item
        }
        _posCart.value = current
    }

    fun setPosParty(partyId: Long?) {
        _posPartyId.value = partyId
    }

    fun clearPosCart() {
        _posCart.value = emptyList()
        _posPartyId.value = null
    }

    fun holdCurrentPosSale() {
        val cart = _posCart.value
        if (cart.isEmpty()) return
        val held = HeldSale(
            id = "HOLD-${System.currentTimeMillis() % 100000}",
            label = "Held Sale #${_heldSales.value.size + 1} (${cart.size} items)",
            items = cart,
            partyId = _posPartyId.value,
        )
        _heldSales.value = _heldSales.value + held
        clearPosCart()
        _toasts.tryEmit(UiToast.Success("Sale put on hold"))
    }

    fun resumeHeldSale(held: HeldSale) {
        _posCart.value = held.items
        _posPartyId.value = held.partyId
        _heldSales.value = _heldSales.value.filterNot { it.id == held.id }
    }

    fun completePosSale(
        taxTreatment: TaxTreatment,
        paymentsSplit: List<Pair<String, Long>>,
        reference: String,
        onCompleted: (Long) -> Unit,
    ) {
        val cart = _posCart.value
        if (cart.isEmpty()) return
        val partyId = _posPartyId.value
        runCloudAction("POS sale finalized & synced") {
            val docId = repo.createDocument(
                docType = DocTypes.TAX_INVOICE,
                partyId = partyId,
                partyNameFallback = "Walk-in Customer",
                taxTreatment = taxTreatment,
                lineInputs = cart.map {
                    DraftLineItem(
                        productId = it.product.id,
                        description = it.product.name,
                        hsnSac = it.product.hsnSac,
                        unit = it.product.unit,
                        qtyMilli = it.qtyMilli,
                        unitPricePaise = it.product.salesPricePaise,
                        discountType = DiscountType.PERCENT,
                        discountValue = it.discountPercentBps.toLong(),
                        taxRateBps = it.product.taxRateBps,
                        cessRateBps = it.product.cessRateBps,
                        taxInclusive = it.product.taxInclusive,
                        isService = it.product.isService,
                    )
                },
                finalizeImmediately = true,
                isPosSale = true,
            )
            paymentsSplit.filter { it.second > 0L }.forEach { (method, amt) ->
                repo.recordPayment(
                    direction = "RECEIVED",
                    partyId = partyId,
                    partyNameFallback = "Walk-in Customer",
                    method = method,
                    amountPaise = amt,
                    targetDocumentId = docId,
                    reference = reference,
                    notes = "POS checkout",
                )
            }
            clearPosCart()
            onCompleted(docId)
        }
    }

    fun openDrawer(cashierName: String, openingPaise: Long) {
        runCloudAction("Cash drawer opened") { repo.openCashDrawer(cashierName, openingPaise) }
    }

    fun closeDrawer(sessionId: Long, closingPaise: Long, notes: String) {
        runCloudAction("Cash drawer closed") { repo.closeCashDrawer(sessionId, closingPaise, notes) }
    }

    // PDF & CSV Sharing Helpers (generated from live Supabase records)
    fun shareDocumentPdf(context: Context, docId: Long, thermal: Boolean = false) {
        runCloudAction {
            val org = organization.value ?: error("Business profile not loaded")
            val doc = documents.value.firstOrNull { it.id == docId } ?: error("Document not found")
            val lines = repo.getDocumentLines(docId)
            val party = doc.partyId?.let { id -> parties.value.firstOrNull { it.id == id } }
            val file = if (thermal) {
                InvoicePdfGenerator.generateThermalReceiptPdf(context, org, doc, lines)
            } else {
                InvoicePdfGenerator.generateInvoiceA4Pdf(context, org, doc, lines, party)
            }
            InvoicePdfGenerator.shareFile(context, file, "application/pdf", "Share ${doc.docNumber} PDF")
        }
    }

    fun sharePartyStatementPdf(context: Context, party: PartyEntity) {
        runCloudAction {
            val org = organization.value ?: error("Business profile not loaded")
            val ledger = repo.computePartyLedger(party, documents.value, payments.value)
            val file = InvoicePdfGenerator.generatePartyStatementPdf(context, org, party, ledger)
            InvoicePdfGenerator.shareFile(context, file, "application/pdf", "Share ${party.name} Statement")
        }
    }

    fun shareCsv(context: Context, fileName: String, csvContent: String) {
        runCloudAction("CSV export ready") {
            val file = CsvAndBackupManager.writeCsvFile(context, fileName, csvContent)
            InvoicePdfGenerator.shareFile(context, file, "text/csv", "Export $fileName")
        }
    }

    fun computePartyLedgerFor(party: PartyEntity): List<PartyLedgerEntry> =
        repo.computePartyLedger(party, documents.value, payments.value)
}
