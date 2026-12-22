package com.example.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.IndiaElectricityCatalog
import com.example.data.PaymentGatewayClient
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyConfig
import com.example.data.model.WhatsAppBillingFormatter
import com.example.data.model.currentCycleMonthLabel
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Generates and manages per-tenant monthly rental bill & receipt PDFs locally inside
 * private app storage (`filesDir/tenant_docs/bills/` and `filesDir/receipts/`) for viewing,
 * downloading, and sharing via WhatsApp without requiring external storage permissions.
 */
object RentBillPdfGenerator {

    private const val BILLS_SUBDIR = "tenant_docs/bills"
    private const val RECEIPTS_SUBDIR = "receipts"

    fun buildBillFileName(
        flat: FlatUnit,
        monthKey: String
    ): String {
        val safeMonth = monthKey.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val safeFlat = flat.flatNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { flat.id }
        val safeTenant = TenantDocumentManager.sanitizeToken(flat.tenantName, "Tenant")
        return "RentBill_${safeMonth}_${safeFlat}_${safeTenant}.pdf".take(120)
    }

    fun buildReceiptFileName(
        flat: FlatUnit,
        monthKey: String
    ): String {
        val safeMonth = monthKey.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val safeFlat = flat.flatNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { flat.id }
        val safeTenant = TenantDocumentManager.sanitizeToken(flat.tenantName, "Tenant")
        return "RentReceipt_${safeMonth}_${safeFlat}_${safeTenant}.pdf".take(120)
    }

