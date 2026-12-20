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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.PictureAsPdf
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.GstCalculator
import com.example.core.IndianStates
import com.example.core.Money
import com.example.data.local.OrganizationEntity
import com.example.data.local.PartyEntity
import com.example.data.repository.PartyLedgerEntry
import com.example.ui.components.AmountText
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KhataCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalFinancialColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartiesScreen(
    org: OrganizationEntity,
    parties: List<PartyEntity>,
    ledgerFor: (PartyEntity) -> List<PartyLedgerEntry>,
    onSaveParty: (PartyEntity) -> Unit,
    onShareStatementPdf: (PartyEntity) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val fin = LocalFinancialColors.current
    var roleFilter by remember { mutableStateOf("ALL") }
    var showAdd by remember { mutableStateOf(false) }
    var selectedParty by remember { mutableStateOf<PartyEntity?>(null) }

    val filtered = remember(parties, roleFilter) {
        parties.filter { roleFilter == "ALL" || it.role == roleFilter || it.role == "BOTH" }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Parties & Ledgers") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAdd = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) { Icon(Icons.Outlined.Add, contentDescription = "Add Party") }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ALL" to "All", "CUSTOMER" to "Customers", "SUPPLIER" to "Suppliers").forEach { (k, label) ->
                    FilterChip(selected = roleFilter == k, onClick = { roleFilter = k }, label = { Text(label) })
                }
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (filtered.isEmpty()) {
                    item {
                        EmptyStateCard(
                            Icons.Outlined.PeopleOutline,
                            "No parties added",
                            "Add customers and suppliers with GSTIN, state code, and payment terms.",
                            "Add Party",
                            { showAdd = true },
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { p ->
                        val ledger = remember(p, parties) { ledgerFor(p) }
                        val bal = ledger.lastOrNull()?.runningBalancePaise ?: p.openingBalancePaise
                        KhataCard(onClick = { selectedParty = p }, contentPadding = 14.dp) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(p.name, style = MaterialTheme.typography.titleSmall)
                                        StatusPill(p.role, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(
                                        "${IndianStates.nameFor(p.stateCode)} (${p.stateCode})" + if (p.gstin.isNotBlank()) " • ${p.gstin}" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    AmountText(
                                        kotlin.math.abs(bal), org.currencySymbol, fontSize = 15.sp,
                                        color = when {
                                            bal > 0L -> fin.info
                                            bal < 0L -> fin.warning
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                    Text(
                                        when {
                                            bal > 0L -> "Dr (Receivable)"
                                            bal < 0L -> "Cr (Payable)"
                                            else -> "Settled"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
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

    if (showAdd) {
        PartyEditorDialog(onDismiss = { showAdd = false }, onSave = { onSaveParty(it); showAdd = false })
    }

    selectedParty?.let { party ->
        val entries = remember(party) { ledgerFor(party) }
        AlertDialog(
            onDismissRequest = { selectedParty = null },
            title = { Text("${party.name} Ledger") },
            text = {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (entries.isEmpty()) {
                        Text("No posted transactions yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        entries.takeLast(12).forEach { e ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(e.reference, style = MaterialTheme.typography.labelLarge)
                                    Text("${Money.formatDate(e.dateMillis, "dd MMM")} • ${e.description}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                val isDr = e.debitPaise > 0L
                                Text(
                                    "${if (isDr) "Dr " else "Cr "}${Money.formatInr(if (isDr) e.debitPaise else e.creditPaise, org.currencySymbol)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isDr) fin.info else fin.positive,
                                )
                            }
                            HorizontalDivider()
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(onClick = { onShareStatementPdf(party) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export Statement PDF")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selectedParty = null }) { Text("Close") } },
        )
    }
}

@Composable
private fun PartyEditorDialog(onDismiss: () -> Unit, onSave: (PartyEntity) -> Unit) {
    var name by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("CUSTOMER") }
    var phone by remember { mutableStateOf("") }
    var gstin by remember { mutableStateOf("") }
    var stateCode by remember { mutableStateOf("29") }
    var address by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Party") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name *") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("CUSTOMER", "SUPPLIER", "BOTH").forEach { r ->
                        FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r.lowercase().replaceFirstChar { it.uppercase() }) })
                    }
                }
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true)
                OutlinedTextField(
                    value = gstin,
                    onValueChange = {
                        val up = it.uppercase().take(15)
                        gstin = up
                        err = null
                        if (up.length >= 2 && IndianStates.findByCode(up.take(2)) != null) stateCode = up.take(2)
                    },
                    label = { Text("GSTIN (optional)") },
                    singleLine = true,
                )
                OutlinedTextField(value = stateCode, onValueChange = { stateCode = it.take(2) }, label = { Text("State Code (e.g. 29)") }, singleLine = true)
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Billing Address") }, maxLines = 2)
                err?.let { Text(it, color = LocalFinancialColors.current.danger, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(enabled = name.isNotBlank(), onClick = {
                if (gstin.isNotBlank()) {
                    val v = GstCalculator.validateGstin(gstin)
                    if (!v.isValid) {
                        err = v.error
                        return@Button
                    }
                }
                onSave(
                    PartyEntity(
                        name = name.trim(), role = role, phone = phone.trim(),
                        gstin = gstin.trim().uppercase(), stateCode = stateCode.padStart(2, '0'),
                        billingAddress = address.trim(),
                    ),
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
