package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.DoorFront
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.QrCode2
import com.example.R
import com.example.data.ElectricityDiscom
import com.example.data.IndiaElectricityCatalog
import com.example.data.RentLedgerRepository
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.data.model.UnitCategory
import com.example.ui.RentLedgerDashboardData
import com.example.ui.TenantFilterTab
import com.example.ui.components.AnimatedGradientProgressBar
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.ElevatedLedgerCard
import com.example.ui.components.EmeraldHeroCard
import com.example.ui.components.FrostedHeroStatTile
import com.example.ui.components.emeraldHeroBrush
import com.example.ui.components.formatInr
import com.example.ui.theme.AiAccentIndigo
import com.example.ui.theme.HeroEmeraldStart
import com.example.ui.theme.HeroGlassBorder
import com.example.ui.theme.HeroGlassFill
import com.example.ui.theme.HeroGlowMint
import com.example.ui.theme.MintFixed
import com.example.ui.theme.OnMintFixed
import com.example.ui.theme.OnPeachTertiaryFixed
import com.example.ui.theme.OnSoftLavenderBadge
import com.example.ui.theme.OnSoftSlateBadge
import com.example.ui.theme.PeachTertiaryFixed
import com.example.ui.theme.SoftLavenderBadge
import com.example.ui.theme.SoftMintBadge
import com.example.ui.theme.SoftSlateBadge

