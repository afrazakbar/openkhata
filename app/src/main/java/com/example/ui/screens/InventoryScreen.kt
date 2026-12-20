package com.example.ui.screens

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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.Money
import com.example.data.local.InventoryMovementEntity
import com.example.data.local.OrganizationEntity
import com.example.data.local.ProductEntity
import com.example.data.repository.InventoryValuationSummary
import com.example.ui.components.AmountText
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KhataCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalFinancialColors

@Composable
fun InventoryScreen(
    org: OrganizationEntity,
    products: List<ProductEntity>,
    valuation: InventoryValuationSummary,
    movements: List<InventoryMovementEntity>,
    onSaveProduct: (ProductEntity, Long) -> Unit,
    onAdjustStock: (Long, Long, String, Boolean) -> Unit,
) {
    val fin = LocalFinancialColors.current
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("ALL") } // ALL, GOODS, SERVICES, LOW, LEDGER
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var adjustTarget by remember { mutableStateOf<ProductEntity?>(null) }

    val filtered = remember(products, search, filter) {
        products.filter { p ->
            val fOk = when (filter) {
                "GOODS" -> !p.isService
                "SERVICES" -> p.isService
                "LOW" -> !p.isService && p.currentStockMilli <= p.reorderThresholdMilli
                else -> true
            }
            val qOk = search.isBlank() ||
                p.name.contains(search, ignoreCase = true) ||
                p.sku.contains(search, ignoreCase = true) ||
                p.barcode.contains(search, ignoreCase = true) ||
                p.hsnSac.contains(search, ignoreCase = true)
            fOk && qOk
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingProduct = null; showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_product_fab"),
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Add product")
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text("Products & Inventory", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(10.dp))
                // Cost-based valuation vs retail estimate clearly separated
                KhataCard(contentPadding = 14.dp) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Cost Valuation (Wtd Avg)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AmountText(valuation.totalCostValuePaise, org.currencySymbol, compact = true, fontSize = 18.sp, color = MaterialTheme.colorScheme.primary)
                        }
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                            Text("Est. Retail Value", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AmountText(valuation.estimatedRetailValuePaise, org.currencySymbol, compact = true, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${valuation.totalItems} stocked items • ${valuation.lowStockCount} low stock (not booking retail price as asset cost)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search name, SKU, barcode, HSN...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("ALL" to "All", "GOODS" to "Goods", "SERVICES" to "Services", "LOW" to "Low Stock", "LEDGER" to "Movements").forEach { (k, label) ->
                        FilterChip(selected = filter == k, onClick = { filter = k }, label = { Text(label) })
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (filter == "LEDGER") {
                    if (movements.isEmpty()) {
                        item { EmptyStateCard(Icons.Outlined.Inventory2, "No movements yet", "Purchases, sales, and adjustments appear here.") }
                    } else {
                        items(movements, key = { it.id }) { m ->
                            KhataCard(contentPadding = 12.dp) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(m.productName, style = MaterialTheme.typography.titleSmall)
                                        Text("${m.movementType} • ${m.referenceLabel} • ${Money.formatDate(m.dateMillis)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    val positive = m.qtyDeltaMilli >= 0L
                                    Text(
                                        "${if (positive) "+" else ""}${Money.qtyMilliToString(m.qtyDeltaMilli)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (positive) fin.positive else fin.danger,
                                    )
                                }
                            }
                        }
                    }
                } else if (filtered.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.Inventory2,
                            title = "No items found",
                            description = "Tap + to add goods or services with HSN/SAC, GST rate, and opening stock.",
                            actionLabel = "Add Item",
                            onAction = { editingProduct = null; showAddDialog = true },
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { p ->
                        val isLow = !p.isService && p.currentStockMilli <= p.reorderThresholdMilli
                        KhataCard(onClick = { editingProduct = p; showAddDialog = true }, contentPadding = 14.dp) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(p.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "SKU ${p.sku.ifBlank { "-" }} • HSN ${p.hsnSac.ifBlank { "-" }} • GST ${Money.bpsToPercentString(p.taxRateBps)}%",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        if (p.isService) {
                                            StatusPill("Service", fin.infoContainer, fin.info)
                                        } else {
                                            StatusPill(
                                                "${Money.qtyMilliToString(p.currentStockMilli)} ${p.unit}",
                                                if (isLow) fin.warningContainer else MaterialTheme.colorScheme.primaryContainer,
                                                if (isLow) fin.warning else MaterialTheme.colorScheme.onPrimaryContainer,
                                            )
                                        }
                                        Text("Avg Cost ${Money.formatInr(p.avgCostPaise, org.currencySymbol)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    AmountText(p.salesPricePaise, org.currencySymbol, fontSize = 15.sp, color = MaterialTheme.colorScheme.primary)
                                    if (!p.isService) {
                                        IconButton(onClick = { adjustTarget = p }) {
                                            Icon(Icons.Outlined.Tune, contentDescription = "Adjust stock")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        ProductEditorDialog(
            initial = editingProduct,
            symbol = org.currencySymbol,
            onDismiss = { showAddDialog = false },
            onSave = { prod, openQty ->
                onSaveProduct(prod, openQty)
                showAddDialog = false
            },
        )
    }

    adjustTarget?.let { p ->
        var deltaStr by remember { mutableStateOf("") }
        var reason by remember { mutableStateOf("Stock count reconciliation") }
        var isDamage by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { adjustTarget = null },
            title = { Text("Adjust Stock — ${p.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Current: ${Money.qtyMilliToString(p.currentStockMilli)} ${p.unit}", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = deltaStr,
                        onValueChange = { deltaStr = it },
                        label = { Text("Quantity (+/-) e.g. 5 or -2") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                    )
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Damaged / Write-Off")
                        Switch(checked = isDamage, onCheckedChange = { isDamage = it })
                    }
                }
            },
            confirmButton = {
                val parsed = Money.parseQtyToMilli(deltaStr) ?: 0L
                Button(enabled = parsed != 0L, onClick = {
                    val signed = if (isDamage && parsed > 0L) -parsed else parsed
                    onAdjustStock(p.id, signed, reason, isDamage)
                    adjustTarget = null
                }) { Text("Apply Adjustment") }
            },
            dismissButton = { TextButton(onClick = { adjustTarget = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ProductEditorDialog(
    initial: ProductEntity?,
    symbol: String,
    onDismiss: () -> Unit,
    onSave: (ProductEntity, Long) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var sku by remember { mutableStateOf(initial?.sku.orEmpty()) }
    var barcode by remember { mutableStateOf(initial?.barcode.orEmpty()) }
    var hsn by remember { mutableStateOf(initial?.hsnSac.orEmpty()) }
    var category by remember { mutableStateOf(initial?.category ?: "General") }
    var unit by remember { mutableStateOf(initial?.unit ?: "PCS") }
    var purchasePrice by remember { mutableStateOf(initial?.let { Money.paiseToPlainRupees(it.purchasePricePaise) }.orEmpty()) }
    var salesPrice by remember { mutableStateOf(initial?.let { Money.paiseToPlainRupees(it.salesPricePaise) }.orEmpty()) }
    var gstRate by remember { mutableStateOf(initial?.let { Money.bpsToPercentString(it.taxRateBps) } ?: "18") }
    var openingStock by remember { mutableStateOf("0") }
    var isService by remember { mutableStateOf(initial?.isService ?: false) }
    var taxInclusive by remember { mutableStateOf(initial?.taxInclusive ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Item / Service" else "Edit Item") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = sku, onValueChange = { sku = it }, label = { Text("SKU") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = hsn, onValueChange = { hsn = it }, label = { Text("HSN/SAC") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = barcode, onValueChange = { barcode = it }, label = { Text("Barcode") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit") }, singleLine = true, modifier = Modifier.width(86.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = purchasePrice, onValueChange = { purchasePrice = it }, label = { Text("Buy ($symbol)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = salesPrice, onValueChange = { salesPrice = it }, label = { Text("Sell ($symbol)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = gstRate, onValueChange = { gstRate = it }, label = { Text("GST %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    if (initial == null && !isService) {
                        OutlinedTextField(value = openingStock, onValueChange = { openingStock = it }, label = { Text("Opening Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Service", style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.width(4.dp))
                        Switch(checked = isService, onCheckedChange = { isService = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Tax Incl.", style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.width(4.dp))
                        Switch(checked = taxInclusive, onCheckedChange = { taxInclusive = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = name.isNotBlank(), onClick = {
                val p = (initial ?: ProductEntity(name = name)).copy(
                    name = name.trim(),
                    sku = sku.trim(),
                    barcode = barcode.trim(),
                    hsnSac = hsn.trim(),
                    category = category.ifBlank { "General" },
                    unit = unit.ifBlank { "PCS" }.uppercase(),
                    purchasePricePaise = Money.parseRupeesToPaise(purchasePrice) ?: 0L,
                    salesPricePaise = Money.parseRupeesToPaise(salesPrice) ?: 0L,
                    taxRateBps = Money.parsePercentToBps(gstRate) ?: 0,
                    isService = isService,
                    taxInclusive = taxInclusive,
                )
                onSave(p, Money.parseQtyToMilli(openingStock) ?: 0L)
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
