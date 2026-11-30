package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.data.model.MonthlyBillRecord
import com.example.data.model.PropertyConfig
import com.example.data.model.WhatsAppAutomationConfig
import com.example.data.model.WhatsAppBillingFormatter
import com.example.data.model.WhatsAppDeliveryStatus
import com.example.data.model.WhatsAppMessageLog
import com.example.data.model.currentCycleMonthLabel
import com.example.data.model.formatOrdinalDay
import com.example.ui.RentLedgerDashboardData
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.ElevatedLedgerCard
import com.example.ui.components.EmeraldHeroCard
import com.example.ui.components.FrostedHeroStatTile
import com.example.ui.components.WhatsAppLiveTemplatePreviewCard
import com.example.ui.components.formatInr
import com.example.ui.theme.ErrorContainerLight
import com.example.ui.theme.HeroGlassBorder
import com.example.ui.theme.HeroGlassFill
import com.example.ui.theme.MintFixed
import com.example.ui.theme.OnErrorContainerLight
import com.example.ui.theme.SoftMintBadge
import com.example.ui.theme.SoftSlateBadge
import com.example.ui.theme.WaStatusDeliveredAccent
import com.example.ui.theme.WaStatusFailedAccent
import com.example.ui.theme.WaStatusPendingAccent
import com.example.ui.theme.WaStatusSentAccent

private data class TenantAutomationRow(
    val flat: FlatUnit,
    val property: PropertyConfig,
    val bill: MonthlyBillRecord?,
    val latestMessage: WhatsAppMessageLog?,
    val allTenantMessages: List<WhatsAppMessageLog>,
    val billingMonth: String,
    val billAmount: Long,
    val status: WhatsAppDeliveryStatus
)

/**
 * Dedicated WHATSAPP AUTOMATION Dashboard matching RentLedger's Emerald Vault M3 aesthetic.
 */
