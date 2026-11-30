package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.FlatUnit
import com.example.data.model.MonthlyBillRecord
import com.example.data.model.PropertyConfig
import com.example.data.model.WhatsAppAutomationConfig
import com.example.data.model.WhatsAppBillingFormatter
import com.example.data.model.WhatsAppMessageType
import com.example.ui.theme.AuthEmerald200
import com.example.ui.theme.ErrorContainerLight
import com.example.ui.theme.OnErrorContainerLight
import com.example.ui.theme.SoftMintBadge
import com.example.ui.theme.WaStatusDeliveredAccent
import com.example.ui.theme.WaStatusDeliveredBg
import com.example.ui.theme.WaStatusDeliveredBorder
import com.example.ui.theme.WaStatusDeliveredFg
import com.example.ui.theme.WaStatusPendingAccent
import com.example.ui.theme.WaStatusPendingBg
import com.example.ui.theme.WaStatusPendingBorder
import com.example.ui.theme.WaStatusPendingFg
import com.example.ui.theme.WhatsAppBubbleTint
import com.example.ui.theme.WhatsAppCanvas
import com.example.ui.theme.WhatsAppGreenAccent
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Reusable WhatsApp Business message preview surface that dynamically renders the exact
 * message, PDF document header, recipient routing, eligibility status, Firestore bill sync
 * state, and resolved Meta template parameters (`{{1}}`..`{{n}}`) for a real tenant and bill
 * before triggering dispatch.
 */
