package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Warning
import java.text.SimpleDateFormat
import java.util.Calendar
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.runtime.rememberCoroutineScope
import com.example.data.IndiaElectricityCatalog
import com.example.data.RentLedgerRepository
import com.example.data.TgspdclBillFetcher
import com.example.data.TgspdclFetchResult
import com.example.data.model.CommonBillTargetScope
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.data.model.PastTenantRecord
import com.example.data.model.PropertyConfig
import com.example.data.model.UnitCategory
import com.example.notifications.RentDueCalculator
import com.example.ui.theme.MintFixed
import com.example.ui.theme.OnMintFixed
import com.example.ui.theme.OnPeachTertiaryFixed
import com.example.ui.theme.OnSoftLavenderBadge
import com.example.ui.theme.PeachTertiaryFixed
import com.example.ui.theme.SoftLavenderBadge
import kotlinx.coroutines.launch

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
    onOpenOfficialPortal: (String) -> Unit = {},
    fetchedPrevReadingOverride: Long? = null,
    fetchedCurrReadingOverride: Long? = null,
    onFetchBillClick: ((consumerNo: String) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var prevText by remember(flat.id) { mutableStateOf(flat.prevMeterReading.toString()) }
    var currText by remember(flat.id) { mutableStateOf(flat.currMeterReading.toString()) }
    var waterText by remember(flat.id) { mutableStateOf(flat.waterBillAmount.toString()) }
    var addToPending by remember { mutableStateOf(false) }

    LaunchedEffect(fetchedPrevReadingOverride, fetchedCurrReadingOverride) {
        if (fetchedPrevReadingOverride != null && fetchedPrevReadingOverride > 0L) {
            prevText = fetchedPrevReadingOverride.toString()
        }
        if (fetchedCurrReadingOverride != null && fetchedCurrReadingOverride > 0L) {
            currText = fetchedCurrReadingOverride.toString()
        }
    }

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
                }
            }

            OutlinedButton(
                onClick = {
                    if (onFetchBillClick != null) {
                        onFetchBillClick(flat.uscNumber)
                    } else {
                        onOpenOfficialPortal(discom.portalUrl)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("open_official_discom_portal_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Fetch ${discom.shortName} Bill (Scan / BBPS / Portal)", style = MaterialTheme.typography.labelLarge)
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
                        Text("Net Electricity Bill:", style = MaterialTheme.typography.labelLarge)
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
    onCreateProperty: (String, String, String, Long, Long, String) -> Unit,
    onUpdatePropertyDetails: (String, String, String, String, Long, Long, Long, String) -> Unit,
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
                                Icon(Icons.Rounded.Apartment, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text(prop.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${prop.address} • Target ${formatInr(prop.rentTarget)}",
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
                        label = { Text("Collection UPI ID (for Bill Links)") },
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
                                onUpdatePropertyDetails(activeProperty.id, name, subTitle, address, b, t, th, upiId)
                            } else {
                                onCreateProperty(name, subTitle.ifBlank { name }, address, b, t, upiId)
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
    onResendWhatsApp: () -> Unit,
    onResendSms: () -> Unit,
    onCollectRent: () -> Unit,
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
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Dispatch Receipt • Flat ${flat.flatNumber}", style = MaterialTheme.typography.titleLarge)
                    Text("${flat.tenantName} • ${flat.tenantPhone}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    InfoPairRow("Cycle Month:", property.cycleMonth)
                    InfoPairRow("Delivery Status:", flat.billStatusDetail)
                    InfoPairRow("Rent:", formatInr(flat.monthlyRent))
                    InfoPairRow("Electricity (${flat.unitsConsumed}U):", formatInr(flat.electricityBillAmount))
                    if (flat.commonElectricityAmount > 0L) {
                        InfoPairRow("Common Current Bill:", formatInr(flat.commonElectricityAmount))
                    }
                    InfoPairRow("Water:", formatInr(flat.waterBillAmount))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    InfoPairRow("Total Cycle Bill:", formatInr(flat.totalPayableBill))
                    InfoPairRow("Current Pending:", formatInr(flat.pendingAmount))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onResendSms()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("SMS")
                }
                Button(
                    onClick = {
                        onResendWhatsApp()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1.2f).height(46.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("WhatsApp")
                }
            }

            if (flat.pendingAmount > 0L) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onCollectRent()
                    },
                    modifier = Modifier.fillMaxWidth().height(46.dp),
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
    onRunReminderCheckNow: () -> Unit = {},
    upiListenerEnabled: Boolean = false,
    upiAutoSyncEnabled: Boolean = true,
    lastDetectedUpiSummary: String = "",
    onOpenNotificationAccessSettings: () -> Unit = {},
    onToggleUpiAutoSync: (Boolean) -> Unit = {},
    onVerifyIncomingUpiPayment: ((FlatUnit, Long) -> Unit)? = null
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
    val occupiedFlats = remember(flats) {
        flats.filter { it.flatStatusEnum != FlatStatus.VACANT && it.tenantName.isNotBlank() }
    }
    val senderConfiguredFlats = remember(occupiedFlats) {
        occupiedFlats.filter { it.paymentSenderName.isNotBlank() || it.tenantUpiId.isNotBlank() }
    }
    var selectedTestFlat by remember(senderConfiguredFlats, occupiedFlats) {
        mutableStateOf(senderConfiguredFlats.firstOrNull() ?: occupiedFlats.firstOrNull())
    }
    var testAmountText by remember(selectedTestFlat?.id) {
        val defaultAmt = selectedTestFlat?.let {
            it.pendingAmount.takeIf { p -> p > 0L } ?: it.monthlyRent.takeIf { r -> r > 0L } ?: 1000L
        } ?: 0L
        mutableStateOf(if (defaultAmt > 0L) defaultAmt.toString() else "")
    }
    var showVerifyPanel by remember { mutableStateOf(false) }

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
                    Text("Property Alerts & UPI Auto-Sync", style = MaterialTheme.typography.titleLarge)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            // UPI Auto-Receive & Owner Notification Card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (upiListenerEnabled && upiAutoSyncEnabled) MintFixed.copy(alpha = 0.4f)
                else MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    1.dp,
                    if (upiListenerEnabled && upiAutoSyncEnabled) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("upi_auto_receive_card")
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
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCode2,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = "Auto-Update Rent from Notifications",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${occupiedFlats.size} active tenants (${senderConfiguredFlats.size} with custom Sender Name / UPI)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                        Switch(
                            checked = upiAutoSyncEnabled,
                            onCheckedChange = onToggleUpiAutoSync
                        )
                    }

                    Text(
                        text = if (upiListenerEnabled) {
                            "Notification listener is active. Incoming GPay, PhonePe, Paytm, Bank App, and Bank SMS alerts are matched by the Sender Name placed in each Tenant's form to auto-update Dashboard rent received."
                        } else {
                            "Grant Notification Access so RentLedger can read incoming GPay, PhonePe, Paytm, Bank App, or Bank SMS alerts, match the Sender Name from your Tenants form, and auto-update Dashboard rent received."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (lastDetectedUpiSummary.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest
                        ) {
                            Text(
                                text = "Last Auto-Synced: $lastDetectedUpiSummary",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onOpenNotificationAccessSettings,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("enable_upi_listener_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = if (upiListenerEnabled) "Listener Settings" else "Enable UPI Auto-Detect",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        if (onVerifyIncomingUpiPayment != null && occupiedFlats.isNotEmpty()) {
                            OutlinedButton(
                                onClick = { showVerifyPanel = !showVerifyPanel },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("toggle_verify_upi_button"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = if (showVerifyPanel) "Hide Test" else "Test UPI Alert",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }

                    if (showVerifyPanel && onVerifyIncomingUpiPayment != null && selectedTestFlat != null) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        val previewSender = selectedTestFlat?.let { f ->
                            f.paymentSenderName.split(',', ';').firstOrNull { it.isNotBlank() }?.trim()
                                .orEmpty().ifBlank { f.tenantName }
                        }.orEmpty()
                        Text(
                            text = "Test Notification Match by Sender Name (\"$previewSender\") → Auto-updates Dashboard Rent Received",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            (senderConfiguredFlats.ifEmpty { occupiedFlats }).forEach { flat ->
                                val isSel = flat.id == selectedTestFlat?.id
                                val chipLabel = flat.paymentSenderName.split(',', ';')
                                    .firstOrNull { it.isNotBlank() }?.trim()
                                    .orEmpty().ifBlank { flat.tenantName.substringBefore(" ") }
                                Surface(
                                    shape = CircleShape,
                                    color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLowest,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { selectedTestFlat = flat }
                                ) {
                                    Text(
                                        text = "${flat.flatNumber} • $chipLabel",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = testAmountText,
                                onValueChange = { testAmountText = it.filter { ch -> ch.isDigit() } },
                                label = { Text("Received Amount ₹") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            val parsedTestAmt = testAmountText.toLongOrNull() ?: 0L
                            Button(
                                onClick = {
                                    val target = selectedTestFlat
                                    if (target != null && parsedTestAmt > 0L) {
                                        onVerifyIncomingUpiPayment(target, parsedTestAmt)
                                        showVerifyPanel = false
                                    }
                                },
                                enabled = parsedTestAmt > 0L,
                                modifier = Modifier.testTag("confirm_test_upi_payment_button"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Receive", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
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
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var confirmReset by remember { mutableStateOf(false) }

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
                Column {
                    Text(
                        text = userName?.takeIf { it.isNotBlank() } ?: "Property Owner",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = userEmail ?: "Signed in with Google",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Text(
                    text = "All ledgers, tenant records, past lease archives, expenses, and DISCOM preferences are securely synced to your private Cloud Firestore account.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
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
    onOpenOfficialPortal: (String) -> Unit = {},
    onApplyWithCommonMeterNo: ((Long, Boolean, Boolean, Boolean, String) -> Unit)? = null,
    onApplyWithScope: ((Long, Boolean, Boolean, Boolean, String, CommonBillTargetScope) -> Unit)? = null,
    fetchedAmountOverride: Long? = null,
    fetchedMeterNoOverride: String? = null,
    onFetchBillClick: ((consumerNo: String) -> Unit)? = null,
    onOpenUrlWithCopy: ((url: String, label: String, consumerNoToCopy: String) -> Unit)? = null,
    tgspdclFetcher: suspend (String) -> TgspdclFetchResult = TgspdclBillFetcher::fetchCommonBillByUsc
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coroutineScope = rememberCoroutineScope()
    val discom = remember { IndiaElectricityCatalog.resolveForCommonCurrentBill() }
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
    var isFetchingTgspdcl by remember { mutableStateOf(false) }
    var tgspdclResult by remember(property.id) { mutableStateOf<TgspdclFetchResult?>(null) }

    LaunchedEffect(fetchedAmountOverride, fetchedMeterNoOverride) {
        if (fetchedAmountOverride != null && fetchedAmountOverride > 0L) {
            splitEqually = true
            amountText = fetchedAmountOverride.toString()
        }
        if (!fetchedMeterNoOverride.isNullOrBlank()) {
            commonMeterNo = fetchedMeterNoOverride
        }
    }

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

    fun openTgspdclLink(url: String, label: String) {
        val cleanUsc = TgspdclBillFetcher.sanitizeUscNumber(commonMeterNo)
        if (onOpenUrlWithCopy != null) {
            onOpenUrlWithCopy(url, label, cleanUsc)
        } else {
            onOpenOfficialPortal(url)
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

            // Dedicated TGSPDCL Official Board Strip for Common Current Bill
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
                            text = "Fetch common meter bill from TGSPDCL by ${discom.consumerIdLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            openTgspdclLink(
                                TgspdclBillFetcher.TGSPDCL_BILLING_INFO_URL,
                                "TGSPDCL Official Portal"
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("common_bill_tgspdcl_portal_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "Open TGSPDCL portal",
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("TGSPDCL", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            // TGSPDCL USC Number Input + Live Fetch Action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = commonMeterNo,
                    onValueChange = {
                        commonMeterNo = it.filter { ch -> ch.isDigit() || ch == '-' || ch == ' ' }.take(20)
                        if (tgspdclResult is TgspdclFetchResult.ValidationError) {
                            tgspdclResult = null
                        }
                    },
                    label = { Text("TGSPDCL Common ${discom.consumerIdLabel}") },
                    placeholder = { Text("e.g. 104829104") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("common_meter_consumer_input")
                )
                Button(
                    onClick = {
                        if (!isFetchingTgspdcl) {
                            isFetchingTgspdcl = true
                            tgspdclResult = null
                            coroutineScope.launch {
                                val res = tgspdclFetcher(commonMeterNo)
                                isFetchingTgspdcl = false
                                tgspdclResult = res
                                if (res is TgspdclFetchResult.Success) {
                                    commonMeterNo = res.bill.uscNumber
                                    splitEqually = true
                                    amountText = res.bill.billAmountInr.toString()
                                }
                            }
                        }
                    },
                    enabled = !isFetchingTgspdcl,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("common_bill_open_portal_button")
                ) {
                    if (isFetchingTgspdcl) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Fetching…", style = MaterialTheme.typography.labelMedium)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = "Fetch TGSPDCL bill",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Fetch TGSPDCL", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // Inline TGSPDCL Live Fetch Status / Fallback Card
            if (isFetchingTgspdcl) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("common_bill_tgspdcl_loading")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            text = "Connecting to TGSPDCL for USC #${TgspdclBillFetcher.sanitizeUscNumber(commonMeterNo)}…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                when (val result = tgspdclResult) {
                    is TgspdclFetchResult.Success -> {
                        val bill = result.bill
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MintFixed.copy(alpha = 0.58f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("common_bill_tgspdcl_success")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = OnMintFixed,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Fetched from ${bill.sourceLabel}: ${formatInr(bill.billAmountInr)}",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = OnMintFixed
                                    )
                                }
                                val details = buildList {
                                    add("USC #${bill.uscNumber}")
                                    if (bill.consumerName.isNotBlank()) add(bill.consumerName)
                                    if (bill.unitsConsumed > 0L) add("${bill.unitsConsumed} Units")
                                    if (bill.billMonth.isNotBlank()) add(bill.billMonth)
                                    if (bill.dueDate.isNotBlank()) add("Due ${bill.dueDate}")
                                }.joinToString(" • ")
                                Text(
                                    text = details,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = OnMintFixed
                                )
                                Text(
                                    text = "Auto-filled total bill & split equally across ${targetFlats.size.coerceAtLeast(1)} ${selectedScope.unitWordPlural}.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }

                    is TgspdclFetchResult.PortalGateOrBlocked -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = PeachTertiaryFixed,
                            border = BorderStroke(1.dp, OnPeachTertiaryFixed.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("common_bill_tgspdcl_blocked")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Warning,
                                        contentDescription = null,
                                        tint = OnPeachTertiaryFixed,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = if (result.httpCode != null) {
                                                "TGSPDCL Direct Fetch Notice (HTTP ${result.httpCode})"
                                            } else {
                                                "TGSPDCL Verification Required"
                                            },
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = OnPeachTertiaryFixed
                                        )
                                        Text(
                                            text = result.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = OnPeachTertiaryFixed
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            openTgspdclLink(
                                                result.billDeskUrl,
                                                "TGSPDCL BillDesk Quick Pay"
                                            )
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .testTag("common_bill_tgspdcl_billdesk_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("BillDesk Pay", maxLines = 1, style = MaterialTheme.typography.labelSmall)
                                    }
                                    if (onFetchBillClick != null) {
                                        Button(
                                            onClick = { onFetchBillClick(commonMeterNo) },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(44.dp)
                                                .testTag("common_bill_tgspdcl_scan_button")
                                        ) {
                                            Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Scan / Calc", maxLines = 1, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    is TgspdclFetchResult.ValidationError -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("common_bill_tgspdcl_error")
                        ) {
                            Text(
                                text = result.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    null -> {
                        if (onFetchBillClick != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        openTgspdclLink(
                                            TgspdclBillFetcher.TGSPDCL_BILLDESK_URL,
                                            "TGSPDCL BillDesk Quick Pay"
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .testTag("common_bill_tgspdcl_billdesk_quick")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("TGSPDCL BillDesk", maxLines = 1, style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = { onFetchBillClick(commonMeterNo) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .testTag("common_bill_tgspdcl_scan_quick")
                                ) {
                                    Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Scan TGSPDCL Bill", maxLines = 1, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

            Text(
                text = "Add corridor, lift, gate & water motor electricity charges fetched from TGSPDCL directly to occupied tenants' monthly bills.",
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
                                .clickable { selectedScope = scope }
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

