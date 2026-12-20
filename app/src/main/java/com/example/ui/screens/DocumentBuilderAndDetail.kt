package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import com.example.core.DiscountType
import com.example.core.GstCalculator
import com.example.core.IndianStates
import com.example.core.LineCalculationInput
import com.example.core.Money
import com.example.core.TaxTreatment
import com.example.data.local.DocumentEntity
import com.example.data.local.DocumentLineEntity
import com.example.data.local.OrganizationEntity
import com.example.data.local.PartyEntity
import com.example.data.local.ProductEntity
import com.example.data.repository.DocTypes
import com.example.data.repository.DraftLineItem
import com.example.ui.components.AmountText
import com.example.ui.components.DocumentStatusBadge
import com.example.ui.components.KhataCard
import com.example.ui.theme.LocalFinancialColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentBuilderScreen(
    initialDocType: String,
    org: OrganizationEntity,
    parties: List<PartyEntity>,
    products: List<ProductEntity>,
    onBack: () -> Unit,
    onSaveDocument: (
        docType: String,
        partyId: Long?,
        partyNameFallback: String,
        taxTreatment: TaxTreatment,
        lines: List<DraftLineItem>,
        docDiscountType: DiscountType,
        docDiscountValue: Long,
        shippingPaise: Long,
        notes: String,
        finalizeImmediately: Boolean,
    ) -> Unit,
) {
    BackHandler { onBack() }

    val availableTypes = listOf(
        DocTypes.TAX_INVOICE,
        DocTypes.NON_GST_INVOICE,
        DocTypes.BILL_OF_SUPPLY,
        DocTypes.QUOTATION,
        DocTypes.ESTIMATE,
        DocTypes.PROFORMA,
        DocTypes.SALES_ORDER,
        DocTypes.DELIVERY_CHALLAN,
        DocTypes.PURCHASE_ORDER,
        DocTypes.PURCHASE_INVOICE,
        DocTypes.CREDIT_NOTE,
        DocTypes.DEBIT_NOTE,
    )
    var docType by remember { mutableStateOf(initialDocType) }
    var typeMenuOpen by remember { mutableStateOf(false) }

    var selectedParty by remember { mutableStateOf<PartyEntity?>(null) }
    var partyMenuOpen by remember { mutableStateOf(false) }
    var walkInName by remember { mutableStateOf("Walk-in Customer") }

    var taxTreatment by remember {
        mutableStateOf(
            if (org.isGstEnabled && docType != DocTypes.NON_GST_INVOICE) {
                if (docType == DocTypes.BILL_OF_SUPPLY) TaxTreatment.BILL_OF_SUPPLY else TaxTreatment.INTRA_STATE
            } else TaxTreatment.NON_GST,
        )
    }
    var docDiscountInput by remember { mutableStateOf("") }
    var shippingInput by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    val lines = remember { mutableStateListOf<DraftLineItem>() }
    var showAddLineDialog by remember { mutableStateOf(false) }

    val docDiscountPaise = Money.parseRupeesToPaise(docDiscountInput) ?: 0L
    val shippingPaise = Money.parseRupeesToPaise(shippingInput) ?: 0L

    val preview = remember(lines.toList(), taxTreatment, docDiscountPaise, shippingPaise, org.autoRoundOff) {
        GstCalculator.calculateDocument(
            items = lines.map {
                LineCalculationInput(
                    description = it.description,
                    hsnSac = it.hsnSac,
                    qtyMilli = it.qtyMilli,
                    unitPricePaise = it.unitPricePaise,
                    discountType = it.discountType,
                    discountValue = it.discountValue,
                    taxRateBps = it.taxRateBps,
                    cessRateBps = it.cessRateBps,
                    taxInclusive = it.taxInclusive,
                )
            },
            taxTreatment = taxTreatment,
            docDiscountType = DiscountType.FIXED,
            docDiscountValue = docDiscountPaise,
            shippingPaise = shippingPaise,
            autoRoundOff = org.autoRoundOff,
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("New ${DocTypes.displayName(docType)}") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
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
                KhataCard(contentPadding = 14.dp) {
                    ExposedDropdownMenuBox(
                        expanded = typeMenuOpen,
                        onExpandedChange = { typeMenuOpen = !typeMenuOpen },
                    ) {
                        OutlinedTextField(
                            value = DocTypes.displayName(docType),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Document Type") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(typeMenuOpen) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                        )
                        ExposedDropdownMenu(expanded = typeMenuOpen, onDismissRequest = { typeMenuOpen = false }) {
                            availableTypes.forEach { t ->
                                DropdownMenuItem(
                                    text = { Text(DocTypes.displayName(t)) },
                                    onClick = {
                                        docType = t
                                        taxTreatment = GstCalculator.suggestTaxTreatment(
                                            org.stateCode,
                                            selectedParty?.stateCode,
                                            org.isGstEnabled && t != DocTypes.NON_GST_INVOICE,
                                            isBillOfSupply = t == DocTypes.BILL_OF_SUPPLY,
                                        )
                                        typeMenuOpen = false
                                    },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    ExposedDropdownMenuBox(
                        expanded = partyMenuOpen,
                        onExpandedChange = { partyMenuOpen = !partyMenuOpen },
                    ) {
                        OutlinedTextField(
                            value = selectedParty?.let { "${it.name} (${IndianStates.nameFor(it.stateCode)})" } ?: "Walk-in / Unlisted Party",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(if (DocTypes.isSalesSide(docType)) "Customer" else "Supplier") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(partyMenuOpen) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth().testTag("builder_party_picker"),
                        )
                        ExposedDropdownMenu(expanded = partyMenuOpen, onDismissRequest = { partyMenuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Walk-in / Unlisted Party") },
                                onClick = { selectedParty = null; partyMenuOpen = false },
                            )
                            parties.forEach { p ->
                                DropdownMenuItem(
                                    text = { Text("${p.name} • ${p.role} • ${p.stateCode}") },
                                    onClick = {
                                        selectedParty = p
                                        taxTreatment = GstCalculator.suggestTaxTreatment(
                                            org.stateCode,
                                            p.stateCode,
                                            org.isGstEnabled && docType != DocTypes.NON_GST_INVOICE,
                                            isBillOfSupply = docType == DocTypes.BILL_OF_SUPPLY,
                                        )
                                        partyMenuOpen = false
                                    },
                                )
                            }
                        }
                    }
                    if (selectedParty == null) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = walkInName,
                            onValueChange = { walkInName = it },
                            label = { Text("Party Name on Bill") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Tax Treatment (explicit override)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TaxTreatment.entries.forEach { tt ->
                            FilterChip(
                                selected = taxTreatment == tt,
                                onClick = { taxTreatment = tt },
                                label = { Text(tt.label) },
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Line Items (${lines.size})", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(onClick = { showAddLineDialog = true }, modifier = Modifier.testTag("builder_add_item_btn")) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Item")
                    }
                }
            }

            itemsIndexed(lines) { idx, item ->
                val calcLine = preview.lines.getOrNull(idx)
                KhataCard(contentPadding = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.description, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${Money.qtyMilliToString(item.qtyMilli)} ${item.unit} × ${Money.formatInr(item.unitPricePaise, org.currencySymbol)}" +
                                    " • GST ${Money.bpsToPercentString(item.taxRateBps)}%" +
                                    if (item.taxInclusive) " (Incl.)" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (calcLine != null) {
                                Text(
                                    "Taxable ${Money.formatInr(calcLine.taxablePaise, org.currencySymbol)} + Tax ${Money.formatInr(calcLine.totalTaxPaise, org.currencySymbol)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (calcLine != null) {
                            AmountText(paise = calcLine.lineTotalPaise, symbol = org.currencySymbol, fontSize = 15.sp)
                        }
                        IconButton(onClick = { lines.removeAt(idx) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove line", tint = LocalFinancialColors.current.danger)
                        }
                    }
                }
            }

            item {
                KhataCard(contentPadding = 14.dp) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = docDiscountInput,
                            onValueChange = { docDiscountInput = it },
                            label = { Text("Doc Discount (${org.currencySymbol})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = shippingInput,
                            onValueChange = { shippingInput = it },
                            label = { Text("Shipping (${org.currencySymbol})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes / Reference") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            item {
                KhataCard(contentPadding = 14.dp) {
                    SummaryRow("Taxable Value", preview.taxableTotalPaise, org.currencySymbol)
                    if (preview.cgstTotalPaise > 0L) SummaryRow("CGST", preview.cgstTotalPaise, org.currencySymbol)
                    if (preview.sgstTotalPaise > 0L) SummaryRow("SGST", preview.sgstTotalPaise, org.currencySymbol)
                    if (preview.igstTotalPaise > 0L) SummaryRow("IGST", preview.igstTotalPaise, org.currencySymbol)
                    if (preview.cessTotalPaise > 0L) SummaryRow("Cess", preview.cessTotalPaise, org.currencySymbol)
                    if (preview.shippingPaise > 0L) SummaryRow("Shipping", preview.shippingPaise, org.currencySymbol)
                    if (preview.roundOffPaise != 0L) SummaryRow("Round Off", preview.roundOffPaise, org.currencySymbol)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Grand Total", style = MaterialTheme.typography.titleMedium)
                        AmountText(paise = preview.grandTotalPaise, symbol = org.currencySymbol, fontSize = 20.sp, color = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        Money.toIndianWords(preview.grandTotalPaise),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        enabled = lines.isNotEmpty(),
                        onClick = {
                            onSaveDocument(
                                docType, selectedParty?.id, walkInName, taxTreatment,
                                lines.toList(), DiscountType.FIXED, docDiscountPaise, shippingPaise, notes, false,
                            )
                        },
                        modifier = Modifier.weight(1f).height(50.dp).testTag("save_draft_button"),
                    ) {
                        Text("Save Draft")
                    }
                    Button(
                        enabled = lines.isNotEmpty(),
                        onClick = {
                            onSaveDocument(
                                docType, selectedParty?.id, walkInName, taxTreatment,
                                lines.toList(), DiscountType.FIXED, docDiscountPaise, shippingPaise, notes, true,
                            )
                        },
                        modifier = Modifier.weight(1f).height(50.dp).testTag("finalize_doc_button"),
                    ) {
                        Text(if (docType in DocTypes.QUOTES_AND_ESTIMATES) "Save Quote" else "Finalize & Post")
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showAddLineDialog) {
        AddLineItemDialog(
            products = products,
            symbol = org.currencySymbol,
            onDismiss = { showAddLineDialog = false },
            onAdd = { item ->
                lines += item
                showAddLineDialog = false
            },
        )
    }
}

@Composable
private fun SummaryRow(label: String, paise: Long, symbol: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        AmountText(paise = paise, symbol = symbol, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddLineItemDialog(
    products: List<ProductEntity>,
    symbol: String,
    onDismiss: () -> Unit,
    onAdd: (DraftLineItem) -> Unit,
) {
    var selectedProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var productMenuOpen by remember { mutableStateOf(false) }
    var desc by remember { mutableStateOf("") }
    var hsn by remember { mutableStateOf("") }
    var qty by remember { mutableStateOf("1") }
    var price by remember { mutableStateOf("") }
    var discPct by remember { mutableStateOf("0") }
    var gstRate by remember { mutableStateOf("18") }
    var taxInclusive by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Line Item") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (products.isNotEmpty()) {
                    ExposedDropdownMenuBox(expanded = productMenuOpen, onExpandedChange = { productMenuOpen = !productMenuOpen }) {
                        OutlinedTextField(
                            value = selectedProduct?.name ?: "Pick from catalog (or custom)",
                            onValueChange = {},
                            readOnly = true,
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(productMenuOpen) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                        )
                        ExposedDropdownMenu(expanded = productMenuOpen, onDismissRequest = { productMenuOpen = false }) {
                            products.forEach { p ->
                                DropdownMenuItem(
                                    text = { Text("${p.name} • ${Money.formatInr(p.salesPricePaise, symbol)}") },
                                    onClick = {
                                        selectedProduct = p
                                        desc = p.name
                                        hsn = p.hsnSac
                                        price = Money.paiseToPlainRupees(p.salesPricePaise)
                                        gstRate = Money.bpsToPercentString(p.taxRateBps)
                                        taxInclusive = p.taxInclusive
                                        productMenuOpen = false
                                    },
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = hsn, onValueChange = { hsn = it }, label = { Text("HSN/SAC") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text("Rate ($symbol)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = discPct, onValueChange = { discPct = it }, label = { Text("Disc %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(value = gstRate, onValueChange = { gstRate = it }, label = { Text("GST %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.width(100.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Tax Incl.", style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.width(6.dp))
                        Switch(checked = taxInclusive, onCheckedChange = { taxInclusive = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = desc.isNotBlank() && (Money.parseQtyToMilli(qty) ?: 0L) > 0L && (Money.parseRupeesToPaise(price) ?: 0L) >= 0L,
                onClick = {
                    onAdd(
                        DraftLineItem(
                            productId = selectedProduct?.id,
                            description = desc.trim(),
                            hsnSac = hsn.trim(),
                            unit = selectedProduct?.unit ?: "PCS",
                            qtyMilli = Money.parseQtyToMilli(qty) ?: 1000L,
                            unitPricePaise = Money.parseRupeesToPaise(price) ?: 0L,
                            discountType = DiscountType.PERCENT,
                            discountValue = (Money.parsePercentToBps(discPct) ?: 0).toLong(),
                            taxRateBps = Money.parsePercentToBps(gstRate) ?: 0,
                            cessRateBps = selectedProduct?.cessRateBps ?: 0,
                            taxInclusive = taxInclusive,
                            isService = selectedProduct?.isService ?: false,
                        ),
                    )
                },
            ) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentDetailScreen(
    docId: Long,
    org: OrganizationEntity,
    documents: List<DocumentEntity>,
    loadLines: suspend (Long) -> List<DocumentLineEntity>,
    onBack: () -> Unit,
    onFinalizeDraft: (Long) -> Unit,
    onDeleteDraft: (Long) -> Unit,
    onConvert: (Long, String) -> Unit,
    onRecordPayment: (direction: String, partyId: Long?, partyName: String, method: String, amountPaise: Long, docId: Long, ref: String) -> Unit,
    onSharePdf: (Long, Boolean) -> Unit,
) {
    BackHandler { onBack() }

    val doc = documents.firstOrNull { it.id == docId }
    var lines by remember(docId) { mutableStateOf<List<DocumentLineEntity>>(emptyList()) }
    var showPayDialog by remember { mutableStateOf(false) }

    LaunchedEffect(docId) {
        lines = loadLines(docId)
    }

    if (doc == null) {
        Column(modifier = Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Document not found")
            TextButton(onClick = onBack) { Text("Go Back") }
        }
        return
    }

    val duePaise = (doc.grandTotalPaise - doc.paidAmountPaise).coerceAtLeast(0L)
    val canConvert = doc.status != "CONVERTED" && doc.docType in (DocTypes.QUOTES_AND_ESTIMATES + DocTypes.ORDERS_AND_CHALLANS)
    val convertTarget = if (doc.docType == DocTypes.PURCHASE_ORDER) DocTypes.PURCHASE_INVOICE else DocTypes.TAX_INVOICE
    val canPay = doc.status != "DRAFT" && doc.status != "CONVERTED" && duePaise > 0L &&
        (doc.docType in DocTypes.SALES_INVOICES || doc.docType == DocTypes.PURCHASE_INVOICE)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(doc.docNumber) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { onSharePdf(doc.id, false) }) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = "Share A4 PDF")
                    }
                    IconButton(onClick = { onSharePdf(doc.id, true) }) {
                        Icon(Icons.Outlined.Print, contentDescription = "Share 80mm Receipt")
                    }
                },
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
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(DocTypes.displayName(doc.docType), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        DocumentStatusBadge(doc.status)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(doc.partyName, style = MaterialTheme.typography.headlineSmall)
                    if (doc.partyGstin.isNotBlank()) {
                        Text("GSTIN: ${doc.partyGstin}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Date: ${Money.formatDate(doc.docDateMillis)}" +
                            (doc.dueDateMillis?.let { "  •  Due: ${Money.formatDate(it)}" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Total", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AmountText(doc.grandTotalPaise, org.currencySymbol, fontSize = 22.sp, color = MaterialTheme.colorScheme.primary)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Balance Due", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AmountText(
                                duePaise, org.currencySymbol, fontSize = 20.sp,
                                color = if (duePaise > 0L) LocalFinancialColors.current.warning else LocalFinancialColors.current.positive,
                            )
                        }
                    }
                }
            }

            // Primary Workflow Actions
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (doc.status == "DRAFT" && !canConvert) {
                        Button(onClick = { onFinalizeDraft(doc.id) }, modifier = Modifier.weight(1f).testTag("finalize_draft_btn")) {
                            Text("Finalize & Post")
                        }
                        OutlinedButton(onClick = { onDeleteDraft(doc.id) }, modifier = Modifier.weight(1f)) {
                            Text("Delete Draft")
                        }
                    }
                    if (canConvert) {
                        Button(onClick = { onConvert(doc.id, convertTarget) }, modifier = Modifier.weight(1f).testTag("convert_doc_btn")) {
                            Icon(Icons.Outlined.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Convert to ${DocTypes.displayName(convertTarget)}")
                        }
                    }
                    if (canPay) {
                        Button(onClick = { showPayDialog = true }, modifier = Modifier.weight(1f).testTag("record_payment_btn")) {
                            Icon(Icons.Outlined.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Record Payment")
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { onSharePdf(doc.id, false) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("A4 Tax PDF")
                    }
                    OutlinedButton(onClick = { onSharePdf(doc.id, true) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("80mm Receipt")
                    }
                }
            }

            item {
                Text("Items (${lines.size})", style = MaterialTheme.typography.titleMedium)
            }
            item {
                KhataCard(contentPadding = 14.dp) {
                    lines.forEachIndexed { idx, l ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(l.description, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${Money.qtyMilliToString(l.qtyMilli)} ${l.unit} × ${Money.formatInr(l.unitPricePaise, org.currencySymbol)} • HSN ${l.hsnSac.ifBlank { "-" }} • GST ${Money.bpsToPercentString(l.taxRateBps)}%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            AmountText(l.lineTotalPaise, org.currencySymbol, fontSize = 14.sp)
                        }
                        if (idx < lines.lastIndex) HorizontalDivider()
                    }
                }
            }

            item {
                KhataCard(contentPadding = 14.dp) {
                    SummaryRow("Taxable Value", doc.taxableTotalPaise, org.currencySymbol)
                    if (doc.cgstTotalPaise > 0L) SummaryRow("CGST", doc.cgstTotalPaise, org.currencySymbol)
                    if (doc.sgstTotalPaise > 0L) SummaryRow("SGST", doc.sgstTotalPaise, org.currencySymbol)
                    if (doc.igstTotalPaise > 0L) SummaryRow("IGST", doc.igstTotalPaise, org.currencySymbol)
                    if (doc.cessTotalPaise > 0L) SummaryRow("Cess", doc.cessTotalPaise, org.currencySymbol)
                    if (doc.shippingPaise > 0L) SummaryRow("Shipping", doc.shippingPaise, org.currencySymbol)
                    if (doc.roundOffPaise != 0L) SummaryRow("Round Off", doc.roundOffPaise, org.currencySymbol)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    SummaryRow("Grand Total", doc.grandTotalPaise, org.currencySymbol)
                    SummaryRow("Paid", doc.paidAmountPaise, org.currencySymbol)
                    if (doc.notes.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text("Notes: ${doc.notes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    if (showPayDialog) {
        RecordPaymentDialog(
            title = "Record Payment — ${doc.docNumber}",
            defaultAmountPaise = duePaise,
            symbol = org.currencySymbol,
            onDismiss = { showPayDialog = false },
            onConfirm = { method, amount, ref ->
                val dir = if (doc.docType == DocTypes.PURCHASE_INVOICE) "MADE" else "RECEIVED"
                onRecordPayment(dir, doc.partyId, doc.partyName, method, amount, doc.id, ref)
                showPayDialog = false
            },
        )
    }
}

@Composable
fun RecordPaymentDialog(
    title: String,
    defaultAmountPaise: Long,
    symbol: String,
    onDismiss: () -> Unit,
    onConfirm: (method: String, amountPaise: Long, reference: String) -> Unit,
) {
    var amount by remember { mutableStateOf(Money.paiseToPlainRupees(defaultAmountPaise)) }
    var method by remember { mutableStateOf("UPI") }
    var reference by remember { mutableStateOf("") }
    val methods = listOf("UPI", "CASH", "BANK_TRANSFER", "CARD", "CHEQUE")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Amount ($symbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("payment_amount_input"),
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    methods.forEach { m ->
                        FilterChip(
                            selected = method == m,
                            onClick = { method = m },
                            label = { Text(m.replace('_', ' ')) },
                        )
                    }
                }
                OutlinedTextField(
                    value = reference,
                    onValueChange = { reference = it },
                    label = { Text("Reference / UTR (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            val paise = Money.parseRupeesToPaise(amount) ?: 0L
            Button(
                enabled = paise > 0L,
                onClick = { onConfirm(method, paise, reference) },
                modifier = Modifier.testTag("confirm_payment_button"),
            ) { Text("Save Payment") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