@Composable
fun WhatsAppMessagePreviewSurface(
    flat: FlatUnit,
    property: PropertyConfig,
    billingMonth: String,
    config: WhatsAppAutomationConfig,
    selectedMessageType: WhatsAppMessageType,
    onSelectMessageType: (WhatsAppMessageType) -> Unit,
    modifier: Modifier = Modifier,
    billRecord: MonthlyBillRecord? = null,
    onGenerateBillForTenant: (() -> Unit)? = null
) {
    val rendered = remember(flat, property, billingMonth, selectedMessageType, config, billRecord) {
        WhatsAppBillingFormatter.buildMessagePreviewForType(
            flat = flat,
            property = property,
            billingMonth = billingMonth,
            messageType = selectedMessageType,
            config = config,
            billRecord = billRecord
        )
    }
    val previewTime = remember {
        SimpleDateFormat("hh:mm a", Locale.ENGLISH).format(Date())
    }
    val generatedDateLabel = remember(rendered.billGeneratedAtMillis) {
        if (rendered.billGeneratedAtMillis > 0L) {
            SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH).format(Date(rendered.billGeneratedAtMillis))
        } else {
            null
        }
    }
    val clipboardManager = LocalClipboardManager.current
    var copiedFeedback by remember(rendered.messageBody) { mutableStateOf(false) }
    LaunchedEffect(copiedFeedback) {
        if (copiedFeedback) {
            delay(2000L)
            copiedFeedback = false
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Template type selector chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WhatsAppMessageType.entries.forEach { type ->
                FilterChip(
                    selected = selectedMessageType == type,
                    onClick = { onSelectMessageType(type) },
                    label = { Text(type.label) },
                    modifier = Modifier.testTag("preview_type_chip_${type.name.lowercase(Locale.ENGLISH)}")
                )
            }
        }

        // Live Firestore Tenant & Bill Data Source Verification Strip
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (rendered.hasSavedBillRecord) WaStatusDeliveredBg else WaStatusPendingBg,
            border = BorderStroke(
                width = 1.dp,
                color = if (rendered.hasSavedBillRecord) WaStatusDeliveredBorder else WaStatusPendingBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("whatsapp_preview_bill_source_strip")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (rendered.hasSavedBillRecord) Icons.Rounded.CloudDone else Icons.Rounded.Info,
                        contentDescription = null,
                        tint = if (rendered.hasSavedBillRecord) WaStatusDeliveredFg else WaStatusPendingFg,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (rendered.hasSavedBillRecord) {
                                "Synced Firestore Bill • ${formatInr(rendered.totalAmount)}" +
                                    if (rendered.isPaid) " (Paid)" else " (Due)"
                            } else {
                                "Live Ledger Estimate • ${formatInr(rendered.totalAmount)}"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (rendered.hasSavedBillRecord) WaStatusDeliveredFg else WaStatusPendingFg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (rendered.hasSavedBillRecord) {
                                buildString {
                                    append("Bill ID: ${rendered.billId.ifBlank { "Saved" }}")
                                    if (generatedDateLabel != null) {
                                        append(" • Generated $generatedDateLabel")
                                    }
                                }
                            } else {
                                "Monthly bill doc not generated yet — preview uses live tenant ledger"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (rendered.hasSavedBillRecord) WaStatusDeliveredFg else WaStatusPendingFg,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (!rendered.hasSavedBillRecord && onGenerateBillForTenant != null) {
                    TextButton(
                        onClick = onGenerateBillForTenant,
                        modifier = Modifier.testTag("preview_generate_bill_button")
                    ) {
                        Text(
                            text = "Generate",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = WaStatusPendingFg
                        )
                    }
                }
            }
        }

        // Authentic WhatsApp Business preview container
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = WhatsAppCanvas,
            border = BorderStroke(1.dp, WhatsAppGreenAccent.copy(alpha = 0.28f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("whatsapp_message_preview_surface")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // WhatsApp Business chat top header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(WhatsAppGreenAccent)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.2f),
                            modifier = Modifier.size(30.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = flat.tenantName.trim().take(1).uppercase(Locale.ENGLISH).ifBlank { "T" },
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = flat.tenantName.ifBlank { "Tenant" },
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = "WhatsApp Business verified",
                                    tint = AuthEmerald200,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = rendered.recipientDisplay,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("whatsapp_preview_recipient")
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (rendered.isTestMode) WaStatusPendingBg else Color.White.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = if (rendered.isTestMode) "TEST" else rendered.languageCode.uppercase(Locale.ENGLISH),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (rendered.isTestMode) WaStatusPendingFg else Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                // Message Bubble Area
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(
                            topStart = 4.dp,
                            topEnd = 14.dp,
                            bottomEnd = 14.dp,
                            bottomStart = 14.dp
                        ),
                        color = WhatsAppBubbleTint,
                        border = BorderStroke(1.dp, WhatsAppGreenAccent.copy(alpha = 0.22f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            if (rendered.pdfFileName != null) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PictureAsPdf,
                                            contentDescription = "PDF bill attachment",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = rendered.pdfFileName,
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.testTag("whatsapp_preview_pdf_name")
                                            )
                                            Text(
                                                text = if (rendered.hasSavedBillRecord) {
                                                    "Saved PDF Bill • Private Meta Media Upload"
                                                } else {
                                                    "PDF Auto-Generated On Send • Private Meta Media Upload"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    }
                                }
                            }

                            Text(
                                text = rendered.messageBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("whatsapp_preview_message_body")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Template: ${rendered.templateName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = previewTime,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.DoneAll,
                                        contentDescription = "Delivery tick preview",
                                        tint = WhatsAppGreenAccent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Eligibility status strip + Copy message text button
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (rendered.isEligible) SoftMintBadge else ErrorContainerLight,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (rendered.isEligible) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = if (rendered.isEligible) MaterialTheme.colorScheme.primary else OnErrorContainerLight,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = rendered.eligibilityReason,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = if (rendered.isEligible) MaterialTheme.colorScheme.primary else OnErrorContainerLight,
                        modifier = Modifier.testTag("whatsapp_preview_eligibility_note")
                    )
                }
                TextButton(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(rendered.messageBody))
                        copiedFeedback = true
                    },
                    modifier = Modifier.testTag("whatsapp_preview_copy_button")
                ) {
                    Icon(
                        imageVector = if (copiedFeedback) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = "Copy WhatsApp preview text",
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (copiedFeedback) "Copied" else "Copy",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }

        // Resolved Meta Template Parameters strip
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                text = "Resolved Template Parameters (${rendered.resolvedParameters.size})",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.secondary
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rendered.resolvedParameters.forEachIndexed { idx, (label, value) ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)) {
                            Text(
                                text = "{{${idx + 1}}} $label",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = value.ifBlank { "—" },
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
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

/**
 * Interactive Dashboard Live Message Preview card placed directly in WHATSAPP AUTOMATION.
 * Fetches real Firestore tenant records and saved MonthlyBillRecord documents to let the
 * admin inspect and verify the exact message, amounts, and PDF attachment before hitting Send.
 */
@Composable
fun WhatsAppLiveTemplatePreviewCard(
    tenants: List<Pair<FlatUnit, PropertyConfig>>,
    billingMonth: String,
    config: WhatsAppAutomationConfig,
    isBusy: Boolean,
    onSendIndividualBill: (FlatUnit) -> Unit,
    onSendPaymentReminder: (FlatUnit) -> Unit,
    onDownloadPdf: (FlatUnit, PropertyConfig) -> Unit,
    onConfigureTenant: (FlatUnit) -> Unit,
    onOpenTemplateConfig: () -> Unit,
    modifier: Modifier = Modifier,
    billsByFlatId: Map<String, MonthlyBillRecord> = emptyMap(),
    onGenerateBillForTenant: ((FlatUnit, PropertyConfig) -> Unit)? = null
) {
    if (tenants.isEmpty()) return

    var selectedFlatId by remember(tenants) { mutableStateOf(tenants.first().first.id) }
    var selectedType by remember { mutableStateOf(WhatsAppMessageType.MONTHLY_BILL) }

    val activePair = tenants.firstOrNull { it.first.id == selectedFlatId } ?: tenants.first()
    val (selectedFlat, selectedProperty) = activePair
    val selectedBill = billsByFlatId[selectedFlat.id]

    val previewMeta = remember(selectedFlat, selectedProperty, billingMonth, selectedType, config, selectedBill) {
        WhatsAppBillingFormatter.buildMessagePreviewForType(
            flat = selectedFlat,
            property = selectedProperty,
            billingMonth = billingMonth,
            messageType = selectedType,
            config = config,
            billRecord = selectedBill
        )
    }

    val syncedBillsCount = remember(tenants, billsByFlatId) {
        tenants.count { (flat, _) -> billsByFlatId.containsKey(flat.id) }
    }

    ElevatedLedgerCard(
        accentColor = WhatsAppGreenAccent,
        modifier = modifier
            .fillMaxWidth()
            .testTag("whatsapp_live_preview_dashboard_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = null,
                        tint = WhatsAppGreenAccent,
                        modifier = Modifier.size(19.dp)
                    )
                    Column {
                        Text(
                            text = "Live Message Preview",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Real Firestore tenant & bill data ($syncedBillsCount/${tenants.size} bills synced)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                TextButton(onClick = onOpenTemplateConfig) {
                    Text("Edit Vars")
                }
            }

            // Real Tenant selector chips with Firestore bill sync dot
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Select Tenant (${tenants.size}) • Green dot = saved bill",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tenants.forEach { (flat, _) ->
                        val hasBill = billsByFlatId.containsKey(flat.id)
                        val label = "${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber} • ${flat.tenantName}"
                        FilterChip(
                            selected = selectedFlat.id == flat.id,
                            onClick = { selectedFlatId = flat.id },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (hasBill) WaStatusDeliveredAccent else WaStatusPendingAccent
                                        )
                                )
                            },
                            label = {
                                Text(
                                    text = label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag("live_preview_tenant_chip_${flat.id}")
                        )
                    }
                }
            }

            WhatsAppMessagePreviewSurface(
                flat = selectedFlat,
                property = selectedProperty,
                billingMonth = billingMonth,
                config = config,
                selectedMessageType = selectedType,
                onSelectMessageType = { selectedType = it },
                billRecord = selectedBill,
                onGenerateBillForTenant = onGenerateBillForTenant?.let { callback ->
                    { callback(selectedFlat, selectedProperty) }
                }
            )

            // Pre-send verification checklist summary
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("live_preview_presend_summary")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ReceiptLong,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${selectedFlat.tenantName} • ${formatInr(previewMeta.totalAmount)} • ${previewMeta.recipientDisplay}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Direct pre-verified send / action row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!selectedFlat.whatsappOptIn || selectedFlat.validatedWhatsAppE164 == null) {
                    OutlinedButton(
                        onClick = { onConfigureTenant(selectedFlat) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("live_preview_configure_tenant_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Configure WhatsApp", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                } else {
                    when (selectedType) {
                        WhatsAppMessageType.MONTHLY_BILL -> {
                            Button(
                                onClick = { onSendIndividualBill(selectedFlat) },
                                enabled = !isBusy && previewMeta.isEligible,
                                modifier = Modifier
                                    .weight(1.25f)
                                    .height(48.dp)
                                    .testTag("live_preview_send_bill_button"),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = WhatsAppGreenAccent,
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Send PDF Bill", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        WhatsAppMessageType.PAYMENT_REMINDER,
                        WhatsAppMessageType.OVERDUE_REMINDER -> {
                            Button(
                                onClick = { onSendPaymentReminder(selectedFlat) },
                                enabled = !isBusy && previewMeta.isEligible,
                                modifier = Modifier
                                    .weight(1.25f)
                                    .height(48.dp)
                                    .testTag("live_preview_send_reminder_button"),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = WhatsAppGreenAccent,
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = if (previewMeta.isPaid) "Already Paid" else "Send Reminder",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        WhatsAppMessageType.PAYMENT_CONFIRMATION -> {
                            OutlinedButton(
                                onClick = { onDownloadPdf(selectedFlat, selectedProperty) },
                                modifier = Modifier
                                    .weight(1.25f)
                                    .height(48.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Auto-sent on Payment", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = { onDownloadPdf(selectedFlat, selectedProperty) },
                    modifier = Modifier
                        .weight(0.95f)
                        .height(48.dp)
                        .testTag("live_preview_download_pdf_button"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("PDF Bill", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
