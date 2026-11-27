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
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Elevator
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.HomeRepairService
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseEntry
import com.example.data.model.MaintenanceCategory
import com.example.data.model.MaintenanceRequest
import com.example.data.model.MaintenanceStatus
import com.example.ui.ExpenseFilterTab
import com.example.ui.ExpenseSortOrder
import com.example.ui.MaintenanceStatusFilter
import com.example.ui.RentLedgerDashboardData
import com.example.ui.RentLedgerViewModel
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.ElevatedLedgerCard
import com.example.ui.components.EmeraldHeroCard
import com.example.ui.components.FrostedHeroStatTile
import com.example.ui.components.formatInr
import com.example.ui.theme.AiAccentIndigo
import com.example.ui.theme.HeroGlassBorder
import com.example.ui.theme.HeroGlassFill
import com.example.ui.theme.MintFixed
import com.example.ui.theme.OnMintFixed
import com.example.ui.theme.OnPeachTertiaryFixed
import com.example.ui.theme.OnSoftLavenderBadge
import com.example.ui.theme.OnSoftSlateBadge
import com.example.ui.theme.PeachTertiaryFixed
import com.example.ui.theme.SoftLavenderBadge
import com.example.ui.theme.SoftMintBadge
import com.example.ui.theme.SoftSlateBadge
import com.example.util.PlatformActions

enum class ExpensesSubMode { EXPENSES, REPAIRS }

