package com.example

import com.example.data.PaymentGatewayClient
import com.example.data.model.DEFAULT_PAYMENT_FUNCTIONS_BASE_URL
import com.example.data.model.DEFAULT_RAZORPAY_PAYMENT_LINK
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.data.model.PaymentGatewayConfig
import com.example.data.model.PropertyConfig
import com.example.data.model.SubscriptionPlanTier
import com.example.util.PlatformActions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaymentGatewayClientTest {

    @Test
    fun trustedRazorpayUrlAllowsRazorpayMeAndRejectsSpoofedOrInsecureUrls() {
        assertTrue(
            PaymentGatewayClient.isTrustedRazorpayCheckoutUrl(
                "https://razorpay.me/@vanitha4270?amount=EPec5evqGoRk2C8icWNJlQ%3D%3D"
            )
        )
        assertTrue(PaymentGatewayClient.isTrustedRazorpayCheckoutUrl("https://rzp.io/l/test123"))
        assertTrue(PaymentGatewayClient.isTrustedRazorpayCheckoutUrl("https://pages.razorpay.com/pl_abc"))

        assertFalse(PaymentGatewayClient.isTrustedRazorpayCheckoutUrl("http://razorpay.me/@vanitha4270"))
        assertFalse(PaymentGatewayClient.isTrustedRazorpayCheckoutUrl("https://evilrazorpay.me/@vanitha4270"))
        assertFalse(PaymentGatewayClient.isTrustedRazorpayCheckoutUrl("https://evil.com/razorpay.me"))
        assertFalse(PaymentGatewayClient.isTrustedRazorpayCheckoutUrl("javascript:alert(1)"))
    }

    @Test
    fun resolveDirectCheckoutUrlUsesConfiguredRazorpayMeLinkByDefaultAndForLegacyPlaceholder() {
        val defaultConfig = PaymentGatewayConfig()
        assertEquals(
            DEFAULT_RAZORPAY_PAYMENT_LINK,
            PaymentGatewayClient.resolveDirectCheckoutUrl(defaultConfig, SubscriptionPlanTier.MONTHLY)
        )

        val legacyDefaultFunctionsConfig = PaymentGatewayConfig(
            functionsBaseUrl = DEFAULT_PAYMENT_FUNCTIONS_BASE_URL
        )
        assertEquals(
            DEFAULT_RAZORPAY_PAYMENT_LINK,
            PaymentGatewayClient.resolveDirectCheckoutUrl(
                legacyDefaultFunctionsConfig,
                SubscriptionPlanTier.HALF_YEARLY
            )
        )

        val customTierLink = "https://rzp.io/l/custom-yearly"
        val tierOverrideConfig = PaymentGatewayConfig(yearlyPlanId = customTierLink)
        assertEquals(
            customTierLink,
            PaymentGatewayClient.resolveDirectCheckoutUrl(tierOverrideConfig, SubscriptionPlanTier.YEARLY)
        )

        val customBackendConfig = PaymentGatewayConfig(
            functionsBaseUrl = "https://us-central1-custom-project.cloudfunctions.net"
        )
        assertNull(
            PaymentGatewayClient.resolveDirectCheckoutUrl(customBackendConfig, SubscriptionPlanTier.MONTHLY)
        )
    }

    @Test
    fun tenantBillMessageOmitsUnsignedUpiDeepLinkAndAllowsVerifiedRazorpayLink() {
        val personalUpiProperty = PropertyConfig(
            id = "prop_1",
            name = "Nandigama Heights",
            cycleMonth = "Dec 2026",
            upiId = "owner@oksbi"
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

        val personalUpiMsg = PlatformActions.buildBillMessageText(personalUpiProperty, pendingFlat)
        assertFalse(personalUpiMsg.contains("upi://pay", ignoreCase = true))
        assertTrue(personalUpiMsg.contains("• UPI ID: owner@oksbi"))
        assertTrue(personalUpiMsg.contains("• Amount: ₹12,000"))

        val razorpayProperty = personalUpiProperty.copy(
            upiId = "https://razorpay.me/@vanitha4270?amount=EPec5evqGoRk2C8icWNJlQ%3D%3D"
        )
        val razorpayMsg = PlatformActions.buildBillMessageText(razorpayProperty, pendingFlat)
        assertFalse(razorpayMsg.contains("upi://pay", ignoreCase = true))
        assertTrue(
            razorpayMsg.contains(
                "Pay Online (₹12,000): https://razorpay.me/@vanitha4270?amount=EPec5evqGoRk2C8icWNJlQ%3D%3D"
            )
        )

        val paidFlat = pendingFlat.copy(status = FlatStatus.PAID.name, pendingAmount = 0L)
        val paidMsg = PlatformActions.buildBillMessageText(personalUpiProperty, paidFlat)
        assertFalse(paidMsg.contains("upi://pay", ignoreCase = true))
        assertFalse(paidMsg.contains("Pay via GPay"))
        assertTrue(paidMsg.contains("Paid / Settled"))
    }
}
