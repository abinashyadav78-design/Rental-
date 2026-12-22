package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Domain
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.IndiaElectricityCatalog
import com.example.data.model.PropertyConfig
import com.example.data.model.PropertyUnitType
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.EmeraldHeroCard

@Composable
fun FirstPropertyOnboardingScreen(
    ownerDisplayName: String? = null,
    isSaving: Boolean = false,
    errorMessage: String? = null,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    initialPropertyName: String = "",
    initialSubTitle: String = "",
    initialAddress: String = "",
    initialBudgetText: String = "",
    initialRentTargetText: String = "",
    initialUpiId: String = "",
    initialUnitType: PropertyUnitType = PropertyUnitType.BOTH,
    onSaveProperty: (
        name: String,
        subTitle: String,
        address: String,
        monthlyBudget: Long,
        rentTarget: Long,
        upiId: String,
        propertyUnitType: PropertyUnitType
    ) -> Unit,
    onSignOut: (() -> Unit)? = null
) {
    var propertyName by rememberSaveable { mutableStateOf(initialPropertyName) }
    var subTitle by rememberSaveable { mutableStateOf(initialSubTitle) }
    var address by rememberSaveable { mutableStateOf(initialAddress) }
    var budgetText by rememberSaveable { mutableStateOf(initialBudgetText) }
    var targetText by rememberSaveable { mutableStateOf(initialRentTargetText) }
    var upiId by rememberSaveable { mutableStateOf(initialUpiId) }
    var selectedUnitTypeName by rememberSaveable { mutableStateOf(initialUnitType.name) }
    var showNameError by rememberSaveable { mutableStateOf(false) }

    val selectedUnitType = remember(selectedUnitTypeName) {
        PropertyUnitType.fromRaw(selectedUnitTypeName)
    }

    val detectedDiscom = remember(propertyName, subTitle, address) {
        if (address.trim().length >= 3 || propertyName.trim().length >= 3) {
            val resolved = IndiaElectricityCatalog.resolveForProperty(
                PropertyConfig(name = propertyName, subTitle = subTitle, address = address)
            )
            if (resolved.id != IndiaElectricityCatalog.ALL_INDIA_STANDARD.id) resolved else null
        } else {
            null
        }
    }

    val firstName = remember(ownerDisplayName) {
        ownerDisplayName
            ?.trim()
            ?.takeIf { it.isNotBlank() && !it.startsWith("+") && !it.contains("@") }
            ?.substringBefore(" ")
    }

    val submitForm = {
        val trimmedName = propertyName.trim()
        if (trimmedName.isEmpty()) {
            showNameError = true
        } else {
            showNameError = false
            onSaveProperty(
                trimmedName,
                subTitle.trim().ifBlank { trimmedName },
                address.trim(),
                budgetText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
                targetText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
                upiId.trim(),
                selectedUnitType
            )
        }
    }

    AtmosphericBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 600.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                        .navigationBarsPadding(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Top brand header & optional Sign Out action
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                shadowElevation = 2.dp,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_estate_ledger_logo),
                                    contentDescription = "Rent Hisab logo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            }
                            Column {
                                Text(
                                    text = "Rent Hisab",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "First-Time Setup",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        if (onSignOut != null) {
                            TextButton(
                                onClick = onSignOut,
                                enabled = !isSaving,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("onboarding_sign_out_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.roundedLogoutSafe(),
                                    contentDescription = "Sign out",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Sign Out",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    // Emerald Hero Welcome Card
                    EmeraldHeroCard(cornerRadius = 22.dp) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = if (firstName != null) {
                                        "Welcome, $firstName"
                                    } else {
                                        "Welcome! Let's get started"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                            Text(
                                text = "Add New Property",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Choose whether your property is Residential, Commercial, or Both and enter your building details to open your dashboard.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.90f)
                            )
                        }
                    }

                    // Step 1: Property Category Selector
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        shadowElevation = 2.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Property Category *",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Select the type of units in this building",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PropertyCategoryOptionCard(
                                    type = PropertyUnitType.RESIDENTIAL_ONLY,
                                    subtitle = "Flats & Homes",
                                    icon = Icons.Rounded.Apartment,
                                    selected = selectedUnitType == PropertyUnitType.RESIDENTIAL_ONLY,
                                    enabled = !isSaving,
                                    onClick = { selectedUnitTypeName = PropertyUnitType.RESIDENTIAL_ONLY.name },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("onboarding_property_type_residential_only")
                                )
                                PropertyCategoryOptionCard(
                                    type = PropertyUnitType.COMMERCIAL_ONLY,
                                    subtitle = "Shops & Offices",
                                    icon = Icons.Rounded.Storefront,
                                    selected = selectedUnitType == PropertyUnitType.COMMERCIAL_ONLY,
                                    enabled = !isSaving,
                                    onClick = { selectedUnitTypeName = PropertyUnitType.COMMERCIAL_ONLY.name },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("onboarding_property_type_commercial_only")
                                )
                                PropertyCategoryOptionCard(
                                    type = PropertyUnitType.BOTH,
                                    subtitle = "Flats & Shops",
                                    icon = Icons.Rounded.Domain,
                                    selected = selectedUnitType == PropertyUnitType.BOTH,
                                    enabled = !isSaving,
                                    onClick = { selectedUnitTypeName = PropertyUnitType.BOTH.name },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("onboarding_property_type_both")
                                )
                            }

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
                            ) {
                                Text(
                                    text = when (selectedUnitType) {
                                        PropertyUnitType.RESIDENTIAL_ONLY ->
                                            "Only Residential Flats will be shown in your Tenants tab and Dashboard."
                                        PropertyUnitType.COMMERCIAL_ONLY ->
                                            "Only Commercial Shops & Offices will be shown in your Tenants tab and Dashboard."
                                        PropertyUnitType.BOTH ->
                                            "Both Residential Flats and Commercial Shops will be tracked side-by-side."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }

                    // Step 2: Property Details Form
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        shadowElevation = 2.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Property Details",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            OutlinedTextField(
                                value = propertyName,
                                onValueChange = {
                                    propertyName = it
                                    if (showNameError && it.isNotBlank()) showNameError = false
                                },
                                label = { Text("Property Name *") },
                                placeholder = { Text("e.g. Sai Krupa Residency") },
                                singleLine = true,
                                enabled = !isSaving,
                                isError = showNameError,
                                supportingText = if (showNameError) {
                                    { Text("Please enter your property or building name") }
                                } else null,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words,
                                    imeAction = ImeAction.Next
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_property_name_input")
                            )

                            OutlinedTextField(
                                value = subTitle,
                                onValueChange = { subTitle = it },
                                label = { Text("Short Wing / Building Label") },
                                placeholder = { Text("e.g. Block A • Main Tower") },
                                singleLine = true,
                                enabled = !isSaving,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words,
                                    imeAction = ImeAction.Next
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_property_subtitle_input")
                            )

                            OutlinedTextField(
                                value = address,
                                onValueChange = { address = it },
                                label = { Text("Locality & City") },
                                placeholder = { Text("e.g. Madhapur, Hyderabad") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.LocationOn,
                                        contentDescription = "Property location"
                                    )
                                },
                                singleLine = true,
                                enabled = !isSaving,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words,
                                    imeAction = ImeAction.Next
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_property_address_input")
                            )

                            if (detectedDiscom != null) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("onboarding_detected_discom_badge"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Bolt,
                                            contentDescription = "Detected electricity board",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Electricity Board auto-detected: ${detectedDiscom.shortName} (${detectedDiscom.stateName})",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = budgetText,
                                    onValueChange = { budgetText = it.filter(Char::isDigit).take(9) },
                                    label = { Text("Monthly Budget ₹") },
                                    placeholder = { Text("Optional") },
                                    singleLine = true,
                                    enabled = !isSaving,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number,
                                        imeAction = ImeAction.Next
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("onboarding_budget_input")
                                )
                                OutlinedTextField(
                                    value = targetText,
                                    onValueChange = { targetText = it.filter(Char::isDigit).take(9) },
                                    label = { Text("Rent Target ₹") },
                                    placeholder = { Text("Optional") },
                                    singleLine = true,
                                    enabled = !isSaving,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number,
                                        imeAction = ImeAction.Next
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("onboarding_rent_target_input")
                                )
                            }

                            OutlinedTextField(
                                value = upiId,
                                onValueChange = { upiId = it },
                                label = { Text("Owner UPI ID (Optional)") },
                                placeholder = { Text("e.g. yourname@okicici") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Payments,
                                        contentDescription = "UPI ID"
                                    )
                                },
                                supportingText = {
                                    Text("Used for 1-tap UPI payment links & QR codes on tenant bills")
                                },
                                singleLine = true,
                                enabled = !isSaving,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = ImeAction.Done
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_upi_input")
                            )
                        }
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_error_banner"),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }

                    // Primary Save & Redirect CTA
                    Button(
                        onClick = submitForm,
                        enabled = !isSaving,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .testTag("onboarding_save_property_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.5.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Saving Property...",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Text(
                                text = "Save Property & Go to Dashboard",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Text(
                        text = "You can edit these details or add more properties anytime from the top property switcher.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    )
                }
            }
        }
    }
}

private fun Icons.AutoMirrored.roundedLogoutSafe(): ImageVector = Icons.AutoMirrored.Rounded.Logout

@Composable
private fun PropertyCategoryOptionCard(
    type: PropertyUnitType,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(114.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = if (selected) 1.75.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 12.dp)
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .size(16.dp)
                        .align(Alignment.TopEnd)
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(
                            if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = type.label,
                        tint = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(19.dp)
                    )
                }
                Text(
                    text = type.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