@Composable
fun ExpensesScreen(
    data: RentLedgerDashboardData,
    activeFilter: ExpenseFilterTab,
    sortOrder: ExpenseSortOrder,
    onFilterChange: (ExpenseFilterTab) -> Unit,
    onCycleSortOrder: () -> Unit,
    onChangeCycleMonth: (String) -> Unit,
    onOpenRecordExpense: (Boolean) -> Unit,
    onOpenEditExpense: (ExpenseEntry) -> Unit,
    onExportReport: (String) -> Unit,
    onAttachSlip: (ExpenseEntry) -> Unit,
    subMode: ExpensesSubMode = ExpensesSubMode.EXPENSES,
    onSubModeChange: (ExpensesSubMode) -> Unit = {},
    maintenanceStatusFilter: MaintenanceStatusFilter = MaintenanceStatusFilter.ACTIVE,
    maintenanceCategoryFilter: MaintenanceCategory? = null,
    onMaintenanceStatusFilterChange: (MaintenanceStatusFilter) -> Unit = {},
    onMaintenanceCategoryFilterChange: (MaintenanceCategory?) -> Unit = {},
    onOpenAddMaintenance: () -> Unit = {},
    onOpenEditMaintenance: (MaintenanceRequest) -> Unit = {},
    onStartMaintenance: (MaintenanceRequest) -> Unit = {},
    onOpenResolveMaintenance: (MaintenanceRequest) -> Unit = {},
    onReopenMaintenance: (MaintenanceRequest) -> Unit = {}
) {
    var showMonthMenu by remember { mutableStateOf(false) }
    val activeMonthLabel = if (data.showAllCycles) RentLedgerViewModel.ALL_CYCLES_LABEL else data.activeProperty.cycleMonth
    val activeRepairsCount = data.openMaintenanceCount + data.inProgressMaintenanceCount

    val utilCount = remember(data.expenses) {
        data.expenses.count { it.categoryEnum == ExpenseCategory.UTILITIES }
    }
    val maintCount = remember(data.expenses) {
        data.expenses.count { it.categoryEnum == ExpenseCategory.MAINTENANCE }
    }
    val staffCount = remember(data.expenses) {
        data.expenses.count { it.categoryEnum == ExpenseCategory.STAFF }
    }
    val miscCount = remember(data.expenses) {
        data.expenses.count { it.categoryEnum == ExpenseCategory.MISCELLANEOUS }
    }

    val filteredExpenses = remember(data.expenses, activeFilter, sortOrder) {
        val filtered = when (activeFilter) {
            ExpenseFilterTab.ALL -> data.expenses
            ExpenseFilterTab.UTILITIES -> data.expenses.filter { it.categoryEnum == ExpenseCategory.UTILITIES }
            ExpenseFilterTab.MAINTENANCE -> data.expenses.filter { it.categoryEnum == ExpenseCategory.MAINTENANCE }
            ExpenseFilterTab.STAFF -> data.expenses.filter { it.categoryEnum == ExpenseCategory.STAFF }
            ExpenseFilterTab.MISCELLANEOUS -> data.expenses.filter { it.categoryEnum == ExpenseCategory.MISCELLANEOUS }
        }
        when (sortOrder) {
            ExpenseSortOrder.DATE_NEWEST -> filtered.sortedByDescending { it.sortOrderMillis }
            ExpenseSortOrder.AMOUNT_HIGH -> filtered.sortedByDescending { it.amount }
            ExpenseSortOrder.AMOUNT_LOW -> filtered.sortedBy { it.amount }
        }
    }

    val filteredMaintenance = remember(
        data.maintenanceRequests,
        maintenanceStatusFilter,
        maintenanceCategoryFilter
    ) {
        data.maintenanceRequests.filter { req ->
            val statusOk = when (maintenanceStatusFilter) {
                MaintenanceStatusFilter.ACTIVE -> !req.isResolved
                MaintenanceStatusFilter.OPEN -> req.statusEnum == MaintenanceStatus.OPEN
                MaintenanceStatusFilter.IN_PROGRESS -> req.statusEnum == MaintenanceStatus.IN_PROGRESS
                MaintenanceStatusFilter.RESOLVED -> req.statusEnum == MaintenanceStatus.RESOLVED
                MaintenanceStatusFilter.ALL -> true
            }
            val categoryOk = maintenanceCategoryFilter == null || req.categoryEnum == maintenanceCategoryFilter
            statusOk && categoryOk
        }
    }

    val budget = data.activeProperty.monthlyBudget.coerceAtLeast(1L)
    val utilizedPct = ((data.totalExpenses * 100L) / budget).toInt().coerceIn(0, 100)

    AtmosphericBackdrop(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .testTag("expenses_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Top Mode Switcher: Expense Ledger vs Maintenance Repairs
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(5.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val isLedger = subMode == ExpensesSubMode.EXPENSES
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isLedger) MaterialTheme.colorScheme.primary else Color.Transparent,
                                shadowElevation = if (isLedger) 2.dp else 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSubModeChange(ExpensesSubMode.EXPENSES) }
                                    .testTag("expenses_mode_ledger")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 11.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Expense Ledger",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isLedger) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (!isLedger) MaterialTheme.colorScheme.primary else Color.Transparent,
                                shadowElevation = if (!isLedger) 2.dp else 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSubModeChange(ExpensesSubMode.REPAIRS) }
                                    .testTag("expenses_mode_repairs")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 11.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (activeRepairsCount > 0) "Repairs ($activeRepairsCount)" else "Repairs",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (!isLedger) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                if (subMode == ExpensesSubMode.REPAIRS) {
                    maintenanceSectionItems(
                        data = data,
                        filteredRequests = filteredMaintenance,
                        statusFilter = maintenanceStatusFilter,
                        categoryFilter = maintenanceCategoryFilter,
                        onStatusFilterChange = onMaintenanceStatusFilterChange,
                        onCategoryFilterChange = onMaintenanceCategoryFilterChange,
                        onOpenAddRequest = onOpenAddMaintenance,
                        onOpenEditRequest = onOpenEditMaintenance,
                        onStartRequest = onStartMaintenance,
                        onOpenResolveRequest = onOpenResolveMaintenance,
                        onReopenRequest = onReopenMaintenance
                    )
                } else {
                // Total Disbursed Hero Card
                item {
                    ElevatedLedgerCard(accentColor = MaterialTheme.colorScheme.primary) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { showMonthMenu = true }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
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
                                                contentDescription = null,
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
                                    }
                                }

                                Surface(
                                    shape = CircleShape,
                                    color = MintFixed
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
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
                                            text = "${data.expenses.size} Entries Logged",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = OnMintFixed
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "TOTAL DISBURSED THIS MONTH",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = formatInr(data.totalExpenses),
                                        style = MaterialTheme.typography.displayLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    val overBudget = data.activeProperty.monthlyBudget > 0L &&
                                        data.totalExpenses > data.activeProperty.monthlyBudget
                                    Surface(
                                        shape = CircleShape,
                                        color = if (overBudget) MaterialTheme.colorScheme.errorContainer else MintFixed
                                    ) {
                                        Text(
                                            text = data.budgetStatusLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (overBudget) MaterialTheme.colorScheme.onErrorContainer else OnMintFixed,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            // Multi-segment Budget Progress Bar
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                val totalDenom = budget.toFloat().coerceAtLeast(data.totalExpenses.toFloat()).coerceAtLeast(1f)
                                val utilW = (data.utilitiesTotal / totalDenom).coerceIn(0f, 1f)
                                val maintW = (data.maintenanceTotal / totalDenom).coerceIn(0f, 1f)
                                val staffW = (data.staffTotal / totalDenom).coerceIn(0f, 1f)
                                val miscW = (data.miscTotal / totalDenom).coerceIn(0f, 1f)

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(9.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceContainer),
                                    horizontalArrangement = Arrangement.Start
                                ) {
                                    if (utilW > 0f) {
                                        Box(
                                            modifier = Modifier
                                                .weight(utilW)
                                                .height(9.dp)
                                                .background(MaterialTheme.colorScheme.primary)
                                        )
                                    }
                                    if (staffW > 0f) {
                                        Box(
                                            modifier = Modifier
                                                .weight(staffW)
                                                .height(9.dp)
                                                .background(MaterialTheme.colorScheme.primaryContainer)
                                        )
                                    }
                                    if (maintW > 0f) {
                                        Box(
                                            modifier = Modifier
                                                .weight(maintW)
                                                .height(9.dp)
                                                .background(MaterialTheme.colorScheme.tertiaryContainer)
                                        )
                                    }
                                    if (miscW > 0f) {
                                        Box(
                                            modifier = Modifier
                                                .weight(miscW)
                                                .height(9.dp)
                                                .background(AiAccentIndigo)
                                        )
                                    }
                                    val rem = (1f - (utilW + staffW + maintW + miscW)).coerceAtLeast(0f)
                                    if (rem > 0f) {
                                        Spacer(modifier = Modifier.weight(rem))
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "₹0",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = if (data.activeProperty.monthlyBudget > 0L) {
                                            "Monthly Budget: ${formatInr(data.activeProperty.monthlyBudget)} ($utilizedPct% utilized)"
                                        } else {
                                            "Monthly Budget: Not configured"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            // 2x2 Bento Category Cards
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    ExpenseBentoTile(
                                        modifier = Modifier.weight(1f),
                                        icon = Icons.Rounded.Bolt,
                                        iconBg = SoftSlateBadge,
                                        iconTint = OnSoftSlateBadge,
                                        tileBg = SoftSlateBadge.copy(alpha = 0.36f),
                                        borderColor = SoftSlateBadge,
                                        label = "Utilities",
                                        amount = formatInr(data.utilitiesTotal),
                                        onClick = { onFilterChange(ExpenseFilterTab.UTILITIES) }
                                    )
                                    ExpenseBentoTile(
                                        modifier = Modifier.weight(1f),
                                        icon = Icons.Rounded.Work,
                                        iconBg = PeachTertiaryFixed,
                                        iconTint = OnPeachTertiaryFixed,
                                        tileBg = PeachTertiaryFixed.copy(alpha = 0.42f),
                                        borderColor = PeachTertiaryFixed,
                                        label = "Maintenance",
                                        amount = formatInr(data.maintenanceTotal),
                                        onClick = { onFilterChange(ExpenseFilterTab.MAINTENANCE) }
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    ExpenseBentoTile(
                                        modifier = Modifier.weight(1f),
                                        icon = Icons.Rounded.Security,
                                        iconBg = SoftMintBadge,
                                        iconTint = MaterialTheme.colorScheme.primary,
                                        tileBg = SoftMintBadge.copy(alpha = 0.34f),
                                        borderColor = SoftMintBadge,
                                        label = "Staff Salaries",
                                        amount = formatInr(data.staffTotal),
                                        onClick = { onFilterChange(ExpenseFilterTab.STAFF) }
                                    )
                                    ExpenseBentoTile(
                                        modifier = Modifier.weight(1f),
                                        icon = Icons.Rounded.Category,
                                        iconBg = SoftLavenderBadge,
                                        iconTint = OnSoftLavenderBadge,
                                        tileBg = SoftLavenderBadge.copy(alpha = 0.42f),
                                        borderColor = SoftLavenderBadge,
                                        label = "Miscellaneous",
                                        amount = formatInr(data.miscTotal),
                                        onClick = { onFilterChange(ExpenseFilterTab.MISCELLANEOUS) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Emerald Gradient "Record New Expense" Hero CTA Card with Auto-Scan
                item {
                    EmeraldHeroCard(
                        cornerRadius = 20.dp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { onOpenRecordExpense(false) }
                            .testTag("record_new_expense_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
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
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = "Record New Expense",
                                            tint = Color.White
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Record New Expense",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Log payment & auto-tag tax head",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.80f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            FrostedHeroStatTile(
                                onClick = { onOpenRecordExpense(true) },
                                modifier = Modifier.testTag("auto_scan_receipt_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DocumentScanner,
                                        contentDescription = "Auto-Scan Receipt",
                                        tint = MintFixed,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Auto-Scan",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                // Monthly CA Report Card
                item {
                    ElevatedLedgerCard(accentColor = OnSoftSlateBadge) {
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
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(SoftSlateBadge),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AccountBalance,
                                        contentDescription = null,
                                        tint = OnSoftSlateBadge,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Monthly CA Report",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${data.verifiedExpenseCount}/${data.expenseCount} slips • $activeMonthLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onExportReport("PDF") },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PictureAsPdf,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("PDF", style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(
                                    onClick = { onExportReport("Excel") },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.TableChart,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Excel", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }

                // Expense Ledger Header + Sort Toggle
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Expense Ledger",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = CircleShape,
                            color = SoftMintBadge.copy(alpha = 0.55f),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onCycleSortOrder)
                        ) {
                            Text(
                                text = "Sort by: ${sortOrder.label}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                // Category Filter Chips
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExpenseFilterChip("All (${data.expenses.size})", activeFilter == ExpenseFilterTab.ALL) {
                            onFilterChange(ExpenseFilterTab.ALL)
                        }
                        ExpenseFilterChip("Utilities ($utilCount)", activeFilter == ExpenseFilterTab.UTILITIES) {
                            onFilterChange(ExpenseFilterTab.UTILITIES)
                        }
                        ExpenseFilterChip("Maintenance ($maintCount)", activeFilter == ExpenseFilterTab.MAINTENANCE) {
                            onFilterChange(ExpenseFilterTab.MAINTENANCE)
                        }
                        ExpenseFilterChip("Staff ($staffCount)", activeFilter == ExpenseFilterTab.STAFF) {
                            onFilterChange(ExpenseFilterTab.STAFF)
                        }
                        ExpenseFilterChip("Misc ($miscCount)", activeFilter == ExpenseFilterTab.MISCELLANEOUS) {
                            onFilterChange(ExpenseFilterTab.MISCELLANEOUS)
                        }
                    }
                }

                // Expense Entries
                if (filteredExpenses.isEmpty()) {
                    item {
                        ElevatedLedgerCard(accentColor = MaterialTheme.colorScheme.primary) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .background(MintFixed),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                                        contentDescription = null,
                                        tint = OnMintFixed,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Text(
                                    text = if (data.expenses.isEmpty()) {
                                        "No expenses logged yet"
                                    } else {
                                        "No ${activeFilter.label.lowercase()} expenses found"
                                    },
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (data.expenses.isEmpty()) {
                                        "Tap Record New Expense above or Auto-Scan a receipt to track utility bills, repairs, and staff salaries."
                                    } else {
                                        "Switch category filters above or log a new entry for $activeMonthLabel."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(filteredExpenses, key = { it.id }) { expense ->
                        ExpenseLedgerCard(
                            expense = expense,
                            onClick = { onOpenEditExpense(expense) },
                            onAttachSlip = { onAttachSlip(expense) }
                        )
                    }
                }
                }
            }
        }
    }
}

@Composable
private fun ExpenseBentoTile(
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconBg: Color,
    iconTint: Color,
    tileBg: Color,
    borderColor: Color,
    label: String,
    amount: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = tileBg,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = amount,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun ExpenseFilterChip(
    text: String,
    selected: Boolean,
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
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun ExpenseLedgerCard(
    expense: ExpenseEntry,
    onClick: () -> Unit,
    onAttachSlip: () -> Unit
) {
    val context = LocalContext.current
    val localBitmap = remember(expense.attachmentName) {
        PlatformActions.loadLocalReceiptBitmap(context, expense.attachmentName)
    }
    val (icon, iconBg, iconTint) = when {
        expense.title.contains("Electricity", ignoreCase = true) ->
            Triple(Icons.Rounded.Bolt, SoftSlateBadge, OnSoftSlateBadge)
        expense.title.contains("Motor", ignoreCase = true) || expense.title.contains("Tank", ignoreCase = true) ->
            Triple(Icons.Rounded.HomeRepairService, PeachTertiaryFixed, OnPeachTertiaryFixed)
        expense.title.contains("Guard", ignoreCase = true) ->
            Triple(Icons.Rounded.Security, SoftMintBadge, MaterialTheme.colorScheme.primary)
        expense.title.contains("Cleaning", ignoreCase = true) || expense.title.contains("Sweeper", ignoreCase = true) ->
            Triple(Icons.Rounded.CleaningServices, SoftLavenderBadge, OnSoftLavenderBadge)
        expense.title.contains("Lift", ignoreCase = true) ->
            Triple(Icons.Rounded.Elevator, PeachTertiaryFixed, OnPeachTertiaryFixed)
        expense.title.contains("CCTV", ignoreCase = true) ->
            Triple(Icons.Rounded.Videocam, PeachTertiaryFixed, OnPeachTertiaryFixed)
        else ->
            Triple(Icons.AutoMirrored.Rounded.ReceiptLong, SoftSlateBadge, OnSoftSlateBadge)
    }

    val categoryAccent = when (expense.categoryEnum) {
        ExpenseCategory.UTILITIES -> OnSoftSlateBadge
        ExpenseCategory.MAINTENANCE -> OnPeachTertiaryFixed
        ExpenseCategory.STAFF -> MaterialTheme.colorScheme.primary
        ExpenseCategory.MISCELLANEOUS -> AiAccentIndigo
    }

    ElevatedLedgerCard(
        accentColor = categoryAccent,
        onClick = onClick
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
                    verticalAlignment = Alignment.Top,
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
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = expense.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = expense.vendorName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (expense.categoryEnum == ExpenseCategory.MAINTENANCE) {
                                PeachTertiaryFixed
                            } else {
                                SoftSlateBadge
                            }
                        ) {
                            Text(
                                text = expense.tagLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (expense.categoryEnum == ExpenseCategory.MAINTENANCE) {
                                    OnPeachTertiaryFixed
                                } else {
                                    OnSoftSlateBadge
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatInr(expense.amount),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = expense.dateLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Bottom payment & attachment strip
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (expense.attachmentName.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (localBitmap != null) {
                                Image(
                                    bitmap = localBitmap.asImageBitmap(),
                                    contentDescription = "Receipt thumbnail",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            } else {
                                Image(
                                    painter = painterResource(id = R.drawable.img_receipt_voucher_1794930816631),
                                    contentDescription = "Receipt thumbnail",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = expense.attachmentName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Paid via ${expense.paymentMode}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MintFixed
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Link,
                                    contentDescription = null,
                                    tint = OnMintFixed,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = expense.statusBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OnMintFixed
                                )
                            }
                        }
                    }
                } else {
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
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Payments,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Paid via ${expense.paymentMode}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (!expense.receiptVerified && expense.statusBadge.contains("Add Slip", ignoreCase = true)) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onAttachSlip)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AddAPhoto,
                                    contentDescription = "Add receipt slip",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Add Slip",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        } else {
                            Surface(
                                shape = CircleShape,
                                color = if (expense.receiptVerified) MintFixed else MaterialTheme.colorScheme.surfaceContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (expense.receiptVerified) Icons.Rounded.Verified else Icons.Rounded.Description,
                                        contentDescription = null,
                                        tint = if (expense.receiptVerified) OnMintFixed else MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = expense.statusBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (expense.receiptVerified) OnMintFixed else MaterialTheme.colorScheme.onSurface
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
