package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.HomeRepairService
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ExpenseCategory
import com.example.ui.RentLedgerDashboardData
import com.example.ui.RentLedgerViewModel
import com.example.ui.components.AnimatedGradientProgressBar
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.ElevatedLedgerCard
import com.example.ui.components.EmeraldHeroCard
import com.example.ui.components.FrostedHeroStatTile
import com.example.ui.components.formatInr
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
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottom
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStart
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.fill
import com.patrykandpatrick.vico.core.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.core.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.core.cartesian.data.columnSeries
import com.patrykandpatrick.vico.core.cartesian.data.lineSeries
import com.patrykandpatrick.vico.core.cartesian.layer.ColumnCartesianLayer
import com.patrykandpatrick.vico.core.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.core.common.shape.CorneredShape

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinancialOverviewScreen(
    data: RentLedgerDashboardData,
    onOpenRecordRent: () -> Unit,
    onOpenAddExpense: () -> Unit,
    onNavigateToExpenses: () -> Unit,
    onSelectCycleMonth: (String) -> Unit,
    onSaveOwnerPdf: (FinancialOverviewPeriod, FinancialOverviewSnapshot) -> Unit = { _, _ -> },
    onShareOwnerPdf: (FinancialOverviewPeriod, FinancialOverviewSnapshot) -> Unit = { _, _ -> },
    onPreviewOwnerPdf: (FinancialOverviewPeriod, FinancialOverviewSnapshot) -> Unit = { _, _ -> }
) {
    var selectedPeriod by remember(data.showAllCycles) {
        mutableStateOf(
            if (data.showAllCycles) FinancialOverviewPeriod.ALL_MONTHS
            else FinancialOverviewPeriod.CURRENT_MONTH
        )
    }
    var showPdfExportSheet by remember { mutableStateOf(false) }

    val activeCycleCollectedForAggregator = remember(
        data.showAllCycles,
        data.totalCollected,
        data.flats,
        data.allPropertyCashFlows,
        data.activeProperty.cycleMonth,
        data.activeProperty.rentTarget
    ) {
        if (!data.showAllCycles) {
            data.totalCollected
        } else {
            val activeNorm = FinancialOverviewAggregator.normalizeMonthLabel(data.activeProperty.cycleMonth)
            val activeInflows = data.allPropertyCashFlows.filter { cf ->
                cf.inflow && cf.amount > 0L && (
                    cf.cycleMonth.isBlank() ||
                        FinancialOverviewAggregator.normalizeMonthLabel(cf.cycleMonth) == activeNorm
                    )
            }
            RentLedgerViewModel.computeDashboardTotals(
                flats = data.flats,
                inflowCashFlows = activeInflows,
                propertyRentTarget = data.activeProperty.rentTarget
            ).totalCollected
        }
    }

    val activeCycleExpensesForAggregator = remember(
        data.showAllCycles,
        data.totalExpenses,
        data.allPropertyExpenses,
        data.activeProperty.cycleMonth
    ) {
        if (!data.showAllCycles) {
            data.totalExpenses
        } else {
            val activeNorm = FinancialOverviewAggregator.normalizeMonthLabel(data.activeProperty.cycleMonth)
            data.allPropertyExpenses
                .filter { exp ->
                    exp.cycleMonth.isBlank() ||
                        FinancialOverviewAggregator.normalizeMonthLabel(exp.cycleMonth) == activeNorm
                }
                .sumOf { it.amount }
        }
    }

    val snapshot = remember(
        data.allPropertyExpenses,
        data.allPropertyCashFlows,
        data.activeProperty.cycleMonth,
        data.showAllCycles,
        data.totalCollected,
        data.totalExpenses,
        data.netBalance,
        data.netMarginPercent,
        activeCycleCollectedForAggregator,
        activeCycleExpensesForAggregator,
        selectedPeriod
    ) {
        val raw = FinancialOverviewAggregator.buildSnapshot(
            allExpenses = data.allPropertyExpenses,
            allCashFlows = data.allPropertyCashFlows,
            activeCycleMonth = data.activeProperty.cycleMonth,
            activeCycleCollectedRent = activeCycleCollectedForAggregator,
            period = selectedPeriod,
            activeCycleExpenses = activeCycleExpensesForAggregator
        )
        if (data.showAllCycles && selectedPeriod == FinancialOverviewPeriod.ALL_MONTHS) {
            raw.copy(
                totalIncome = data.totalCollected,
                totalExpenses = data.totalExpenses,
                netCashFlow = data.netBalance,
                marginPercent = data.netMarginPercent
            )
        } else {
            raw
        }
    }

    val trendPoints = remember(
        snapshot.points,
        data.allPropertyExpenses,
        data.allPropertyCashFlows,
        data.activeProperty.cycleMonth,
        activeCycleCollectedForAggregator,
        activeCycleExpensesForAggregator
    ) {
        if (snapshot.points.size >= 2) {
            snapshot.points
        } else {
            FinancialOverviewAggregator.buildSnapshot(
                allExpenses = data.allPropertyExpenses,
                allCashFlows = data.allPropertyCashFlows,
                activeCycleMonth = data.activeProperty.cycleMonth,
                activeCycleCollectedRent = activeCycleCollectedForAggregator,
                period = FinancialOverviewPeriod.THREE_MONTHS,
                activeCycleExpenses = activeCycleExpensesForAggregator
            ).points
        }
    }

    var focusedMonthLabel by remember(snapshot.points) {
        mutableStateOf(
            snapshot.points.lastOrNull { it.rentalIncome > 0L || it.propertyExpenses > 0L }?.monthLabel
                ?: snapshot.points.lastOrNull()?.monthLabel
        )
    }
    val focusedPoint = remember(snapshot.points, focusedMonthLabel) {
        snapshot.points.firstOrNull { it.monthLabel == focusedMonthLabel }
            ?: snapshot.points.lastOrNull()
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
                    .testTag("financial_overview_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header + Segmented Period Selector Capsule
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Financial Overview",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Apartment,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${data.activeProperty.name} • ${if (data.showAllCycles) "All Cycles" else data.activeProperty.cycleMonth}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(Modifier.width(8.dp))

                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shadowElevation = 2.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FinancialOverviewPeriod.entries.forEach { period ->
                                    val selected = period == selectedPeriod
                                    Surface(
                                        shape = CircleShape,
                                        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { selectedPeriod = period }
                                            .testTag("overview_period_${period.label}")
                                    ) {
                                        Text(
                                            text = period.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Aggregate Net Operating Cash Flow Emerald Hero Card
                item {
                    EmeraldHeroCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val heroScopeLabel = when (selectedPeriod) {
                                    FinancialOverviewPeriod.CURRENT_MONTH -> data.activeProperty.cycleMonth
                                    else -> selectedPeriod.label
                                }
                                Text(
                                    text = "Net Operating Income ($heroScopeLabel)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MintFixed.copy(alpha = 0.9f)
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = MintFixed
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                                            contentDescription = null,
                                            tint = OnMintFixed,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = if (snapshot.hasAnyActivity) "${snapshot.marginPercent}% Margin" else "No Data Yet",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = OnMintFixed
                                        )
                                    }
                                }
                            }

                            Text(
                                text = formatInr(snapshot.netCashFlow),
                                style = MaterialTheme.typography.displayLarge,
                                color = if (snapshot.netCashFlow < 0L) PeachTertiaryFixed else Color.White,
                                modifier = Modifier.testTag("overview_net_cash_flow")
                            )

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
                                                text = "Rent Collection",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MintFixed.copy(alpha = 0.9f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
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
                                            text = formatInr(snapshot.totalIncome),
                                            style = MaterialTheme.typography.titleLarge,
                                            color = Color.White,
                                            modifier = Modifier.testTag("overview_total_rent_collection")
                                        )
                                        if (selectedPeriod == FinancialOverviewPeriod.CURRENT_MONTH && !data.showAllCycles) {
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
                                                color = Color.White.copy(alpha = 0.78f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                FrostedHeroStatTile(modifier = Modifier.weight(1f)) {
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
                                            text = formatInr(snapshot.totalExpenses),
                                            style = MaterialTheme.typography.titleLarge,
                                            color = Color.White,
                                            modifier = Modifier.testTag("overview_total_expenses")
                                        )
                                        if (selectedPeriod == FinancialOverviewPeriod.CURRENT_MONTH && !data.showAllCycles) {
                                            Text(
                                                text = "${data.expenseCount} entries",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color.White.copy(alpha = 0.78f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Income vs Expenses Grouped Bar Chart (Vico)
                item {
                    ElevatedLedgerCard(
                        modifier = Modifier.testTag("income_expense_chart_card")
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
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(SoftMintBadge),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.BarChart,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = "Monthly Income vs Expenses",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                ChartLegendChip(
                                    color = MaterialTheme.colorScheme.primary,
                                    label = "Rental Income"
                                )
                                ChartLegendChip(
                                    color = MaterialTheme.colorScheme.error,
                                    label = "Property Expenses"
                                )
                            }

                            if (!snapshot.hasAnyActivity) {
                                EmptyChartNotice(
                                    onOpenRecordRent = onOpenRecordRent,
                                    onOpenAddExpense = onOpenAddExpense
                                )
                            } else {
                                IncomeVsExpensesVicoChart(
                                    points = snapshot.points,
                                    incomeColor = MaterialTheme.colorScheme.primary,
                                    expenseColor = MaterialTheme.colorScheme.error
                                )

                                // Month Focus Selector Pills
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    snapshot.points.forEach { pt ->
                                        val isFocused = pt.monthLabel == focusedPoint?.monthLabel
                                        Surface(
                                            shape = CircleShape,
                                            color = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                                            border = if (isFocused) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .clickable { focusedMonthLabel = pt.monthLabel }
                                        ) {
                                            Text(
                                                text = pt.shortLabel,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (isFocused) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }

                                focusedPoint?.let { pt ->
                                    AnimatedContent(targetState = pt, label = "focused_month_callout") { currentPt ->
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = MintFixed.copy(alpha = 0.45f),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column {
                                                    Text(
                                                        text = currentPt.monthLabel,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    Text(
                                                        text = "Net: ${formatInr(currentPt.netCashFlow, showPlus = true)}",
                                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                                        color = if (currentPt.netCashFlow >= 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                                    )
                                                }
                                                Column(horizontalAlignment = Alignment.End) {
                                                    Text(
                                                        text = "+${formatInr(currentPt.rentalIncome)} in",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                    Text(
                                                        text = "-${formatInr(currentPt.propertyExpenses)} out",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.error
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

                // Net Cash Flow Trend Line Chart (Vico)
                if (snapshot.hasAnyActivity) {
                    item {
                        ElevatedLedgerCard(
                            modifier = Modifier.testTag("net_cash_flow_trend_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(SoftSlateBadge),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ShowChart,
                                            contentDescription = null,
                                            tint = OnSoftSlateBadge,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = "Net Cash Flow Trend",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                NetCashFlowTrendVicoChart(
                                    points = trendPoints,
                                    lineColor = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                // Owner Records PDF Export Card
                item {
                    ElevatedLedgerCard(
                        accentColor = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("owner_pdf_export_card"),
                        onClick = { showPdfExportSheet = true }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(15.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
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
                                        .background(MaterialTheme.colorScheme.errorContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PictureAsPdf,
                                        contentDescription = "Owner financial PDF report",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Owner Records PDF",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${snapshot.points.size} ${if (snapshot.points.size == 1) "month" else "months"} • NOI, chart & unit standing",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onSaveOwnerPdf(selectedPeriod, snapshot) },
                                    shape = RoundedCornerShape(11.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("save_owner_pdf_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Save", style = MaterialTheme.typography.labelMedium)
                                }
                                Button(
                                    onClick = { showPdfExportSheet = true },
                                    shape = RoundedCornerShape(11.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.testTag("export_financial_pdf_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PictureAsPdf,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("PDF", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }

                // Property Expense Breakdown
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
                                Text(
                                    text = "Expense Breakdown (${selectedPeriod.label})",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "View Ledger",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(onClick = onNavigateToExpenses)
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                )
                            }

                            if (snapshot.totalExpenses == 0L) {
                                Text(
                                    text = "No property expenses logged in this timeframe yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            } else {
                                snapshot.categoryBreakdown.forEach { item ->
                                    CategorySpendProgressRow(item = item)
                                }
                            }
                        }
                    }
                }

                // Monthly Breakdown List
                item {
                    Text(
                        text = "Month-by-Month Summary",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                items(snapshot.points.reversed(), key = { it.monthLabel }) { point ->
                    ElevatedLedgerCard(
                        onClick = { onSelectCycleMonth(point.monthLabel) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (point.netCashFlow < 0L) MaterialTheme.colorScheme.error
                                            else MaterialTheme.colorScheme.primary
                                        )
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = point.monthLabel,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Income ${formatInr(point.rentalIncome)} • Spend ${formatInr(point.propertyExpenses)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = formatInr(point.netCashFlow, showPlus = point.netCashFlow > 0L),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (point.netCashFlow < 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = if (point.rentalIncome > 0L) "${point.expenseRatioPercent}% expense ratio" else "No rent inflow",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPdfExportSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showPdfExportSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.errorContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Export Owner Financial Report",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${data.activeProperty.name} • ${selectedPeriod.label} timeframe",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Included in Owner Records PDF:",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "• Net Operating Income: ${formatInr(snapshot.netCashFlow)} (${snapshot.marginPercent}% margin)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "• Income vs Expenses bar chart & ${snapshot.points.size}-month ledger table",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "• Category spend breakdown, ${data.flats.size} unit standing records & expense entries",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Button(
                    onClick = {
                        showPdfExportSheet = false
                        onSaveOwnerPdf(selectedPeriod, snapshot)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sheet_save_owner_pdf_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Save PDF to Device")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            showPdfExportSheet = false
                            onShareOwnerPdf(selectedPeriod, snapshot)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("sheet_share_owner_pdf_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share PDF")
                    }
                    OutlinedButton(
                        onClick = {
                            showPdfExportSheet = false
                            onPreviewOwnerPdf(selectedPeriod, snapshot)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("sheet_preview_owner_pdf_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open PDF")
                    }
                }
            }
        }
    }
}

@Composable
private fun IncomeVsExpensesVicoChart(
    points: List<MonthlyFinancialPoint>,
    incomeColor: Color,
    expenseColor: Color
) {
    val modelProducer = remember { CartesianChartModelProducer() }
    val labels = remember(points) { points.map { it.shortLabel } }

    LaunchedEffect(points) {
        modelProducer.runTransaction {
            columnSeries {
                series(points.map { it.rentalIncome.toDouble() })
                series(points.map { it.propertyExpenses.toDouble() })
            }
        }
    }

    val bottomFormatter = remember(labels) {
        CartesianValueFormatter { _, x, _ ->
            labels.getOrElse(x.toInt()) { "" }
        }
    }
    val startFormatter = remember {
        CartesianValueFormatter { _, y, _ ->
            FinancialOverviewAggregator.formatCompactInrAxis(y)
        }
    }

    CartesianChartHost(
        chart = rememberCartesianChart(
            rememberColumnCartesianLayer(
                columnProvider = ColumnCartesianLayer.ColumnProvider.series(
                    rememberLineComponent(
                        fill = fill(incomeColor),
                        thickness = 12.dp,
                        shape = CorneredShape.rounded(topLeftPercent = 30, topRightPercent = 30)
                    ),
                    rememberLineComponent(
                        fill = fill(expenseColor),
                        thickness = 12.dp,
                        shape = CorneredShape.rounded(topLeftPercent = 30, topRightPercent = 30)
                    )
                ),
                columnCollectionSpacing = 12.dp
            ),
            startAxis = VerticalAxis.rememberStart(
                valueFormatter = startFormatter
            ),
            bottomAxis = HorizontalAxis.rememberBottom(
                valueFormatter = bottomFormatter
            )
        ),
        modelProducer = modelProducer,
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .testTag("vico_income_expense_chart")
    )
}

@Composable
private fun NetCashFlowTrendVicoChart(
    points: List<MonthlyFinancialPoint>,
    lineColor: Color
) {
    val modelProducer = remember { CartesianChartModelProducer() }
    val labels = remember(points) { points.map { it.shortLabel } }

    LaunchedEffect(points) {
        modelProducer.runTransaction {
            lineSeries {
                series(points.map { it.netCashFlow.toDouble() })
            }
        }
    }

    val bottomFormatter = remember(labels) {
        CartesianValueFormatter { _, x, _ ->
            labels.getOrElse(x.toInt()) { "" }
        }
    }
    val startFormatter = remember {
        CartesianValueFormatter { _, y, _ ->
            FinancialOverviewAggregator.formatCompactInrAxis(y)
        }
    }

    CartesianChartHost(
        chart = rememberCartesianChart(
            rememberLineCartesianLayer(
                lineProvider = LineCartesianLayer.LineProvider.series(
                    LineCartesianLayer.rememberLine(
                        fill = LineCartesianLayer.LineFill.single(fill(lineColor)),
                        areaFill = LineCartesianLayer.AreaFill.single(
                            fill(lineColor.copy(alpha = 0.16f))
                        )
                    )
                )
            ),
            startAxis = VerticalAxis.rememberStart(
                valueFormatter = startFormatter
            ),
            bottomAxis = HorizontalAxis.rememberBottom(
                valueFormatter = bottomFormatter
            )
        ),
        modelProducer = modelProducer,
        modifier = Modifier
            .fillMaxWidth()
            .height(190.dp)
            .testTag("vico_net_trend_chart")
    )
}

@Composable
private fun ChartLegendChip(
    color: Color,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EmptyChartNotice(
    onOpenRecordRent: () -> Unit,
    onOpenAddExpense: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MintFixed),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.BarChart,
                    contentDescription = null,
                    tint = OnMintFixed,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = "No income or expenses recorded yet",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Record rent collections or log property expenses to visualize monthly cash-flow charts.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenAddExpense,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Log Expense", style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = onOpenRecordRent,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Record Rent", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun CategorySpendProgressRow(
    item: ExpenseCategoryBreakdown
) {
    val (icon, badgeBg, badgeFg, barBrush) = when (item.category) {
        ExpenseCategory.UTILITIES -> CategoryVisualStyle(
            icon = Icons.Rounded.Bolt,
            badgeBg = SoftSlateBadge,
            badgeFg = OnSoftSlateBadge,
            barBrush = Brush.horizontalGradient(
                listOf(MaterialTheme.colorScheme.primary, HeroGlowMint)
            )
        )
        ExpenseCategory.MAINTENANCE -> CategoryVisualStyle(
            icon = Icons.Rounded.HomeRepairService,
            badgeBg = PeachTertiaryFixed,
            badgeFg = OnPeachTertiaryFixed,
            barBrush = Brush.horizontalGradient(
                listOf(MaterialTheme.colorScheme.tertiaryContainer, OnPeachTertiaryFixed)
            )
        )
        ExpenseCategory.STAFF -> CategoryVisualStyle(
            icon = Icons.Rounded.Security,
            badgeBg = SoftMintBadge,
            badgeFg = OnMintFixed,
            barBrush = Brush.horizontalGradient(
                listOf(MaterialTheme.colorScheme.primaryContainer, HeroGlowMint)
            )
        )
        ExpenseCategory.MISCELLANEOUS -> CategoryVisualStyle(
            icon = Icons.Rounded.Category,
            badgeBg = SoftLavenderBadge,
            badgeFg = OnSoftLavenderBadge,
            barBrush = Brush.horizontalGradient(
                listOf(OnSoftLavenderBadge, MaterialTheme.colorScheme.secondary)
            )
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(badgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = badgeFg,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = item.category.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Surface(
                shape = CircleShape,
                color = badgeBg.copy(alpha = 0.65f)
            ) {
                Text(
                    text = "${formatInr(item.totalAmount)} • ${item.sharePercent}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = badgeFg,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
        }
        AnimatedGradientProgressBar(
            targetFraction = if (item.sharePercent > 0) (item.sharePercent / 100f).coerceIn(0.05f, 1f) else 0f,
            height = 7.dp,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            fillBrush = barBrush
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerLow)
    }
}

private data class CategoryVisualStyle(
    val icon: ImageVector,
    val badgeBg: Color,
    val badgeFg: Color,
    val barBrush: Brush
)