    /**
     * Converts a tenant's bill receipt into a clean, shareable A4 PDF stored in private app
     * `filesDir/receipts/` (exposed securely via FileProvider). Always regenerates so latest
     * rent, utility charges, and settlement status are reflected accurately.
     */
    fun generateReceiptPdf(
        context: Context,
        property: PropertyConfig,
        flat: FlatUnit,
        billingMonth: String = property.cycleMonth.ifBlank { currentCycleMonthLabel() }
    ): File? {
        return try {
            val breakdown = WhatsAppBillingFormatter.computeBreakdown(flat, property, billingMonth)
            val activeDiscom = IndiaElectricityCatalog.resolveForProperty(property)
            val dueDateText = PlatformActions.resolveBillDueDateText(flat, breakdown.billingMonth)
            val issuedDate = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date())
            val dir = File(context.filesDir, RECEIPTS_SUBDIR).apply { mkdirs() }
            val file = File(dir, buildReceiptFileName(flat, breakdown.monthKey))

            val document = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

            val isSettled = flat.isRentSettled
            val unitLabel = "${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber}"
            val receiptRef = "RCPT-${breakdown.monthKey}-${flat.flatNumber.replace(Regex("[^A-Za-z0-9]"), "")}"

            val headerBg = Paint().apply { color = Color.rgb(6, 78, 59) }
            val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 20f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(209, 250, 229)
                textSize = 10.5f
            }
            val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isSettled) Color.rgb(16, 185, 129) else Color.rgb(245, 158, 11)
            }
            val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 10.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val sectionTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(6, 78, 59)
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(71, 85, 105)
                textSize = 11f
            }
            val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val rightAmountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 11.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(248, 250, 252) }
            val cardStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(226, 232, 240)
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
            val totalBoxBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isSettled) Color.rgb(236, 253, 245) else Color.rgb(254, 242, 242)
            }
            val totalBoxBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isSettled) Color.rgb(16, 185, 129) else Color.rgb(239, 68, 68)
                style = Paint.Style.STROKE
                strokeWidth = 1.5f
            }
            val dividerPaint = Paint().apply {
                color = Color.rgb(226, 232, 240)
                strokeWidth = 1f
            }
            val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(100, 116, 139)
                textSize = 9.5f
            }

            // Header Banner
            canvas.drawRect(0f, 0f, 595f, 120f, headerBg)
            canvas.drawText(
                if (isSettled) "RENT PAYMENT RECEIPT" else "TENANT RENT RECEIPT",
                40f,
                48f,
                whiteBold
            )
            canvas.drawText(
                "${property.name.ifBlank { "Property" }}  •  ${breakdown.billingMonth}",
                40f,
                72f,
                whiteSub
            )
            val addressLine = property.address.trim()
            if (addressLine.isNotBlank()) {
                canvas.drawText(addressLine.take(65), 40f, 90f, whiteSub)
            }
            canvas.drawText("Receipt Ref: $receiptRef  |  Issued: $issuedDate", 40f, 108f, whiteSub)

            // Status Pill on top-right of banner
            val statusRect = RectF(445f, 28f, 555f, 56f)
            canvas.drawRoundRect(statusRect, 14f, 14f, badgeBg)
            canvas.drawText(if (isSettled) "PAID" else "DUE", statusRect.centerX(), 46f, badgeText)

            // Tenant & Unit Info Card
            var y = 144f
            val infoRect = RectF(40f, y, 555f, y + 128f)
            canvas.drawRoundRect(infoRect, 10f, 10f, cardBg)
            canvas.drawRoundRect(infoRect, 10f, 10f, cardStroke)

            var iy = y + 24f
            canvas.drawText("TENANT & UNIT SUMMARY", 56f, iy, sectionTitle)
            iy += 22f
            canvas.drawText("Tenant Name:", 56f, iy, labelPaint)
            canvas.drawText(flat.tenantName.ifBlank { "Resident" }.take(38), 180f, iy, valuePaint)
            iy += 20f
            canvas.drawText("Unit / Flat:", 56f, iy, labelPaint)
            canvas.drawText("$unitLabel  (${flat.unitSubtitle.ifBlank { flat.unitCategoryEnum.label }})".take(42), 180f, iy, valuePaint)
            iy += 20f
            val phoneDisplay = flat.effectiveWhatsAppNumberRaw.ifBlank { "Not added" }
            canvas.drawText("Phone / WhatsApp:", 56f, iy, labelPaint)
            canvas.drawText(phoneDisplay.take(30), 180f, iy, valuePaint)
            iy += 20f
            canvas.drawText("Due Date:", 56f, iy, labelPaint)
            canvas.drawText(dueDateText, 180f, iy, valuePaint)
            if (flat.billStatusDetail.isNotBlank()) {
                iy += 18f
                canvas.drawText("Status Note:", 56f, iy, labelPaint)
                canvas.drawText(flat.billStatusDetail.take(44), 180f, iy, labelPaint)
            }

            // Itemized Charges Section
            y = infoRect.bottom + 28f
            canvas.drawText("ITEMIZED RECEIPT BREAKDOWN (INR)", 40f, y, sectionTitle)
            y += 14f
            canvas.drawLine(40f, y, 555f, y, dividerPaint)
            y += 24f

            fun drawReceiptRow(title: String, amountInr: Long, subNote: String = "") {
                canvas.drawText(title, 48f, y, labelPaint)
                canvas.drawText("INR ${WhatsAppBillingFormatter.formatInrDigits(amountInr)}", 545f, y, rightAmountPaint)
                if (subNote.isNotBlank()) {
                    y += 14f
                    canvas.drawText(subNote, 48f, y, mutedPaint)
                }
                y += 24f
            }

            drawReceiptRow("Monthly Rent (${breakdown.billingMonth})", flat.monthlyRent)
            if (flat.effectiveCommonElectricityForBill > 0L) {
                drawReceiptRow("Common Current Bill", flat.effectiveCommonElectricityForBill)
            }
            if (flat.waterBillAmount > 0L) {
                drawReceiptRow("Water Charges", flat.waterBillAmount)
            }
            if (flat.electricityBillAmount > 0L) {
                val elecStatus = if (flat.electricityBillPaid) "Paid separately" else "DISCOM bill"
                val uscNote = flat.uscNumber.takeIf { it.isNotBlank() }?.let { " • ${activeDiscom.consumerIdLabel}: $it" }.orEmpty()
                drawReceiptRow(
                    title = "Electricity (${activeDiscom.shortName})",
                    amountInr = flat.electricityBillAmount,
                    subNote = "$elecStatus$uscNote"
                )
            }

            canvas.drawLine(40f, y - 6f, 555f, y - 6f, dividerPaint)
            y += 16f
            canvas.drawText("Total Cycle Bill", 48f, y, valuePaint)
            canvas.drawText(
                "INR ${WhatsAppBillingFormatter.formatInrDigits(flat.totalPayableBill)}",
                545f,
                y,
                rightAmountPaint
            )

            // Highlighted Total / Status Box
            y += 22f
            val totalRect = RectF(40f, y, 555f, y + 66f)
            canvas.drawRoundRect(totalRect, 12f, 12f, totalBoxBg)
            canvas.drawRoundRect(totalRect, 12f, 12f, totalBoxBorder)

            val accentColor = if (isSettled) Color.rgb(6, 95, 70) else Color.rgb(185, 28, 28)
            val totalTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                textSize = 13.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val totalValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                textSize = 17f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            val totalSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(71, 85, 105)
                textSize = 10f
            }

            val displayAmount = if (isSettled) {
                flat.totalPayableBill
            } else {
                flat.effectivePendingAmount.takeIf { it > 0L } ?: flat.totalPayableBill
            }
            canvas.drawText(
                if (isSettled) "AMOUNT PAID / SETTLED" else "TOTAL BALANCE DUE",
                56f,
                y + 30f,
                totalTitlePaint
            )
            canvas.drawText(
                "INR ${WhatsAppBillingFormatter.formatInrDigits(displayAmount)}",
                540f,
                y + 32f,
                totalValuePaint
            )
            canvas.drawText(
                if (isSettled) {
                    "Balance Due: INR 0  •  Thank you for your payment"
                } else {
                    "Please pay on or before $dueDateText"
                },
                56f,
                y + 50f,
                totalSubPaint
            )

            y = totalRect.bottom + 24f
            val qrDrawnBottomY = if (!isSettled) {
                drawUpiQrSection(
                    canvas = canvas,
                    startY = y,
                    property = property,
                    amountDueInr = displayAmount
                )
            } else {
                null
            }
            if (qrDrawnBottomY != null) {
                y = qrDrawnBottomY + 18f
            } else if (property.upiId.isNotBlank()) {
                canvas.drawText("Payment UPI ID: ${property.upiId}", 40f, y, valuePaint)
                y += 20f
            }
            if (flat.advanceAmount > 0L) {
                canvas.drawText(
                    "Advance Credit Balance: INR ${WhatsAppBillingFormatter.formatInrDigits(flat.advanceAmount)}",
                    40f,
                    y,
                    labelPaint
                )
                y += 20f
            }

            y = minOf(y + 12f, 800f)
            canvas.drawLine(40f, y, 555f, y, dividerPaint)
            y += 18f
            canvas.drawText(
                "Generated via Rent Hisab • Smart Rent Ledger",
                40f,
                y,
                mutedPaint
            )

            document.finishPage(page)
            FileOutputStream(file).use { out -> document.writeTo(out) }
            document.close()
            if (file.exists() && file.length() > 0L) file else null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Retrieves an existing local PDF for this tenant + month if already generated,
     * or generates a fresh PDF statement with the tenant's exact itemized charges.
     */
    fun getOrGenerateBillPdf(
        context: Context,
        property: PropertyConfig,
        flat: FlatUnit,
        billingMonth: String = property.cycleMonth.ifBlank { currentCycleMonthLabel() },
        forceRegenerate: Boolean = false
    ): File? {
        return try {
            val breakdown = WhatsAppBillingFormatter.computeBreakdown(flat, property, billingMonth)
            val dir = File(context.filesDir, BILLS_SUBDIR).apply { mkdirs() }
            val file = File(dir, buildBillFileName(flat, breakdown.monthKey))
            if (!forceRegenerate && file.exists() && file.length() > 256L) {
                return file
            }

            val document = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

            val headerBg = Paint().apply { color = Color.rgb(6, 78, 59) }
            val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(209, 250, 229)
                textSize = 10.5f
            }
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 13f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(30, 41, 59)
                textSize = 11f
            }
            val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(100, 116, 139)
                textSize = 10f
            }
            val amountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 11.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            val totalBoxBg = Paint().apply { color = Color.rgb(236, 253, 245) }
            val totalBorder = Paint().apply {
                color = Color.rgb(16, 185, 129)
                style = Paint.Style.STROKE
                strokeWidth = 1.5f
            }
            val dividerPaint = Paint().apply {
                color = Color.rgb(226, 232, 240)
                strokeWidth = 1f
            }

            // Emerald Header Banner
            canvas.drawRect(0f, 0f, 595f, 112f, headerBg)
            canvas.drawText("MONTHLY RENTAL BILL", 40f, 48f, whiteBold)
            canvas.drawText("${property.name}  •  ${breakdown.billingMonth}", 40f, 70f, whiteSub)
            canvas.drawText("Due Date: ${breakdown.dueDate}  |  Bill ID: ${breakdown.monthKey}_${flat.id}", 40f, 88f, whiteSub)

            var y = 145f
            canvas.drawText("TENANT & UNIT DETAILS", 40f, y, titlePaint)
            y += 22f
            canvas.drawText("Tenant Name: ${flat.tenantName.ifBlank { "Tenant" }}", 40f, y, bodyPaint)
            y += 18f
            canvas.drawText("Property / Unit: ${breakdown.propertyName}", 40f, y, bodyPaint)
            y += 18f
            val waNum = flat.validatedWhatsAppE164 ?: flat.tenantPhone.ifBlank { "Not set" }
            canvas.drawText("WhatsApp / Mobile: $waNum", 40f, y, bodyPaint)
            y += 18f
            canvas.drawText("Payment Status: ${if (flat.isRentSettled) "PAID / SETTLED" else "PENDING / DUE"}", 40f, y, bodyPaint)

            y += 24f
            canvas.drawLine(40f, y, 555f, y, dividerPaint)
            y += 28f

            canvas.drawText("ITEMIZED CHARGES (INR)", 40f, y, titlePaint)
            y += 26f

            fun drawLineItem(label: String, value: Long) {
                canvas.drawText(label, 48f, y, bodyPaint)
                canvas.drawText("INR ${WhatsAppBillingFormatter.formatInrDigits(value)}", 545f, y, amountPaint)
                y += 24f
            }

            drawLineItem("Monthly Rent", breakdown.monthlyRent)
            if (breakdown.electricity > 0L) {
                drawLineItem("Common Electricity (Residential)", breakdown.electricity)
            }
            if (breakdown.maintenance > 0L) {
                drawLineItem("Water / Maintenance", breakdown.maintenance)
            }
            drawLineItem("Previous Balance", breakdown.previousBalance)

            y += 8f
            val totalRect = RectF(40f, y, 555f, y + 54f)
            canvas.drawRoundRect(totalRect, 10f, 10f, totalBoxBg)
            canvas.drawRoundRect(totalRect, 10f, 10f, totalBorder)
            val totalLabelPaint = Paint(titlePaint).apply {
                color = Color.rgb(6, 95, 70)
                textSize = 14f
            }
            val totalAmtPaint = Paint(amountPaint).apply {
                color = Color.rgb(6, 95, 70)
                textSize = 15f
            }
            canvas.drawText("TOTAL AMOUNT PAYABLE", 56f, y + 32f, totalLabelPaint)
            canvas.drawText("INR ${WhatsAppBillingFormatter.formatInrDigits(breakdown.totalAmount)}", 540f, y + 32f, totalAmtPaint)

            y = totalRect.bottom + 24f
            val billQrBottomY = if (!flat.isRentSettled) {
                drawUpiQrSection(
                    canvas = canvas,
                    startY = y,
                    property = property,
                    amountDueInr = breakdown.totalAmount
                )
            } else {
                null
            }
            if (billQrBottomY != null) {
                y = billQrBottomY + 18f
            } else if (property.upiId.isNotBlank()) {
                canvas.drawText("Owner UPI ID for Payment: ${property.upiId}", 40f, y, bodyPaint)
                y += 20f
            }
            canvas.drawText("Due Date: ${breakdown.dueDate}", 40f, y, bodyPaint)
            y = minOf(y + 24f, 800f)
            canvas.drawLine(40f, y, 555f, y, dividerPaint)
            y += 18f
            canvas.drawText("Thank you. Rental Management Team.", 40f, y, mutedPaint)

            document.finishPage(page)
            FileOutputStream(file).use { out -> document.writeTo(out) }
            document.close()
            file
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Draws a crisp, bordered "SCAN & PAY VIA UPI" card with a scannable QR code on the PDF canvas.
     * Returns the bottom Y coordinate of the drawn card, or null if no valid UPI ID / link is set
     * or there is insufficient vertical room on the page.
     */
    private fun drawUpiQrSection(
        canvas: android.graphics.Canvas,
        startY: Float,
        property: PropertyConfig,
        amountDueInr: Long
    ): Float? {
        val cardHeight = 132f
        if (startY + cardHeight > 784f) return null
        val qrBitmap = UpiQrCodeGenerator.generatePropertyUpiQrBitmap(property, sizePx = 360) ?: return null
        val isRazorpayLink = PaymentGatewayClient.isTrustedRazorpayCheckoutUrl(property.upiId.trim())

        val boxBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(248, 250, 252) }
        val boxBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(16, 185, 129)
            style = Paint.Style.STROKE
            strokeWidth = 1.25f
        }
        val qrFrameBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val qrFrameBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(6, 78, 59)
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val upiValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val detailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85)
            textSize = 10f
        }
        val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 9.5f
        }

        val cardRect = RectF(40f, startY, 555f, startY + cardHeight)
        canvas.drawRoundRect(cardRect, 10f, 10f, boxBg)
        canvas.drawRoundRect(cardRect, 10f, 10f, boxBorder)

        val qrSize = 108f
        val qrFrameRect = RectF(52f, startY + 12f, 52f + qrSize, startY + 12f + qrSize)
        canvas.drawRoundRect(qrFrameRect, 6f, 6f, qrFrameBg)
        canvas.drawRoundRect(qrFrameRect, 6f, 6f, qrFrameBorder)
        val qrDrawRect = RectF(
            qrFrameRect.left + 4f,
            qrFrameRect.top + 4f,
            qrFrameRect.right - 4f,
            qrFrameRect.bottom - 4f
        )
        canvas.drawBitmap(qrBitmap, null, qrDrawRect, Paint(Paint.FILTER_BITMAP_FLAG))

        val textX = 176f
        var ty = startY + 30f
        canvas.drawText(
            if (isRazorpayLink) "SCAN TO PAY ONLINE (RAZORPAY)" else "SCAN & PAY VIA UPI",
            textX,
            ty,
            headingPaint
        )
        ty += 22f
        canvas.drawText(
            if (isRazorpayLink) {
                "Verified Razorpay Checkout QR"
            } else {
                "UPI ID: ${property.upiId.trim().take(40)}"
            },
            textX,
            ty,
            upiValuePaint
        )
        ty += 20f
        if (amountDueInr > 0L) {
            canvas.drawText(
                "Payable Amount: INR ${WhatsAppBillingFormatter.formatInrDigits(amountDueInr)}",
                textX,
                ty,
                detailPaint
            )
            ty += 18f
        }
        canvas.drawText(
            "Scan with GPay, PhonePe, Paytm, or BHIM",
            textX,
            ty,
            detailPaint
        )
        ty += 16f
        canvas.drawText(
            if (isRazorpayLink) {
                "Open camera or UPI scanner to complete payment."
            } else {
                "Enter the amount shown above after scanning & share screenshot."
            },
            textX,
            ty,
            hintPaint
        )

        return cardRect.bottom
    }

    private fun resolveInstalledWhatsAppPackage(context: Context): String? {
        val pm = context.packageManager
        val candidates = listOf("com.whatsapp", "com.whatsapp.w4b")
        return candidates.firstOrNull { pkg ->
            try {
                pm.getPackageInfo(pkg, 0)
                true
            } catch (_: PackageManager.NameNotFoundException) {
                false
            } catch (_: Exception) {
                false
            }
        }
    }

    /**
     * Shares a generated Receipt PDF directly to WhatsApp (or WhatsApp Business if installed),
     * pre-targeting the tenant's WhatsApp JID when available, with a graceful system share fallback.
     */
    fun sendReceiptPdfViaWhatsApp(
        context: Context,
        pdfFile: File,
        property: PropertyConfig,
        flat: FlatUnit
    ): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )
            val unitLabel = "${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber}"
            val subject = "Rent Receipt - $unitLabel (${property.cycleMonth})"
            val caption = "Rent Receipt PDF for ${flat.tenantName.ifBlank { "Resident" }} ($unitLabel, ${property.name} - ${property.cycleMonth})"
            val waPhone = PlatformActions.normalizeWhatsAppPhone(flat.effectiveWhatsAppNumberRaw)
            val waPackage = resolveInstalledWhatsAppPackage(context)

            val baseIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, caption)
                clipData = ClipData.newUri(context.contentResolver, "Rent Receipt PDF", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            if (waPackage != null) {
                try {
                    val waIntent = Intent(baseIntent).apply {
                        setPackage(waPackage)
                        if (waPhone.isNotBlank()) {
                            putExtra("jid", "$waPhone@s.whatsapp.net")
                        }
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(waIntent)
                    return true
                } catch (_: Exception) {
                    // Fall through to system share chooser if direct WhatsApp launch fails
                }
            }

            val chooser = Intent.createChooser(baseIntent, "Send Receipt PDF via WhatsApp").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openRentBillPdf(context: Context, pdfFile: File): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                clipData = ClipData.newUri(context.contentResolver, "Rent Receipt PDF", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(viewIntent, "Open Receipt PDF").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            shareRentBillPdf(context, pdfFile, "Rent Receipt PDF")
        }
    }

    fun shareRentBillPdf(context: Context, pdfFile: File, subject: String): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newUri(context.contentResolver, subject, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Share Receipt PDF").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }
}

