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
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storefront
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
import androidx.compose.ui.draw.rotate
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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.LaunchedEffect
import com.example.ui.components.AnimatedGradientProgressBar
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.ElevatedLedgerCard
import com.example.ui.components.TenantCategoryGradientTabs
import com.example.ui.components.TenantCategorySummaryBar
import com.example.ui.components.TenantCurrentBillBox
import com.example.ui.components.emeraldHeroBrush
import com.example.ui.components.formatInr
import com.example.ui.theme.AiAccentIndigo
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
    @Suppress("UNUSED_PARAMETER") onShareBill: (FlatUnit) -> Unit,
    @Suppress("UNUSED_PARAMETER") onSendWhatsApp: (FlatUnit) -> Unit,
    onOpenPastTenants: (FlatUnit) -> Unit,
    onOpenStatement: (FlatUnit) -> Unit,
    @Suppress("UNUSED_PARAMETER") onSwitchPropertyClick: () -> Unit,
    onOpenCommonCurrentModal: () -> Unit = {},
    activeCategory: UnitCategory = UnitCategory.RESIDENTIAL,
    onCategoryChange: (UnitCategory) -> Unit = {},
    onOpenElectricityBoardPicker: () -> Unit = {},
    onOpenWhatsAppSettings: (FlatUnit) -> Unit = {},
    onOpenDiscomSmsSync: () -> Unit = {},
    discomListenerEnabled: Boolean = false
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
    var selectedCategory by remember(activeCategory) { mutableStateOf(activeCategory) }

    val activeCategoryFlats = if (selectedCategory == UnitCategory.COMMERCIAL) commercialFlats else residentialFlats

    val advanceCount = remember(activeCategoryFlats) {
        activeCategoryFlats.count { it.isRentSettled && it.advanceAmount > 0L }
    }
    val pendingCount = remember(activeCategoryFlats) {
        activeCategoryFlats.count { it.flatStatusEnum != FlatStatus.VACANT && !it.isRentSettled }
    }
    val vacantCount = remember(activeCategoryFlats) {
        activeCategoryFlats.count { it.flatStatusEnum == FlatStatus.VACANT }
    }

    val filteredResidentialFlats = remember(residentialFlats, searchQuery, activeFilter) {
        filterFlatsList(residentialFlats, searchQuery, activeFilter)
    }
    val filteredCommercialFlats = remember(commercialFlats, searchQuery, activeFilter) {
        filterFlatsList(commercialFlats, searchQuery, activeFilter)
    }

    LaunchedEffect(searchQuery, filteredResidentialFlats.size, filteredCommercialFlats.size) {
        if (searchQuery.isNotBlank()) {
            val currentMatches = if (selectedCategory == UnitCategory.COMMERCIAL) {
                filteredCommercialFlats.size
            } else {
                filteredResidentialFlats.size
            }
            if (currentMatches == 0) {
                if (selectedCategory == UnitCategory.RESIDENTIAL && filteredCommercialFlats.isNotEmpty()) {
                    selectedCategory = UnitCategory.COMMERCIAL
                    onCategoryChange(UnitCategory.COMMERCIAL)
                } else if (selectedCategory == UnitCategory.COMMERCIAL && filteredResidentialFlats.isNotEmpty()) {
                    selectedCategory = UnitCategory.RESIDENTIAL
                    onCategoryChange(UnitCategory.RESIDENTIAL)
                }
            }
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
                // Search & Filter Controls (Top of Tenants page)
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
                                    text = "Search flat, shop, tenant, or USC number...",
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
                            count = activeCategoryFlats.size,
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

                // Green Gradient Residential & Commercial Category Tabs
                item(key = "tenant_category_tabs") {
                    TenantCategoryGradientTabs(
                        selectedCategory = selectedCategory,
                        residentialCount = residentialFlats.size,
                        commercialCount = commercialFlats.size,
                        onSelectCategory = { category ->
                            selectedCategory = category
                            onCategoryChange(category)
                        }
                    )
                }

                // Selected Category Summary & Quick Add Strip
                item(key = "tenant_category_summary") {
                    val isCommercial = selectedCategory == UnitCategory.COMMERCIAL
                    TenantCategorySummaryBar(
                        category = selectedCategory,
                        expectedAmount = if (isCommercial) data.commercialExpectedAmount else data.residentialExpectedAmount,
                        collectedAmount = if (isCommercial) data.commercialCollected else data.residentialCollected,
                        pendingAmount = if (isCommercial) data.commercialPending else data.residentialPending,
                        onQuickAddUnit = {
                            onCategoryChange(selectedCategory)
                            onOpenAddFlatModal(null)
                        }
                    )
                }

                // Displayed Tenants List for the Active Tab
                item(key = "tenant_category_content") {
                    AnimatedContent(
                        targetState = selectedCategory,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "tenant_tab_content"
                    ) { category ->
                        val isCommercial = category == UnitCategory.COMMERCIAL
                        TenantAccordionBody(
                            category = category,
                            allCategoryFlats = if (isCommercial) commercialFlats else residentialFlats,
                            filteredFlats = if (isCommercial) filteredCommercialFlats else filteredResidentialFlats,
                            thresholdUnits = data.activeProperty.unitAlertThreshold,
                            activeDiscom = activeDiscom,
                            onOpenAddUnit = {
                                onCategoryChange(category)
                                onOpenAddFlatModal(null)
                            },
                            onOpenReceiveModal = onOpenReceiveModal,
                            onOpenVacateModal = onOpenVacateModal,
                            onOpenTsspdclModal = onOpenTsspdclModal,
                            onOpenEditFlat = onOpenAddFlatModal,
                            onRequestDeleteFlat = { flatPendingDelete = it },
                            onOpenPastTenants = onOpenPastTenants,
                            onOpenStatement = onOpenStatement,
                            onSyncPortalNow = onSyncPortalNow,
                            onOpenWhatsAppSettings = onOpenWhatsAppSettings
                        )
                    }
                }

                // Bottom Section 1: Common Current Bill Card (Split/Add to Tenant Bills)
                item(key = "common_current_bill") {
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
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = when {
                                                scopedFlats.isEmpty() ->
                                                    "Add occupied ${billScope.unitWordPlural} to split common current bill"
                                                currentPerFlat > 0L ->
                                                    "Total ${formatInr(activeBuildingTotal)} • ${formatInr(currentPerFlat)}/flat in ${scopedFlats.size} ${billScope.label}"
                                                else ->
                                                    "USC 111138003* auto-splits to Residential flats only"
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
                                            "Meter: ${activeProp.commonMeterConsumerNo}"
                                        } else {
                                            "Manual Split"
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

                // Bottom Section 2: Local State Electricity Tariff Board Card (Manual meter calculation)
                item(key = "manual_tariff_board") {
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
                                            text = "${activeDiscom.shortName} Manual Tariff Board",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${activeDiscom.stateName} • Manual Meter Readings • ${data.occupiedCount} Units",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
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
                                    color = if (discomListenerEnabled) MaterialTheme.colorScheme.primary else SoftMintBadge,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable(onClick = onOpenDiscomSmsSync)
                                        .testTag("tenants_open_discom_sms_sync_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ElectricBolt,
                                            contentDescription = "Auto-fetch TGSPDCL Messages",
                                            tint = if (discomListenerEnabled) Color.White else OnMintFixed,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = if (discomListenerEnabled) "Messages • LIVE" else "Fetch Messages",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (discomListenerEnabled) Color.White else OnMintFixed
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
            }
        }
    }
}

private fun filterFlatsList(
    flats: List<FlatUnit>,
    searchQuery: String,
    activeFilter: TenantFilterTab
): List<FlatUnit> {
    val q = searchQuery.trim().lowercase()
    return flats.filter { flat ->
        val matchesTab = when (activeFilter) {
            TenantFilterTab.ALL -> true
            TenantFilterTab.ADVANCE -> flat.isRentSettled && flat.advanceAmount > 0L
            TenantFilterTab.PENDING -> flat.flatStatusEnum != FlatStatus.VACANT && !flat.isRentSettled
            TenantFilterTab.VACANT -> flat.flatStatusEnum == FlatStatus.VACANT
        }
        val matchesQuery = q.isEmpty() ||
            flat.flatNumber.lowercase().contains(q) ||
            flat.tenantName.lowercase().contains(q) ||
            flat.unitSubtitle.lowercase().contains(q) ||
            flat.uscNumber.lowercase().contains(q)
        matchesTab && matchesQuery
    }
}

@Composable
private fun TenantAccordionBody(
    category: UnitCategory,
    allCategoryFlats: List<FlatUnit>,
    filteredFlats: List<FlatUnit>,
    thresholdUnits: Long,
    activeDiscom: ElectricityDiscom,
    onOpenAddUnit: () -> Unit,
    onOpenReceiveModal: (FlatUnit) -> Unit,
    onOpenVacateModal: (FlatUnit) -> Unit,
    onOpenTsspdclModal: (FlatUnit) -> Unit,
    onOpenEditFlat: (FlatUnit) -> Unit,
    onRequestDeleteFlat: (FlatUnit) -> Unit,
    onOpenPastTenants: (FlatUnit) -> Unit,
    onOpenStatement: (FlatUnit) -> Unit,
    onSyncPortalNow: () -> Unit,
    onOpenWhatsAppSettings: (FlatUnit) -> Unit
) {
    val isCommercial = category == UnitCategory.COMMERCIAL
    val accentColor = if (isCommercial) AiAccentIndigo else MaterialTheme.colorScheme.primary

    if (allCategoryFlats.isEmpty()) {
        ElevatedLedgerCard(accentColor = accentColor) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(if (isCommercial) SoftLavenderBadge else MintFixed),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isCommercial) Icons.Rounded.Storefront else Icons.Rounded.PersonAdd,
                        contentDescription = null,
                        tint = if (isCommercial) OnSoftLavenderBadge else OnMintFixed,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Text(
                    text = if (isCommercial) "No commercial shops yet" else "No residential flats yet",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (isCommercial) {
                        "Add your retail shops, offices, or clinics to track commercial rent and current bills."
                    } else {
                        "Add your first residential flat to track monthly rent, deposits, and current bills."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onOpenAddUnit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("add_new_flat_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddCircle,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isCommercial) "Add First Commercial Shop" else "Add First Flat / Tenant",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    } else if (filteredFlats.isEmpty()) {
        ElevatedLedgerCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = if (isCommercial) "No matching shops found" else "No matching flats found",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Try clearing the search query or switching status filter pills.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            filteredFlats.forEach { flat ->
                androidx.compose.runtime.key(flat.id) {
                    when {
                        flat.flatStatusEnum == FlatStatus.VACANT -> VacantFlatCard(
                            flat = flat,
                            onAddTenant = { onOpenEditFlat(flat) },
                            onDeleteFlat = { onRequestDeleteFlat(flat) },
                            onPastTenants = { onOpenPastTenants(flat) }
                        )
                        !flat.isRentSettled -> PendingFlatCard(
                            flat = flat,
                            thresholdUnits = thresholdUnits,
                            activeDiscom = activeDiscom,
                            onCollectClick = { onOpenReceiveModal(flat) },
                            onVacateClick = { onOpenVacateModal(flat) },
                            onDeleteFlat = { onRequestDeleteFlat(flat) },
                            onEditFlat = { onOpenEditFlat(flat) },
                            onViewStatement = { onOpenStatement(flat) },
                            onSyncSingleFlat = onSyncPortalNow,
                            onViewPortalBreakdown = { onOpenTsspdclModal(flat) },
                            onOpenWhatsAppSettings = { onOpenWhatsAppSettings(flat) }
                        )
                        else -> ActivePaidOrAdvanceCard(
                            flat = flat,
                            thresholdUnits = thresholdUnits,
                            activeDiscom = activeDiscom,
                            onVacateClick = { onOpenVacateModal(flat) },
                            onDeleteFlat = { onRequestDeleteFlat(flat) },
                            onEditFlat = { onOpenEditFlat(flat) },
                            onOpenMeter = { onOpenTsspdclModal(flat) },
                            onViewStatement = { onOpenStatement(flat) },
                            onOpenWhatsAppSettings = { onOpenWhatsAppSettings(flat) }
                        )
                    }
                }
            }

            Button(
                onClick = onOpenAddUnit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("add_new_flat_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = Color.White
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddCircle,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isCommercial) "Add New Commercial Shop" else "Add New Flat / Tenant",
                    style = MaterialTheme.typography.labelLarge
                )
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
    @Suppress("UNUSED_PARAMETER") thresholdUnits: Long,
    @Suppress("UNUSED_PARAMETER") activeDiscom: ElectricityDiscom,
    onVacateClick: () -> Unit,
    onDeleteFlat: () -> Unit,
    onEditFlat: () -> Unit,
    onOpenMeter: () -> Unit,
    onViewStatement: () -> Unit,
    onOpenWhatsAppSettings: () -> Unit = {}
) {
    var expanded by remember(flat.id) { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "paid_tenant_chevron_${flat.id}"
    )
    val showMeterPanel = flat.uscNumber.isNotBlank() ||
        flat.electricityBillAmount > 0L ||
        flat.electricityBillDueDate.isNotBlank() ||
        flat.electricityBillPaid

    ElevatedLedgerCard(accentColor = MaterialTheme.colorScheme.primary) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Accordion Header (click anywhere to expand/collapse details)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("tenant_card_accordion_${flat.flatNumber}"),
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
                            Text(
                                text = flat.flatNumber,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = flat.tenantName,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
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

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box {
                            IconButton(
                                onClick = { showMenu = true },
                                modifier = Modifier
                                    .size(34.dp)
                                    .testTag("tenant_menu_${flat.flatNumber}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Manage, vacate, or delete tenant",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(19.dp)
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
                                DropdownMenuItem(
                                    text = { Text("WhatsApp Settings") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.ChatBubbleOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = { showMenu = false; onOpenWhatsAppSettings() },
                                    modifier = Modifier.testTag("menu_whatsapp_settings_${flat.flatNumber}")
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

                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(
                                    if (expanded) SoftMintBadge else MaterialTheme.colorScheme.surfaceContainerLow
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = if (expanded) "Collapse tenant details" else "Expand tenant details",
                                tint = if (expanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(20.dp)
                                    .rotate(chevronRotation)
                            )
                        }
                    }
                }

                // Compact Status Strip visible while collapsed & expanded
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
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
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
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
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = OnMintFixed
                            )
                        }
                    }

                    Text(
                        text = flat.nextDueLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Expandable Tenant Details Body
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
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    )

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
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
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

                    if (showMeterPanel) {
                        TenantCurrentBillBox(
                            flat = flat,
                            onEditClick = onOpenMeter
                        )
                    }

                    if (flat.effectiveCommonElectricityForBill > 0L) {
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
                                        text = "Common Current: ${formatInr(flat.effectiveCommonElectricityForBill)}",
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
                }
            }
        }
    }
}

@Composable
private fun PendingFlatCard(
    flat: FlatUnit,
    thresholdUnits: Long,
    @Suppress("UNUSED_PARAMETER") activeDiscom: ElectricityDiscom,
    onCollectClick: () -> Unit,
    onVacateClick: () -> Unit,
    onDeleteFlat: () -> Unit,
    onEditFlat: () -> Unit,
    onViewStatement: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onSyncSingleFlat: () -> Unit,
    onViewPortalBreakdown: () -> Unit,
    onOpenWhatsAppSettings: () -> Unit = {}
) {
    var expanded by remember(flat.id) { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "pending_tenant_chevron_${flat.id}"
    )
    val isOverThreshold = flat.unitsConsumed > thresholdUnits
    val showMeterPanel = flat.uscNumber.isNotBlank() ||
        flat.electricityBillAmount > 0L ||
        flat.electricityBillDueDate.isNotBlank() ||
        flat.electricityBillPaid
    val dueAmount = flat.effectivePendingAmount

    ElevatedLedgerCard(
        accentColor = MaterialTheme.colorScheme.error
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Accordion Header (click anywhere to expand/collapse details)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("tenant_card_accordion_${flat.flatNumber}"),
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
                                .background(PeachTertiaryFixed),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = flat.flatNumber,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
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
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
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

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box {
                            IconButton(
                                onClick = { showMenu = true },
                                modifier = Modifier
                                    .size(34.dp)
                                    .testTag("tenant_menu_${flat.flatNumber}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Vacate, settle, or delete tenant",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(19.dp)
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
                                DropdownMenuItem(
                                    text = { Text("WhatsApp Settings") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.ChatBubbleOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = { showMenu = false; onOpenWhatsAppSettings() },
                                    modifier = Modifier.testTag("menu_whatsapp_settings_${flat.flatNumber}")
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

                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(
                                    if (expanded) PeachTertiaryFixed else MaterialTheme.colorScheme.surfaceContainerLow
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = if (expanded) "Collapse tenant details" else "Expand tenant details",
                                tint = if (expanded) OnPeachTertiaryFixed else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(20.dp)
                                    .rotate(chevronRotation)
                            )
                        }
                    }
                }

                // Compact Due Status Strip visible while collapsed & expanded
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = PeachTertiaryFixed,
                        modifier = Modifier
                            .semantics(mergeDescendants = true) {}
                            .testTag("rent_status_badge_${flat.flatNumber}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = OnPeachTertiaryFixed,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (dueAmount > 0L) "Due ${formatInr(dueAmount)}" else "Due",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = OnPeachTertiaryFixed
                            )
                        }
                    }

                    Text(
                        text = flat.nextDueLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Expandable Tenant Details Body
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
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    )

                    if (showMeterPanel) {
                        TenantCurrentBillBox(
                            flat = flat,
                            onEditClick = onViewPortalBreakdown
                        )
                    }

                    if (flat.effectiveCommonElectricityForBill > 0L) {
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
                                        text = "Common Current Added: ${formatInr(flat.effectiveCommonElectricityForBill)}",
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

                    Button(
                        onClick = onCollectClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("collect_rent_${flat.flatNumber}"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(
                            imageVector = if (dueAmount in 1L..500L) Icons.Rounded.DoneAll else Icons.Rounded.Payments,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (dueAmount in 1L..500L) "Clear ${formatInr(dueAmount)}" else "Mark Rent Received",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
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
    var expanded by remember(flat.id) { mutableStateOf(false) }
    var showVacantMenu by remember { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "vacant_tenant_chevron_${flat.id}"
    )

    ElevatedLedgerCard(accentColor = AiAccentIndigo) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Accordion Header (click anywhere to expand/collapse vacant unit details)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("tenant_card_accordion_${flat.flatNumber}"),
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
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = "To-Let",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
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

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box {
                            IconButton(
                                onClick = { showVacantMenu = true },
                                modifier = Modifier
                                    .size(34.dp)
                                    .testTag("tenant_menu_${flat.flatNumber}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Manage or delete vacant unit",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(19.dp)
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

                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(
                                    if (expanded) SoftLavenderBadge else MaterialTheme.colorScheme.surfaceContainerLow
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = if (expanded) "Collapse vacant unit details" else "Expand vacant unit details",
                                tint = if (expanded) OnSoftLavenderBadge else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(20.dp)
                                    .rotate(chevronRotation)
                            )
                        }
                    }
                }

                // Compact Expected Rent Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Expected Rent: ${formatInr(flat.monthlyRent)}/mo",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = AiAccentIndigo
                    )
                    Text(
                        text = if (expanded) "Tap to collapse" else "Tap for details",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            // Expandable Vacant Unit Details Body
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
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    )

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
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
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
                            .height(48.dp)
                            .testTag("onboard_vacant_${flat.flatNumber}"),
                        shape = RoundedCornerShape(12.dp),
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
                        Text("+ Add Tenant", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    }
                }
            }
        }
    }
}
