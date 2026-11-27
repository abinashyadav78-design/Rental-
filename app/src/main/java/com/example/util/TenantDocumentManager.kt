package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.IndiaElectricityCatalog
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyConfig
import com.example.data.model.UnitCategory
import com.example.notifications.RentDueCalculator
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object TenantDocumentManager {

    private const val TENANT_DOCS_DIR = "tenant_docs"
    private const val AGREEMENTS_DIR = "agreements"
    private val UPI_REGEX = Regex("^[a-zA-Z0-9._\\-]{2,64}@[a-zA-Z0-9.\\-]{2,32}$")

    fun sanitizeToken(raw: String, fallback: String): String {
        val cleaned = raw.trim()
            .replace(Regex("[^a-zA-Z0-9]+"), "_")
            .trim('_')
            .take(36)
        return cleaned.ifBlank { fallback }
    }

    /**
     * Deterministically allocates a structured Rental Agreement PDF filename
     * from the tenant form data (e.g., Rental_Agreement_Flat_101_Ananya_Rao.pdf
     * or Rental_Agreement_Shop_S_01_Apollo_Pharmacy.pdf).
     */
    fun allocateRentalAgreementFileName(
        unitCategory: UnitCategory,
        flatNumber: String,
        tenantName: String
    ): String {
        val prefix = if (unitCategory == UnitCategory.COMMERCIAL) "Shop" else "Flat"
        val safeUnit = sanitizeToken(flatNumber, "Unit")
        val safeTenant = sanitizeToken(tenantName, "Tenant")
        return "Rental_Agreement_${prefix}_${safeUnit}_${safeTenant}.pdf".take(120)
    }

    fun formatAadhaarNumber(raw: String): String {
        val digits = raw.filter { it.isDigit() }.take(12)
        return digits.chunked(4).joinToString(" ")
    }

    fun maskAadhaarNumber(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        if (digits.isEmpty()) return ""
        return if (digits.length >= 4) {
            "XXXX-XXXX-${digits.takeLast(4)}"
        } else {
            "XXXX-$digits"
        }
    }

    fun isValidAadhaarNumber(raw: String): Boolean {
        val digits = raw.filter { it.isDigit() }
        return digits.length == 12
    }

    fun isValidUpiId(upi: String): Boolean {
        val trimmed = upi.trim()
        return trimmed.isNotBlank() && UPI_REGEX.matches(trimmed)
    }

    fun normalizeUpiId(upi: String): String = upi.trim().lowercase(Locale.ENGLISH)

    fun persistAadhaarPhoto(
        context: Context,
        uri: Uri,
        flatNumber: String,
        tenantName: String
    ): String? {
        return try {
            val docsDir = File(context.filesDir, TENANT_DOCS_DIR).apply { mkdirs() }
            val safeUnit = sanitizeToken(flatNumber, "Unit")
            val safeTenant = sanitizeToken(tenantName, "Tenant")
            val fileName = "Aadhaar_${safeUnit}_${safeTenant}_${System.currentTimeMillis() % 100000}.jpg".take(120)
            val target = File(docsDir, fileName)

            val bitmap = decodeScaledBitmap(context, uri, maxDim = 1280)
            if (bitmap != null) {
                FileOutputStream(target).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 86, out)
                }
                fileName
            } else {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(target).use { output -> input.copyTo(output) }
                } ?: return null
                fileName
            }
        } catch (_: Exception) {
            null
        }
    }

    fun loadAadhaarBitmap(context: Context, docName: String): Bitmap? {
        if (docName.isBlank()) return null
        val file = File(File(context.filesDir, TENANT_DOCS_DIR), docName)
        if (!file.exists()) return null
        return try {
            BitmapFactory.decodeFile(file.absolutePath)
        } catch (_: Exception) {
            null
        }
    }

    fun getAgreementFile(context: Context, fileName: String): File? {
        if (fileName.isBlank()) return null
        val file = File(File(context.filesDir, AGREEMENTS_DIR), fileName)
        return file.takeIf { it.exists() }
    }

    fun generateRentalAgreementPdf(
        context: Context,
        property: PropertyConfig,
        flatNumber: String,
        unitCategory: UnitCategory,
        unitSubtitle: String,
        tenantName: String,
        tenantPhone: String,
        aadhaarNumber: String,
        tenantUpiId: String,
        monthlyRent: Long,
        depositHeld: Long,
        rentDueDay: Int,
        uscNumber: String = "",
        ownerName: String = ""
    ): File? {
        if (flatNumber.isBlank() || tenantName.isBlank()) return null
        val fileName = allocateRentalAgreementFileName(unitCategory, flatNumber, tenantName)
        val agreementsDir = File(context.filesDir, AGREEMENTS_DIR).apply { mkdirs() }
        val outFile = File(agreementsDir, fileName)

        var pdf: PdfDocument? = null
        return try {
            val doc = PdfDocument().also { pdf = it }
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas: Canvas = page.canvas

            val emerald = Color.rgb(6, 95, 70)
            val darkInk = Color.rgb(17, 24, 39)
            val mutedInk = Color.rgb(75, 85, 99)
            val cardBg = Color.rgb(243, 248, 245)
            val dividerColor = Color.rgb(209, 213, 219)

            val headerBgPaint = Paint().apply { color = emerald; style = Paint.Style.FILL }
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(209, 250, 229)
                textSize = 10.5f
            }
            val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = emerald
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mutedInk
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = darkInk
                textSize = 10.5f
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = darkInk
                textSize = 9.8f
            }
            val cardPaint = Paint().apply { color = cardBg; style = Paint.Style.FILL }
            val linePaint = Paint().apply { color = dividerColor; strokeWidth = 1f }

            val leaseKind = if (unitCategory == UnitCategory.COMMERCIAL) {
                "COMMERCIAL SHOP LEAVE & LICENSE / RENTAL AGREEMENT"
            } else {
                "RESIDENTIAL LEAVE & LICENSE / RENTAL AGREEMENT"
            }
            val dateLabel = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date())
            val unitLabel = "${unitCategory.unitPrefix} ${flatNumber.trim()}"
            val effectiveOwner = ownerName.trim().ifBlank { "Property Owner (${property.name})" }
            val discom = IndiaElectricityCatalog.resolveForProperty(property)
            val dueOrdinal = RentDueCalculator.formatDayOrdinal(rentDueDay.coerceIn(1, 31))
            val inrFormatter = NumberFormat.getCurrencyInstance(
                Locale.Builder().setLanguage("en").setRegion("IN").build()
            ).apply {
                maximumFractionDigits = 0
            }
            val rentStr = inrFormatter.format(monthlyRent)
            val depositStr = inrFormatter.format(depositHeld)
            val aadhaarDisplay = if (aadhaarNumber.isNotBlank()) maskAadhaarNumber(aadhaarNumber) else "Pending KYC"

            // Top Banner
            canvas.drawRect(0f, 0f, 595f, 84f, headerBgPaint)
            canvas.drawText(leaseKind, 36f, 36f, titlePaint)
            canvas.drawText(
                "Allocated Document: $fileName  •  Executed on $dateLabel",
                36f,
                58f,
                subHeaderPaint
            )

            var y = 108f

            // Intro clause
            val intro = "This Rental Agreement is made on $dateLabel between $effectiveOwner (hereinafter referred to as the \"LANDLORD / OWNER\") and ${tenantName.trim()} (hereinafter referred to as the \"TENANT\") for the premises described below."
            y = drawWrappedText(canvas, intro, 36f, y, 523f, bodyPaint, 14f)
            y += 14f

            // Premises & Parties Box
            canvas.drawRoundRect(RectF(36f, y, 559f, y + 186f), 8f, 8f, cardPaint)
            var boxY = y + 20f
            canvas.drawText("1. PREMISES, TENANT KYC & UPI PARTICULARS", 48f, boxY, sectionPaint)
            boxY += 18f

            val rows = listOf(
                "Property Name & Address:" to "${property.name} — ${property.address}",
                "Premises Allotted:" to "$unitLabel (${unitSubtitle.ifBlank { unitCategory.label }})",
                "Landlord / Owner:" to effectiveOwner,
                "Tenant Full Name:" to tenantName.trim(),
                "Tenant Phone / WhatsApp:" to tenantPhone.trim().ifBlank { "Not provided" },
                "Tenant Aadhaar KYC:" to aadhaarDisplay,
                "Tenant UPI ID (Auto-Pay):" to tenantUpiId.trim().ifBlank { "Not linked" },
                "Owner Collection UPI:" to property.upiId.trim().ifBlank { "As notified by Owner" }
            )
            rows.forEach { (k, v) ->
                canvas.drawText(k, 48f, boxY, labelPaint)
                canvas.drawText(v.take(62), 205f, boxY, valuePaint)
                boxY += 18f
            }

            y += 206f

            // Financial Terms Box
            canvas.drawRoundRect(RectF(36f, y, 559f, y + 114f), 8f, 8f, cardPaint)
            var finY = y + 20f
            canvas.drawText("2. RENT, SECURITY DEPOSIT & UTILITY SCHEDULE", 48f, finY, sectionPaint)
            finY += 18f
            val finRows = listOf(
                "Monthly Rent:" to "$rentStr payable on or before the $dueOrdinal of every month",
                "Refundable Security Deposit:" to "$depositStr (refundable upon vacating, net of dues)",
                "Electricity Board & Meter:" to "${discom.shortName} (${discom.stateName}) • ${discom.consumerIdLabel}: ${uscNumber.ifBlank { "Sub-meter" }}",
                "Billing Cycle / Auto-Sync:" to "Cycle ${property.cycleMonth} • UPI receipts auto-recorded to ledger"
            )
            finRows.forEach { (k, v) ->
                canvas.drawText(k, 48f, finY, labelPaint)
                canvas.drawText(v.take(62), 205f, finY, valuePaint)
                finY += 18f
            }

            y += 136f

            // Standard Clauses
            canvas.drawText("3. STANDARD COVENANTS & TERMS OF TENANCY", 36f, y, sectionPaint)
            y += 18f
            val clauses = listOf(
                "a) Tenure & Notice: Tenancy is for an initial period of 11 (Eleven) months commencing $dateLabel, renewable by mutual consent. Either party may terminate by serving 1 (One) month prior written notice.",
                "b) Timely Rent & UPI Proof: Monthly rent shall be paid on or before the $dueOrdinal of each month via UPI (${tenantUpiId.ifBlank { "registered tenant UPI" }}) or bank transfer. Automated payment receipts are logged in RentLedger.",
                "c) Utilities & Common Charges: The Tenant shall bear individual electricity consumption charges (${discom.shortName}), water charges, and proportionate common-area electricity charges as billed monthly.",
                "d) Permitted Use & Upkeep: The premises ($unitLabel) shall be used solely for ${if (unitCategory == UnitCategory.COMMERCIAL) "lawful commercial shop operations" else "residential purposes"} without sub-letting or structural alterations.",
                "e) Security Deposit Settlement: Upon peaceful handover of keys and settlement of pending rent/utilities, the Landlord shall refund the balance of the Security Deposit ($depositStr) with a No-Objection Certificate (NOC)."
            )
            clauses.forEach { clause ->
                y = drawWrappedText(canvas, clause, 36f, y, 523f, bodyPaint, 13.5f)
                y += 8f
            }

            // Signatures section at bottom
            val sigY = maxOf(y + 24f, 735f)
            canvas.drawLine(36f, sigY, 240f, sigY, linePaint)
            canvas.drawLine(355f, sigY, 559f, sigY, linePaint)
            canvas.drawText("LANDLORD / OWNER SIGNATURE", 36f, sigY + 15f, labelPaint)
            canvas.drawText(effectiveOwner.take(36), 36f, sigY + 29f, valuePaint)
            canvas.drawText("TENANT SIGNATURE", 355f, sigY + 15f, labelPaint)
            canvas.drawText("${tenantName.trim().take(28)} ($unitLabel)", 355f, sigY + 29f, valuePaint)

            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mutedInk
                textSize = 8.5f
            }
            canvas.drawText(
                "Generated by RentLedger • $fileName • $dateLabel",
                36f,
                820f,
                footerPaint
            )

            doc.finishPage(page)
            FileOutputStream(outFile).use { stream ->
                doc.writeTo(stream)
            }
            if (outFile.exists() && outFile.length() > 0L) {
                outFile
            } else {
                writeFallbackAgreementPdf(
                    outFile = outFile,
                    fileName = fileName,
                    property = property,
                    unitLabel = unitLabel,
                    unitSubtitle = unitSubtitle,
                    tenantName = tenantName,
                    tenantPhone = tenantPhone,
                    aadhaarDisplay = aadhaarDisplay,
                    tenantUpiId = tenantUpiId,
                    rentStr = rentStr,
                    depositStr = depositStr,
                    dueOrdinal = dueOrdinal,
                    ownerName = effectiveOwner,
                    dateLabel = dateLabel
                )
            }
        } catch (_: Throwable) {
            val unitLabel = "${unitCategory.unitPrefix} ${flatNumber.trim()}"
            val effectiveOwner = ownerName.trim().ifBlank { "Property Owner (${property.name})" }
            val dueOrdinal = RentDueCalculator.formatDayOrdinal(rentDueDay.coerceIn(1, 31))
            val dateLabel = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date())
            val aadhaarDisplay = if (aadhaarNumber.isNotBlank()) maskAadhaarNumber(aadhaarNumber) else "Pending KYC"
            writeFallbackAgreementPdf(
                outFile = outFile,
                fileName = fileName,
                property = property,
                unitLabel = unitLabel,
                unitSubtitle = unitSubtitle,
                tenantName = tenantName,
                tenantPhone = tenantPhone,
                aadhaarDisplay = aadhaarDisplay,
                tenantUpiId = tenantUpiId,
                rentStr = "INR $monthlyRent",
                depositStr = "INR $depositHeld",
                dueOrdinal = dueOrdinal,
                ownerName = effectiveOwner,
                dateLabel = dateLabel
            )
        } finally {
            try {
                pdf?.close()
            } catch (_: Throwable) {
            }
        }
    }

    private fun writeFallbackAgreementPdf(
        outFile: File,
        fileName: String,
        property: PropertyConfig,
        unitLabel: String,
        unitSubtitle: String,
        tenantName: String,
        tenantPhone: String,
        aadhaarDisplay: String,
        tenantUpiId: String,
        rentStr: String,
        depositStr: String,
        dueOrdinal: String,
        ownerName: String,
        dateLabel: String
    ): File? {
        return try {
            fun esc(s: String): String = s
                .replace("\\", "\\\\")
                .replace("(", "\\(")
                .replace(")", "\\)")
                .replace(Regex("[^\\x20-\\x7E]"), " ")

            val lines = listOf(
                "RENTAL AGREEMENT - ${property.name}",
                "Document: $fileName | Date: $dateLabel",
                "Landlord / Owner: $ownerName",
                "Premises: $unitLabel ($unitSubtitle) - ${property.address}",
                "Tenant Name: ${tenantName.trim()}",
                "Tenant Phone: ${tenantPhone.trim().ifBlank { "Not provided" }}",
                "Tenant Aadhaar KYC: $aadhaarDisplay",
                "Tenant UPI ID (Auto-Pay): ${tenantUpiId.trim().ifBlank { "Not linked" }}",
                "Monthly Rent: $rentStr (Due on $dueOrdinal of every month)",
                "Security Deposit: $depositStr (Refundable upon vacating)",
                "Signatures: Landlord ________________   Tenant ________________"
            )
            val streamContent = buildString {
                append("BT\n/F1 11 Tf\n40 780 Td\n16 TL\n")
                lines.forEachIndexed { idx, line ->
                    if (idx > 0) append("T*\n")
                    append("(${esc(line)}) Tj\n")
                }
                append("ET\n")
            }
            val streamBytes = streamContent.toByteArray(Charsets.US_ASCII)
            val objects = listOf(
                "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n",
                "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n",
                "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >>\nendobj\n",
                "4 0 obj\n<< /Length ${streamBytes.size} >>\nstream\n${streamContent}endstream\nendobj\n",
                "5 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n"
            )
            val pdfBytes = buildString {
                append("%PDF-1.4\n")
                val offsets = mutableListOf(0)
                objects.forEach { obj ->
                    offsets.add(length)
                    append(obj)
                }
                val xrefPos = length
                append("xref\n0 ${objects.size + 1}\n")
                append("0000000000 65535 f \n")
                offsets.drop(1).forEach { off ->
                    append(String.format(Locale.US, "%010d 00000 n \n", off))
                }
                append("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$xrefPos\n%%EOF\n")
            }.toByteArray(Charsets.US_ASCII)

            FileOutputStream(outFile).use { it.write(pdfBytes) }
            outFile
        } catch (_: Exception) {
            null
        }
    }

    fun ensureAgreementPdfForFlat(
        context: Context,
        property: PropertyConfig,
        flat: FlatUnit,
        ownerName: String = ""
    ): File? {
        val targetName = flat.rentalAgreementName.ifBlank {
            allocateRentalAgreementFileName(flat.unitCategoryEnum, flat.flatNumber, flat.tenantName)
        }
        getAgreementFile(context, targetName)?.let { return it }
        val dueDay = RentDueCalculator.parseRentDueDay(flat.nextDueLabel)
        return generateRentalAgreementPdf(
            context = context,
            property = property,
            flatNumber = flat.flatNumber,
            unitCategory = flat.unitCategoryEnum,
            unitSubtitle = flat.unitSubtitle,
            tenantName = flat.tenantName,
            tenantPhone = flat.tenantPhone,
            aadhaarNumber = flat.aadhaarNumber,
            tenantUpiId = flat.tenantUpiId,
            monthlyRent = flat.monthlyRent,
            depositHeld = flat.depositHeld,
            rentDueDay = dueDay,
            uscNumber = flat.uscNumber,
            ownerName = ownerName
        )
    }

    fun openAgreementPdf(context: Context, file: File): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Open Rental Agreement PDF"))
            true
        } catch (_: Exception) {
            shareAgreementPdf(context, file, "", "")
        }
    }

    fun shareAgreementPdf(
        context: Context,
        file: File,
        tenantName: String,
        unitLabel: String
    ): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val subject = buildString {
                append("Rental Agreement")
                if (unitLabel.isNotBlank()) append(" - $unitLabel")
                if (tenantName.isNotBlank()) append(" ($tenantName)")
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, "Attached Rental Agreement: ${file.name}")
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Rental Agreement PDF"))
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        x: Float,
        startY: Float,
        maxWidth: Float,
        paint: Paint,
        lineHeight: Float
    ): Float {
        var y = startY
        val words = text.split(" ")
        var currentLine = StringBuilder()
        words.forEach { word ->
            val candidate = if (currentLine.isEmpty()) word else "$currentLine $word"
            if (paint.measureText(candidate) <= maxWidth) {
                currentLine = StringBuilder(candidate)
            } else {
                canvas.drawText(currentLine.toString(), x, y, paint)
                y += lineHeight
                currentLine = StringBuilder(word)
            }
        }
        if (currentLine.isNotEmpty()) {
            canvas.drawText(currentLine.toString(), x, y, paint)
            y += lineHeight
        }
        return y
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sampleSize = 1
            val longest = maxOf(bounds.outWidth, bounds.outHeight)
            while (longest / sampleSize > maxDim) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        } catch (_: Exception) {
            null
        }
    }
}
