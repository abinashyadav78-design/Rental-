package com.example

import android.graphics.Color
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyConfig
import com.example.util.UpiQrCodeGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UpiQrCodeGeneratorTest {

    @Test
    fun buildScannablePayloadCreatesStaticP2pUpiQrWithoutAmountParameter() {
        val payload = UpiQrCodeGenerator.buildScannablePayload(
            upiOrRazorpayLink = " owner.rent@oksbi ",
            payeeName = "Nandigama Rental Heights"
        )
        assertEquals(
            "upi://pay?pa=owner.rent@oksbi&pn=Nandigama%20Rental%20Heights&cu=INR",
            payload
        )
        assertFalse("Static P2P UPI QR must omit am= to avoid bank security blocks", payload!!.contains("&am="))
        assertFalse("Payee name must use %20 encoding rather than +", payload.contains("+"))
    }

    @Test
    fun buildScannablePayloadPreservesVerifiedRazorpayHttpsUrl() {
        val link = "https://razorpay.me/@vanitha4270?amount=EPec5evqGoRk2C8icWNJlQ%3D%3D"
        val payload = UpiQrCodeGenerator.buildScannablePayload(
            upiOrRazorpayLink = link,
            payeeName = "My Property"
        )
        assertEquals(link, payload)
    }

    @Test
    fun buildScannablePayloadRejectsInvalidOrUntrustedInputs() {
        assertNull(UpiQrCodeGenerator.buildScannablePayload("", "My Property"))
        assertNull(UpiQrCodeGenerator.buildScannablePayload("   ", "My Property"))
        assertNull(UpiQrCodeGenerator.buildScannablePayload("not-a-valid-vpa", "My Property"))
        assertNull(UpiQrCodeGenerator.buildScannablePayload("http://razorpay.me/@test", "My Property"))
        assertNull(UpiQrCodeGenerator.buildScannablePayload("https://evil.example.com/pay", "My Property"))
        assertNull(UpiQrCodeGenerator.buildScannablePayload("javascript:alert(1)", "My Property"))
    }

    @Test
    fun generateQrBitmapProducesCrispBlackAndWhiteMatrix() {
        val payload = UpiQrCodeGenerator.buildScannablePayload("landlord@ybl", "Green View")!!
        val bitmap = UpiQrCodeGenerator.generateQrBitmap(payload, sizePx = 256)
        assertNotNull(bitmap)
        assertEquals(256, bitmap!!.width)
        assertEquals(256, bitmap.height)

        var hasBlack = false
        var hasWhite = false
        for (y in 0 until bitmap.height step 4) {
            for (x in 0 until bitmap.width step 4) {
                val pixel = bitmap.getPixel(x, y)
                if (pixel == Color.BLACK) hasBlack = true
                if (pixel == Color.WHITE) hasWhite = true
            }
        }
        assertTrue("QR bitmap should contain dark modules", hasBlack)
        assertTrue("QR bitmap should contain light quiet zone/modules", hasWhite)
    }

    @Test
    fun renderShareableUpiQrCardBitmapWorksForPropertyAndUnpaidTenant() {
        val property = PropertyConfig(
            id = "prop_1",
            name = "Nandigama Heights",
            cycleMonth = "Dec 2026",
            upiId = "landlord@oksbi"
        )
        val pendingFlat = FlatUnit(
            id = "flat_101",
            propertyId = "prop_1",
            flatNumber = "101",
            tenantName = "Ravi Kumar",
            monthlyRent = 12000L,
            pendingAmount = 12000L,
            status = FlatStatus.PENDING.name
        )

        val propertyCard = UpiQrCodeGenerator.renderShareableUpiQrCardBitmap(property, null)
        assertNotNull(propertyCard)
        assertEquals(1080, propertyCard!!.width)
        assertEquals(1320, propertyCard.height)

        val tenantCard = UpiQrCodeGenerator.renderShareableUpiQrCardBitmap(property, pendingFlat)
        assertNotNull(tenantCard)
        assertEquals(1080, tenantCard!!.width)
        assertEquals(1460, tenantCard.height)

        val emptyUpiProp = property.copy(upiId = "")
        assertNull(UpiQrCodeGenerator.renderShareableUpiQrCardBitmap(emptyUpiProp, pendingFlat))
    }
}
