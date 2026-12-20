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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.DocumentEntity
import com.example.data.repository.DocTypes
import com.example.ui.components.EmptyStateCard

enum class DocTab(val label: String, val defaultNewType: String) {
    INVOICES("Invoices", DocTypes.TAX_INVOICE),
    QUOTES("Quotes", DocTypes.QUOTATION),
    ORDERS("Orders", DocTypes.SALES_ORDER),
    PURCHASES("Purchases", DocTypes.PURCHASE_INVOICE),
    RETURNS("Returns", DocTypes.CREDIT_NOTE),
}

@Composable
fun SalesAndDocumentsScreen(
    initialTab: DocTab = DocTab.INVOICES,
    documents: List<DocumentEntity>,
    symbol: String,
    onCreateNew: (String) -> Unit,
    onOpenDocument: (Long) -> Unit,
) {
    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }
    var search by remember { mutableStateOf("") }

    val filtered = remember(documents, selectedTab, search) {
        documents.filter { d ->
            val inTab = when (selectedTab) {
                DocTab.INVOICES -> d.docType in DocTypes.SALES_INVOICES
                DocTab.QUOTES -> d.docType in DocTypes.QUOTES_AND_ESTIMATES
                DocTab.ORDERS -> d.docType in DocTypes.ORDERS_AND_CHALLANS
                DocTab.PURCHASES -> d.docType == DocTypes.PURCHASE_INVOICE || d.docType == DocTypes.PURCHASE_ORDER
                DocTab.RETURNS -> d.docType in DocTypes.RETURNS_AND_NOTES
            }
            val matches = search.isBlank() ||
                d.docNumber.contains(search, ignoreCase = true) ||
                d.partyName.contains(search, ignoreCase = true)
            inTab && matches
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onCreateNew(selectedTab.defaultNewType) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("new_document_fab"),
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Create ${selectedTab.label}")
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).background(MaterialTheme.colorScheme.background)) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text("Documents & Billing", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search invoice #, party name...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("documents_search"),
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DocTab.entries.forEach { tab ->
                        FilterChip(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            label = { Text(tab.label) },
                            modifier = Modifier.testTag("doc_tab_${tab.name.lowercase()}"),
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (filtered.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.ReceiptLong,
                            title = "No ${selectedTab.label.lowercase()} yet",
                            description = "Tap + to create a ${DocTypes.displayName(selectedTab.defaultNewType).lowercase()} with decimal-safe GST calculations.",
                            actionLabel = "Create ${DocTypes.displayName(selectedTab.defaultNewType)}",
                            onAction = { onCreateNew(selectedTab.defaultNewType) },
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { doc ->
                        RecentDocumentRow(doc = doc, symbol = symbol, onClick = { onOpenDocument(doc.id) })
                    }
                }
            }
        }
    }
}
