package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CashFlowEntry
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.data.model.UnitCategory
import com.example.ui.RentLedgerDashboardData
import com.example.ui.RentLedgerViewModel
import com.example.ui.components.AnimatedGradientProgressBar
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.ElevatedLedgerCard
import com.example.ui.components.EmeraldHeroCard
import com.example.ui.components.FrostedHeroStatTile
import com.example.ui.components.aiSurfaceBrush
import com.example.ui.components.emeraldHeroBrush
import com.example.ui.components.formatInr
import com.example.ui.theme.AiAccentIndigo
import com.example.ui.theme.AiBadgeBg
import com.example.ui.theme.AiBorderGlow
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
fun DashboardScreen(
    data: RentLedgerDashboardData,
    onChangeCycleMonth: (String) -> Unit,
    onOpenNewCycleModal: () -> Unit,
    onOpenAddExpense: () -> Unit,
    onOpenAddFlat: () -> Unit,
    onOpenReceiveRent: (FlatUnit?) -> Unit,
    onNavigateToBills: () -> Unit,
    onNavigateToExpenses: () -> Unit,
    onSendReminder: (FlatUnit) -> Unit,
    onNotifyAllPending: () -> Unit,
    onOpenCashFlowDetail: (CashFlowEntry) -> Unit,
    onOpenPropertySettings: () -> Unit,
    onNavigateToOverview: () -> Unit = {},
    onNavigateToMaintenance: () -> Unit = {},
    onOpenAddMaintenance: () -> Unit = {},
    onOpenAiAssistant: () -> Unit = {},
    onOpenTenantCategory: (UnitCategory) -> Unit = {}
) {
    var showMonthMenu by remember { mutableStateOf(false) }
    val activeMonthLabel = if (data.showAllCycles) RentLedgerViewModel.ALL_CYCLES_LABEL else data.activeProperty.cycleMonth
    val urgentFlats = remember(data.flats) {
        data.flats.filter { it.flatStatusEnum != FlatStatus.VACANT && !it.isRentSettled }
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
                    .testTag("dashboard_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Month selector + Active Cycle badge
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { showMonthMenu = true }
                                    .testTag("dashboard_month_picker")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CalendarMonth,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = activeMonthLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.ExpandMore,
                                        contentDescription = "Select month",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = showMonthMenu,
                                onDismissRequest = { showMonthMenu = false }
                            ) {
                                data.availableCycleMonths.forEach { month ->
                                    DropdownMenuItem(
                                        text = { Text(month) },
                                        onClick = {
                                            showMonthMenu = false
                                            onChangeCycleMonth(month)
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(RentLedgerViewModel.ALL_CYCLES_LABEL) },
                                    onClick = {
                                        showMonthMenu = false
                                        onChangeCycleMonth(RentLedgerViewModel.ALL_CYCLES_LABEL)
                                    }
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "+ Generate Next Cycle Bills",
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    },
                                    onClick = {
                                        showMonthMenu = false
                                        onOpenNewCycleModal()
                                    }
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = MintFixed,
                            border = BorderStroke(1.dp, HeroGlowMint.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                                Text(
                                    text = if (data.showAllCycles) "All Cycles" else "Active Cycle",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = OnMintFixed
                                )
                            }
                        }
                    }
                }

                // Property Banner Card with Architectural Thumbnail
                item {
                    ElevatedLedgerCard(
                        onClick = onOpenPropertySettings
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_property_skyline_1794985883646),
                                    contentDescription = "Property building thumbnail",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = data.activeProperty.subTitle,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = data.activeProperty.address,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (data.occupiedCount == 0 && data.vacantCount == 0) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MintFixed
                                    ) {
                                        Text(
                                            text = "0 Units • Setup",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = OnMintFixed,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                        )
                                    }
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MintFixed
                                    ) {
                                        Text(
                                            text = "${data.occupiedCount} Occ",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = OnMintFixed,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.errorContainer
                                    ) {
                                        Text(
                                            text = "${data.vacantCount} Vac",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Signature Forest Emerald Gradient Hero Card
                item {
                    EmeraldHeroCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Net Balance In-Hand",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MintFixed.copy(alpha = 0.9f)
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = MintFixed,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable(onClick = onNavigateToOverview)
                                        .testTag("dashboard_view_overview_chip")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                                            contentDescription = "Open Financial Overview charts",
                                            tint = OnMintFixed,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        val isFresh = data.flats.isEmpty() && data.expenses.isEmpty()
                                        Text(
                                            text = if (isFresh) "Fresh Ledger" else "${data.netMarginPercent}% Margin",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = OnMintFixed
                                        )
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = formatInr(data.netBalance),
                                    style = MaterialTheme.typography.displayLarge,
                                    color = Color.White
                                )
                                Text(
                                    text = "reconciled",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = MintFixed.copy(alpha = 0.85f),
                                    modifier = Modifier.padding(bottom = 7.dp)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FrostedHeroStatTile(modifier = Modifier.weight(1f)) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Collected",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MintFixed.copy(alpha = 0.9f)
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(HeroGlowMint.copy(alpha = 0.25f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.ArrowDownward,
                                                    contentDescription = null,
                                                    tint = MintFixed,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = formatInr(data.totalCollected),
                                            style = MaterialTheme.typography.titleLarge,
                                            color = Color.White
                                        )
                                        val paidUnitsSubtitle = when {
                                            data.residentialOccupiedCount > 0 && data.commercialOccupiedCount > 0 ->
                                                "${data.paidFlatsCount}/${data.occupiedCount} units paid"
                                            data.commercialOccupiedCount > 0 ->
                                                "${data.paidFlatsCount}/${data.occupiedCount} shops paid"
                                            else ->
                                                "${data.paidFlatsCount} flats paid"
                                        }
                                        Text(
                                            text = paidUnitsSubtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.78f)
                                        )
                                    }
                                }

                                FrostedHeroStatTile(
                                    modifier = Modifier.weight(1f),
                                    onClick = onNavigateToExpenses
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Expenses",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = PeachTertiaryFixed.copy(alpha = 0.95f)
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(PeachTertiaryFixed.copy(alpha = 0.22f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.ArrowUpward,
                                                    contentDescription = null,
                                                    tint = PeachTertiaryFixed,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = "-${formatInr(data.totalExpenses)}",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = Color.White
                                        )
                                        Text(
                                            text = "${data.expenseCount} bills paid",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.78f)
                                        )
                                    }
                                }
                            }

                            if (data.totalExpectedAmount > 0L) {
                                FrostedHeroStatTile(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("dashboard_total_expected_card")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 11.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = "Total Amount (Flats + Shops)",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MintFixed.copy(alpha = 0.95f)
                                            )
                                            Text(
                                                text = "${data.residentialOccupiedCount} Flats (${formatInr(data.residentialExpectedAmount)}) + ${data.commercialOccupiedCount} Shops (${formatInr(data.commercialExpectedAmount)})",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color.White.copy(alpha = 0.80f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = formatInr(data.totalExpectedAmount),
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White,
                                            modifier = Modifier.testTag("dashboard_total_expected_amount")
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                val hasTarget = data.effectiveRentTarget > 0L || data.occupiedCount > 0
                                val pendingUnitNoun = when {
                                    data.residentialOccupiedCount > 0 && data.commercialOccupiedCount > 0 -> "units"
                                    data.commercialOccupiedCount > 0 -> "shops"
                                    else -> "flats"
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (hasTarget) {
                                            "Rent Target: ${data.rentTargetPercent}% achieved"
                                        } else {
                                            "Rent Target: Not configured"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "${formatInr(data.pendingRentTotal)} pending (${data.pendingFlatsCount} $pendingUnitNoun)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = PeachTertiaryFixed
                                    )
                                }

                                val progressFraction = if (data.rentTargetPercent <= 0) {
                                    0f
                                } else {
                                    (data.rentTargetPercent / 100f).coerceIn(0.05f, 1f)
                                }
                                AnimatedGradientProgressBar(
                                    targetFraction = progressFraction,
                                    height = 9.dp,
                                    trackColor = HeroGlassFill,
                                    fillBrush = Brush.horizontalGradient(listOf(HeroGlowMint, MintFixed))
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = when {
                                            data.totalExpectedAmount > 0L ->
                                                "Total: ${formatInr(data.totalExpectedAmount)} (${data.residentialOccupiedCount} flats • ${data.commercialOccupiedCount} shops)"
                                            data.activeProperty.rentTarget > 0L ->
                                                "Target: ${formatInr(data.activeProperty.rentTarget)}"
                                            else ->
                                                "Tap property card to set target"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.76f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (data.occupiedCount > 0 && data.pendingFlatsCount == 0) {
                                            "All Paid"
                                        } else {
                                            "${data.pendingFlatsCount} Due Today"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.76f)
                                    )
                                }
                            }
                        }
                    }
                }

                // Residential & Commercial Shops Collection Breakdown Card
                item {
                    ElevatedLedgerCard(
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("dashboard_category_collection_card")
                    ) {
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
                                        text = "Collection by Category",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (data.totalExpectedAmount > 0L) {
                                            "Total ${formatInr(data.totalExpectedAmount)} (${data.residentialOccupiedCount} flats + ${data.commercialOccupiedCount} shops)"
                                        } else {
                                            "Residential flats & commercial shops summary"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    shape = CircleShape,
                                    color = MintFixed
                                ) {
                                    Text(
                                        text = formatInr(data.totalCollected),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = OnMintFixed,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // Residential Collection Tile
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onOpenTenantCategory(UnitCategory.RESIDENTIAL) }
                                        .testTag("dashboard_residential_collection_tile")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(SoftMintBadge),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Apartment,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            Text(
                                                text = "Residential",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = formatInr(data.residentialCollected),
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "Total: ${formatInr(data.residentialExpectedAmount)}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.testTag("dashboard_residential_total_text")
                                        )
                                        Text(
                                            text = if (data.residentialPending > 0L) {
                                                "${formatInr(data.residentialPending)} due • ${data.residentialCount} flats"
                                            } else {
                                                "${data.residentialPaidCount}/${data.residentialOccupiedCount} paid • ${data.residentialCount} flats"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                // Commercial Shops Collection Tile
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onOpenTenantCategory(UnitCategory.COMMERCIAL) }
                                        .testTag("dashboard_commercial_collection_tile")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(SoftLavenderBadge),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Storefront,
                                                    contentDescription = null,
                                                    tint = OnSoftLavenderBadge,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            Text(
                                                text = "Commercial",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = formatInr(data.commercialCollected),
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                            color = AiAccentIndigo
                                        )
                                        Text(
                                            text = "Total: ${formatInr(data.commercialExpectedAmount)}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.testTag("dashboard_commercial_total_text")
                                        )
                                        Text(
                                            text = if (data.commercialPending > 0L) {
                                                "${formatInr(data.commercialPending)} due • ${data.commercialCount} shops"
                                            } else {
                                                "${data.commercialPaidCount}/${data.commercialOccupiedCount} paid • ${data.commercialCount} shops"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            if (data.totalCollected > 0L) {
                                val resPct = ((data.residentialCollected * 100L) / data.totalCollected).toInt().coerceIn(0, 100)
                                val comPct = 100 - resPct
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    ) {
                                        if (resPct > 0) {
                                            Box(
                                                modifier = Modifier
                                                    .weight(resPct.toFloat())
                                                    .fillMaxSize()
                                                    .background(MaterialTheme.colorScheme.primary)
                                            )
                                        }
                                        if (comPct > 0) {
                                            Box(
                                                modifier = Modifier
                                                    .weight(comPct.toFloat())
                                                    .fillMaxSize()
                                                    .background(AiAccentIndigo)
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Residential $resPct%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "Commercial Shops $comPct%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AiAccentIndigo
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3 Quick Actions Row
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickActionTile(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_add_expense"),
                            icon = Icons.Rounded.Add,
                            title = "Add Expense",
                            subtitle = "Bills/Staff",
                            iconBg = SoftSlateBadge,
                            iconTint = OnSoftSlateBadge,
                            highlighted = false,
                            onClick = onOpenAddExpense
                        )
                        QuickActionTile(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_receive_rent"),
                            icon = Icons.Rounded.AccountBalanceWallet,
                            title = "Receive",
                            subtitle = "Record Rent",
                            iconBg = HeroGlassFill,
                            iconTint = MintFixed,
                            highlighted = true,
                            onClick = { onOpenReceiveRent(urgentFlats.firstOrNull()) }
                        )
                        QuickActionTile(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_auto_bill"),
                            icon = Icons.Rounded.ChatBubbleOutline,
                            title = "Auto Bill",
                            subtitle = "WhatsApp",
                            iconBg = SoftLavenderBadge,
                            iconTint = OnSoftLavenderBadge,
                            highlighted = false,
                            onClick = onNavigateToBills
                        )
                    }
                }

                // Urgent Collections Card
                item {
                    ElevatedLedgerCard(
                        accentColor = if (urgentFlats.isNotEmpty()) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primary
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.tertiaryContainer)
                                    )
                                    Text(
                                        text = "Urgent Collections",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = PeachTertiaryFixed
                                    ) {
                                        Text(
                                            text = "${urgentFlats.size} Tenants",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = OnPeachTertiaryFixed,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                if (urgentFlats.isNotEmpty()) {
                                    TextButton(
                                        onClick = onNotifyAllPending,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier.testTag("notify_all_button")
                                    ) {
                                        Text(
                                            text = "Notify All",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }

                            if (data.flats.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "No tenants added yet",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Add your first flat or tenant to begin tracking monthly rent and pending collections.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable(onClick = onOpenAddFlat)
                                                .testTag("dashboard_add_first_flat_button")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Add,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = "Add First Flat / Tenant",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onPrimary
                                                )
                                            }
                                        }
                                    }
                                }
                            } else if (urgentFlats.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MintFixed.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "All tenant dues are settled for this cycle!",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = OnMintFixed,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            } else {
                                urgentFlats.take(3).forEach { flat ->
                                    UrgentCollectionRow(
                                        flat = flat,
                                        onClickRow = { onOpenReceiveRent(flat) },
                                        onSendClick = { onSendReminder(flat) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Recent Cash Flow Card
                item {
                    ElevatedLedgerCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(SoftMintBadge),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                    Text(
                                        text = "Recent Cash Flow",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                TextButton(
                                    onClick = onNavigateToExpenses,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                ) {
                                    Text(
                                        text = "View Ledger",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            if (data.cashFlows.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "No cash flow entries recorded for $activeMonthLabel yet. Rent settlements and expenses appear here automatically.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            } else {
                                data.cashFlows.take(5).forEachIndexed { idx, entry ->
                                    CashFlowRow(
                                        entry = entry,
                                        onClick = { onOpenCashFlowDetail(entry) }
                                    )
                                    if (idx < data.cashFlows.take(5).lastIndex) {
                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.surfaceContainer,
                                            thickness = 1.dp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Maintenance & Repairs Summary Card
                item {
                    val activeRepairs = data.maintenanceRequests.filter { !it.isResolved }
                    ElevatedLedgerCard(
                        modifier = Modifier.testTag("dashboard_maintenance_card")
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
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(PeachTertiaryFixed),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Build,
                                            contentDescription = null,
                                            tint = OnPeachTertiaryFixed,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = "Maintenance & Repairs",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (activeRepairs.isNotEmpty()) PeachTertiaryFixed else MintFixed
                                    ) {
                                        Text(
                                            text = "${activeRepairs.size} Open",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (activeRepairs.isNotEmpty()) OnPeachTertiaryFixed else OnMintFixed,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                TextButton(
                                    onClick = onNavigateToMaintenance,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.testTag("dashboard_view_repairs_button")
                                ) {
                                    Text(
                                        text = "Manage",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            if (activeRepairs.isEmpty()) {
                                Text(
                                    text = if (data.resolvedMaintenanceCount > 0) {
                                        "All ${data.resolvedMaintenanceCount} repair ticket(s) resolved. Log a new issue anytime."
                                    } else {
                                        "Track plumbing, electrical, or flat repairs and mark them resolved."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                activeRepairs.take(2).forEach { req ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable(onClick = onNavigateToMaintenance)
                                            .padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = req.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${req.categoryEnum.label} • ${req.unitLabel}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Surface(shape = CircleShape, color = PeachTertiaryFixed) {
                                            Text(
                                                text = req.statusEnum.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = OnPeachTertiaryFixed,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(onClick = onOpenAddMaintenance)
                                    .testTag("dashboard_log_repair_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Log Repair Request",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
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

@Composable
private fun QuickActionTile(
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
private fun UrgentCollectionRow(
    flat: FlatUnit,
    onClickRow: () -> Unit,
    onSendClick: () -> Unit
) {
    val avatarDrawable = when (flat.avatarKey) {
        "vikrant" -> R.drawable.img_avatar_vikrant_1794930814354
        "rahul" -> R.drawable.img_avatar_rahul_1794930815474
        else -> null
    }
    val isUrgentOverdue = flat.dueLabel.contains("Overdue", ignoreCase = true)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClickRow)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(modifier = Modifier.size(44.dp)) {
                    if (avatarDrawable != null) {
                        Image(
                            painter = painterResource(id = avatarDrawable),
                            contentDescription = flat.tenantName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = flat.tenantName.take(2).uppercase(),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(11.dp)
                            .clip(CircleShape)
                            .background(
                                if (isUrgentOverdue) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.tertiaryContainer
                            )
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = flat.tenantName,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = flat.flatNumber,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    val pendingNote = flat.dueLabel
                        .takeIf { it.isNotBlank() && !it.contains("Active", ignoreCase = true) }
                        ?: "Rent pending • Tap to collect or wait for UPI"
                    Text(
                        text = pendingNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = formatInr(flat.effectivePendingAmount),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = "Rent Pending",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(emeraldHeroBrush())
                        .clickable(onClick = onSendClick)
                        .minimumInteractiveComponentSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send WhatsApp reminder to ${flat.tenantName}",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CashFlowRow(
    entry: CashFlowEntry,
    onClick: () -> Unit
) {
    val icon = when {
        entry.inflow -> Icons.Rounded.AccountBalanceWallet
        entry.categoryBadge.contains("Utility", ignoreCase = true) -> Icons.Rounded.Bolt
        entry.categoryBadge.contains("Staff", ignoreCase = true) -> Icons.Rounded.Security
        else -> Icons.Rounded.Build
    }
    val iconBg = if (entry.inflow) SoftMintBadge else SoftSlateBadge
    val iconTint = if (entry.inflow) MaterialTheme.colorScheme.primary else OnSoftSlateBadge

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (entry.inflow) MintFixed else MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Text(
                            text = entry.categoryBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (entry.inflow) OnMintFixed else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = entry.timeLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = formatInr(entry.amount, showPlus = entry.inflow),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = if (entry.inflow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = entry.proofLabel,
                style = MaterialTheme.typography.bodySmall,
                color = if (entry.inflow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
