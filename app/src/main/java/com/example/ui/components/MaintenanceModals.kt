package com.example.ui.components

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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.HomeRepairService
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.FlatUnit
import com.example.data.model.MaintenanceCategory
import com.example.data.model.MaintenancePriority
import com.example.data.model.MaintenanceRequest
import com.example.ui.theme.MintFixed
import com.example.ui.theme.OnMintFixed

fun maintenanceCategoryIcon(category: MaintenanceCategory): ImageVector = when (category) {
    MaintenanceCategory.PLUMBING -> Icons.Rounded.WaterDrop
    MaintenanceCategory.ELECTRICAL -> Icons.Rounded.Bolt
    MaintenanceCategory.APPLIANCE -> Icons.Rounded.Kitchen
    MaintenanceCategory.CARPENTRY -> Icons.Rounded.Handyman
    MaintenanceCategory.GENERAL -> Icons.Rounded.Build
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddOrEditMaintenanceSheet(
    editingRequest: MaintenanceRequest?,
    flats: List<FlatUnit>,
    onDismiss: () -> Unit,
    onSaveRequest: (
        flatId: String,
        unitLabel: String,
        title: String,
        description: String,
        category: MaintenanceCategory,
        priority: MaintenancePriority,
        assignedVendor: String,
        estimatedCost: Long
    ) -> Unit,
    onUpdateRequest: (
        requestId: String,
        flatId: String,
        unitLabel: String,
        title: String,
        description: String,
        category: MaintenanceCategory,
        priority: MaintenancePriority,
        assignedVendor: String,
        estimatedCost: Long
    ) -> Unit,
    onDeleteRequest: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val currentEditing = editingRequest
    val isEditing = currentEditing != null

    var selectedFlatId by remember { mutableStateOf(currentEditing?.flatId ?: "") }
    var selectedUnitLabel by remember { mutableStateOf(currentEditing?.unitLabel ?: "Common Area") }
    var title by remember { mutableStateOf(currentEditing?.title ?: "") }
    var description by remember { mutableStateOf(currentEditing?.description ?: "") }
    var category by remember {
        mutableStateOf(currentEditing?.categoryEnum ?: MaintenanceCategory.PLUMBING)
    }
    var priority by remember {
        mutableStateOf(currentEditing?.priorityEnum ?: MaintenancePriority.MEDIUM)
    }
    var vendor by remember { mutableStateOf(currentEditing?.assignedVendor ?: "") }
    var estimatedCostText by remember {
        mutableStateOf(currentEditing?.estimatedCost?.takeIf { it > 0L }?.toString() ?: "")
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MintFixed),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HomeRepairService,
                            contentDescription = null,
                            tint = OnMintFixed,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (isEditing) "Edit Repair Request" else "Log Maintenance Request",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Track repairs by unit, trade & priority",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            // Unit / Area Picker
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Affected Unit / Area",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val commonSelected = selectedFlatId.isBlank() && selectedUnitLabel == "Common Area"
                    MaintenanceChoiceChip(
                        label = "Common Area",
                        selected = commonSelected,
                        onClick = {
                            selectedFlatId = ""
                            selectedUnitLabel = "Common Area"
                        }
                    )
                    flats.forEach { flat ->
                        val flatSelected = selectedFlatId == flat.id
                        MaintenanceChoiceChip(
                            label = "Flat ${flat.flatNumber}",
                            selected = flatSelected,
                            onClick = {
                                selectedFlatId = flat.id
                                selectedUnitLabel = "Flat ${flat.flatNumber}"
                            }
                        )
                    }
                }
            }

            // Trade Category Selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Repair Category",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MaintenanceCategory.entries.forEach { cat ->
                        MaintenanceChoiceChip(
                            label = cat.label,
                            icon = maintenanceCategoryIcon(cat),
                            selected = category == cat,
                            testTag = "maintenance_category_option_${cat.name.lowercase()}",
                            onClick = { category = cat }
                        )
                    }
                }
            }

            // Priority Selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Priority Level",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MaintenancePriority.entries.forEach { level ->
                        MaintenanceChoiceChip(
                            label = level.label,
                            selected = priority == level,
                            testTag = "maintenance_priority_option_${level.name.lowercase()}",
                            onClick = { priority = level }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Repair Issue Title") },
                placeholder = { Text("e.g., Kitchen sink leak / Hallway MCB trip") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("maintenance_title_input"),
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Issue Details (Optional)") },
                placeholder = { Text("Describe location, symptoms, or access timing") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("maintenance_description_input"),
                shape = RoundedCornerShape(12.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = vendor,
                    onValueChange = { vendor = it },
                    label = { Text("Vendor / Technician") },
                    placeholder = { Text("e.g., Ramesh") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("maintenance_vendor_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = estimatedCostText,
                    onValueChange = { estimatedCostText = it.filter(Char::isDigit) },
                    label = { Text("Est. Cost (₹)") },
                    placeholder = { Text("0") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("maintenance_cost_input"),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (currentEditing != null) {
                    OutlinedButton(
                        onClick = { onDeleteRequest(currentEditing.id) },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("delete_maintenance_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete repair request",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Delete")
                    }
                }

                Button(
                    onClick = {
                        val safeTitle = title.trim()
                        if (safeTitle.isNotEmpty()) {
                            val estCost = estimatedCostText.toLongOrNull() ?: 0L
                            if (currentEditing != null) {
                                onUpdateRequest(
                                    currentEditing.id,
                                    selectedFlatId,
                                    selectedUnitLabel,
                                    safeTitle,
                                    description.trim(),
                                    category,
                                    priority,
                                    vendor.trim(),
                                    estCost
                                )
                            } else {
                                onSaveRequest(
                                    selectedFlatId,
                                    selectedUnitLabel,
                                    safeTitle,
                                    description.trim(),
                                    category,
                                    priority,
                                    vendor.trim(),
                                    estCost
                                )
                            }
                        }
                    },
                    enabled = title.isNotBlank(),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(50.dp)
                        .testTag("save_maintenance_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(
                        text = if (isEditing) "Update Request" else "Log Request",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResolveMaintenanceSheet(
    request: MaintenanceRequest,
    onDismiss: () -> Unit,
    onConfirmResolve: (resolutionNotes: String, finalCost: Long, logExpenseToLedger: Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var resolutionNotes by remember { mutableStateOf(request.resolutionNotes) }
    var finalCostText by remember {
        mutableStateOf(request.estimatedCost.takeIf { it > 0L }?.toString() ?: "")
    }
    val parsedCost = finalCostText.toLongOrNull() ?: 0L
    var logExpenseToLedger by remember { mutableStateOf(request.estimatedCost > 0L) }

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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MintFixed),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = OnMintFixed,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Mark Repair Resolved",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${request.categoryEnum.label} • ${request.unitLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = request.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (request.assignedVendor.isNotBlank()) {
                        Text(
                            text = "Technician: ${request.assignedVendor}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            OutlinedTextField(
                value = finalCostText,
                onValueChange = {
                    val digits = it.filter(Char::isDigit)
                    val hadCost = (finalCostText.toLongOrNull() ?: 0L) > 0L
                    finalCostText = digits
                    val nowHasCost = (digits.toLongOrNull() ?: 0L) > 0L
                    if (!hadCost && nowHasCost) {
                        logExpenseToLedger = true
                    } else if (!nowHasCost) {
                        logExpenseToLedger = false
                    }
                },
                label = { Text("Final Repair Cost (₹)") },
                placeholder = { Text("0") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("resolve_cost_input"),
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = resolutionNotes,
                onValueChange = { resolutionNotes = it },
                label = { Text("Resolution Notes") },
                placeholder = { Text("Parts replaced, work verified, warranty note...") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("resolve_notes_input"),
                shape = RoundedCornerShape(12.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = parsedCost > 0L) {
                        logExpenseToLedger = !logExpenseToLedger
                    }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = logExpenseToLedger && parsedCost > 0L,
                    onCheckedChange = { checked -> logExpenseToLedger = checked },
                    enabled = parsedCost > 0L,
                    modifier = Modifier.testTag("resolve_log_expense_checkbox")
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Also record cost in Expense Ledger",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (parsedCost > 0L) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (parsedCost > 0L) {
                            "Logs ${formatInr(parsedCost)} under Maintenance & updates Cash Flow"
                        } else {
                            "Enter a final cost above ₹0 to record an expense entry"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = {
                    onConfirmResolve(
                        resolutionNotes.trim(),
                        parsedCost,
                        logExpenseToLedger && parsedCost > 0L
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("confirm_resolve_maintenance_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Mark as Resolved",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun MaintenanceChoiceChip(
    label: String,
    selected: Boolean,
    icon: ImageVector? = null,
    testTag: String? = null,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
