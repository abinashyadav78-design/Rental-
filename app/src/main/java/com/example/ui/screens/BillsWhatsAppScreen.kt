package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.data.ElectricityDiscom
import com.example.data.IndiaElectricityCatalog
import com.example.data.model.BillDispatchStatus
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyConfig
import com.example.ui.DispatchQueueFilter
import com.example.ui.RentLedgerDashboardData
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.ElevatedLedgerCard
import com.example.ui.components.EmeraldHeroCard
import com.example.ui.components.FrostedHeroStatTile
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
import com.example.ui.theme.OnSoftSlateBadge
import com.example.ui.theme.SoftMintBadge
import com.example.ui.theme.SoftSlateBadge
import com.example.ui.theme.WhatsAppBubbleTint
import com.example.ui.theme.WhatsAppCanvas
import com.example.ui.theme.WhatsAppGreenAccent

/**
 * Clean, manual-only Monthly Bills & Sharing screen (built from scratch without automation).
 * Allows the landlord to generate monthly bills, update electricity readings, preview bill
 * messages, share manually via WhatsApp or SMS, view receipts, and mark rent received.
 */
@Composable
fun BillsWhatsAppScreen(
    data: RentLedgerDashboardData,
    queueFilter: DispatchQueueFilter,
    onCycleQueueFilter: () -> Unit,
    onOpenNewCycleModal: () -> Unit,
    onSyncAllUscs: () -> Unit,
    onDispatchBill: (FlatUnit, String) -> Unit,
    onDispatchAllPending: () -> Unit,
    onOpenTsspdclModal: (FlatUnit) -> Unit,
    onViewDispatchReceipt: (FlatUnit) -> Unit,
    onDraftNoticeWithAi: (FlatUnit) -> Unit = {},
    onOpenElectricityBoardPicker: () -> Unit = {},
    onCollectRent: (FlatUnit) -> Unit = {},
    onOpenWhatsAppAutomation: () -> Unit = {}
) {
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

    val totalCycleBilled = remember(occupiedFlats) {
        occupiedFlats.sumOf { it.totalPayableBill }
    }

    val pendingShareCount = remember(occupiedFlats) {
        occupiedFlats.count {
            it.dispatchStatusEnum == BillDispatchStatus.PENDING_SEND ||
                it.dispatchStatusEnum == BillDispatchStatus.UNOPENED
        }
    }

    val linkedMeterCount = remember(occupiedFlats) {
        occupiedFlats.count { it.uscNumber.isNotBlank() }
    }

    var selectedPreviewFlatId by remember(occupiedFlats) {
        mutableStateOf(
            occupiedFlats.firstOrNull { !it.isRentSettled }?.id ?: occupiedFlats.firstOrNull()?.id
        )
    }

    val previewFlat = remember(occupiedFlats, selectedPreviewFlatId) {
        occupiedFlats.firstOrNull { it.id == selectedPreviewFlatId } ?: occupiedFlats.firstOrNull()
    }

    val filteredQueue = remember(occupiedFlats, queueFilter) {
        when (queueFilter) {
            DispatchQueueFilter.ALL -> occupiedFlats
            DispatchQueueFilter.PENDING_SEND -> occupiedFlats.filter { it.dispatchStatusEnum == BillDispatchStatus.PENDING_SEND }
            DispatchQueueFilter.UNOPENED -> occupiedFlats.filter { it.dispatchStatusEnum == BillDispatchStatus.UNOPENED }
            DispatchQueueFilter.DELIVERED -> occupiedFlats.filter { it.dispatchStatusEnum == BillDispatchStatus.DELIVERED }
            DispatchQueueFilter.PAID -> occupiedFlats.filter { it.isRentSettled }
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
                        pendingShareCount = pendingShareCount,
                        onOpenNewCycleModal = onOpenNewCycleModal,
                        onDispatchAllPending = onDispatchAllPending
                    )
                }

                item(key = "whatsapp_automation_entry") {
                    ElevatedLedgerCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenWhatsAppAutomation)
                            .testTag("bills_open_whatsapp_automation_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = SoftMintBadge,
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Send,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "WHATSAPP AUTOMATION",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Meta Cloud API PDF billing, schedule & delivery logs",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            TextButton(onClick = onOpenWhatsAppAutomation) {
                                Text("Open")
                            }
                        }
                    }
                }

                item(key = "electricity_meter_bar") {
                    ElectricityMeterBarCard(
                        activeDiscom = activeDiscom,
                        linkedMeterCount = linkedMeterCount,
                        occupiedCount = occupiedFlats.size,
                        onOpenElectricityBoardPicker = onOpenElectricityBoardPicker,
                        onSyncAllUscs = onSyncAllUscs
                    )
                }

                if (previewFlat != null) {
                    item(key = "bill_preview_card") {
                        ManualBillPreviewCard(
                            property = data.activeProperty,
                            activeDiscom = activeDiscom,
                            occupiedFlats = occupiedFlats,
                            previewFlat = previewFlat,
                            onSelectPreviewFlat = { selectedPreviewFlatId = it.id },
                            onSendWhatsApp = { onDispatchBill(previewFlat, "WhatsApp") },
                            onSendSms = { onDispatchBill(previewFlat, "SMS") },
                            onDraftNoticeWithAi = { onDraftNoticeWithAi(previewFlat) }
                        )
                    }
                }

                item(key = "bills_queue_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tenant Bills",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${filteredQueue.size} of ${occupiedFlats.size} unit(s) shown",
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
                } else if (filteredQueue.isEmpty()) {
                    item(key = "bills_empty_filter") {
                        EmptyBillsStateCard(
                            title = "No bills match \"${queueFilter.label}\"",
                            subtitle = "Tap the filter button above to view all tenant bills."
                        )
                    }
                } else {
                    items(
                        items = filteredQueue,
                        key = { it.id.ifBlank { it.flatNumber } }
                    ) { flat ->
                        TenantBillItemCard(
                            flat = flat,
                            activeDiscom = activeDiscom,
                            onCollectRent = { onCollectRent(flat) },
                            onSendWhatsApp = { onDispatchBill(flat, "WhatsApp") },
                            onSendSms = { onDispatchBill(flat, "SMS") },
                            onEditElectricity = { onOpenTsspdclModal(flat) },
                            onViewReceipt = { onViewDispatchReceipt(flat) }
                        )
                    }
                }

                item(key = "bills_bottom_spacer") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun BillsSummaryHeroCard(
    property: PropertyConfig,
    occupiedCount: Int,
    totalCycleBilled: Long,
    pendingRentTotal: Long,
    paidFlatsCount: Int,
    pendingShareCount: Int,
    onOpenNewCycleModal: () -> Unit,
    onDispatchAllPending: () -> Unit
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
                                imageVector = Icons.Rounded.ReceiptLong,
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
                        imageVector = Icons.Rounded.ReceiptLong,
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
                    onClick = onDispatchAllPending,
                    enabled = occupiedCount > 0,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("bills_share_all_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        if (occupiedCount > 0) HeroGlassBorder else Color.White.copy(alpha = 0.18f)
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = Color.White,
                        disabledContentColor = Color.White.copy(alpha = 0.55f)
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            occupiedCount == 0 -> "Add Tenants to Dispatch Bills"
                            pendingShareCount > 0 -> "Share $pendingShareCount Pending Bill(s)"
                            else -> "Share All Tenant Bills"
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun ElectricityMeterBarCard(
    activeDiscom: ElectricityDiscom,
    linkedMeterCount: Int,
    occupiedCount: Int,
    onOpenElectricityBoardPicker: () -> Unit,
    onSyncAllUscs: () -> Unit
) {
    ElevatedLedgerCard(accentColor = MaterialTheme.colorScheme.primary) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SoftMintBadge,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = OnMintFixed,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${activeDiscom.shortName} Electricity Meters",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (linkedMeterCount == 0) {
                                "Last sync: Not synced yet • No USC meters added"
                            } else {
                                "$linkedMeterCount of $occupiedCount unit(s) linked • ${activeDiscom.stateName}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenElectricityBoardPicker,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("bills_change_board_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Change Board",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = onSyncAllUscs,
                    enabled = occupiedCount > 0,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("bills_sync_meters_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Update Meters",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ManualBillPreviewCard(
    property: PropertyConfig,
    activeDiscom: ElectricityDiscom,
    occupiedFlats: List<FlatUnit>,
    previewFlat: FlatUnit,
    onSelectPreviewFlat: (FlatUnit) -> Unit,
    onSendWhatsApp: () -> Unit,
    onSendSms: () -> Unit,
    onDraftNoticeWithAi: () -> Unit
) {
    ElevatedLedgerCard(accentColor = WhatsAppGreenAccent) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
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
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AiBadgeBg,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onDraftNoticeWithAi)
                        .testTag("draft_bill_with_gemini_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Draft notice with AI",
                            tint = AiAccentIndigo,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Draft Notice",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = AiAccentIndigo
                        )
                    }
                }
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
                        if (previewFlat.electricityBillAmount > 0L) {
                            PreviewLineItem(
                                "Electricity (${activeDiscom.shortName} ${previewFlat.unitsConsumed}U)",
                                formatInr(previewFlat.electricityBillAmount)
                            )
                        }
                        if (previewFlat.commonElectricityAmount > 0L) {
                            PreviewLineItem("Common Current", formatInr(previewFlat.commonElectricityAmount))
                        }
                        if (previewFlat.waterBillAmount > 0L) {
                            PreviewLineItem("Water Charges", formatInr(previewFlat.waterBillAmount))
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 4.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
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
                        if (property.upiId.isNotBlank()) {
                            Text(
                                text = "UPI: ${property.upiId}",
                                style = MaterialTheme.typography.labelSmall,
                                color = WhatsAppGreenAccent,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onSendWhatsApp,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("preview_send_whatsapp_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WhatsAppGreenAccent,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("WhatsApp", fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = onSendSms,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("preview_send_sms_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sms,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("SMS", fontWeight = FontWeight.SemiBold)
                }
            }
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
    onCollectRent: () -> Unit,
    onSendWhatsApp: () -> Unit,
    onSendSms: () -> Unit,
    onEditElectricity: () -> Unit,
    onViewReceipt: () -> Unit
) {
    val isSettled = flat.isRentSettled
    val pendingDue = flat.effectivePendingAmount

    ElevatedLedgerCard(
        accentColor = if (isSettled) MaterialTheme.colorScheme.primary else ErrorRed
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = flat.tenantName.ifBlank { "Tenant (${flat.flatNumber})" },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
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
                    }
                }

                // Rent settlement pill: light red when pending, emerald mint when settled
                Surface(
                    modifier = Modifier.testTag("bill_rent_status_${flat.flatNumber}"),
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSettled) SoftMintBadge else ErrorContainerLight
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isSettled) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = if (isSettled) OnMintFixed else OnErrorContainerLight,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isSettled) {
                                "Rent Settled"
                            } else {
                                "Rent Pending • ${formatInr(pendingDue)}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isSettled) OnMintFixed else OnErrorContainerLight
                        )
                    }
                }
            }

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
                    BillMiniMetric(
                        label = activeDiscom.shortName,
                        value = formatInr(flat.electricityBillAmount),
                        clickable = true,
                        onClick = onEditElectricity
                    )
                    if (flat.commonElectricityAmount > 0L) {
                        BillMiniMetric(
                            label = "Common",
                            value = formatInr(flat.commonElectricityAmount)
                        )
                    } else if (flat.waterBillAmount > 0L) {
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

            // Manual sharing and receipt actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onSendWhatsApp,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("bill_send_whatsapp_${flat.flatNumber}"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, WhatsAppGreenAccent.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = WhatsAppGreenAccent)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("WhatsApp", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = onSendSms,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("bill_send_sms_${flat.flatNumber}"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sms,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("SMS", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                }
                TextButton(
                    onClick = onViewReceipt,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("bill_view_receipt_${flat.flatNumber}")
                ) {
                    Text(
                        text = "Receipt",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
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
                    imageVector = Icons.Rounded.ReceiptLong,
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