@Composable
fun TenantsScreen(
    data: RentLedgerDashboardData,
    searchQuery: String,
    activeFilter: TenantFilterTab,
    onSearchQueryChange: (String) -> Unit,
    onFilterChange: (TenantFilterTab) -> Unit,
    onSyncPortalNow: () -> Unit,
    onOpenReceiveModal: (FlatUnit) -> Unit,
    onOpenVacateModal: (FlatUnit) -> Unit,
    onOpenTsspdclModal: (FlatUnit) -> Unit,
    onOpenAddFlatModal: (FlatUnit?) -> Unit,
    onDeleteFlat: (FlatUnit) -> Unit,
    onShareBill: (FlatUnit) -> Unit,
    onSendWhatsApp: (FlatUnit) -> Unit,
    onOpenPastTenants: (FlatUnit) -> Unit,
    onOpenStatement: (FlatUnit) -> Unit,
    onSwitchPropertyClick: () -> Unit,
    onOpenCommonCurrentModal: () -> Unit = {},
    activeCategory: UnitCategory = UnitCategory.RESIDENTIAL,
    onCategoryChange: (UnitCategory) -> Unit = {},
    onOpenElectricityBoardPicker: () -> Unit = {}
) {
    val activeDiscom = remember(
        data.activeProperty.electricityBoardId,
        data.activeProperty.electricityState,
        data.activeProperty.address,
        data.activeProperty.name
    ) {
        IndiaElectricityCatalog.resolveForProperty(data.activeProperty)
    }
    val residentialFlats = remember(data.flats) {
        data.flats.filter { it.unitCategoryEnum == UnitCategory.RESIDENTIAL }
    }
    val commercialFlats = remember(data.flats) {
        data.flats.filter { it.unitCategoryEnum == UnitCategory.COMMERCIAL }
    }
    val categoryFlats = if (activeCategory == UnitCategory.COMMERCIAL) commercialFlats else residentialFlats
    val isCommercialTab = activeCategory == UnitCategory.COMMERCIAL

    val advanceCount = remember(categoryFlats) {
        categoryFlats.count { it.isRentSettled && it.advanceAmount > 0L }
    }
    val pendingCount = remember(categoryFlats) {
        categoryFlats.count { it.flatStatusEnum != FlatStatus.VACANT && !it.isRentSettled }
    }
    val vacantCount = remember(categoryFlats) {
        categoryFlats.count { it.flatStatusEnum == FlatStatus.VACANT }
    }

    val filteredFlats = remember(categoryFlats, searchQuery, activeFilter) {
        val q = searchQuery.trim().lowercase()
        categoryFlats.filter { flat ->
            val matchesTab = when (activeFilter) {
                TenantFilterTab.ALL -> true
                TenantFilterTab.ADVANCE -> flat.isRentSettled && flat.advanceAmount > 0L
                TenantFilterTab.PENDING -> flat.flatStatusEnum != FlatStatus.VACANT && !flat.isRentSettled
                TenantFilterTab.VACANT -> flat.flatStatusEnum == FlatStatus.VACANT
            }
            val matchesQuery = q.isEmpty() ||
                flat.flatNumber.lowercase().contains(q) ||
                flat.tenantName.lowercase().contains(q) ||
                flat.unitSubtitle.lowercase().contains(q)
            matchesTab && matchesQuery
        }
    }

    var flatPendingDelete by remember { mutableStateOf<FlatUnit?>(null) }

    flatPendingDelete?.let { targetFlat ->
        val unitTitle = "${targetFlat.unitCategoryEnum.unitPrefix} ${targetFlat.flatNumber}"
        val tenantNote = if (targetFlat.flatStatusEnum != FlatStatus.VACANT && targetFlat.tenantName.isNotBlank()) {
            " (currently occupied by ${targetFlat.tenantName})"
        } else {
            ""
        }
        AlertDialog(
            onDismissRequest = { flatPendingDelete = null },
            modifier = Modifier.testTag("confirm_delete_flat_dialog"),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Delete $unitTitle?") },
            text = {
                Text(
                    "This will permanently remove $unitTitle$tenantNote from your Tenants ledger and update Dashboard totals. This action cannot be undone."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        flatPendingDelete = null
                        onDeleteFlat(targetFlat)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_flat_button")
                ) {
                    Text("Delete ${targetFlat.unitCategoryEnum.unitPrefix}")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { flatPendingDelete = null },
                    modifier = Modifier.testTag("cancel_delete_flat_button")
                ) {
                    Text("Cancel")
                }
            }
        )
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
                    .testTag("tenants_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Architectural Property & Ledger Hero Card
                item {
                    EmeraldHeroCard {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(78.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_property_skyline_1794985883646),
                                    contentDescription = "Property architecture banner",
                                    contentScale = ContentScale.Crop,
                                    alpha = 0.42f,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    HeroEmeraldStart.copy(alpha = 0.25f),
                                                    HeroEmeraldStart.copy(alpha = 0.92f)
                                                )
                                            )
                                        )
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = HeroGlassFill,
                                    border = BorderStroke(1.dp, HeroGlassBorder),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(14.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(HeroGlowMint)
                                        )
                                        Text(
                                            text = "Active Ledger",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MintFixed
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .padding(horizontal = 18.dp)
                                    .padding(bottom = 18.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(onClick = onSwitchPropertyClick),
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
                                                imageVector = Icons.Rounded.LocationCity,
                                                contentDescription = null,
                                                tint = MintFixed
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = data.activeProperty.name,
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.SwapHoriz,
                                                contentDescription = "Switch property",
                                                tint = MintFixed,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        val subDisplay = if (data.activeProperty.subTitle.isNotBlank() && data.activeProperty.subTitle != data.activeProperty.name) {
                                            "${data.activeProperty.address} • ${data.activeProperty.subTitle}"
                                        } else {
                                            data.activeProperty.address
                                        }
                                        Text(
                                            text = subDisplay,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.78f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    FrostedHeroStatTile(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = "Total Inflow",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White.copy(alpha = 0.78f)
                                                )
                                                Text(
                                                    text = formatInr(data.totalCollected),
                                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                                    color = MintFixed
                                                )
                                            }
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                                                contentDescription = null,
                                                tint = HeroGlowMint,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }

                                    FrostedHeroStatTile(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = "Unsettled Dues",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White.copy(alpha = 0.78f)
                                                )
                                                Text(
                                                    text = formatInr(data.pendingRentTotal),
                                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                                    color = PeachTertiaryFixed
                                                )
                                            }
                                            Icon(
                                                imageVector = Icons.Rounded.PendingActions,
                                                contentDescription = null,
                                                tint = PeachTertiaryFixed,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // All-India State Electricity Board Auto-Fetch Card
                item {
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
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(SoftMintBadge),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ElectricBolt,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${activeDiscom.shortName} Bill Auto-Fetch",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${activeDiscom.stateName} • Synced: ${data.activeProperty.lastSyncLabel} • ${data.occupiedCount} Meters",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(emeraldHeroBrush())
                                        .clickable(onClick = onSyncPortalNow)
                                        .testTag("sync_portal_now_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Sync,
                                            contentDescription = "Sync Portal Now",
                                            tint = MintFixed,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Sync Now",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MintFixed,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable(onClick = onOpenElectricityBoardPicker)
                                        .testTag("change_electricity_board_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Public,
                                            contentDescription = "Change State or Board",
                                            tint = OnMintFixed,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "${activeDiscom.stateName} • Change Board",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = OnMintFixed
                                        )
                                    }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Text(
                                        text = "Alert: >${data.activeProperty.unitAlertThreshold} Units (${if (data.activeProperty.slabAlertEnabled) "Active" else "Muted"})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Common Current Bill Card (Split/Add to Tenant Bills)
                item {
                    val activeProp = data.activeProperty
                    val billScope = activeProp.commonBillScopeEnum
                    val occupiedFlats = remember(data.flats) {
                        data.flats.filter { it.flatStatusEnum != FlatStatus.VACANT }
                    }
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
                    val activeBuildingTotal = if (activeProp.commonCurrentBillTotal > 0L) {
                        activeProp.commonCurrentBillTotal
                    } else {
                        occupiedFlats.sumOf { it.commonElectricityAmount }
                    }

                    ElevatedLedgerCard(
                        accentColor = AiAccentIndigo,
                        onClick = onOpenCommonCurrentModal,
                        modifier = Modifier.testTag("common_current_bill_card")
                    ) {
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
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(SoftLavenderBadge),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ElectricBolt,
                                            contentDescription = "Common current bill icon",
                                            tint = OnSoftLavenderBadge
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Common Current Bill",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = when {
                                                data.occupiedCount == 0 ->
                                                    "Add occupied flats to split common current bill"
                                                currentPerFlat > 0L ->
                                                    "Total ${formatInr(activeBuildingTotal)} • ${formatInr(currentPerFlat)}/flat in ${data.occupiedCount} bills"
                                                else ->
                                                    "Corridor, lift & motor power • Tap to add to bills"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(AiAccentIndigo)
                                        .clickable(onClick = onOpenCommonCurrentModal)
                                        .testTag("open_common_current_bill_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Bolt,
                                            contentDescription = "Add common current bill",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = if (currentPerFlat > 0L) "Edit Bill" else "Add to Bill",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MintFixed.copy(alpha = 0.72f)
                                ) {
                                    Text(
                                        text = if (activeProp.commonMeterConsumerNo.isNotBlank()) {
                                            "TGSPDCL • USC ${activeProp.commonMeterConsumerNo}"
                                        } else {
                                            "TGSPDCL Fetch"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = OnMintFixed,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = if (currentPerFlat > 0L) MintFixed else SoftLavenderBadge
                                ) {
                                    Text(
                                        text = if (currentPerFlat > 0L) {
                                            "Per Flat: ${formatInr(currentPerFlat)}"
                                        } else {
                                            "Per Flat: ₹0 (Not Added)"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (currentPerFlat > 0L) OnMintFixed else OnSoftLavenderBadge,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Text(
                                        text = if (activeProp.commonCurrentBillSplitEqual) {
                                            "Equal Split • ${billScope.label} (${scopedFlats.size})"
                                        } else {
                                            "Fixed • ${billScope.label}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Two-Category Switcher: Residential vs Commercial Shops
                item {
                    val activeCatExpected = if (isCommercialTab) {
                        data.commercialExpectedAmount
                    } else {
                        data.residentialExpectedAmount
                    }
                    val activeCatCollected = if (isCommercialTab) {
                        data.commercialCollected
                    } else {
                        data.residentialCollected
                    }
                    val activeCatPending = if (isCommercialTab) {
                        data.commercialPending
                    } else {
                        data.residentialPending
                    }

                    ElevatedLedgerCard(accentColor = if (isCommercialTab) AiAccentIndigo else MaterialTheme.colorScheme.primary) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (!isCommercialTab) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = if (!isCommercialTab) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onCategoryChange(UnitCategory.RESIDENTIAL) }
                                        .testTag("tenant_category_tab_residential")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Apartment,
                                            contentDescription = null,
                                            tint = if (!isCommercialTab) MintFixed else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Residential",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (!isCommercialTab) Color.White else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Surface(
                                            shape = CircleShape,
                                            color = if (!isCommercialTab) MintFixed else SoftMintBadge
                                        ) {
                                            Text(
                                                text = residentialFlats.size.toString(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (!isCommercialTab) OnMintFixed else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isCommercialTab) AiAccentIndigo else MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = if (isCommercialTab) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onCategoryChange(UnitCategory.COMMERCIAL) }
                                        .testTag("tenant_category_tab_commercial")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Storefront,
                                            contentDescription = null,
                                            tint = if (isCommercialTab) Color.White else OnSoftLavenderBadge,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Commercial Shops",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (isCommercialTab) Color.White else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Surface(
                                            shape = CircleShape,
                                            color = if (isCommercialTab) Color.White.copy(alpha = 0.22f) else SoftLavenderBadge
                                        ) {
                                            Text(
                                                text = commercialFlats.size.toString(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isCommercialTab) Color.White else OnSoftLavenderBadge,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                    .padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (isCommercialTab) "Commercial Collection" else "Residential Collection",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = "Total ${formatInr(activeCatExpected)} • ${formatInr(activeCatCollected)} collected • ${formatInr(activeCatPending)} due",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    TextButton(
                                        onClick = { onOpenAddFlatModal(null) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("category_quick_add_unit_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AddCircle,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isCommercialTab) "Add Shop" else "Add Flat")
                                    }
                                }
                            }
                        }
                    }
                }

                // Search & Filter Controls
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = {
                                Text(
                                    text = if (isCommercialTab) {
                                        "Search shop (e.g. S-01) or business name..."
                                    } else {
                                        "Search flat (e.g. 101) or tenant name..."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tenant_search_input")
                        )

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    val tabs = TenantFilterTab.entries
                                    val next = tabs[(tabs.indexOf(activeFilter) + 1) % tabs.size]
                                    onFilterChange(next)
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = "Cycle flat filter",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                // Interactive Pill Filters
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TenantFilterPill(
                            label = "All",
                            count = categoryFlats.size,
                            selected = activeFilter == TenantFilterTab.ALL,
                            badgeColor = MaterialTheme.colorScheme.primaryContainer,
                            badgeTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            onClick = { onFilterChange(TenantFilterTab.ALL) }
                        )
                        TenantFilterPill(
                            label = "Advance",
                            count = advanceCount,
                            selected = activeFilter == TenantFilterTab.ADVANCE,
                            badgeColor = MintFixed,
                            badgeTextColor = OnMintFixed,
                            onClick = { onFilterChange(TenantFilterTab.ADVANCE) }
                        )
                        TenantFilterPill(
                            label = "Pending",
                            count = pendingCount,
                            selected = activeFilter == TenantFilterTab.PENDING,
                            badgeColor = PeachTertiaryFixed,
                            badgeTextColor = OnPeachTertiaryFixed,
                            onClick = { onFilterChange(TenantFilterTab.PENDING) }
                        )
                        TenantFilterPill(
                            label = "Vacant",
                            count = vacantCount,
                            selected = activeFilter == TenantFilterTab.VACANT,
                            badgeColor = MaterialTheme.colorScheme.secondaryContainer,
                            badgeTextColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            onClick = { onFilterChange(TenantFilterTab.VACANT) }
                        )
                    }
                }

                // Filtered Flat / Shop Ledger Cards
                if (categoryFlats.isEmpty()) {
                    item {
                        ElevatedLedgerCard(accentColor = if (isCommercialTab) AiAccentIndigo else MaterialTheme.colorScheme.primary) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(if (isCommercialTab) SoftLavenderBadge else MintFixed),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isCommercialTab) Icons.Rounded.Storefront else Icons.Rounded.PersonAdd,
                                        contentDescription = null,
                                        tint = if (isCommercialTab) OnSoftLavenderBadge else OnMintFixed,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                                Text(
                                    text = if (isCommercialTab) "No commercial shops yet" else "No flats or tenants yet",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isCommercialTab) {
                                        "Add your ground-floor retail shops, offices, or clinics to track commercial rent and utility bills separately."
                                    } else {
                                        "Add your first flat or tenant unit to track monthly rent, security deposits, and DISCOM meter readings."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(4.dp))
                                Button(
                                    onClick = { onOpenAddFlatModal(null) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("add_new_flat_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isCommercialTab) AiAccentIndigo else MaterialTheme.colorScheme.primary,
                                        contentColor = Color.White
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AddCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (isCommercialTab) "Add First Commercial Shop" else "Add First Flat / Tenant",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
                } else if (filteredFlats.isEmpty()) {
                    item {
                        ElevatedLedgerCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = if (isCommercialTab) "No matching shops found" else "No matching flats found",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Try clearing the search query or switching status filter pills.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(filteredFlats, key = { it.id }) { flat ->
                        when {
                            flat.flatStatusEnum == FlatStatus.VACANT -> VacantFlatCard(
                                flat = flat,
                                onAddTenant = { onOpenAddFlatModal(flat) },
                                onDeleteFlat = { flatPendingDelete = flat },
                                onPastTenants = { onOpenPastTenants(flat) }
                            )
                            !flat.isRentSettled -> PendingFlatCard(
                                flat = flat,
                                thresholdUnits = data.activeProperty.unitAlertThreshold,
                                activeDiscom = activeDiscom,
                                onCollectClick = { onOpenReceiveModal(flat) },
                                onWhatsAppClick = { onSendWhatsApp(flat) },
                                onVacateClick = { onOpenVacateModal(flat) },
                                onDeleteFlat = { flatPendingDelete = flat },
                                onEditFlat = { onOpenAddFlatModal(flat) },
                                onViewStatement = { onOpenStatement(flat) },
                                onSyncSingleFlat = onSyncPortalNow,
                                onViewPortalBreakdown = { onOpenTsspdclModal(flat) }
                            )
                            else -> ActivePaidOrAdvanceCard(
                                flat = flat,
                                onShareBill = { onShareBill(flat) },
                                onWhatsAppClick = { onSendWhatsApp(flat) },
                                onVacateClick = { onOpenVacateModal(flat) },
                                onDeleteFlat = { flatPendingDelete = flat },
                                onEditFlat = { onOpenAddFlatModal(flat) },
                                onOpenMeter = { onOpenTsspdclModal(flat) },
                                onViewStatement = { onOpenStatement(flat) }
                            )
                        }
                    }
                }

                // Bottom CTA when units already exist in this category
                if (categoryFlats.isNotEmpty()) {
                    item {
                        Button(
                            onClick = { onOpenAddFlatModal(null) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("add_new_flat_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isCommercialTab) AiAccentIndigo else MaterialTheme.colorScheme.primary,
                                contentColor = Color.White
                            ),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddCircle,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isCommercialTab) "Add New Commercial Shop" else "Add New Flat / Tenant",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TenantFilterPill(
    label: String,
    count: Int,
    selected: Boolean,
    badgeColor: androidx.compose.ui.graphics.Color,
    badgeTextColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLowest,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 0.dp,
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.secondary
            )
            Surface(
                shape = CircleShape,
                color = badgeColor
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeTextColor,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
private fun ActivePaidOrAdvanceCard(
    flat: FlatUnit,
    onShareBill: () -> Unit,
    onWhatsAppClick: () -> Unit,
    onVacateClick: () -> Unit,
    onDeleteFlat: () -> Unit,
    onEditFlat: () -> Unit,
    onOpenMeter: () -> Unit,
    onViewStatement: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    ElevatedLedgerCard(accentColor = MaterialTheme.colorScheme.primary) {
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
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(SoftMintBadge),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = flat.flatNumber,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = flat.tenantName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = "Verified",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = "Rent: ${formatInr(flat.monthlyRent)}/mo • ${flat.unitSubtitle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = MintFixed,
                            modifier = Modifier
                                .semantics(mergeDescendants = true) {}
                                .testTag("rent_status_badge_${flat.flatNumber}")
                        ) {
                            val badgeText = if (flat.advanceAmount > 0L) {
                                "Advance ${formatInr(flat.advanceAmount)}"
                            } else {
                                "Rent Settled"
                            }
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = OnMintFixed,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = OnMintFixed
                                )
                            }
                        }
                        Box {
                            IconButton(
                                onClick = { showMenu = true },
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("tenant_menu_${flat.flatNumber}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Manage, vacate, or delete tenant",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Edit ${flat.unitCategoryEnum.unitPrefix} & Rent") },
                                    onClick = { showMenu = false; onEditFlat() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Edit Meter Reading") },
                                    onClick = { showMenu = false; onOpenMeter() }
                                )
                                DropdownMenuItem(
                                    text = { Text("View Statement") },
                                    onClick = { showMenu = false; onViewStatement() }
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Vacate Tenant", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.PersonRemove,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = { showMenu = false; onVacateClick() },
                                    modifier = Modifier.testTag("menu_vacate_flat_${flat.flatNumber}")
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete ${flat.unitCategoryEnum.unitPrefix}", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = { showMenu = false; onDeleteFlat() },
                                    modifier = Modifier.testTag("menu_delete_flat_${flat.flatNumber}")
                                )
                            }
                        }
                    }
                    Text(
                        text = flat.nextDueLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (flat.depositHeld > 0L) Icons.Rounded.Security else Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = if (flat.depositHeld > 0L) {
                                "Deposit Held: ${formatInr(flat.depositHeld)}"
                            } else {
                                flat.dueLabel
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onVacateClick)
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PersonRemove,
                                contentDescription = "Vacate",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = "Vacate",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        TextButton(
                            onClick = onViewStatement,
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                        ) {
                            Text(
                                text = "Statement",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (flat.commonElectricityAmount > 0L) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SoftLavenderBadge.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ElectricBolt,
                                contentDescription = null,
                                tint = AiAccentIndigo,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Common Current: ${formatInr(flat.commonElectricityAmount)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "Cycle Bill ${formatInr(flat.totalPayableBill)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AiAccentIndigo
                        )
                    }
                }
            }

            TenantKycAndUpiBadgesRow(flat = flat, onClick = onViewStatement)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onShareBill,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    elevation = ButtonDefaults.buttonElevation(0.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Receipt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Share Bill", style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = onWhatsAppClick,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChatBubbleOutline,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("WhatsApp", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun PendingFlatCard(
    flat: FlatUnit,
    thresholdUnits: Long,
    activeDiscom: ElectricityDiscom,
    onCollectClick: () -> Unit,
    onWhatsAppClick: () -> Unit,
    onVacateClick: () -> Unit,
    onDeleteFlat: () -> Unit,
    onEditFlat: () -> Unit,
    onViewStatement: () -> Unit,
    onSyncSingleFlat: () -> Unit,
    onViewPortalBreakdown: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    val isOverThreshold = flat.unitsConsumed > thresholdUnits
    val showMeterPanel = flat.uscNumber.isNotBlank() && flat.unitsConsumed > 0L
    val dueAmount = flat.effectivePendingAmount

    ElevatedLedgerCard(
        accentColor = MaterialTheme.colorScheme.error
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
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(PeachTertiaryFixed),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = flat.flatNumber,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = OnPeachTertiaryFixed,
                            maxLines = 1
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = flat.tenantName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (isOverThreshold) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.errorContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Warning,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = ">${thresholdUnits}U",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                            } else if (flat.idVerified) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Badge,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = "ID Ok",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                            }
                        }
                        val cleanDueNote = flat.dueLabel
                            .takeIf { it.isNotBlank() && !it.contains("Active", ignoreCase = true) }
                            ?: "Awaiting rent payment"
                        Text(
                            text = "Rent: ${formatInr(flat.monthlyRent)}/mo • $cleanDueNote",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.errorContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.28f)),
                            modifier = Modifier
                                .semantics(mergeDescendants = true) {}
                                .testTag("rent_status_badge_${flat.flatNumber}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = if (dueAmount > 0L) "Rent Pending • ${formatInr(dueAmount)}" else "Rent Pending",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                        Box {
                            IconButton(
                                onClick = { showMenu = true },
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("tenant_menu_${flat.flatNumber}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Vacate, settle, or delete tenant",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Edit ${flat.unitCategoryEnum.unitPrefix} & Dues") },
                                    onClick = { showMenu = false; onEditFlat() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Edit Meter Reading") },
                                    onClick = { showMenu = false; onViewPortalBreakdown() }
                                )
                                DropdownMenuItem(
                                    text = { Text("View Statement") },
                                    onClick = { showMenu = false; onViewStatement() }
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Vacate Tenant", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.PersonRemove,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = { showMenu = false; onVacateClick() },
                                    modifier = Modifier.testTag("menu_vacate_flat_${flat.flatNumber}")
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete ${flat.unitCategoryEnum.unitPrefix}", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = { showMenu = false; onDeleteFlat() },
                                    modifier = Modifier.testTag("menu_delete_flat_${flat.flatNumber}")
                                )
                            }
                        }
                    }
                    Text(
                        text = flat.nextDueLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiaryContainer
                    )
                }
            }

            if (showMeterPanel) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ElectricBolt,
                                    contentDescription = null,
                                    tint = if (isOverThreshold) MaterialTheme.colorScheme.tertiaryContainer
                                    else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${activeDiscom.consumerIdLabel}: ${flat.uscNumber}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${activeDiscom.shortName} • ${activeDiscom.stateName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = formatInr(flat.electricityBillAmount),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${flat.unitsConsumed} units",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }

                        // Meter & Cap Progress
                        val capRatio = (flat.unitsConsumed.toFloat() / thresholdUnits.toFloat()).coerceIn(0f, 1f)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isOverThreshold) Icons.Rounded.Bolt else Icons.Rounded.Speed,
                                            contentDescription = null,
                                            tint = if (isOverThreshold) MaterialTheme.colorScheme.tertiaryContainer
                                            else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = if (isOverThreshold) "${activeDiscom.shortName} Slab Alert Triggered" else "Monthly Cap Monitor",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isOverThreshold) MaterialTheme.colorScheme.tertiaryContainer
                                            else MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    Text(
                                        text = "${flat.unitsConsumed} / $thresholdUnits U",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isOverThreshold) MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.primary
                                    )
                                }

                                AnimatedGradientProgressBar(
                                    targetFraction = capRatio,
                                    height = 8.dp,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    fillBrush = Brush.horizontalGradient(
                                        colors = if (isOverThreshold) {
                                            listOf(MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.error)
                                        } else {
                                            listOf(MaterialTheme.colorScheme.primary, HeroGlowMint)
                                        }
                                    )
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Rdg: ${flat.prevMeterReading} → ${flat.currMeterReading}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = if (isOverThreshold) "+${flat.unitsConsumed - thresholdUnits}U over cap"
                                        else "${thresholdUnits - flat.unitsConsumed}U left",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isOverThreshold) MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onSyncSingleFlat)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CloudDone,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Fetch Bill",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onViewPortalBreakdown)
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "View Portal Breakdown",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (flat.commonElectricityAmount > 0L) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SoftLavenderBadge.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ElectricBolt,
                                contentDescription = null,
                                tint = AiAccentIndigo,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Common Current Added: ${formatInr(flat.commonElectricityAmount)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "Total Bill ${formatInr(flat.totalPayableBill)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AiAccentIndigo
                        )
                    }
                }
            }

            TenantKycAndUpiBadgesRow(flat = flat, onClick = onViewStatement)

            // Dual settlement banner: manual collect button OR automatic UPI notification sync
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.20f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Payments,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Rent pending — mark received manually below or auto-settle via UPI payment",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onWhatsAppClick,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        contentColor = MaterialTheme.colorScheme.primary
                    ),
                    elevation = ButtonDefaults.buttonElevation(0.dp)
                ) {
                    Icon(
                        imageVector = if (isOverThreshold) Icons.Rounded.NotificationsActive else Icons.Rounded.ChatBubbleOutline,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isOverThreshold) "Re-ping Alert" else "WhatsApp Bill",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = onCollectClick,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("collect_rent_${flat.flatNumber}"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = if (dueAmount in 1L..500L) Icons.Rounded.DoneAll else Icons.Rounded.Payments,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (dueAmount in 1L..500L) "Clear ${formatInr(dueAmount)}" else "Mark Rent Received",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun TenantKycAndUpiBadgesRow(
    flat: FlatUnit,
    onClick: () -> Unit
) {
    val hasSenderName = flat.paymentSenderName.isNotBlank()
    val hasUpi = flat.tenantUpiId.isNotBlank()
    val hasAadhaar = flat.aadhaarNumber.isNotBlank() || flat.aadhaarDocName.isNotBlank()
    val hasAgreement = flat.rentalAgreementName.isNotBlank()
    if (!hasSenderName && !hasUpi && !hasAadhaar && !hasAgreement) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (hasSenderName) {
            Surface(
                shape = CircleShape,
                color = SoftMintBadge,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onClick)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Sender: ${flat.paymentSenderName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (hasUpi) {
            Surface(
                shape = CircleShape,
                color = SoftMintBadge,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onClick)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCode2,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "UPI: ${flat.tenantUpiId}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (hasAadhaar) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onClick)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Badge,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Aadhaar KYC",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
        if (hasAgreement) {
            Surface(
                shape = CircleShape,
                color = SoftLavenderBadge,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onClick)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = null,
                        tint = OnSoftLavenderBadge,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Agreement PDF",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnSoftLavenderBadge
                    )
                }
            }
        }
    }
}

@Composable
private fun VacantFlatCard(
    flat: FlatUnit,
    onAddTenant: () -> Unit,
    onDeleteFlat: () -> Unit,
    onPastTenants: () -> Unit
) {
    ElevatedLedgerCard(accentColor = AiAccentIndigo) {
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
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(SoftLavenderBadge),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DoorFront,
                            contentDescription = null,
                            tint = OnSoftLavenderBadge,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "To-Let",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = flat.unitSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                var showVacantMenu by remember { mutableStateOf(false) }
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = formatInr(flat.monthlyRent),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Expected Rent",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { showVacantMenu = true },
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("tenant_menu_${flat.flatNumber}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Manage or delete vacant unit",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        DropdownMenu(expanded = showVacantMenu, onDismissRequest = { showVacantMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Add Tenant") },
                                onClick = { showVacantMenu = false; onAddTenant() }
                            )
                            DropdownMenuItem(
                                text = { Text("Past Tenants") },
                                onClick = { showVacantMenu = false; onPastTenants() }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Delete ${flat.unitCategoryEnum.unitPrefix}", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = { showVacantMenu = false; onDeleteFlat() },
                                modifier = Modifier.testTag("menu_delete_flat_${flat.flatNumber}")
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = flat.dueLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = flat.nextDueLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Image(
                        painter = painterResource(id = R.drawable.img_vacant_studio_1794930814008),
                        contentDescription = "Vacant studio interior",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(96.dp)
                            .height(74.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onPastTenants,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        contentColor = MaterialTheme.colorScheme.secondary
                    ),
                    elevation = ButtonDefaults.buttonElevation(0.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Past Tenants", style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = onDeleteFlat,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("vacant_delete_flat_${flat.flatNumber}"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    elevation = ButtonDefaults.buttonElevation(0.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Delete ${flat.unitCategoryEnum.unitPrefix}", style = MaterialTheme.typography.labelMedium)
                }
            }

            Button(
                onClick = onAddTenant,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboard_vacant_${flat.flatNumber}"),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.PersonAdd,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("+ Add Tenant", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
