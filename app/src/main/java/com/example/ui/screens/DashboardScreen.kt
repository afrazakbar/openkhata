package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.Money
import com.example.data.local.DocumentEntity
import com.example.data.local.OrganizationEntity
import com.example.data.repository.DailyTrendPoint
import com.example.data.repository.DashboardMetrics
import com.example.data.repository.DashboardPeriod
import com.example.data.repository.DocTypes
import com.example.ui.components.AmountText
import com.example.ui.components.DocumentStatusBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KhataCard
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.OpenKhataLogoMark
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalFinancialColors

@Composable
fun DashboardScreen(
    org: OrganizationEntity,
    metrics: DashboardMetrics,
    period: DashboardPeriod,
    recentDocs: List<DocumentEntity>,
    onSelectPeriod: (DashboardPeriod) -> Unit,
    onNewInvoice: () -> Unit,
    onOpenPos: () -> Unit,
    onOpenSales: () -> Unit,
    onOpenPurchases: () -> Unit,
    onOpenInventory: () -> Unit,
    onOpenExpenses: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenAccounting: () -> Unit,
    onOpenDocument: (Long) -> Unit,
    isSyncing: Boolean = false,
    cloudError: String? = null,
    onRefresh: () -> Unit = {},
) {
    val fin = LocalFinancialColors.current
    val sym = org.currencySymbol

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Brand Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    OpenKhataLogoMark(size = 42.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = org.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = if (org.gstin.isNotBlank()) "GSTIN ${org.gstin} • FY ${org.financialYearLabel}"
                            else "Cloud Books • FY ${org.financialYearLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Surface(
                    color = if (cloudError != null) fin.dangerContainer else fin.positiveContainer,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.clickable(enabled = !isSyncing, onClick = onRefresh).testTag("dash_cloud_refresh"),
                ) {
                    Text(
                        text = when {
                            isSyncing -> "Syncing…"
                            cloudError != null -> "Retry Sync"
                            else -> "Supabase Cloud"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (cloudError != null) fin.danger else fin.positive,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }

        // Quick Actions Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilledTonalButton(
                    onClick = onNewInvoice,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("dash_new_invoice"),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New Invoice")
                }
                FilledTonalButton(
                    onClick = onOpenPos,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("dash_open_pos"),
                ) {
                    Icon(Icons.Outlined.PointOfSale, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open POS")
                }
            }
        }

        // Period Filter Chips
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DashboardPeriod.entries.forEach { p ->
                    FilterChip(
                        selected = p == period,
                        onClick = { onSelectPeriod(p) },
                        label = { Text(p.label) },
                        modifier = Modifier.testTag("period_chip_${p.name.lowercase()}"),
                    )
                }
            }
        }

        // Primary Hero Revenue / Cash / Profit Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).clickable(onClick = onOpenReports),
                color = MaterialTheme.colorScheme.primary,
                shape = MaterialTheme.shapes.extraLarge,
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "Billed Sales (${period.label})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                    )
                    Spacer(Modifier.height(4.dp))
                    AmountText(
                        paise = metrics.periodSalesPaise,
                        symbol = sym,
                        indianGrouping = org.indianNumberGrouping,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Cash Received",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f),
                            )
                            AmountText(
                                paise = metrics.periodCashReceivedPaise,
                                symbol = sym,
                                compact = true,
                                fontSize = 15.sp,
                                color = fin.limeAccent,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Est. Gross Profit",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f),
                            )
                            AmountText(
                                paise = metrics.estimatedGrossProfitPaise,
                                symbol = sym,
                                compact = true,
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Cash + Bank",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f),
                            )
                            AmountText(
                                paise = metrics.cashBalancePaise + metrics.bankBalancePaise,
                                symbol = sym,
                                compact = true,
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Revenue, cash collected, and gross profit are tracked separately from the double-entry ledger.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.65f),
                    )
                }
            }
        }

        // Alerts Strip (Low stock / Overdue)
        if (metrics.lowStockCount > 0 || metrics.overdueInvoiceCount > 0) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (metrics.lowStockCount > 0) {
                        KhataCard(
                            modifier = Modifier.weight(1f),
                            onClick = onOpenInventory,
                            containerColor = fin.warningContainer,
                            contentPadding = 12.dp,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Inventory2, contentDescription = null, tint = fin.warning, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text("${metrics.lowStockCount} Low Stock", style = MaterialTheme.typography.titleSmall, color = fin.warning)
                                    Text("Tap to reorder", style = MaterialTheme.typography.bodySmall, color = fin.warning.copy(alpha = 0.85f))
                                }
                            }
                        }
                    }
                    if (metrics.overdueInvoiceCount > 0) {
                        KhataCard(
                            modifier = Modifier.weight(1f),
                            onClick = onOpenSales,
                            containerColor = fin.dangerContainer,
                            contentPadding = 12.dp,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = fin.danger, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text("${metrics.overdueInvoiceCount} Overdue", style = MaterialTheme.typography.titleSmall, color = fin.danger)
                                    Text("Follow up due", style = MaterialTheme.typography.bodySmall, color = fin.danger.copy(alpha = 0.85f))
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2x2 KPI Grid — distinctly separated financial dimensions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMetricCard(
                        label = "Receivables (AR)",
                        valuePaise = metrics.receivablesPaise,
                        subtitle = "From customers",
                        icon = Icons.Outlined.ArrowDownward,
                        accentColor = fin.info,
                        accentContainer = fin.infoContainer,
                        onClick = onOpenSales,
                        symbol = sym,
                        modifier = Modifier.weight(1f),
                    )
                    KpiMetricCard(
                        label = "Payables (AP)",
                        valuePaise = metrics.payablesPaise,
                        subtitle = "To suppliers",
                        icon = Icons.Outlined.ArrowUpward,
                        accentColor = fin.warning,
                        accentContainer = fin.warningContainer,
                        onClick = onOpenPurchases,
                        symbol = sym,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMetricCard(
                        label = "Purchases (${period.label})",
                        valuePaise = metrics.periodPurchasesPaise,
                        subtitle = "Stock & bills",
                        icon = Icons.Outlined.ShoppingBag,
                        accentColor = MaterialTheme.colorScheme.primary,
                        accentContainer = MaterialTheme.colorScheme.primaryContainer,
                        onClick = onOpenPurchases,
                        symbol = sym,
                        modifier = Modifier.weight(1f),
                    )
                    KpiMetricCard(
                        label = "Expenses (${period.label})",
                        valuePaise = metrics.periodExpensesPaise,
                        subtitle = "Operating costs",
                        icon = Icons.Outlined.AccountBalanceWallet,
                        accentColor = fin.danger,
                        accentContainer = fin.dangerContainer,
                        onClick = onOpenExpenses,
                        symbol = sym,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMetricCard(
                        label = "Cash in Hand",
                        valuePaise = metrics.cashBalancePaise,
                        subtitle = "Ledger A/C 1000",
                        icon = Icons.Outlined.AccountBalanceWallet,
                        accentColor = fin.positive,
                        accentContainer = fin.positiveContainer,
                        onClick = onOpenAccounting,
                        symbol = sym,
                        modifier = Modifier.weight(1f),
                    )
                    KpiMetricCard(
                        label = "Bank Balance",
                        valuePaise = metrics.bankBalancePaise,
                        subtitle = "Ledger A/C 1010",
                        icon = Icons.Outlined.AccountBalance,
                        accentColor = fin.positive,
                        accentContainer = fin.positiveContainer,
                        onClick = onOpenAccounting,
                        symbol = sym,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // 7-Day Sales vs Purchases Trend Chart (Real DB query)
        item {
            SalesTrendChart(points = metrics.trendPoints, symbol = sym)
        }

        // Recent Transactions
        item {
            SectionHeader(
                title = "Recent Documents",
                subtitle = "Latest sales, purchases & quotes",
                actionLabel = "View all",
                onAction = onOpenSales,
            )
        }

        if (recentDocs.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.ReceiptLong,
                    title = "No transactions yet",
                    description = "Create your first GST invoice to start posting live cloud records, inventory movements, and balanced ledgers.",
                    actionLabel = "New Invoice",
                    onAction = onNewInvoice,
                )
            }
        } else {
            items(recentDocs.take(6), key = { it.id }) { doc ->
                RecentDocumentRow(doc = doc, symbol = sym, onClick = { onOpenDocument(doc.id) })
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun SalesTrendChart(points: List<DailyTrendPoint>, symbol: String) {
    val salesColor = MaterialTheme.colorScheme.primary
    val purchaseColor = LocalFinancialColors.current.limeAccent
    val maxVal = points.maxOfOrNull { maxOf(it.salesPaise, it.purchasesPaise) }?.coerceAtLeast(100L) ?: 100L

    KhataCard(contentPadding = 16.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("7-Day Sales vs Purchases", style = MaterialTheme.typography.titleMedium)
                Text("Computed from finalized documents", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Outlined.TrendingUp, contentDescription = null, tint = salesColor, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            LegendDot(color = salesColor, label = "Sales")
            LegendDot(color = purchaseColor, label = "Purchases")
        }
        Spacer(Modifier.height(14.dp))
        Canvas(modifier = Modifier.fillMaxWidth().height(120.dp)) {
            val count = points.size.coerceAtLeast(1)
            val slotW = size.width / count
            val barW = (slotW * 0.28f).coerceAtMost(24f)
            points.forEachIndexed { idx, pt ->
                val centerX = idx * slotW + slotW / 2f
                val sHeight = ((pt.salesPaise.toFloat() / maxVal) * (size.height - 8f)).coerceAtLeast(if (pt.salesPaise > 0) 6f else 2f)
                val pHeight = ((pt.purchasesPaise.toFloat() / maxVal) * (size.height - 8f)).coerceAtLeast(if (pt.purchasesPaise > 0) 6f else 2f)

                drawRoundRect(
                    color = salesColor,
                    topLeft = Offset(centerX - barW - 2f, size.height - sHeight),
                    size = Size(barW, sHeight),
                    cornerRadius = CornerRadius(6f, 6f),
                )
                drawRoundRect(
                    color = purchaseColor,
                    topLeft = Offset(centerX + 2f, size.height - pHeight),
                    size = Size(barW, pHeight),
                    cornerRadius = CornerRadius(6f, 6f),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            points.forEach { pt ->
                Text(pt.label.take(6), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (points.all { it.salesPaise == 0L && it.purchasesPaise == 0L }) {
            Spacer(Modifier.height(6.dp))
            Text(
                "Peak: ${Money.formatCompactInr(0L, symbol)} — finalize an invoice to see live bars.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun RecentDocumentRow(
    doc: DocumentEntity,
    symbol: String,
    onClick: () -> Unit,
) {
    KhataCard(onClick = onClick, contentPadding = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(doc.docNumber, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    DocumentStatusBadge(doc.status)
                }
                Spacer(Modifier.height(3.dp))
                Text(doc.partyName, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    "${DocTypes.displayName(doc.docType)} • ${Money.formatDate(doc.docDateMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                AmountText(paise = doc.grandTotalPaise, symbol = symbol, fontSize = 15.sp)
                val due = (doc.grandTotalPaise - doc.paidAmountPaise).coerceAtLeast(0L)
                if (due > 0L && doc.status != "DRAFT" && doc.status != "CONVERTED" && doc.docType !in DocTypes.QUOTES_AND_ESTIMATES) {
                    Text(
                        text = "Due ${Money.formatCompactInr(due, symbol)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = LocalFinancialColors.current.warning,
                    )
                }
            }
        }
    }
}
