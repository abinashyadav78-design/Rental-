package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PaymentGatewayClient
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyConfig
import com.example.ui.theme.OnMintFixed
import com.example.ui.theme.SoftMintBadge
import com.example.ui.theme.WhatsAppGreenAccent
import com.example.util.PlatformActions
import com.example.util.UpiQrCodeGenerator

/**
 * Interactive UPI QR Code scanner & share dialog.
 * Allows a tenant to scan the landlord's UPI ID directly off the screen (with GPay, PhonePe,
 * Paytm, or BHIM) or lets the landlord share a clean PNG payment QR card on WhatsApp.
 */
@Composable
fun UpiQrScannerDialog(
    property: PropertyConfig,
    flat: FlatUnit? = null,
    onConfigureUpiId: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val trimmedUpi = property.upiId.trim()
    val isRazorpayLink = remember(trimmedUpi) {
        PaymentGatewayClient.isTrustedRazorpayCheckoutUrl(trimmedUpi)
    }
    val qrBitmap = remember(trimmedUpi, property.name) {
        UpiQrCodeGenerator.generatePropertyUpiQrBitmap(property, sizePx = 560)
    }
    var copied by remember(trimmedUpi) { mutableStateOf(false) }

    val payAmount = remember(flat) {
        if (flat != null && !flat.isRentSettled) {
            if (flat.effectivePendingAmount > 0L) flat.effectivePendingAmount else flat.totalPayableBill
        } else {
            0L
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("upi_qr_dialog"),
        icon = {
            Surface(
                shape = CircleShape,
                color = SoftMintBadge,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.QrCode2,
                        contentDescription = "UPI payment QR code",
                        tint = OnMintFixed,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        },
        title = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (isRazorpayLink) "Scan to Pay Online" else "Scan & Pay via UPI",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = buildString {
                        append(property.name.ifBlank { "Rent Hisab" })
                        if (flat != null) {
                            append(" • ${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber}")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (qrBitmap != null) {
                    if (flat != null && payAmount > 0L) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = SoftMintBadge,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = flat.tenantName.ifBlank { "Tenant" },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = OnMintFixed,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Due ${formatInr(payAmount)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = OnMintFixed
                                )
                            }
                        }
                    }

                    // Pure white high-contrast QR container so scanners read reliably in light & dark mode
                    Surface(
                        modifier = Modifier
                            .widthIn(max = 240.dp)
                            .fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        shadowElevation = 2.dp
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.White)
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "Scannable UPI QR code for ${property.name}",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .testTag("upi_qr_code_image"),
                                contentScale = ContentScale.Fit,
                                filterQuality = FilterQuality.None
                            )
                        }
                    }

                    // UPI ID copy row
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isRazorpayLink) "Payment Link" else "Landlord UPI ID",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = trimmedUpi,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (PlatformActions.copyToClipboard(context, "UPI ID", trimmedUpi)) {
                                        copied = true
                                        Toast.makeText(
                                            context,
                                            if (isRazorpayLink) "Payment link copied" else "UPI ID copied",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("copy_qr_upi_id_button")
                            ) {
                                Icon(
                                    imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy UPI ID",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    Text(
                        text = if (isRazorpayLink) {
                            "Scan with phone camera or any QR scanner to open Razorpay checkout."
                        } else if (payAmount > 0L) {
                            "Scan with GPay, PhonePe, Paytm, or BHIM and enter ${formatInr(payAmount)} to pay safely without bank security blocks."
                        } else {
                            "Scan with GPay, PhonePe, Paytm, or BHIM to pay rent directly to this UPI ID."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Button(
                        onClick = {
                            val shared = PlatformActions.shareUpiQrCardToWhatsApp(
                                context = context,
                                property = property,
                                flat = flat
                            )
                            if (!shared) {
                                Toast.makeText(
                                    context,
                                    "Unable to share UPI QR card right now",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("share_upi_qr_whatsapp_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WhatsAppGreenAccent,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Share QR Card on WhatsApp",
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Text(
                        text = if (trimmedUpi.isBlank()) {
                            "Add your UPI ID (for example, name@oksbi or number@ybl) in Property Settings to generate a scannable QR code for tenants."
                        } else {
                            "\"$trimmedUpi\" is not a valid UPI ID or verified Razorpay link. Update it in Property Settings to generate a scannable QR code."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    FilledTonalButton(
                        onClick = {
                            onDismiss()
                            onConfigureUpiId()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("configure_upi_id_from_qr_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Set Up UPI ID in Property Settings",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("close_upi_qr_dialog_button")
            ) {
                Text(
                    text = "Done",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    )
}
