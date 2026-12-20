package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.Money
import com.example.data.local.AuditLogEntity
import com.example.data.local.OrganizationEntity
import com.example.ui.components.InfoBanner
import com.example.ui.components.KhataCard
import com.example.ui.components.OpenKhataLogoMark
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.LocalFinancialColors

@Composable
fun MoreHubScreen(
    org: OrganizationEntity,
    userEmail: String,
    isSyncing: Boolean,
    themeMode: AppThemeMode,
    onOpenParties: () -> Unit,
    onOpenPurchases: () -> Unit,
    onOpenPayments: () -> Unit,
    onOpenExpenses: () -> Unit,
    onOpenAccounting: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenGst: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAuditLog: () -> Unit,
    onThemeChange: (AppThemeMode) -> Unit,
    onRefreshCloud: () -> Unit,
    onSignOut: () -> Unit,
) {
    var showSignOutConfirm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                OpenKhataLogoMark(size = 44.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("More Modules", style = MaterialTheme.typography.headlineSmall)
                    Text("${org.name} • Supabase Cloud", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item {
            KhataCard(contentPadding = 14.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Signed-in Account", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(userEmail.ifBlank { org.email.ifBlank { "Authenticated user" } }, style = MaterialTheme.typography.titleSmall)
                    }
                    Icon(Icons.Outlined.CloudDone, contentDescription = "Connected to Supabase", tint = LocalFinancialColors.current.positive)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onRefreshCloud,
                        enabled = !isSyncing,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("more_refresh_cloud_btn"),
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(if (isSyncing) "Syncing…" else "Refresh")
                    }
                    OutlinedButton(
                        onClick = { showSignOutConfirm = true },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("more_signout_btn"),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sign Out")
                    }
                }
            }
        }

        item {
            KhataCard(contentPadding = 12.dp) {
                Text("Appearance", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppThemeMode.entries.forEach { m ->
                        FilterChip(
                            selected = themeMode == m,
                            onClick = { onThemeChange(m) },
                            label = { Text(m.label) },
                            modifier = Modifier.testTag("theme_chip_${m.name.lowercase()}"),
                        )
                    }
                }
            }
        }

        item { MoreRow(Icons.Outlined.PeopleOutline, "Parties & Ledgers", "Customers, suppliers, statements & aging", onOpenParties) }
        item { MoreRow(Icons.Outlined.ShoppingBag, "Purchases & Orders", "Purchase bills, POs & stock inward", onOpenPurchases) }
        item { MoreRow(Icons.Outlined.Payments, "Payments & Receipts", "Cash, UPI, bank & allocation ledger", onOpenPayments) }
        item { MoreRow(Icons.Outlined.Receipt, "Expenses", "Operating expenses with optional GST ITC", onOpenExpenses) }
        item { MoreRow(Icons.Outlined.AccountBalance, "Accounting Engine", "Trial balance, journals & chart of accounts", onOpenAccounting) }
        item { MoreRow(Icons.Outlined.Assessment, "Financial Reports", "Profit & loss, balance sheet & party aging", onOpenReports) }
        item { MoreRow(Icons.Outlined.VerifiedUser, "Indian GST Center", "GSTR-1/3B prep, HSN summary & validator", onOpenGst) }
        item { MoreRow(Icons.Outlined.Settings, "Settings & Cloud Export", "Business profile, CSV exports & account", onOpenSettings) }
        item { MoreRow(Icons.Outlined.History, "Audit Log", "Traceable history of posted operations", onOpenAuditLog) }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showSignOutConfirm) {
        SignOutConfirmDialog(
            onConfirm = {
                showSignOutConfirm = false
                onSignOut()
            },
            onDismiss = { showSignOutConfirm = false },
        )
    }
}

