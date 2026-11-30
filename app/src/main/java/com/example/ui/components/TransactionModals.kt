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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Verified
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import android.graphics.Bitmap
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import com.example.R
import com.example.ai.ReceiptScanUiState
import com.example.data.IndiaElectricityCatalog
import com.example.data.model.CashFlowEntry
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseEntry
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyConfig
import com.example.data.model.UnitCategory
import com.example.data.model.WhatsAppBillingFormatter
import com.example.data.model.currentCycleMonthLabel
import com.example.notifications.RentDueCalculator
import com.example.ui.theme.MintFixed
import com.example.ui.theme.OnMintFixed
import com.example.util.PlatformActions
import com.example.util.TenantDocumentManager
import java.io.File

data class TenantFormSubmission(
    val existingId: String?,
    val flatNumber: String,
    val unitSubtitle: String,
    val tenantName: String,
    val tenantPhone: String,
    val monthlyRent: Long,
    val depositHeld: Long,
    val uscNumber: String,
    val pendingAmount: Long,
    val prevMeter: Long,
    val currMeter: Long,
    val waterBill: Long,
    val commonElectricityAmount: Long,
    val rentDueDay: Int,
    val unitCategory: UnitCategory,
    val aadhaarNumber: String,
    val aadhaarDocName: String,
    val rentalAgreementName: String,
    val tenantUpiId: String,
    val paymentSenderName: String = "",
    val generateAgreementPdf: Boolean,
    val whatsappCountryCode: String = "+91",
    val whatsappNumber: String = "",
    val whatsappOptIn: Boolean = false,
    val whatsappNotificationsEnabled: Boolean = false,
    val whatsappSendBills: Boolean = true,
    val whatsappSendReminders: Boolean = true,
    val whatsappSendReceipts: Boolean = true
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceivePaymentSheet(
    initialFlat: FlatUnit?,
    occupiedFlats: List<FlatUnit>,
    onAddFlatClick: () -> Unit,
    onDismiss: () -> Unit,
    onConfirmPayment: (FlatUnit, Long, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedFlat by remember {
        mutableStateOf(
            initialFlat ?: occupiedFlats.firstOrNull { !it.isRentSettled } ?: occupiedFlats.firstOrNull()
        )
    }
    val defaultAmount = (selectedFlat?.effectivePendingAmount?.takeIf { it > 0L }
        ?: selectedFlat?.totalPayableBill?.takeIf { it > 0L }
        ?: selectedFlat?.monthlyRent
        ?: 0L)
        .takeIf { it > 0L }?.toString() ?: ""
    var amountText by remember(selectedFlat?.id) { mutableStateOf(defaultAmount) }
    var selectedMode by remember { mutableStateOf("UPI / QR") }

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
            verticalArrangement = Arrangement.spacedBy(16.dp)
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
                            imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                            contentDescription = null,
                            tint = OnMintFixed,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = selectedFlat?.let { "Flat ${it.flatNumber} - ${it.tenantName}" } ?: "Receive Payment",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Tenant Rent & Utility Ledger",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            if (occupiedFlats.isEmpty() && selectedFlat == null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "No occupied tenants yet",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Add a flat with a tenant first to record rent and utility payments.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Button(
                    onClick = onAddFlatClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text("Add First Flat / Tenant", style = MaterialTheme.typography.labelLarge)
                }
            } else {
                if (initialFlat == null && occupiedFlats.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Select Tenant / Flat",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            occupiedFlats.forEach { flat ->
                                val isSelected = flat.id == selectedFlat?.id
                                Surface(
                                    shape = CircleShape,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            selectedFlat = flat
                                            amountText = (flat.effectivePendingAmount.takeIf { it > 0L }
                                                ?: flat.totalPayableBill.takeIf { it > 0L }
                                                ?: flat.monthlyRent)
                                                .takeIf { it > 0L }?.toString() ?: ""
                                        }
                                ) {
                                    Text(
                                        text = "${flat.flatNumber} • ${flat.tenantName.substringBefore(" ")}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Settlement Amount (INR)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            val selectedDue = selectedFlat?.effectivePendingAmount ?: 0L
                            if (selectedDue > 0L) {
                                Text(
                                    text = "Due ${formatInr(selectedDue)}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.error
                                )
                            } else {
                                Surface(
                                    shape = CircleShape,
                                    color = MintFixed
                                ) {
                                    Text(
                                        text = "Advance / Credit",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = OnMintFixed,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
                            prefix = { Text("₹ ", style = MaterialTheme.typography.headlineSmall) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("receive_amount_input")
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Select Mode",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PaymentModeChip(
                            modifier = Modifier.weight(1f),
                            icon = Icons.Rounded.QrCode2,
                            label = "UPI / QR",
                            selected = selectedMode == "UPI / QR",
                            onClick = { selectedMode = "UPI / QR" }
                        )
                        PaymentModeChip(
                            modifier = Modifier.weight(1f),
                            icon = Icons.Rounded.Payments,
                            label = "Cash",
                            selected = selectedMode == "Cash",
                            onClick = { selectedMode = "Cash" }
                        )
                        PaymentModeChip(
                            modifier = Modifier.weight(1f),
                            icon = Icons.Rounded.AccountBalance,
                            label = "Bank NEFT",
                            selected = selectedMode == "Bank NEFT",
                            onClick = { selectedMode = "Bank NEFT" }
                        )
                    }
                }

                val parsedAmount = amountText.toLongOrNull() ?: 0L
                Button(
                    onClick = {
                        val flat = selectedFlat
                        if (flat != null && parsedAmount > 0L) {
                            onConfirmPayment(flat, parsedAmount, selectedMode)
                        }
                    },
                    enabled = selectedFlat != null && parsedAmount > 0L,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("confirm_payment_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(Icons.Rounded.Verified, contentDescription = null, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Mark Settled & Save Receipt", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun PaymentModeChip(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.secondary
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VacateTenantSheet(
    flat: FlatUnit,
    onDismiss: () -> Unit,
    onConfirmVacate: (FlatUnit, Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var archiveNoc by remember { mutableStateOf(true) }
    val netRefund = (flat.depositHeld - flat.pendingAmount).coerceAtLeast(0L)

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
            verticalArrangement = Arrangement.spacedBy(16.dp)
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
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.errorContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PersonRemove,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                    Column {
                        Text(
                            text = "Vacate Flat ${flat.flatNumber}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${flat.tenantName} • Mark To-Let & Settle",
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
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Security Deposit & Dues Settlement",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Deposit Held:", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
                        Text(formatInr(flat.depositHeld), style = MaterialTheme.typography.titleSmall)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Dues & Utility Deductions:", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
                        Text("- ${formatInr(flat.pendingAmount)}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.tertiaryContainer)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Net Refund to Tenant:", style = MaterialTheme.typography.labelLarge)
                        Text(formatInr(netRefund), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { archiveNoc = !archiveNoc }
            ) {
                Checkbox(checked = archiveNoc, onCheckedChange = { archiveNoc = it })
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Archive lease to Past Tenants, mark flat as To-Let and issue NOC status",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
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
                    onClick = { onConfirmVacate(flat, archiveNoc) },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("confirm_vacate_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Icon(Icons.Rounded.PersonRemove, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Vacate Tenant")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddOrEditExpenseSheet(
    editingExpense: ExpenseEntry?,
    initialAttachmentLabel: String,
    onLaunchPhotoPicker: (String?) -> Unit,
    onDismiss: () -> Unit,
    onSaveExpense: (String, String, String, ExpenseCategory, Long, String, String) -> Unit,
    onUpdateExpense: (String, String, String, String, ExpenseCategory, Long, String) -> Unit,
    onDeleteExpense: (String) -> Unit,
    receiptScanState: ReceiptScanUiState = ReceiptScanUiState.Idle,
    onScanReceiptBitmap: (Bitmap) -> Unit = {}
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(editingExpense?.id) { mutableStateOf(editingExpense?.title ?: "") }
    var vendor by remember(editingExpense?.id) { mutableStateOf(editingExpense?.vendorName ?: "") }
    var tag by remember(editingExpense?.id) { mutableStateOf(editingExpense?.tagLabel ?: "") }
    var amountText by remember(editingExpense?.id) {
        mutableStateOf(editingExpense?.amount?.toString() ?: "")
    }
    var category by remember(editingExpense?.id) {
        mutableStateOf(editingExpense?.categoryEnum ?: ExpenseCategory.MAINTENANCE)
    }
    var paymentMode by remember(editingExpense?.id) {
        mutableStateOf(editingExpense?.paymentMode ?: "UPI (HDFC)")
    }

    val effectiveAttachment = if (initialAttachmentLabel.isNotBlank()) {
        initialAttachmentLabel
    } else {
        editingExpense?.attachmentName.orEmpty()
    }
    val localBitmap = remember(effectiveAttachment) {
        PlatformActions.loadLocalReceiptBitmap(context, effectiveAttachment)
    }

    LaunchedEffect(receiptScanState) {
        if (receiptScanState is ReceiptScanUiState.Success) {
            val res = receiptScanState.result
            if (res.title.isNotBlank()) title = res.title
            if (res.vendorName.isNotBlank()) vendor = res.vendorName
            if (res.amountInr > 0L) amountText = res.amountInr.toString()
            if (res.tagLabel.isNotBlank()) tag = res.tagLabel
            category = res.category
            paymentMode = res.paymentMode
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
                Text(
                    text = if (editingExpense != null) "Edit Expense Entry" else "Record Property Expense",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Expense Title (e.g. Borewell Pump Service)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("expense_title_input")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Amount (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f).testTag("expense_amount_input")
                )
                OutlinedTextField(
                    value = tag,
                    onValueChange = { tag = it },
                    label = { Text("Wing / Ref Tag") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = vendor,
                onValueChange = { vendor = it },
                label = { Text("Vendor / Payee Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Tax Head / Category", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExpenseCategory.entries.forEach { cat ->
                        val selected = cat == category
                        Surface(
                            shape = CircleShape,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.clip(CircleShape).clickable { category = cat }
                        ) {
                            Text(
                                text = cat.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Payment Mode", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("UPI (HDFC)", "Cash", "Bank Transfer (IMPS)", "NEFT (Corporate A/C)").forEach { mode ->
                        val selected = mode == paymentMode
                        Surface(
                            shape = CircleShape,
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.clip(CircleShape).clickable { paymentMode = mode }
                        ) {
                            Text(
                                text = mode,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            if (localBitmap != null) {
                Image(
                    bitmap = localBitmap.asImageBitmap(),
                    contentDescription = "Attached receipt preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            } else if (effectiveAttachment.isNotBlank()) {
                Image(
                    painter = painterResource(id = R.drawable.img_receipt_voucher_1794930816631),
                    contentDescription = "Receipt voucher preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onLaunchPhotoPicker(editingExpense?.id) }
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (effectiveAttachment.isNotBlank()) Icons.Rounded.CheckCircle else Icons.Rounded.AddAPhoto,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = if (effectiveAttachment.isNotBlank()) effectiveAttachment else "Attach Receipt Photo",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Tap to select or replace receipt image",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.DocumentScanner,
                        contentDescription = "Pick receipt",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (localBitmap != null || receiptScanState !is ReceiptScanUiState.Idle) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = when (receiptScanState) {
                        is ReceiptScanUiState.Error -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
                        is ReceiptScanUiState.Success -> MintFixed.copy(alpha = 0.55f)
                        else -> MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    border = BorderStroke(
                        1.dp,
                        when (receiptScanState) {
                            is ReceiptScanUiState.Error -> MaterialTheme.colorScheme.error
                            is ReceiptScanUiState.Success -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.outlineVariant
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_gemini_scan_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            when (receiptScanState) {
                                ReceiptScanUiState.Scanning -> {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                is ReceiptScanUiState.Error -> {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                else -> {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when (receiptScanState) {
                                        ReceiptScanUiState.Idle -> "Ready for Gemini Auto-Scan"
                                        ReceiptScanUiState.Scanning -> "Scanning receipt with Gemini..."
                                        is ReceiptScanUiState.Success -> "Fields prefilled by Gemini"
                                        is ReceiptScanUiState.Error -> "Gemini scan failed"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (receiptScanState is ReceiptScanUiState.Error) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                Text(
                                    text = when (receiptScanState) {
                                        ReceiptScanUiState.Idle -> "Extract title, vendor, INR amount & tax category automatically."
                                        ReceiptScanUiState.Scanning -> "Extracting vendor, amount, and category from photo"
                                        is ReceiptScanUiState.Success -> receiptScanState.result.summaryNote
                                        is ReceiptScanUiState.Error -> receiptScanState.message
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (receiptScanState is ReceiptScanUiState.Error) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }

                        if (localBitmap != null && receiptScanState !is ReceiptScanUiState.Scanning) {
                            TextButton(
                                onClick = { onScanReceiptBitmap(localBitmap) },
                                modifier = Modifier.testTag("scan_receipt_gemini_button")
                            ) {
                                Text(
                                    text = if (receiptScanState is ReceiptScanUiState.Error) "Retry" else "Scan",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }

            val amt = amountText.toLongOrNull() ?: 0L
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (editingExpense != null) {
                    OutlinedButton(
                        onClick = { onDeleteExpense(editingExpense.id) },
                        modifier = Modifier.height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete expense", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Delete")
                    }
                }
                Button(
                    onClick = {
                        if (editingExpense != null) {
                            onUpdateExpense(editingExpense.id, title, vendor, tag, category, amt, paymentMode)
                        } else {
                            onSaveExpense(title, vendor, tag, category, amt, paymentMode, effectiveAttachment)
                        }
                    },
                    enabled = title.isNotBlank() && amt > 0L,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("save_expense_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(
                        text = if (editingExpense != null) "Update Expense" else "Save Expense to Ledger",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddFlatTenantSheet(
    prefillFlat: FlatUnit?,
    defaultCategory: UnitCategory = UnitCategory.RESIDENTIAL,
    onDismiss: () -> Unit,
    onSaveFlat: (
        existingId: String?,
        flatNumber: String,
        unitSubtitle: String,
        tenantName: String,
        tenantPhone: String,
        monthlyRent: Long,
        depositHeld: Long,
        uscNumber: String,
        pendingAmount: Long,
        prevMeter: Long,
        currMeter: Long,
        waterBill: Long,
        commonElectricityAmount: Long,
        rentDueDay: Int,
        unitCategory: UnitCategory
    ) -> Unit,
    property: PropertyConfig = PropertyConfig(),
    ownerName: String = "",
    pickedAadhaarDocName: String = "",
    onPickAadhaarPhoto: ((flatNumber: String, tenantName: String) -> Unit)? = null,
    onOpenAgreementPdf: ((File) -> Unit)? = null,
    onShareAgreementPdf: ((File, String, String) -> Unit)? = null,
    onSaveFlatWithKyc: ((TenantFormSubmission) -> Unit)? = null
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val discom = remember(property.electricityBoardId, property.electricityState, property.address, property.name) {
        IndiaElectricityCatalog.resolveForProperty(property)
    }
    var selectedCategory by remember(prefillFlat?.id, defaultCategory) {
        mutableStateOf(prefillFlat?.unitCategoryEnum ?: defaultCategory)
    }
    var flatNumber by remember(prefillFlat?.id) { mutableStateOf(prefillFlat?.flatNumber ?: "") }
    var unitSubtitle by remember(prefillFlat?.id) { mutableStateOf(prefillFlat?.unitSubtitle ?: "") }
    var tenantName by remember(prefillFlat?.id) { mutableStateOf(prefillFlat?.tenantName ?: "") }
    var tenantPhone by remember(prefillFlat?.id) { mutableStateOf(prefillFlat?.tenantPhone ?: "") }
    var whatsappCountryCode by remember(prefillFlat?.id) {
        mutableStateOf(prefillFlat?.whatsappCountryCode?.ifBlank { "+91" } ?: "+91")
    }
    var whatsappNumber by remember(prefillFlat?.id) {
        mutableStateOf(
            prefillFlat?.whatsappNumber?.ifBlank { prefillFlat.tenantPhone } ?: ""
        )
    }
    var whatsappOptIn by remember(prefillFlat?.id) { mutableStateOf(prefillFlat?.whatsappOptIn ?: false) }
    var whatsappNotificationsEnabled by remember(prefillFlat?.id) {
        mutableStateOf(prefillFlat?.whatsappNotificationsEnabled ?: false)
    }
    var whatsappSendBills by remember(prefillFlat?.id) { mutableStateOf(prefillFlat?.whatsappSendBills ?: true) }
    var whatsappSendReminders by remember(prefillFlat?.id) { mutableStateOf(prefillFlat?.whatsappSendReminders ?: true) }
    var whatsappSendReceipts by remember(prefillFlat?.id) { mutableStateOf(prefillFlat?.whatsappSendReceipts ?: true) }
    var paymentSenderName by remember(prefillFlat?.id) { mutableStateOf(prefillFlat?.paymentSenderName ?: "") }
    var tenantUpiId by remember(prefillFlat?.id) { mutableStateOf(prefillFlat?.tenantUpiId ?: "") }
    var aadhaarNumber by remember(prefillFlat?.id) { mutableStateOf(prefillFlat?.aadhaarNumber ?: "") }
    var autoGenerateAgreement by remember(prefillFlat?.id) { mutableStateOf(true) }
    var agreementStatusNote by remember(prefillFlat?.id) { mutableStateOf("") }
    var monthlyRentText by remember(prefillFlat?.id) {
        mutableStateOf(prefillFlat?.monthlyRent?.takeIf { it > 0L }?.toString() ?: "")
    }
    var depositText by remember(prefillFlat?.id) {
        mutableStateOf(prefillFlat?.depositHeld?.takeIf { it > 0L }?.toString() ?: "")
    }
    var pendingText by remember(prefillFlat?.id) {
        mutableStateOf(
            prefillFlat?.let {
                if (it.flatStatusEnum != FlatStatus.VACANT && !it.isRentSettled) {
                    it.effectivePendingAmount.takeIf { amt -> amt > 0L }?.toString() ?: ""
                } else {
                    it.pendingAmount.takeIf { amt -> amt > 0L }?.toString() ?: ""
                }
            } ?: ""
        )
    }
    var rentDueDayText by remember(prefillFlat?.id) {
        mutableStateOf(
            prefillFlat?.nextDueLabel?.takeIf { it.isNotBlank() }
                ?.let { RentDueCalculator.parseRentDueDay(it).toString() }
                ?: "1"
        )
    }
    var uscNumber by remember(prefillFlat?.id) { mutableStateOf(prefillFlat?.uscNumber ?: "") }
    var prevMeterText by remember(prefillFlat?.id) {
        mutableStateOf(prefillFlat?.prevMeterReading?.takeIf { it > 0L }?.toString() ?: "")
    }
    var currMeterText by remember(prefillFlat?.id) {
        mutableStateOf(prefillFlat?.currMeterReading?.takeIf { it > 0L }?.toString() ?: "")
    }
    var waterBillText by remember(prefillFlat?.id) {
        mutableStateOf(prefillFlat?.waterBillAmount?.takeIf { it > 0L }?.toString() ?: "")
    }
    var commonElecText by remember(prefillFlat?.id) {
        mutableStateOf(prefillFlat?.commonElectricityAmount?.takeIf { it > 0L }?.toString() ?: "")
    }
    val isCommercialUnit = selectedCategory == UnitCategory.COMMERCIAL
    val effectiveAadhaarDoc = remember(pickedAadhaarDocName, prefillFlat?.aadhaarDocName) {
        pickedAadhaarDocName.ifBlank { prefillFlat?.aadhaarDocName.orEmpty() }
    }
    val aadhaarBitmap = remember(effectiveAadhaarDoc) {
        TenantDocumentManager.loadAadhaarBitmap(context, effectiveAadhaarDoc)
    }
    val allocatedAgreementName = remember(selectedCategory, flatNumber, tenantName) {
        if (flatNumber.isNotBlank() && tenantName.isNotBlank()) {
            TenantDocumentManager.allocateRentalAgreementFileName(
                unitCategory = selectedCategory,
                flatNumber = flatNumber,
                tenantName = tenantName
            )
        } else {
            ""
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
                val heading = when {
                    prefillFlat == null && isCommercialUnit -> "Add Commercial Shop"
                    prefillFlat == null -> "Add New Flat / Tenant"
                    prefillFlat.flatStatusEnum == FlatStatus.VACANT ->
                        "Onboard Tenant to ${selectedCategory.unitPrefix} ${prefillFlat.flatNumber}"
                    else -> "Edit ${selectedCategory.unitPrefix} ${prefillFlat.flatNumber} Ledger"
                }
                Text(
                    text = heading,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            // Unit Category Selector: Residential vs Commercial Shops
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (!isCommercialUnit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = if (!isCommercialUnit) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { selectedCategory = UnitCategory.RESIDENTIAL }
                        .testTag("unit_category_option_residential")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Apartment,
                            contentDescription = null,
                            tint = if (!isCommercialUnit) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Residential",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (!isCommercialUnit) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isCommercialUnit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = if (isCommercialUnit) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { selectedCategory = UnitCategory.COMMERCIAL }
                        .testTag("unit_category_option_commercial")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Storefront,
                            contentDescription = null,
                            tint = if (isCommercialUnit) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Commercial Shop",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isCommercialUnit) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = flatNumber,
                    onValueChange = { flatNumber = it },
                    label = { Text(if (isCommercialUnit) "Shop No (e.g. S-01)" else "Flat No (e.g. 303)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("flat_number_input")
                )
                OutlinedTextField(
                    value = unitSubtitle,
                    onValueChange = { unitSubtitle = it },
                    label = { Text(if (isCommercialUnit) "Shop Type (e.g. Medical)" else "Unit Type (e.g. 2BHK)") },
                    singleLine = true,
                    modifier = Modifier.weight(1.4f)
                )
            }

            OutlinedTextField(
                value = tenantName,
                onValueChange = { tenantName = it },
                label = {
                    Text(
                        if (isCommercialUnit) "Shopkeeper / Business Name (blank for Vacant)"
                        else "Tenant Name (leave blank for Vacant To-Let)"
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("tenant_name_input")
            )

            OutlinedTextField(
                value = tenantPhone,
                onValueChange = { tenantPhone = it },
                label = { Text("WhatsApp Phone") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = monthlyRentText,
                    onValueChange = { monthlyRentText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Rent ₹/mo") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = depositText,
                    onValueChange = { depositText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Deposit ₹") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = pendingText,
                    onValueChange = { pendingText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Due ₹") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }

            if (tenantName.isNotBlank() && (prefillFlat == null || !prefillFlat.isRentSettled)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.22f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Starts as Rent Pending (full rent + bills if Due ₹ is blank) until marked received manually or synced via UPI.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }

            val threeDaysAheadDay = remember { RentDueCalculator.suggestedDueDayInThreeDays() }
            val parsedDueDay = (rentDueDayText.toIntOrNull() ?: 1).coerceIn(1, 31)

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = rentDueDayText,
                    onValueChange = { input ->
                        rentDueDayText = input.filter { ch -> ch.isDigit() }.take(2)
                    },
                    label = { Text("Monthly Rent Due Day (1–31) • Auto-notifies 3 days prior") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("rent_due_day_input")
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val chips = listOf(1, 5, 10, 15, threeDaysAheadDay).distinct()
                    chips.forEach { dayOption ->
                        val selected = parsedDueDay == dayOption
                        val label = if (dayOption == threeDaysAheadDay) {
                            "${RentDueCalculator.formatDayOrdinal(dayOption)} (In 3d)"
                        } else {
                            RentDueCalculator.formatDayOrdinal(dayOption)
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { rentDueDayText = dayOption.toString() }
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = uscNumber,
                onValueChange = { uscNumber = it },
                label = { Text("${discom.shortName} ${discom.consumerIdLabel}") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = prevMeterText,
                    onValueChange = { prevMeterText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Prev Meter") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = currMeterText,
                    onValueChange = { currMeterText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Curr Meter") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = waterBillText,
                    onValueChange = { waterBillText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Water ₹") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = commonElecText,
                    onValueChange = { commonElecText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Common Current ₹") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f).testTag("flat_common_current_input")
                )
            }

            val rentVal = monthlyRentText.toLongOrNull() ?: 0L
            val depositVal = depositText.toLongOrNull() ?: 0L
            val pendingVal = pendingText.toLongOrNull() ?: 0L
            val prevVal = prevMeterText.toLongOrNull() ?: 0L
            val currVal = (currMeterText.toLongOrNull() ?: prevVal).coerceAtLeast(prevVal)
            val waterVal = waterBillText.toLongOrNull() ?: 0L
            val commonElecVal = commonElecText.toLongOrNull() ?: 0L
            val dueDayVal = (rentDueDayText.toIntOrNull() ?: 1).coerceIn(1, 31)

            // Tenant UPI Auto-Pay, Aadhaar KYC & Auto-Allocated Rental Agreement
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
                        Icon(
                            imageVector = Icons.Rounded.QrCode2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Notification Auto-Receive & KYC Documents",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Matches incoming GPay/PhonePe/Bank/SMS notifications by Sender Name & auto-updates Dashboard rent received",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }

                    val hasSenderName = paymentSenderName.trim().length >= 3
                    OutlinedTextField(
                        value = paymentSenderName,
                        onValueChange = { paymentSenderName = it.take(100) },
                        label = { Text("Notification Sender Name (Auto-Update Rent)") },
                        placeholder = {
                            Text(
                                text = tenantName.ifBlank { "e.g. RAMESH KUMAR, Sunita Devi" }
                            )
                        },
                        singleLine = true,
                        trailingIcon = if (hasSenderName) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = "Sender name configured",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        } else null,
                        supportingText = {
                            Text(
                                text = if (hasSenderName) {
                                    "Payments from \"$paymentSenderName\" will auto-update Dashboard rent received"
                                } else {
                                    "Exact sender name shown in GPay/PhonePe/Paytm/Bank SMS notifications (comma-separate multiple names; defaults to Tenant Name)"
                                }
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tenant_sender_name_input")
                    )

                    val upiValid = TenantDocumentManager.isValidUpiId(tenantUpiId)
                    OutlinedTextField(
                        value = tenantUpiId,
                        onValueChange = { tenantUpiId = it.replace(" ", "").take(80) },
                        label = { Text("Tenant UPI ID (Optional, e.g. ananya@okhdfcbank)") },
                        singleLine = true,
                        trailingIcon = if (upiValid) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = "Valid UPI ID",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        } else null,
                        supportingText = {
                            Text(
                                text = if (upiValid) {
                                    "Also linked as backup UPI handle for automatic Dashboard update"
                                } else {
                                    "Optional backup UPI handle (name@bank) for notification matching"
                                }
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tenant_upi_id_input")
                    )

                    // Aadhaar Card Number & Photo
                    val aadhaarValid = TenantDocumentManager.isValidAadhaarNumber(aadhaarNumber)
                    OutlinedTextField(
                        value = aadhaarNumber,
                        onValueChange = { input ->
                            aadhaarNumber = TenantDocumentManager.formatAadhaarNumber(input)
                        },
                        label = { Text("Aadhaar Card Number (12 digits)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        trailingIcon = if (aadhaarValid) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Badge,
                                    contentDescription = "Valid Aadhaar number",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        } else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tenant_aadhaar_input")
                    )

                    if (aadhaarBitmap != null) {
                        Image(
                            bitmap = aadhaarBitmap.asImageBitmap(),
                            contentDescription = "Attached Aadhaar Card preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (effectiveAadhaarDoc.isNotBlank()) MintFixed.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(
                            1.dp,
                            if (effectiveAadhaarDoc.isNotBlank()) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                onPickAadhaarPhoto?.invoke(flatNumber, tenantName)
                            }
                            .testTag("upload_aadhaar_photo_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (effectiveAadhaarDoc.isNotBlank()) Icons.Rounded.CheckCircle else Icons.Rounded.AddAPhoto,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                                Column {
                                    Text(
                                        text = if (effectiveAadhaarDoc.isNotBlank()) {
                                            "Aadhaar Card Attached"
                                        } else {
                                            "Upload Aadhaar Card Photo"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = effectiveAadhaarDoc.ifBlank { "Pick from gallery (zero storage permission)" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Rounded.DocumentScanner,
                                contentDescription = "Pick Aadhaar photo",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Auto-Allocated Rental Agreement Section
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rental_agreement_card")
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
                                    imageVector = Icons.Rounded.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Rental Agreement (Auto-Named from Form)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (allocatedAgreementName.isNotBlank()) {
                                            allocatedAgreementName
                                        } else {
                                            "Fill Unit No & Tenant Name to allocate PDF name"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (allocatedAgreementName.isNotBlank()) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.testTag("rental_agreement_filename")
                                    )
                                }
                            }

                            if (allocatedAgreementName.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { autoGenerateAgreement = !autoGenerateAgreement }
                                ) {
                                    Checkbox(
                                        checked = autoGenerateAgreement,
                                        onCheckedChange = { autoGenerateAgreement = it }
                                    )
                                    Text(
                                        text = "Auto-generate Rental Agreement PDF on save",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            val pdfFile = TenantDocumentManager.generateRentalAgreementPdf(
                                                context = context,
                                                property = property,
                                                flatNumber = flatNumber,
                                                unitCategory = selectedCategory,
                                                unitSubtitle = unitSubtitle,
                                                tenantName = tenantName,
                                                tenantPhone = tenantPhone,
                                                aadhaarNumber = aadhaarNumber,
                                                tenantUpiId = tenantUpiId,
                                                monthlyRent = rentVal,
                                                depositHeld = depositVal,
                                                rentDueDay = dueDayVal,
                                                uscNumber = uscNumber,
                                                ownerName = ownerName
                                            )
                                            if (pdfFile != null) {
                                                agreementStatusNote = "Generated ${pdfFile.name}"
                                                onOpenAgreementPdf?.invoke(pdfFile)
                                                    ?: TenantDocumentManager.openAgreementPdf(context, pdfFile)
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("generate_agreement_pdf_button"),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Preview PDF", style = MaterialTheme.typography.labelMedium)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val pdfFile = TenantDocumentManager.generateRentalAgreementPdf(
                                                context = context,
                                                property = property,
                                                flatNumber = flatNumber,
                                                unitCategory = selectedCategory,
                                                unitSubtitle = unitSubtitle,
                                                tenantName = tenantName,
                                                tenantPhone = tenantPhone,
                                                aadhaarNumber = aadhaarNumber,
                                                tenantUpiId = tenantUpiId,
                                                monthlyRent = rentVal,
                                                depositHeld = depositVal,
                                                rentDueDay = dueDayVal,
                                                uscNumber = uscNumber,
                                                ownerName = ownerName
                                            )
                                            if (pdfFile != null) {
                                                agreementStatusNote = "Ready to share ${pdfFile.name}"
                                                val unitLbl = "${selectedCategory.unitPrefix} $flatNumber"
                                                onShareAgreementPdf?.invoke(pdfFile, tenantName, unitLbl)
                                                    ?: TenantDocumentManager.shareAgreementPdf(context, pdfFile, tenantName, unitLbl)
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("share_agreement_pdf_button"),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Share PDF", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                if (agreementStatusNote.isNotBlank()) {
                                    Text(
                                        text = agreementStatusNote,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // WhatsApp Business Automation & Notification Consent Settings
            val waValidation = remember(whatsappNumber, whatsappCountryCode, tenantPhone) {
                val candidate = whatsappNumber.ifBlank { tenantPhone }
                WhatsAppBillingFormatter.validatePhone(candidate, whatsappCountryCode)
            }
            val waInputBlockingSave = (whatsappOptIn || whatsappNotificationsEnabled) && !waValidation.valid

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    1.dp,
                    if (whatsappNotificationsEnabled && waValidation.valid) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tenant_whatsapp_settings_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Chat,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "WhatsApp Configuration",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Automated PDF rent bills, reminders & payment receipts",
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
                            value = whatsappCountryCode,
                            onValueChange = { input ->
                                val digits = input.filter { it.isDigit() }.take(4)
                                whatsappCountryCode = if (digits.isEmpty()) "+" else "+$digits"
                            },
                            label = { Text("Code") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier
                                .width(88.dp)
                                .testTag("tenant_whatsapp_country_code_input")
                        )
                        OutlinedTextField(
                            value = whatsappNumber,
                            onValueChange = { input ->
                                whatsappNumber = input.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }.take(20)
                            },
                            label = { Text("WhatsApp Mobile Number") },
                            placeholder = { Text("9876543210") },
                            singleLine = true,
                            isError = whatsappNumber.isNotBlank() && !waValidation.valid,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tenant_whatsapp_number_input")
                        )
                    }

                    if (whatsappNumber.isNotBlank() || tenantPhone.isNotBlank()) {
                        Text(
                            text = if (waValidation.valid) {
                                "Validated WhatsApp number: ${waValidation.e164}"
                            } else {
                                waValidation.errorMessage
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (waValidation.valid) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                            modifier = Modifier.testTag("tenant_whatsapp_validation_label")
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val next = !whatsappOptIn
                                whatsappOptIn = next
                                whatsappNotificationsEnabled = next
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "Notification Consent (Opt-In)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Required by Meta policy before sending automated bills",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Switch(
                            checked = whatsappOptIn,
                            onCheckedChange = { checked ->
                                whatsappOptIn = checked
                                whatsappNotificationsEnabled = checked
                            },
                            modifier = Modifier.testTag("tenant_whatsapp_optin_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "Enable WhatsApp Notifications",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (whatsappOptIn) "Master toggle for this tenant" else "Enable tenant consent opt-in first",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Switch(
                            checked = whatsappNotificationsEnabled && whatsappOptIn,
                            enabled = whatsappOptIn,
                            onCheckedChange = { whatsappNotificationsEnabled = it },
                            modifier = Modifier.testTag("tenant_whatsapp_enabled_switch")
                        )
                    }

                    if (whatsappOptIn && whatsappNotificationsEnabled) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = "Individual Notification Preferences",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { whatsappSendBills = !whatsappSendBills },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = whatsappSendBills,
                                onCheckedChange = { whatsappSendBills = it }
                            )
                            Text(
                                text = "Send Monthly PDF Rental Bills",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { whatsappSendReminders = !whatsappSendReminders },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = whatsappSendReminders,
                                onCheckedChange = { whatsappSendReminders = it }
                            )
                            Text(
                                text = "Send Payment & Overdue Reminders (unpaid only)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { whatsappSendReceipts = !whatsappSendReceipts },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = whatsappSendReceipts,
                                onCheckedChange = { whatsappSendReceipts = it }
                            )
                            Text(
                                text = "Send Payment Confirmation Receipts",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val agreementToSave = if (tenantName.isNotBlank()) allocatedAgreementName else ""
                    if (autoGenerateAgreement && agreementToSave.isNotBlank()) {
                        TenantDocumentManager.generateRentalAgreementPdf(
                            context = context,
                            property = property,
                            flatNumber = flatNumber,
                            unitCategory = selectedCategory,
                            unitSubtitle = unitSubtitle,
                            tenantName = tenantName,
                            tenantPhone = tenantPhone,
                            aadhaarNumber = aadhaarNumber,
                            tenantUpiId = tenantUpiId,
                            monthlyRent = rentVal,
                            depositHeld = depositVal,
                            rentDueDay = dueDayVal,
                            uscNumber = uscNumber,
                            ownerName = ownerName
                        )
                    }
                    val effectiveWaNumber = whatsappNumber.trim().ifBlank { tenantPhone.trim() }
                    val effectiveTenantPhone = tenantPhone.trim().ifBlank { effectiveWaNumber }
                    if (onSaveFlatWithKyc != null) {
                        onSaveFlatWithKyc(
                            TenantFormSubmission(
                                existingId = prefillFlat?.id,
                                flatNumber = flatNumber,
                                unitSubtitle = unitSubtitle,
                                tenantName = tenantName,
                                tenantPhone = effectiveTenantPhone,
                                monthlyRent = rentVal,
                                depositHeld = depositVal,
                                uscNumber = uscNumber,
                                pendingAmount = pendingVal,
                                prevMeter = prevVal,
                                currMeter = currVal,
                                waterBill = waterVal,
                                commonElectricityAmount = commonElecVal,
                                rentDueDay = dueDayVal,
                                unitCategory = selectedCategory,
                                aadhaarNumber = aadhaarNumber,
                                aadhaarDocName = effectiveAadhaarDoc,
                                rentalAgreementName = agreementToSave,
                                tenantUpiId = tenantUpiId.trim().lowercase(),
                                paymentSenderName = paymentSenderName.trim(),
                                generateAgreementPdf = autoGenerateAgreement,
                                whatsappCountryCode = WhatsAppBillingFormatter.normalizeCountryCode(whatsappCountryCode),
                                whatsappNumber = effectiveWaNumber,
                                whatsappOptIn = whatsappOptIn,
                                whatsappNotificationsEnabled = whatsappNotificationsEnabled && whatsappOptIn,
                                whatsappSendBills = whatsappSendBills,
                                whatsappSendReminders = whatsappSendReminders,
                                whatsappSendReceipts = whatsappSendReceipts
                            )
                        )
                    } else {
                        onSaveFlat(
                            prefillFlat?.id,
                            flatNumber,
                            unitSubtitle,
                            tenantName,
                            effectiveTenantPhone,
                            rentVal,
                            depositVal,
                            uscNumber,
                            pendingVal,
                            prevVal,
                            currVal,
                            waterVal,
                            commonElecVal,
                            dueDayVal,
                            selectedCategory
                        )
                    }
                },
                enabled = flatNumber.isNotBlank() && rentVal >= 0L && !waInputBlockingSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_flat_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(
                    text = when {
                        prefillFlat == null && isCommercialUnit -> "Save Commercial Shop"
                        prefillFlat == null -> "Save Flat to Property"
                        prefillFlat.flatStatusEnum == FlatStatus.VACANT -> "Assign Tenant & Activate"
                        isCommercialUnit -> "Save Shop Changes"
                        else -> "Save Flat Changes"
                    },
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CashFlowDetailSheet(
    entry: CashFlowEntry,
    onShareReceipt: () -> Unit,
    onDeleteEntry: () -> Unit,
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
                Text("Cash Flow Transaction", style = MaterialTheme.typography.titleLarge)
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
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(entry.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = formatInr(entry.amount, showPlus = entry.inflow),
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (entry.inflow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    InfoPairLine("Category / Mode:", entry.categoryBadge)
                    InfoPairLine("Timestamp:", entry.timeLabel)
                    InfoPairLine("Proof / Reference:", entry.proofLabel)
                    InfoPairLine("Billing Cycle:", entry.cycleMonth.ifBlank { currentCycleMonthLabel() })
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDeleteEntry,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Remove")
                }
                Button(
                    onClick = onShareReceipt,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share Receipt")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TenantStatementSheet(
    flat: FlatUnit,
    property: PropertyConfig,
    cashFlows: List<CashFlowEntry>,
    onEditFlat: () -> Unit,
    onCollectRent: () -> Unit,
    onOpenMeterBreakdown: () -> Unit,
    onShareStatement: () -> Unit,
    onDismiss: () -> Unit,
    ownerName: String = "",
    onOpenAgreementPdf: ((File) -> Unit)? = null,
    onShareAgreementPdf: ((File, String, String) -> Unit)? = null,
    onSaveWhatsAppConfig: ((countryCode: String, mobileNumber: String, notificationConsent: Boolean) -> Unit)? = null,
    onOpenWhatsAppSettings: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val matchingFlows = remember(flat.id, cashFlows) {
        cashFlows.filter { cf ->
            cf.title.contains(flat.flatNumber, ignoreCase = true) ||
                (flat.tenantName.isNotBlank() && cf.title.contains(flat.tenantName, ignoreCase = true))
        }
    }
    val aadhaarBitmap = remember(flat.aadhaarDocName) {
        TenantDocumentManager.loadAadhaarBitmap(context, flat.aadhaarDocName)
    }
    val agreementName = remember(flat.rentalAgreementName, flat.flatNumber, flat.tenantName, flat.unitCategory) {
        flat.rentalAgreementName.ifBlank {
            if (flat.tenantName.isNotBlank()) {
                TenantDocumentManager.allocateRentalAgreementFileName(
                    flat.unitCategoryEnum,
                    flat.flatNumber,
                    flat.tenantName
                )
            } else ""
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber} Statement",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "${flat.tenantName} • ${property.name}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Row {
                    IconButton(onClick = onEditFlat) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit Flat")
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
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
                    InfoPairLine("Monthly Rent:", formatInr(flat.monthlyRent))
                    InfoPairLine("Security Deposit Held:", formatInr(flat.depositHeld))
                    InfoPairLine("Pending Dues:", formatInr(flat.pendingAmount))
                    InfoPairLine("Advance Credit:", formatInr(flat.advanceAmount))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    InfoPairLine("Electricity (${flat.unitsConsumed}U):", formatInr(flat.electricityBillAmount))
                    if (flat.commonElectricityAmount > 0L) {
                        InfoPairLine("Common Current Bill:", formatInr(flat.commonElectricityAmount))
                    }
                    InfoPairLine("Water Charges:", formatInr(flat.waterBillAmount))
                    InfoPairLine("Total Monthly Cycle Bill:", formatInr(flat.totalPayableBill))
                }
            }

            // Tenant KYC, Aadhaar, UPI Auto-Pay & Rental Agreement Card
            if (flat.tenantName.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("statement_kyc_upi_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "TENANT KYC, UPI AUTO-PAY & RENTAL AGREEMENT",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        InfoPairLine(
                            "Aadhaar Card:",
                            when {
                                flat.aadhaarNumber.isNotBlank() -> TenantDocumentManager.maskAadhaarNumber(flat.aadhaarNumber)
                                flat.aadhaarDocName.isNotBlank() -> "Photo Attached"
                                else -> "Not added (tap Edit)"
                            }
                        )
                        InfoPairLine(
                            "Notification Sender:",
                            flat.paymentSenderName.ifBlank { "${flat.tenantName} (default)" }
                        )
                        InfoPairLine(
                            "Tenant UPI ID:",
                            flat.tenantUpiId.ifBlank { "Not linked (tap Edit)" }
                        )
                        if (agreementName.isNotBlank()) {
                            InfoPairLine("Agreement PDF:", agreementName)
                        }
                        if (aadhaarBitmap != null) {
                            Image(
                                bitmap = aadhaarBitmap.asImageBitmap(),
                                contentDescription = "Tenant Aadhaar Card photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(100.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                        }
                        if (agreementName.isNotBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val file = TenantDocumentManager.ensureAgreementPdfForFlat(
                                            context = context,
                                            property = property,
                                            flat = flat,
                                            ownerName = ownerName
                                        )
                                        if (file != null) {
                                            onOpenAgreementPdf?.invoke(file)
                                                ?: TenantDocumentManager.openAgreementPdf(context, file)
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("statement_preview_agreement_button"),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Agreement PDF", style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(
                                    onClick = {
                                        val file = TenantDocumentManager.ensureAgreementPdfForFlat(
                                            context = context,
                                            property = property,
                                            flat = flat,
                                            ownerName = ownerName
                                        )
                                        if (file != null) {
                                            val unitLbl = "${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber}"
                                            onShareAgreementPdf?.invoke(file, flat.tenantName, unitLbl)
                                                ?: TenantDocumentManager.shareAgreementPdf(context, file, flat.tenantName, unitLbl)
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("statement_share_agreement_button"),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Share Lease", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            // WhatsApp Configuration Section (directly editable & persisted to tenant Firestore document)
            if (flat.tenantName.isNotBlank()) {
                var profileCountryCode by remember(flat.id, flat.whatsappCountryCode) {
                    mutableStateOf(flat.whatsappCountryCode.ifBlank { "+91" })
                }
                var profileMobileNumber by remember(flat.id, flat.whatsappNumber, flat.tenantPhone) {
                    mutableStateOf(flat.whatsappNumber.ifBlank { flat.tenantPhone })
                }
                var profileConsent by remember(flat.id, flat.whatsappOptIn) {
                    mutableStateOf(flat.whatsappOptIn)
                }

                val profileWaValidation = remember(profileMobileNumber, profileCountryCode) {
                    WhatsAppBillingFormatter.validatePhone(profileMobileNumber, profileCountryCode)
                }
                val normalizedInitialCode = WhatsAppBillingFormatter.normalizeCountryCode(
                    flat.whatsappCountryCode.ifBlank { "+91" }
                )
                val normalizedCurrentCode = WhatsAppBillingFormatter.normalizeCountryCode(profileCountryCode)
                val initialNumber = flat.whatsappNumber.ifBlank { flat.tenantPhone }.trim()
                val hasUnsavedWaChanges = normalizedCurrentCode != normalizedInitialCode ||
                    profileMobileNumber.trim() != initialNumber ||
                    profileConsent != flat.whatsappOptIn
                val canSaveWaConfig = onSaveWhatsAppConfig != null &&
                    hasUnsavedWaChanges &&
                    (!profileConsent || profileWaValidation.valid)

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        1.dp,
                        if (profileConsent && profileWaValidation.valid) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tenant_profile_whatsapp_config_card")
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
                                    imageVector = Icons.Rounded.Chat,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "WhatsApp Configuration",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Automated PDF rent bills & payment notifications",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = if (flat.whatsappOptIn && flat.validatedWhatsAppE164 != null) {
                                    MintFixed.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                }
                            ) {
                                Text(
                                    text = if (flat.whatsappOptIn && flat.validatedWhatsAppE164 != null) "Active" else "Off",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (flat.whatsappOptIn && flat.validatedWhatsAppE164 != null) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = profileCountryCode,
                                onValueChange = { input ->
                                    val digits = input.filter { it.isDigit() }.take(4)
                                    profileCountryCode = if (digits.isEmpty()) "+" else "+$digits"
                                },
                                label = { Text("Code") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier
                                    .width(88.dp)
                                    .testTag("profile_whatsapp_country_code_input")
                            )
                            OutlinedTextField(
                                value = profileMobileNumber,
                                onValueChange = { input ->
                                    profileMobileNumber = input.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }.take(20)
                                },
                                label = { Text("Mobile Number") },
                                placeholder = { Text("9876543210") },
                                singleLine = true,
                                isError = profileMobileNumber.isNotBlank() && !profileWaValidation.valid,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("profile_whatsapp_mobile_number_input")
                            )
                        }

                        if (profileMobileNumber.isNotBlank() || profileConsent) {
                            Text(
                                text = if (profileWaValidation.valid) {
                                    "Validated WhatsApp number: ${profileWaValidation.e164}"
                                } else {
                                    profileWaValidation.errorMessage
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (profileWaValidation.valid) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.error
                                },
                                modifier = Modifier.testTag("profile_whatsapp_validation_label")
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { profileConsent = !profileConsent }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "Notification Consent",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Tenant agrees to receive WhatsApp rent bills & reminders",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            Switch(
                                checked = profileConsent,
                                onCheckedChange = { profileConsent = it },
                                modifier = Modifier.testTag("profile_whatsapp_consent_switch")
                            )
                        }

                        if (onSaveWhatsAppConfig != null) {
                            Button(
                                onClick = {
                                    onSaveWhatsAppConfig(
                                        normalizedCurrentCode,
                                        profileMobileNumber.trim(),
                                        profileConsent
                                    )
                                },
                                enabled = canSaveWaConfig,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("profile_save_whatsapp_config_button"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = if (hasUnsavedWaChanges) "Save WhatsApp Configuration" else "WhatsApp Configuration Saved",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                        if (onOpenWhatsAppSettings != null) {
                            OutlinedButton(
                                onClick = onOpenWhatsAppSettings,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("profile_open_whatsapp_settings_screen_button"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open Full WhatsApp Settings")
                            }
                        }
                    }
                }
            }

            if (flat.uscNumber.isNotBlank()) {
                val stmtDiscom = remember(property.electricityBoardId, property.electricityState, property.address, property.name) {
                    IndiaElectricityCatalog.resolveForProperty(property)
                }
                OutlinedButton(
                    onClick = onOpenMeterBreakdown,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.ElectricBolt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Edit Meter & ${stmtDiscom.shortName} Tariff (${stmtDiscom.consumerIdLabel} #${flat.uscNumber})")
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "RECENT PAYMENT HISTORY",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                if (matchingFlows.isEmpty()) {
                    Text(
                        text = "No settled transactions logged for Flat ${flat.flatNumber} in this view.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    matchingFlows.forEach { cf ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cf.timeLabel, style = MaterialTheme.typography.labelMedium)
                                    Text("${cf.categoryBadge} • ${cf.proofLabel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                }
                                Text(
                                    text = formatInr(cf.amount, showPlus = cf.inflow),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onShareStatement,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share Bill")
                }
                Button(
                    onClick = onCollectRent,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Record Payment")
                }
            }
        }
    }
}

@Composable
private fun InfoPairLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
        Text(value, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}
