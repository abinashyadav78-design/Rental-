package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.ElectricityBillScanUiState
import com.example.ai.ExtractedElectricityBillData
import com.example.data.ElectricityDiscom
import com.example.data.IndiaElectricityCatalog
import com.example.data.model.UnitCategory
import com.example.ui.theme.AiAccentIndigo
import com.example.ui.theme.AiBadgeBg
import com.example.ui.theme.MintFixed
import com.example.ui.theme.OnMintFixed
import com.example.ui.theme.OnPeachTertiaryFixed
import com.example.ui.theme.PeachTertiaryFixed
import com.example.ui.theme.SoftMintBadge
import com.example.util.PlatformActions
import com.example.util.PortalAccessStatus
import com.example.util.PortalCheckResult

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ElectricityBillFetchSheet(
    discom: ElectricityDiscom,
    consumerNumber: String,
    unitCategory: UnitCategory = UnitCategory.RESIDENTIAL,
    initialPrevReading: Long = 0L,
    initialCurrReading: Long = 0L,
    billScanState: ElectricityBillScanUiState = ElectricityBillScanUiState.Idle,
    portalStatusOverride: PortalCheckResult? = null,
    onPickBillPhotoToScan: () -> Unit,
    onApplyScannedBill: (ExtractedElectricityBillData) -> Unit,
    onApplyCalculatedBill: (amountInr: Long, prevReading: Long, currReading: Long, consumerNo: String) -> Unit,
    onOpenUrlWithCopy: (url: String, label: String, consumerNoToCopy: String) -> Unit,
    onCopyConsumerNo: (String) -> Unit,
    onChangeBoardClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var portalResult by remember(discom.portalUrl, portalStatusOverride) {
        mutableStateOf(
            portalStatusOverride ?: PortalCheckResult(
                status = PortalAccessStatus.CHECKING,
                message = "Checking ${discom.shortName} portal reachability..."
            )
        )
    }

    LaunchedEffect(discom.portalUrl, portalStatusOverride) {
        if (portalStatusOverride != null) {
            portalResult = portalStatusOverride
        } else {
            portalResult = PortalCheckResult(
                status = PortalAccessStatus.CHECKING,
                message = "Checking ${discom.shortName} portal reachability..."
            )
            portalResult = PlatformActions.checkPortalReachability(discom.portalUrl)
        }
    }

    var prevText by remember(initialPrevReading) {
        mutableStateOf(if (initialPrevReading > 0L) initialPrevReading.toString() else "")
    }
    var currText by remember(initialCurrReading) {
        mutableStateOf(if (initialCurrReading > 0L) initialCurrReading.toString() else "")
    }
    val prevVal = prevText.toLongOrNull() ?: 0L
    val currVal = (currText.toLongOrNull() ?: 0L).coerceAtLeast(prevVal)
    val computedUnits = (currVal - prevVal).coerceAtLeast(0L)
    val breakdown = remember(discom.id, computedUnits, unitCategory) {
        IndiaElectricityCatalog.calculateBill(discom, computedUnits, unitCategory)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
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
                    Column {
                        Text(
                            text = "Fetch Current Bill",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${discom.shortName} • ${discom.stateName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = onChangeBoardClick,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("fetch_sheet_change_board_button")
                    ) {
                        Text("Change State", style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }
            }

            // Consumer ID Copy Strip (if present)
            if (consumerNumber.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = discom.consumerIdLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = consumerNumber,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        OutlinedButton(
                            onClick = { onCopyConsumerNo(consumerNumber) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("fetch_copy_consumer_id_button")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy ID", modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Copy ID", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            // Portal Reachability Status Banner (transparently catches 403 Forbidden!)
            val isBlockedOrDown = portalResult.status == PortalAccessStatus.BLOCKED_403 ||
                portalResult.status == PortalAccessStatus.UNREACHABLE
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = when (portalResult.status) {
                    PortalAccessStatus.REACHABLE -> MintFixed.copy(alpha = 0.55f)
                    PortalAccessStatus.BLOCKED_403, PortalAccessStatus.UNREACHABLE -> PeachTertiaryFixed
                    PortalAccessStatus.CHECKING -> MaterialTheme.colorScheme.surfaceContainerLow
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = when (portalResult.status) {
                        PortalAccessStatus.REACHABLE -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        PortalAccessStatus.BLOCKED_403, PortalAccessStatus.UNREACHABLE -> OnPeachTertiaryFixed.copy(alpha = 0.3f)
                        PortalAccessStatus.CHECKING -> MaterialTheme.colorScheme.outlineVariant
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("portal_reachability_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    when (portalResult.status) {
                        PortalAccessStatus.CHECKING -> CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        PortalAccessStatus.REACHABLE -> Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = OnMintFixed,
                            modifier = Modifier.size(20.dp)
                        )
                        PortalAccessStatus.BLOCKED_403, PortalAccessStatus.UNREACHABLE -> Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = OnPeachTertiaryFixed,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = when (portalResult.status) {
                                PortalAccessStatus.CHECKING -> "Checking ${discom.shortName} portal..."
                                PortalAccessStatus.REACHABLE -> "${discom.shortName} Official Portal Online"
                                PortalAccessStatus.BLOCKED_403 -> "${discom.shortName} Portal Blocked (HTTP ${portalResult.httpCode ?: 403})"
                                PortalAccessStatus.UNREACHABLE -> "${discom.shortName} Direct Site Restricted"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (isBlockedOrDown) OnPeachTertiaryFixed else OnMintFixed
                        )
                        Text(
                            text = portalResult.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isBlockedOrDown) OnPeachTertiaryFixed else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // METHOD 1: AI Electricity Bill Photo / Screenshot Scanner (Zero 403, All India)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(AiBadgeBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DocumentScanner,
                                contentDescription = null,
                                tint = AiAccentIndigo,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "1. Scan Bill Photo or Screenshot (No 403)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Auto-reads payable ₹, units & ${discom.consumerIdLabel} from any Indian electricity bill.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }

                    when (billScanState) {
                        ElectricityBillScanUiState.Scanning -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text(
                                    text = "Reading ${discom.shortName} bill details...",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        is ElectricityBillScanUiState.Success -> {
                            val result = billScanState.result
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MintFixed.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Detected: ${formatInr(result.billAmountInr)}" +
                                            if (result.unitsConsumed > 0L) " • ${result.unitsConsumed} Units" else "",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = OnMintFixed
                                    )
                                    if (result.consumerNumber.isNotBlank()) {
                                        Text(
                                            text = "${discom.consumerIdLabel}: ${result.consumerNumber}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = OnMintFixed
                                        )
                                    }
                                    Text(
                                        text = result.summaryNote,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onPickBillPhotoToScan,
                                    modifier = Modifier.weight(1f).height(48.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Re-Scan")
                                }
                                Button(
                                    onClick = {
                                        onApplyScannedBill(result)
                                        onDismiss()
                                    },
                                    enabled = result.billAmountInr > 0L || result.currReading > 0L,
                                    modifier = Modifier
                                        .weight(1.4f)
                                        .height(48.dp)
                                        .testTag("apply_scanned_bill_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Apply ${formatInr(result.billAmountInr)}")
                                }
                            }
                        }

                        is ElectricityBillScanUiState.Error -> {
                            Text(
                                text = billScanState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            Button(
                                onClick = onPickBillPhotoToScan,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("fetch_scan_bill_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Try Scanning Bill Photo Again")
                            }
                        }

                        ElectricityBillScanUiState.Idle -> {
                            Button(
                                onClick = onPickBillPhotoToScan,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("fetch_scan_bill_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Upload / Scan Electricity Bill Photo")
                            }
                        }
                    }
                }
            }

            // METHOD 2: Instant In-App Meter Reading Tariff Calculator (Works Offline, Zero 403)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("fetch_meter_calc_section")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(SoftMintBadge),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Calculate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "2. Calculate via Meter Readings (${discom.shortName})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Instant ${discom.stateName} slab calculation — works offline without portal errors.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = prevText,
                            onValueChange = { prevText = it.filter { ch -> ch.isDigit() }.take(7) },
                            label = { Text("Prev Reading") },
                            placeholder = { Text("e.g. 1200") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("fetch_calc_prev_input")
                        )
                        OutlinedTextField(
                            value = currText,
                            onValueChange = { currText = it.filter { ch -> ch.isDigit() }.take(7) },
                            label = { Text("Present Reading") },
                            placeholder = { Text("e.g. 1420") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("fetch_calc_curr_input")
                        )
                    }

                    if (computedUnits > 0L) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(shape = CircleShape, color = MintFixed) {
                                Text(
                                    text = "$computedUnits Units • ${breakdown.tariffCategoryLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OnMintFixed,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                text = formatInr(breakdown.totalBill),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            onApplyCalculatedBill(breakdown.totalBill, prevVal, currVal, consumerNumber)
                            onDismiss()
                        },
                        enabled = computedUnits > 0L && breakdown.totalBill > 0L,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("apply_calculated_bill_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = if (breakdown.totalBill > 0L) {
                                "Use Calculated Bill (${formatInr(breakdown.totalBill)})"
                            } else {
                                "Enter Prev & Present Readings Above"
                            }
                        )
                    }
                }
            }

            // METHOD 3: Reliable Online All-India BBPS Portals (Bypass State DISCOM 403!)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(SoftMintBadge),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Public,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "3. Check Bill Online via All-India BBPS",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Works across all 28 States & 8 UTs without DISCOM 403 geo-blocks. Your consumer ID is auto-copied.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onOpenUrlWithCopy(
                                    IndiaElectricityCatalog.BBPS_PAYTM_URL,
                                    "Paytm BBPS Electricity",
                                    consumerNumber
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("fetch_bbps_paytm_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Paytm BBPS", maxLines = 1, style = MaterialTheme.typography.labelLarge)
                        }

                        OutlinedButton(
                            onClick = {
                                onOpenUrlWithCopy(
                                    IndiaElectricityCatalog.BBPS_AMAZON_URL,
                                    "Amazon Pay BBPS",
                                    consumerNumber
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("fetch_bbps_amazon_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Amazon BBPS", maxLines = 1, style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onOpenUrlWithCopy(
                                    discom.portalUrl,
                                    "${discom.shortName} Official Portal",
                                    consumerNumber
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("fetch_official_portal_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = if (isBlockedOrDown) "Try ${discom.shortName}" else "${discom.shortName} Site",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                onOpenUrlWithCopy(
                                    IndiaElectricityCatalog.googlePortalSearchUrl(discom),
                                    "Google Search",
                                    consumerNumber
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("fetch_google_portal_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Google Lookup", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    if (discom.id.equals("TGSPDCL", ignoreCase = true)) {
                        OutlinedButton(
                            onClick = {
                                onOpenUrlWithCopy(
                                    com.example.data.TgspdclBillFetcher.TGSPDCL_BILLDESK_URL,
                                    "TGSPDCL BillDesk Quick Pay",
                                    consumerNumber
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("fetch_tgspdcl_billdesk_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "TGSPDCL BillDesk Quick Pay (USC Lookup)",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }
}
