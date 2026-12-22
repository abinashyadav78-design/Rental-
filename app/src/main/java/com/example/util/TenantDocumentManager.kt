package com.example.util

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
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyConfig
import com.example.data.model.TenantDocumentCategory
import com.example.data.model.TenantDocumentItem
import com.example.data.model.UnitCategory
import com.example.notifications.RentDueCalculator
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.NumberFormat
import java.util.Locale

data class AgreementRenderInput(
    val property: PropertyConfig,
    val flatNumber: String,
    val unitCategory: UnitCategory,
    val unitSubtitle: String,
    val tenantName: String,
    val tenantPhone: String,
    val aadhaarNumber: String,
    val monthlyRent: Long,
    val depositHeld: Long,
    val rentDueDay: Int,
    val details: TenantAgreementDetails = TenantAgreementDetails()
)

data class AgreementPagePreview(
    val pageNumber: Int,
    val title: String,
    val content: String
)

object TenantDocumentManager {

    private const val TENANT_DOCS_DIR = "tenant_docs"
    private const val AGREEMENTS_DIR = "agreements"
    private val UPI_REGEX = Regex("^[a-zA-Z0-9._\\-]{2,64}@[a-zA-Z0-9.\\-]{2,32}$")

    private data class Page1LayoutPreset(
        val topStartY: Float,
        val bodySize: Float,
        val titleSize: Float,
        val lineHeight: Float,
        val gapScale: Float
    )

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
        val prefix = if (unitCategory == UnitCategory.COMMERCIAL) "Commercial_Shop" else "Residential_Flat"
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

    fun formatIndianAmount(amount: Long): String {
        val formatter = NumberFormat.getNumberInstance(
            Locale.Builder().setLanguage("en").setRegion("IN").build()
        )
        return formatter.format(amount.coerceAtLeast(0L))
    }

    fun amountToIndianWords(amount: Long): String {
        val safe = amount.coerceAtLeast(0L)
        if (safe == 0L) return "Rupees Zero Only"
        return "Rupees ${convertNumberToIndianWords(safe)} Only"
    }

    fun numberToWords(number: Int): String {
        if (number <= 0) return "Zero"
        return convertNumberToIndianWords(number.toLong())
    }

