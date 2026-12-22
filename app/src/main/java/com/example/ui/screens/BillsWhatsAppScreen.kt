package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ElectricityDiscom
import com.example.data.IndiaElectricityCatalog
import com.example.data.RentLedgerRepository
import com.example.data.model.BillDispatchStatus
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyConfig
import com.example.data.model.UnitCategory
import com.example.ui.DispatchQueueFilter
import com.example.ui.RentLedgerDashboardData
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.ElevatedLedgerCard
import com.example.ui.components.EmeraldHeroCard
import com.example.ui.components.FrostedHeroStatTile
import com.example.ui.components.UpiQrScannerDialog
import com.example.ui.components.emeraldHeroBrush
import com.example.ui.components.formatInr
import com.example.ui.theme.AiAccentIndigo
import com.example.ui.theme.AiBadgeBg
import com.example.ui.theme.ErrorContainerLight
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.HeroGlassBorder
import com.example.ui.theme.HeroGlassFill
import com.example.ui.theme.MintFixed
import com.example.ui.theme.OnErrorContainerLight
import com.example.ui.theme.OnMintFixed
import com.example.ui.theme.OnSoftLavenderBadge
import com.example.ui.theme.OnSoftSlateBadge
import com.example.ui.theme.SoftLavenderBadge
import com.example.ui.theme.SoftMintBadge
import com.example.ui.theme.SoftSlateBadge
import com.example.ui.theme.WhatsAppBubbleTint
import com.example.ui.theme.WhatsAppCanvas
import androidx.compose.runtime.LaunchedEffect
import com.example.notifications.AutoBillSmsDispatcher
import com.example.notifications.AutoReminderChannel
import com.example.notifications.RentDueCalculator
import com.example.ui.theme.WhatsAppGreenAccent
import com.example.util.PlatformActions

/**
 * Clean, manual-only Monthly Bills & Sharing screen.
 * Allows the landlord to generate monthly bills, record manual electricity meter readings,
 * preview bill messages, share via WhatsApp or SMS, view receipts, and mark rent received.
 */
