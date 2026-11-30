package com.example.ui.screens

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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.DEFAULT_WHATSAPP_FUNCTIONS_BASE_URL
import com.example.data.model.FlatUnit
import com.example.data.model.MonthlyBillRecord
import com.example.data.model.PropertyConfig
import com.example.data.model.WhatsAppAutomationConfig
import com.example.data.model.WhatsAppBillingFormatter
import com.example.data.model.WhatsAppDeliveryStatus
import com.example.data.model.WhatsAppMessageLog
import com.example.data.model.WhatsAppMessageType
import com.example.ui.components.WhatsAppMessagePreviewSurface
import com.example.ui.components.formatInr
import com.example.ui.theme.ErrorContainerLight
import com.example.ui.theme.OnErrorContainerLight
import com.example.ui.theme.OnSoftSlateBadge
import com.example.ui.theme.SoftMintBadge
import com.example.ui.theme.SoftSlateBadge
import com.example.ui.theme.WaStatusAcceptedAccent
import com.example.ui.theme.WaStatusAcceptedBg
import com.example.ui.theme.WaStatusAcceptedBorder
import com.example.ui.theme.WaStatusAcceptedFg
import com.example.ui.theme.WaStatusDeliveredAccent
import com.example.ui.theme.WaStatusDeliveredBg
import com.example.ui.theme.WaStatusDeliveredBorder
import com.example.ui.theme.WaStatusDeliveredFg
import com.example.ui.theme.WaStatusFailedAccent
import com.example.ui.theme.WaStatusFailedBg
import com.example.ui.theme.WaStatusFailedBorder
import com.example.ui.theme.WaStatusFailedFg
import com.example.ui.theme.WaStatusPendingAccent
import com.example.ui.theme.WaStatusPendingBg
import com.example.ui.theme.WaStatusPendingBorder
import com.example.ui.theme.WaStatusPendingFg
import com.example.ui.theme.WaStatusReadAccent
import com.example.ui.theme.WaStatusReadBg
import com.example.ui.theme.WaStatusReadBorder
import com.example.ui.theme.WaStatusReadFg
import com.example.ui.theme.WaStatusSentAccent
import com.example.ui.theme.WaStatusSentBg
import com.example.ui.theme.WaStatusSentBorder
import com.example.ui.theme.WaStatusSentFg
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun WhatsAppBulkConfirmDialog(
    eligibleCount: Int,
    totalActiveCount: Int,
    billingMonth: String,
    propertyName: String,
    testMode: Boolean,
    testPhoneNumber: String,
    onConfirmSend: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (testMode) Icons.Rounded.Science else Icons.AutoMirrored.Rounded.Send,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Confirm Bulk WhatsApp Bill Dispatch",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "You are about to send monthly PDF rental bills for $billingMonth ($propertyName).",
                    style = MaterialTheme.typography.bodyMedium
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SoftMintBadge
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Eligible Opted-In Tenants: $eligibleCount of $totalActiveCount active tenants",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Tenants who have already received this month's bill or have not opted in are skipped automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (testMode) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer
                    ) {
                        Text(
                            text = "TEST MODE ACTIVE: Messages will route to Meta test number ${testPhoneNumber.ifBlank { "(not configured yet)" }} instead of actual tenants.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmSend,
                enabled = eligibleCount > 0,
                modifier = Modifier.testTag("confirm_bulk_whatsapp_send_button")
            ) {
                Text("Send $eligibleCount Bill(s)")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun WhatsAppMessagePreviewDialog(
    flat: FlatUnit,
    property: PropertyConfig,
    billingMonth: String,
    templateName: String,
    onDownloadPdf: () -> Unit,
    onSendIndividualBill: () -> Unit,
    onDismiss: () -> Unit,
    config: WhatsAppAutomationConfig = WhatsAppAutomationConfig(),
    onSendPaymentReminder: (() -> Unit)? = null,
    billRecord: MonthlyBillRecord? = null,
    onGenerateBillForTenant: (() -> Unit)? = null
) {
    var selectedType by remember { mutableStateOf(WhatsAppMessageType.MONTHLY_BILL) }
    val previewData = remember(flat, property, billingMonth, selectedType, config, billRecord) {
        WhatsAppBillingFormatter.buildMessagePreviewForType(
            flat = flat,
            property = property,
            billingMonth = billingMonth,
            messageType = selectedType,
            config = config,
            billRecord = billRecord
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("WhatsApp Message Preview", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Text(
                    text = "${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber} • ${previewData.templateName.ifBlank { templateName }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                WhatsAppMessagePreviewSurface(
                    flat = flat,
                    property = property,
                    billingMonth = billingMonth,
                    config = config,
                    selectedMessageType = selectedType,
                    onSelectMessageType = { selectedType = it },
                    billRecord = billRecord,
                    onGenerateBillForTenant = onGenerateBillForTenant
                )
            }
        },
        confirmButton = {
            when (selectedType) {
                WhatsAppMessageType.MONTHLY_BILL -> {
                    Button(
                        onClick = {
                            onDismiss()
                            onSendIndividualBill()
                        },
                        enabled = previewData.isEligible,
                        modifier = Modifier.testTag("preview_send_individual_button")
                    ) {
                        Text("Send Bill")
                    }
                }
                WhatsAppMessageType.PAYMENT_REMINDER,
                WhatsAppMessageType.OVERDUE_REMINDER -> {
                    if (onSendPaymentReminder != null) {
                        Button(
                            onClick = {
                                onDismiss()
                                onSendPaymentReminder()
                            },
                            enabled = previewData.isEligible,
                            modifier = Modifier.testTag("preview_send_reminder_button")
                        ) {
                            Text("Send Reminder")
                        }
                    }
                }
                WhatsAppMessageType.PAYMENT_CONFIRMATION -> Unit
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = onDownloadPdf) {
                    Text("Download PDF")
                }
                TextButton(onClick = onDismiss) {
                    Text("Close")
                }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsAppTenantHistorySheet(
    tenantName: String,
    unitLabel: String,
    messages: List<WhatsAppMessageLog>,
    onResendFailed: (WhatsAppMessageLog) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(
                            text = "Message History • $tenantName",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "$unitLabel • ${messages.size} logged event(s)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close history")
                }
            }

            if (messages.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No WhatsApp Cloud API messages have been dispatched to this tenant yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                messages.forEach { msg ->
                    val statusEnum = msg.deliveryStatusEnum
                    val statusStyle = whatsAppStatusVisualStyle(statusEnum)
                    val isFailed = statusEnum == WhatsAppDeliveryStatus.FAILED
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            statusStyle.borderColor.copy(alpha = if (isFailed) 0.9f else 0.55f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .fillMaxHeight()
                                    .background(statusStyle.accentColor)
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${msg.messageTypeEnum.label} • ${msg.billingMonth}",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                                    )
                                    DeliveryStatusPill(status = statusEnum, isTest = msg.isTestMessage)
                                }
                                Text(
                                    text = "To: ${msg.mobileNumber}  •  Amount: ${formatInr(msg.billAmount)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (msg.whatsappMessageId.isNotBlank()) {
                                    Text(
                                        text = "Meta WAMID: ${msg.whatsappMessageId}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                if (msg.pdfFileName.isNotBlank()) {
                                    Text(
                                        text = "Attached PDF: ${msg.pdfFileName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = buildTimelineSummary(msg),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                if (isFailed && msg.errorMessage.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = ErrorContainerLight,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Error (${msg.errorCode.ifBlank { "FAILED" }}): ${msg.errorMessage}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = OnErrorContainerLight,
                                            modifier = Modifier.padding(8.dp)
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { onResendFailed(msg) },
                                        modifier = Modifier.fillMaxWidth().height(48.dp)
                                    ) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Resend Failed Message")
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsAppScheduleSettingsSheet(
    config: WhatsAppAutomationConfig,
    onSaveConfig: (WhatsAppAutomationConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var automationEnabled by remember(config) { mutableStateOf(config.automationEnabled) }
    var billGenDay by remember(config) { mutableStateOf(config.billGenerationDay.toString()) }
    var billSendDay by remember(config) { mutableStateOf(config.billSendDay.toString()) }
    var payRemDay by remember(config) { mutableStateOf(config.paymentReminderDay.toString()) }
    var overdueDay by remember(config) { mutableStateOf(config.overdueReminderDay.toString()) }
    var testMode by remember(config) { mutableStateOf(config.testMode) }
    var testPhone by remember(config) { mutableStateOf(config.testPhoneNumber) }
    var billTemplate by remember(config) { mutableStateOf(config.billTemplateName) }
    var reminderTemplate by remember(config) { mutableStateOf(config.reminderTemplateName) }
    var overdueTemplate by remember(config) { mutableStateOf(config.overdueTemplateName) }
    var confirmTemplate by remember(config) { mutableStateOf(config.confirmationTemplateName) }
    var languageCode by remember(config) { mutableStateOf(config.templateLanguageCode) }
    var functionsUrl by remember(config) { mutableStateOf(config.effectiveFunctionsBaseUrl) }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(
                            text = "Automation Schedule & API Setup",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Timezone: Asia/Kolkata (09:00 IST daily job)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close settings")
                }
            }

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
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Enable Automatic Monthly Scheduler", style = MaterialTheme.typography.labelLarge)
                            Text(
                                "Runs Cloud Functions automatically on configured dates below",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Switch(
                            checked = automationEnabled,
                            onCheckedChange = { automationEnabled = it },
                            modifier = Modifier.testTag("automation_master_switch")
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Test Mode (Meta Test Number)", style = MaterialTheme.typography.labelLarge)
                            Text(
                                "Keep ON until Meta templates & webhook are verified",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Switch(
                            checked = testMode,
                            onCheckedChange = { testMode = it },
                            modifier = Modifier.testTag("automation_test_mode_switch")
                        )
                    }
                    if (testMode) {
                        OutlinedTextField(
                            value = testPhone,
                            onValueChange = { testPhone = it.take(24) },
                            label = { Text("Meta Test Recipient Phone (+91...)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.fillMaxWidth().testTag("automation_test_phone_input")
                        )
                    }
                }
            }

            Text(
                text = "Monthly Schedule Dates (Day 1–28, Asia/Kolkata)",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = billGenDay,
                    onValueChange = { billGenDay = it.filter(Char::isDigit).take(2) },
                    label = { Text("Generate Bills") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f).testTag("schedule_gen_day_input")
                )
                OutlinedTextField(
                    value = billSendDay,
                    onValueChange = { billSendDay = it.filter(Char::isDigit).take(2) },
                    label = { Text("Send PDF Bills") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f).testTag("schedule_send_day_input")
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = payRemDay,
                    onValueChange = { payRemDay = it.filter(Char::isDigit).take(2) },
                    label = { Text("Payment Reminder") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f).testTag("schedule_reminder_day_input")
                )
                OutlinedTextField(
                    value = overdueDay,
                    onValueChange = { overdueDay = it.filter(Char::isDigit).take(2) },
                    label = { Text("Overdue Alert") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f).testTag("schedule_overdue_day_input")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                text = "Cloud Functions v2 & Approved Meta Templates",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
            )
            OutlinedTextField(
                value = functionsUrl,
                onValueChange = { functionsUrl = it.trim().take(200) },
                label = { Text("Firebase Functions HTTPS Base URL") },
                placeholder = { Text(DEFAULT_WHATSAPP_FUNCTIONS_BASE_URL) },
                supportingText = {
                    val resolved = functionsUrl.trim().trimEnd('/').ifBlank { DEFAULT_WHATSAPP_FUNCTIONS_BASE_URL }
                    Text("Webhook Callback: $resolved/whatsappWebhook")
                },
                trailingIcon = {
                    if (functionsUrl.trim().trimEnd('/') != DEFAULT_WHATSAPP_FUNCTIONS_BASE_URL) {
                        TextButton(onClick = { functionsUrl = DEFAULT_WHATSAPP_FUNCTIONS_BASE_URL }) {
                            Text("Default")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("functions_base_url_input")
            )
            OutlinedTextField(
                value = billTemplate,
                onValueChange = { billTemplate = it.trim().take(80) },
                label = { Text("Monthly Bill PDF Template Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = reminderTemplate,
                    onValueChange = { reminderTemplate = it.trim().take(80) },
                    label = { Text("Reminder Template") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = overdueTemplate,
                    onValueChange = { overdueTemplate = it.trim().take(80) },
                    label = { Text("Overdue Template") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = confirmTemplate,
                    onValueChange = { confirmTemplate = it.trim().take(80) },
                    label = { Text("Payment Receipt Template") },
                    singleLine = true,
                    modifier = Modifier.weight(1.4f)
                )
                OutlinedTextField(
                    value = languageCode,
                    onValueChange = { languageCode = it.trim().take(16) },
                    label = { Text("Lang") },
                    singleLine = true,
                    modifier = Modifier.weight(0.6f)
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SoftSlateBadge,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Security Note: Meta Access Tokens, Phone Number ID, App Secret, and Webhook Verify Token are stored exclusively in Firebase Secret Manager — never in this app.",
                    style = MaterialTheme.typography.labelSmall,
                    color = OnSoftSlateBadge,
                    modifier = Modifier.padding(10.dp)
                )
            }

            Button(
                onClick = {
                    onSaveConfig(
                        config.copy(
                            automationEnabled = automationEnabled,
                            timezone = "Asia/Kolkata",
                            billGenerationDay = (billGenDay.toIntOrNull() ?: 1).coerceIn(1, 28),
                            billSendDay = (billSendDay.toIntOrNull() ?: 3).coerceIn(1, 28),
                            paymentReminderDay = (payRemDay.toIntOrNull() ?: 5).coerceIn(1, 28),
                            overdueReminderDay = (overdueDay.toIntOrNull() ?: 10).coerceIn(1, 28),
                            testMode = testMode,
                            testPhoneNumber = testPhone.trim(),
                            billTemplateName = billTemplate.ifBlank { "rental_monthly_bill_pdf" },
                            reminderTemplateName = reminderTemplate.ifBlank { "rental_payment_reminder" },
                            overdueTemplateName = overdueTemplate.ifBlank { "rental_overdue_reminder" },
                            confirmationTemplateName = confirmTemplate.ifBlank { "rental_payment_confirmation" },
                            templateLanguageCode = languageCode.ifBlank { "en" },
                            functionsBaseUrl = functionsUrl.trim().trimEnd('/').ifBlank { DEFAULT_WHATSAPP_FUNCTIONS_BASE_URL }
                        )
                    )
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_whatsapp_automation_config_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("Save Automation Configuration", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

data class WhatsAppStatusVisualStyle(
    val containerColor: Color,
    val contentColor: Color,
    val borderColor: Color,
    val accentColor: Color,
    val icon: ImageVector
)

fun whatsAppStatusVisualStyle(status: WhatsAppDeliveryStatus): WhatsAppStatusVisualStyle = when (status) {
    WhatsAppDeliveryStatus.DELIVERED -> WhatsAppStatusVisualStyle(
        containerColor = WaStatusDeliveredBg,
        contentColor = WaStatusDeliveredFg,
        borderColor = WaStatusDeliveredBorder,
        accentColor = WaStatusDeliveredAccent,
        icon = Icons.Rounded.DoneAll
    )
    WhatsAppDeliveryStatus.READ -> WhatsAppStatusVisualStyle(
        containerColor = WaStatusReadBg,
        contentColor = WaStatusReadFg,
        borderColor = WaStatusReadBorder,
        accentColor = WaStatusReadAccent,
        icon = Icons.Rounded.DoneAll
    )
    WhatsAppDeliveryStatus.SENT -> WhatsAppStatusVisualStyle(
        containerColor = WaStatusSentBg,
        contentColor = WaStatusSentFg,
        borderColor = WaStatusSentBorder,
        accentColor = WaStatusSentAccent,
        icon = Icons.Rounded.Check
    )
    WhatsAppDeliveryStatus.ACCEPTED -> WhatsAppStatusVisualStyle(
        containerColor = WaStatusAcceptedBg,
        contentColor = WaStatusAcceptedFg,
        borderColor = WaStatusAcceptedBorder,
        accentColor = WaStatusAcceptedAccent,
        icon = Icons.AutoMirrored.Rounded.Send
    )
    WhatsAppDeliveryStatus.FAILED -> WhatsAppStatusVisualStyle(
        containerColor = WaStatusFailedBg,
        contentColor = WaStatusFailedFg,
        borderColor = WaStatusFailedBorder,
        accentColor = WaStatusFailedAccent,
        icon = Icons.Rounded.ErrorOutline
    )
    WhatsAppDeliveryStatus.PENDING -> WhatsAppStatusVisualStyle(
        containerColor = WaStatusPendingBg,
        contentColor = WaStatusPendingFg,
        borderColor = WaStatusPendingBorder,
        accentColor = WaStatusPendingAccent,
        icon = Icons.Rounded.Schedule
    )
}

@Composable
fun DeliveryStatusPill(
    status: WhatsAppDeliveryStatus,
    isTest: Boolean = false,
    modifier: Modifier = Modifier
) {
    val style = whatsAppStatusVisualStyle(status)
    val accessibilityLabel = buildString {
        append("Message status: ${status.label}")
        if (isTest) append(" (Test mode)")
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = style.containerColor,
        border = BorderStroke(1.dp, style.borderColor),
        modifier = modifier
            .testTag("status_badge_${status.name.lowercase(Locale.ENGLISH)}")
            .semantics(mergeDescendants = true) {
                contentDescription = accessibilityLabel
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(style.accentColor)
            )
            Icon(
                imageVector = style.icon,
                contentDescription = null,
                tint = style.contentColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = if (isTest) "${status.label} • Test" else status.label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = style.contentColor
            )
        }
    }
}

fun formatShortTimestamp(millis: Long): String {
    if (millis <= 0L) return "—"
    return SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH).format(Date(millis))
}

private fun buildTimelineSummary(msg: WhatsAppMessageLog): String {
    val parts = mutableListOf<String>()
    if (msg.sentAtMillis > 0L) parts.add("Sent: ${formatShortTimestamp(msg.sentAtMillis)}")
    if (msg.deliveredAtMillis > 0L) parts.add("Delivered: ${formatShortTimestamp(msg.deliveredAtMillis)}")
    if (msg.readAtMillis > 0L) parts.add("Read: ${formatShortTimestamp(msg.readAtMillis)}")
    if (msg.failedAtMillis > 0L) parts.add("Failed: ${formatShortTimestamp(msg.failedAtMillis)}")
    if (msg.retryCount > 0) parts.add("Attempts: ${msg.retryCount}")
    return parts.joinToString("  •  ").ifBlank { "Queued" }
}
