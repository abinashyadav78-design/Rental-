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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DEFAULT_TEMPLATE_CURRENCY_SYMBOL
import com.example.data.model.DEFAULT_TEMPLATE_FOOTER_TEXT
import com.example.data.model.DEFAULT_TEMPLATE_GREETING_PREFIX
import com.example.data.model.DEFAULT_TEMPLATE_VARIABLES_ORDER
import com.example.data.model.DEFAULT_TEMPLATE_VARIABLE_DEFAULTS
import com.example.data.model.DEFAULT_TEMPLATE_VARIABLE_LABELS
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyConfig
import com.example.data.model.WhatsAppAutomationConfig
import com.example.data.model.WhatsAppBillingFormatter
import com.example.data.model.currentCycleMonthLabel
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.ElevatedLedgerCard
import com.example.ui.components.EmeraldHeroCard
import com.example.ui.theme.HeroGlassBorder
import com.example.ui.theme.HeroGlassFill
import com.example.ui.theme.MintFixed
import com.example.ui.theme.SoftMintBadge
import com.example.ui.theme.SoftSlateBadge
import com.example.ui.theme.WhatsAppBubbleTint
import com.example.ui.theme.WhatsAppCanvas
import com.example.ui.theme.WhatsAppGreenAccent

private data class TemplateVariableMeta(
    val key: String,
    val placeholderToken: String,
    val description: String,
    val isCurrencyField: Boolean = false
)

private val TEMPLATE_VARIABLE_CATALOG: List<TemplateVariableMeta> = listOf(
    TemplateVariableMeta("tenant_name", "{{Tenant_Name}}", "Tenant full name from flat record"),
    TemplateVariableMeta("billing_month", "{{Billing_Month}}", "Active rent billing cycle month"),
    TemplateVariableMeta("property_name", "{{Property_Name}}", "Building & unit label (Flat/Shop)"),
    TemplateVariableMeta("rent", "{{Rent}}", "Monthly base rent amount", isCurrencyField = true),
    TemplateVariableMeta("electricity", "{{Electricity}}", "Electricity meter bill charge", isCurrencyField = true),
    TemplateVariableMeta("maintenance", "{{Maintenance}}", "Water + common current maintenance", isCurrencyField = true),
    TemplateVariableMeta("previous_balance", "{{Previous_Balance}}", "Carried-forward unpaid dues", isCurrencyField = true),
    TemplateVariableMeta("total_amount", "{{Total_Amount}}", "Total payable bill amount", isCurrencyField = true),
    TemplateVariableMeta("due_date", "{{Due_Date}}", "Payment due date for the billing cycle")
)

private val TEMPLATE_VARIABLE_META_BY_KEY = TEMPLATE_VARIABLE_CATALOG.associateBy { it.key }

/**
 * Dedicated WhatsApp Message Template Variables Configuration screen inside the
 * WHATSAPP AUTOMATION dashboard. Saves dynamic variable ordering, display labels,
 * default fallback values, currency symbol, greeting, and footer directly to Firestore
 * so Cloud Functions never need hardcoded message variables.
 */