@Composable
fun BillsWhatsAppScreen(
    data: RentLedgerDashboardData,
    queueFilter: DispatchQueueFilter,
    onCycleQueueFilter: () -> Unit,
    onOpenNewCycleModal: () -> Unit,
    onSyncAllUscs: () -> Unit = {},
    onDispatchBill: (FlatUnit, String) -> Unit,
    onSendRentReminder: (FlatUnit, String) -> Unit = { _, _ -> },
    onOpenTsspdclModal: (FlatUnit) -> Unit,
    onViewDispatchReceipt: (FlatUnit) -> Unit,
    onDraftNoticeWithAi: (FlatUnit) -> Unit = {},
    onOpenElectricityBoardPicker: () -> Unit = {},
    onCollectRent: (FlatUnit) -> Unit = {},
    onOpenAutoGenerateSheet: () -> Unit = {},
    onOpenDiscomSmsSync: () -> Unit = {},
    onOpenCommonCurrentModal: () -> Unit = {},
    discomListenerEnabled: Boolean = false,
    overdueAutoReminderEnabled: Boolean = true,
    preferredReminderChannel: AutoReminderChannel = AutoReminderChannel.WHATSAPP,
    overdueSentFlatIds: Set<String> = emptySet(),
    openOverdueQueueInitially: Boolean = false,
    onToggleOverdueAutoReminder: (Boolean) -> Unit = {},
    onSelectReminderChannel: (AutoReminderChannel) -> Unit = {},
    autoSmsPermissionGranted: Boolean = false,
    ownerPhoneNumber: String = "",
    onToggleAutoSmsOnGenerate: (Boolean) -> Unit = {},
    onRequestSmsPermission: () -> Unit = {},
    onOpenPropertySettings: () -> Unit = {}
) {
    var reminderTargetFlat by remember { mutableStateOf<FlatUnit?>(null) }
    var showOverdueQueueDialog by remember { mutableStateOf(false) }
    var showQrScannerDialog by remember { mutableStateOf(false) }
    var qrScannerTargetFlat by remember { mutableStateOf<FlatUnit?>(null) }
    val activeDiscom = remember(
        data.activeProperty.electricityBoardId,
        data.activeProperty.electricityState,
        data.activeProperty.address,
        data.activeProperty.name
    ) {
        IndiaElectricityCatalog.resolveForProperty(data.activeProperty)
    }

    val occupiedFlats = remember(data.flats) {
        data.flats.filter { it.flatStatusEnum != FlatStatus.VACANT }
    }

    val overdueFlats = remember(occupiedFlats, data.activeProperty.cycleMonth) {
        occupiedFlats.filter { flat ->
            !flat.isRentSettled &&
                RentDueCalculator.isPastDueDate(flat, data.activeProperty.cycleMonth)
        }
    }

    LaunchedEffect(openOverdueQueueInitially, overdueFlats.size) {
        if (openOverdueQueueInitially && overdueFlats.isNotEmpty()) {
            showOverdueQueueDialog = true
        }
    }

    val propertyUnitType = data.activeProperty.propertyUnitTypeEnum
    val residentialOccupied = remember(occupiedFlats) {
        occupiedFlats.filter { it.unitCategoryEnum == UnitCategory.RESIDENTIAL }
    }

    val commercialOccupied = remember(occupiedFlats) {
        occupiedFlats.filter { it.unitCategoryEnum == UnitCategory.COMMERCIAL }
    }

    var selectedCategory by rememberSaveable {
        mutableStateOf(
            propertyUnitType.coerceCategory(
                if (residentialOccupied.isEmpty() && commercialOccupied.isNotEmpty()) {
                    UnitCategory.COMMERCIAL
                } else {
                    UnitCategory.RESIDENTIAL
                }
            )
        )
    }

    LaunchedEffect(data.activeProperty.id, propertyUnitType) {
        val coerced = propertyUnitType.coerceCategory(selectedCategory)
        if (coerced != selectedCategory) {
            selectedCategory = coerced
        }
    }

    val effectiveCategory = propertyUnitType.coerceCategory(selectedCategory)

    val activeCategoryFlats = remember(effectiveCategory, residentialOccupied, commercialOccupied) {
        if (effectiveCategory == UnitCategory.COMMERCIAL) commercialOccupied else residentialOccupied
    }

    val totalCycleBilled = remember(occupiedFlats) {
        occupiedFlats.sumOf { it.totalPayableBill }
    }

    val previewPool = activeCategoryFlats

    var selectedPreviewFlatId by remember(previewPool) {
        mutableStateOf(
            previewPool.firstOrNull { !it.isRentSettled }?.id ?: previewPool.firstOrNull()?.id
        )
    }

    val previewFlat = remember(previewPool, selectedPreviewFlatId) {
        previewPool.firstOrNull { it.id == selectedPreviewFlatId } ?: previewPool.firstOrNull()
    }

    val filteredQueue = remember(activeCategoryFlats, queueFilter) {
        when (queueFilter) {
            DispatchQueueFilter.ALL -> activeCategoryFlats
            DispatchQueueFilter.PENDING_SEND -> activeCategoryFlats.filter { it.dispatchStatusEnum == BillDispatchStatus.PENDING_SEND }
            DispatchQueueFilter.UNOPENED -> activeCategoryFlats.filter { it.dispatchStatusEnum == BillDispatchStatus.UNOPENED }
            DispatchQueueFilter.DELIVERED -> activeCategoryFlats.filter { it.dispatchStatusEnum == BillDispatchStatus.DELIVERED }
            DispatchQueueFilter.PAID -> activeCategoryFlats.filter { it.isRentSettled }
        }
    }

    AtmosphericBackdrop(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .testTag("bills_whatsapp_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "bills_hero") {
                    BillsSummaryHeroCard(
                        property = data.activeProperty,
                        occupiedCount = occupiedFlats.size,
                        totalCycleBilled = totalCycleBilled,
                        pendingRentTotal = data.pendingRentTotal,
                        paidFlatsCount = data.paidFlatsCount,
                        onOpenNewCycleModal = onOpenNewCycleModal,
                        onOpenAutoGenerateSheet = onOpenAutoGenerateSheet
                    )
                }

                // 3 Quick Shortcut Buttons (Manual Tariff, Common Current Bill, TGSPDCL Messages Sync)
                item(key = "bills_quick_shortcuts") {
                    val activeProp = data.activeProperty
                    val billScope = activeProp.commonBillScopeEnum
                    val scopedFlats = remember(data.flats, billScope) {
                        RentLedgerRepository.filterFlatsForCommonBillScope(data.flats, billScope)
                    }
                    val currentPerFlat = remember(
                        activeProp.commonCurrentBillTotal,
                        activeProp.commonCurrentBillSplitEqual,
                        scopedFlats
                    ) {
                        val storedFlatShare = scopedFlats.firstOrNull { it.commonElectricityAmount > 0L }
                            ?.commonElectricityAmount
                        when {
                            storedFlatShare != null -> storedFlatShare
                            activeProp.commonCurrentBillTotal > 0L -> RentLedgerRepository.computeCommonCurrentPerFlat(
                                amountInput = activeProp.commonCurrentBillTotal,
                                occupiedCount = scopedFlats.size,
                                splitEqually = activeProp.commonCurrentBillSplitEqual
                            )
                            else -> 0L
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BillsQuickActionTile(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("bills_quick_manual_tariff"),
                            icon = Icons.Rounded.Public,
                            title = "Manual Tariff",
                            subtitle = activeDiscom.shortName,
                            iconBg = SoftLavenderBadge,
                            iconTint = OnSoftLavenderBadge,
                            highlighted = false,
                            onClick = onOpenElectricityBoardPicker
                        )
                        BillsQuickActionTile(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("bills_quick_common_current"),
                            icon = Icons.Rounded.ElectricBolt,
                            title = "Common Bill",
                            subtitle = if (currentPerFlat > 0L) "${formatInr(currentPerFlat)}/flat" else "Current Bill",
                            iconBg = HeroGlassFill,
                            iconTint = MintFixed,
                            highlighted = true,
                            onClick = onOpenCommonCurrentModal
                        )
                        BillsQuickActionTile(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("bills_quick_discom_sync"),
                            icon = Icons.Rounded.Sync,
                            title = "${activeDiscom.shortName} Sync",
                            subtitle = if (discomListenerEnabled) "Msgs • LIVE" else "Messages",
                            iconBg = SoftMintBadge,
                            iconTint = MaterialTheme.colorScheme.primary,
                            highlighted = false,
                            onClick = onOpenDiscomSmsSync
                        )
                    }
                }

                item(key = "bill_preview_tabbed_card") {
                    TabbedBillMessagePreviewContainer(
                        selectedCategory = effectiveCategory,
                        residentialCount = residentialOccupied.size,
                        commercialCount = commercialOccupied.size,
                        propertyUnitType = propertyUnitType,
                        onSelectCategory = { selectedCategory = propertyUnitType.coerceCategory(it) }
                    ) {
                        if (previewFlat != null) {
                            ManualBillPreviewContent(
                                property = data.activeProperty,
                                activeDiscom = activeDiscom,
                                occupiedFlats = previewPool,
                                previewFlat = previewFlat,
                                autoSmsPermissionGranted = autoSmsPermissionGranted,
                                ownerPhoneNumber = ownerPhoneNumber,
                                onToggleAutoSmsOnGenerate = onToggleAutoSmsOnGenerate,
                                onRequestSmsPermission = onRequestSmsPermission,
                                onSelectPreviewFlat = { selectedPreviewFlatId = it.id },
                                onSendWhatsApp = { onDispatchBill(previewFlat, "WhatsApp") },
                                onSendSms = { onDispatchBill(previewFlat, "SMS") },
                                onOpenRentReminder = { reminderTargetFlat = previewFlat },
                                onOpenUpiQr = {
                                    qrScannerTargetFlat = previewFlat
                                    showQrScannerDialog = true
                                }
                            )
                        } else {
                            val isCommercial = selectedCategory == UnitCategory.COMMERCIAL
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (isCommercial) {
                                        "No Commercial Bills to Preview"
                                    } else {
                                        "No Residential Bills to Preview"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isCommercial) {
                                        "Add occupied commercial shops in the Tenants tab to preview and send monthly bills."
                                    } else {
                                        "Add occupied residential flats in the Tenants tab to preview and send monthly bills."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                item(key = "bills_queue_header") {
                    val categoryLabel = if (selectedCategory == UnitCategory.COMMERCIAL) {
                        "Commercial"
                    } else {
                        "Residential"
                    }
                    val categoryNoun = if (selectedCategory == UnitCategory.COMMERCIAL) {
                        if (activeCategoryFlats.size == 1) "shop" else "shops"
                    } else {
                        if (activeCategoryFlats.size == 1) "flat" else "flats"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$categoryLabel Tenant Bills",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${filteredQueue.size} of ${activeCategoryFlats.size} $categoryNoun • Tap a tenant to view bill",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onCycleQueueFilter)
                                .testTag("bills_filter_chip"),
                            shape = RoundedCornerShape(12.dp),
                            color = SoftSlateBadge,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FilterList,
                                    contentDescription = "Filter tenant bills",
                                    tint = OnSoftSlateBadge,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = queueFilter.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = OnSoftSlateBadge
                                )
                            }
                        }
                    }
                }

                if (occupiedFlats.isEmpty()) {
                    item(key = "bills_empty_no_tenants") {
                        EmptyBillsStateCard(
                            title = "No tenant bills yet",
                            subtitle = "Add occupied flats or shops in the Tenants tab to calculate monthly rent and share bills via WhatsApp or SMS."
                        )
                    }
                } else if (activeCategoryFlats.isEmpty()) {
                    item(key = "bills_empty_category_${selectedCategory.name}") {
                        val isCommercial = selectedCategory == UnitCategory.COMMERCIAL
                        EmptyBillsStateCard(
                            title = if (isCommercial) "No commercial shop bills" else "No residential flat bills",
                            subtitle = if (isCommercial) {
                                "Add occupied commercial shops in the Tenants tab or switch to Residential to view flat bills."
                            } else {
                                "Add occupied residential flats in the Tenants tab or switch to Commercial to view shop bills."
                            }
                        )
                    }
                } else if (filteredQueue.isEmpty()) {
                    item(key = "bills_empty_filter_${selectedCategory.name}") {
                        EmptyBillsStateCard(
                            title = "No bills match \"${queueFilter.label}\"",
                            subtitle = "Tap the filter button above to view all ${if (selectedCategory == UnitCategory.COMMERCIAL) "commercial" else "residential"} tenant bills."
                        )
                    }
                } else {
                    items(
                        items = filteredQueue,
                        key = { "${selectedCategory.name}_${it.id.ifBlank { it.flatNumber }}" }
                    ) { flat ->
                        val isPastDue = !flat.isRentSettled &&
                            RentDueCalculator.isPastDueDate(flat, data.activeProperty.cycleMonth)
                        val autoReminderSent = flat.id in overdueSentFlatIds
                        TenantBillItemCard(
                            flat = flat,
                            activeDiscom = activeDiscom,
                            isPastDue = isPastDue,
                            autoReminderSent = autoReminderSent,
                            dueDateText = PlatformActions.resolveBillDueDateText(flat, data.activeProperty.cycleMonth),
                            onCollectRent = { onCollectRent(flat) },
                            onOpenRentReminder = { reminderTargetFlat = flat },
                            onSendWhatsApp = { onDispatchBill(flat, "WhatsApp") },
                            onSendSms = { onDispatchBill(flat, "SMS") },
                            onEditElectricity = { onOpenTsspdclModal(flat) },
                            onViewReceipt = { onViewDispatchReceipt(flat) },
                            onShowUpiQr = {
                                qrScannerTargetFlat = flat
                                showQrScannerDialog = true
                            }
                        )
                    }
                }

                item(key = "bills_bottom_spacer") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }

    reminderTargetFlat?.let { targetFlat ->
        RentReminderDialog(
            property = data.activeProperty,
            flat = targetFlat,
            onSendWhatsApp = { onSendRentReminder(targetFlat, "WhatsApp") },
            onSendSms = { onSendRentReminder(targetFlat, "SMS") },
            onDismiss = { reminderTargetFlat = null }
        )
    }

    if (showOverdueQueueDialog && overdueFlats.isNotEmpty()) {
        OverdueReminderQueueDialog(
            property = data.activeProperty,
            overdueFlats = overdueFlats,
            sentFlatIds = overdueSentFlatIds,
            preferredChannel = preferredReminderChannel,
            onSendReminder = { flat, channel -> onSendRentReminder(flat, channel) },
            onDismiss = { showOverdueQueueDialog = false }
        )
    }

    if (showQrScannerDialog) {
        UpiQrScannerDialog(
            property = data.activeProperty,
            flat = qrScannerTargetFlat,
            onConfigureUpiId = onOpenPropertySettings,
            onDismiss = {
                showQrScannerDialog = false
                qrScannerTargetFlat = null
            }
        )
    }
}

@Composable
private fun BillsSummaryHeroCard(
    property: PropertyConfig,
    occupiedCount: Int,
    totalCycleBilled: Long,
    pendingRentTotal: Long,
    paidFlatsCount: Int,
    onOpenNewCycleModal: () -> Unit,
    onOpenAutoGenerateSheet: () -> Unit
) {
    EmeraldHeroCard {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = HeroGlassFill,
                        border = BorderStroke(1.dp, HeroGlassBorder),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                                contentDescription = null,
                                tint = MintFixed,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Monthly Bills",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${property.name} • $occupiedCount active unit(s)",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.84f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = HeroGlassFill,
                    border = BorderStroke(1.dp, HeroGlassBorder)
                ) {
                    Text(
                        text = property.cycleMonth.ifBlank { "Current Cycle" },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MintFixed,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FrostedHeroStatTile(modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
                        Text(
                            text = "Cycle Billed",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = formatInr(totalCycleBilled),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                FrostedHeroStatTile(modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
                        Text(
                            text = "Pending",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = formatInr(pendingRentTotal),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                FrostedHeroStatTile(modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
                        Text(
                            text = "Settled",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "$paidFlatsCount/$occupiedCount",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MintFixed,
                            maxLines = 1
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onOpenNewCycleModal,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("bills_generate_cycle_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MintFixed,
                        contentColor = OnMintFixed
                    )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Create New Month Bills",
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = onOpenAutoGenerateSheet,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("bills_auto_generate_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, HeroGlassBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EventRepeat,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (property.autoDispatchEnabled) {
                            "Auto-Generate Bills • ${property.autoDispatchDayOrdinal} of Month"
                        } else {
                            "Auto-Generate Bills • Manual Mode"
                        },
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun BillsQuickActionTile(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    title: String,
    subtitle: String,
    iconBg: Color,
    iconTint: Color,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    val contentColor = if (highlighted) {
        Color.White
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val subColor = if (highlighted) {
        MintFixed
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (highlighted) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        border = if (!highlighted) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = if (highlighted) 6.dp else 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (highlighted) Modifier.background(emeraldHeroBrush()) else Modifier
                )
                .padding(vertical = 15.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(21.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = subColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TabbedBillMessagePreviewContainer(
    selectedCategory: UnitCategory,
    residentialCount: Int,
    commercialCount: Int,
    propertyUnitType: com.example.data.model.PropertyUnitType = com.example.data.model.PropertyUnitType.BOTH,
    onSelectCategory: (UnitCategory) -> Unit,
    content: @Composable () -> Unit
) {
    val activeBg = MaterialTheme.colorScheme.surfaceContainerLowest
    val inactiveBg = MaterialTheme.colorScheme.surfaceContainerLow
    val borderColor = MaterialTheme.colorScheme.outline
    val inactiveHairline = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bill_preview_tabbed_container")
    ) {
        // Attached Folder-Style Tabs Bar (matches reference design)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("bills_category_tabs")
        ) {
            if (propertyUnitType.includesResidential) {
                AttachedFolderTab(
                    label = "Residential",
                    count = residentialCount,
                    selected = selectedCategory == UnitCategory.RESIDENTIAL,
                    isLeftTab = true,
                    activeBg = activeBg,
                    inactiveBg = inactiveBg,
                    borderColor = borderColor,
                    inactiveHairline = inactiveHairline,
                    onClick = { onSelectCategory(UnitCategory.RESIDENTIAL) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tenant_category_tab_residential")
                )
            }
            if (propertyUnitType.includesCommercial) {
                AttachedFolderTab(
                    label = "Commercial",
                    count = commercialCount,
                    selected = selectedCategory == UnitCategory.COMMERCIAL,
                    isLeftTab = !propertyUnitType.includesResidential,
                    activeBg = activeBg,
                    inactiveBg = inactiveBg,
                    borderColor = borderColor,
                    inactiveHairline = inactiveHairline,
                    onClick = { onSelectCategory(UnitCategory.COMMERCIAL) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tenant_category_tab_commercial")
                )
            }
        }

        // Connected Bill Message Preview Content Panel
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(activeBg)
                .drawBehind {
                    val stroke = 1.25.dp.toPx()
                    val half = stroke / 2f
                    // Left border
                    drawLine(
                        color = borderColor,
                        start = Offset(half, 0f),
                        end = Offset(half, size.height),
                        strokeWidth = stroke
                    )
                    // Right border
                    drawLine(
                        color = borderColor,
                        start = Offset(size.width - half, 0f),
                        end = Offset(size.width - half, size.height),
                        strokeWidth = stroke
                    )
                    // Bottom border
                    drawLine(
                        color = borderColor,
                        start = Offset(0f, size.height - half),
                        end = Offset(size.width, size.height - half),
                        strokeWidth = stroke
                    )
                }
                .padding(16.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun AttachedFolderTab(
    label: String,
    count: Int,
    selected: Boolean,
    isLeftTab: Boolean,
    activeBg: Color,
    inactiveBg: Color,
    borderColor: Color,
    inactiveHairline: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .background(if (selected) activeBg else inactiveBg)
            .drawBehind {
                val stroke = 1.25.dp.toPx()
                val half = stroke / 2f
                val subtleStroke = 1.dp.toPx()
                val subtleHalf = subtleStroke / 2f

                if (selected) {
                    // Active tab: crisp top, left, and right borders; open bottom to connect with panel
                    drawLine(
                        color = borderColor,
                        start = Offset(0f, half),
                        end = Offset(size.width, half),
                        strokeWidth = stroke
                    )
                    drawLine(
                        color = borderColor,
                        start = Offset(half, 0f),
                        end = Offset(half, size.height),
                        strokeWidth = stroke
                    )
                    drawLine(
                        color = borderColor,
                        start = Offset(size.width - half, 0f),
                        end = Offset(size.width - half, size.height),
                        strokeWidth = stroke
                    )
                } else {
                    // Inactive tab: subtle outer top & outer side hairline, crisp bottom seam border
                    drawLine(
                        color = inactiveHairline,
                        start = Offset(0f, subtleHalf),
                        end = Offset(size.width, subtleHalf),
                        strokeWidth = subtleStroke
                    )
                    if (isLeftTab) {
                        drawLine(
                            color = inactiveHairline,
                            start = Offset(subtleHalf, 0f),
                            end = Offset(subtleHalf, size.height),
                            strokeWidth = subtleStroke
                        )
                    } else {
                        drawLine(
                            color = inactiveHairline,
                            start = Offset(size.width - subtleHalf, 0f),
                            end = Offset(size.width - subtleHalf, size.height),
                            strokeWidth = subtleStroke
                        )
                    }
                    drawLine(
                        color = borderColor,
                        start = Offset(0f, size.height - half),
                        end = Offset(size.width, size.height - half),
                        strokeWidth = stroke
                    )
                }
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Surface(
                shape = CircleShape,
                color = if (selected) {
                    SoftMintBadge
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                }
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
private fun ManualBillPreviewContent(
    property: PropertyConfig,
    @Suppress("UNUSED_PARAMETER") activeDiscom: ElectricityDiscom,
    occupiedFlats: List<FlatUnit>,
    previewFlat: FlatUnit,
    autoSmsPermissionGranted: Boolean,
    @Suppress("UNUSED_PARAMETER") ownerPhoneNumber: String,
    @Suppress("UNUSED_PARAMETER") onToggleAutoSmsOnGenerate: (Boolean) -> Unit,
    @Suppress("UNUSED_PARAMETER") onRequestSmsPermission: () -> Unit,
    onSelectPreviewFlat: (FlatUnit) -> Unit,
    onSendWhatsApp: () -> Unit,
    onSendSms: () -> Unit,
    onOpenRentReminder: () -> Unit,
    onOpenUpiQr: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Bill Message Preview",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Preview and share manually via WhatsApp or SMS",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (occupiedFlats.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                occupiedFlats.forEach { flat ->
                    val selected = flat.id == previewFlat.id
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectPreviewFlat(flat) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else SoftSlateBadge,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Text(
                            text = "${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) Color.White else OnSoftSlateBadge,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = WhatsAppCanvas
            ) {
                Surface(
                    modifier = Modifier.padding(10.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = WhatsAppBubbleTint,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Dear ${previewFlat.tenantName.ifBlank { "Resident" }},",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${previewFlat.unitCategoryEnum.unitPrefix} ${previewFlat.flatNumber} • ${property.name} (${property.cycleMonth})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 4.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        PreviewLineItem("Monthly Rent", formatInr(previewFlat.monthlyRent))
                        if (previewFlat.effectiveCommonElectricityForBill > 0L) {
                            PreviewLineItem(
                                "Common Current (Residential)",
                                formatInr(previewFlat.effectiveCommonElectricityForBill)
                            )
                        }
                        if (previewFlat.waterBillAmount > 0L) {
                            PreviewLineItem("Water Charges", formatInr(previewFlat.waterBillAmount))
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 4.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        val previewDueDateText = remember(previewFlat.nextDueLabel, property.cycleMonth) {
                            PlatformActions.resolveBillDueDateText(previewFlat, property.cycleMonth)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Total Payable",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = formatInr(
                                    if (previewFlat.effectivePendingAmount > 0L) {
                                        previewFlat.effectivePendingAmount
                                    } else {
                                        previewFlat.totalPayableBill
                                    }
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp)
                                .testTag("bill_preview_due_date"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarToday,
                                    contentDescription = "Rent due date",
                                    tint = if (previewFlat.isRentSettled) MaterialTheme.colorScheme.primary else ErrorRed,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Due Date",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = previewDueDateText,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (previewFlat.isRentSettled) MaterialTheme.colorScheme.primary else ErrorRed
                            )
                        }
                        if (property.upiId.isNotBlank()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "UPI: ${property.upiId}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WhatsAppGreenAccent,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(onClick = onOpenUpiQr)
                                        .testTag("preview_upi_qr_badge"),
                                    shape = RoundedCornerShape(8.dp),
                                    color = SoftMintBadge
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.QrCode2,
                                            contentDescription = "Open UPI QR scanner",
                                            tint = OnMintFixed,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "QR",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = OnMintFixed
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = onSendWhatsApp,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("preview_send_whatsapp_button"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WhatsAppGreenAccent,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "WhatsApp",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onSendSms,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("preview_send_sms_button"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sms,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (autoSmsPermissionGranted) "Auto SMS" else "SMS",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onOpenRentReminder,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("preview_rent_reminder_button"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = "Rent reminder",
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Reminder",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            FilledTonalButton(
                onClick = onOpenUpiQr,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("preview_upi_qr_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = SoftMintBadge,
                    contentColor = OnMintFixed
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.QrCode2,
                    contentDescription = "Show or share UPI QR code",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Show / Share UPI QR Code",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
}

@Composable
private fun PreviewLineItem(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun TenantBillItemCard(
    flat: FlatUnit,
    activeDiscom: ElectricityDiscom,
    isPastDue: Boolean = false,
    autoReminderSent: Boolean = false,
    dueDateText: String = "",
    onCollectRent: () -> Unit,
    onOpenRentReminder: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onSendWhatsApp: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onSendSms: () -> Unit,
    onEditElectricity: () -> Unit,
    onViewReceipt: () -> Unit,
    onShowUpiQr: () -> Unit
) {
    val isSettled = flat.isRentSettled
    val pendingDue = flat.effectivePendingAmount
    var expanded by remember(flat.id) { mutableStateOf(false) }

    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "bill_accordion_chevron_${flat.id}"
    )

    ElevatedLedgerCard(
        accentColor = if (isSettled) MaterialTheme.colorScheme.primary else ErrorRed
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Clickable Accordion Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .minimumInteractiveComponentSize()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("bill_card_accordion_${flat.flatNumber}"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSettled) SoftMintBadge else ErrorContainerLight,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = flat.flatNumber,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (isSettled) OnMintFixed else OnErrorContainerLight,
                                maxLines = 1
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = flat.tenantName.ifBlank { "Tenant (${flat.flatNumber})" },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildString {
                                append("${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber}")
                                if (flat.tenantPhone.isNotBlank()) {
                                    append(" • ${flat.tenantPhone}")
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isPastDue) {
                            Surface(
                                shape = CircleShape,
                                color = if (autoReminderSent) SoftMintBadge else ErrorContainerLight,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .testTag("bill_auto_reminder_badge_${flat.flatNumber}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (autoReminderSent) Icons.Rounded.CheckCircle else Icons.Rounded.NotificationsActive,
                                        contentDescription = "Auto reminder status",
                                        tint = if (autoReminderSent) OnMintFixed else ErrorRed,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = if (autoReminderSent) "Auto Reminder Sent" else "Auto Reminder Active",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (autoReminderSent) OnMintFixed else OnErrorContainerLight,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(horizontalAlignment = Alignment.End) {
                        // Rent status: emerald mint pill when settled, plain red Due text when unpaid
                        if (isSettled) {
                            Surface(
                                modifier = Modifier.testTag("bill_rent_status_${flat.flatNumber}"),
                                shape = RoundedCornerShape(10.dp),
                                color = SoftMintBadge
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = OnMintFixed,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Settled",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = OnMintFixed
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = if (pendingDue > 0L) "Due ${formatInr(pendingDue)}" else "Due",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.testTag("bill_rent_status_${flat.flatNumber}")
                            )
                        }
                        Text(
                            text = "Bill ${formatInr(flat.totalPayableBill)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = if (expanded) SoftMintBadge else MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = if (expanded) "Collapse bill details" else "Expand bill details",
                                tint = if (expanded) OnMintFixed else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(20.dp)
                                    .rotate(chevronRotation)
                            )
                        }
                    }
                }
            }

            // Expandable Accordion Content (Bill Details & Actions)
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) + fadeIn(),
                exit = shrinkVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                ) + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))

                    // Itemized bill breakdown strip
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BillMiniMetric(
                                label = "Rent",
                                value = formatInr(flat.monthlyRent)
                            )
                            if (flat.effectiveCommonElectricityForBill > 0L) {
                                BillMiniMetric(
                                    label = "Common (Res)",
                                    value = formatInr(flat.effectiveCommonElectricityForBill)
                                )
                            }
                            if (flat.waterBillAmount > 0L) {
                                BillMiniMetric(
                                    label = "Water",
                                    value = formatInr(flat.waterBillAmount)
                                )
                            }
                            BillMiniMetric(
                                label = "Total Bill",
                                value = formatInr(flat.totalPayableBill),
                                emphasize = true
                            )
                        }
                    }

                    // Current Bill Meter Reading Strip (Manual entry only)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onEditElectricity)
                            .testTag("bill_meter_reading_${flat.flatNumber}"),
                        shape = RoundedCornerShape(12.dp),
                        color = MintFixed.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Speed,
                                    contentDescription = "Current electricity meter reading",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = if (flat.currMeterReading > 0L) {
                                                "Curr Reading: ${flat.currMeterReading} kWh"
                                            } else {
                                                "Curr Reading: Not recorded"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (flat.unitsConsumed > 0L) {
                                            Surface(
                                                shape = CircleShape,
                                                color = SoftMintBadge
                                            ) {
                                                Text(
                                                    text = "${flat.unitsConsumed} U",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = OnMintFixed,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        if (flat.electricityBillPaid) {
                                            Surface(
                                                shape = CircleShape,
                                                color = SoftMintBadge,
                                                modifier = Modifier.testTag("bill_elec_paid_badge_${flat.flatNumber}")
                                            ) {
                                                Text(
                                                    text = "Elec Paid",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = OnMintFixed,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                        } else if (flat.electricityBillAmount > 0L && flat.uscNumber.isNotBlank()) {
                                            Text(
                                                text = "Elec Unpaid",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.testTag("bill_elec_paid_badge_${flat.flatNumber}")
                                            )
                                        }
                                    }
                                    Text(
                                        text = buildString {
                                            append("Tenant Meter (Not in Rent)")
                                            if (flat.electricityBillAmount > 0L) {
                                                append(" • ${formatInr(flat.electricityBillAmount)}")
                                            }
                                            if (flat.electricityPaymentDetail.isNotBlank()) {
                                                append(" • ${flat.electricityPaymentDetail}")
                                            } else if (flat.uscNumber.isNotBlank()) {
                                                append(" • ${activeDiscom.consumerIdLabel}: ${flat.uscNumber}")
                                            }
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (flat.electricityBillPaid) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(onClick = onEditElectricity)
                                    .testTag("bill_edit_meter_${flat.flatNumber}"),
                                shape = RoundedCornerShape(10.dp),
                                color = SoftMintBadge,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Edit meter reading",
                                        tint = OnMintFixed,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Edit",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = OnMintFixed
                                    )
                                }
                            }
                        }
                    }

                    // Manual Rent Collection button (only shown when rent is pending)
                    if (!isSettled) {
                        Button(
                            onClick = onCollectRent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("bill_mark_received_${flat.flatNumber}"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Payments,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Mark Rent Received (${formatInr(pendingDue)})",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Auto Reminder section — shown ONLY on this tenant's bill once the due date expires
                    if (isPastDue) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (autoReminderSent) SoftMintBadge.copy(alpha = 0.6f) else ErrorContainerLight.copy(alpha = 0.7f),
                            border = BorderStroke(
                                1.dp,
                                if (autoReminderSent) OnMintFixed.copy(alpha = 0.3f) else ErrorRed.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("bill_auto_reminder_panel_${flat.flatNumber}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (autoReminderSent) Icons.Rounded.CheckCircle else Icons.Rounded.NotificationsActive,
                                        contentDescription = "Auto reminder activated",
                                        tint = if (autoReminderSent) OnMintFixed else ErrorRed,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (autoReminderSent) {
                                                "Auto Reminder Active • Sent"
                                            } else {
                                                "Auto Reminder Active (Due Date Expired)"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (autoReminderSent) OnMintFixed else OnErrorContainerLight
                                        )
                                        Text(
                                            text = buildString {
                                                if (dueDateText.isNotBlank()) {
                                                    append("Due $dueDateText passed • ")
                                                }
                                                append("Automatically activated for unpaid rent")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                FilledTonalButton(
                                    onClick = onOpenRentReminder,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("bill_rent_reminder_${flat.flatNumber}"),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = AiBadgeBg,
                                        contentColor = AiAccentIndigo
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.NotificationsActive,
                                        contentDescription = "Send rent reminder",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (autoReminderSent) {
                                            "Resend Reminder (WhatsApp & Messages)"
                                        } else {
                                            "Send Auto Reminder (WhatsApp & Messages)"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // UPI QR & Receipt PDF actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onShowUpiQr,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("bill_upi_qr_${flat.flatNumber}"),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = SoftMintBadge,
                                contentColor = OnMintFixed
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCode2,
                                contentDescription = "Show UPI QR code",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "UPI QR",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = onViewReceipt,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("bill_view_receipt_${flat.flatNumber}"),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureAsPdf,
                                contentDescription = "Convert receipt to PDF",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Receipt PDF",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BillMiniMetric(
    label: String,
    value: String,
    emphasize: Boolean = false,
    clickable: Boolean = false,
    onClick: () -> Unit = {}
) {
    val mod = if (clickable) {
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp)
    } else {
        Modifier
    }
    Column(modifier = mod) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (clickable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (emphasize) FontWeight.Bold else FontWeight.SemiBold,
            color = if (emphasize) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
private fun EmptyBillsStateCard(
    title: String,
    subtitle: String
) {
    ElevatedLedgerCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(SoftMintBadge),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                    contentDescription = null,
                    tint = OnMintFixed,
                    modifier = Modifier.size(26.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RentReminderDialog(
    property: PropertyConfig,
    flat: FlatUnit,
    onSendWhatsApp: () -> Unit,
    onSendSms: () -> Unit,
    onDismiss: () -> Unit
) {
    val reminderText = remember(property, flat) {
        PlatformActions.buildRentReminderMessageText(property, flat)
    }
    val dueDateText = remember(property.cycleMonth, flat.nextDueLabel) {
        PlatformActions.resolveBillDueDateText(flat, property.cycleMonth)
    }
    val dueAmount = if (flat.effectivePendingAmount > 0L) {
        flat.effectivePendingAmount
    } else {
        flat.totalPayableBill
    }
    var whatsappSent by remember(flat.id) { mutableStateOf(false) }
    var smsSent by remember(flat.id) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("rent_reminder_dialog"),
        icon = {
            Surface(
                shape = CircleShape,
                color = AiBadgeBg,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = "Rent reminder",
                        tint = AiAccentIndigo,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        },
        title = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Send Rent Reminder",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = buildString {
                        append(flat.tenantName.ifBlank { "Tenant" })
                        append(" • ${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        color = ErrorContainerLight
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                            Text(
                                text = "Total Due",
                                style = MaterialTheme.typography.labelSmall,
                                color = OnErrorContainerLight.copy(alpha = 0.8f)
                            )
                            Text(
                                text = formatInr(dueAmount),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = OnErrorContainerLight
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        color = SoftMintBadge
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                            Text(
                                text = "Due Date",
                                style = MaterialTheme.typography.labelSmall,
                                color = OnMintFixed.copy(alpha = 0.8f)
                            )
                            Text(
                                text = dueDateText,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = OnMintFixed,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = WhatsAppCanvas,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                    ) {
                        Text(
                            text = reminderText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Button(
                    onClick = {
                        whatsappSent = true
                        onSendWhatsApp()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("rent_reminder_whatsapp_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WhatsAppGreenAccent,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = if (whatsappSent) Icons.Rounded.CheckCircle else Icons.AutoMirrored.Rounded.Send,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (whatsappSent) "Opened WhatsApp • Tap to Resend" else "Send on WhatsApp",
                        fontWeight = FontWeight.Bold
                    )
                }

                FilledTonalButton(
                    onClick = {
                        smsSent = true
                        onSendSms()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("rent_reminder_sms_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = if (smsSent) Icons.Rounded.CheckCircle else Icons.Rounded.Sms,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (smsSent) "Opened Messages • Tap to Resend" else "Send via Messages (SMS)",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("rent_reminder_close_button")
            ) {
                Text(
                    text = if (whatsappSent || smsSent) "Done" else "Cancel",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    )
}

