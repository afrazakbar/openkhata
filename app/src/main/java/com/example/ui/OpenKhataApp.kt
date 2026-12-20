package com.example.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.repository.DocTypes
import com.example.data.supabase.AuthState
import com.example.export.CsvAndBackupManager
import com.example.ui.screens.AccountingScreen
import com.example.ui.screens.AuditLogScreen
import com.example.ui.screens.CloudConnectionErrorScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DocTab
import com.example.ui.screens.DocumentBuilderScreen
import com.example.ui.screens.DocumentDetailScreen
import com.example.ui.screens.EmailVerificationScreen
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.ForgotPasswordScreen
import com.example.ui.screens.GstCenterScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.MoreHubScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PartiesScreen
import com.example.ui.screens.PaymentsScreen
import com.example.ui.screens.PosScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.ResetPasswordScreen
import com.example.ui.screens.SalesAndDocumentsScreen
import com.example.ui.screens.SessionCheckingSplash
import com.example.ui.screens.SettingsAndBackupScreen
import com.example.ui.screens.SignInScreen
import com.example.ui.screens.SignUpScreen

enum class TopDestination(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    DASHBOARD("Dashboard", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    SALES("Sales", Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong),
    POS("POS", Icons.Filled.PointOfSale, Icons.Outlined.PointOfSale),
    INVENTORY("Items", Icons.Filled.Inventory2, Icons.Outlined.Inventory2),
    MORE("More", Icons.Filled.MoreHoriz, Icons.Outlined.MoreHoriz),
}

private enum class AuthSubScreen {
    SIGN_IN,
    SIGN_UP,
    FORGOT_PASSWORD,
}

sealed interface AppRoute {
    data class Top(val dest: TopDestination, val docTab: DocTab = DocTab.INVOICES) : AppRoute
    data class DocumentBuilder(val docType: String) : AppRoute
    data class DocumentDetail(val docId: Long) : AppRoute
    data object Parties : AppRoute
    data object Payments : AppRoute
    data object Expenses : AppRoute
    data object Accounting : AppRoute
    data object Reports : AppRoute
    data object GstCenter : AppRoute
    data object Settings : AppRoute
    data object AuditLog : AppRoute
}

@Composable
fun OpenKhataApp(vm: OpenKhataViewModel) {
    val authState by vm.authState.collectAsStateWithLifecycle()
    val authLoading by vm.authLoading.collectAsStateWithLifecycle()
    val authError by vm.authError.collectAsStateWithLifecycle()
    val authBanner by vm.authBanner.collectAsStateWithLifecycle()
    val isCheckingBusiness by vm.isCheckingBusiness.collectAsStateWithLifecycle()
    val isSyncing by vm.isSyncing.collectAsStateWithLifecycle()
    val cloudError by vm.cloudError.collectAsStateWithLifecycle()
    val org by vm.organization.collectAsStateWithLifecycle()

    var authSubScreen by remember { mutableStateOf(AuthSubScreen.SIGN_IN) }

    when (val state = authState) {
        is AuthState.CheckingSession -> {
            SessionCheckingSplash()
            return
        }
        is AuthState.Unauthenticated -> {
            when (authSubScreen) {
                AuthSubScreen.SIGN_IN -> SignInScreen(
                    isLoading = authLoading,
                    authError = authError,
                    bannerMessage = authBanner,
                    onClearMessages = vm::clearAuthMessages,
                    onSignIn = vm::signIn,
                    onNavigateToSignUp = { authSubScreen = AuthSubScreen.SIGN_UP },
                    onNavigateToForgotPassword = { authSubScreen = AuthSubScreen.FORGOT_PASSWORD },
                )
                AuthSubScreen.SIGN_UP -> SignUpScreen(
                    isLoading = authLoading,
                    authError = authError,
                    onClearMessages = vm::clearAuthMessages,
                    onSignUp = vm::signUp,
                    onNavigateToSignIn = { authSubScreen = AuthSubScreen.SIGN_IN },
                )
                AuthSubScreen.FORGOT_PASSWORD -> ForgotPasswordScreen(
                    isLoading = authLoading,
                    authError = authError,
                    bannerMessage = authBanner,
                    onClearMessages = vm::clearAuthMessages,
                    onSendReset = vm::sendPasswordReset,
                    onBackToSignIn = { authSubScreen = AuthSubScreen.SIGN_IN },
                )
            }
            return
        }
        is AuthState.AwaitingEmailConfirmation -> {
            EmailVerificationScreen(
                email = state.email,
                isLoading = authLoading,
                authError = authError,
                bannerMessage = authBanner,
                onResendEmail = { vm.resendVerification(state.email) },
                onBackToSignIn = {
                    authSubScreen = AuthSubScreen.SIGN_IN
                    vm.returnToSignIn()
                },
            )
            return
        }
        is AuthState.PasswordRecovery -> {
            ResetPasswordScreen(
                isLoading = authLoading,
                authError = authError,
                onClearMessages = vm::clearAuthMessages,
                onUpdatePassword = { newPass ->
                    authSubScreen = AuthSubScreen.SIGN_IN
                    vm.completePasswordReset(state.recoveryAccessToken, newPass)
                },
                onCancel = {
                    authSubScreen = AuthSubScreen.SIGN_IN
                    vm.returnToSignIn()
                },
            )
            return
        }
        is AuthState.Authenticated -> {
            val session = state.session
            if (isCheckingBusiness && org == null) {
                SessionCheckingSplash()
                return
            }
            if (org == null && cloudError != null) {
                CloudConnectionErrorScreen(
                    errorMessage = cloudError!!,
                    userEmail = session.email,
                    isRetrying = isCheckingBusiness,
                    onRetry = vm::retryLoadBusiness,
                    onSignOut = {
                        authSubScreen = AuthSubScreen.SIGN_IN
                        vm.signOut()
                    },
                )
                return
            }
            val currentOrg = org
            if (currentOrg == null) {
                OnboardingScreen(
                    initialOwnerName = session.fullName,
                    initialEmail = session.email,
                    isSubmitting = isSyncing,
                    serverError = cloudError,
                    onSetupOrganization = { vm.createBusinessWithOwner(it) },
                    onSignOut = {
                        authSubScreen = AuthSubScreen.SIGN_IN
                        vm.signOut()
                    },
                )
                return
            }

            AuthenticatedOpenKhataShell(
                vm = vm,
                currentOrg = currentOrg,
                userEmail = session.email,
                isSyncing = isSyncing,
                cloudError = cloudError,
                onSignOut = {
                    authSubScreen = AuthSubScreen.SIGN_IN
                    vm.signOut()
                },
            )
        }
    }
}

@Composable
private fun AuthenticatedOpenKhataShell(
    vm: OpenKhataViewModel,
    currentOrg: com.example.data.local.OrganizationEntity,
    userEmail: String,
    isSyncing: Boolean,
    cloudError: String?,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val themeMode by vm.themeMode.collectAsStateWithLifecycle()
    val period by vm.dashboardPeriod.collectAsStateWithLifecycle()
    val metrics by vm.dashboardMetrics.collectAsStateWithLifecycle()
    val documents by vm.documents.collectAsStateWithLifecycle()
    val parties by vm.parties.collectAsStateWithLifecycle()
    val products by vm.products.collectAsStateWithLifecycle()
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val payments by vm.payments.collectAsStateWithLifecycle()
    val expenses by vm.expenses.collectAsStateWithLifecycle()
    val movements by vm.inventoryMovements.collectAsStateWithLifecycle()
    val journalEntries by vm.journalEntries.collectAsStateWithLifecycle()
    val trialBalance by vm.trialBalance.collectAsStateWithLifecycle()
    val pnl by vm.profitAndLoss.collectAsStateWithLifecycle()
    val balanceSheet by vm.balanceSheet.collectAsStateWithLifecycle()
    val gstSummary by vm.gstSummary.collectAsStateWithLifecycle()
    val invValuation by vm.inventoryValuation.collectAsStateWithLifecycle()
    val partyAging by vm.partyAging.collectAsStateWithLifecycle()
    val drawerSessions by vm.drawerSessions.collectAsStateWithLifecycle()
    val auditLogs by vm.auditLogs.collectAsStateWithLifecycle()
    val posCart by vm.posCart.collectAsStateWithLifecycle()
    val posPartyId by vm.posPartyId.collectAsStateWithLifecycle()
    val heldSales by vm.heldSales.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var route by remember { mutableStateOf<AppRoute>(AppRoute.Top(TopDestination.DASHBOARD)) }

    LaunchedEffect(Unit) {
        vm.toasts.collect { toast ->
            val msg = when (toast) {
                is UiToast.Success -> toast.message
                is UiToast.Error -> toast.message
            }
            snackbarHostState.showSnackbar(msg)
        }
    }

    val isTopLevel = route is AppRoute.Top
    val activeDest = (route as? AppRoute.Top)?.dest ?: TopDestination.MORE

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = if (isTopLevel) WindowInsets.safeDrawing else WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (isTopLevel && !useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        TopDestination.entries.forEach { dest ->
                            val selected = activeDest == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { route = AppRoute.Top(dest) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("nav_${dest.name.lowercase()}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (isTopLevel && useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        TopDestination.entries.forEach { dest ->
                            val selected = activeDest == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { route = AppRoute.Top(dest) },
                                icon = {
                                    Icon(
                                        if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                    )
                                },
                                label = { Text(dest.label) },
                            )
                        }
                    }
                }

                when (val r = route) {
                    is AppRoute.Top -> when (r.dest) {
                        TopDestination.DASHBOARD -> DashboardScreen(
                            org = currentOrg,
                            metrics = metrics,
                            period = period,
                            recentDocs = documents,
                            onSelectPeriod = vm::setDashboardPeriod,
                            onNewInvoice = { route = AppRoute.DocumentBuilder(DocTypes.TAX_INVOICE) },
                            onOpenPos = { route = AppRoute.Top(TopDestination.POS) },
                            onOpenSales = { route = AppRoute.Top(TopDestination.SALES, DocTab.INVOICES) },
                            onOpenPurchases = { route = AppRoute.Top(TopDestination.SALES, DocTab.PURCHASES) },
                            onOpenInventory = { route = AppRoute.Top(TopDestination.INVENTORY) },
                            onOpenExpenses = { route = AppRoute.Expenses },
                            onOpenReports = { route = AppRoute.Reports },
                            onOpenAccounting = { route = AppRoute.Accounting },
                            onOpenDocument = { id -> route = AppRoute.DocumentDetail(id) },
                            isSyncing = isSyncing,
                            cloudError = cloudError,
                            onRefresh = vm::refreshData,
                        )
                        TopDestination.SALES -> SalesAndDocumentsScreen(
                            initialTab = r.docTab,
                            documents = documents,
                            symbol = currentOrg.currencySymbol,
                            onCreateNew = { type -> route = AppRoute.DocumentBuilder(type) },
                            onOpenDocument = { id -> route = AppRoute.DocumentDetail(id) },
                        )
                        TopDestination.POS -> PosScreen(
                            org = currentOrg,
                            products = products,
                            parties = parties,
                            cart = posCart,
                            selectedPartyId = posPartyId,
                            heldSales = heldSales,
                            drawerSessions = drawerSessions,
                            onAddToCart = vm::addToPosCart,
                            onUpdateQty = vm::updatePosQty,
                            onClearCart = vm::clearPosCart,
                            onHoldSale = vm::holdCurrentPosSale,
                            onResumeHeld = vm::resumeHeldSale,
                            onCompleteSale = vm::completePosSale,
                            onOpenDrawer = vm::openDrawer,
                            onCloseDrawer = vm::closeDrawer,
                            onOpenDocument = { id -> route = AppRoute.DocumentDetail(id) },
                        )
                        TopDestination.INVENTORY -> InventoryScreen(
                            org = currentOrg,
                            products = products,
                            valuation = invValuation,
                            movements = movements,
                            onSaveProduct = { p, openQty -> vm.saveProduct(p, openQty) },
                            onAdjustStock = { id, delta, reason, dmg -> vm.adjustStock(id, delta, reason, dmg) },
                        )
                        TopDestination.MORE -> MoreHubScreen(
                            org = currentOrg,
                            userEmail = userEmail,
                            isSyncing = isSyncing,
                            themeMode = themeMode,
                            onOpenParties = { route = AppRoute.Parties },
                            onOpenPurchases = { route = AppRoute.Top(TopDestination.SALES, DocTab.PURCHASES) },
                            onOpenPayments = { route = AppRoute.Payments },
                            onOpenExpenses = { route = AppRoute.Expenses },
                            onOpenAccounting = { route = AppRoute.Accounting },
                            onOpenReports = { route = AppRoute.Reports },
                            onOpenGst = { route = AppRoute.GstCenter },
                            onOpenSettings = { route = AppRoute.Settings },
                            onOpenAuditLog = { route = AppRoute.AuditLog },
                            onThemeChange = vm::updateThemeMode,
                            onRefreshCloud = vm::refreshData,
                            onSignOut = onSignOut,
                        )
                    }
                    is AppRoute.DocumentBuilder -> DocumentBuilderScreen(
                        initialDocType = r.docType,
                        org = currentOrg,
                        parties = parties,
                        products = products,
                        onBack = { route = AppRoute.Top(TopDestination.SALES) },
                        onSaveDocument = { type, partyId, fallback, treatment, lines, discType, discVal, ship, notes, fin ->
                            vm.createDocument(type, partyId, fallback, treatment, lines, discType, discVal, ship, notes, fin) { newId ->
                                route = AppRoute.DocumentDetail(newId)
                            }
                        },
                    )
                    is AppRoute.DocumentDetail -> DocumentDetailScreen(
                        docId = r.docId,
                        org = currentOrg,
                        documents = documents,
                        loadLines = vm.repo::getDocumentLines,
                        onBack = { route = AppRoute.Top(TopDestination.SALES) },
                        onFinalizeDraft = { vm.finalizeDraft(it) },
                        onDeleteDraft = { vm.deleteDraft(it) { route = AppRoute.Top(TopDestination.SALES) } },
                        onConvert = { id, target -> vm.convertDocument(id, target) { newId -> route = AppRoute.DocumentDetail(newId) } },
                        onRecordPayment = { dir, pid, pName, method, amt, dId, ref ->
                            vm.recordPayment(dir, pid, pName, method, amt, dId, ref, "")
                        },
                        onSharePdf = { id, thermal -> vm.shareDocumentPdf(context, id, thermal) },
                    )
                    AppRoute.Parties -> PartiesScreen(
                        org = currentOrg,
                        parties = parties,
                        ledgerFor = vm::computePartyLedgerFor,
                        onSaveParty = { vm.saveParty(it) },
                        onShareStatementPdf = { vm.sharePartyStatementPdf(context, it) },
                        onBack = { route = AppRoute.Top(TopDestination.MORE) },
                    )
                    AppRoute.Payments -> PaymentsScreen(
                        org = currentOrg,
                        payments = payments,
                        onRecordPayment = { dir, method, amt, pName, ref ->
                            vm.recordPayment(dir, null, pName, method, amt, null, ref, "")
                        },
                        onBack = { route = AppRoute.Top(TopDestination.MORE) },
                    )
                    AppRoute.Expenses -> ExpensesScreen(
                        org = currentOrg,
                        expenses = expenses,
                        onAddExpense = { cat, desc, base, tax, method, ref ->
                            vm.recordExpense(cat, desc, base, tax, method, ref, "")
                        },
                        onExportCsv = { vm.shareCsv(context, "expenses.csv", CsvAndBackupManager.exportExpensesCsv(expenses)) },
                        onBack = { route = AppRoute.Top(TopDestination.MORE) },
                    )
                    AppRoute.Accounting -> AccountingScreen(
                        org = currentOrg,
                        accounts = accounts,
                        entries = journalEntries,
                        trialBalance = trialBalance,
                        loadLines = vm.repo::getJournalLines,
                        onReverseEntry = vm::reverseJournalEntry,
                        onBack = { route = AppRoute.Top(TopDestination.MORE) },
                    )
                    AppRoute.Reports -> ReportsScreen(
                        org = currentOrg,
                        pnl = pnl,
                        balanceSheet = balanceSheet,
                        aging = partyAging,
                        onExportSalesCsv = { vm.shareCsv(context, "sales_register.csv", CsvAndBackupManager.exportSalesRegisterCsv(documents)) },
                        onBack = { route = AppRoute.Top(TopDestination.MORE) },
                    )
                    AppRoute.GstCenter -> GstCenterScreen(
                        org = currentOrg,
                        gst = gstSummary,
                        onExportSalesCsv = { vm.shareCsv(context, "gst_register.csv", CsvAndBackupManager.exportSalesRegisterCsv(documents)) },
                        onBack = { route = AppRoute.Top(TopDestination.MORE) },
                    )
                    AppRoute.Settings -> SettingsAndBackupScreen(
                        org = currentOrg,
                        userEmail = userEmail,
                        isSyncing = isSyncing,
                        onUpdateOrg = { vm.updateBusinessProfile(it) },
                        onExportSalesCsv = { vm.shareCsv(context, "sales_register.csv", CsvAndBackupManager.exportSalesRegisterCsv(documents)) },
                        onExportProductsCsv = { vm.shareCsv(context, "products.csv", CsvAndBackupManager.exportProductsCsv(products)) },
                        onExportPartiesCsv = { vm.shareCsv(context, "parties.csv", CsvAndBackupManager.exportPartiesCsv(parties)) },
                        onExportExpensesCsv = { vm.shareCsv(context, "expenses.csv", CsvAndBackupManager.exportExpensesCsv(expenses)) },
                        onRefreshCloud = vm::refreshData,
                        onSignOut = onSignOut,
                        onBack = { route = AppRoute.Top(TopDestination.MORE) },
                    )
                    AppRoute.AuditLog -> AuditLogScreen(
                        logs = auditLogs,
                        onBack = { route = AppRoute.Top(TopDestination.MORE) },
                    )
                }
            }
        }
    }
}