@Composable
fun WhatsAppAutomationScreen(
    data: RentLedgerDashboardData,
    config: WhatsAppAutomationConfig,
    monthlyBills: List<MonthlyBillRecord>,
    messages: List<WhatsAppMessageLog>,
    isBusy: Boolean,
    onNavigateBack: () -> Unit,
    onSaveConfig: (WhatsAppAutomationConfig) -> Unit,
    onGenerateMonthlyBills: (PropertyConfig, List<FlatUnit>, String) -> Unit,
    onSendAllEligibleBills: (String, String) -> Unit,
    onSendIndividualBill: (FlatUnit, String) -> Unit,
    onSendPaymentReminder: (FlatUnit, String) -> Unit,
    onResendFailedMessage: (String) -> Unit,
    onDownloadPdfBill: (FlatUnit, PropertyConfig, String) -> Unit,
    onEditTenantWhatsAppSettings: (FlatUnit) -> Unit
) {
    BackHandler(onBack = onNavigateBack)

    val propertiesById = remember(data.properties, data.activeProperty) {
        (data.properties.ifEmpty { listOf(data.activeProperty) }).associateBy { it.id }
    }

    val activeCycle = remember(data.activeProperty.cycleMonth) {
        data.activeProperty.cycleMonth.ifBlank { currentCycleMonthLabel() }
    }

    val availableMonths = remember(activeCycle, data.availableCycleMonths, monthlyBills, messages) {
        linkedSetOf<String>().apply {
            add(activeCycle)
            data.availableCycleMonths.forEach { if (it.isNotBlank()) add(it) }
            monthlyBills.forEach { if (it.billingMonth.isNotBlank()) add(it.billingMonth) }
            messages.forEach { if (it.billingMonth.isNotBlank()) add(it.billingMonth) }
        }.toList()
    }

    var selectedMonth by remember(activeCycle) { mutableStateOf(activeCycle) }
    var selectedPropertyId by remember { mutableStateOf("ALL") }
    var selectedStatusFilter by remember { mutableStateOf<WhatsAppDeliveryStatus?>(null) }
    var tenantSearchQuery by remember { mutableStateOf("") }

    var showSettingsSheet by remember { mutableStateOf(false) }
    var showTemplateConfigScreen by remember { mutableStateOf(false) }
    var showBulkConfirmDialog by remember { mutableStateOf(false) }
    var previewTarget by remember { mutableStateOf<Pair<FlatUnit, PropertyConfig>?>(null) }
    var historyTarget by remember { mutableStateOf<TenantAutomationRow?>(null) }

    val selectedMonthKey = remember(selectedMonth) {
        WhatsAppBillingFormatter.normalizeMonthKey(selectedMonth)
    }

    val scopedFlats = remember(data.allFlats, data.flats, selectedPropertyId) {
        val source = data.allFlats.ifEmpty { data.flats }
        source.filter { flat ->
            flat.flatStatusEnum != FlatStatus.VACANT &&
                flat.tenantName.isNotBlank() &&
                (selectedPropertyId == "ALL" || flat.propertyId == selectedPropertyId)
        }
    }

    val scopedBills = remember(monthlyBills, selectedMonthKey, selectedPropertyId) {
        monthlyBills.filter { bill ->
            bill.monthKey == selectedMonthKey &&
                (selectedPropertyId == "ALL" || bill.propertyId == selectedPropertyId)
        }
    }

    val scopedMessages = remember(messages, selectedMonthKey, selectedPropertyId) {
        messages.filter { msg ->
            msg.monthKey == selectedMonthKey &&
                (selectedPropertyId == "ALL" || msg.propertyId == selectedPropertyId)
        }
    }

    // 6 Required KPI Metrics
    val totalActiveTenants = scopedFlats.size
    val totalBillsGenerated = scopedBills.size
    val messagesSentCount = remember(scopedMessages) {
        scopedMessages.count {
            it.deliveryStatusEnum == WhatsAppDeliveryStatus.ACCEPTED ||
                it.deliveryStatusEnum == WhatsAppDeliveryStatus.SENT ||
                it.deliveryStatusEnum == WhatsAppDeliveryStatus.DELIVERED ||
                it.deliveryStatusEnum == WhatsAppDeliveryStatus.READ
        }
    }
    val messagesDeliveredCount = remember(scopedMessages) {
        scopedMessages.count {
            it.deliveryStatusEnum == WhatsAppDeliveryStatus.DELIVERED ||
                it.deliveryStatusEnum == WhatsAppDeliveryStatus.READ
        }
    }
    val messagesFailedCount = remember(scopedMessages) {
        scopedMessages.count { it.deliveryStatusEnum == WhatsAppDeliveryStatus.FAILED }
    }

    val billsByFlatId = remember(scopedBills) {
        scopedBills.associateBy { it.flatId }
    }

    val tenantRows = remember(scopedFlats, billsByFlatId, scopedMessages, propertiesById, selectedMonth) {
        val msgsByFlat = scopedMessages.groupBy { it.flatId }
        scopedFlats.map { flat ->
            val prop = propertiesById[flat.propertyId] ?: data.activeProperty
            val bill = billsByFlatId[flat.id]
            val tenantMsgs = msgsByFlat[flat.id].orEmpty()
            val latest = tenantMsgs.firstOrNull()
            val breakdown = WhatsAppBillingFormatter.computeBreakdown(flat, prop, selectedMonth, bill)
            TenantAutomationRow(
                flat = flat,
                property = prop,
                bill = bill,
                latestMessage = latest,
                allTenantMessages = tenantMsgs,
                billingMonth = selectedMonth,
                billAmount = bill?.totalAmount ?: breakdown.totalAmount,
                status = latest?.deliveryStatusEnum ?: WhatsAppDeliveryStatus.PENDING
            )
        }
    }

    val pendingMessagesCount = remember(tenantRows) {
        tenantRows.count { it.status == WhatsAppDeliveryStatus.PENDING }
    }

    val eligibleForBulkFlats = remember(tenantRows) {
        tenantRows.filter { row ->
            row.flat.isWhatsAppEligibleForBills &&
                (row.status == WhatsAppDeliveryStatus.PENDING || row.status == WhatsAppDeliveryStatus.FAILED)
        }
    }

    val filteredRows = remember(tenantRows, selectedStatusFilter, tenantSearchQuery) {
        val q = tenantSearchQuery.trim().lowercase()
        tenantRows.filter { row ->
            val statusOk = selectedStatusFilter == null || row.status == selectedStatusFilter
            val searchOk = q.isBlank() ||
                row.flat.tenantName.lowercase().contains(q) ||
                row.flat.flatNumber.lowercase().contains(q) ||
                row.flat.effectiveWhatsAppNumberRaw.lowercase().contains(q) ||
                row.property.name.lowercase().contains(q)
            statusOk && searchOk
        }
    }

    val targetBulkProperty = remember(selectedPropertyId, propertiesById, data.activeProperty) {
        if (selectedPropertyId == "ALL") data.activeProperty
        else propertiesById[selectedPropertyId] ?: data.activeProperty
    }

    if (showTemplateConfigScreen) {
        WhatsAppTemplateConfigScreen(
            config = config,
            sampleFlat = scopedFlats.firstOrNull(),
            sampleProperty = targetBulkProperty,
            billingMonth = selectedMonth,
            onSaveConfig = onSaveConfig,
            onNavigateBack = { showTemplateConfigScreen = false }
        )
        return
    }

    AtmosphericBackdrop(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .testTag("whatsapp_automation_dashboard"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "wa_header_hero") {
                    EmeraldHeroCard {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = HeroGlassFill,
                                        border = BorderStroke(1.dp, HeroGlassBorder),
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .clickable(onClick = onNavigateBack)
                                            .testTag("wa_automation_back_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                                contentDescription = "Back",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Column {
                                        Text(
                                            text = "WHATSAPP AUTOMATION",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White
                                        )
                                        Text(
                                            text = "Meta WhatsApp Business Cloud API • Asia/Kolkata",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MintFixed
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        shape = CircleShape,
                                        color = HeroGlassFill,
                                        border = BorderStroke(1.dp, HeroGlassBorder),
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .clickable { showTemplateConfigScreen = true }
                                            .testTag("wa_template_variables_header_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Tune,
                                                contentDescription = "Configure template variables",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = HeroGlassFill,
                                        border = BorderStroke(1.dp, HeroGlassBorder),
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .clickable { showSettingsSheet = true }
                                            .testTag("wa_automation_settings_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Settings,
                                                contentDescription = "Schedule & API settings",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Status Banner Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (config.testMode) Color(0xFFFEF3C7) else MintFixed
                                ) {
                                    Text(
                                        text = if (config.testMode) "TEST MODE" else "PRODUCTION MODE",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color(0xFF064E3B),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = HeroGlassFill,
                                    border = BorderStroke(1.dp, HeroGlassBorder)
                                ) {
                                    Text(
                                        text = if (config.automationEnabled) "Scheduler Active" else "Scheduler Paused",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = MintFixed,
                                        strokeWidth = 2.dp
                                    )
                                }
                            }

                            // 6 KPI Summary Tiles (2 rows x 3 cols)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                WhatsAppKpiTile(
                                    label = "Active Tenants",
                                    value = totalActiveTenants.toString(),
                                    modifier = Modifier.weight(1f)
                                )
                                WhatsAppKpiTile(
                                    label = "Bills Generated",
                                    value = totalBillsGenerated.toString(),
                                    modifier = Modifier.weight(1f)
                                )
                                WhatsAppKpiTile(
                                    label = "Messages Sent",
                                    value = messagesSentCount.toString(),
                                    indicatorColor = WaStatusSentAccent,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                WhatsAppKpiTile(
                                    label = "Delivered",
                                    value = messagesDeliveredCount.toString(),
                                    indicatorColor = WaStatusDeliveredAccent,
                                    modifier = Modifier.weight(1f)
                                )
                                WhatsAppKpiTile(
                                    label = "Failed",
                                    value = messagesFailedCount.toString(),
                                    indicatorColor = WaStatusFailedAccent,
                                    modifier = Modifier.weight(1f)
                                )
                                WhatsAppKpiTile(
                                    label = "Pending",
                                    value = pendingMessagesCount.toString(),
                                    indicatorColor = WaStatusPendingAccent,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Configured Cloud Functions endpoint strip
                item(key = "wa_endpoint_banner") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Cloud Functions v2 Endpoint Configured",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = config.effectiveFunctionsBaseUrl,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(onClick = { showSettingsSheet = true }) {
                                Text("Edit URL")
                            }
                        }
                    }
                }

                // Admin Bulk Actions & Schedule Summary Card
                item(key = "wa_admin_actions") {
                    ElevatedLedgerCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Monthly Schedule (${config.timezone})",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                                TextButton(onClick = { showSettingsSheet = true }) {
                                    Text("Edit Dates")
                                }
                            }
                            Text(
                                text = "Generate: ${formatOrdinalDay(config.billGenerationDay)}  •  Send PDF: ${formatOrdinalDay(config.billSendDay)}  •  Reminder: ${formatOrdinalDay(config.paymentReminderDay)}  •  Overdue: ${formatOrdinalDay(config.overdueReminderDay)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { showBulkConfirmDialog = true },
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .weight(1.25f)
                                        .height(48.dp)
                                        .testTag("send_all_eligible_bills_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Send All Eligible (${eligibleForBulkFlats.size})",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        onGenerateMonthlyBills(
                                            targetBulkProperty,
                                            scopedFlats,
                                            selectedMonth
                                        )
                                    },
                                    enabled = !isBusy && scopedFlats.isNotEmpty(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("generate_monthly_bills_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Generate Bills", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            OutlinedButton(
                                onClick = { showTemplateConfigScreen = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("open_template_variables_config_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Configure Template Variables (${config.effectiveTemplateVariablesOrder.size} active)",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Live WhatsApp Message Preview with Real Firestore Tenant & Bill Data
                if (scopedFlats.isNotEmpty()) {
                    item(key = "wa_live_message_preview") {
                        val previewTenants = remember(scopedFlats, propertiesById, data.activeProperty) {
                            scopedFlats.map { flat ->
                                flat to (propertiesById[flat.propertyId] ?: data.activeProperty)
                            }
                        }
                        WhatsAppLiveTemplatePreviewCard(
                            tenants = previewTenants,
                            billingMonth = selectedMonth,
                            config = config,
                            isBusy = isBusy,
                            onSendIndividualBill = { flat -> onSendIndividualBill(flat, selectedMonth) },
                            onSendPaymentReminder = { flat -> onSendPaymentReminder(flat, selectedMonth) },
                            onDownloadPdf = { flat, prop -> onDownloadPdfBill(flat, prop, selectedMonth) },
                            onConfigureTenant = onEditTenantWhatsAppSettings,
                            onOpenTemplateConfig = { showTemplateConfigScreen = true },
                            billsByFlatId = billsByFlatId,
                            onGenerateBillForTenant = { flat, prop ->
                                onGenerateMonthlyBills(prop, listOf(flat), selectedMonth)
                            }
                        )
                    }
                }

                // Filters Card (Billing Month, Property, Message Status, Tenant Name)
                item(key = "wa_filters") {
                    ElevatedLedgerCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = tenantSearchQuery,
                                onValueChange = { tenantSearchQuery = it },
                                label = { Text("Filter by Tenant Name, Flat, or Mobile") },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("wa_tenant_search_input")
                            )

                            Text("Billing Month", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                availableMonths.forEach { month ->
                                    FilterChip(
                                        selected = selectedMonth == month,
                                        onClick = { selectedMonth = month },
                                        label = { Text(month) }
                                    )
                                }
                            }

                            if (data.properties.size > 1) {
                                Text("Property", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = selectedPropertyId == "ALL",
                                        onClick = { selectedPropertyId = "ALL" },
                                        label = { Text("All Properties") }
                                    )
                                    data.properties.forEach { prop ->
                                        FilterChip(
                                            selected = selectedPropertyId == prop.id,
                                            onClick = { selectedPropertyId = prop.id },
                                            label = { Text(prop.name) }
                                        )
                                    }
                                }
                            }

                            Text("Message Status", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = selectedStatusFilter == null,
                                    onClick = { selectedStatusFilter = null },
                                    label = { Text("All") }
                                )
                                WhatsAppDeliveryStatus.entries.forEach { statusOpt ->
                                    val optStyle = whatsAppStatusVisualStyle(statusOpt)
                                    FilterChip(
                                        selected = selectedStatusFilter == statusOpt,
                                        onClick = {
                                            selectedStatusFilter = if (selectedStatusFilter == statusOpt) null else statusOpt
                                        },
                                        leadingIcon = {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(optStyle.accentColor)
                                            )
                                        },
                                        label = { Text(statusOpt.label) },
                                        modifier = Modifier.testTag("wa_status_filter_${statusOpt.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }

                // Table Section Header + Color-Coded Status Legend
                item(key = "wa_table_header") {
                    val deliveredRowCount = remember(tenantRows) {
                        tenantRows.count { it.status == WhatsAppDeliveryStatus.DELIVERED }
                    }
                    val readRowCount = remember(tenantRows) {
                        tenantRows.count { it.status == WhatsAppDeliveryStatus.READ }
                    }
                    val sentRowCount = remember(tenantRows) {
                        tenantRows.count { it.status == WhatsAppDeliveryStatus.SENT }
                    }
                    val acceptedRowCount = remember(tenantRows) {
                        tenantRows.count { it.status == WhatsAppDeliveryStatus.ACCEPTED }
                    }
                    val failedRowCount = remember(tenantRows) {
                        tenantRows.count { it.status == WhatsAppDeliveryStatus.FAILED }
                    }
                    val pendingRowCount = remember(tenantRows) {
                        tenantRows.count { it.status == WhatsAppDeliveryStatus.PENDING }
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Tenant Billing & Message Log (${filteredRows.size})",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = selectedMonth,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .testTag("wa_status_legend_bar"),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusLegendBadge(
                                status = WhatsAppDeliveryStatus.DELIVERED,
                                count = deliveredRowCount,
                                selected = selectedStatusFilter == WhatsAppDeliveryStatus.DELIVERED,
                                onClick = {
                                    selectedStatusFilter =
                                        if (selectedStatusFilter == WhatsAppDeliveryStatus.DELIVERED) null
                                        else WhatsAppDeliveryStatus.DELIVERED
                                }
                            )
                            if (readRowCount > 0 || selectedStatusFilter == WhatsAppDeliveryStatus.READ) {
                                StatusLegendBadge(
                                    status = WhatsAppDeliveryStatus.READ,
                                    count = readRowCount,
                                    selected = selectedStatusFilter == WhatsAppDeliveryStatus.READ,
                                    onClick = {
                                        selectedStatusFilter =
                                            if (selectedStatusFilter == WhatsAppDeliveryStatus.READ) null
                                            else WhatsAppDeliveryStatus.READ
                                    }
                                )
                            }
                            StatusLegendBadge(
                                status = WhatsAppDeliveryStatus.SENT,
                                count = sentRowCount,
                                selected = selectedStatusFilter == WhatsAppDeliveryStatus.SENT,
                                onClick = {
                                    selectedStatusFilter =
                                        if (selectedStatusFilter == WhatsAppDeliveryStatus.SENT) null
                                        else WhatsAppDeliveryStatus.SENT
                                }
                            )
                            if (acceptedRowCount > 0 || selectedStatusFilter == WhatsAppDeliveryStatus.ACCEPTED) {
                                StatusLegendBadge(
                                    status = WhatsAppDeliveryStatus.ACCEPTED,
                                    count = acceptedRowCount,
                                    selected = selectedStatusFilter == WhatsAppDeliveryStatus.ACCEPTED,
                                    onClick = {
                                        selectedStatusFilter =
                                            if (selectedStatusFilter == WhatsAppDeliveryStatus.ACCEPTED) null
                                            else WhatsAppDeliveryStatus.ACCEPTED
                                    }
                                )
                            }
                            StatusLegendBadge(
                                status = WhatsAppDeliveryStatus.FAILED,
                                count = failedRowCount,
                                selected = selectedStatusFilter == WhatsAppDeliveryStatus.FAILED,
                                onClick = {
                                    selectedStatusFilter =
                                        if (selectedStatusFilter == WhatsAppDeliveryStatus.FAILED) null
                                        else WhatsAppDeliveryStatus.FAILED
                                }
                            )
                            StatusLegendBadge(
                                status = WhatsAppDeliveryStatus.PENDING,
                                count = pendingRowCount,
                                selected = selectedStatusFilter == WhatsAppDeliveryStatus.PENDING,
                                onClick = {
                                    selectedStatusFilter =
                                        if (selectedStatusFilter == WhatsAppDeliveryStatus.PENDING) null
                                        else WhatsAppDeliveryStatus.PENDING
                                }
                            )
                        }
                    }
                }

                if (filteredRows.isEmpty()) {
                    item(key = "wa_empty") {
                        ElevatedLedgerCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "No matching tenants for this filter",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "Add active tenants and enable their WhatsApp opt-in settings to start automated PDF billing.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                } else {
                    items(filteredRows, key = { it.flat.id }) { row ->
                        TenantWhatsAppRowCard(
                            row = row,
                            isBusy = isBusy,
                            onSendIndividualBill = {
                                onSendIndividualBill(row.flat, row.billingMonth)
                            },
                            onPreviewMessage = {
                                previewTarget = row.flat to row.property
                            },
                            onResendFailed = { failedMsg ->
                                onResendFailedMessage(failedMsg.id)
                            },
                            onSendPaymentReminder = {
                                onSendPaymentReminder(row.flat, row.billingMonth)
                            },
                            onDownloadPdf = {
                                onDownloadPdfBill(row.flat, row.property, row.billingMonth)
                            },
                            onViewHistory = {
                                historyTarget = row
                            },
                            onConfigureTenant = {
                                onEditTenantWhatsAppSettings(row.flat)
                            }
                        )
                    }
                }

                item(key = "wa_bottom_spacer") {
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }

    if (showSettingsSheet) {
        WhatsAppScheduleSettingsSheet(
            config = config,
            onSaveConfig = onSaveConfig,
            onDismiss = { showSettingsSheet = false }
        )
    }

    if (showBulkConfirmDialog) {
        WhatsAppBulkConfirmDialog(
            eligibleCount = eligibleForBulkFlats.size,
            totalActiveCount = totalActiveTenants,
            billingMonth = selectedMonth,
            propertyName = if (selectedPropertyId == "ALL") "All Properties" else targetBulkProperty.name,
            testMode = config.testMode,
            testPhoneNumber = config.testPhoneNumber,
            onConfirmSend = {
                showBulkConfirmDialog = false
                onSendAllEligibleBills(
                    if (selectedPropertyId == "ALL") "" else selectedPropertyId,
                    selectedMonth
                )
            },
            onDismiss = { showBulkConfirmDialog = false }
        )
    }

    previewTarget?.let { (flat, prop) ->
        WhatsAppMessagePreviewDialog(
            flat = flat,
            property = prop,
            billingMonth = selectedMonth,
            templateName = config.billTemplateName,
            onDownloadPdf = { onDownloadPdfBill(flat, prop, selectedMonth) },
            onSendIndividualBill = { onSendIndividualBill(flat, selectedMonth) },
            onDismiss = { previewTarget = null },
            config = config,
            onSendPaymentReminder = { onSendPaymentReminder(flat, selectedMonth) },
            billRecord = billsByFlatId[flat.id],
            onGenerateBillForTenant = {
                onGenerateMonthlyBills(prop, listOf(flat), selectedMonth)
            }
        )
    }

    historyTarget?.let { target ->
        WhatsAppTenantHistorySheet(
            tenantName = target.flat.tenantName,
            unitLabel = "${target.property.name} • ${target.flat.unitCategoryEnum.unitPrefix} ${target.flat.flatNumber}",
            messages = target.allTenantMessages,
            onResendFailed = { msg -> onResendFailedMessage(msg.id) },
            onDismiss = { historyTarget = null }
        )
    }
}

@Composable
private fun TenantWhatsAppRowCard(
    row: TenantAutomationRow,
    isBusy: Boolean,
    onSendIndividualBill: () -> Unit,
    onPreviewMessage: () -> Unit,
    onResendFailed: (WhatsAppMessageLog) -> Unit,
    onSendPaymentReminder: () -> Unit,
    onDownloadPdf: () -> Unit,
    onViewHistory: () -> Unit,
    onConfigureTenant: () -> Unit
) {
    val flat = row.flat
    val latest = row.latestMessage
    val failedMsg = row.allTenantMessages.firstOrNull {
        it.deliveryStatusEnum == WhatsAppDeliveryStatus.FAILED
    }
    val phoneDisplay = flat.validatedWhatsAppE164
        ?: flat.effectiveWhatsAppNumberRaw.ifBlank { "No WhatsApp number" }
    val sentDateLabel = formatShortTimestamp(
        maxOf(latest?.sentAtMillis ?: 0L, latest?.failedAtMillis ?: 0L)
    )

    val statusStyle = whatsAppStatusVisualStyle(row.status)

    ElevatedLedgerCard(
        accentColor = statusStyle.accentColor,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("wa_tenant_row_${flat.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Row 1: Tenant Name, Unit, Property, and Color-Coded Message Status Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = flat.tenantName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${row.property.name} • ${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                DeliveryStatusPill(
                    status = row.status,
                    isTest = latest?.isTestMessage == true
                )
            }

            // Row 2: Structured Table Columns (Mobile | Bill Month | Bill Amount | Message Status & Sent Date)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (row.status == WhatsAppDeliveryStatus.FAILED) {
                        statusStyle.borderColor.copy(alpha = 0.7f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1.2f)) {
                            Text("Mobile Number", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            Text(phoneDisplay, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                        }
                        Column(modifier = Modifier.weight(0.9f)) {
                            Text("Bill Month", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            Text(row.billingMonth, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1.2f)) {
                            Text("Bill Amount", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            Text(
                                text = "${formatInr(row.billAmount)} ${if (flat.isRentSettled) "(Paid)" else "(Due)"}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (flat.isRentSettled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Column(modifier = Modifier.weight(0.9f)) {
                            Text("Message Status", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(statusStyle.accentColor)
                                )
                                Text(
                                    text = row.status.label,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = statusStyle.contentColor
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Sent Date: $sentDateLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        if (latest != null) {
                            Text(
                                text = latest.messageTypeEnum.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = statusStyle.contentColor
                            )
                        }
                    }
                }
            }

            // Eligibility / Opt-in Notice if tenant hasn't opted in
            if (!flat.isWhatsAppEligibleForBills) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = SoftSlateBadge,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = when {
                                flat.validatedWhatsAppE164 == null -> "Valid WhatsApp mobile number required"
                                !flat.whatsappOptIn -> "Tenant WhatsApp consent opt-in not enabled"
                                else -> "WhatsApp notifications disabled for this tenant"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onConfigureTenant) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Configure")
                        }
                    }
                }
            }

            // Failed Error Detail Banner
            if (failedMsg != null && failedMsg.errorMessage.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ErrorContainerLight,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = OnErrorContainerLight,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${failedMsg.errorCode.ifBlank { "ERROR" }}: ${failedMsg.errorMessage}",
                            style = MaterialTheme.typography.labelSmall,
                            color = OnErrorContainerLight,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Action Buttons (all required Section 6 Admin Actions, scrollable cleanly without overflow)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onSendIndividualBill,
                    enabled = !isBusy && flat.isWhatsAppEligibleForBills,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("send_individual_bill_${flat.id}")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Send Bill")
                }

                OutlinedButton(
                    onClick = onPreviewMessage,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("preview_whatsapp_msg_${flat.id}")
                ) {
                    Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Preview")
                }

                if (failedMsg != null) {
                    OutlinedButton(
                        onClick = { onResendFailed(failedMsg) },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("resend_failed_msg_${flat.id}")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Resend Failed")
                    }
                }

                OutlinedButton(
                    onClick = onSendPaymentReminder,
                    enabled = !isBusy && flat.isWhatsAppEligibleForReminders,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("send_payment_reminder_${flat.id}")
                ) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(if (flat.isRentSettled) "Paid" else "Reminder")
                }

                OutlinedButton(
                    onClick = onDownloadPdf,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("download_pdf_bill_${flat.id}")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Download PDF")
                }

                OutlinedButton(
                    onClick = onViewHistory,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("view_msg_history_${flat.id}")
                ) {
                    Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("History (${row.allTenantMessages.size})")
                }
            }
        }
    }
}

@Composable
private fun StatusLegendBadge(
    status: WhatsAppDeliveryStatus,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    val style = whatsAppStatusVisualStyle(status)
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) style.accentColor else style.containerColor,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) style.accentColor else style.borderColor
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .testTag("wa_legend_${status.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (selected) Color.White else style.accentColor)
            )
            Icon(
                imageVector = style.icon,
                contentDescription = null,
                tint = if (selected) Color.White else style.contentColor,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = "${status.label} ($count)",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (selected) Color.White else style.contentColor
            )
        }
    }
}

@Composable
private fun WhatsAppKpiTile(
    label: String,
    value: String,
    indicatorColor: Color? = null,
    modifier: Modifier = Modifier
) {
    FrostedHeroStatTile(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (indicatorColor != null) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(indicatorColor)
                    )
                }
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