@Composable
private fun MoreRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    KhataCard(onClick = onClick, contentPadding = 14.dp) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsAndBackupScreen(
    org: OrganizationEntity,
    userEmail: String,
    isSyncing: Boolean,
    onUpdateOrg: (OrganizationEntity) -> Unit,
    onExportSalesCsv: () -> Unit,
    onExportProductsCsv: () -> Unit,
    onExportPartiesCsv: () -> Unit,
    onExportExpensesCsv: () -> Unit,
    onRefreshCloud: () -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val fin = LocalFinancialColors.current

    var name by remember(org) { mutableStateOf(org.name) }
    var ownerName by remember(org) { mutableStateOf(org.ownerName) }
    var gstin by remember(org) { mutableStateOf(org.gstin) }
    var upiId by remember(org) { mutableStateOf(org.upiId) }
    var bankName by remember(org) { mutableStateOf(org.bankName) }
    var bankAcc by remember(org) { mutableStateOf(org.bankAccountNo) }
    var bankIfsc by remember(org) { mutableStateOf(org.bankIfsc) }
    var allowNegStock by remember(org) { mutableStateOf(org.allowNegativeStock) }
    var autoRoundOff by remember(org) { mutableStateOf(org.autoRoundOff) }
    var indianGrouping by remember(org) { mutableStateOf(org.indianNumberGrouping) }
    var showSignOutConfirm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings & Cloud Export") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } },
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
                KhataCard(contentPadding = 16.dp) {
                    Text("Organization Profile", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Business Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = ownerName, onValueChange = { ownerName = it }, label = { Text("Owner Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = gstin, onValueChange = { gstin = it.uppercase().take(15) }, label = { Text("GSTIN") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = upiId, onValueChange = { upiId = it }, label = { Text("UPI ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = bankName, onValueChange = { bankName = it }, label = { Text("Bank") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = bankIfsc, onValueChange = { bankIfsc = it.uppercase() }, label = { Text("IFSC") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = bankAcc, onValueChange = { bankAcc = it }, label = { Text("Bank Account No.") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Indian Numbering (Lakhs/Crores)", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = indianGrouping, onCheckedChange = { indianGrouping = it })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Auto Round-Off to Nearest Rupee", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = autoRoundOff, onCheckedChange = { autoRoundOff = it })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Allow Negative Stock Override", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = allowNegStock, onCheckedChange = { allowNegStock = it })
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            onUpdateOrg(
                                org.copy(
                                    name = name.trim().ifBlank { org.name },
                                    ownerName = ownerName.trim(),
                                    gstin = gstin.trim().uppercase(),
                                    upiId = upiId.trim(),
                                    bankName = bankName.trim(),
                                    bankAccountNo = bankAcc.trim(),
                                    bankIfsc = bankIfsc.trim(),
                                    indianNumberGrouping = indianGrouping,
                                    autoRoundOff = autoRoundOff,
                                    allowNegativeStock = allowNegStock,
                                ),
                            )
                        },
                        enabled = !isSyncing,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_save_profile_btn"),
                    ) { Text("Save Profile to Cloud") }
                }
            }

            item {
                KhataCard(contentPadding = 16.dp) {
                    Text("Cloud Storage & Account", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Supabase PostgreSQL is your single source of truth. Business data is isolated per organization using Row Level Security.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Account: ${userEmail.ifBlank { org.email.ifBlank { "Signed in" } }}",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onRefreshCloud,
                            enabled = !isSyncing,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("settings_refresh_cloud_btn"),
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isSyncing) "Syncing…" else "Refresh")
                        }
                        Button(
                            onClick = { showSignOutConfirm = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = fin.dangerContainer,
                                contentColor = fin.danger,
                            ),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("settings_signout_btn"),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sign Out")
                        }
                    }
                }
            }

            item {
                KhataCard(contentPadding = 16.dp) {
                    Text("Open CSV Exports (No Lock-In)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Export live records fetched from Supabase as portable CSV spreadsheets.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onExportSalesCsv, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                            Icon(Icons.Outlined.Download, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Export Sales & Documents CSV")
                        }
                        OutlinedButton(onClick = onExportProductsCsv, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                            Icon(Icons.Outlined.Download, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Export Products & Stock CSV")
                        }
                        OutlinedButton(onClick = onExportPartiesCsv, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                            Icon(Icons.Outlined.Download, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Export Parties Directory CSV")
                        }
                        OutlinedButton(onClick = onExportExpensesCsv, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                            Icon(Icons.Outlined.Download, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Export Expenses CSV")
                        }
                    }
                }
            }

            item {
                InfoBanner(
                    icon = Icons.Outlined.Info,
                    text = "OpenKhata connects directly to your Supabase project with encrypted session storage and live cloud writes. Local offline database backup/restore has been removed.",
                    containerColor = fin.positiveContainer,
                    contentColor = fin.positive,
                )
            }
        }
    }

    if (showSignOutConfirm) {
        SignOutConfirmDialog(
            onConfirm = {
                showSignOutConfirm = false
                onSignOut()
            },
            onDismiss = { showSignOutConfirm = false },
        )
    }
}

@Composable
private fun SignOutConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sign out of OpenKhata?") },
        text = { Text("Your encrypted session will be cleared from this device. Your business data remains safely stored in Supabase.") },
        confirmButton = {
            Button(onClick = onConfirm, modifier = Modifier.testTag("confirm_signout_btn")) {
                Text("Sign Out")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuditLogScreen(
    logs: List<AuditLogEntity>,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Audit Log") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(logs, key = { it.id }) { l ->
                KhataCard(contentPadding = 12.dp) {
                    Text(l.action, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(l.summary, style = MaterialTheme.typography.bodyMedium)
                    Text(Money.formatDate(l.timestampMillis, "dd MMM yyyy • hh:mm a"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
