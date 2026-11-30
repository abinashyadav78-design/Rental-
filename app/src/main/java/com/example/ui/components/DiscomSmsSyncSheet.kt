package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ElectricityDiscom
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.ui.theme.MintFixed
import com.example.ui.theme.OnMintFixed
import com.example.ui.theme.SoftMintBadge

/**
 * Play-policy-compliant TGSPDCL & All-India State DISCOM SMS Sync and Electricity Bill Paid Tracker.
 *
 * 1) Automatically collects incoming TGSPDCL / state DISCOM bill & payment-done notifications
 *    via Android Notification Access (zero READ_SMS permission required) and matches each
 *    message to the tenant's USC / Consumer Number.
 * 2) Allows the owner to paste & import any already-received DISCOM bill or payment-done SMS.
 * 3) Displays a live Paid vs Unpaid electricity bill tracker for every USC-linked tenant.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscomSmsSyncSheet(
    flats: List<FlatUnit>,
    activeDiscom: ElectricityDiscom,
    notificationListenerEnabled: Boolean,
    lastDetectedDiscomSummary: String,
    onOpenNotificationAccessSettings: () -> Unit,
    onImportSmsText: (rawText: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onToggleElectricityPaid: (FlatUnit, Boolean) -> Unit,
    onDismiss: () -> Unit,
    onFetchGoogleMessagesNow: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var smsInput by remember { mutableStateOf("") }
    var importFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    val uscFlats = remember(flats) {
        flats.filter { it.flatStatusEnum != FlatStatus.VACANT && it.uscNumber.isNotBlank() }
    }
    val paidCount = remember(uscFlats) { uscFlats.count { it.electricityBillPaid } }
    val unpaidCount = remember(uscFlats) {
        uscFlats.count { !it.electricityBillPaid && it.electricityBillAmount > 0L }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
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
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MintFixed),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ElectricBolt,
                            contentDescription = null,
                            tint = OnMintFixed
                        )
                    }
                    Column {
                        Text(
                            text = "TGSPDCL Messages Sync",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Auto-fetch electricity bills & paid alerts from Messages",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            // Auto-Collection via Google Messages Notification Listener Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("discom_auto_listener_card"),
                shape = RoundedCornerShape(14.dp),
                color = if (notificationListenerEnabled) MintFixed.copy(alpha = 0.35f)
                else MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    1.dp,
                    if (notificationListenerEnabled) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (notificationListenerEnabled) "Messages Auto-Fetch Active"
                                else "Enable Messages Auto-Fetch",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (notificationListenerEnabled) SoftMintBadge
                            else MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = if (notificationListenerEnabled) "LIVE" else "OFF",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (notificationListenerEnabled) OnMintFixed
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text(
                        text = "• Individual tenant USCs: fetched from Messages and placed in the Tenants section only (NOT included in the rent bill).\n• Common bills starting with 111138003: automatically split & included in Residential flats only (excluded from Commercial shops).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (lastDetectedDiscomSummary.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest
                        ) {
                            Text(
                                text = "Last Synced: $lastDetectedDiscomSummary",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (notificationListenerEnabled) {
                            Button(
                                onClick = onFetchGoogleMessagesNow,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("discom_fetch_google_messages_button"),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Text(
                                    text = "Fetch Messages Now",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenNotificationAccessSettings,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("discom_open_listener_settings_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = if (notificationListenerEnabled) "Access Settings"
                                else "Grant Notification Access",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Paste / Import DISCOM SMS Box
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sms,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Paste TGSPDCL / Messages SMS",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "Paste any TGSPDCL or state electricity bill / payment-done SMS. Tenant USCs update the Tenants section only; USCs starting with 111138003 split into Residential flats.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = smsInput,
                        onValueChange = {
                            smsInput = it
                            importFeedback = null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("discom_sms_paste_input"),
                        placeholder = {
                            Text(
                                text = "e.g. TGSPDCL: Bill for USC 111138003456 is Rs.1,800 (Common) OR USC 104528391 Rs.1,420",
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        minLines = 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(12.dp)
                    )

                    importFeedback?.let { (ok, msg) ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("discom_sms_import_feedback")
                        )
                    }

                    Button(
                        onClick = {
                            val trimmed = smsInput.trim()
                            if (trimmed.isNotBlank()) {
                                onImportSmsText(trimmed) { ok, msg ->
                                    importFeedback = ok to msg
                                    if (ok) smsInput = ""
                                }
                            }
                        },
                        enabled = smsInput.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("discom_sms_import_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ElectricBolt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Match USC & Update", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Tenant Electricity Bill Paid vs Unpaid Tracker
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tenant Electricity Status (${uscFlats.size} USC linked)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "$paidCount Paid",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (unpaidCount > 0) {
                        Text(
                            text = "$unpaidCount Unpaid",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            if (uscFlats.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Text(
                        text = "No occupied units have a ${activeDiscom.consumerIdLabel} / USC number saved yet. Edit a tenant in the Tenants tab and add their USC number to enable automatic bill & payment tracking.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    uscFlats.forEach { flat ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("discom_usc_status_row_${flat.flatNumber}"),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber} • ${flat.tenantName}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                    }
                                    Text(
                                        text = "${activeDiscom.consumerIdLabel}: ${flat.uscNumber} • ${formatInr(flat.electricityBillAmount)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (flat.electricityPaymentDetail.isNotBlank()) {
                                        Text(
                                            text = flat.electricityPaymentDetail,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (flat.electricityBillPaid) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Spacer(Modifier.width(8.dp))

                                Column(horizontalAlignment = Alignment.End) {
                                    if (flat.electricityBillPaid) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = SoftMintBadge
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = "Electricity bill paid",
                                                    tint = OnMintFixed,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = "PAID",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = OnMintFixed
                                                )
                                            }
                                        }
                                    } else if (flat.electricityBillAmount > 0L) {
                                        Text(
                                            text = "UNPAID",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    } else {
                                        Text(
                                            text = "NO BILL",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    TextButton(
                                        onClick = {
                                            onToggleElectricityPaid(flat, !flat.electricityBillPaid)
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("discom_toggle_paid_${flat.flatNumber}")
                                    ) {
                                        Text(
                                            text = if (flat.electricityBillPaid) "Mark Unpaid" else "Mark Paid",
                                            style = MaterialTheme.typography.labelSmall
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
}
