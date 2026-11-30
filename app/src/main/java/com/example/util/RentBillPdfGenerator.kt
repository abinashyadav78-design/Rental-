package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyConfig
import com.example.data.model.WhatsAppBillingFormatter
import com.example.data.model.currentCycleMonthLabel
import java.io.File
import java.io.FileOutputStream

/**
 * Generates and manages per-tenant monthly rental bill PDFs locally inside
 * private app storage (`filesDir/tenant_docs/bills/`) for viewing, downloading,
 * and sharing without ever exposing bills publicly.
 */
object RentBillPdfGenerator {

    private const val BILLS_SUBDIR = "tenant_docs/bills"

    fun buildBillFileName(
        flat: FlatUnit,
        monthKey: String
    ): String {
        val safeMonth = monthKey.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val safeFlat = flat.flatNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { flat.id }
        val safeTenant = TenantDocumentManager.sanitizeToken(flat.tenantName, "Tenant")
        return "RentBill_${safeMonth}_${safeFlat}_${safeTenant}.pdf".take(120)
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

            y += 86f
            if (property.upiId.isNotBlank()) {
                canvas.drawText("Owner UPI ID for Payment: ${property.upiId}", 40f, y, bodyPaint)
                y += 20f
            }
            canvas.drawText("Due Date: ${breakdown.dueDate}", 40f, y, bodyPaint)
            y += 32f
            canvas.drawLine(40f, y, 555f, y, dividerPaint)
            y += 22f
            canvas.drawText("Thank you. Rental Management Team.", 40f, y, mutedPaint)

            document.finishPage(page)
            FileOutputStream(file).use { out -> document.writeTo(out) }
            document.close()
            file
        } catch (_: Exception) {
            null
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
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(viewIntent, "Open Rental Bill PDF").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            shareRentBillPdf(context, pdfFile, "Rental Bill")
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
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Download / Share Rental Bill PDF").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }
}
