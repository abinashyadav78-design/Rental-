package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.MarkChatRead
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyConfig
import com.example.data.model.WhatsAppBillingFormatter
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.ElevatedLedgerCard
import com.example.ui.components.EmeraldHeroCard
import com.example.ui.theme.ErrorContainerLight
import com.example.ui.theme.HeroGlassBorder
import com.example.ui.theme.HeroGlassFill
import com.example.ui.theme.MintFixed
import com.example.ui.theme.OnErrorContainerLight
import com.example.ui.theme.OnMintFixed
import com.example.ui.theme.SoftMintBadge
import com.example.ui.theme.WaStatusDeliveredBg
import com.example.ui.theme.WaStatusDeliveredBorder
import com.example.ui.theme.WaStatusDeliveredFg
import com.example.ui.theme.WaStatusPendingBg
import com.example.ui.theme.WaStatusPendingBorder
import com.example.ui.theme.WaStatusPendingFg
import com.example.ui.theme.WhatsAppGreenAccent

private val QUICK_COUNTRY_CODES = listOf(
    "+91" to "IN +91",
    "+1" to "US +1",
    "+44" to "UK +44",
    "+971" to "UAE +971",
    "+65" to "SG +65",
    "+61" to "AU +61"
)

/**
 * Dedicated 'WhatsApp Settings' screen inside the Tenant Profile module.
 * Allows the administrator to input, validate, and save a tenant's WhatsApp mobile number,
 * country code, notification consent toggle, and individual delivery preferences directly
 * to the tenant's Firestore document (`users/{uid}/flats/{flatId}`).
 */
