package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.core.graphics.toColorInt
import androidx.core.net.toUri
import com.example.data.IndiaElectricityCatalog
import com.example.data.PaymentGatewayClient
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyConfig
import com.example.notifications.RentDueCalculator
import com.example.ui.RentLedgerDashboardData
import com.example.ui.components.formatInr
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder

object PlatformActions {

    fun persistPickedReceiptImage(context: Context, uri: Uri): String? {
        return try {
            val receiptsDir = File(context.filesDir, "receipts").apply { mkdirs() }
            val fileName = "receipt_${System.currentTimeMillis()}.jpg"
            val destFile = File(receiptsDir, fileName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            }
            if (destFile.exists() && destFile.length() > 0L) fileName else null
        } catch (_: Exception) {
            null
        }
    }

    fun loadLocalReceiptBitmap(context: Context, attachmentName: String): Bitmap? {
        if (attachmentName.isBlank()) return null
        val file = File(File(context.filesDir, "receipts"), attachmentName)
        if (!file.exists()) return null
        return try {
            BitmapFactory.decodeFile(file.absolutePath)
        } catch (_: Exception) {
            null
        }
    }

    fun loadScaledReceiptBitmap(context: Context, uri: Uri, maxDimPx: Int = 1280): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, bounds)
            }
            var sampleSize = 1
            while ((bounds.outWidth / sampleSize) > maxDimPx || (bounds.outHeight / sampleSize) > maxDimPx) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, decodeOpts)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun sharePlainText(context: Context, title: String, message: String): Boolean {
        return try {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
            }
            context.startActivity(Intent.createChooser(shareIntent, title))
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openExternalUrl(context: Context, url: String): Boolean {
        if (url.isBlank()) return false
        return try {
            val intent = Intent(Intent.ACTION_VIEW, url.toUri())
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun copyToClipboard(context: Context, label: String, text: String): Boolean {
        if (text.isBlank()) return false
        return try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return false
            clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
            true
        } catch (_: Exception) {
            false
        }
    }

    fun resolveBillDueDateText(
        flat: FlatUnit,
        cycleMonth: String
    ): String {
        val dueDay = RentDueCalculator.parseRentDueDay(flat.nextDueLabel, defaultDay = 5)
        val dayOrdinal = RentDueCalculator.formatDayOrdinal(dueDay)
        val trimmedCycle = cycleMonth.trim()
        return if (trimmedCycle.isNotBlank()) {
            "$dayOrdinal $trimmedCycle"
        } else {
            "$dayOrdinal of month"
        }
    }

    fun buildBillMessageText(
        property: PropertyConfig,
        flat: FlatUnit
    ): String = buildString {
        val dueDateText = resolveBillDueDateText(flat, property.cycleMonth)
        appendLine("Dear ${flat.tenantName.ifBlank { "Resident" }},")
        appendLine("Your rent bill for ${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber} (${property.name}) for ${property.cycleMonth} is ready.")
        appendLine()
        appendLine("• Monthly Rent: ${formatInr(flat.monthlyRent)}")
        if (flat.effectiveCommonElectricityForBill > 0L) {
            appendLine("• Common Current Bill: ${formatInr(flat.effectiveCommonElectricityForBill)}")
        }
        if (flat.waterBillAmount > 0L) {
            appendLine("• Water Charges: ${formatInr(flat.waterBillAmount)}")
        }
        if (flat.pendingAmount > 0L) {
            appendLine("• Current Balance Due: ${formatInr(flat.pendingAmount)}")
        }
        appendLine("• Total Cycle Bill: ${formatInr(flat.totalPayableBill)}")
        appendLine("• Due Date: $dueDateText")
        val upiId = property.upiId.trim()
        val isSettled = flat.flatStatusEnum == FlatStatus.PAID && flat.pendingAmount <= 0L
        if (isSettled) {
            appendLine()
            appendLine("Status: Paid / Settled. Thank you for your payment!")
        } else if (upiId.isNotBlank()) {
            val payAmt = if (flat.pendingAmount > 0L) flat.pendingAmount else flat.totalPayableBill
            val unitLabel = "${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber}"
            appendLine()
            if (PaymentGatewayClient.isTrustedRazorpayCheckoutUrl(upiId)) {
                appendLine("Pay Online (${formatInr(payAmt)}): $upiId")
            } else {
                appendLine("Pay via GPay / PhonePe / Paytm / BHIM:")
                appendLine("• UPI ID: $upiId")
                appendLine("• Amount: ${formatInr(payAmt)}")
                appendLine("• Note: Rent $unitLabel ${property.cycleMonth}")
                appendLine("(Open your UPI app → Pay UPI ID → enter the UPI ID & amount above)")
            }
        }
    }

    /**
     * Compact pure-ASCII (GSM-7) rent bill SMS formatter.
     * Avoids Unicode characters (₹, •) and long encoded UPI URLs that force 6-7 UCS-2 SMS parts
     * and get silently rejected or dropped by Indian telecom carriers when sent via SmsManager.
     */
    fun buildSmsBillMessageText(
        property: PropertyConfig,
        flat: FlatUnit
    ): String {
        val dueDateText = resolveBillDueDateText(flat, property.cycleMonth)
        val unitLabel = "${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber}"
        val residentName = flat.tenantName.trim().ifBlank { "Resident" }
        val totalDue = if (flat.pendingAmount > 0L) flat.pendingAmount else flat.totalPayableBill
        val charges = buildList {
            add("Rent Rs.${flat.monthlyRent}")
            if (flat.effectiveCommonElectricityForBill > 0L) {
                add("Elec Rs.${flat.effectiveCommonElectricityForBill}")
            }
            if (flat.waterBillAmount > 0L) {
                add("Water Rs.${flat.waterBillAmount}")
            }
        }.joinToString(", ")

        return buildString {
            append("Rent Bill (${property.cycleMonth}) - $unitLabel, ${property.name}. ")
            append("Hi $residentName, $charges. ")
            append("Total Due: Rs.$totalDue. Due: $dueDateText.")
            val upiId = property.upiId.trim()
            if (upiId.isNotBlank()) {
                append(" UPI: $upiId")
            }
        }
    }

    /**
     * Compact pure-ASCII (GSM-7) overdue rent reminder SMS formatter for automatic tenant SMS.
     */
    fun buildSmsRentReminderText(
        property: PropertyConfig,
        flat: FlatUnit
    ): String {
        val dueDateText = resolveBillDueDateText(flat, property.cycleMonth)
        val amountDue = if (flat.effectivePendingAmount > 0L) {
            flat.effectivePendingAmount
        } else {
            flat.totalPayableBill
        }
        val residentName = flat.tenantName.trim().ifBlank { "Resident" }
        val unitLabel = "${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber}"
        val upiSuffix = property.upiId.trim().takeIf { it.isNotBlank() }?.let { " UPI: $it." }.orEmpty()
        return "Rent Reminder - $unitLabel (${property.name}): Hi $residentName, Rs.$amountDue is due for ${property.cycleMonth} (Due: $dueDateText).$upiSuffix Please pay soon."
    }

    /**
     * Compact pure-ASCII (GSM-7) welcome SMS automatically generated when a new tenant is added.
     */
    fun buildSmsWelcomeTenantText(
        property: PropertyConfig,
        unitPrefix: String,
        flatNumber: String,
        tenantName: String,
        monthlyRent: Long,
        depositHeld: Long,
        rentDueDay: Int
    ): String {
        val safeProp = property.name.trim().ifBlank { "our property" }
        val safeTenant = tenantName.trim().ifBlank { "Resident" }
        val unitLabel = "${unitPrefix.ifBlank { "Flat" }} ${flatNumber.trim()}".trim()
        val dueOrdinal = RentDueCalculator.formatDayOrdinal(rentDueDay.coerceIn(1, 31))
        return buildString {
            append("Welcome to $safeProp! Hi $safeTenant, you have rented $unitLabel.")
            if (monthlyRent > 0L) {
                append(" Monthly Rent: Rs.$monthlyRent (Due: $dueOrdinal of month).")
            }
            if (depositHeld > 0L) {
                append(" Deposit: Rs.$depositHeld.")
            }
            val upiId = property.upiId.trim()
            if (upiId.isNotBlank()) {
                append(" UPI: $upiId.")
            }
            append(" Thank you!")
        }
    }

    fun normalizeWhatsAppPhone(rawPhone: String, defaultCountryCode: String = "91"): String {
        var digits = rawPhone.filter { it.isDigit() }.trimStart('0')
        if (digits.startsWith("${defaultCountryCode}0") && digits.length == defaultCountryCode.length + 11) {
            digits = defaultCountryCode + digits.substring(defaultCountryCode.length + 1)
        }
        return when {
            digits.length == 10 -> "$defaultCountryCode$digits"
            digits.length in 11..15 -> digits
            else -> ""
        }
    }

    fun launchWhatsAppDispatch(
        context: Context,
        property: PropertyConfig,
        flat: FlatUnit
    ): Boolean {
        val message = buildBillMessageText(property, flat)
        val waNumber = normalizeWhatsAppPhone(flat.tenantPhone)
        return try {
            if (waNumber.isNotBlank()) {
                val url = "https://wa.me/$waNumber?text=${URLEncoder.encode(message, "UTF-8")}"
                val waIntent = Intent(Intent.ACTION_VIEW, url.toUri())
                context.startActivity(waIntent)
            } else {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, message)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Send Bill via WhatsApp"))
            }
            true
        } catch (_: Exception) {
            try {
                val fallback = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Rent Bill - Flat ${flat.flatNumber} (${property.cycleMonth})")
                    putExtra(Intent.EXTRA_TEXT, message)
                }
                context.startActivity(Intent.createChooser(fallback, "Send Rent Bill"))
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    fun sendBillPdfToWhatsApp(
        context: Context,
        property: PropertyConfig,
        flat: FlatUnit,
        existingPdfFile: File? = null
    ): Boolean {
        val pdfFile = existingPdfFile?.takeIf { it.exists() && it.length() > 256L }
            ?: RentBillPdfGenerator.getOrGenerateBillPdf(
                context = context,
                property = property,
                flat = flat,
                billingMonth = property.cycleMonth,
                forceRegenerate = true
            )
            ?: return false

        val uri = try {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )
        } catch (_: Exception) {
            return false
        }

        val caption = buildBillMessageText(property, flat)
        val subject = "Rent Bill - ${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber} (${property.cycleMonth})"
        val waNumber = normalizeWhatsAppPhone(flat.effectiveWhatsAppNumberRaw)

        fun buildBaseIntent(targetPackage: String?): Intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, caption)
            if (waNumber.isNotBlank()) {
                putExtra("jid", "$waNumber@s.whatsapp.net")
            }
            clipData = ClipData.newRawUri("Rent Bill PDF", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (!targetPackage.isNullOrBlank()) {
                setPackage(targetPackage)
            }
        }

        val pm = context.packageManager
        val whatsappPackages = listOf("com.whatsapp", "com.whatsapp.w4b")
        for (pkg in whatsappPackages) {
            val directIntent = buildBaseIntent(pkg)
            if (directIntent.resolveActivity(pm) != null) {
                return try {
                    context.startActivity(directIntent)
                    true
                } catch (_: Exception) {
                    continue
                }
            }
        }

        return try {
            val chooser = Intent.createChooser(buildBaseIntent(null), "Send Bill PDF via WhatsApp")
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Generates a scannable UPI QR payment card PNG for [property] (optionally tailored with [flat]'s
     * unit & due amount) and shares it directly to WhatsApp (or system share sheet as fallback).
     */
    fun shareUpiQrCardToWhatsApp(
        context: Context,
        property: PropertyConfig,
        flat: FlatUnit? = null
    ): Boolean {
        val qrFile = UpiQrCodeGenerator.saveShareableQrCardPng(
            context = context,
            property = property,
            flat = flat
        ) ?: return false

        val uri = try {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                qrFile
            )
        } catch (_: Exception) {
            return false
        }

        val caption = if (flat != null) {
            buildBillMessageText(property, flat)
        } else {
            buildString {
                appendLine("${property.name.ifBlank { "Rent Hisab" }} — Scan & Pay via UPI")
                if (property.upiId.isNotBlank()) {
                    appendLine("UPI ID: ${property.upiId.trim()}")
                }
                append("Scan the QR code with GPay, PhonePe, Paytm, or BHIM to pay rent.")
            }
        }
        val subject = if (flat != null) {
            "UPI QR Payment Card - ${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber} (${property.cycleMonth})"
        } else {
            "UPI QR Payment Card - ${property.name}"
        }
        val waNumber = flat?.let { normalizeWhatsAppPhone(it.effectiveWhatsAppNumberRaw) }.orEmpty()

        fun buildQrIntent(targetPackage: String?): Intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, caption)
            if (waNumber.isNotBlank()) {
                putExtra("jid", "$waNumber@s.whatsapp.net")
            }
            clipData = ClipData.newRawUri("UPI QR Code", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (!targetPackage.isNullOrBlank()) {
                setPackage(targetPackage)
            }
        }

        val pm = context.packageManager
        for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
            val directIntent = buildQrIntent(pkg)
            if (directIntent.resolveActivity(pm) != null) {
                return try {
                    context.startActivity(directIntent)
                    true
                } catch (_: Exception) {
                    continue
                }
            }
        }

        return try {
            val chooser = Intent.createChooser(buildQrIntent(null), "Share UPI QR Code")
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun launchSmsDispatch(
        context: Context,
        property: PropertyConfig,
        flat: FlatUnit
    ): Boolean {
        val message = buildBillMessageText(property, flat)
        val phone = flat.tenantPhone.filter { it.isDigit() || it == '+' }
        return launchSmsText(context, phone, message)
    }

    fun launchSmsText(
        context: Context,
        rawPhone: String,
        message: String
    ): Boolean {
        val phone = rawPhone.filter { it.isDigit() || it == '+' }
        return try {
            val smsIntent = Intent(Intent.ACTION_SENDTO).apply {
                data = "smsto:$phone".toUri()
                putExtra("sms_body", message)
            }
            context.startActivity(smsIntent)
            true
        } catch (_: Exception) {
            try {
                val fallback = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, message)
                }
                context.startActivity(Intent.createChooser(fallback, "Send SMS Message"))
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    fun buildRentReminderMessageText(
        property: PropertyConfig,
        flat: FlatUnit
    ): String = buildString {
        val dueDateText = resolveBillDueDateText(flat, property.cycleMonth)
        val amountDue = if (flat.effectivePendingAmount > 0L) {
            flat.effectivePendingAmount
        } else {
            flat.totalPayableBill
        }
        val residentName = flat.tenantName.ifBlank { "Resident" }
        val unitLabel = "${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber}"

        appendLine("Hi $residentName ($unitLabel),")
        appendLine("Rent reminder: Total Due is ${formatInr(amountDue)} for ${property.cycleMonth} (Due: $dueDateText).")
        append("Kindly pay on time. Ignore if already paid. - ${property.name}")
    }

    fun launchWhatsAppRentReminder(
        context: Context,
        property: PropertyConfig,
        flat: FlatUnit
    ): Boolean {
        val message = buildRentReminderMessageText(property, flat)
        val waNumber = normalizeWhatsAppPhone(flat.tenantPhone)
        return try {
            if (waNumber.isNotBlank()) {
                val url = "https://wa.me/$waNumber?text=${URLEncoder.encode(message, "UTF-8")}"
                val waIntent = Intent(Intent.ACTION_VIEW, url.toUri())
                context.startActivity(waIntent)
            } else {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Rent Reminder - ${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber}")
                    putExtra(Intent.EXTRA_TEXT, message)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Send Rent Reminder via WhatsApp"))
            }
            true
        } catch (_: Exception) {
            try {
                val fallback = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Rent Reminder - ${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber}")
                    putExtra(Intent.EXTRA_TEXT, message)
                }
                context.startActivity(Intent.createChooser(fallback, "Send Rent Reminder"))
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    fun launchSmsRentReminder(
        context: Context,
        property: PropertyConfig,
        flat: FlatUnit
    ): Boolean {
        val message = buildRentReminderMessageText(property, flat)
        val phone = flat.tenantPhone.filter { it.isDigit() || it == '+' }
        return try {
            val smsIntent = Intent(Intent.ACTION_SENDTO).apply {
                data = "smsto:$phone".toUri()
                putExtra("sms_body", message)
            }
            context.startActivity(smsIntent)
            true
        } catch (_: Exception) {
            try {
                val fallback = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, message)
                }
                context.startActivity(Intent.createChooser(fallback, "Send Rent Reminder Message"))
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    fun launchBatchShareBills(
        context: Context,
        property: PropertyConfig,
        pendingFlats: List<FlatUnit>
    ) {
        if (pendingFlats.isEmpty()) return
        if (pendingFlats.size == 1) {
            launchWhatsAppDispatch(context, property, pendingFlats.first())
            return
        }
        val discom = IndiaElectricityCatalog.resolveForProperty(property)
        val summary = buildString {
            appendLine("Rent Hisab Batch Bill Summary — ${property.name} (${property.cycleMonth})")
            appendLine("Electricity Board: ${discom.shortName} (${discom.stateName})")
            appendLine("=====================================")
            pendingFlats.forEach { flat ->
                appendLine("${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber} | ${flat.tenantName} (${flat.tenantPhone})")
                val rdgPart = if (flat.currMeterReading > 0L || flat.prevMeterReading > 0L) {
                    " | Meter ${flat.prevMeterReading}→${flat.currMeterReading}"
                } else ""
                appendLine("  Payable: ${formatInr(if (flat.pendingAmount > 0L) flat.pendingAmount else flat.totalPayableBill)} | ${discom.consumerIdLabel} ${flat.uscNumber} (${flat.unitsConsumed}U)$rdgPart")
            }
        }
        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "${property.name} - ${property.cycleMonth} Rent Bills (${pendingFlats.size} Flats)")
                putExtra(Intent.EXTRA_TEXT, summary)
            }
            context.startActivity(Intent.createChooser(intent, "Share Batch Bills"))
        } catch (_: Exception) {
        }
    }

    fun exportAndShareCaPdf(context: Context, data: RentLedgerDashboardData): Boolean {
        return try {
            val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeName = data.activeProperty.name.replace(Regex("[^A-Za-z0-9]"), "_")
            val file = File(exportsDir, "CA_Ledger_${safeName}_${data.activeProperty.cycleMonth.replace(" ", "_")}.pdf")

            val pdf = PdfDocument()
            val pageWidth = 595
            val pageHeight = 842
            var pageNumber = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            var canvas: Canvas = page.canvas

            val titlePaint = Paint().apply {
                color = "#004231".toColorInt()
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = Paint().apply {
                color = "#3F4944".toColorInt()
                textSize = 11f
            }
            val headerPaint = Paint().apply {
                color = "#0B1C30".toColorInt()
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint().apply {
                color = "#0B1C30".toColorInt()
                textSize = 10f
            }
            val linePaint = Paint().apply {
                color = "#BFC9C3".toColorInt()
                strokeWidth = 1f
            }

            var y = 48f
            canvas.drawText("Rent Hisab — Monthly CA Statement", 36f, y, titlePaint)
            y += 18f
            canvas.drawText("${data.activeProperty.name} (${data.activeProperty.address}) • Cycle: ${data.activeProperty.cycleMonth}", 36f, y, subPaint)
            y += 14f
            canvas.drawLine(36f, y, pageWidth - 36f, y, linePaint)
            y += 20f

            canvas.drawText("Summary", 36f, y, headerPaint)
            y += 16f
            canvas.drawText("Rent Collected: ${formatInr(data.totalCollected)} (${data.paidFlatsCount} flats)   |   Pending Dues: ${formatInr(data.pendingRentTotal)}", 36f, y, bodyPaint)
            y += 15f
            canvas.drawText("Total Expenses: ${formatInr(data.totalExpenses)} (${data.expenseCount} entries)   |   Net Balance: ${formatInr(data.netBalance)}", 36f, y, bodyPaint)
            y += 15f
            canvas.drawText("Utilities: ${formatInr(data.utilitiesTotal)}  •  Maintenance: ${formatInr(data.maintenanceTotal)}  •  Staff: ${formatInr(data.staffTotal)}  •  Misc: ${formatInr(data.miscTotal)}", 36f, y, bodyPaint)
            y += 22f
            canvas.drawLine(36f, y, pageWidth - 36f, y, linePaint)
            y += 20f

            canvas.drawText("Itemized Expense Ledger", 36f, y, headerPaint)
            y += 18f
            canvas.drawText("Date", 36f, y, headerPaint)
            canvas.drawText("Category", 115f, y, headerPaint)
            canvas.drawText("Title / Vendor", 205f, y, headerPaint)
            canvas.drawText("Mode", 405f, y, headerPaint)
            canvas.drawText("Amount", 505f, y, headerPaint)
            y += 8f
            canvas.drawLine(36f, y, pageWidth - 36f, y, linePaint)
            y += 16f

            data.expenses.forEach { exp ->
                if (y > pageHeight - 60f) {
                    pdf.finishPage(page)
                    pageNumber++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                    canvas = page.canvas
                    y = 48f
                }
                canvas.drawText(exp.dateLabel.take(14), 36f, y, bodyPaint)
                canvas.drawText(exp.categoryEnum.label.take(14), 115f, y, bodyPaint)
                canvas.drawText("${exp.title} (${exp.vendorName})".take(36), 205f, y, bodyPaint)
                canvas.drawText(exp.paymentMode.take(16), 405f, y, bodyPaint)
                canvas.drawText(formatInr(exp.amount), 505f, y, bodyPaint)
                y += 18f
            }

            pdf.finishPage(page)
            FileOutputStream(file).use { pdf.writeTo(it) }
            pdf.close()

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "${data.activeProperty.name} CA PDF Report (${data.activeProperty.cycleMonth})")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Export CA PDF Report"))
            true
        } catch (_: Exception) {
            false
        }
    }

    fun exportAndShareCaCsv(context: Context, data: RentLedgerDashboardData): Boolean {
        return try {
            val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeName = data.activeProperty.name.replace(Regex("[^A-Za-z0-9]"), "_")
            val file = File(exportsDir, "CA_Ledger_${safeName}_${data.activeProperty.cycleMonth.replace(" ", "_")}.csv")

            val csv = buildString {
                appendLine("Property,Cycle Month,Collected INR,Expenses INR,Net Balance INR,Pending Dues INR")
                appendLine("\"${data.activeProperty.name}\",\"${data.activeProperty.cycleMonth}\",${data.totalCollected},${data.totalExpenses},${data.netBalance},${data.pendingRentTotal}")
                appendLine()
                appendLine("Date,Category,Title,Vendor,Tag,Payment Mode,Status,Amount INR")
                data.expenses.forEach { exp ->
                    appendLine("\"${exp.dateLabel}\",\"${exp.categoryEnum.label}\",\"${exp.title.replace("\"", "\"\"")}\",\"${exp.vendorName.replace("\"", "\"\"")}\",\"${exp.tagLabel.replace("\"", "\"\"")}\",\"${exp.paymentMode}\",\"${exp.statusBadge}\",${exp.amount}")
                }
            }
            file.writeText(csv)

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "${data.activeProperty.name} Excel CSV Report (${data.activeProperty.cycleMonth})")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Export CA Excel CSV"))
            true
        } catch (_: Exception) {
            false
        }
    }
}
