package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.GstCalculator
import com.example.core.Money
import com.example.data.local.AccountEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.JournalEntryEntity
import com.example.data.local.JournalLineEntity
import com.example.data.local.OrganizationEntity
import com.example.data.local.PaymentEntity
import com.example.data.repository.BalanceSheetReport
import com.example.data.repository.GstComplianceSummary
import com.example.data.repository.PartyAgingRow
import com.example.data.repository.ProfitAndLossReport
import com.example.data.repository.TrialBalanceReport
import com.example.ui.components.AmountText
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InfoBanner
import com.example.ui.components.KhataCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalFinancialColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentsScreen(
    org: OrganizationEntity,
    payments: List<PaymentEntity>,
    onRecordPayment: (direction: String, method: String, amountPaise: Long, partyName: String, ref: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val fin = LocalFinancialColors.current
    var showAdd by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Payments & Receipts") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }, containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) {
                Icon(Icons.Outlined.Add, contentDescription = "Record Payment")
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (payments.isEmpty()) {
                item { EmptyStateCard(Icons.Outlined.Payments, "No payments yet", "Recorded customer receipts and supplier payouts appear here.") }
            } else {
                items(payments, key = { it.id }) { p ->
                    val isIn = p.direction == "RECEIVED"
                    KhataCard(contentPadding = 14.dp) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(p.receiptNumber, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    StatusPill(p.method, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(p.partyName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${p.direction} • ${Money.formatDate(p.dateMillis)}" + if (p.reference.isNotBlank()) " • Ref: ${p.reference}" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            AmountText(
                                paise = if (isIn) p.amountPaise else -p.amountPaise,
                                symbol = org.currencySymbol,
                                color = if (isIn) fin.positive else fin.warning,
                                fontSize = 15.sp,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var dir by remember { mutableStateOf("RECEIVED") }
        var partyName by remember { mutableStateOf("") }
        var amount by remember { mutableStateOf("") }
        var method by remember { mutableStateOf("UPI") }
        var ref by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Record Unallocated Payment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("RECEIVED" to "In", "MADE" to "Out", "REFUND" to "Refund").forEach { (k, label) ->
                            FilterChip(selected = dir == k, onClick = { dir = k }, label = { Text(label) })
                        }
                    }
                    OutlinedTextField(value = partyName, onValueChange = { partyName = it }, label = { Text("Party Name") }, singleLine = true)
                    OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount (${org.currencySymbol})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("UPI", "CASH", "BANK_TRANSFER", "CARD").forEach { m ->
                            FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m.replace('_', ' ')) })
                        }
                    }
                    OutlinedTextField(value = ref, onValueChange = { ref = it }, label = { Text("Reference / UTR") }, singleLine = true)
                }
            },
            confirmButton = {
                val paise = Money.parseRupeesToPaise(amount) ?: 0L
                Button(enabled = paise > 0L, onClick = {
                    onRecordPayment(dir, method, paise, partyName.ifBlank { "Walk-in" }, ref)
                    showAdd = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpensesScreen(
    org: OrganizationEntity,
    expenses: List<ExpenseEntity>,
    onAddExpense: (category: String, desc: String, basePaise: Long, taxPaise: Long, method: String, ref: String) -> Unit,
    onExportCsv: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val fin = LocalFinancialColors.current
    var showAdd by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Expenses") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } },
                actions = {
                    IconButton(onClick = onExportCsv) { Icon(Icons.Outlined.Download, "Export CSV") }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }, containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) {
                Icon(Icons.Outlined.Add, contentDescription = "Add Expense")
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                KhataCard(contentPadding = 14.dp) {
                    Text("Total Recorded Expenses", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    AmountText(expenses.sumOf { it.totalAmountPaise }, org.currencySymbol, fontSize = 22.sp, color = fin.danger)
                }
            }
            if (expenses.isEmpty()) {
                item { EmptyStateCard(Icons.Outlined.Receipt, "No expenses yet", "Log rent, utilities, salaries, transport, or misc expenses with optional GST ITC.") }
            } else {
                items(expenses, key = { it.id }) { e ->
                    KhataCard(contentPadding = 14.dp) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(e.expenseNumber, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    StatusPill(e.category, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(e.description, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${e.paymentMethod} • ${Money.formatDate(e.dateMillis)}" +
                                        if (e.taxPaise > 0L) " • ITC ${Money.formatInr(e.taxPaise, org.currencySymbol)}" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            AmountText(e.totalAmountPaise, org.currencySymbol, fontSize = 15.sp, color = fin.danger)
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var cat by remember { mutableStateOf("Rent") }
        var desc by remember { mutableStateOf("") }
        var base by remember { mutableStateOf("") }
        var tax by remember { mutableStateOf("0") }
        var method by remember { mutableStateOf("BANK_TRANSFER") }
        var ref by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Record Expense") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Rent", "Utilities", "Salaries", "Travel", "Transport", "Misc").forEach { c ->
                            FilterChip(selected = cat == c, onClick = { cat = c }, label = { Text(c) })
                        }
                    }
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description *") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = base, onValueChange = { base = it }, label = { Text("Amount (${org.currencySymbol})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = tax, onValueChange = { tax = it }, label = { Text("GST/ITC") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("CASH", "UPI", "BANK_TRANSFER", "CARD").forEach { m ->
                            FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m.replace('_', ' ')) })
                        }
                    }
                    OutlinedTextField(value = ref, onValueChange = { ref = it }, label = { Text("Reference (optional)") }, singleLine = true)
                }
            },
            confirmButton = {
                val basePaise = Money.parseRupeesToPaise(base) ?: 0L
                val taxPaise = Money.parseRupeesToPaise(tax) ?: 0L
                Button(enabled = desc.isNotBlank() && basePaise > 0L, onClick = {
                    onAddExpense(cat, desc, basePaise, taxPaise, method, ref)
                    showAdd = false
                }) { Text("Post Expense") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountingScreen(
    org: OrganizationEntity,
    accounts: List<AccountEntity>,
    entries: List<JournalEntryEntity>,
    trialBalance: TrialBalanceReport,
    loadLines: suspend (Long) -> List<JournalLineEntity>,
    onReverseEntry: (Long) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val fin = LocalFinancialColors.current
    var tab by remember { mutableStateOf("TRIAL") } // TRIAL, JOURNALS, ACCOUNTS
    var selectedEntry by remember { mutableStateOf<JournalEntryEntity?>(null) }
    var selectedLines by remember { mutableStateOf<List<JournalLineEntity>>(emptyList()) }

    LaunchedEffect(selectedEntry?.id) {
        selectedLines = selectedEntry?.let { loadLines(it.id) }.orEmpty()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Double-Entry Accounting") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("TRIAL" to "Trial Balance", "JOURNALS" to "Journal Entries", "ACCOUNTS" to "Chart of A/Cs").forEach { (k, label) ->
                    FilterChip(selected = tab == k, onClick = { tab = k }, label = { Text(label) })
                }
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (tab) {
                    "TRIAL" -> {
                        item {
                            InfoBanner(
                                icon = if (trialBalance.isBalanced) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                                text = if (trialBalance.isBalanced)
                                    "Books are BALANCED: Total Debits (${Money.formatInr(trialBalance.totalDebitPaise, org.currencySymbol)}) = Total Credits (${Money.formatInr(trialBalance.totalCreditPaise, org.currencySymbol)})"
                                else
                                    "Books OUT OF BALANCE: Dr ${Money.formatInr(trialBalance.totalDebitPaise, org.currencySymbol)} vs Cr ${Money.formatInr(trialBalance.totalCreditPaise, org.currencySymbol)}",
                                containerColor = if (trialBalance.isBalanced) fin.positiveContainer else fin.dangerContainer,
                                contentColor = if (trialBalance.isBalanced) fin.positive else fin.danger,
                            )
                        }
                        if (trialBalance.rows.isEmpty()) {
                            item { EmptyStateCard(Icons.Outlined.AccountBalance, "No posted entries yet", "Every finalized invoice, payment, and expense posts balanced double-entry lines.") }
                        } else {
                            items(trialBalance.rows, key = { it.accountCode }) { row ->
                                KhataCard(contentPadding = 12.dp) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${row.accountCode} • ${row.accountName}", style = MaterialTheme.typography.titleSmall)
                                            Text(row.accountType, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            if (row.netDebitPaise > 0L) {
                                                Text("Dr ${Money.formatInr(row.netDebitPaise, org.currencySymbol)}", style = MaterialTheme.typography.labelLarge, color = fin.info)
                                            }
                                            if (row.netCreditPaise > 0L) {
                                                Text("Cr ${Money.formatInr(row.netCreditPaise, org.currencySymbol)}", style = MaterialTheme.typography.labelLarge, color = fin.positive)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    "JOURNALS" -> {
                        items(entries, key = { it.id }) { e ->
                            KhataCard(onClick = { selectedEntry = e }, contentPadding = 14.dp) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(e.entryNumber, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                            if (e.reversedByEntryId != null) {
                                                StatusPill("REVERSED", fin.dangerContainer, fin.danger)
                                            } else if (e.totalDebitPaise == e.totalCreditPaise) {
                                                StatusPill("Dr=Cr", fin.positiveContainer, fin.positive)
                                            }
                                        }
                                        Text(e.description, style = MaterialTheme.typography.titleSmall)
                                        Text("${e.referenceType} • ${Money.formatDate(e.dateMillis)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    AmountText(e.totalDebitPaise, org.currencySymbol, fontSize = 14.sp)
                                }
                            }
                        }
                    }
                    "ACCOUNTS" -> {
                        items(accounts, key = { it.code }) { acc ->
                            KhataCard(contentPadding = 12.dp) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column {
                                        Text("${acc.code} — ${acc.name}", style = MaterialTheme.typography.titleSmall)
                                        Text(if (acc.isSystem) "System Account" else "Custom Account", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    StatusPill(acc.type, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedEntry?.let { entry ->
        AlertDialog(
            onDismissRequest = { selectedEntry = null },
            title = { Text(entry.entryNumber) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(entry.description, style = MaterialTheme.typography.bodyMedium)
                    HorizontalDivider()
                    selectedLines.forEach { jl ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${jl.accountCode} ${jl.accountName}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Text(
                                if (jl.debitPaise > 0L) "Dr ${Money.formatInr(jl.debitPaise, org.currencySymbol)}"
                                else "Cr ${Money.formatInr(jl.creditPaise, org.currencySymbol)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (jl.debitPaise > 0L) fin.info else fin.positive,
                            )
                        }
                    }
                    if (entry.reversedByEntryId == null && entry.referenceType != "REVERSAL") {
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(onClick = { onReverseEntry(entry.id); selectedEntry = null }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Outlined.Undo, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Create Reversing Entry")
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selectedEntry = null }) { Text("Close") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    org: OrganizationEntity,
    pnl: ProfitAndLossReport,
    balanceSheet: BalanceSheetReport,
    aging: List<PartyAgingRow>,
    onExportSalesCsv: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val fin = LocalFinancialColors.current
    var tab by remember { mutableStateOf("PNL") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Financial Reports") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } },
                actions = { IconButton(onClick = onExportSalesCsv) { Icon(Icons.Outlined.Download, "Export Sales CSV") } },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("PNL" to "Profit & Loss", "BS" to "Balance Sheet", "AGING" to "Party Aging").forEach { (k, label) ->
                    FilterChip(selected = tab == k, onClick = { tab = k }, label = { Text(label) })
                }
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (tab) {
                    "PNL" -> {
                        item {
                            KhataCard(contentPadding = 16.dp) {
                                Text("Profit & Loss Statement", style = MaterialTheme.typography.titleMedium)
                                Text("Derived from double-entry income & expense accounts", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                                ReportRow("Sales Revenue", pnl.salesRevenuePaise, org.currencySymbol)
                                ReportRow("Shipping & Charges Income", pnl.shippingIncomePaise, org.currencySymbol)
                                if (pnl.salesReturnsPaise > 0L) ReportRow("Less: Sales Returns", -pnl.salesReturnsPaise, org.currencySymbol)
                                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                                ReportRow("Net Revenue", pnl.netRevenuePaise, org.currencySymbol, bold = true)
                                ReportRow("Less: Cost of Goods Sold (COGS)", -pnl.cogsPaise, org.currencySymbol)
                                ReportRow("Gross Profit", pnl.grossProfitPaise, org.currencySymbol, bold = true, valueColor = fin.positive)
                                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                                pnl.operatingExpensesByCategory.forEach { (cat, amt) ->
                                    ReportRow(cat, amt, org.currencySymbol)
                                }
                                ReportRow("Total Operating Expenses", pnl.totalExpensesPaise, org.currencySymbol, bold = true)
                                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                                ReportRow(
                                    "Estimated Net Profit",
                                    pnl.estimatedNetProfitPaise,
                                    org.currencySymbol,
                                    bold = true,
                                    valueColor = if (pnl.estimatedNetProfitPaise >= 0L) fin.positive else fin.danger,
                                )
                            }
                        }
                    }
                    "BS" -> {
                        item {
                            InfoBanner(
                                icon = if (balanceSheet.isBalanced) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                                text = if (balanceSheet.isBalanced) "Balance Sheet Reconciled: Assets = Liabilities + Equity"
                                else "Imbalance detected — verify journals.",
                                containerColor = if (balanceSheet.isBalanced) fin.positiveContainer else fin.dangerContainer,
                                contentColor = if (balanceSheet.isBalanced) fin.positive else fin.danger,
                            )
                        }
                        item {
                            KhataCard(contentPadding = 16.dp) {
                                Text("Assets", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.height(6.dp))
                                ReportRow("Cash in Hand", balanceSheet.cashInHandPaise, org.currencySymbol)
                                ReportRow("Bank Balance", balanceSheet.bankBalancePaise, org.currencySymbol)
                                ReportRow("Accounts Receivable", balanceSheet.accountsReceivablePaise, org.currencySymbol)
                                ReportRow("Inventory Asset (Wtd Avg Cost)", balanceSheet.inventoryAssetPaise, org.currencySymbol)
                                ReportRow("GST Input Tax Credit", balanceSheet.gstInputCreditPaise, org.currencySymbol)
                                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                                ReportRow("Total Assets", balanceSheet.totalAssetsPaise, org.currencySymbol, bold = true)
                            }
                        }
                        item {
                            KhataCard(contentPadding = 16.dp) {
                                Text("Liabilities & Equity", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.height(6.dp))
                                ReportRow("Accounts Payable", balanceSheet.accountsPayablePaise, org.currencySymbol)
                                ReportRow("GST Output Tax Payable", balanceSheet.gstOutputPayablePaise, org.currencySymbol)
                                ReportRow("Total Liabilities", balanceSheet.totalLiabilitiesPaise, org.currencySymbol, bold = true)
                                Spacer(Modifier.height(6.dp))
                                ReportRow("Owner's Equity & Retained Earnings", balanceSheet.equityAndRetainedPaise, org.currencySymbol)
                                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                                ReportRow("Total Liabilities + Equity", balanceSheet.totalLiabilitiesAndEquityPaise, org.currencySymbol, bold = true)
                            }
                        }
                    }
                    "AGING" -> {
                        if (aging.isEmpty()) {
                            item { EmptyStateCard(Icons.Outlined.CheckCircle, "No overdue balances", "All customer and supplier invoices are settled.") }
                        } else {
                            items(aging, key = { it.partyId }) { row ->
                                KhataCard(contentPadding = 14.dp) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${row.partyName} (${row.role})", style = MaterialTheme.typography.titleSmall)
                                        AmountText(row.totalOutstandingPaise, org.currencySymbol, fontSize = 15.sp, color = fin.warning)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        "0-30d: ${Money.formatCompactInr(row.bucket0To30Paise, org.currencySymbol)}  •  " +
                                            "31-60d: ${Money.formatCompactInr(row.bucket31To60Paise, org.currencySymbol)}  •  " +
                                            "61-90d: ${Money.formatCompactInr(row.bucket61To90Paise, org.currencySymbol)}  •  " +
                                            "90+d: ${Money.formatCompactInr(row.bucket90PlusPaise, org.currencySymbol)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportRow(
    label: String,
    paise: Long,
    symbol: String,
    bold: Boolean = false,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        AmountText(paise, symbol, fontSize = if (bold) 15.sp else 14.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium, color = valueColor)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GstCenterScreen(
    org: OrganizationEntity,
    gst: GstComplianceSummary,
    onExportSalesCsv: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val fin = LocalFinancialColors.current
    var testGstin by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Indian GST Center") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } },
                actions = { IconButton(onClick = onExportSalesCsv) { Icon(Icons.Outlined.Download, "Export GST Register") } },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                InfoBanner(
                    icon = Icons.Outlined.Info,
                    text = "Preparation & summary only. OpenKhata does not claim government portal filing, IRN, or e-way bill generation. Review with a qualified Indian tax professional before filing.",
                    containerColor = fin.warningContainer,
                    contentColor = fin.warning,
                )
            }

            item {
                KhataCard(contentPadding = 16.dp) {
                    Text("GSTR-3B Preparation Summary", style = MaterialTheme.typography.titleMedium)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    ReportRow("Output Taxable Value", gst.outputTaxablePaise, org.currencySymbol)
                    ReportRow("Output CGST", gst.outputCgstPaise, org.currencySymbol)
                    ReportRow("Output SGST", gst.outputSgstPaise, org.currencySymbol)
                    ReportRow("Output IGST", gst.outputIgstPaise, org.currencySymbol)
                    ReportRow("Total Output Tax", gst.outputTotalTaxPaise, org.currencySymbol, bold = true)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    ReportRow("Eligible Input Tax Credit (Purchases)", gst.inputTotalItcPaise, org.currencySymbol, valueColor = fin.positive)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    ReportRow(
                        "Net GST Payable / (Credit)",
                        gst.netPayableTaxPaise,
                        org.currencySymbol,
                        bold = true,
                        valueColor = if (gst.netPayableTaxPaise > 0L) fin.warning else fin.positive,
                    )
                }
            }

            item {
                KhataCard(contentPadding = 16.dp) {
                    Text("GSTR-1 Breakdown", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("B2B Invoices (with GSTIN)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${gst.b2bInvoices.size}", style = MaterialTheme.typography.headlineSmall)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("B2C Invoices (Unregistered)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${gst.b2cInvoices.size}", style = MaterialTheme.typography.headlineSmall)
                        }
                    }
                }
            }

            if (gst.hsnSummary.isNotEmpty()) {
                item { Text("HSN / SAC Summary", style = MaterialTheme.typography.titleMedium) }
                items(gst.hsnSummary, key = { it.hsnSac }) { h ->
                    KhataCard(contentPadding = 12.dp) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("HSN ${h.hsnSac}", style = MaterialTheme.typography.titleSmall)
                                Text("Qty ${Money.qtyMilliToString(h.totalQtyMilli)} • Taxable ${Money.formatInr(h.taxablePaise, org.currencySymbol)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Tax", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                AmountText(h.totalTaxPaise, org.currencySymbol, fontSize = 14.sp)
                            }
                        }
                    }
                }
            }

            item {
                KhataCard(contentPadding = 16.dp) {
                    Text("GSTIN Format Validator", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = testGstin,
                        onValueChange = { testGstin = it.uppercase().take(15) },
                        label = { Text("Enter 15-char GSTIN") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("gst_validator_input"),
                    )
                    if (testGstin.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        val res = GstCalculator.validateGstin(testGstin)
                        Text(
                            if (res.isValid) "Valid GSTIN • ${res.stateName} (${res.stateCode}) • PAN: ${res.pan}"
                            else res.error ?: "Invalid",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (res.isValid) fin.positive else fin.danger,
                        )
                    }
                }
            }
        }
    }
}
