package com.example.ui.components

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyUnitType
import com.example.data.model.UnitCategory
import com.example.ui.theme.AiAccentIndigo
import com.example.ui.theme.HeroEmeraldEnd
import com.example.ui.theme.HeroEmeraldMid
import com.example.ui.theme.HeroEmeraldStart
import com.example.ui.theme.HeroGlassBorder
import com.example.ui.theme.HeroGlassFill
import com.example.ui.theme.MintFixed
import com.example.ui.theme.OnMintFixed
import com.example.ui.theme.OnSoftLavenderBadge
import com.example.ui.theme.SoftLavenderBadge
import com.example.ui.theme.SoftMintBadge

/**
 * Two-tab Residential & Commercial selector styled with a lush green gradient palette.
 * Tapping either tab smoothly displays that category's tenant list below.
 */
@Composable
fun TenantCategoryGradientTabs(
    selectedCategory: UnitCategory,
    residentialCount: Int,
    commercialCount: Int,
    onSelectCategory: (UnitCategory) -> Unit,
    modifier: Modifier = Modifier,
    propertyUnitType: PropertyUnitType = PropertyUnitType.BOTH
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (propertyUnitType.includesResidential) {
            GreenGradientCategoryTab(
                title = "Residential",
                countLabel = "$residentialCount ${if (residentialCount == 1) "Flat" else "Flats"}",
                icon = Icons.Rounded.Apartment,
                selected = selectedCategory == UnitCategory.RESIDENTIAL,
                onClick = { onSelectCategory(UnitCategory.RESIDENTIAL) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("tenant_category_tab_residential")
            )
        }
        if (propertyUnitType.includesCommercial) {
            GreenGradientCategoryTab(
                title = "Commercial",
                countLabel = "$commercialCount ${if (commercialCount == 1) "Shop" else "Shops"}",
                icon = Icons.Rounded.Storefront,
                selected = selectedCategory == UnitCategory.COMMERCIAL,
                onClick = { onSelectCategory(UnitCategory.COMMERCIAL) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("tenant_category_tab_commercial")
            )
        }
    }
}

@Composable
private fun GreenGradientCategoryTab(
    title: String,
    countLabel: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeGradient = Brush.linearGradient(
        colors = listOf(HeroEmeraldStart, HeroEmeraldMid, HeroEmeraldEnd)
    )
    val inactiveGradient = Brush.linearGradient(
        colors = listOf(
            SoftMintBadge.copy(alpha = 0.85f),
            MintFixed.copy(alpha = 0.55f)
        )
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        shadowElevation = if (selected) 5.dp else 1.dp,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) HeroGlassBorder else MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
        ),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (selected) activeGradient else inactiveGradient)
                .padding(horizontal = 12.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (selected) HeroGlassFill else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (selected) MintFixed else OnMintFixed,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = if (selected) Color.White else OnMintFixed,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = countLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (selected) MintFixed else MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Compact financial summary & quick-add bar for the currently selected tenant category tab.
 */
@Composable
fun TenantCategorySummaryBar(
    category: UnitCategory,
    expectedAmount: Long,
    collectedAmount: Long,
    pendingAmount: Long,
    onQuickAddUnit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isCommercial = category == UnitCategory.COMMERCIAL
    val addTag = if (isCommercial) "accordion_add_commercial_button" else "accordion_add_residential_button"

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
        shadowElevation = 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AccordionStatCell(
                label = "Total",
                value = formatInr(expectedAmount),
                valueColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(22.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            )
            AccordionStatCell(
                label = "Collected",
                value = formatInr(collectedAmount),
                valueColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(22.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            )
            AccordionStatCell(
                label = "Due",
                value = formatInr(pendingAmount),
                valueColor = if (pendingAmount > 0L) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.secondary
                },
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = CircleShape,
                color = HeroEmeraldStart,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onQuickAddUnit)
                    .testTag(addTag)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = if (isCommercial) "Add shop" else "Add flat",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (isCommercial) "Shop" else "Flat",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White
                    )
                }
            }
        }
    }
}

/**
 * Attractive accordion container for Residential Flats or Commercial Shops.
 * Clicking the header smoothly expands/collapses its tenant list with spring motion.
 */
