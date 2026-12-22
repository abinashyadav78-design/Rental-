package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storefront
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyConfig
import com.example.data.model.UnitCategory
import com.example.notifications.RentDueCalculator
import com.example.ui.theme.AiAccentIndigo
import com.example.ui.theme.HeroEmeraldStart
import com.example.ui.theme.MintFixed
import com.example.ui.theme.OnMintFixed
import com.example.ui.theme.OnSoftLavenderBadge
import com.example.ui.theme.SoftLavenderBadge
import com.example.ui.theme.SoftMintBadge
import com.example.util.AgreementRenderInput
import com.example.util.TenantAgreementDetails
import com.example.util.TenantAgreementProfileStore
import com.example.util.TenantDocumentManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RentalAgreementSheet(
    flat: FlatUnit,
    property: PropertyConfig,
    onEmitMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isCommercial = flat.unitCategoryEnum == UnitCategory.COMMERCIAL
    val accentColor = if (isCommercial) AiAccentIndigo else HeroEmeraldStart
    val dueDay = remember(flat.nextDueLabel) {
        RentDueCalculator.parseRentDueDay(flat.nextDueLabel)
    }

    val initialDetails = remember(flat.id, flat.flatNumber, flat.unitCategory, property.id) {
        TenantAgreementProfileStore.loadForUnit(
            context = context,
            propertyId = property.id,
            flatId = flat.id,
            unitCategory = flat.unitCategoryEnum,
            flatNumber = flat.flatNumber
        )
    }

    var executionDate by remember(flat.id) { mutableStateOf(initialDetails.executionDate) }
    var commencementDate by remember(flat.id) { mutableStateOf(initialDetails.commencementDate) }
    var durationMonthsText by remember(flat.id) { mutableStateOf(initialDetails.durationMonths.toString()) }
    var tenantAge by remember(flat.id) { mutableStateOf(initialDetails.tenantAge) }
    var tenantOccupation by remember(flat.id) {
        mutableStateOf(
            initialDetails.tenantOccupation.ifBlank { if (isCommercial) "Business" else "" }
        )
    }
    var tenantFatherName by remember(flat.id) { mutableStateOf(initialDetails.tenantFatherName) }
    var businessName by remember(flat.id) {
        mutableStateOf(
            initialDetails.businessName.ifBlank {
                if (isCommercial) flat.unitSubtitle.ifBlank { flat.tenantName } else ""
            }
        )
    }
    var tenantPermanentAddress by remember(flat.id) { mutableStateOf(initialDetails.tenantPermanentAddress) }
    var landlordDetails by remember(flat.id) { mutableStateOf(initialDetails.landlordDetails) }
    var propertyAddress by remember(flat.id) { mutableStateOf(initialDetails.propertyAddress) }
    var showOwnerOverride by remember { mutableStateOf(false) }
    var selectedPreviewPage by remember { mutableIntStateOf(0) }
    var isWorking by remember { mutableStateOf(false) }
    var pendingSaveFile by remember { mutableStateOf<File?>(null) }

    val currentDetails = remember(
        executionDate,
        commencementDate,
        durationMonthsText,
        tenantAge,
        tenantOccupation,
        tenantFatherName,
        businessName,
        tenantPermanentAddress,
        landlordDetails,
        propertyAddress
    ) {
        TenantAgreementDetails(
            executionDate = executionDate.trim().ifBlank { TenantAgreementProfileStore.todayDateString() },
            commencementDate = commencementDate.trim().ifBlank {
                executionDate.trim().ifBlank { TenantAgreementProfileStore.todayDateString() }
            },
            durationMonths = (durationMonthsText.toIntOrNull() ?: 11).coerceIn(1, 120),
            tenantAge = tenantAge.trim(),
            tenantOccupation = tenantOccupation.trim(),
            tenantFatherName = tenantFatherName.trim(),
            businessName = businessName.trim(),
            tenantPermanentAddress = tenantPermanentAddress.trim(),
            landlordDetails = landlordDetails.trim().ifBlank { TenantAgreementProfileStore.DEFAULT_LANDLORD_DETAILS },
            propertyAddress = propertyAddress.trim().ifBlank { TenantAgreementProfileStore.DEFAULT_PROPERTY_ADDRESS }
        )
    }

    val renderInput = remember(flat, property, dueDay, currentDetails) {
        AgreementRenderInput(
            property = property,
            flatNumber = flat.flatNumber,
            unitCategory = flat.unitCategoryEnum,
            unitSubtitle = flat.unitSubtitle,
            tenantName = flat.tenantName,
            tenantPhone = flat.effectiveWhatsAppNumberRaw.ifBlank { flat.tenantPhone },
            aadhaarNumber = flat.aadhaarNumber,
            monthlyRent = flat.monthlyRent,
            depositHeld = flat.depositHeld,
            rentDueDay = dueDay,
            details = currentDetails
        )
    }

    val previewPages = remember(renderInput) {
        TenantDocumentManager.buildAgreementPagesPreview(renderInput)
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { targetUri ->
        val source = pendingSaveFile
        pendingSaveFile = null
        if (targetUri != null && source != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    TenantDocumentManager.copyFileToUri(context, source, targetUri)
                }
                if (ok) {
                    onEmitMessage("Saved 3-page Rental Agreement PDF to device")
                } else {
                    onEmitMessage("Could not save Rental Agreement PDF")
                }
            }
        }
    }

    fun persistAndGenerate(onReady: (File) -> Unit) {
        if (isWorking) return
        isWorking = true
        scope.launch {
            val file = withContext(Dispatchers.IO) {
                TenantAgreementProfileStore.saveForUnit(
                    context = context,
                    propertyId = property.id,
                    flatId = flat.id,
                    unitCategory = flat.unitCategoryEnum,
                    flatNumber = flat.flatNumber,
                    details = currentDetails
                )
                TenantDocumentManager.generateRentalAgreementPdf(context, renderInput)
            }
            isWorking = false
            if (file != null) {
                onReady(file)
            } else {
                onEmitMessage("Could not generate Rental Agreement PDF")
            }
        }
    }

    val unitLabel = "${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber}"
    val dueOrdinal = RentDueCalculator.formatDayOrdinal(dueDay)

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
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isCommercial) SoftLavenderBadge else SoftMintBadge),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isCommercial) Icons.Rounded.Storefront else Icons.Rounded.Apartment,
                            contentDescription = null,
                            tint = if (isCommercial) OnSoftLavenderBadge else OnMintFixed,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isCommercial) "Commercial Rental Agreement" else "Residential Rental Agreement",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$unitLabel • ${flat.tenantName} • ${if (isCommercial) "13 Clauses" else "15 Clauses"} (3 Pages)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("agreement_sheet_close_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close Rental Agreement")
                }
            }

            // Auto-filled Tenant Details Summary Card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isCommercial) SoftLavenderBadge.copy(alpha = 0.45f) else MintFixed.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f)),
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
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Auto-Filled from Tenant Ledger",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Monthly Rent", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            Text(
                                text = "${formatInr(flat.monthlyRent)} / mo (by $dueOrdinal)",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Security Deposit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            Text(
                                text = formatInr(flat.depositHeld),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Mobile / Cell No.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            Text(
                                text = flat.effectiveWhatsAppNumberRaw.ifBlank { "Not entered" },
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Aadhaar No.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            Text(
                                text = TenantDocumentManager.formatAadhaarNumber(flat.aadhaarNumber).ifBlank { "Blank line on PDF" },
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Editable Legal Particulars
            Text(
                text = "Agreement Particulars & Stamp Paper Dates",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = executionDate,
                    onValueChange = { executionDate = it.take(24) },
                    label = { Text("Execution Date") },
                    placeholder = { Text("dd/MM/yyyy") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("agreement_execution_date_input")
                )
                OutlinedTextField(
                    value = commencementDate,
                    onValueChange = { commencementDate = it.take(24) },
                    label = { Text("Tenancy Start Date") },
                    placeholder = { Text("dd/MM/yyyy") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("agreement_commencement_date_input")
                )
            }

            if (isCommercial) {
                OutlinedTextField(
                    value = businessName,
                    onValueChange = { businessName = it.take(80) },
                    label = { Text("Business / Firm Name (M/S.)") },
                    placeholder = { Text("e.g. Sri Sai Medical & General Stores") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("agreement_business_name_input")
                )
            }

            OutlinedTextField(
                value = tenantFatherName,
                onValueChange = { tenantFatherName = it.take(80) },
                label = {
                    Text(if (isCommercial) "Proprietor Father's Name (S/O)" else "Father's / Husband's Name (S/O, optional)")
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("agreement_father_name_input")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = tenantAge,
                    onValueChange = { tenantAge = it.filter { ch -> ch.isDigit() }.take(3) },
                    label = { Text("Tenant Age") },
                    placeholder = { Text("e.g. 32") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(0.9f)
                        .testTag("agreement_tenant_age_input")
                )
                OutlinedTextField(
                    value = tenantOccupation,
                    onValueChange = { tenantOccupation = it.take(40) },
                    label = { Text("Occupation") },
                    placeholder = { Text(if (isCommercial) "Business" else "e.g. Pvt. Employee") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("agreement_tenant_occupation_input")
                )
                OutlinedTextField(
                    value = durationMonthsText,
                    onValueChange = { durationMonthsText = it.filter { ch -> ch.isDigit() }.take(2) },
                    label = { Text("Months") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(0.8f)
                        .testTag("agreement_duration_months_input")
                )
            }

            OutlinedTextField(
                value = tenantPermanentAddress,
                onValueChange = { tenantPermanentAddress = it.take(180) },
                label = { Text("Tenant Resident / Permanent House Address (R/o.)") },
                placeholder = { Text("e.g. H.No. 4-12, Malkajgiri, Hyderabad") },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("agreement_tenant_address_input")
            )

            // Optional collapsible Owner / Property Recital Override
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showOwnerOverride = !showOwnerOverride }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Landlord & Property Recital (Pre-Filled)",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "SRI. M. ABINASH YADAV • House No.7-60/11, Malkajgiri",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = if (showOwnerOverride) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = "Toggle Landlord Details",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                    AnimatedVisibility(visible = showOwnerOverride) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = landlordDetails,
                                onValueChange = { landlordDetails = it },
                                label = { Text("Landlord / Owner Particulars") },
                                minLines = 3,
                                maxLines = 5,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = propertyAddress,
                                onValueChange = { propertyAddress = it },
                                label = { Text("Said Property Address") },
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // Live 3-Page Legal Document Preview
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Live 3-Page Agreement Preview",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    previewPages.forEachIndexed { idx, page ->
                        val selected = selectedPreviewPage == idx
                        Surface(
                            shape = CircleShape,
                            color = if (selected) accentColor else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { selectedPreviewPage = idx }
                                .testTag("agreement_preview_page_tab_${page.pageNumber}")
                        ) {
                            Text(
                                text = "Page ${page.pageNumber}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                val activePage = previewPages.getOrElse(selectedPreviewPage) { previewPages.first() }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = activePage.title,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = accentColor
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (activePage.pageNumber == 1) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        border = BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(72.dp)
                                            .testTag("agreement_bond_paper_space_indicator")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "₹50 Bond / Non-Judicial Stamp Paper Area\n(Top ~5.5 in reserved automatically on PDF Page 1)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = activePage.content,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = FontFamily.Serif,
                                        lineHeight = 18.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Primary Action Buttons
            Button(
                onClick = {
                    persistAndGenerate { file ->
                        val opened = TenantDocumentManager.openAgreementPdf(context, file)
                        if (opened) {
                            onEmitMessage("Generated 3-page Rental Agreement for ${flat.tenantName}")
                        } else {
                            onEmitMessage("PDF saved: ${file.name}")
                        }
                    }
                },
                enabled = !isWorking,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("agreement_view_pdf_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.PictureAsPdf,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isWorking) "Generating PDF..." else "Generate & View 3-Page PDF",
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        persistAndGenerate { file ->
                            val shared = TenantDocumentManager.shareAgreementPdf(
                                context = context,
                                file = file,
                                tenantName = flat.tenantName,
                                unitLabel = unitLabel
                            )
                            if (!shared) {
                                onEmitMessage("No app available to share Rental Agreement PDF")
                            }
                        }
                    },
                    enabled = !isWorking,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("agreement_share_pdf_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Share PDF", style = MaterialTheme.typography.labelMedium)
                }

                OutlinedButton(
                    onClick = {
                        persistAndGenerate { file ->
                            pendingSaveFile = file
                            savePdfLauncher.launch(file.name)
                        }
                    },
                    enabled = !isWorking,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("agreement_save_pdf_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Save PDF", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
fun AddTenantRentalAgreementSection(
    property: PropertyConfig,
    prefillFlatId: String?,
    selectedCategory: UnitCategory,
    flatNumber: String,
    unitSubtitle: String,
    tenantName: String,
    tenantPhone: String,
    aadhaarNumber: String,
    monthlyRent: Long,
    depositHeld: Long,
    rentDueDay: Int,
    autoGenerateAgreement: Boolean,
    onAutoGenerateChange: (Boolean) -> Unit,
    draft: TenantAgreementDetails,
    onDraftChange: (TenantAgreementDetails) -> Unit,
    onOpenAgreementPdf: ((File) -> Unit)? = null,
    onShareAgreementPdf: ((File, String, String) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isCommercialUnit = selectedCategory == UnitCategory.COMMERCIAL
    var isPreviewing by remember { mutableStateOf(false) }

    val effectiveOccupation = draft.tenantOccupation.trim().ifBlank {
        if (isCommercialUnit) "Business" else ""
    }
    val effectiveBusinessName = draft.businessName.trim().ifBlank {
        if (isCommercialUnit) unitSubtitle.trim().ifBlank { tenantName.trim() } else ""
    }
    val resolvedDuration = draft.durationMonths.coerceIn(1, 120)

    fun generatePreview(shareAfter: Boolean) {
        if (flatNumber.isBlank() || tenantName.isBlank() || isPreviewing) return
        isPreviewing = true
        scope.launch {
            val normalizedDraft = draft.copy(
                executionDate = draft.executionDate.trim().ifBlank { TenantAgreementProfileStore.todayDateString() },
                commencementDate = draft.commencementDate.trim().ifBlank { TenantAgreementProfileStore.todayDateString() },
                durationMonths = resolvedDuration,
                tenantOccupation = effectiveOccupation,
                businessName = effectiveBusinessName
            )
            val pdfFile = withContext(Dispatchers.IO) {
                TenantAgreementProfileStore.saveForUnit(
                    context = context,
                    propertyId = property.id,
                    flatId = prefillFlatId,
                    unitCategory = selectedCategory,
                    flatNumber = flatNumber,
                    details = normalizedDraft
                )
                TenantDocumentManager.generateRentalAgreementPdf(
                    context = context,
                    input = AgreementRenderInput(
                        property = property,
                        flatNumber = flatNumber,
                        unitCategory = selectedCategory,
                        unitSubtitle = unitSubtitle,
                        tenantName = tenantName,
                        tenantPhone = tenantPhone,
                        aadhaarNumber = aadhaarNumber,
                        monthlyRent = monthlyRent,
                        depositHeld = depositHeld,
                        rentDueDay = rentDueDay,
                        details = normalizedDraft
                    )
                )
            }
            isPreviewing = false
            if (pdfFile != null) {
                val unitLabel = "${selectedCategory.unitPrefix} ${flatNumber.trim()}"
                if (shareAfter) {
                    if (onShareAgreementPdf != null) {
                        onShareAgreementPdf(pdfFile, tenantName.trim(), unitLabel)
                    } else {
                        TenantDocumentManager.shareAgreementPdf(context, pdfFile, tenantName.trim(), unitLabel)
                    }
                } else {
                    if (onOpenAgreementPdf != null) {
                        onOpenAgreementPdf(pdfFile)
                    } else {
                        TenantDocumentManager.openAgreementPdf(context, pdfFile)
                    }
                }
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (autoGenerateAgreement) MintFixed.copy(alpha = 0.36f) else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            if (autoGenerateAgreement) MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tenant_auto_agreement_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Description,
                    contentDescription = "Auto-Fill Rental Agreement",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isCommercialUnit) {
                            "Commercial Rental Agreement (Auto-Fill)"
                        } else {
                            "Residential Rental Agreement (Auto-Fill)"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isCommercialUnit) {
                            "3-Page Commercial PDF (13 Clauses) • Auto-fills Name, M/S, Rent, Deposit, Aadhaar & Dates"
                        } else {
                            "3-Page Residential PDF (15 Clauses) • Auto-fills Name, Rent, Deposit, Aadhaar & 11-Month Terms"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                androidx.compose.material3.Switch(
                    checked = autoGenerateAgreement,
                    onCheckedChange = onAutoGenerateChange,
                    modifier = Modifier.testTag("tenant_auto_agreement_switch")
                )
            }

            if (autoGenerateAgreement) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "Auto-Filled from Tenant Form:",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Tenant: ${tenantName.ifBlank { "Enter name above" }} • " +
                                "${selectedCategory.unitPrefix} ${flatNumber.ifBlank { "—" }} • " +
                                "Rent: ${formatInr(monthlyRent)}/mo (by ${RentDueCalculator.formatDayOrdinal(rentDueDay)}) • " +
                                "Deposit: ${formatInr(depositHeld)} • $resolvedDuration Months",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draft.executionDate,
                        onValueChange = { onDraftChange(draft.copy(executionDate = it.take(24))) },
                        label = { Text("Agreement Date") },
                        placeholder = { Text("dd/MM/yyyy") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = draft.commencementDate,
                        onValueChange = { onDraftChange(draft.copy(commencementDate = it.take(24))) },
                        label = { Text("Tenancy Start") },
                        placeholder = { Text("dd/MM/yyyy") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (isCommercialUnit) {
                    OutlinedTextField(
                        value = draft.businessName,
                        onValueChange = { onDraftChange(draft.copy(businessName = it.take(80))) },
                        label = { Text("Business / Firm Name (M/S.)") },
                        placeholder = { Text(unitSubtitle.ifBlank { "e.g. Sri Sai Medicals" }) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = draft.tenantFatherName,
                    onValueChange = { onDraftChange(draft.copy(tenantFatherName = it.take(80))) },
                    label = {
                        Text(if (isCommercialUnit) "Proprietor Father's Name (S/O)" else "Father's Name (S/O, optional)")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draft.tenantAge,
                        onValueChange = { onDraftChange(draft.copy(tenantAge = it.filter { ch -> ch.isDigit() }.take(3))) },
                        label = { Text("Age") },
                        placeholder = { Text("e.g. 32") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.85f)
                    )
                    OutlinedTextField(
                        value = draft.tenantOccupation,
                        onValueChange = { onDraftChange(draft.copy(tenantOccupation = it.take(40))) },
                        label = { Text("Occupation") },
                        placeholder = { Text(if (isCommercialUnit) "Business" else "Pvt. Employee") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = draft.durationMonths.toString(),
                        onValueChange = { raw ->
                            val parsed = raw.filter { ch -> ch.isDigit() }.take(2).toIntOrNull()
                            if (parsed != null && parsed in 1..99) {
                                onDraftChange(draft.copy(durationMonths = parsed))
                            }
                        },
                        label = { Text("Months") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.85f)
                    )
                }

                OutlinedTextField(
                    value = draft.tenantPermanentAddress,
                    onValueChange = { onDraftChange(draft.copy(tenantPermanentAddress = it.take(180))) },
                    label = { Text("Tenant Permanent / Home Address (R/o.)") },
                    placeholder = { Text("e.g. H.No. 4-12, Malkajgiri, Hyderabad") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { generatePreview(shareAfter = false) },
                        enabled = flatNumber.isNotBlank() && tenantName.isNotBlank() && !isPreviewing,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("add_tenant_preview_agreement_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isPreviewing) "Preparing..." else "Preview PDF",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }

                    OutlinedButton(
                        onClick = { generatePreview(shareAfter = true) },
                        enabled = flatNumber.isNotBlank() && tenantName.isNotBlank() && !isPreviewing,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("add_tenant_share_agreement_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Share PDF", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
