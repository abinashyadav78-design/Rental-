package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.graphics.createBitmap
import com.example.data.PaymentGatewayClient
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyConfig
import com.example.ui.components.formatInr
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder

/**
 * Generates NPCI-compatible UPI QR codes and shareable payment cards for tenants.
 *
 * Security & NPCI Reliability Design:
 * - For personal UPI IDs (VPAs), intentionally emits a **static P2P UPI QR**
 *   (`upi://pay?pa=<vpa>&pn=<name>&cu=INR`) WITHOUT an `am=` amount parameter.
 *   Indian UPI apps (GPay, PhonePe, Paytm, BHIM) apply strict risk blocks and
 *   gallery-scan limits to unsigned dynamic P2P QRs that pre-fill `am=`, whereas
 *   static P2P QRs work reliably across both live camera scanning and gallery scanning
 *   for any rent amount.
 * - For verified Razorpay checkout URLs (`https://razorpay.me/...`, `https://rzp.io/...`, etc.),
 *   encodes the verified HTTPS URL directly.
 * - Rejects untrusted URLs or malformed VPAs (`null`).
 */
object UpiQrCodeGenerator {

    private const val EXPORTS_SUBDIR = "exports"

    fun percentEncode(raw: String): String {
        return URLEncoder.encode(raw, Charsets.UTF_8.name())
            .replace("+", "%20")
            .replace("%7E", "~")
    }

    /**
     * Builds the validated payload string to encode inside a scannable QR code,
     * or returns null if [upiOrRazorpayLink] is blank, malformed, or untrusted.
     */
    fun buildScannablePayload(
        upiOrRazorpayLink: String,
        payeeName: String
    ): String? {
        val trimmed = upiOrRazorpayLink.trim()
        if (trimmed.isBlank()) return null

        if (PaymentGatewayClient.isTrustedRazorpayCheckoutUrl(trimmed)) {
            return trimmed
        }

        if (!PaymentGatewayClient.isValidUpiVpa(trimmed)) {
            return null
        }

        val cleanName = payeeName
            .replace(Regex("[\\r\\n]+"), " ")
            .trim()
            .ifBlank { "Rent Hisab" }
            .take(50)

        return "upi://pay?pa=$trimmed&pn=${percentEncode(cleanName)}&cu=INR"
    }

    /**
     * Encodes [payload] into a crisp pure-black-on-pure-white QR [Bitmap]
     * with Error Correction Level M and a clean quiet zone for instant scanning.
     */
    fun generateQrBitmap(
        payload: String,
        sizePx: Int = 512
    ): Bitmap? {
        if (payload.isBlank() || sizePx <= 0) return null
        return try {
            val hints = mapOf(
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                EncodeHintType.MARGIN to 2
            )
            val matrix = QRCodeWriter().encode(
                payload,
                BarcodeFormat.QR_CODE,
                sizePx,
                sizePx,
                hints
            )
            val width = matrix.width
            val height = matrix.height
            val pixels = IntArray(width * height)
            for (y in 0 until height) {
                val rowOffset = y * width
                for (x in 0 until width) {
                    pixels[rowOffset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
                }
            }
            createBitmap(width, height).apply {
                setPixels(pixels, 0, width, 0, 0, width, height)
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Convenience helper that validates [property.upiId] and generates its scannable QR [Bitmap].
     */
    fun generatePropertyUpiQrBitmap(
        property: PropertyConfig,
        sizePx: Int = 512
    ): Bitmap? {
        val payload = buildScannablePayload(
            upiOrRazorpayLink = property.upiId,
            payeeName = property.name
        ) ?: return null
        return generateQrBitmap(payload, sizePx)
    }

    /**
     * Renders a high-contrast, WhatsApp-ready PNG payment card showing the property header,
     * optional tenant/unit/amount summary, large scannable QR code, UPI ID, and scan instructions.
     */
    fun renderShareableUpiQrCardBitmap(
        property: PropertyConfig,
        flat: FlatUnit? = null
    ): Bitmap? {
        val qrBitmap = generatePropertyUpiQrBitmap(property, sizePx = 620) ?: return null
        val isRazorpayLink = PaymentGatewayClient.isTrustedRazorpayCheckoutUrl(property.upiId.trim())
        val cardWidth = 1080
        val cardHeight = if (flat != null && !flat.isRentSettled) 1460 else 1320

        val bitmap = createBitmap(cardWidth, cardHeight)
        val canvas = Canvas(bitmap)

        // Soft neutral background
        canvas.drawColor(Color.rgb(245, 248, 246))

        // Top Emerald Banner
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(6, 78, 59)
        }
        canvas.drawRect(0f, 0f, cardWidth.toFloat(), 240f, headerPaint)

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(167, 243, 208)
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val propNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 48f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(209, 250, 229)
            textSize = 28f
            textAlign = Paint.Align.CENTER
        }

        val centerX = cardWidth / 2f
        canvas.drawText("RENT HISAB • SCAN & PAY", centerX, 76f, brandPaint)
        canvas.drawText(
            property.name.trim().ifBlank { "Rental Property" }.take(32),
            centerX,
            142f,
            propNamePaint
        )
        val cycleText = property.cycleMonth.trim().ifBlank { "Monthly Rent" }
        canvas.drawText("Rent Collection • $cycleText", centerX, 196f, subHeaderPaint)

        // Main Elevated White Card
        val cardRect = RectF(64f, 210f, cardWidth - 64f, cardHeight - 76f)
        val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(209, 223, 216)
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRoundRect(cardRect, 36f, 36f, cardBgPaint)
        canvas.drawRoundRect(cardRect, 36f, 36f, cardBorderPaint)

        var cursorY = 264f

        // Optional Tenant & Amount Summary Pill (when generated for a specific unpaid unit)
        val payAmt = if (flat != null && !flat.isRentSettled) {
            if (flat.effectivePendingAmount > 0L) flat.effectivePendingAmount else flat.totalPayableBill
        } else {
            0L
        }

        if (flat != null && !flat.isRentSettled) {
            val pillRect = RectF(112f, cursorY, cardWidth - 112f, cursorY + 150f)
            val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(236, 253, 245) }
            val pillBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(16, 185, 129)
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
            }
            canvas.drawRoundRect(pillRect, 24f, 24f, pillBg)
            canvas.drawRoundRect(pillRect, 24f, 24f, pillBorder)

            val tenantPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 32f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val amtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(6, 95, 70)
                textSize = 46f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val unitLabel = "${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber}"
            val tenantDisplay = "${flat.tenantName.ifBlank { "Resident" }} • $unitLabel".take(36)
            canvas.drawText(tenantDisplay, centerX, cursorY + 54f, tenantPaint)
            canvas.drawText("Amount Due: ${formatInr(payAmt)}", centerX, cursorY + 116f, amtPaint)
            cursorY += 186f
        } else {
            cursorY += 24f
        }

        // Framed QR Code Box
        val qrBoxSize = 660f
        val qrLeft = centerX - (qrBoxSize / 2f)
        val qrFrameRect = RectF(qrLeft, cursorY, qrLeft + qrBoxSize, cursorY + qrBoxSize)
        val qrFrameBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(6, 78, 59)
            style = Paint.Style.STROKE
            strokeWidth = 5f
        }
        canvas.drawRoundRect(qrFrameRect, 28f, 28f, cardBgPaint)
        canvas.drawRoundRect(qrFrameRect, 28f, 28f, qrFrameBorder)

