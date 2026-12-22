package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PaymentGatewayClient
import com.example.data.model.AutoPayManageAction
import com.example.data.model.AutoPayMethod
import com.example.data.model.DEFAULT_PAYMENT_FUNCTIONS_BASE_URL
import com.example.data.model.DEFAULT_RAZORPAY_PAYMENT_LINK
import com.example.data.model.PaymentGatewayConfig
import com.example.data.model.PaymentGatewayMode
import com.example.data.model.SubscriptionPaymentRecord
import com.example.data.model.SubscriptionPlanTier
import com.example.data.model.SubscriptionRecord
import com.example.data.model.SubscriptionStatus
import com.example.ui.CheckoutLaunchEvent
import com.example.ui.components.emeraldHeroBrush
import com.example.ui.components.formatInr
import com.example.ui.theme.MintFixed
import com.example.ui.theme.OnMintFixed
import com.example.ui.theme.SoftMintBadge
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionPaymentSheet(
    config: PaymentGatewayConfig,
    activeSubscription: SubscriptionRecord?,
    paymentHistory: List<SubscriptionPaymentRecord>,
    isBusy: Boolean,
    statusBanner: Pair<Boolean, String>?,
    merchantUpiId: String = "",
    needsBackendSetup: Boolean = false,
    trialExpiredLock: Boolean = false,
    activeUpiCheckout: CheckoutLaunchEvent.UpiIntent? = null,
    onStartCheckout: (SubscriptionPlanTier, Boolean, AutoPayMethod, String) -> Unit,
    onOpenExistingCheckout: (String) -> Unit,
    onOpenUpiApp: (CheckoutLaunchEvent.UpiIntent) -> Unit = {},
    onShareUpiLink: (CheckoutLaunchEvent.UpiIntent) -> Unit = {},
    onDismissUpiCheckout: () -> Unit = {},
    onManageAutoPay: (AutoPayManageAction, Boolean) -> Unit,
    onSaveMerchantUpiId: (String) -> Unit = {},
    onSaveGatewayConfig: (
        mode: PaymentGatewayMode,
        autoPayDefaultEnabled: Boolean,
        preferredAutoPayMethod: AutoPayMethod,
        functionsBaseUrl: String,
        monthlyPlanId: String,
        quarterlyPlanId: String,
        halfYearlyPlanId: String,
        yearlyPlanId: String,
        monthlyPriceInr: Long,
        quarterlyPriceInr: Long,
        halfYearlyPriceInr: Long,
        yearlyPriceInr: Long
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboardManager = LocalClipboardManager.current

    var selectedTier by remember(activeSubscription?.planTier) {
        mutableStateOf(activeSubscription?.tierEnum ?: SubscriptionPlanTier.HALF_YEARLY)
    }
    var autoPayEnabled by remember(config.autoPayDefaultEnabled, trialExpiredLock) {
        mutableStateOf(if (trialExpiredLock) true else config.autoPayDefaultEnabled)
    }
    var selectedMethod by remember(config.preferredAutoPayMethod) {
        mutableStateOf(config.autoPayMethodEnum)
    }
    var showGatewaySettings by remember { mutableStateOf(needsBackendSetup) }
    var confirmCancelAutoPay by remember { mutableStateOf(false) }

    LaunchedEffect(needsBackendSetup) {
        if (needsBackendSetup) {
            showGatewaySettings = true
        }
    }

    // Editable gateway config fields (non-secret only)
    var cfgMode by remember(config.mode) { mutableStateOf(config.modeEnum) }
    var cfgMerchantUpi by remember(merchantUpiId) { mutableStateOf(merchantUpiId) }
    var cfgFunctionsUrl by remember(config.functionsBaseUrl) {
        mutableStateOf(
            if (config.functionsBaseUrl.trim().trimEnd('/')
                    .equals(DEFAULT_PAYMENT_FUNCTIONS_BASE_URL, ignoreCase = true) ||
                config.functionsBaseUrl.isBlank()
            ) {
                DEFAULT_RAZORPAY_PAYMENT_LINK
            } else {
                config.functionsBaseUrl
            }
        )
    }
    var cfgMonthlyPrice by remember(config.monthlyPriceInr) { mutableStateOf(config.monthlyPriceInr.toString()) }
    var cfgQuarterlyPrice by remember(config.quarterlyPriceInr) { mutableStateOf(config.quarterlyPriceInr.toString()) }
    var cfgHalfYearlyPrice by remember(config.halfYearlyPriceInr) { mutableStateOf(config.halfYearlyPriceInr.toString()) }
    var cfgYearlyPrice by remember(config.yearlyPriceInr) { mutableStateOf(config.yearlyPriceInr.toString()) }
    var cfgMonthlyPlanId by remember(config.monthlyPlanId) { mutableStateOf(config.monthlyPlanId) }
    var cfgQuarterlyPlanId by remember(config.quarterlyPlanId) { mutableStateOf(config.quarterlyPlanId) }
    var cfgHalfYearlyPlanId by remember(config.halfYearlyPlanId) { mutableStateOf(config.halfYearlyPlanId) }
    var cfgYearlyPlanId by remember(config.yearlyPlanId) { mutableStateOf(config.yearlyPlanId) }

    val selectedPrice = config.priceForTier(selectedTier)
    val directLinkForSelected = PaymentGatewayClient.resolveDirectCheckoutUrl(config, selectedTier)
    val trimmedUpiInput = cfgMerchantUpi.trim()
    val effectiveMerchantUpi = trimmedUpiInput.ifBlank { merchantUpiId.trim() }
    val hasValidMerchantUpi = PaymentGatewayClient.isValidUpiVpa(effectiveMerchantUpi)
    val upiInputInvalid = trimmedUpiInput.isNotBlank() && !PaymentGatewayClient.isValidUpiVpa(trimmedUpiInput)
    val configuredBase = config.functionsBaseUrl.trim().trimEnd('/')
    val usesDirectUpi = directLinkForSelected == null &&
        hasValidMerchantUpi &&
        (configuredBase.isBlank() || configuredBase.equals(DEFAULT_PAYMENT_FUNCTIONS_BASE_URL, ignoreCase = true))
    val headerSubtitle = when {
        directLinkForSelected != null -> "Razorpay Hosted Link • ${config.modeEnum.label}"
        hasValidMerchantUpi -> "Direct UPI ($effectiveMerchantUpi) • ${config.modeEnum.label}"
        else -> "Razorpay Gateway • ${config.modeEnum.label}"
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
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(emeraldHeroBrush()),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WorkspacePremium,
                            contentDescription = "Subscription and AutoPay",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Subscription & AutoPay",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = headerSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close subscription sheet"
                    )
                }
            }

            // 1-Month Free Trial Expired Auto-Debit Lock Banner
            if (trialExpiredLock) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("trial_expired_payment_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Services locked until Auto-Debit payment",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "1-Month Free Access Ended • Auto-Debit Required",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = "App services are paused after your 1-month free period. Complete Auto-Debit payment below to immediately unlock all services as usual.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            // Status feedback banner
            if (statusBanner != null) {
                val (isSuccess, bannerText) = statusBanner
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSuccess) SoftMintBadge else MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(
                        1.dp,
                        if (isSuccess) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        else MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("subscription_status_banner")
                ) {
                    Text(
                        text = bannerText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isSuccess) OnMintFixed else MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            // Direct UPI Checkout Details Card (shown after launching UPI or when no UPI app is installed)
            if (activeUpiCheckout != null) {
                var copiedUpi by remember(activeUpiCheckout.transactionRef) { mutableStateOf(false) }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SoftMintBadge,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("active_upi_checkout_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.QrCode2,
                                    contentDescription = null,
                                    tint = OnMintFixed,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column {
                                    Text(
                                        text = "Direct UPI Payment • ${formatInr(activeUpiCheckout.amountInr)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = OnMintFixed
                                    )
                                    Text(
                                        text = "${activeUpiCheckout.planLabel} • Ref ${activeUpiCheckout.transactionRef}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = OnMintFixed.copy(alpha = 0.8f)
                                    )
                                }
                            }
                            IconButton(
                                onClick = onDismissUpiCheckout,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Dismiss UPI details",
                                    tint = OnMintFixed
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Payee UPI ID",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = activeUpiCheckout.upiId,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        clipboardManager.setText(AnnotatedString(activeUpiCheckout.upiId))
                                        copiedUpi = true
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("copy_upi_id_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy UPI ID",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (copiedUpi) "Copied" else "Copy")
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onOpenUpiApp(activeUpiCheckout) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("open_upi_app_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.QrCode2,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Open UPI App", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = { onShareUpiLink(activeUpiCheckout) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("share_upi_link_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Share Details", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            // Active Subscription & AutoPay Status Card
            if (activeSubscription != null) {
                ActiveSubscriptionStatusCard(
                    subscription = activeSubscription,
                    isBusy = isBusy,
                    confirmCancel = confirmCancelAutoPay,
                    onRequestCancelToggle = { confirmCancelAutoPay = it },
                    onOpenCheckout = onOpenExistingCheckout,
                    onManageAutoPay = { action, atCycleEnd ->
                        confirmCancelAutoPay = false
                        onManageAutoPay(action, atCycleEnd)
                    }
                )
            }

            // 4 Subscription Plans (Monthly, 3 Months, 6 Months, 1 Year)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Choose Subscription Plan",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "INR (₹) • Incl. GST",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SubscriptionPlanCard(
                        tier = SubscriptionPlanTier.MONTHLY,
                        config = config,
                        isSelected = selectedTier == SubscriptionPlanTier.MONTHLY,
                        onSelect = { selectedTier = SubscriptionPlanTier.MONTHLY },
                        modifier = Modifier.weight(1f)
                    )
                    SubscriptionPlanCard(
                        tier = SubscriptionPlanTier.QUARTERLY,
                        config = config,
                        isSelected = selectedTier == SubscriptionPlanTier.QUARTERLY,
                        onSelect = { selectedTier = SubscriptionPlanTier.QUARTERLY },
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SubscriptionPlanCard(
                        tier = SubscriptionPlanTier.HALF_YEARLY,
                        config = config,
                        isSelected = selectedTier == SubscriptionPlanTier.HALF_YEARLY,
                        onSelect = { selectedTier = SubscriptionPlanTier.HALF_YEARLY },
                        modifier = Modifier.weight(1f)
                    )
                    SubscriptionPlanCard(
                        tier = SubscriptionPlanTier.YEARLY,
                        config = config,
                        isSelected = selectedTier == SubscriptionPlanTier.YEARLY,
                        onSelect = { selectedTier = SubscriptionPlanTier.YEARLY },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // AutoPay Mandate Configuration Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    1.dp,
                    if (autoPayEnabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (autoPayEnabled) MintFixed else MaterialTheme.colorScheme.surfaceContainerHighest),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Autorenew,
                                    contentDescription = null,
                                    tint = if (autoPayEnabled) OnMintFixed else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "AutoPay Recurring Mandate",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (trialExpiredLock) {
                                        "Auto-Debit required after 1-month trial. Auto-renews every ${selectedTier.shortLabel.lowercase()}."
                                    } else if (autoPayEnabled) {
                                        "Auto-renews every ${selectedTier.shortLabel.lowercase()}. Pause or cancel anytime."
                                    } else {
                                        "One-time prepaid pass for ${selectedTier.shortLabel.lowercase()} (no auto-debit)."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = autoPayEnabled,
                            onCheckedChange = { if (!trialExpiredLock) autoPayEnabled = it },
                            enabled = !trialExpiredLock,
                            modifier = Modifier.testTag("autopay_toggle_switch")
                        )
                    }

                    AnimatedVisibility(visible = autoPayEnabled) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            Text(
                                text = "Preferred AutoPay Rail",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            AutoPayMethod.entries.forEach { method ->
                                val chosen = selectedMethod == method
                                val icon = when (method) {
                                    AutoPayMethod.UPI_AUTOPAY -> Icons.Rounded.QrCode2
                                    AutoPayMethod.CARD_EMANDATE -> Icons.Rounded.CreditCard
                                    AutoPayMethod.NETBANKING_ENACH -> Icons.Rounded.AccountBalance
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (chosen) SoftMintBadge else MaterialTheme.colorScheme.surfaceContainerLowest,
                                    border = BorderStroke(
                                        width = if (chosen) 1.5.dp else 1.dp,
                                        color = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { selectedMethod = method }
                                        .minimumInteractiveComponentSize()
                                        .testTag("autopay_method_${method.name.lowercase()}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = if (chosen) OnMintFixed else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = method.label,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (chosen) OnMintFixed else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = method.subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (chosen) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = "Selected",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Primary Checkout CTA Button
            Button(
                onClick = {
                    if (!upiInputInvalid && trimmedUpiInput.isNotBlank() && trimmedUpiInput != merchantUpiId.trim()) {
                        onSaveMerchantUpiId(trimmedUpiInput)
                    }
                    onStartCheckout(selectedTier, autoPayEnabled, selectedMethod, effectiveMerchantUpi)
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("subscribe_checkout_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Preparing checkout…", style = MaterialTheme.typography.labelLarge)
                } else {
                    Icon(
                        imageVector = when {
                            usesDirectUpi -> Icons.Rounded.QrCode2
                            autoPayEnabled -> Icons.Rounded.Autorenew
                            else -> Icons.Rounded.Lock
                        },
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    val ctaLabel = when {
                        trialExpiredLock && usesDirectUpi -> "Pay ${formatInr(selectedPrice)} & Activate Auto-Debit"
                        trialExpiredLock -> "Activate ${selectedMethod.label} • ${formatInr(selectedPrice)} / ${selectedTier.shortLabel}"
                        usesDirectUpi -> "Pay ${formatInr(selectedPrice)} via UPI • ${selectedTier.shortLabel}"
                        autoPayEnabled -> "Setup ${selectedMethod.label} • ${formatInr(selectedPrice)} / ${selectedTier.shortLabel}"
                        else -> "Pay ${formatInr(selectedPrice)} Once • ${selectedTier.shortLabel}"
                    }
                    Text(
                        text = ctaLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Billing & AutoPay Payment History
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Receipt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Subscription Receipts (${paymentHistory.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (paymentHistory.isEmpty()) {
                        Text(
                            text = "Verified Razorpay AutoPay debits and subscription receipts will appear here automatically once payments are captured.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        paymentHistory.take(5).forEach { receipt ->
                            val dateStr = if (receipt.paidAtMillis > 0L) {
                                SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
                                    .format(Date(receipt.paidAtMillis))
                            } else {
                                "Captured"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${receipt.planLabel.ifBlank { receipt.tierEnum.displayName }} • ${if (receipt.autoPayCharge) "AutoPay" else "Prepaid"}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "$dateStr • ${receipt.gatewayPaymentId}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = formatInr(receipt.amountInr),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            // Collapsible Payment Gateway Configuration (Non-secret settings only)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showGatewaySettings = !showGatewaySettings }
                            .minimumInteractiveComponentSize()
                            .testTag("gateway_config_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Payment Gateway Configuration",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Icon(
                            imageVector = if (showGatewaySettings) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (showGatewaySettings) "Collapse settings" else "Expand settings"
                        )
                    }

                    AnimatedVisibility(visible = showGatewaySettings) {
                        Column(
                            modifier = Modifier.padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Gateway Mode",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PaymentGatewayMode.entries.forEach { m ->
                                    FilterChip(
                                        selected = cfgMode == m,
                                        onClick = { cfgMode = m },
                                        label = { Text(m.label) }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = cfgMerchantUpi,
                                onValueChange = { cfgMerchantUpi = it.take(80) },
                                label = { Text("Merchant UPI ID (Instant GPay / PhonePe Checkout)") },
                                placeholder = { Text("yourname@okicici") },
                                isError = upiInputInvalid,
                                supportingText = {
                                    Text(
                                        if (upiInputInvalid) {
                                            "Enter a valid UPI ID such as name@okicici or merchant@ybl."
                                        } else {
                                            "Used to open installed UPI apps directly when Cloud Functions are not deployed."
                                        }
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("gateway_merchant_upi_input")
                            )

                            OutlinedTextField(
                                value = cfgFunctionsUrl,
                                onValueChange = { cfgFunctionsUrl = it },
                                label = { Text("Razorpay Link (razorpay.me / rzp.io) or Functions URL") },
                                supportingText = {
                                    Text("Paste a Razorpay Payment Link (https://razorpay.me/... or https://rzp.io/...) for instant checkout, or your deployed Cloud Functions / Cloud Run URL.")
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("gateway_functions_url_input")
                            )

                            Text(
                                text = "Subscription Pricing (INR)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = cfgMonthlyPrice,
                                    onValueChange = { cfgMonthlyPrice = it.filter(Char::isDigit).take(6) },
                                    label = { Text("1 Month ₹") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = cfgQuarterlyPrice,
                                    onValueChange = { cfgQuarterlyPrice = it.filter(Char::isDigit).take(6) },
                                    label = { Text("3 Months ₹") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = cfgHalfYearlyPrice,
                                    onValueChange = { cfgHalfYearlyPrice = it.filter(Char::isDigit).take(6) },
                                    label = { Text("6 Months ₹") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = cfgYearlyPrice,
                                    onValueChange = { cfgYearlyPrice = it.filter(Char::isDigit).take(6) },
                                    label = { Text("1 Year ₹") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Text(
                                text = "Razorpay Plan IDs or Hosted Links (Optional)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            OutlinedTextField(
                                value = cfgMonthlyPlanId,
                                onValueChange = { cfgMonthlyPlanId = it.take(80) },
                                label = { Text("Monthly Plan ID or Razorpay Link (razorpay.me / rzp.io)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = cfgQuarterlyPlanId,
                                onValueChange = { cfgQuarterlyPlanId = it.take(80) },
                                label = { Text("3 Months Plan ID or Razorpay Link") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = cfgHalfYearlyPlanId,
                                onValueChange = { cfgHalfYearlyPlanId = it.take(80) },
                                label = { Text("6 Months Plan ID or Razorpay Link") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = cfgYearlyPlanId,
                                onValueChange = { cfgYearlyPlanId = it.take(80) },
                                label = { Text("1 Year Plan ID or Razorpay Link") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Security: Private Razorpay keys (RAZORPAY_KEY_ID, RAZORPAY_KEY_SECRET, RAZORPAY_WEBHOOK_SECRET) stay strictly in Firebase Functions Secret Manager and are never stored in the Android app.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }

                            Button(
                                onClick = {
                                    if (!upiInputInvalid && trimmedUpiInput != merchantUpiId.trim()) {
                                        onSaveMerchantUpiId(trimmedUpiInput)
                                    }
                                    onSaveGatewayConfig(
                                        cfgMode,
                                        autoPayEnabled,
                                        selectedMethod,
                                        cfgFunctionsUrl,
                                        cfgMonthlyPlanId,
                                        cfgQuarterlyPlanId,
                                        cfgHalfYearlyPlanId,
                                        cfgYearlyPlanId,
                                        cfgMonthlyPrice.toLongOrNull() ?: SubscriptionPlanTier.MONTHLY.defaultPriceInr,
                                        cfgQuarterlyPrice.toLongOrNull() ?: SubscriptionPlanTier.QUARTERLY.defaultPriceInr,
                                        cfgHalfYearlyPrice.toLongOrNull() ?: SubscriptionPlanTier.HALF_YEARLY.defaultPriceInr,
                                        cfgYearlyPrice.toLongOrNull() ?: SubscriptionPlanTier.YEARLY.defaultPriceInr
                                    )
                                },
                                enabled = !isBusy && !upiInputInvalid,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("save_gateway_config_button")
                            ) {
                                Text("Save Gateway Configuration", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveSubscriptionStatusCard(
    subscription: SubscriptionRecord,
    isBusy: Boolean,
    confirmCancel: Boolean,
    onRequestCancelToggle: (Boolean) -> Unit,
    onOpenCheckout: (String) -> Unit,
    onManageAutoPay: (AutoPayManageAction, Boolean) -> Unit
) {
    val status = subscription.statusEnum
    val nextBillLabel = remember(subscription.nextBillingAtMillis) {
        if (subscription.nextBillingAtMillis > 0L) {
            SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
                .format(Date(subscription.nextBillingAtMillis))
        } else {
            "—"
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(emeraldHeroBrush())
            .padding(16.dp)
            .testTag("active_subscription_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = null,
                        tint = MintFixed,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = subscription.planLabel.ifBlank { subscription.tierEnum.displayName },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.White.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = status.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = if (subscription.autoPayEnabled) {
                            "${subscription.paymentMethodEnum.label} • AutoPay ON"
                        } else {
                            "Prepaid Pass • AutoPay OFF"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                    Text(
                        text = "${formatInr(subscription.amountInr)} / ${subscription.tierEnum.shortLabel}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Next Auto-Debit",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                    Text(
                        text = nextBillLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MintFixed
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (status == SubscriptionStatus.CREATED &&
                    PaymentGatewayClient.isTrustedRazorpayCheckoutUrl(subscription.checkoutUrl)
                ) {
                    Button(
                        onClick = { onOpenCheckout(subscription.checkoutUrl) },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = OnMintFixed
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("Complete Checkout", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }

                if (subscription.autoPayEnabled && status == SubscriptionStatus.ACTIVE) {
                    OutlinedButton(
                        onClick = { onManageAutoPay(AutoPayManageAction.PAUSE, false) },
                        enabled = !isBusy,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.PauseCircleOutline, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Pause", color = Color.White, style = MaterialTheme.typography.labelMedium)
                    }
                } else if (subscription.autoPayEnabled && status == SubscriptionStatus.PAUSED) {
                    OutlinedButton(
                        onClick = { onManageAutoPay(AutoPayManageAction.RESUME, false) },
                        enabled = !isBusy,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.PlayCircleOutline, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Resume", color = Color.White, style = MaterialTheme.typography.labelMedium)
                    }
                }

                OutlinedButton(
                    onClick = { onManageAutoPay(AutoPayManageAction.SYNC, false) },
                    enabled = !isBusy,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Sync status", tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }

            if (subscription.autoPayEnabled && status != SubscriptionStatus.CANCELLED) {
                if (!confirmCancel) {
                    TextButton(
                        onClick = { onRequestCancelToggle(true) },
                        enabled = !isBusy,
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text(
                            text = "Cancel AutoPay Mandate",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Stop future AutoPay debits?",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { onRequestCancelToggle(false) }) {
                            Text("Keep", color = Color.White)
                        }
                        Button(
                            onClick = { onManageAutoPay(AutoPayManageAction.CANCEL, true) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error
                            ),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Confirm Cancel", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubscriptionPlanCard(
    tier: SubscriptionPlanTier,
    config: PaymentGatewayConfig,
    isSelected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalInr = config.priceForTier(tier)
    val perMonthInr = config.effectiveMonthlyPrice(tier)
    val savingsPct = config.savingsPercentForTier(tier)
    val badgeText = when {
        tier.badge != null && savingsPct > 0 && !tier.badge.contains("%") -> "${tier.badge} • -$savingsPct%"
        savingsPct > 0 -> "Save $savingsPct%"
        else -> tier.badge
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) SoftMintBadge else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onSelect)
            .minimumInteractiveComponentSize()
            .testTag("subscription_plan_${tier.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tier.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) OnMintFixed else MaterialTheme.colorScheme.onSurface
                )
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected plan",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Text(
                text = formatInr(totalInr),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = if (isSelected) OnMintFixed else MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = "${formatInr(perMonthInr)}/mo • ${tier.shortLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (!badgeText.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MintFixed
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else OnMintFixed,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            } else {
                Spacer(Modifier.height(22.dp))
            }
        }
    }
}