@Composable
fun TenantWhatsAppSettingsScreen(
    flat: FlatUnit,
    property: PropertyConfig,
    onSaveSettings: (
        countryCode: String,
        mobileNumber: String,
        notificationConsent: Boolean,
        notificationsEnabled: Boolean,
        sendBills: Boolean,
        sendReminders: Boolean,
        sendReceipts: Boolean,
        onComplete: (Boolean) -> Unit
    ) -> Unit,
    onNavigateBack: () -> Unit
) {
    BackHandler(onBack = onNavigateBack)

    val initialCountryCode = remember(flat.id, flat.whatsappCountryCode) {
        WhatsAppBillingFormatter.normalizeCountryCode(flat.whatsappCountryCode.ifBlank { "+91" })
    }
    val initialMobileNumber = remember(flat.id, flat.whatsappNumber, flat.tenantPhone) {
        flat.whatsappNumber.ifBlank { flat.tenantPhone }.trim()
    }

    var countryCode by remember(flat.id, initialCountryCode) { mutableStateOf(initialCountryCode) }
    var mobileNumber by remember(flat.id, initialMobileNumber) { mutableStateOf(initialMobileNumber) }
    var notificationConsent by remember(flat.id, flat.whatsappOptIn) { mutableStateOf(flat.whatsappOptIn) }
    var notificationsEnabled by remember(flat.id, flat.whatsappNotificationsEnabled, flat.whatsappOptIn) {
        mutableStateOf(flat.whatsappNotificationsEnabled && flat.whatsappOptIn)
    }
    var sendBills by remember(flat.id, flat.whatsappSendBills) { mutableStateOf(flat.whatsappSendBills) }
    var sendReminders by remember(flat.id, flat.whatsappSendReminders) { mutableStateOf(flat.whatsappSendReminders) }
    var sendReceipts by remember(flat.id, flat.whatsappSendReceipts) { mutableStateOf(flat.whatsappSendReceipts) }
    var isSaving by remember { mutableStateOf(false) }
    var savedOnce by remember(flat.id) { mutableStateOf(false) }

    val normalizedCurrentCode = remember(countryCode) {
        WhatsAppBillingFormatter.normalizeCountryCode(countryCode)
    }
    val phoneValidation = remember(mobileNumber, normalizedCurrentCode) {
        WhatsAppBillingFormatter.validatePhone(mobileNumber, normalizedCurrentCode)
    }

    val effectiveNotificationsEnabled = notificationConsent && notificationsEnabled
    val hasUnsavedChanges = normalizedCurrentCode != initialCountryCode ||
        mobileNumber.trim() != initialMobileNumber ||
        notificationConsent != flat.whatsappOptIn ||
        effectiveNotificationsEnabled != (flat.whatsappNotificationsEnabled && flat.whatsappOptIn) ||
        sendBills != flat.whatsappSendBills ||
        sendReminders != flat.whatsappSendReminders ||
        sendReceipts != flat.whatsappSendReceipts

    val isNumberBlockingSave = (notificationConsent || mobileNumber.isNotBlank()) && !phoneValidation.valid
    val canSave = !isSaving && !isNumberBlockingSave
    val unitLabel = "${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber}"

    AtmosphericBackdrop(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .testTag("tenant_whatsapp_settings_screen"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Hero Header with Back Navigation & Tenant Identity
                item(key = "wa_settings_hero") {
                    EmeraldHeroCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    IconButton(
                                        onClick = onNavigateBack,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("whatsapp_settings_back_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = "Back to tenant profile",
                                            tint = Color.White
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "WhatsApp Settings",
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${property.name} • $unitLabel",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.85f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                val isLiveReady = notificationConsent && effectiveNotificationsEnabled && phoneValidation.valid
                                Surface(
                                    shape = CircleShape,
                                    color = if (isLiveReady) MintFixed else HeroGlassFill,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isLiveReady) MintFixed else HeroGlassBorder
                                    )
                                ) {
                                    Text(
                                        text = when {
                                            isLiveReady -> "Opted In"
                                            notificationConsent && !phoneValidation.valid -> "Fix Number"
                                            notificationConsent -> "Paused"
                                            else -> "Consent Off"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isLiveReady) OnMintFixed else Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            // Tenant Profile Identity Strip
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = HeroGlassFill,
                                border = BorderStroke(1.dp, HeroGlassBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MintFixed,
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = flat.tenantName.trim().take(1).uppercase().ifBlank { "T" },
                                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = OnMintFixed
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = flat.tenantName.ifBlank { "Unassigned Unit" },
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = if (phoneValidation.valid) {
                                                    "WhatsApp: ${phoneValidation.e164}"
                                                } else {
                                                    "Tenant ID: ${flat.id}"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.85f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.MarkChatRead,
                                        contentDescription = null,
                                        tint = MintFixed,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Section 1: Country Code & Mobile Number
                item(key = "wa_settings_phone_card") {
                    ElevatedLedgerCard(
                        accentColor = WhatsAppGreenAccent,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(SoftMintBadge),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PhoneAndroid,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "WhatsApp Mobile Number",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = "Country code and active WhatsApp number for PDF bills",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }

                            // Quick Country Code Chips
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Quick Country Code",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    QUICK_COUNTRY_CODES.forEach { (code, label) ->
                                        FilterChip(
                                            selected = normalizedCurrentCode == code,
                                            onClick = { countryCode = code },
                                            label = { Text(label) },
                                            modifier = Modifier.testTag("tenant_wa_country_chip_${code.removePrefix("+")}")
                                        )
                                    }
                                }
                            }

                            // Country Code + Mobile Number Fields
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = countryCode,
                                    onValueChange = { input ->
                                        val digits = input.filter { it.isDigit() }.take(4)
                                        countryCode = if (digits.isEmpty()) "+" else "+$digits"
                                        savedOnce = false
                                    },
                                    label = { Text("Code") },
                                    placeholder = { Text("+91") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    modifier = Modifier
                                        .width(96.dp)
                                        .testTag("tenant_wa_settings_country_code_input")
                                )
                                OutlinedTextField(
                                    value = mobileNumber,
                                    onValueChange = { input ->
                                        mobileNumber = input
                                            .filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }
                                            .take(20)
                                        savedOnce = false
                                    },
                                    label = { Text("WhatsApp Mobile Number") },
                                    placeholder = { Text("9876543210") },
                                    singleLine = true,
                                    isError = isNumberBlockingSave,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("tenant_wa_settings_mobile_input")
                                )
                            }

                            if (flat.tenantPhone.isNotBlank() && flat.tenantPhone.trim() != mobileNumber.trim()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = {
                                            mobileNumber = flat.tenantPhone.trim()
                                            savedOnce = false
                                        },
                                        modifier = Modifier.testTag("tenant_wa_use_profile_phone_button")
                                    ) {
                                        Text("Use Tenant Phone (${flat.tenantPhone.trim()})")
                                    }
                                }
                            }

                            // Live Validation Feedback Strip
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = when {
                                    phoneValidation.valid -> WaStatusDeliveredBg
                                    isNumberBlockingSave -> ErrorContainerLight
                                    else -> WaStatusPendingBg
                                },
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = when {
                                        phoneValidation.valid -> WaStatusDeliveredBorder
                                        isNumberBlockingSave -> MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                                        else -> WaStatusPendingBorder
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tenant_wa_settings_validation_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (phoneValidation.valid) {
                                            Icons.Rounded.CheckCircle
                                        } else {
                                            Icons.Rounded.ErrorOutline
                                        },
                                        contentDescription = null,
                                        tint = when {
                                            phoneValidation.valid -> WaStatusDeliveredFg
                                            isNumberBlockingSave -> OnErrorContainerLight
                                            else -> WaStatusPendingFg
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = when {
                                            phoneValidation.valid ->
                                                "Validated WhatsApp E.164: ${phoneValidation.e164}"
                                            isNumberBlockingSave ->
                                                phoneValidation.errorMessage.ifBlank {
                                                    "Enter a valid WhatsApp mobile number"
                                                }
                                            else ->
                                                "Enter a 10-digit Indian mobile number or international number with country code"
                                        },
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                        color = when {
                                            phoneValidation.valid -> WaStatusDeliveredFg
                                            isNumberBlockingSave -> OnErrorContainerLight
                                            else -> WaStatusPendingFg
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Section 2: Notification Consent & Delivery Preferences
                item(key = "wa_settings_consent_card") {
                    ElevatedLedgerCard(
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(SoftMintBadge),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VerifiedUser,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Consent & Notifications",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = "Meta opt-in compliance and individual message controls",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }

                            // Primary Notification Consent Toggle
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (notificationConsent) SoftMintBadge.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (notificationConsent) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val next = !notificationConsent
                                            notificationConsent = next
                                            notificationsEnabled = next
                                            savedOnce = false
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                        Text(
                                            text = "WhatsApp Notification Consent",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Tenant has opted in to receive automated monthly PDF rent bills and reminders on WhatsApp.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    Switch(
                                        checked = notificationConsent,
                                        onCheckedChange = { checked ->
                                            notificationConsent = checked
                                            notificationsEnabled = checked
                                            savedOnce = false
                                        },
                                        modifier = Modifier.testTag("tenant_wa_settings_consent_switch")
                                    )
                                }
                            }

                            // Master Enable / Pause Notifications Toggle
                            WhatsAppSettingToggleRow(
                                icon = Icons.Rounded.NotificationsActive,
                                title = "Enable WhatsApp Notifications",
                                subtitle = if (notificationConsent) {
                                    "Master delivery switch for $unitLabel"
                                } else {
                                    "Turn on notification consent first to enable delivery"
                                },
                                checked = effectiveNotificationsEnabled,
                                enabled = notificationConsent,
                                testTag = "tenant_wa_settings_master_enabled_switch",
                                onCheckedChange = { checked ->
                                    notificationsEnabled = checked
                                    savedOnce = false
                                }
                            )

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            Text(
                                text = "Message Types for This Tenant",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.secondary
                            )

                            WhatsAppSettingToggleRow(
                                icon = Icons.Rounded.PictureAsPdf,
                                title = "Monthly PDF Rental Bills",
                                subtitle = "Send approved document-header bill PDF on billing day",
                                checked = sendBills && effectiveNotificationsEnabled,
                                enabled = effectiveNotificationsEnabled,
                                testTag = "tenant_wa_settings_send_bills_switch",
                                onCheckedChange = {
                                    sendBills = it
                                    savedOnce = false
                                }
                            )

                            WhatsAppSettingToggleRow(
                                icon = Icons.Rounded.NotificationsActive,
                                title = "Payment & Overdue Reminders",
                                subtitle = "Automatically skipped once payment is confirmed",
                                checked = sendReminders && effectiveNotificationsEnabled,
                                enabled = effectiveNotificationsEnabled,
                                testTag = "tenant_wa_settings_send_reminders_switch",
                                onCheckedChange = {
                                    sendReminders = it
                                    savedOnce = false
                                }
                            )

                            WhatsAppSettingToggleRow(
                                icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                                title = "Payment Confirmation Receipts",
                                subtitle = "Send instant confirmation when rent is recorded",
                                checked = sendReceipts && effectiveNotificationsEnabled,
                                enabled = effectiveNotificationsEnabled,
                                testTag = "tenant_wa_settings_send_receipts_switch",
                                onCheckedChange = {
                                    sendReceipts = it
                                    savedOnce = false
                                }
                            )
                        }
                    }
                }

                // Section 3: Firestore Persistence Status & Save Actions
                item(key = "wa_settings_actions_card") {
                    ElevatedLedgerCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDone,
                                    contentDescription = null,
                                    tint = if (savedOnce && !hasUnsavedChanges) {
                                        WaStatusDeliveredFg
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = when {
                                        savedOnce && !hasUnsavedChanges ->
                                            "Saved to Firestore tenant document (${flat.id})"
                                        hasUnsavedChanges ->
                                            "Unsaved changes — tap Save to update Firestore document"
                                        else ->
                                            "Synced with Firestore tenant document (${flat.id})"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (savedOnce && !hasUnsavedChanges) {
                                        WaStatusDeliveredFg
                                    } else {
                                        MaterialTheme.colorScheme.secondary
                                    },
                                    modifier = Modifier.testTag("tenant_wa_settings_sync_status")
                                )
                            }

                            Button(
                                onClick = {
                                    isSaving = true
                                    onSaveSettings(
                                        normalizedCurrentCode,
                                        mobileNumber.trim(),
                                        notificationConsent,
                                        effectiveNotificationsEnabled,
                                        sendBills,
                                        sendReminders,
                                        sendReceipts
                                    ) { ok ->
                                        isSaving = false
                                        if (ok) {
                                            savedOnce = true
                                        }
                                    }
                                },
                                enabled = canSave,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("tenant_wa_settings_save_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = WhatsAppGreenAccent,
                                    contentColor = Color.White
                                )
                            ) {
                                if (isSaving) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.White
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Saving to Firestore…")
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Save,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (hasUnsavedChanges) "Save WhatsApp Settings" else "Save Changes",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (hasUnsavedChanges) {
                                    OutlinedButton(
                                        onClick = {
                                            countryCode = initialCountryCode
                                            mobileNumber = initialMobileNumber
                                            notificationConsent = flat.whatsappOptIn
                                            notificationsEnabled = flat.whatsappNotificationsEnabled && flat.whatsappOptIn
                                            sendBills = flat.whatsappSendBills
                                            sendReminders = flat.whatsappSendReminders
                                            sendReceipts = flat.whatsappSendReceipts
                                            savedOnce = false
                                        },
                                        enabled = !isSaving,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("tenant_wa_settings_reset_button"),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.RestartAlt,
                                            contentDescription = null,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Reset")
                                    }
                                }
                                OutlinedButton(
                                    onClick = onNavigateBack,
                                    enabled = !isSaving,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("tenant_wa_settings_done_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Back to Profile")
                                }
                            }
                        }
                    }
                }

                item(key = "wa_settings_bottom_spacer") {
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun WhatsAppSettingToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            modifier = Modifier.testTag(testTag)
        )
    }
}