    private fun convertNumberToIndianWords(n: Long): String {
        val ones = arrayOf(
            "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine",
            "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen",
            "Seventeen", "Eighteen", "Nineteen"
        )
        val tens = arrayOf(
            "", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety"
        )

        fun belowThousand(num: Int): String {
            val sb = StringBuilder()
            val hundred = num / 100
            val rem = num % 100
            if (hundred > 0) {
                sb.append(ones[hundred]).append(" Hundred")
                if (rem > 0) sb.append(" ")
            }
            if (rem > 0) {
                if (rem < 20) {
                    sb.append(ones[rem])
                } else {
                    sb.append(tens[rem / 10])
                    if (rem % 10 > 0) sb.append(" ").append(ones[rem % 10])
                }
            }
            return sb.toString()
        }

        val parts = mutableListOf<String>()
        var remaining = n
        val crore = (remaining / 10_000_000L).toInt()
        if (crore > 0) {
            parts.add("${convertNumberToIndianWords(crore.toLong())} Crore")
            remaining %= 10_000_000L
        }
        val lakh = (remaining / 100_000L).toInt()
        if (lakh > 0) {
            parts.add("${belowThousand(lakh)} Lakh")
            remaining %= 100_000L
        }
        val thousand = (remaining / 1_000L).toInt()
        if (thousand > 0) {
            parts.add("${belowThousand(thousand)} Thousand")
            remaining %= 1_000L
        }
        val last = remaining.toInt()
        if (last > 0) {
            parts.add(belowThousand(last))
        }
        return parts.joinToString(" ").trim()
    }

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
        return loadTenantDocBitmap(context, docName)
    }

    fun getTenantDocFile(context: Context, docName: String): File? {
        if (docName.isBlank()) return null
        val file = File(File(context.filesDir, TENANT_DOCS_DIR), docName)
        return file.takeIf { it.exists() }
    }

    fun loadTenantDocBitmap(context: Context, docName: String, maxDim: Int = 1024): Bitmap? {
        val file = getTenantDocFile(context, docName) ?: return null
        if (docName.endsWith(".pdf", ignoreCase = true)) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sampleSize = 1
            val longest = maxOf(bounds.outWidth, bounds.outHeight)
            while (longest > 0 && longest / sampleSize > maxDim) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        } catch (_: Exception) {
            null
        }
    }

    fun persistTenantDocument(
        context: Context,
        uri: Uri,
        flatNumber: String,
        tenantName: String,
        category: TenantDocumentCategory,
        customLabel: String = ""
    ): TenantDocumentItem? {
        return try {
            val docsDir = File(context.filesDir, TENANT_DOCS_DIR).apply { mkdirs() }
            val resolvedMime = context.contentResolver.getType(uri).orEmpty().ifBlank { "image/jpeg" }
            val isPdf = resolvedMime.equals("application/pdf", ignoreCase = true) ||
                uri.toString().endsWith(".pdf", ignoreCase = true)
            val extension = if (isPdf) "pdf" else "jpg"
            val nowMillis = System.currentTimeMillis()
            val safeUnit = sanitizeToken(flatNumber, "Unit")
            val safeTenant = sanitizeToken(tenantName, "Tenant")
            val fileName = "${category.shortPrefix}_${safeUnit}_${safeTenant}_${nowMillis % 1000000}.$extension".take(120)
            val target = File(docsDir, fileName)

            if (!isPdf) {
                val bitmap = decodeScaledBitmap(context, uri, maxDim = 1600)
                if (bitmap != null) {
                    FileOutputStream(target).use { out ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
                    }
                } else {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(target).use { output -> input.copyTo(output) }
                    } ?: return null
                }
            } else {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(target).use { output -> input.copyTo(output) }
                } ?: return null
            }

            if (!target.exists() || target.length() <= 0L) return null

            TenantDocumentItem(
                id = "doc_${nowMillis}",
                category = category,
                label = customLabel.trim().ifBlank { category.label }.take(60),
                fileName = fileName,
                mimeType = if (isPdf) "application/pdf" else "image/jpeg",
                uploadedAtMillis = nowMillis
            )
        } catch (_: Exception) {
            null
        }
    }

    fun deleteTenantDocFile(context: Context, docName: String): Boolean {
        val file = getTenantDocFile(context, docName) ?: return false
        return try {
            file.delete()
        } catch (_: Exception) {
            false
        }
    }

    fun openTenantDocument(context: Context, doc: TenantDocumentItem): Boolean {
        val file = getTenantDocFile(context, doc.fileName) ?: return false
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val mime = if (doc.isPdf) "application/pdf" else "image/*"
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Open ${doc.label}"))
            true
        } catch (_: Exception) {
            shareTenantDocument(context, doc, "", "")
        }
    }

    fun shareTenantDocument(
        context: Context,
        doc: TenantDocumentItem,
        tenantName: String,
        unitLabel: String
    ): Boolean {
        val file = getTenantDocFile(context, doc.fileName) ?: return false
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val mime = if (doc.isPdf) "application/pdf" else "image/jpeg"
            val subject = buildString {
                append(doc.label)
                if (unitLabel.isNotBlank()) append(" - $unitLabel")
                if (tenantName.isNotBlank()) append(" ($tenantName)")
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, "Tenant Document: $subject")
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share ${doc.label}"))
            true
        } catch (_: Exception) {
            false
        }
    }

    fun getAgreementFile(context: Context, fileName: String): File? {
        if (fileName.isBlank()) return null
        val file = File(File(context.filesDir, AGREEMENTS_DIR), fileName)
        return file.takeIf { it.exists() }
    }

    private data class ResolvedAgreementCopy(
        val isCommercial: Boolean,
        val executionDate: String,
        val commencementDate: String,
        val durationMonths: Int,
        val landlordBlock: String,
        val tenantParagraphs: List<String>,
        val propertyRecital: String,
        val page2Clauses: List<String>,
        val page3Clauses: List<String>,
        val witnessIntro: String
    )

    private fun buildResolvedAgreementCopy(input: AgreementRenderInput): ResolvedAgreementCopy {
        val isCommercial = input.unitCategory == UnitCategory.COMMERCIAL
        val details = input.details
        val executionDate = details.executionDate.trim().ifBlank { TenantAgreementProfileStore.todayDateString() }
        val commencementDate = details.commencementDate.trim().ifBlank { executionDate }
        val durationMonths = details.durationMonths.coerceIn(1, 120)
        val durationWords = numberToWords(durationMonths)

        val unitPrefix = if (isCommercial) "Shop No." else "Flat No."
        val unitLabel = if (input.flatNumber.isNotBlank()) {
            val subtitlePart = input.unitSubtitle.trim().takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
            "$unitPrefix ${input.flatNumber.trim()}$subtitlePart"
        } else {
            if (isCommercial) "Commercial Shop" else "Residential Flat"
        }

        val tenantNameClean = input.tenantName.trim().ifBlank { "____________________________" }
        val ageText = details.tenantAge.trim().ifBlank { "____" }
        val occupationText = details.tenantOccupation.trim().ifBlank {
            if (isCommercial) "Business" else "________________"
        }
        val fatherNameText = details.tenantFatherName.trim()
        val addressText = details.tenantPermanentAddress.trim().ifBlank {
            "________________________________________"
        }
        val phoneText = input.tenantPhone.trim().ifBlank { "__________________" }
        val aadhaarFormatted = formatAadhaarNumber(input.aadhaarNumber)
            .ifBlank { "______________________" }

        val landlordBlock = details.landlordDetails.trim()
            .ifBlank { TenantAgreementProfileStore.DEFAULT_LANDLORD_DETAILS }
        val propertyAddress = details.propertyAddress.trim()
            .ifBlank { TenantAgreementProfileStore.DEFAULT_PROPERTY_ADDRESS }

        val tenantParagraphs = if (isCommercial) {
            val businessNameText = details.businessName.trim()
                .ifBlank { input.unitSubtitle.trim() }
                .ifBlank { tenantNameClean }
            val sOfPart = fatherNameText.ifBlank { "________________________" }
            listOf(
                "M/S. $businessNameText represented by its proprietor",
                "SRI. $tenantNameClean S/O $sOfPart, aged about $ageText years,",
                "Occupation: $occupationText, R/o. $addressText,",
                "CELL NO: $phoneText   AADHAAR No. $aadhaarFormatted"
            )
        } else {
            val fatherClause = if (fatherNameText.isNotBlank()) ", S/O. $fatherNameText" else ""
            listOf(
                "SRI. $tenantNameClean$fatherClause, aged about $ageText years, Occupation:: $occupationText, " +
                    "R/o. House No. $addressText, CELL NO: $phoneText, AADHAAR No. $aadhaarFormatted."
            )
        }

        val purposeLabel = if (isCommercial) "Commercial" else "Residential"
        val propertyRecital =
            "WHEREAS the LANDLORD/OWNER herein is the sole absolute owner and peaceful possessor of " +
                "$propertyAddress, (hereinafter to SAID PROPERTY). And the owner is entitled to enter into " +
                "any kind of Rent or Agreement without any hindrance or objection from anyone. And whereas " +
                "the TENANT/S herein has requested to give LET OUT PREMISES ($unitLabel) for $purposeLabel " +
                "purposes, and both have accepted on the following terms & conditions."

        val rentDisplay = if (input.monthlyRent > 0L) {
            "Rs. ${formatIndianAmount(input.monthlyRent)}/- (${amountToIndianWords(input.monthlyRent)})"
        } else {
            "Rs. ____________/-"
        }
        val depositDisplay = if (input.depositHeld > 0L) {
            "Rs. ${formatIndianAmount(input.depositHeld)}/- (${amountToIndianWords(input.depositHeld)})"
        } else {
            "Rs. ____________/-"
        }
        val dueOrdinal = RentDueCalculator.formatDayOrdinal(input.rentDueDay.coerceIn(1, 31))

        val clause1 =
            "1. In pursuance of the above said agreement the LANDLORD/OWNER and the TENANT/S herein fixed " +
                "an amount of $rentDisplay as Rent which amount shall be paid by the TENANT/S to the " +
                "LANDLORD/OWNER on or before $dueOrdinal of every month towards \"SECURITY DEPOSIT\" " +
                "$depositDisplay of the said premises ($unitLabel) subject to the condition that the said " +
                "amount shall be refundable at the time of vacating of the said premises and if any damages, " +
                "repairs, or unpaid electricity bills or water bills amount will be deducted from the advance " +
                "amount. No refund of Advance amount if vacating before 6 months."

        val clause2 =
            "2. That this rental agreement is for $durationMonths ($durationWords) Months and the tenancy " +
                "commencing from $commencementDate. That TENANT/S herein shall hand over the physical and " +
                "vacant possession of the LET-OUT PREMISES to the LANDLORD/OWNER in the same condition as " +
                "it is being let out."

        val clause3 =
            "3. That the above rent is exclusive of the electricity and maintenance charges etc., which " +
                "shall be borne by the TENANT separately and the TENANT hereby undertakes to keep all such " +
                "bill payments up to date and he shall be responsible for any arrears during the period of " +
                "tenancy and for any disconnections etc.,"

        val clause4 =
            "4. The OWNER can terminate the Tenancy if the TENANT is in default of paying the rent for " +
                "more than one month or indiscipline behavior with the owner or Tenants. If the Tenant fails " +
                "to pay the rent the same shall be adjusted out of the deposited amount."

        val clause5 =
            "5. TENANT shall at all times during the continuance of the tenancy should maintain the " +
                "premises with all fitting and fixtures in clean, tidy and healthy condition and shall hand " +
                "over back the possession in the condition in which the premises has been handed over to him " +
                "at the time of his agreement. That in case any damages done to the SCHEDULE MENTIONED " +
                "PROPERTY during the period of tenancy, the TENANT shall pay all such damages, expenses etc., " +
                "for such damages done by him. Any damages or leakages inside the premises should be taken " +
                "care by the Tenant and outside premises will be taken care by owner."

        val commonPage3Clauses = listOf(
            "6. Either TENANT or OWNER can terminate this Rental Agreement at any time during the tenancy of the agreement period by giving Two months advance notice.",
            "7. The TENANT shall not let out or sublet the said premises or any part thereof to any third party and in case to contravene the said condition he would be liable for victimization without notice.",
            "8. On the expiration or earlier determination of the rental agreement the TENANT shall deliver peaceful vacant possession of the premises together with all improvement if any done thereon without any claim for compensation on that account.",
            "9. Tenant shall allow the OWNER to enter the premises at convenient hours to inspect the state and condition of the demised premises.",
            "10. The monthly rent will be enhanced @10% over the present rent, in case of any renewal of rental agreement for a period of 11 months and such enhancement shall be carried out for every 11 months, renewal rental agreement and a fresh rental agreement must be executed."
        )

        val tailClauses = if (isCommercial) {
            listOf(
                "11. TENANT should not avoid any calls or messages received from the owner.",
                "12. If delay in the monthly rent payment intimation should be given to the owner when the Rent bill is generated.",
                "13. All matters pertaining to this agreement shall have the jurisdiction of courts in M.M. Dist/Hyderabad only."
            )
        } else {
            listOf(
                "11. TENANT's are allowed for only 1 or 2 two wheeler parking in the premises, no car parking.",
                "12. TENANT should not avoid any calls or messages received from the owner.",
                "13. If delay in the monthly rent payment intimation should be given to the owner when the Rent bill is generated.",
                "14. Only Small Families are preferable 5 Members Max.",
                "15. All matters pertaining to this agreement shall have the jurisdiction of courts in M.M. Dist/Hyderabad only."
            )
        }

        val witnessIntro =
            "In WITNESS WHEREOF both the parties hereto have signed this RENTAL AGREEMENT with their " +
                "respective free will and consent on this day, month and year first above written."

        return ResolvedAgreementCopy(
            isCommercial = isCommercial,
            executionDate = executionDate,
            commencementDate = commencementDate,
            durationMonths = durationMonths,
            landlordBlock = landlordBlock,
            tenantParagraphs = tenantParagraphs,
            propertyRecital = propertyRecital,
            page2Clauses = listOf(clause1, clause2, clause3, clause4, clause5),
            page3Clauses = commonPage3Clauses + tailClauses,
            witnessIntro = witnessIntro
        )
    }

    /**
     * Returns a structured 3-page text preview mirroring the exact Residential or Commercial
     * Rental Agreement PDF so landlords can inspect auto-filled fields live in the app.
     */
    fun buildAgreementPagesPreview(input: AgreementRenderInput): List<AgreementPagePreview> {
        val copy = buildResolvedAgreementCopy(input)
        val page1 = buildString {
            appendLine("RENTAL AGREEMENT")
            appendLine()
            appendLine(
                "This RENTAL AGREEMENT is made and executed on the ${copy.executionDate} at " +
                    "${TenantAgreementProfileStore.DEFAULT_EXECUTION_PLACE} by and between:"
            )
            appendLine()
            appendLine(copy.landlordBlock)
            appendLine()
            appendLine(
                "Hereinafter referred to as \"LANDLORD/OWNER\", which expression shall mean and include " +
                    "his legal heirs, successors, representatives, executors, administrators etc., of the first part."
            )
            appendLine()
            appendLine("AND")
            appendLine()
            copy.tenantParagraphs.forEach { appendLine(it) }
            appendLine()
            appendLine(
                "Hereinafter referred to as the \"TENANT/S\", which expression shall mean and include all his " +
                    "legal heirs, assigns, administrators etc of the Second Part."
            )
            appendLine()
            append("Contd. ..2.")
        }

        val page2 = buildString {
            appendLine(":: 2 ::")
            appendLine()
            appendLine(copy.propertyRecital)
            appendLine()
            appendLine("NOW THIS RENTAL AGREEMENT WITNESSETH AS FOLLOWS:-")
            appendLine()
            copy.page2Clauses.forEach { clause ->
                appendLine(clause)
                appendLine()
            }
            append("Contd. .3 ..")
        }

        val page3 = buildString {
            appendLine(":: 3 ::")
            appendLine()
            copy.page3Clauses.forEach { clause ->
                appendLine(clause)
                appendLine()
            }
            appendLine(copy.witnessIntro)
            appendLine()
            appendLine("WITNESSES : -")
            appendLine("1) ______________________          SIGN. OF THE OWNER")
            append("2) ______________________          SIGN. OF THE TENANT")
        }

        val kindLabel = if (copy.isCommercial) "Commercial" else "Residential"
        return listOf(
            AgreementPagePreview(1, "Page 1 • ₹50 Bond Paper ($kindLabel)", page1),
            AgreementPagePreview(2, "Page 2 • Rent, Deposit & Clauses 1–5", page2),
            AgreementPagePreview(3, "Page 3 • Clauses 6–${if (copy.isCommercial) 13 else 15} & Signatures", page3)
        )
    }

    /**
     * Generates the exact 3-page A4 Residential or Commercial Rental Agreement PDF
     * matching the landlord's legal stamp-paper templates with all tenant fields auto-filled.
     */
    fun generateRentalAgreementPdf(
        context: Context,
        input: AgreementRenderInput
    ): File? {
        if (input.flatNumber.isBlank() || input.tenantName.isBlank()) return null
        val fileName = allocateRentalAgreementFileName(
            unitCategory = input.unitCategory,
            flatNumber = input.flatNumber,
            tenantName = input.tenantName
        )
        val agreementsDir = File(context.filesDir, AGREEMENTS_DIR).apply { mkdirs() }
        val outFile = File(agreementsDir, fileName)
        val copy = buildResolvedAgreementCopy(input)

        var pdf: PdfDocument? = null
        return try {
            val doc = PdfDocument().also { pdf = it }
            val pageWidth = 595
            val pageHeight = 842
            val marginX = 56f
            val contentWidth = pageWidth - marginX * 2f

            val blackInk = Color.rgb(17, 17, 17)
            val regularPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = blackInk
                textSize = 11f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = blackInk
                textSize = 11f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val titleUnderlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = blackInk
                textSize = 12f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                isUnderlineText = true
            }
            val pageNumberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = blackInk
                textSize = 11f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textAlign = Paint.Align.CENTER
            }
            val rightFooterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = blackInk
                textSize = 10.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textAlign = Paint.Align.RIGHT
            }
            val lineHeight = 16.5f

            // ==================== PAGE 1 (Rs. 50 Bond / Stamp-Paper Layout) ====================
            val page1Info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
            val page1 = doc.startPage(page1Info)
            val c1: Canvas = page1.canvas

            val execLine = "This RENTAL AGREEMENT is made and executed on the ${copy.executionDate} at " +
                "${TenantAgreementProfileStore.DEFAULT_EXECUTION_PLACE} by and between:"
            val landlordFooter =
                "Hereinafter referred to as “LANDLORD/OWNER”, which expression shall mean and include " +
                    "his legal heirs, successors, representatives, executors, administrators etc., of the first part."
            val tenantFooter =
                "Hereinafter referred to as the “TENANT/S”, which expression shall mean and include all his " +
                    "legal heirs, assigns, administrators etc of the Second Part."

            // Standard Indian Rs. 50 Non-Judicial Stamp / Bond Paper header occupies the top ~5.3–5.5 in (~380–395 pt).
            // Auto-select the largest clean typography preset that starts below the Rs. 50 stamp header
            // and fits comfortably above "Contd. ..2." at the bottom of the A4 page.
            val page1FooterY = pageHeight - 36f
            val page1MaxBottomY = page1FooterY - 20f
            val page1Presets = listOf(
                Page1LayoutPreset(topStartY = 396f, bodySize = 10.8f, titleSize = 11.8f, lineHeight = 15.2f, gapScale = 1.0f),
                Page1LayoutPreset(topStartY = 392f, bodySize = 10.3f, titleSize = 11.3f, lineHeight = 14.4f, gapScale = 0.88f),
                Page1LayoutPreset(topStartY = 386f, bodySize = 9.7f, titleSize = 10.7f, lineHeight = 13.5f, gapScale = 0.78f),
                Page1LayoutPreset(topStartY = 380f, bodySize = 9.1f, titleSize = 10.1f, lineHeight = 12.6f, gapScale = 0.68f),
                Page1LayoutPreset(topStartY = 372f, bodySize = 8.4f, titleSize = 9.4f, lineHeight = 11.6f, gapScale = 0.58f)
            )

            val p1RegularPaint = Paint(regularPaint)
            val p1BoldPaint = Paint(boldPaint)
            val p1TitlePaint = Paint(titleUnderlinePaint)

            fun measurePage1EndY(preset: Page1LayoutPreset): Float {
                p1RegularPaint.textSize = preset.bodySize
                p1BoldPaint.textSize = preset.bodySize
                p1TitlePaint.textSize = preset.titleSize
                val g = preset.gapScale
                val lh = preset.lineHeight
                var y = preset.topStartY
                y += 22f * g
                y += countWrappedLines(execLine, contentWidth, p1RegularPaint) * lh + 10f * g
                y += countWrappedLines(copy.landlordBlock, contentWidth, p1BoldPaint) * lh + 9f * g
                y += countWrappedLines(landlordFooter, contentWidth, p1RegularPaint) * lh + 16f * g
                y += 20f * g
                copy.tenantParagraphs.forEach { para ->
                    y += countWrappedLines(para, contentWidth, p1BoldPaint) * lh + 3f * g
                }
                y += 8f * g
                y += countWrappedLines(tenantFooter, contentWidth, p1RegularPaint) * lh
                return y
            }

            val chosenPreset = page1Presets.firstOrNull { measurePage1EndY(it) <= page1MaxBottomY }
                ?: page1Presets.last()

            p1RegularPaint.textSize = chosenPreset.bodySize
            p1BoldPaint.textSize = chosenPreset.bodySize
            p1TitlePaint.textSize = chosenPreset.titleSize
            val p1LineHeight = chosenPreset.lineHeight
            val p1Gap = chosenPreset.gapScale

            var y1 = chosenPreset.topStartY
            drawCenteredUnderlinedText(c1, "RENTAL AGREEMENT", pageWidth / 2f, y1, p1TitlePaint)
            y1 += 22f * p1Gap

            y1 = drawWrappedText(c1, execLine, marginX, y1, contentWidth, p1RegularPaint, p1LineHeight)
            y1 += 10f * p1Gap

            y1 = drawWrappedText(c1, copy.landlordBlock, marginX, y1, contentWidth, p1BoldPaint, p1LineHeight)
            y1 += 9f * p1Gap

            y1 = drawWrappedText(c1, landlordFooter, marginX, y1, contentWidth, p1RegularPaint, p1LineHeight)
            y1 += 16f * p1Gap

            drawCenteredUnderlinedText(c1, "AND", pageWidth / 2f, y1, p1TitlePaint)
            y1 += 20f * p1Gap

            copy.tenantParagraphs.forEach { para ->
                y1 = drawWrappedText(c1, para, marginX, y1, contentWidth, p1BoldPaint, p1LineHeight)
                y1 += 3f * p1Gap
            }
            y1 += 8f * p1Gap

            drawWrappedText(c1, tenantFooter, marginX, y1, contentWidth, p1RegularPaint, p1LineHeight)

            c1.drawText("Contd. ..2.", pageWidth - marginX, page1FooterY, rightFooterPaint)
            doc.finishPage(page1)

            // ==================== PAGE 2 (Recital + Clauses 1–5) ====================
            val page2Info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 2).create()
            val page2 = doc.startPage(page2Info)
            val c2: Canvas = page2.canvas

            var y2 = 68f
            c2.drawText(":: 2 ::", pageWidth / 2f, y2, pageNumberPaint)
            y2 += 26f

            y2 = drawWrappedText(c2, copy.propertyRecital, marginX, y2, contentWidth, regularPaint, lineHeight)
            y2 += 20f

            c2.drawText("NOW THIS RENTAL AGREEMENT WITNESSETH AS FOLLOWS:-", marginX, y2, titleUnderlinePaint)
            y2 += 26f

            val clause2LineHeight = 15.8f
            copy.page2Clauses.forEach { clause ->
                y2 = drawWrappedText(c2, clause, marginX, y2, contentWidth, regularPaint, clause2LineHeight)
                y2 += 12f
            }

            c2.drawText("Contd. .3 ..", pageWidth - marginX, pageHeight - 46f, rightFooterPaint)
            doc.finishPage(page2)

            // ==================== PAGE 3 (Clauses 6–15/13 + Signatures) ====================
            val page3Info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 3).create()
            val page3 = doc.startPage(page3Info)
            val c3: Canvas = page3.canvas

            var y3 = 68f
            c3.drawText(":: 3 ::", pageWidth / 2f, y3, pageNumberPaint)
            y3 += 26f

            val clause3LineHeight = if (copy.isCommercial) 16f else 15.2f
            val clause3Gap = if (copy.isCommercial) 12f else 9.5f
            copy.page3Clauses.forEach { clause ->
                y3 = drawWrappedText(c3, clause, marginX, y3, contentWidth, regularPaint, clause3LineHeight)
                y3 += clause3Gap
            }

            y3 += 8f
            y3 = drawWrappedText(c3, copy.witnessIntro, marginX, y3, contentWidth, regularPaint, clause3LineHeight)
            y3 += 22f

            c3.drawText("WITNESSES : -", marginX, y3, titleUnderlinePaint)
            y3 += 32f

            val sigRightX = pageWidth - marginX - 140f
            c3.drawText("1) ________________________", marginX, y3, regularPaint)
            c3.drawText("SIGN. OF THE OWNER", sigRightX, y3, boldPaint)
            y3 += 36f

            c3.drawText("2) ________________________", marginX, y3, regularPaint)
            c3.drawText("SIGN. OF THE TENANT", sigRightX, y3, boldPaint)

            doc.finishPage(page3)

            FileOutputStream(outFile).use { stream ->
                doc.writeTo(stream)
            }
            if (outFile.exists() && outFile.length() > 0L) {
                outFile
            } else {
                writeFallbackAgreementPdf(outFile, buildAgreementPagesPreview(input))
            }
        } catch (_: Throwable) {
            writeFallbackAgreementPdf(outFile, buildAgreementPagesPreview(input))
        } finally {
            try {
                pdf?.close()
            } catch (_: Throwable) {
            }
        }
    }

    /**
     * Backward-compatible overload used by older callers; automatically loads persisted
     * TenantAgreementDetails for the unit when [details] is not passed explicitly.
     */
    fun generateRentalAgreementPdf(
        context: Context,
        property: PropertyConfig,
        flatNumber: String,
        unitCategory: UnitCategory,
        unitSubtitle: String,
        tenantName: String,
        tenantPhone: String,
        aadhaarNumber: String,
        @Suppress("UNUSED_PARAMETER") tenantUpiId: String = "",
        monthlyRent: Long,
        depositHeld: Long,
        rentDueDay: Int,
        @Suppress("UNUSED_PARAMETER") uscNumber: String = "",
        @Suppress("UNUSED_PARAMETER") ownerName: String = "",
        details: TenantAgreementDetails? = null
    ): File? {
        val resolvedDetails = details ?: TenantAgreementProfileStore.loadForUnit(
            context = context,
            propertyId = property.id,
            flatId = null,
            unitCategory = unitCategory,
            flatNumber = flatNumber
        )
        return generateRentalAgreementPdf(
            context = context,
            input = AgreementRenderInput(
                property = property,
                flatNumber = flatNumber,
                unitCategory = unitCategory,
                unitSubtitle = unitSubtitle,
                tenantName = tenantName,
                tenantPhone = tenantPhone,
                aadhaarNumber = aadhaarNumber,
                monthlyRent = monthlyRent,
                depositHeld = depositHeld,
                rentDueDay = rentDueDay,
                details = resolvedDetails
            )
        )
    }

    private fun drawCenteredUnderlinedText(
        canvas: Canvas,
        text: String,
        centerX: Float,
        y: Float,
        paint: Paint
    ) {
        val width = paint.measureText(text)
        canvas.drawText(text, centerX - width / 2f, y, paint)
    }

    private fun writeFallbackAgreementPdf(
        outFile: File,
        pages: List<AgreementPagePreview>
    ): File? {
        return try {
            fun esc(s: String): String = s
                .replace("\\", "\\\\")
                .replace("(", "\\(")
                .replace(")", "\\)")
                .replace(Regex("[^\\x20-\\x7E]"), " ")

            val lines = pages.flatMap { page ->
                page.content.lines().flatMap { raw ->
                    if (raw.length <= 82) listOf(raw) else raw.chunked(82)
                } + listOf("")
            }.take(45)

            val streamContent = buildString {
                append("BT\n/F1 10 Tf\n40 790 Td\n14 TL\n")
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
        @Suppress("UNUSED_PARAMETER") ownerName: String = "",
        detailsOverride: TenantAgreementDetails? = null,
        forceRegenerate: Boolean = true
    ): File? {
        if (!forceRegenerate) {
            val targetName = flat.rentalAgreementName.ifBlank {
                allocateRentalAgreementFileName(flat.unitCategoryEnum, flat.flatNumber, flat.tenantName)
            }
            getAgreementFile(context, targetName)?.let { return it }
        }
        val details = detailsOverride ?: TenantAgreementProfileStore.loadForUnit(
            context = context,
            propertyId = property.id,
            flatId = flat.id,
            unitCategory = flat.unitCategoryEnum,
            flatNumber = flat.flatNumber
        )
        val dueDay = RentDueCalculator.parseRentDueDay(flat.nextDueLabel)
        return generateRentalAgreementPdf(
            context = context,
            input = AgreementRenderInput(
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
                details = details
            )
        )
    }

    fun copyFileToUri(context: Context, sourceFile: File, targetUri: Uri): Boolean {
        return try {
            FileInputStream(sourceFile).use { input ->
                context.contentResolver.openOutputStream(targetUri)?.use { output ->
                    input.copyTo(output)
                } ?: return false
            }
            true
        } catch (_: Exception) {
            false
        }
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

    private fun wrapTextToLines(
        text: String,
        maxWidth: Float,
        paint: Paint
    ): List<String> {
        val result = mutableListOf<String>()
        val rawLines = text.split("\n")
        rawLines.forEach { rawLine ->
            val words = rawLine.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (words.isEmpty()) return@forEach
            var currentLine = StringBuilder()
            words.forEach { word ->
                val candidate = if (currentLine.isEmpty()) word else "$currentLine $word"
                if (paint.measureText(candidate) <= maxWidth) {
                    currentLine = StringBuilder(candidate)
                } else {
                    if (currentLine.isNotEmpty()) {
                        result.add(currentLine.toString())
                    }
                    currentLine = StringBuilder(word)
                }
            }
            if (currentLine.isNotEmpty()) {
                result.add(currentLine.toString())
            }
        }
        return result
    }

    private fun countWrappedLines(
        text: String,
        maxWidth: Float,
        paint: Paint
    ): Int = wrapTextToLines(text, maxWidth, paint).size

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
        wrapTextToLines(text, maxWidth, paint).forEach { line ->
            canvas.drawText(line, x, y, paint)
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