        val qrDrawRect = RectF(
            qrLeft + 20f,
            cursorY + 20f,
            qrLeft + qrBoxSize - 20f,
            cursorY + qrBoxSize - 20f
        )
        canvas.drawBitmap(qrBitmap, null, qrDrawRect, Paint(Paint.FILTER_BITMAP_FLAG))

        cursorY += qrBoxSize + 54f

        // UPI ID / Link Pill
        val upiTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val upiLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 26f
            textAlign = Paint.Align.CENTER
        }
        val helperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(6, 95, 70)
            textSize = 27f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val displayId = if (isRazorpayLink) {
            "Verified Razorpay Checkout QR"
        } else {
            "UPI ID: ${property.upiId.trim()}"
        }
        canvas.drawText(displayId.take(44), centerX, cursorY, upiTextPaint)
        cursorY += 48f

        canvas.drawText(
            if (isRazorpayLink) {
                "Scan with Camera or UPI App to pay securely"
            } else {
                "Scan with GPay • PhonePe • Paytm • BHIM"
            },
            centerX,
            cursorY,
            helperPaint
        )
        cursorY += 44f

        val bottomHint = if (payAmt > 0L && !isRazorpayLink) {
            "Enter ${formatInr(payAmt)} after scanning & send payment screenshot"
        } else {
            "Safe & direct UPI transfer to landlord account"
        }
        canvas.drawText(bottomHint, centerX, cursorY, upiLabelPaint)

        return bitmap
    }

    /**
     * Saves the rendered UPI QR payment card PNG into `cacheDir/exports/`
     * (exposed securely via FileProvider with zero storage permissions).
     */
    fun saveShareableQrCardPng(
        context: Context,
        property: PropertyConfig,
        flat: FlatUnit? = null
    ): File? {
        return try {
            val bitmap = renderShareableUpiQrCardBitmap(property, flat) ?: return null
            val exportsDir = File(context.cacheDir, EXPORTS_SUBDIR).apply { mkdirs() }
            val safeProp = property.name.replace(Regex("[^A-Za-z0-9]"), "_").ifBlank { "Property" }.take(24)
            val unitToken = flat?.flatNumber?.replace(Regex("[^A-Za-z0-9]"), "_")?.take(12)
            val fileName = if (!unitToken.isNullOrBlank()) {
                "UPI_QR_${safeProp}_${unitToken}.png"
            } else {
                "UPI_QR_${safeProp}.png"
            }
            val outFile = File(exportsDir, fileName)
            FileOutputStream(outFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            if (outFile.exists() && outFile.length() > 0L) outFile else null
        } catch (_: Exception) {
            null
        }
    }
}
