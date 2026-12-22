package com.example

import android.app.Activity
import android.content.ContextWrapper
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.NoCredentialException
import com.example.data.formatFirestoreErrorMessage
import com.example.notifications.TenantUpiSnapshot
import com.example.notifications.UpiPaymentMatcher
import com.example.ui.auth.findActivity
import com.example.ui.auth.formatGoogleSignInError
import com.example.ui.auth.isFatalFirebaseAuthSessionError
import com.example.ui.auth.isPlayServicesError8OrTransient
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.firestore.FirebaseFirestoreException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Error8AndBugFixesTest {

    @Test
    fun authError8DetectionAndFormatting_handlesPlayServicesError8AndOtherCodes() {
        val error8Api = RuntimeException("8: INTERNAL_ERROR")
        val error8Bracket = RuntimeException("Sign-in failed with [8] internal error")
        val error28436 = RuntimeException("Developer console transient [28436]")
        val unknownCred = GetCredentialUnknownException("Unexpected provider error")
        val networkErr = RuntimeException("7: NETWORK_ERROR")
        val devErr = RuntimeException("10: DEVELOPER_ERROR")
        val noCred = NoCredentialException("No credentials available")

        assertTrue(isPlayServicesError8OrTransient(error8Api))
        assertTrue(isPlayServicesError8OrTransient(error8Bracket))
        assertTrue(isPlayServicesError8OrTransient(error28436))
        assertTrue(isPlayServicesError8OrTransient(unknownCred))
        assertFalse(isPlayServicesError8OrTransient(networkErr))

        assertTrue(formatGoogleSignInError(error8Api).contains("Error 8"))
        assertTrue(formatGoogleSignInError(networkErr).contains("Network error"))
        assertTrue(formatGoogleSignInError(devErr).contains("Error 10"))
        assertTrue(formatGoogleSignInError(noCred).contains("No Google account found"))
    }

    @Test
    fun fatalFirebaseAuthSessionError_detectsExpiredRevokedDisabledAndIgnoresNetworkErrors() {
        val tokenExpired = FirebaseAuthException("ERROR_USER_TOKEN_EXPIRED", "User token has expired")
        val userDisabled = FirebaseAuthException("ERROR_USER_DISABLED", "User account disabled")
        val invalidRefresh = RuntimeException("INVALID_REFRESH_TOKEN from securetoken")
        val networkErr = RuntimeException("A network error (such as timeout, interrupted connection) has occurred.")

        assertTrue(isFatalFirebaseAuthSessionError(tokenExpired))
        assertTrue(isFatalFirebaseAuthSessionError(userDisabled))
        assertTrue(isFatalFirebaseAuthSessionError(invalidRefresh))
        assertFalse(isFatalFirebaseAuthSessionError(networkErr))
    }

    @Test
    fun contextFindActivity_unwrapsNestedContextWrappersSafely() {
        val activity = Robolectric.buildActivity(Activity::class.java).create().get()
        val wrappedOnce = ContextWrapper(activity)
        val wrappedTwice = ContextWrapper(wrappedOnce)

        assertSame(activity, activity.findActivity())
        assertSame(activity, wrappedTwice.findActivity())
    }

    @Test
    fun formatFirestoreErrorMessage_mapsError8ResourceExhaustedAndUnavailable() {
        val error8 = FirebaseFirestoreException(
            "RESOURCE_EXHAUSTED: Quota exceeded",
            FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED
        )
        val unavailable = FirebaseFirestoreException(
            "UNAVAILABLE",
            FirebaseFirestoreException.Code.UNAVAILABLE
        )
        val denied = FirebaseFirestoreException(
            "PERMISSION_DENIED",
            FirebaseFirestoreException.Code.PERMISSION_DENIED
        )

        assertTrue(formatFirestoreErrorMessage(error8, "fallback").contains("Error 8"))
        assertTrue(formatFirestoreErrorMessage(unavailable, "fallback").contains("Retry Sync"))
        assertTrue(formatFirestoreErrorMessage(denied, "fallback").contains("Permission denied"))
    }

    @Test
    fun upiPaymentMatcher_acceptsCreditAlertsWithPaymentToYourAndRejectsOutgoingPayments() {
        val creditWithPaymentToYour = UpiPaymentMatcher.parseNotification(
            packageName = "com.snapwork.hdfc",
            title = "HDFC Bank Alert",
            text = "Payment to your A/c XX4210 credited with Rs. 15,000 from Ramesh Sharma"
        )
        assertNotNull(creditWithPaymentToYour)
        assertEquals(15000L, creditWithPaymentToYour!!.amountInr)

        val outgoingPaymentTo = UpiPaymentMatcher.parseNotification(
            packageName = "com.snapwork.hdfc",
            title = "HDFC Bank Alert",
            text = "Payment to Vendor Corp of Rs. 5,000 completed"
        )
        assertNull(outgoingPaymentTo)
    }

    @Test
    fun upiPaymentMatcher_disambiguatesMultiUnitTenantByExactAmountAndExactAlias() {
        val tenants = listOf(
            TenantUpiSnapshot(
                flatId = "flat_101",
                propertyId = "prop_1",
                propertyName = "Emerald Heights",
                flatNumber = "101",
                unitPrefix = "Flat",
                tenantName = "Ramesh Sharma",
                tenantUpiId = "ramesh@okicici",
                monthlyRent = 15000L,
                pendingAmount = 15000L,
                cycleMonth = "Nov 2026",
                paymentSenderName = "RAMESH SHARMA"
            ),
            TenantUpiSnapshot(
                flatId = "shop_s01",
                propertyId = "prop_1",
                propertyName = "Emerald Heights",
                flatNumber = "S-01",
                unitPrefix = "Shop",
                tenantName = "Ramesh Sharma",
                tenantUpiId = "ramesh@okicici",
                monthlyRent = 25000L,
                pendingAmount = 25000L,
                cycleMonth = "Nov 2026",
                paymentSenderName = "RAMESH SHARMA"
            )
        )

        val shopPayment = UpiPaymentMatcher.parseNotification(
            packageName = "com.google.android.apps.nbu.paisa.user",
            title = "RAMESH SHARMA",
            text = "Paid you ₹25,000"
        )
        assertNotNull(shopPayment)
        val matchedShop = UpiPaymentMatcher.matchTenant(shopPayment!!, tenants)
        assertNotNull(matchedShop)
        assertEquals("shop_s01", matchedShop!!.snapshot.flatId)

        val flatPayment = UpiPaymentMatcher.parseNotification(
            packageName = "com.google.android.apps.nbu.paisa.user",
            title = "RAMESH SHARMA",
            text = "Paid you ₹15,000"
        )
        assertNotNull(flatPayment)
        val matchedFlat = UpiPaymentMatcher.matchTenant(flatPayment!!, tenants)
        assertNotNull(matchedFlat)
        assertEquals("flat_101", matchedFlat!!.snapshot.flatId)
    }

    @Test
    fun upiPaymentMatcher_matchesWhenSenderIsInShortTextLineAndAmountInBigText() {
        val tenants = listOf(
            TenantUpiSnapshot(
                flatId = "flat_205",
                propertyId = "prop_2",
                propertyName = "Palm Residency",
                flatNumber = "205",
                unitPrefix = "Flat",
                tenantName = "Kiran Reddy",
                tenantUpiId = "",
                monthlyRent = 18000L,
                pendingAmount = 18000L,
                cycleMonth = "Nov 2026",
                paymentSenderName = "KIRAN KUMAR REDDY"
            )
        )
        // Simulates EXTRA_BIG_TEXT having amount while EXTRA_TEXT (passed in textLines) holds sender name
        val parsed = UpiPaymentMatcher.parseNotification(
            packageName = "com.phonepe.app",
            title = "Money Received",
            text = "₹18,000 credited to your HDFC Bank A/c via UPI",
            textLines = listOf("From KIRAN KUMAR REDDY")
        )
        assertNotNull(parsed)
        val matched = UpiPaymentMatcher.matchTenant(parsed!!, tenants)
        assertNotNull(matched)
        assertEquals("flat_205", matched!!.snapshot.flatId)
        assertEquals("KIRAN KUMAR REDDY", matched.matchedSenderName)
    }
}
