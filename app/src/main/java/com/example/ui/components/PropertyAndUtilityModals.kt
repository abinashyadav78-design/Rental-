package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CrisisAlert
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Domain
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WorkspacePremium
import com.example.data.model.SubscriptionRecord
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.runtime.rememberCoroutineScope
import com.example.data.IndiaElectricityCatalog
import com.example.data.RentLedgerRepository
import com.example.data.model.AccountVaultSummary
import com.example.data.model.CommonBillTargetScope
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.data.model.PastTenantRecord
import com.example.data.model.PropertyConfig
import com.example.data.model.PropertyUnitType
import com.example.data.model.UnitCategory
import com.example.data.model.UserAccountProfile
import com.example.notifications.RentDueCalculator
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.example.ui.theme.MintFixed
import com.example.ui.theme.OnMintFixed
import com.example.ui.theme.OnPeachTertiaryFixed
import com.example.ui.theme.OnSoftLavenderBadge
import com.example.ui.theme.PeachTertiaryFixed
import com.example.ui.theme.SoftLavenderBadge
import com.example.ui.theme.WhatsAppGreenAccent
import com.example.util.PlatformActions
import com.example.util.RentBillPdfGenerator
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TsspdclBreakdownSheet(
    flat: FlatUnit,
    thresholdUnits: Long,
    slabAlertEnabled: Boolean,
    onToggleSlabAlert: (Boolean) -> Unit,
    onSaveMeter: (prevReading: Long, currReading: Long, waterBill: Long, addToPending: Boolean) -> Unit,
    onDismiss: () -> Unit,
    property: PropertyConfig = PropertyConfig(),
    onChangeBoardClick: () -> Unit = {},
    onToggleElectricityPaid: ((Boolean) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var prevText by remember(flat.id) { mutableStateOf(flat.prevMeterReading.toString()) }
    var currText by remember(flat.id) { mutableStateOf(flat.currMeterReading.toString()) }
    var waterText by remember(flat.id) { mutableStateOf(flat.waterBillAmount.toString()) }
    var addToPending by remember { mutableStateOf(false) }

    val discom = remember(property.electricityBoardId, property.electricityState, property.address, property.name) {
        IndiaElectricityCatalog.resolveForProperty(property)
    }
    val prevVal = prevText.toLongOrNull() ?: flat.prevMeterReading
    val currVal = (currText.toLongOrNull() ?: flat.currMeterReading).coerceAtLeast(prevVal)
    val waterVal = waterText.toLongOrNull() ?: flat.waterBillAmount
    val units = (currVal - prevVal).coerceAtLeast(0L)
    val breakdown = remember(discom.id, units, flat.unitCategory) {
        IndiaElectricityCatalog.calculateBill(discom, units, flat.unitCategoryEnum)
    }
    val computedElec = breakdown.totalBill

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
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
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
                            text = "${discom.shortName} Meter & Tariff",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber} • ${discom.consumerIdLabel}: ${flat.uscNumber.ifBlank { "Unassigned" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            // State / Place Electricity Board Banner
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MintFixed.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "${discom.shortName} • ${discom.stateName}",
                                style = MaterialTheme.typography.labelLarge,
                                color = OnMintFixed
                            )
                            Text(
                                text = discom.fullName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onChangeBoardClick,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("meter_sheet_change_board_button")
                    ) {
                        Text("Change", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    InfoPairRow("Consumer Name:", flat.tenantName.ifBlank { "Vacant Unit" })
                    InfoPairRow("${discom.consumerIdLabel}:", flat.uscNumber.ifBlank { "Not Set" })
                    InfoPairRow("State / Board:", "${discom.stateName} (${discom.shortName})")
                    InfoPairRow("Category / Tariff:", breakdown.tariffCategoryLabel)
                    if (flat.electricityPaymentDetail.isNotBlank()) {
                        InfoPairRow("DISCOM Sync:", flat.electricityPaymentDetail)
                    }
                    if (onToggleElectricityPaid != null) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Electricity Bill Status",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (flat.electricityBillPaid) "Paid (confirmed via DISCOM / owner)"
                                    else "Unpaid — waiting for payment confirmation",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (flat.electricityBillPaid) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.error
                                )
                            }
                            Switch(
                                checked = flat.electricityBillPaid,
                                onCheckedChange = { paid -> onToggleElectricityPaid(paid) },
                                modifier = Modifier.testTag("meter_sheet_elec_paid_switch")
                            )
                        }
                    }
                }
            }

            // Editable meter readings & water charge
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "EDIT METER READINGS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Surface(
                            shape = CircleShape,
                            color = if (units > thresholdUnits) MaterialTheme.colorScheme.errorContainer else MintFixed
                        ) {
                            Text(
                                text = "$units Units Consumed",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (units > thresholdUnits) MaterialTheme.colorScheme.onErrorContainer else OnMintFixed,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = prevText,
                            onValueChange = { prevText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Prev Rdg") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = currText,
                            onValueChange = { currText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Present Rdg") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f).testTag("meter_present_input")
                        )
                        OutlinedTextField(
                            value = waterText,
                            onValueChange = { waterText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Water ₹") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(0.9f)
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${discom.shortName.uppercase()} (${discom.stateName.uppercase()}) SLAB ESTIMATE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    InfoPairRow("Energy Charges ($units U):", formatInr(breakdown.energyCharges))
                    InfoPairRow("Fixed, Demand & Duty:", formatInr(breakdown.fixedAndDuty))
                    InfoPairRow("Water Charges:", formatInr(waterVal))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Net Electricity Bill:",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = formatInr(computedElec),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { addToPending = !addToPending },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Add Utility Delta to Pending Dues", style = MaterialTheme.typography.labelMedium)
                            Text("Automatically updates Flat ${flat.flatNumber} unsettled balance", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                        }
                        Checkbox(checked = addToPending, onCheckedChange = { addToPending = it })
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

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
                            Icon(Icons.Rounded.CrisisAlert, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Column {
                                Text("Slab Threshold Alert (>$thresholdUnits U)", style = MaterialTheme.typography.labelMedium)
                                Text("Append high usage warning to WhatsApp bills", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                            }
                        }
                        Checkbox(checked = slabAlertEnabled, onCheckedChange = onToggleSlabAlert)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        onSaveMeter(prevVal, currVal, waterVal, addToPending)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1.3f).height(48.dp).testTag("save_meter_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Meter & Tariff")
                }
            }
        }
    }
}

