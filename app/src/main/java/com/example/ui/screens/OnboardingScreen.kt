package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import com.example.core.GstCalculator
import com.example.core.IndianStates
import com.example.core.Money
import com.example.data.local.OrganizationEntity
import com.example.ui.components.InfoBanner
import com.example.ui.components.KhataCard
import com.example.ui.components.OpenKhataLogoMark
import com.example.ui.theme.LocalFinancialColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    initialOwnerName: String = "",
    initialEmail: String = "",
    isSubmitting: Boolean = false,
    serverError: String? = null,
    onSetupOrganization: (OrganizationEntity) -> Unit,
    onSignOut: () -> Unit = {},
) {
    var businessName by remember { mutableStateOf("") }
    var ownerName by remember(initialOwnerName) { mutableStateOf(initialOwnerName) }
    var email by remember(initialEmail) { mutableStateOf(initialEmail) }
    var isGstEnabled by remember { mutableStateOf(true) }
    var gstin by remember { mutableStateOf("") }
    var stateCode by remember { mutableStateOf("29") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var upiId by remember { mutableStateOf("") }
    var stateExpanded by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val fin = LocalFinancialColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    OpenKhataLogoMark(size = 48.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "OpenKhata",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Set up your cloud workspace",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                TextButton(
                    onClick = onSignOut,
                    enabled = !isSubmitting,
                    modifier = Modifier.testTag("onboarding_signout_button"),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Sign Out")
                }
            }

            Spacer(Modifier.height(16.dp))
            InfoBanner(
                icon = Icons.Outlined.CloudDone,
                text = "Your business profile, invoices, GST summaries, and double-entry ledger are saved directly in Supabase PostgreSQL with Row Level Security isolation.",
            )

            Spacer(Modifier.height(16.dp))
            KhataCard(contentPadding = 18.dp) {
                Text(
                    text = "Business details",
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Creates your Chart of Accounts, FY ${Money.currentIndianFinancialYearLabel()} numbering series, and owner membership atomically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))

                OutlinedTextField(
                    value = businessName,
                    onValueChange = { businessName = it; errorMsg = null },
                    label = { Text("Business / Trade Name *") },
                    placeholder = { Text("e.g., Kaveri Traders") },
                    singleLine = true,
                    enabled = !isSubmitting,
                    modifier = Modifier.fillMaxWidth().testTag("onboarding_business_name"),
                )
                Spacer(Modifier.height(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = ownerName,
                        onValueChange = { ownerName = it; errorMsg = null },
                        label = { Text("Owner Name *") },
                        singleLine = true,
                        enabled = !isSubmitting,
                        modifier = Modifier.weight(1f).testTag("onboarding_owner_name"),
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Phone") },
                        singleLine = true,
                        enabled = !isSubmitting,
                        modifier = Modifier.weight(1f).testTag("onboarding_phone"),
                    )
                }
                Spacer(Modifier.height(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Business Email") },
                        singleLine = true,
                        enabled = !isSubmitting,
                        modifier = Modifier.weight(1.4f).testTag("onboarding_email"),
                    )
                    OutlinedTextField(
                        value = "INR (₹)",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Currency") },
                        singleLine = true,
                        modifier = Modifier.weight(0.6f),
                    )
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("GST Registered", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Enable CGST, SGST, IGST & HSN tracking",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = isGstEnabled,
                        onCheckedChange = { isGstEnabled = it },
                        enabled = !isSubmitting,
                        modifier = Modifier.testTag("onboarding_gst_switch"),
                    )
                }

                if (isGstEnabled) {
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = gstin,
                        onValueChange = {
                            val up = it.uppercase().take(15)
                            gstin = up
                            errorMsg = null
                            if (up.length >= 2 && IndianStates.findByCode(up.take(2)) != null) {
                                stateCode = up.take(2)
                            }
                        },
                        label = { Text("GSTIN (optional)") },
                        placeholder = { Text("29AABCK1234F1Z5") },
                        singleLine = true,
                        enabled = !isSubmitting,
                        supportingText = {
                            if (gstin.length == 15) {
                                val res = GstCalculator.validateGstin(gstin)
                                if (res.isValid) {
                                    Text("Valid • ${res.stateName} • PAN ${res.pan}", color = fin.positive)
                                } else {
                                    Text(res.error ?: "Invalid", color = fin.danger)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("onboarding_gstin"),
                    )
                }

                Spacer(Modifier.height(12.dp))
                ExposedDropdownMenuBox(
                    expanded = stateExpanded,
                    onExpandedChange = { if (!isSubmitting) stateExpanded = !stateExpanded },
                ) {
                    OutlinedTextField(
                        value = "$stateCode — ${IndianStates.nameFor(stateCode)}",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Home State / UT") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = stateExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth(),
                    )
                    ExposedDropdownMenu(
                        expanded = stateExpanded,
                        onDismissRequest = { stateExpanded = false },
                    ) {
                        IndianStates.all.forEach { st ->
                            DropdownMenuItem(
                                text = { Text("${st.code} — ${st.name}") },
                                onClick = {
                                    stateCode = st.code
                                    stateExpanded = false
                                },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = upiId,
                    onValueChange = { upiId = it },
                    label = { Text("UPI ID (optional)") },
                    singleLine = true,
                    enabled = !isSubmitting,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Business Address") },
                    maxLines = 2,
                    enabled = !isSubmitting,
                    modifier = Modifier.fillMaxWidth(),
                )

                val displayError = errorMsg ?: serverError
                if (!displayError.isNullOrBlank()) {
                    Spacer(Modifier.height(12.dp))
                    InfoBanner(
                        icon = Icons.Outlined.ErrorOutline,
                        text = displayError,
                        containerColor = fin.dangerContainer,
                        contentColor = fin.danger,
                    )
                }

                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = {
                        if (isSubmitting) return@Button
                        if (businessName.isBlank()) {
                            errorMsg = "Please enter your business name."
                            return@Button
                        }
                        if (ownerName.isBlank()) {
                            errorMsg = "Please enter the owner name."
                            return@Button
                        }
                        if (isGstEnabled && gstin.isNotBlank()) {
                            val check = GstCalculator.validateGstin(gstin)
                            if (!check.isValid) {
                                errorMsg = check.error
                                return@Button
                            }
                        }
                        onSetupOrganization(
                            OrganizationEntity(
                                id = 1L,
                                name = businessName.trim(),
                                ownerName = ownerName.trim(),
                                email = email.trim(),
                                gstin = if (isGstEnabled) gstin.trim().uppercase() else "",
                                pan = if (gstin.length == 15) gstin.substring(2, 12).uppercase() else "",
                                isGstEnabled = isGstEnabled,
                                stateCode = stateCode,
                                phone = phone.trim(),
                                address = address.trim(),
                                upiId = upiId.trim(),
                                currencyCode = "INR",
                                currencySymbol = "₹",
                                financialYearLabel = Money.currentIndianFinancialYearLabel(),
                            ),
                        )
                    },
                    enabled = !isSubmitting,
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("create_org_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Creating workspace…")
                    } else {
                        Text("Create Business & Continue")
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
