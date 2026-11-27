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
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyConfig
import com.example.ui.RentLedgerDashboardData
import com.example.ui.components.formatInr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

enum class PortalAccessStatus {
    CHECKING,
    REACHABLE,
    BLOCKED_403,
    UNREACHABLE
}

data class PortalCheckResult(
    val status: PortalAccessStatus,
    val httpCode: Int? = null,
    val message: String = ""
)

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

    /**
     * Classifies an HTTP status code returned by a state electricity portal.
     */
    fun classifyPortalHttpCode(code: Int): PortalCheckResult = when (code) {
        in 200..399 -> PortalCheckResult(
            status = PortalAccessStatus.REACHABLE,
            httpCode = code,
            message = "Official portal is reachable on this network."
        )
        401, 403, 406 -> PortalCheckResult(
            status = PortalAccessStatus.BLOCKED_403,
            httpCode = code,
            message = "State board portal returned HTTP $code Forbidden (geo-block or firewall on this network). Use Scan Bill Photo, Meter Calculator, or All-India BBPS below instead."
        )
        else -> PortalCheckResult(
            status = PortalAccessStatus.UNREACHABLE,
            httpCode = code,
            message = "Official portal returned HTTP $code. Use Scan Bill Photo, Meter Calculator, or All-India BBPS below."
        )
    }

    /**
     * Performs a lightweight reachability check with standard mobile browser headers so the app
     * detects HTTP 403 Forbidden / geo-blocked Indian DISCOM portals before dumping users into a broken error page.
     */
    suspend fun checkPortalReachability(url: String): PortalCheckResult = withContext(Dispatchers.IO) {
        if (url.isBlank()) {
            return@withContext PortalCheckResult(
                status = PortalAccessStatus.UNREACHABLE,
                message = "No portal URL configured."
            )
        }
        var connection: HttpURLConnection? = null
        try {
            val target = URL(url)
            connection = (target.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = 3500
                readTimeout = 3500
                setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                )
                setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                setRequestProperty("Accept-Language", "en-IN,en;q=0.9")
            }
            val code = connection.responseCode
            classifyPortalHttpCode(code)
        } catch (_: Exception) {
            PortalCheckResult(
                status = PortalAccessStatus.UNREACHABLE,
                httpCode = null,
                message = "Could not reach the state board server directly on this network. Use Scan Bill Photo, Meter Calculator, or All-India BBPS below."
            )
        } finally {
            connection?.disconnect()
        }
    }

    fun buildBillMessageText(
        property: PropertyConfig,
        flat: FlatUnit
    ): String = buildString {
        val discom = IndiaElectricityCatalog.resolveForProperty(property)
        appendLine("Dear ${flat.tenantName.ifBlank { "Resident" }},")
        appendLine("Your rent bill for ${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber} (${property.name}) for ${property.cycleMonth} is ready.")
        appendLine()
        appendLine("• Monthly Rent: ${formatInr(flat.monthlyRent)}")
        if (flat.electricityBillAmount > 0L) {
            val idPart = if (flat.uscNumber.isNotBlank()) "${discom.consumerIdLabel} ${flat.uscNumber}, " else ""
            appendLine("• Electricity (${discom.shortName} ${idPart}${flat.unitsConsumed} units): ${formatInr(flat.electricityBillAmount)}")
        }
        if (flat.commonElectricityAmount > 0L) {
            appendLine("• Common Current Bill: ${formatInr(flat.commonElectricityAmount)}")
        }
        if (flat.waterBillAmount > 0L) {
            appendLine("• Water Charges: ${formatInr(flat.waterBillAmount)}")
        }
        if (flat.pendingAmount > 0L) {
            appendLine("• Current Balance Due: ${formatInr(flat.pendingAmount)}")
        }
        appendLine("• Total Cycle Bill: ${formatInr(flat.totalPayableBill)}")
        if (property.slabAlertEnabled && flat.unitsConsumed > property.unitAlertThreshold) {
            appendLine()
            appendLine("⚠️ High Usage Advisory: ${flat.unitsConsumed} units recorded (exceeds ${property.unitAlertThreshold}U normal slab threshold). Slab 4 rate applied.")
        }
        val upiId = property.upiId.trim()
        if (upiId.isNotBlank()) {
            val payAmt = if (flat.pendingAmount > 0L) flat.pendingAmount else flat.totalPayableBill
            val encodedNote = URLEncoder.encode("Rent Flat ${flat.flatNumber} ${property.cycleMonth}", "UTF-8")
            appendLine()
            appendLine("Pay via UPI: upi://pay?pa=$upiId&pn=${URLEncoder.encode(property.name, "UTF-8")}&am=$payAmt&cu=INR&tn=$encodedNote")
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

    fun launchSmsDispatch(
        context: Context,
        property: PropertyConfig,
        flat: FlatUnit
    ): Boolean {
        val message = buildBillMessageText(property, flat)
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
                context.startActivity(Intent.createChooser(fallback, "Send Bill Message"))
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
            appendLine("RentLedger Batch Bill Summary — ${property.name} (${property.cycleMonth})")
            appendLine("Electricity Board: ${discom.shortName} (${discom.stateName})")
            appendLine("=====================================")
            pendingFlats.forEach { flat ->
                appendLine("${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber} | ${flat.tenantName} (${flat.tenantPhone})")
                appendLine("  Payable: ${formatInr(if (flat.pendingAmount > 0L) flat.pendingAmount else flat.totalPayableBill)} | ${discom.consumerIdLabel} ${flat.uscNumber} (${flat.unitsConsumed}U)")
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
            canvas.drawText("RentLedger — Monthly CA Statement", 36f, y, titlePaint)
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