@Composable
private fun InfoPairRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
        Text(value, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PropertySwitcherSheet(
    properties: List<PropertyConfig>,
    activeProperty: PropertyConfig,
    onSelectProperty: (String) -> Unit,
    onCreateProperty: (String, String, String, Long, Long, String, PropertyUnitType) -> Unit,
    onUpdatePropertyDetails: (String, String, String, String, Long, Long, Long, String, PropertyUnitType) -> Unit,
    onDismiss: () -> Unit,
    onDeleteProperty: (PropertyConfig) -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var mode by remember { mutableStateOf("list") } // "list", "create", "edit"
    var propertyPendingDelete by remember { mutableStateOf<PropertyConfig?>(null) }

    var name by remember(activeProperty.id, mode) {
        mutableStateOf(
            if (mode == "edit") activeProperty.name.takeIf { it != "My Property" } ?: ""
            else ""
        )
    }
    var subTitle by remember(activeProperty.id, mode) {
        mutableStateOf(
            if (mode == "edit") activeProperty.subTitle.takeIf { it != "Primary Building" } ?: ""
            else ""
        )
    }
    var address by remember(activeProperty.id, mode) {
        mutableStateOf(
            if (mode == "edit") activeProperty.address.takeIf { it != "Tap to configure property & targets" } ?: ""
            else ""
        )
    }
    var budgetText by remember(activeProperty.id, mode) {
        mutableStateOf(
            if (mode == "edit") activeProperty.monthlyBudget.takeIf { it > 0L }?.toString() ?: ""
            else ""
        )
    }
    var targetText by remember(activeProperty.id, mode) {
        mutableStateOf(
            if (mode == "edit") activeProperty.rentTarget.takeIf { it > 0L }?.toString() ?: ""
            else ""
        )
    }
    var thresholdText by remember(activeProperty.id, mode) {
        mutableStateOf(if (mode == "edit") activeProperty.unitAlertThreshold.toString() else "250")
    }
    var upiId by remember(activeProperty.id, mode) {
        mutableStateOf(if (mode == "edit") activeProperty.upiId else "")
    }
    var propertyUnitType by remember(activeProperty.id, mode) {
        mutableStateOf(if (mode == "edit") activeProperty.propertyUnitTypeEnum else PropertyUnitType.BOTH)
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when (mode) {
                        "edit" -> "Edit Property Settings"
                        "create" -> "Add New Property"
                        else -> "Select Apartment Property"
                    },
                    style = MaterialTheme.typography.titleLarge
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            if (mode == "list") {
                properties.forEach { prop ->
                    val isSelected = prop.id == activeProperty.id
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) MintFixed.copy(alpha = 0.4f) else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onSelectProperty(prop.id)
                                onDismiss()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_estate_ledger_logo),
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(34.dp)
                                )
                                Column {
                                    Text(prop.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${prop.propertyUnitTypeEnum.shortLabel} • Target ${formatInr(prop.rentTarget)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(
                                    onClick = { propertyPendingDelete = prop },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("delete_property_${prop.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete ${prop.name}",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }

                propertyPendingDelete?.let { targetProp ->
                    AlertDialog(
                        onDismissRequest = { propertyPendingDelete = null },
                        modifier = Modifier.testTag("confirm_delete_property_dialog"),
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        title = { Text("Delete ${targetProp.name}?") },
                        text = {
                            val extraNote = if (properties.size <= 1) {
                                "\n\nSince this is your only property, a fresh blank property ledger will be created automatically."
                            } else {
                                ""
                            }
                            Text(
                                "This will permanently delete ${targetProp.name} along with all its flats, shops, expenses, cash flow entries, and maintenance records.$extraNote"
                            )
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    propertyPendingDelete = null
                                    onDeleteProperty(targetProp)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ),
                                modifier = Modifier.testTag("confirm_delete_property_button")
                            ) {
                                Text("Delete Property")
                            }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = { propertyPendingDelete = null },
                                modifier = Modifier.testTag("cancel_delete_property_button")
                            ) {
                                Text("Cancel")
                            }
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { mode = "edit" },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Edit Active")
                    }
                    Button(
                        onClick = { mode = "create" },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Property")
                    }
                }
            } else {
                // Property Unit Type Selector: Only Residential, Only Commercial, or Both
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Property Category",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("property_unit_type_selector"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val options = listOf(
                            Triple(
                                PropertyUnitType.RESIDENTIAL_ONLY,
                                "Only Residential",
                                Icons.Rounded.Apartment
                            ),
                            Triple(
                                PropertyUnitType.COMMERCIAL_ONLY,
                                "Only Commercial",
                                Icons.Rounded.Storefront
                            ),
                            Triple(
                                PropertyUnitType.BOTH,
                                "Both",
                                Icons.Rounded.Domain
                            )
                        )
                        options.forEach { (typeOption, optionLabel, iconVec) ->
                            val selected = propertyUnitType == typeOption
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                border = if (selected) {
                                    null
                                } else {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 60.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { propertyUnitType = typeOption }
                                    .testTag("property_type_${typeOption.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = iconVec,
                                        contentDescription = optionLabel,
                                        tint = if (selected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = optionLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = when (propertyUnitType) {
                            PropertyUnitType.RESIDENTIAL_ONLY -> "Tenants & Bills will show only the Residential tab."
                            PropertyUnitType.COMMERCIAL_ONLY -> "Tenants & Bills will show only the Commercial tab."
                            PropertyUnitType.BOTH -> "Tenants & Bills will show both Residential and Commercial tabs."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Property Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = subTitle,
                    onValueChange = { subTitle = it },
                    label = { Text("Short Wing / Building Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Locality & City") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = budgetText,
                        onValueChange = { budgetText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Budget ₹") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = { targetText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Rent Target ₹") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (mode == "edit") {
                        OutlinedTextField(
                            value = thresholdText,
                            onValueChange = { thresholdText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Unit Cap (U)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                    OutlinedTextField(
                        value = upiId,
                        onValueChange = { upiId = it },
                        label = { Text("Collection UPI ID or Razorpay Link") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { mode = "list" },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Back")
                    }
                    Button(
                        onClick = {
                            val b = budgetText.toLongOrNull() ?: 0L
                            val t = targetText.toLongOrNull() ?: 0L
                            val th = (thresholdText.toLongOrNull() ?: 250L).coerceAtLeast(1L)
                            if (mode == "edit") {
                                onUpdatePropertyDetails(
                                    activeProperty.id,
                                    name,
                                    subTitle,
                                    address,
                                    b,
                                    t,
                                    th,
                                    upiId,
                                    propertyUnitType
                                )
                            } else {
                                onCreateProperty(
                                    name,
                                    subTitle.ifBlank { name },
                                    address,
                                    b,
                                    t,
                                    upiId,
                                    propertyUnitType
                                )
                            }
                            onDismiss()
                        },
                        enabled = name.isNotBlank(),
                        modifier = Modifier.weight(1.2f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(if (mode == "edit") "Save Settings" else "Create Property")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PastTenantsSheet(
    flatNumberFilter: String?,
    records: List<PastTenantRecord>,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showAll by remember(flatNumberFilter) { mutableStateOf(flatNumberFilter == null) }
    val filtered = remember(records, flatNumberFilter, showAll) {
        if (showAll || flatNumberFilter.isNullOrBlank()) records
        else records.filter { it.flatNumber.equals(flatNumberFilter, ignoreCase = true) }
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Past Tenants & NOC Archive", style = MaterialTheme.typography.titleLarge)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            if (!flatNumberFilter.isNullOrBlank()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = if (!showAll) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.clip(CircleShape).clickable { showAll = false }
                    ) {
                        Text(
                            text = "Flat $flatNumberFilter",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (!showAll) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (showAll) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.clip(CircleShape).clickable { showAll = true }
                    ) {
                        Text(
                            text = "All Property (${records.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (showAll) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No vacated tenant records archived yet. Whenever you vacate a tenant with NOC archival enabled, their deposit settlement is stored here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                filtered.forEach { rec ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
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
                                    text = "${rec.tenantName} • Flat ${rec.flatNumber}",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Surface(shape = CircleShape, color = MintFixed) {
                                    Text(
                                        text = if (rec.nocIssued) "NOC Issued" else "Settled",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = OnMintFixed,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            InfoPairRow("Vacated On:", rec.vacatedDateLabel)
                            InfoPairRow("Deposit Held / Refunded:", "${formatInr(rec.depositHeld)} → ${formatInr(rec.netRefund)}")
                            if (rec.pendingDeducted > 0L) {
                                InfoPairRow("Dues Deducted:", formatInr(rec.pendingDeducted))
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
fun NewCycleSheet(
    currentCycle: String,
    occupiedCount: Int,
    onGenerateCycle: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val suggestions = remember(currentCycle) {
        val fmt = SimpleDateFormat("MMM yyyy", Locale.ENGLISH)
        val cal = Calendar.getInstance()
        (0..4).map { offset ->
            val c = (cal.clone() as Calendar).apply { add(Calendar.MONTH, offset) }
            fmt.format(c.time)
        }.filter { it != currentCycle }
    }
    var nextCycle by remember(currentCycle) { mutableStateOf(suggestions.firstOrNull() ?: currentCycle) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Start New Billing Cycle", style = MaterialTheme.typography.titleLarge)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            Text(
                text = "Generate monthly rent + electricity + water bills for all $occupiedCount occupied flats, apply any advance credits automatically, and reset the WhatsApp dispatch queue.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                suggestions.forEach { m ->
                    val selected = m == nextCycle
                    Surface(
                        shape = CircleShape,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.clip(CircleShape).clickable { nextCycle = m }
                    ) {
                        Text(
                            text = m,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = nextCycle,
                onValueChange = { nextCycle = it },
                label = { Text("New Cycle Label (e.g. Dec 2026)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    onGenerateCycle(nextCycle)
                    onDismiss()
                },
                enabled = nextCycle.isNotBlank() && occupiedCount > 0,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Generate Bills for $occupiedCount Flats")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DispatchReceiptSheet(
    flat: FlatUnit,
    property: PropertyConfig,
    onSendPdfViaWhatsApp: (File) -> Unit,
    onOpenPdf: (File) -> Unit,
    onSharePdf: (File) -> Unit,
    onCollectRent: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var generatedPdfFile by remember(flat.id, property.cycleMonth) { mutableStateOf<File?>(null) }
    var isGeneratingPdf by remember(flat.id, property.cycleMonth) { mutableStateOf(true) }
    var pdfGenerationFailed by remember(flat.id, property.cycleMonth) { mutableStateOf(false) }

    LaunchedEffect(
        flat.id,
        flat.monthlyRent,
        flat.pendingAmount,
        flat.status,
        flat.waterBillAmount,
        flat.commonElectricityAmount,
        flat.electricityBillAmount,
        property.cycleMonth
    ) {
        isGeneratingPdf = true
        pdfGenerationFailed = false
        val file = withContext(Dispatchers.IO) {
            RentBillPdfGenerator.generateReceiptPdf(
                context = context,
                property = property,
                flat = flat
            )
        }
        generatedPdfFile = file
        isGeneratingPdf = false
        pdfGenerationFailed = file == null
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Receipt PDF • ${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber}",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${flat.tenantName.ifBlank { "Resident" }} • ${flat.effectiveWhatsAppNumberRaw.ifBlank { "No phone" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            // Converted PDF status card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (pdfGenerationFailed) {
                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                } else {
                    MintFixed.copy(alpha = 0.45f)
                },
                border = BorderStroke(
                    1.dp,
                    if (pdfGenerationFailed) {
                        MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                    } else {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("receipt_pdf_status_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (pdfGenerationFailed) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isGeneratingPdf) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.PictureAsPdf,
                                contentDescription = "Receipt PDF",
                                tint = if (pdfGenerationFailed) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onPrimary
                                },
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                isGeneratingPdf -> "Converting receipt to PDF..."
                                pdfGenerationFailed -> "Could not create PDF"
                                else -> "Receipt PDF Ready"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val pdfFile = generatedPdfFile
                        val subtitleText = when {
                            isGeneratingPdf -> "Preparing itemized receipt for ${property.cycleMonth}"
                            pdfFile != null -> {
                                val kb = (pdfFile.length() / 1024L).coerceAtLeast(1L)
                                "${pdfFile.name} • ${kb} KB"
                            }
                            else -> "Please close and tap Receipt again to retry."
                        }
                        Text(
                            text = subtitleText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Receipt breakdown preview
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val activeDiscom = remember(property.electricityBoardId, property.electricityState, property.address, property.name) {
                        IndiaElectricityCatalog.resolveForProperty(property)
                    }
                    val dueDateLabel = remember(flat.nextDueLabel, property.cycleMonth) {
                        PlatformActions.resolveBillDueDateText(flat, property.cycleMonth)
                    }
                    InfoPairRow("Cycle Month:", property.cycleMonth)
                    InfoPairRow("Due Date:", dueDateLabel)
                    InfoPairRow(
                        "Payment Status:",
                        if (flat.isRentSettled) "Paid / Settled" else "Pending Due"
                    )
                    InfoPairRow("Monthly Rent:", formatInr(flat.monthlyRent))
                    if (flat.effectiveCommonElectricityForBill > 0L) {
                        InfoPairRow("Common Current Bill:", formatInr(flat.effectiveCommonElectricityForBill))
                    }
                    if (flat.waterBillAmount > 0L) {
                        InfoPairRow("Water Charges:", formatInr(flat.waterBillAmount))
                    }
                    if (flat.electricityBillAmount > 0L) {
                        InfoPairRow(
                            "Electricity (${activeDiscom.shortName}):",
                            formatInr(flat.electricityBillAmount)
                        )
                    }
                    if (flat.uscNumber.isNotBlank()) {
                        InfoPairRow("${activeDiscom.consumerIdLabel}:", flat.uscNumber)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    InfoPairRow("Total Cycle Bill:", formatInr(flat.totalPayableBill))
                    InfoPairRow(
                        "Current Balance Due:",
                        if (flat.isRentSettled) formatInr(0L) else formatInr(flat.effectivePendingAmount.takeIf { it > 0L } ?: flat.totalPayableBill)
                    )
                }
            }

            // Primary action: Send converted PDF on WhatsApp
            Button(
                onClick = {
                    val pdf = generatedPdfFile ?: return@Button
                    onSendPdfViaWhatsApp(pdf)
                    onDismiss()
                },
                enabled = !isGeneratingPdf && generatedPdfFile != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .height(50.dp)
                    .testTag("receipt_send_whatsapp_pdf_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = WhatsAppGreenAccent,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Send Receipt PDF on WhatsApp",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
            }

            // Secondary actions: Open PDF & Share PDF
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val pdf = generatedPdfFile ?: return@OutlinedButton
                        onOpenPdf(pdf)
                    },
                    enabled = !isGeneratingPdf && generatedPdfFile != null,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .height(46.dp)
                        .testTag("receipt_open_pdf_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Open PDF")
                }
                OutlinedButton(
                    onClick = {
                        val pdf = generatedPdfFile ?: return@OutlinedButton
                        onSharePdf(pdf)
                    },
                    enabled = !isGeneratingPdf && generatedPdfFile != null,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .height(46.dp)
                        .testTag("receipt_share_pdf_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Share PDF")
                }
            }

            if (flat.pendingAmount > 0L) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onCollectRent()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .height(46.dp)
                        .testTag("receipt_record_settlement_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Record Rent Settlement")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsSheet(
    flats: List<FlatUnit>,
    thresholdUnits: Long,
    onDismiss: () -> Unit,
    onActionFlat: (FlatUnit) -> Unit,
    hasNotificationPermission: Boolean = true,
    onRequestNotificationPermission: () -> Unit = {},
    onRunReminderCheckNow: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val alerts = remember(flats, thresholdUnits) {
        flats.filter { flat ->
            flat.flatStatusEnum != FlatStatus.VACANT &&
                (flat.unitsConsumed > thresholdUnits ||
                    flat.pendingAmount > 0L ||
                    RentDueCalculator.daysUntilDue(flat) == 3)
        }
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Property Alerts", style = MaterialTheme.typography.titleLarge)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            if (!hasNotificationPermission) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Enable device notifications to receive instant UPI payment & 3-day rent due alerts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = onRequestNotificationPermission) {
                            Text("Enable")
                        }
                    }
                }
            }

            if (alerts.isEmpty()) {
                Text(
                    text = "No 3-day rent due reminders, overdue rents, or >${thresholdUnits}U power slab alerts right now.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            } else {
                alerts.forEach { flat ->
                    val daysUntil = remember(flat) { RentDueCalculator.daysUntilDue(flat) }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onDismiss()
                                onActionFlat(flat)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (daysUntil == 3) Icons.Rounded.NotificationsActive else Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = when {
                                    flat.unitsConsumed > thresholdUnits -> MaterialTheme.colorScheme.error
                                    daysUntil == 3 -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.tertiaryContainer
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber} • ${flat.tenantName}",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                val msg = buildString {
                                    if (daysUntil == 3) {
                                        append("Rent ${formatInr(flat.monthlyRent)} due in 3 days (${flat.nextDueLabel})")
                                    }
                                    if (flat.pendingAmount > 0L) {
                                        if (isNotEmpty()) append(" • ")
                                        append("Pending ${formatInr(flat.pendingAmount)} (${flat.dueLabel})")
                                    }
                                    if (flat.unitsConsumed > thresholdUnits) {
                                        if (isNotEmpty()) append(" • ")
                                        append("${flat.unitsConsumed}U Slab Surge")
                                    }
                                }
                                Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onRunReminderCheckNow,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(8.dp))
                Text("Run 3-Day Due Check Now", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSheet(
    userEmail: String?,
    userName: String?,
    onResetAllData: () -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit,
    userProfile: UserAccountProfile? = null,
    authCreationTimestampMillis: Long? = null,
    vaultSummary: AccountVaultSummary = AccountVaultSummary(),
    @Suppress("UNUSED_PARAMETER") activeSubscription: SubscriptionRecord? = null,
    @Suppress("UNUSED_PARAMETER") onOpenSubscription: () -> Unit = {},
    onOpenWebsitePreview: () -> Unit = {},
    onOpenVideoTour: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var confirmReset by remember { mutableStateOf(false) }

    val registeredMillis = remember(userProfile, authCreationTimestampMillis) {
        val fromProfile = userProfile?.effectiveRegisteredAtMillis ?: 0L
        when {
            fromProfile > 0L -> fromProfile
            authCreationTimestampMillis != null && authCreationTimestampMillis > 0L -> authCreationTimestampMillis
            else -> 0L
        }
    }
    val registeredDateLabel = remember(registeredMillis) {
        if (registeredMillis > 0L) {
            SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(registeredMillis))
        } else {
            "Today"
        }
    }
    val lastLoginMillis = userProfile?.effectiveLastLoginAtMillis ?: 0L
    val lastLoginLabel = remember(lastLoginMillis) {
        if (lastLoginMillis > 0L) {
            SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date(lastLoginMillis))
        } else {
            "Active session"
        }
    }
    val loginCount = (userProfile?.loginCount ?: 1L).coerceAtLeast(1L)
    val resolvedEmail = userProfile?.email?.ifBlank { null }
        ?: userEmail?.ifBlank { null }
        ?: "Signed in with Google"
    val resolvedName = userName?.takeIf { it.isNotBlank() }
        ?: userProfile?.displayName?.takeIf { it.isNotBlank() }
        ?: "Property Owner"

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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = resolvedName,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = resolvedEmail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MintFixed
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudDone,
                            contentDescription = "Synced to email account",
                            tint = OnMintFixed,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Cloud Synced",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = OnMintFixed
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_day_one_vault_card"),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Day-1 Cloud Account Vault",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = "Sign-in #$loginCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Registered (Day 1)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = registeredDateLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.testTag("account_registered_date_text")
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Last Login",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = lastLoginLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    Text(
                        text = "All-Time Saved Records (${vaultSummary.totalRecordsCount} total)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VaultMetricChip(
                            label = "Properties",
                            count = vaultSummary.propertiesCount,
                            modifier = Modifier.weight(1f)
                        )
                        VaultMetricChip(
                            label = "Units",
                            count = vaultSummary.unitsCount,
                            modifier = Modifier.weight(1f)
                        )
                        VaultMetricChip(
                            label = "Payments",
                            count = vaultSummary.cashFlowsCount,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VaultMetricChip(
                            label = "Expenses",
                            count = vaultSummary.expensesCount,
                            modifier = Modifier.weight(1f)
                        )
                        VaultMetricChip(
                            label = "Bills",
                            count = vaultSummary.monthlyBillsCount,
                            modifier = Modifier.weight(1f)
                        )
                        VaultMetricChip(
                            label = "Past Tenants",
                            count = vaultSummary.pastTenantsCount,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text(
                        text = "Every property, tenant, payment, expense, maintenance log, and monthly bill since Day 1 is stored under your email ID and restored automatically whenever you sign in.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = {
                    onDismiss()
                    onOpenVideoTour()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("watch_video_tour_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(Icons.Rounded.SmartDisplay, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Watch Narrated Video Tour (8 Screens)", style = MaterialTheme.typography.labelLarge)
            }

            OutlinedButton(
                onClick = {
                    onDismiss()
                    onOpenWebsitePreview()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("preview_product_website_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Preview Product Website & Case Studies", style = MaterialTheme.typography.labelLarge)
            }

            if (!confirmReset) {
                OutlinedButton(
                    onClick = { confirmReset = true },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("reset_data_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Clear All Data & Start Fresh", style = MaterialTheme.typography.labelLarge)
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.errorContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Remove all flats, tenants, expenses, and cash flows?",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { confirmReset = false },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Cancel")
                            }
                            Button(
                                onClick = {
                                    confirmReset = false
                                    onDismiss()
                                    onResetAllData()
                                },
                                modifier = Modifier.weight(1f).testTag("confirm_reset_data_button"),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                )
                            ) {
                                Text("Clear All")
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    onDismiss()
                    onSignOut()
                },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                )
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Sign Out", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun VaultMetricChip(
    label: String,
    count: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommonCurrentBillSheet(
    property: PropertyConfig,
    flats: List<FlatUnit>,
    onApplyCommonCurrentBill: (
        amountInput: Long,
        splitEqually: Boolean,
        addToPending: Boolean,
        alsoLogExpense: Boolean
    ) -> Unit,
    onDismiss: () -> Unit,
    onChangeBoardClick: () -> Unit = {},
    onApplyWithCommonMeterNo: ((Long, Boolean, Boolean, Boolean, String) -> Unit)? = null,
    onApplyWithScope: ((Long, Boolean, Boolean, Boolean, String, CommonBillTargetScope) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val discom = remember(property.electricityBoardId, property.electricityState, property.address, property.name) {
        IndiaElectricityCatalog.resolveForProperty(property)
    }
    val occupiedFlats = remember(flats) {
        flats.filter { it.flatStatusEnum != FlatStatus.VACANT }
    }
    val residentialOccupied = remember(occupiedFlats) {
        occupiedFlats.filter { it.unitCategoryEnum == UnitCategory.RESIDENTIAL }
    }
    val commercialOccupied = remember(occupiedFlats) {
        occupiedFlats.filter { it.unitCategoryEnum == UnitCategory.COMMERCIAL }
    }

    var selectedScope by remember(property.id) { mutableStateOf(property.commonBillScopeEnum) }
    val targetFlats = remember(flats, selectedScope) {
        RentLedgerRepository.filterFlatsForCommonBillScope(flats, selectedScope)
    }

    val initialSplitEqual = property.commonCurrentBillSplitEqual
    val initialInputAmount = remember(property.id, property.commonCurrentBillTotal, initialSplitEqual, flats, property.commonCurrentBillTargetScope) {
        val initialTargets = RentLedgerRepository.filterFlatsForCommonBillScope(flats, property.commonBillScopeEnum)
        if (initialSplitEqual) {
            property.commonCurrentBillTotal
        } else {
            val perFlat = initialTargets.firstOrNull { it.commonElectricityAmount > 0L }?.commonElectricityAmount
                ?: if (initialTargets.isNotEmpty() && property.commonCurrentBillTotal > 0L) {
                    property.commonCurrentBillTotal / initialTargets.size
                } else {
                    0L
                }
            perFlat
        }
    }

    var splitEqually by remember(property.id) { mutableStateOf(initialSplitEqual) }
    var commonMeterNo by remember(property.id) { mutableStateOf(property.commonMeterConsumerNo) }
    var amountText by remember(property.id) {
        mutableStateOf(initialInputAmount.takeIf { it > 0L }?.toString() ?: "")
    }
    var addToPending by remember { mutableStateOf(true) }
    var alsoLogExpense by remember { mutableStateOf(false) }

    val amountVal = amountText.toLongOrNull() ?: 0L
    val perFlatShare = remember(amountVal, targetFlats.size, splitEqually) {
        RentLedgerRepository.computeCommonCurrentPerFlat(
            amountInput = amountVal,
            occupiedCount = targetFlats.size,
            splitEqually = splitEqually
        )
    }
    val totalBilled = perFlatShare * targetFlats.size
    val hasExistingCommonBill = property.commonCurrentBillTotal > 0L ||
        targetFlats.any { it.commonElectricityAmount > 0L }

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
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(SoftLavenderBadge),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ElectricBolt,
                            contentDescription = null,
                            tint = OnSoftLavenderBadge
                        )
                    }
                    Column {
                        Text(
                            text = "Common Current Bill",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${property.name} • ${targetFlats.size} ${selectedScope.unitWordPlural}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            // Active Electricity Board Reference Strip (Manual Entry Only)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MintFixed.copy(alpha = 0.42f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("common_bill_board_badge")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${discom.shortName} • ${discom.stateName}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = OnMintFixed
                        )
                        Text(
                            text = "Manual common meter bill entry & tenant split",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    OutlinedButton(
                        onClick = onChangeBoardClick,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("common_bill_change_board_button")
                    ) {
                        Text("Change", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            // Optional Common Meter / Consumer Number Reference
            val isPrefix111138003 = com.example.notifications.DiscomSmsMatcher.isCommonBillUsc(commonMeterNo)
            OutlinedTextField(
                value = commonMeterNo,
                onValueChange = { raw ->
                    val cleaned = raw.filter { ch -> ch.isDigit() || ch == '-' || ch == ' ' }.take(20)
                    commonMeterNo = cleaned
                    if (com.example.notifications.DiscomSmsMatcher.isCommonBillUsc(cleaned)) {
                        selectedScope = CommonBillTargetScope.RESIDENTIAL
                    }
                },
                label = { Text("Common Meter / ${discom.consumerIdLabel} (e.g. 111138003...)") },
                placeholder = { Text("e.g. 111138003456") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("common_meter_consumer_input")
            )

            if (isPrefix111138003) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MintFixed.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("common_bill_111138003_residential_badge")
                ) {
                    Text(
                        text = "USC starting with 111138003 detected — included in Residential flats only.",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = OnMintFixed,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Text(
                text = "Common bills starting with 111138003 are auto-fetched from Messages and split to Residential flats only.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Tenant Category Scope Selector: All Units vs Residential Only vs Commercial Only
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Split For (Tenant Category)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val scopeOptions = listOf(
                        Triple(CommonBillTargetScope.ALL, "${occupiedFlats.size} units", "common_bill_scope_all"),
                        Triple(CommonBillTargetScope.RESIDENTIAL, "${residentialOccupied.size} flats", "common_bill_scope_residential"),
                        Triple(CommonBillTargetScope.COMMERCIAL, "${commercialOccupied.size} shops", "common_bill_scope_commercial")
                    )
                    scopeOptions.forEach { (scope, countLabel, tag) ->
                        val isSelected = selectedScope == scope
                        val shortTitle = when (scope) {
                            CommonBillTargetScope.ALL -> "All Units"
                            CommonBillTargetScope.RESIDENTIAL -> "Residential"
                            CommonBillTargetScope.COMMERCIAL -> "Commercial"
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = if (isSelected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !isPrefix111138003 || scope == CommonBillTargetScope.RESIDENTIAL) {
                                    selectedScope = scope
                                }
                                .testTag(tag)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = shortTitle,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                Text(
                                    text = countLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else MaterialTheme.colorScheme.secondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                if (targetFlats.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = PeachTertiaryFixed,
                        border = BorderStroke(1.dp, OnPeachTertiaryFixed.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("common_bill_empty_scope_warning")
                    ) {
                        Text(
                            text = "No occupied ${selectedScope.unitWordPlural} found. Add a tenant in this category or switch the split group above.",
                            style = MaterialTheme.typography.bodySmall,
                            color = OnPeachTertiaryFixed,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Mode selector: Split Total Equally vs Fixed Per Unit
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (splitEqually) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = if (splitEqually) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { splitEqually = true }
                        .testTag("common_bill_mode_split")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Split Total Equally",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (splitEqually) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Divide bill ÷ ${targetFlats.size.coerceAtLeast(1)} (${selectedScope.label})",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (splitEqually) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else MaterialTheme.colorScheme.secondary
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (!splitEqually) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = if (!splitEqually) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { splitEqually = false }
                        .testTag("common_bill_mode_fixed")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Fixed Per Unit",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (!splitEqually) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Same ₹ added to each unit",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (!splitEqually) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { input ->
                    amountText = input.filter { ch -> ch.isDigit() }.take(8)
                },
                label = {
                    Text(
                        if (splitEqually) "Total Common Current Bill (₹)"
                        else "Common Current Charge Per Flat (₹)"
                    )
                },
                placeholder = { Text(if (splitEqually) "e.g. 1200" else "e.g. 300") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("common_current_amount_input")
            )

            // Quick amount preset pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val presets = if (splitEqually) listOf(600L, 1200L, 1800L, 2400L, 3600L) else listOf(150L, 250L, 300L, 500L, 750L)
                presets.forEach { preset ->
                    Surface(
                        shape = CircleShape,
                        color = if (amountVal == preset) MintFixed else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { amountText = preset.toString() }
                    ) {
                        Text(
                            text = formatInr(preset),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (amountVal == preset) OnMintFixed else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Live Calculation Summary Card
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "BILL IMPACT PREVIEW",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    InfoPairRow("Target Group:", "${selectedScope.label} (${targetFlats.size} unit(s))")
                    InfoPairRow(
                        "Calculation Mode:",
                        if (splitEqually) "Equal Split across ${targetFlats.size.coerceAtLeast(1)}" else "Fixed Per Unit"
                    )
                    InfoPairRow("Total Added to Tenant Bills:", formatInr(totalBilled))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Share Added Per Unit:",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = formatInr(perFlatShare),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (targetFlats.isNotEmpty() && perFlatShare > 0L) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            targetFlats.forEach { flat ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Text(
                                        text = "${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber}: +${formatInr(perFlatShare)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Billing options
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { addToPending = !addToPending },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Add Common Current to Pending Dues",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(
                                text = "Updates each tenant's outstanding balance & WhatsApp bill",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Checkbox(
                            checked = addToPending,
                            onCheckedChange = { addToPending = it },
                            modifier = Modifier.testTag("common_bill_add_pending_checkbox")
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { alsoLogExpense = !alsoLogExpense },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Also Log in Property Expenses (Utilities)",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(
                                text = "Records ${formatInr(totalBilled)} under ${property.cycleMonth} Utility Ledger",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Checkbox(
                            checked = alsoLogExpense,
                            onCheckedChange = { alsoLogExpense = it },
                            modifier = Modifier.testTag("common_bill_log_expense_checkbox")
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (hasExistingCommonBill) {
                    OutlinedButton(
                        onClick = {
                            when {
                                onApplyWithScope != null ->
                                    onApplyWithScope(0L, splitEqually, addToPending, false, commonMeterNo, selectedScope)
                                onApplyWithCommonMeterNo != null ->
                                    onApplyWithCommonMeterNo(0L, splitEqually, addToPending, false, commonMeterNo)
                                else ->
                                    onApplyCommonCurrentBill(0L, splitEqually, addToPending, false)
                            }
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(0.9f)
                            .height(48.dp)
                            .testTag("clear_common_current_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Clear ₹0")
                    }
                } else {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(0.9f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Cancel")
                    }
                }

                Button(
                    onClick = {
                        when {
                            onApplyWithScope != null ->
                                onApplyWithScope(amountVal, splitEqually, addToPending, alsoLogExpense, commonMeterNo, selectedScope)
                            onApplyWithCommonMeterNo != null ->
                                onApplyWithCommonMeterNo(amountVal, splitEqually, addToPending, alsoLogExpense, commonMeterNo)
                            else ->
                                onApplyCommonCurrentBill(amountVal, splitEqually, addToPending, alsoLogExpense)
                        }
                        onDismiss()
                    },
                    enabled = targetFlats.isNotEmpty() && (amountVal > 0L || hasExistingCommonBill),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp)
                        .testTag("apply_common_current_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (perFlatShare > 0L) "Add ${formatInr(perFlatShare)} to Bills" else "Save Common Bill",
                        maxLines = 1
                    )
                }
            }
        }
    }
}