@Composable
fun TenantCategoryAccordionSection(
    category: UnitCategory,
    totalCount: Int,
    matchingCount: Int,
    isFiltered: Boolean,
    expectedAmount: Long,
    collectedAmount: Long,
    pendingAmount: Long,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onQuickAddUnit: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val isCommercial = category == UnitCategory.COMMERCIAL
    val accentColor = if (isCommercial) AiAccentIndigo else MaterialTheme.colorScheme.primary
    val badgeBg = if (isCommercial) SoftLavenderBadge else SoftMintBadge
    val badgeTint = if (isCommercial) OnSoftLavenderBadge else MaterialTheme.colorScheme.primary
    val headerTag = if (isCommercial) "tenant_category_tab_commercial" else "tenant_category_tab_residential"
    val addTag = if (isCommercial) "accordion_add_commercial_button" else "accordion_add_residential_button"

    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "accordion_chevron_${category.name}"
    )

    val unitWord = if (isCommercial) {
        if (totalCount == 1) "Shop" else "Shops"
    } else {
        if (totalCount == 1) "Flat" else "Flats"
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            tonalElevation = if (expanded) 3.dp else 1.dp,
            shadowElevation = if (expanded) 4.dp else 1.dp,
            border = BorderStroke(
                width = if (expanded) 1.5.dp else 1.dp,
                color = if (expanded) accentColor.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .clickable(onClick = onToggleExpand)
                .testTag(headerTag)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = if (expanded) {
                                listOf(
                                    accentColor.copy(alpha = 0.08f),
                                    MaterialTheme.colorScheme.surfaceContainerLowest
                                )
                            } else {
                                listOf(
                                    MaterialTheme.colorScheme.surfaceContainerLowest,
                                    MaterialTheme.colorScheme.surfaceContainerLowest
                                )
                            }
                        )
                    )
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (expanded) accentColor else badgeBg
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isCommercial) Icons.Rounded.Storefront else Icons.Rounded.Apartment,
                                contentDescription = null,
                                tint = if (expanded) Color.White else badgeTint,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (isCommercial) "Commercial" else "Residential",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = if (expanded) accentColor.copy(alpha = 0.14f) else badgeBg
                                ) {
                                    Text(
                                        text = if (isFiltered) {
                                            "$matchingCount/$totalCount $unitWord"
                                        } else {
                                            "$totalCount $unitWord"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (expanded) accentColor else badgeTint,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (expanded) {
                                    "Tap to collapse ${if (isCommercial) "commercial shops" else "residential flats"}"
                                } else {
                                    "Tap to view ${if (isCommercial) "shop tenants & bills" else "flat tenants & bills"}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = HeroEmeraldStart,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onQuickAddUnit)
                                .testTag(addTag)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = if (isCommercial) "Add shop" else "Add flat",
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (isCommercial) "Shop" else "Flat",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    if (expanded) accentColor.copy(alpha = 0.14f)
                                    else MaterialTheme.colorScheme.surfaceContainerLow
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = if (expanded) "Collapse section" else "Expand section",
                                tint = if (expanded) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(22.dp)
                                    .rotate(chevronRotation)
                            )
                        }
                    }
                }

                // Compact financial summary strip inside the accordion header
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AccordionStatCell(
                            label = "Total",
                            value = formatInr(expectedAmount),
                            valueColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(22.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        )
                        AccordionStatCell(
                            label = "Collected",
                            value = formatInr(collectedAmount),
                            valueColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(22.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        )
                        AccordionStatCell(
                            label = "Due",
                            value = formatInr(pendingAmount),
                            valueColor = if (pendingAmount > 0L) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.secondary
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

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
                    .padding(top = 2.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                content()
            }
        }
    }
}

@Composable
private fun AccordionStatCell(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Clean, attractive Current (Electricity) Bill summary card displayed inside a tenant card.
 * Keeps details focused strictly on Amount, USC Number, and Due Date.
 */
@Composable
fun TenantCurrentBillBox(
    flat: FlatUnit,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isPaid = flat.electricityBillPaid
    val hasAmount = flat.electricityBillAmount > 0L
    val accentColor = when {
        isPaid -> MaterialTheme.colorScheme.primary
        hasAmount -> AiAccentIndigo
        else -> MaterialTheme.colorScheme.primary
    }
    val resolvedDueDate = resolveCurrentBillDueDate(flat)
    val displayUsc = flat.uscNumber.trim().ifBlank { "Not added" }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            width = 1.dp,
            color = accentColor.copy(alpha = 0.24f)
        ),
        shadowElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onEditClick)
            .testTag("tenant_elec_panel_${flat.flatNumber}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            if (isPaid) SoftMintBadge.copy(alpha = 0.42f) else SoftLavenderBadge.copy(alpha = 0.36f),
                            MaterialTheme.colorScheme.surfaceContainerLowest
                        )
                    )
                )
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Row: Current Bill Title + Prominent Amount & Status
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
                            .clip(CircleShape)
                            .background(if (isPaid) MintFixed else SoftLavenderBadge),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ElectricBolt,
                            contentDescription = "Current bill",
                            tint = if (isPaid) OnMintFixed else OnSoftLavenderBadge,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "Current Bill",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (isPaid) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.testTag("tenant_elec_status_${flat.flatNumber}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "Paid",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        } else if (hasAmount) {
                            Text(
                                text = "Due",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.testTag("tenant_elec_status_${flat.flatNumber}")
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "AMOUNT",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            letterSpacing = 0.6.sp
                        ),
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = formatInr(flat.electricityBillAmount),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = if (!isPaid && hasAmount) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }

            // Bottom Strip: Crisp USC Number + Due Date side by side
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // USC Number
                    Row(
                        modifier = Modifier.weight(1.2f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tag,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(15.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = "USC NUMBER",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    letterSpacing = 0.5.sp
                                ),
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = displayUsc,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .padding(horizontal = 8.dp)
                            .width(1.dp)
                            .height(26.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                    )

                    // Due Date
                    Row(
                        modifier = Modifier.weight(0.95f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = if (!isPaid && hasAmount) MaterialTheme.colorScheme.error else accentColor,
                            modifier = Modifier.size(15.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = "DUE DATE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    letterSpacing = 0.5.sp
                                ),
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = resolvedDueDate,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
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

private val DETAIL_DUE_DATE_REGEX = Regex(
    pattern = """(?i)due(?:\s*(?:date|dt|by|on))?\s*[:\-]?\s*([0-9]{1,2}[\s/\-](?:[A-Za-z]{3,9}|[0-9]{1,2})(?:[\s/\-][0-9]{2,4})?)"""
)

private fun resolveCurrentBillDueDate(flat: FlatUnit): String {
    val explicit = flat.electricityBillDueDate.trim()
    if (explicit.isNotBlank()) return explicit

    val fromDetail = DETAIL_DUE_DATE_REGEX
        .find(flat.electricityPaymentDetail)
        ?.groupValues
        ?.getOrNull(1)
        ?.trim()
        .orEmpty()
    if (fromDetail.isNotBlank()) return fromDetail

    return if (flat.electricityBillPaid) "Settled" else "Not set"
}