@Composable
fun WhatsAppTemplateConfigScreen(
    config: WhatsAppAutomationConfig,
    sampleFlat: FlatUnit?,
    sampleProperty: PropertyConfig,
    billingMonth: String,
    onSaveConfig: (WhatsAppAutomationConfig) -> Unit,
    onNavigateBack: () -> Unit
) {
    BackHandler(onBack = onNavigateBack)

    val initialOrderedAllKeys = remember(config.templateVariablesOrder) {
        val active = config.effectiveTemplateVariablesOrder
        val remaining = DEFAULT_TEMPLATE_VARIABLES_ORDER.filterNot { it in active }
        active + remaining
    }

    var allOrderedKeys by remember(config) { mutableStateOf(initialOrderedAllKeys) }
    var enabledKeys by remember(config) { mutableStateOf(config.effectiveTemplateVariablesOrder.toSet()) }
    var labelsMap by remember(config) {
        mutableStateOf(
            DEFAULT_TEMPLATE_VARIABLE_LABELS.keys.associateWith { key -> config.effectiveLabelFor(key) }
        )
    }
    var defaultsMap by remember(config) {
        mutableStateOf(
            DEFAULT_TEMPLATE_VARIABLE_DEFAULTS.keys.associateWith { key -> config.effectiveDefaultFor(key) }
        )
    }
    var currencySymbol by remember(config) { mutableStateOf(config.effectiveCurrencySymbol) }
    var greetingPrefix by remember(config) { mutableStateOf(config.effectiveGreetingPrefix) }
    var footerText by remember(config) { mutableStateOf(config.effectiveFooterText) }

    val activeOrderedKeys = remember(allOrderedKeys, enabledKeys) {
        allOrderedKeys.filter { it in enabledKeys }.ifEmpty { listOf("tenant_name") }
    }

    val draftConfig = remember(
        config,
        activeOrderedKeys,
        labelsMap,
        defaultsMap,
        currencySymbol,
        greetingPrefix,
        footerText
    ) {
        config.copy(
            templateVariablesOrder = activeOrderedKeys,
            templateVariableLabels = labelsMap,
            templateVariableDefaults = defaultsMap,
            templateCurrencySymbol = currencySymbol.trimStart().ifBlank { DEFAULT_TEMPLATE_CURRENCY_SYMBOL },
            templateGreetingPrefix = greetingPrefix.trim().ifBlank { DEFAULT_TEMPLATE_GREETING_PREFIX },
            templateFooterText = footerText.trim().ifBlank { DEFAULT_TEMPLATE_FOOTER_TEXT }
        )
    }

    val previewFlat = remember(sampleFlat) {
        sampleFlat ?: FlatUnit(
            id = "sample_preview",
            flatNumber = "101",
            tenantName = "Aarav Sharma",
            status = FlatStatus.PENDING.name,
            monthlyRent = 15000L,
            electricityBillAmount = 1450L,
            waterBillAmount = 500L,
            commonElectricityAmount = 300L,
            pendingAmount = 17250L,
            nextDueLabel = "Due 5th"
        )
    }

    val previewCycle = billingMonth.ifBlank { sampleProperty.cycleMonth.ifBlank { currentCycleMonthLabel() } }
    val livePreviewBody = remember(previewFlat, sampleProperty, previewCycle, draftConfig) {
        WhatsAppBillingFormatter.buildOfficialWhatsAppBillMessage(
            flat = previewFlat,
            property = sampleProperty,
            billingMonth = previewCycle,
            config = draftConfig
        )
    }

    AtmosphericBackdrop(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .testTag("whatsapp_template_config_screen"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "tpl_hero") {
                    EmeraldHeroCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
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
                                        color = HeroGlassFill,
                                        border = BorderStroke(1.dp, HeroGlassBorder),
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .clickable(onClick = onNavigateBack)
                                            .testTag("template_config_back_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                                contentDescription = "Back to WhatsApp Automation",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Column {
                                        Text(
                                            text = "TEMPLATE VARIABLES",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White
                                        )
                                        Text(
                                            text = "Dynamic Firestore config • No Cloud Function edits needed",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MintFixed
                                        )
                                    }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = HeroGlassFill,
                                    border = BorderStroke(1.dp, HeroGlassBorder),
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            allOrderedKeys = DEFAULT_TEMPLATE_VARIABLES_ORDER
                                            enabledKeys = DEFAULT_TEMPLATE_VARIABLES_ORDER.toSet()
                                            labelsMap = DEFAULT_TEMPLATE_VARIABLE_LABELS
                                            defaultsMap = DEFAULT_TEMPLATE_VARIABLE_DEFAULTS
                                            currencySymbol = DEFAULT_TEMPLATE_CURRENCY_SYMBOL
                                            greetingPrefix = DEFAULT_TEMPLATE_GREETING_PREFIX
                                            footerText = DEFAULT_TEMPLATE_FOOTER_TEXT
                                        }
                                        .testTag("template_config_reset_icon_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.RestartAlt,
                                            contentDescription = "Reset template defaults",
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "Configure default fallback values, display labels, and Meta parameter order ({{1}}–{{${activeOrderedKeys.size}}}) for template \"${config.billTemplateName}\".",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                }

                // Live WhatsApp Bubble Preview
                item(key = "tpl_live_preview") {
                    ElevatedLedgerCard(
                        accentColor = WhatsAppGreenAccent,
                        modifier = Modifier.fillMaxWidth()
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
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = WhatsAppGreenAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Live WhatsApp Preview (${previewFlat.tenantName})",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(WhatsAppCanvas, RoundedCornerShape(14.dp))
                                    .padding(12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = WhatsAppBubbleTint,
                                    border = BorderStroke(1.dp, WhatsAppGreenAccent.copy(alpha = 0.25f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PictureAsPdf,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "RentBill_${previewFlat.flatNumber}.pdf",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                                            )
                                        }
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        Text(
                                            text = livePreviewBody,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.testTag("template_config_live_preview_text")
                                        )
                                    }
                                }
                            }

                            Text(
                                text = "Meta Cloud API Body Parameter Mapping",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                activeOrderedKeys.forEachIndexed { idx, key ->
                                    val label = labelsMap[key].orEmpty().ifBlank {
                                        DEFAULT_TEMPLATE_VARIABLE_LABELS[key] ?: key
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = SoftMintBadge
                                    ) {
                                        Text(
                                            text = "{{${idx + 1}}} $label",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Section Title for Individual Variable Cards
                item(key = "tpl_vars_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "Message Template Variables (${activeOrderedKeys.size}/${allOrderedKeys.size} Active)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Edit default fallback values, display labels, or reorder Meta {{n}} placeholders",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }

                itemsIndexed(
                    items = allOrderedKeys,
                    key = { _, varKey -> "tpl_var_$varKey" }
                ) { index, varKey ->
                    val meta = TEMPLATE_VARIABLE_META_BY_KEY[varKey] ?: return@itemsIndexed
                    val isEnabled = varKey in enabledKeys
                    val activePosition = if (isEnabled) activeOrderedKeys.indexOf(varKey) + 1 else null
                    val currentLabel = labelsMap[varKey] ?: DEFAULT_TEMPLATE_VARIABLE_LABELS[varKey].orEmpty()
                    val currentDefault = defaultsMap[varKey] ?: DEFAULT_TEMPLATE_VARIABLE_DEFAULTS[varKey].orEmpty()

                    ElevatedLedgerCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("template_variable_card_$varKey")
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
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isEnabled) SoftMintBadge else SoftSlateBadge
                                    ) {
                                        Text(
                                            text = if (activePosition != null) "{{$activePosition}}" else "OFF",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = if (isEnabled) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = meta.placeholderToken,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = meta.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            if (index > 0) {
                                                val mutable = allOrderedKeys.toMutableList()
                                                val item = mutable.removeAt(index)
                                                mutable.add(index - 1, item)
                                                allOrderedKeys = mutable
                                            }
                                        },
                                        enabled = index > 0,
                                        modifier = Modifier.testTag("move_up_var_$varKey")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ArrowUpward,
                                            contentDescription = "Move ${meta.placeholderToken} up",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            if (index < allOrderedKeys.lastIndex) {
                                                val mutable = allOrderedKeys.toMutableList()
                                                val item = mutable.removeAt(index)
                                                mutable.add(index + 1, item)
                                                allOrderedKeys = mutable
                                            }
                                        },
                                        enabled = index < allOrderedKeys.lastIndex,
                                        modifier = Modifier.testTag("move_down_var_$varKey")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ArrowDownward,
                                            contentDescription = "Move ${meta.placeholderToken} down",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Switch(
                                        checked = isEnabled,
                                        onCheckedChange = { checked ->
                                            if (checked) {
                                                enabledKeys = enabledKeys + varKey
                                            } else if (enabledKeys.size > 1) {
                                                enabledKeys = enabledKeys - varKey
                                            }
                                        },
                                        modifier = Modifier.testTag("toggle_var_$varKey")
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = currentLabel,
                                    onValueChange = { updated ->
                                        labelsMap = labelsMap + (varKey to updated.take(40))
                                    },
                                    label = { Text("Display Label") },
                                    singleLine = true,
                                    enabled = isEnabled,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("var_label_input_$varKey")
                                )
                                OutlinedTextField(
                                    value = currentDefault,
                                    onValueChange = { updated ->
                                        defaultsMap = defaultsMap + (varKey to updated.take(60))
                                    },
                                    label = { Text(if (meta.isCurrencyField) "Default Amt" else "Default Value") },
                                    singleLine = true,
                                    enabled = isEnabled,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("var_default_input_$varKey")
                                )
                            }
                        }
                    }
                }

                // Message Framing & Currency Card
                item(key = "tpl_framing_card") {
                    ElevatedLedgerCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Formatting, Currency & Footer",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = currencySymbol,
                                    onValueChange = { currencySymbol = it.take(8) },
                                    label = { Text("Currency") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .width(104.dp)
                                        .testTag("template_currency_input")
                                )
                                OutlinedTextField(
                                    value = greetingPrefix,
                                    onValueChange = { greetingPrefix = it.take(40) },
                                    label = { Text("Greeting Prefix") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("template_greeting_input")
                                )
                            }
                            OutlinedTextField(
                                value = footerText,
                                onValueChange = { footerText = it.take(300) },
                                label = { Text("Message Footer Text") },
                                minLines = 3,
                                maxLines = 5,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("template_footer_input")
                            )
                        }
                    }
                }

                // Save & Reset Buttons
                item(key = "tpl_save_actions") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                allOrderedKeys = DEFAULT_TEMPLATE_VARIABLES_ORDER
                                enabledKeys = DEFAULT_TEMPLATE_VARIABLES_ORDER.toSet()
                                labelsMap = DEFAULT_TEMPLATE_VARIABLE_LABELS
                                defaultsMap = DEFAULT_TEMPLATE_VARIABLE_DEFAULTS
                                currencySymbol = DEFAULT_TEMPLATE_CURRENCY_SYMBOL
                                greetingPrefix = DEFAULT_TEMPLATE_GREETING_PREFIX
                                footerText = DEFAULT_TEMPLATE_FOOTER_TEXT
                            },
                            modifier = Modifier
                                .weight(0.9f)
                                .height(50.dp)
                                .testTag("reset_template_variables_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Reset")
                        }
                        Button(
                            onClick = {
                                onSaveConfig(draftConfig)
                                onNavigateBack()
                            },
                            modifier = Modifier
                                .weight(1.4f)
                                .height(50.dp)
                                .testTag("save_template_variables_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save Template Variables", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}
