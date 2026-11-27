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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.HomeRepairService
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.MaintenanceCategory
import com.example.data.model.MaintenancePriority
import com.example.data.model.MaintenanceRequest
import com.example.data.model.MaintenanceStatus
import com.example.ui.MaintenanceStatusFilter
import com.example.ui.RentLedgerDashboardData
import com.example.ui.components.ElevatedLedgerCard
import com.example.ui.components.EmeraldHeroCard
import com.example.ui.components.FrostedHeroStatTile
import com.example.ui.components.formatInr
import com.example.ui.components.maintenanceCategoryIcon
import com.example.ui.theme.HeroGlassBorder
import com.example.ui.theme.HeroGlassFill
import com.example.ui.theme.MintFixed
import com.example.ui.theme.OnMintFixed
import com.example.ui.theme.OnPeachTertiaryFixed
import com.example.ui.theme.OnSoftLavenderBadge
import com.example.ui.theme.PeachTertiaryFixed
import com.example.ui.theme.SoftLavenderBadge
import com.example.ui.theme.SoftMintBadge

fun LazyListScope.maintenanceSectionItems(
    data: RentLedgerDashboardData,
    filteredRequests: List<MaintenanceRequest>,
    statusFilter: MaintenanceStatusFilter,
    categoryFilter: MaintenanceCategory?,
    onStatusFilterChange: (MaintenanceStatusFilter) -> Unit,
    onCategoryFilterChange: (MaintenanceCategory?) -> Unit,
    onOpenAddRequest: () -> Unit,
    onOpenEditRequest: (MaintenanceRequest) -> Unit,
    onStartRequest: (MaintenanceRequest) -> Unit,
    onOpenResolveRequest: (MaintenanceRequest) -> Unit,
    onReopenRequest: (MaintenanceRequest) -> Unit
) {
    // Summary Hero Card
    item {
        val activeEstimateTotal = data.maintenanceRequests
            .filter { !it.isResolved }
            .sumOf { it.estimatedCost }

        ElevatedLedgerCard(accentColor = MaterialTheme.colorScheme.tertiaryContainer) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "MAINTENANCE & REPAIRS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "${data.openMaintenanceCount + data.inProgressMaintenanceCount} Active Repairs",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (data.openMaintenanceCount + data.inProgressMaintenanceCount > 0) {
                            PeachTertiaryFixed
                        } else {
                            MintFixed
                        }
                    ) {
                        Text(
                            text = if (activeEstimateTotal > 0L) {
                                "Est. ${formatInr(activeEstimateTotal)}"
                            } else {
                                "Property Tracker"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (data.openMaintenanceCount + data.inProgressMaintenanceCount > 0) {
                                OnPeachTertiaryFixed
                            } else {
                                OnMintFixed
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MaintenanceStatPill(
                        modifier = Modifier.weight(1f),
                        label = "Open",
                        count = data.openMaintenanceCount,
                        bgColor = PeachTertiaryFixed.copy(alpha = 0.45f),
                        borderColor = PeachTertiaryFixed,
                        textColor = OnPeachTertiaryFixed
                    )
                    MaintenanceStatPill(
                        modifier = Modifier.weight(1f),
                        label = "In Progress",
                        count = data.inProgressMaintenanceCount,
                        bgColor = SoftLavenderBadge.copy(alpha = 0.50f),
                        borderColor = SoftLavenderBadge,
                        textColor = OnSoftLavenderBadge
                    )
                    MaintenanceStatPill(
                        modifier = Modifier.weight(1f),
                        label = "Resolved",
                        count = data.resolvedMaintenanceCount,
                        bgColor = SoftMintBadge.copy(alpha = 0.42f),
                        borderColor = SoftMintBadge,
                        textColor = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }

    // Primary CTA Card: Log Maintenance Request
    item {
        EmeraldHeroCard(
            cornerRadius = 20.dp,
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onOpenAddRequest)
                .testTag("log_maintenance_button")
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
                                contentDescription = "Log Maintenance Request",
                                tint = Color.White
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Log Maintenance Request",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Text(
                            text = "Assign Plumbing, Electrical or unit repairs",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.80f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                FrostedHeroStatTile {
                    Text(
                        text = "+ New",
                        style = MaterialTheme.typography.labelMedium,
                        color = MintFixed,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }

    // Status Filter Row
    item {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MaintenanceStatusFilter.entries.forEach { filter ->
                val count = when (filter) {
                    MaintenanceStatusFilter.ACTIVE -> data.openMaintenanceCount + data.inProgressMaintenanceCount
                    MaintenanceStatusFilter.OPEN -> data.openMaintenanceCount
                    MaintenanceStatusFilter.IN_PROGRESS -> data.inProgressMaintenanceCount
                    MaintenanceStatusFilter.RESOLVED -> data.resolvedMaintenanceCount
                    MaintenanceStatusFilter.ALL -> data.maintenanceRequests.size
                }
                MaintenanceFilterChip(
                    text = "${filter.label} ($count)",
                    selected = statusFilter == filter,
                    testTag = "maintenance_status_filter_${filter.name.lowercase()}",
                    onClick = { onStatusFilterChange(filter) }
                )
            }
        }
    }

    // Category Filter Row
    item {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MaintenanceFilterChip(
                text = "All Trades",
                selected = categoryFilter == null,
                testTag = "maintenance_category_filter_all",
                onClick = { onCategoryFilterChange(null) }
            )
            MaintenanceCategory.entries.forEach { cat ->
                MaintenanceFilterChip(
                    text = cat.label,
                    icon = maintenanceCategoryIcon(cat),
                    selected = categoryFilter == cat,
                    testTag = "maintenance_category_filter_${cat.name.lowercase()}",
                    onClick = { onCategoryFilterChange(cat) }
                )
            }
        }
    }

    // Request List or Empty State
    if (filteredRequests.isEmpty()) {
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
                            imageVector = Icons.Rounded.HomeRepairService,
                            contentDescription = null,
                            tint = OnMintFixed,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Text(
                        text = if (data.maintenanceRequests.isEmpty()) {
                            "No maintenance requests logged yet"
                        } else {
                            "No matching repairs found"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (data.maintenanceRequests.isEmpty()) {
                            "Tap Log Maintenance Request above to track Plumbing, Electrical, or unit repairs through resolution."
                        } else {
                            "Try switching the status or category filter above to view other tickets."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    } else {
        items(filteredRequests, key = { it.id.ifBlank { "${it.title}_${it.sortOrderMillis}" } }) { req ->
            MaintenanceRequestCard(
                request = req,
                onClick = { onOpenEditRequest(req) },
                onStartWork = { onStartRequest(req) },
                onMarkResolved = { onOpenResolveRequest(req) },
                onReopen = { onReopenRequest(req) }
            )
        }
    }
}

@Composable
private fun MaintenanceStatPill(
    modifier: Modifier = Modifier,
    label: String,
    count: Int,
    bgColor: Color,
    borderColor: Color,
    textColor: Color
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = textColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MaintenanceFilterChip(
    text: String,
    selected: Boolean,
    icon: ImageVector? = null,
    testTag: String? = null,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLowest,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 0.dp,
        modifier = Modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MaintenanceRequestCard(
    request: MaintenanceRequest,
    onClick: () -> Unit,
    onStartWork: () -> Unit,
    onMarkResolved: () -> Unit,
    onReopen: () -> Unit
) {
    val categoryIcon = maintenanceCategoryIcon(request.categoryEnum)
    val (statusBg, statusFg) = when (request.statusEnum) {
        MaintenanceStatus.OPEN -> PeachTertiaryFixed to OnPeachTertiaryFixed
        MaintenanceStatus.IN_PROGRESS -> SoftLavenderBadge to OnSoftLavenderBadge
        MaintenanceStatus.RESOLVED -> SoftMintBadge to MaterialTheme.colorScheme.primary
    }
    val priorityColor = when (request.priorityEnum) {
        MaintenancePriority.URGENT -> MaterialTheme.colorScheme.error
        MaintenancePriority.HIGH -> MaterialTheme.colorScheme.tertiaryContainer
        MaintenancePriority.MEDIUM -> MaterialTheme.colorScheme.secondary
        MaintenancePriority.LOW -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    ElevatedLedgerCard(
        accentColor = statusFg,
        onClick = onClick,
        modifier = Modifier.testTag("maintenance_card_${request.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(statusBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = categoryIcon,
                            contentDescription = request.categoryEnum.label,
                            tint = statusFg,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = request.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer
                            ) {
                                Text(
                                    text = request.categoryEnum.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = "${request.unitLabel} • ${request.priorityEnum.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = priorityColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(shape = CircleShape, color = statusBg) {
                        Text(
                            text = request.statusEnum.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusFg,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    if (request.estimatedCost > 0L) {
                        Text(
                            text = formatInr(request.estimatedCost),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (request.description.isNotBlank()) {
                Text(
                    text = request.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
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
                                imageVector = Icons.Rounded.Engineering,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = request.assignedVendor.ifBlank { "Unassigned vendor" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = if (request.isResolved && request.resolvedDateLabel.isNotBlank()) {
                                "Resolved ${request.resolvedDateLabel}"
                            } else {
                                "Logged ${request.reportedDateLabel}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (request.isResolved && request.resolutionNotes.isNotBlank()) {
                        Text(
                            text = "Resolution: ${request.resolutionNotes}",
                            style = MaterialTheme.typography.bodySmall,
                            color = OnMintFixed,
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
                when (request.statusEnum) {
                    MaintenanceStatus.OPEN -> {
                        OutlinedButton(
                            onClick = onStartWork,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("start_repair_${request.id}"),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Start Work", style = MaterialTheme.typography.labelMedium)
                        }
                        Button(
                            onClick = onMarkResolved,
                            modifier = Modifier
                                .weight(1.2f)
                                .height(48.dp)
                                .testTag("resolve_repair_${request.id}"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Mark Resolved", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    MaintenanceStatus.IN_PROGRESS -> {
                        Button(
                            onClick = onMarkResolved,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("resolve_repair_${request.id}"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Mark Resolved", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    MaintenanceStatus.RESOLVED -> {
                        OutlinedButton(
                            onClick = onReopen,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("reopen_repair_${request.id}"),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Reopen Request", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}
