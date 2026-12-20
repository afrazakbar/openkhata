package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ShoppingCartCheckout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.DiscountType
import com.example.core.GstCalculator
import com.example.core.LineCalculationInput
import com.example.core.Money
import com.example.core.TaxTreatment
import com.example.data.local.CashDrawerSessionEntity
import com.example.data.local.OrganizationEntity
import com.example.data.local.PartyEntity
import com.example.data.local.ProductEntity
import com.example.ui.HeldSale
import com.example.ui.PosCartItem
import com.example.ui.components.AmountText
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InfoBanner
import com.example.ui.components.KhataCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalFinancialColors

@Composable
fun PosScreen(
    org: OrganizationEntity,
    products: List<ProductEntity>,
    parties: List<PartyEntity>,
    cart: List<PosCartItem>,
    selectedPartyId: Long?,
    heldSales: List<HeldSale>,
    drawerSessions: List<CashDrawerSessionEntity>,
    onAddToCart: (ProductEntity) -> Unit,
    onUpdateQty: (Long, Long) -> Unit,
    onClearCart: () -> Unit,
    onHoldSale: () -> Unit,
    onResumeHeld: (HeldSale) -> Unit,
    onCompleteSale: (TaxTreatment, List<Pair<String, Long>>, String, (Long) -> Unit) -> Unit,
    onOpenDrawer: (String, Long) -> Unit,
    onCloseDrawer: (Long, Long, String) -> Unit,
    onOpenDocument: (Long) -> Unit,
) {
    val context = LocalContext.current
    val fin = LocalFinancialColors.current
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var showCheckoutDialog by remember { mutableStateOf(false) }
    var showDrawerDialog by remember { mutableStateOf(false) }
    var showHeldDialog by remember { mutableStateOf(false) }

    val openSession = drawerSessions.firstOrNull { it.status == "OPEN" }
    val categories = remember(products) { listOf("All") + products.map { it.category }.distinct().sorted() }
    val filteredProducts = remember(products, search, selectedCategory) {
        products.filter { p ->
            val catOk = selectedCategory == "All" || p.category == selectedCategory
            val qOk = search.isBlank() ||
                p.name.contains(search, ignoreCase = true) ||
                p.sku.contains(search, ignoreCase = true) ||
                p.barcode.contains(search, ignoreCase = true)
            catOk && qOk
        }
    }

    val party = parties.firstOrNull { it.id == selectedPartyId }
    val taxTreatment = remember(org, party) {
        GstCalculator.suggestTaxTreatment(org.stateCode, party?.stateCode, org.isGstEnabled)
    }
    val cartTotals = remember(cart, taxTreatment, org.autoRoundOff) {
        GstCalculator.calculateDocument(
            items = cart.map {
                LineCalculationInput(
                    description = it.product.name,
                    hsnSac = it.product.hsnSac,
                    qtyMilli = it.qtyMilli,
                    unitPricePaise = it.product.salesPricePaise,
                    discountType = DiscountType.PERCENT,
                    discountValue = it.discountPercentBps.toLong(),
                    taxRateBps = it.product.taxRateBps,
                    cessRateBps = it.product.cessRateBps,
                    taxInclusive = it.product.taxInclusive,
                )
            },
            taxTreatment = taxTreatment,
            autoRoundOff = org.autoRoundOff,
        )
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Header + Drawer Status
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("Point of Sale", style = MaterialTheme.typography.headlineSmall)
                Text(
                    if (openSession != null) "Shift Open • ${openSession.cashierName}" else "Shift Closed • Tap Drawer",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (openSession != null) fin.positive else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (heldSales.isNotEmpty()) {
                    OutlinedButton(onClick = { showHeldDialog = true }) {
                        Text("Held (${heldSales.size})")
                    }
                }
                IconButton(onClick = { showDrawerDialog = true }) {
                    Icon(Icons.Outlined.LockOpen, contentDescription = "Cash Drawer Shift")
                }
            }
        }

        // Barcode / Search Input (supports USB keyboard-wedge scanners sending Enter)
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Scan barcode or search item/SKU...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        val exact = products.firstOrNull {
                            it.barcode.equals(search.trim(), ignoreCase = true) ||
                                it.sku.equals(search.trim(), ignoreCase = true)
                        }
                        if (exact != null) {
                            onAddToCart(exact)
                            search = ""
                        }
                    },
                ),
                modifier = Modifier.fillMaxWidth().testTag("pos_search_input"),
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) },
                    )
                }
            }
        }

        // Product List
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (filteredProducts.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.PointOfSale,
                        title = "No matching items",
                        description = "Add products in the Items tab or adjust your search filter.",
                    )
                }
            } else {
                items(filteredProducts, key = { it.id }) { p ->
                    val inCart = cart.firstOrNull { it.product.id == p.id }
                    KhataCard(onClick = { onAddToCart(p) }, contentPadding = 12.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.name, style = MaterialTheme.typography.titleSmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "${p.sku.ifBlank { p.category }} • GST ${Money.bpsToPercentString(p.taxRateBps)}%",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (!p.isService) {
                                        val isLow = p.currentStockMilli <= p.reorderThresholdMilli
                                        StatusPill(
                                            text = "${Money.qtyMilliToString(p.currentStockMilli)} ${p.unit}",
                                            containerColor = if (isLow) fin.warningContainer else MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = if (isLow) fin.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            if (inCart != null) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { onUpdateQty(p.id, -1000L) }) {
                                        Icon(Icons.Outlined.Remove, contentDescription = "Decrease quantity")
                                    }
                                    Text(Money.qtyMilliToString(inCart.qtyMilli), style = MaterialTheme.typography.titleSmall)
                                    IconButton(onClick = { onUpdateQty(p.id, 1000L) }) {
                                        Icon(Icons.Outlined.Add, contentDescription = "Increase quantity")
                                    }
                                }
                            } else {
                                AmountText(p.salesPricePaise, org.currencySymbol, fontSize = 15.sp, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }

        // Sticky Checkout Dock
        if (cart.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                "${cart.size} item(s) • Tax ${Money.formatInr(cartTotals.totalTaxPaise, org.currencySymbol)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            AmountText(cartTotals.grandTotalPaise, org.currencySymbol, fontSize = 22.sp, color = MaterialTheme.colorScheme.primary)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(onClick = onHoldSale) {
                                Icon(Icons.Outlined.PauseCircle, contentDescription = "Hold sale")
                            }
                            IconButton(onClick = onClearCart) {
                                Icon(Icons.Outlined.DeleteSweep, contentDescription = "Clear cart", tint = fin.danger)
                            }
                            Button(
                                onClick = { showCheckoutDialog = true },
                                modifier = Modifier.height(48.dp).testTag("pos_checkout_btn"),
                            ) {
                                Icon(Icons.Outlined.ShoppingCartCheckout, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Charge")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCheckoutDialog) {
        PosCheckoutDialog(
            org = org,
            totalPaise = cartTotals.grandTotalPaise,
            onLaunchUpi = {
                val upiId = org.upiId
                if (upiId.isNotBlank()) {
                    val uri = Uri.parse(
                        "upi://pay?pa=${Uri.encode(upiId)}&pn=${Uri.encode(org.name)}&am=${Money.paiseToPlainRupees(cartTotals.grandTotalPaise)}&cu=INR&tn=${Uri.encode("POS Sale")}",
                    )
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                }
            },
            onDismiss = { showCheckoutDialog = false },
            onConfirm = { paymentsSplit, ref ->
                showCheckoutDialog = false
                onCompleteSale(taxTreatment, paymentsSplit, ref) { newDocId ->
                    onOpenDocument(newDocId)
                }
            },
        )
    }

    if (showHeldDialog) {
        AlertDialog(
            onDismissRequest = { showHeldDialog = false },
            title = { Text("Held Sales") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    heldSales.forEach { h ->
                        KhataCard(onClick = { onResumeHeld(h); showHeldDialog = false }, contentPadding = 12.dp) {
                            Text(h.label, style = MaterialTheme.typography.titleSmall)
                            Text(Money.formatDate(h.createdAtMillis, "hh:mm a"), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showHeldDialog = false }) { Text("Close") } },
        )
    }

    if (showDrawerDialog) {
        var cashier by remember { mutableStateOf(openSession?.cashierName ?: "Owner") }
        var cashInput by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showDrawerDialog = false },
            title = { Text(if (openSession == null) "Open Cash Drawer Shift" else "Close Cash Drawer Shift") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (openSession == null) {
                        OutlinedTextField(value = cashier, onValueChange = { cashier = it }, label = { Text("Cashier Name") }, singleLine = true)
                        OutlinedTextField(
                            value = cashInput, onValueChange = { cashInput = it },
                            label = { Text("Opening Cash (${org.currencySymbol})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true,
                        )
                    } else {
                        Text("Opened with ${Money.formatInr(openSession.openingCashPaise, org.currencySymbol)} by ${openSession.cashierName}")
                        OutlinedTextField(
                            value = cashInput, onValueChange = { cashInput = it },
                            label = { Text("Counted Closing Cash (${org.currencySymbol})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true,
                        )
                        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Reconciliation Notes") })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val paise = Money.parseRupeesToPaise(cashInput) ?: 0L
                    if (openSession == null) onOpenDrawer(cashier, paise)
                    else onCloseDrawer(openSession.id, paise, notes)
                    showDrawerDialog = false
                }) { Text(if (openSession == null) "Open Shift" else "Close Shift") }
            },
            dismissButton = { TextButton(onClick = { showDrawerDialog = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun PosCheckoutDialog(
    org: OrganizationEntity,
    totalPaise: Long,
    onLaunchUpi: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (List<Pair<String, Long>>, String) -> Unit,
) {
    var mode by remember { mutableStateOf("CASH") }
    var splitSecondMethod by remember { mutableStateOf("UPI") }
    var firstAmtStr by remember { mutableStateOf(Money.paiseToPlainRupees(totalPaise)) }
    var ref by remember { mutableStateOf("") }
    var isSplit by remember { mutableStateOf(false) }

    val firstPaise = Money.parseRupeesToPaise(firstAmtStr) ?: totalPaise
    val secondPaise = (totalPaise - firstPaise).coerceAtLeast(0L)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Complete Sale") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Payable Total", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                AmountText(totalPaise, org.currencySymbol, fontSize = 24.sp, color = MaterialTheme.colorScheme.primary)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("CASH", "UPI", "CARD", "BANK_TRANSFER").forEach { m ->
                        FilterChip(selected = !isSplit && mode == m, onClick = { isSplit = false; mode = m }, label = { Text(m.replace('_', ' ')) })
                    }
                    FilterChip(selected = isSplit, onClick = { isSplit = true }, label = { Text("Split") })
                }
                if (isSplit) {
                    OutlinedTextField(
                        value = firstAmtStr,
                        onValueChange = { firstAmtStr = it },
                        label = { Text("$mode Amount (${org.currencySymbol})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                    )
                    Text("Remaining via $splitSecondMethod: ${Money.formatInr(secondPaise, org.currencySymbol)}", style = MaterialTheme.typography.bodySmall)
                }
                if (org.upiId.isNotBlank() && (mode == "UPI" || isSplit)) {
                    OutlinedButton(onClick = onLaunchUpi, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open UPI App (${org.upiId})")
                    }
                    InfoBanner(
                        icon = Icons.Outlined.QrCode2,
                        text = "Opening a UPI app does not confirm settlement. Verify receipt before tapping Confirm.",
                    )
                }
                OutlinedTextField(value = ref, onValueChange = { ref = it }, label = { Text("UPI/Card Ref (optional)") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val split = if (isSplit) listOf(mode to firstPaise, splitSecondMethod to secondPaise)
                    else listOf(mode to totalPaise)
                    onConfirm(split, ref)
                },
                modifier = Modifier.testTag("pos_confirm_charge_btn"),
            ) { Text("Confirm & Print") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
