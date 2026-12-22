package com.example

import com.example.notifications.TenantUpiSnapshot
import com.example.notifications.UpiPaymentMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class UpiPaymentAutoSyncReliabilityTest {

    private val sampleTenants = listOf(
        TenantUpiSnapshot(
            flatId = "flat-101",
            propertyId = "prop-1",
            propertyName = "Sri Krishan Sai Nagar",
            flatNumber = "101",
            unitPrefix = "Flat",
            tenantName = "Ramesh Kumar Reddy",
            tenantUpiId = "",
            monthlyRent = 12000L,
            pendingAmount = 12000L,
            cycleMonth = "2026-12",
            paymentSenderName = "Ramesh Kumar",
            tenantPhone = "9618069300"
        ),
        TenantUpiSnapshot(
            flatId = "flat-102",
            propertyId = "prop-1",
            propertyName = "Sri Krishan Sai Nagar",
            flatNumber = "102",
            unitPrefix = "Flat",
            tenantName = "K. Venkatesh",
            tenantUpiId = "",
            monthlyRent = 15000L,
            pendingAmount = 15000L,
            cycleMonth = "2026-12",
            paymentSenderName = "Sri K. Venkatesh",
            tenantPhone = "9848012345"
        ),
        TenantUpiSnapshot(
            flatId = "shop-1",
            propertyId = "prop-1",
            propertyName = "Sri Krishan Sai Nagar",
            flatNumber = "S-01",
            unitPrefix = "Shop",
            tenantName = "Ananya Rao",
            tenantUpiId = "ananya@okhdfcbank",
            monthlyRent = 25000L,
            pendingAmount = 25000L,
            cycleMonth = "2026-12",
            paymentSenderName = "Ananya Enterprises",
            tenantPhone = "9000112233"
        )
    )

    @Test
    fun phonePeSentToYourBankAccount_isDetectedAsIncomingPayment() {
        val parsed = UpiPaymentMatcher.parseNotification(
            packageName = "com.phonepe.app",
            title = "Money Received",
            text = "Ramesh Kumar has sent ₹12,000 to your HDFC Bank account"
        )
        assertNotNull("PhonePe 'sent to your bank account' must parse as incoming credit", parsed)
        assertEquals(12000L, parsed!!.amountInr)
        val matched = UpiPaymentMatcher.matchTenant(parsed, sampleTenants)
        assertNotNull(matched)
        assertEquals("flat-101", matched!!.snapshot.flatId)
    }

    @Test
    fun gpayPaidToYourBankAccount_isDetectedAsIncomingPayment() {
        val parsed = UpiPaymentMatcher.parseNotification(
            packageName = "com.google.android.apps.nbu.paisa.user",
            title = "Google Pay",
            text = "Ramesh Kumar paid ₹12,000 to your bank account"
        )
        assertNotNull("GPay 'paid to your bank account' must parse as incoming credit", parsed)
        assertEquals(12000L, parsed!!.amountInr)
        val matched = UpiPaymentMatcher.matchTenant(parsed, sampleTenants)
        assertNotNull(matched)
        assertEquals("flat-101", matched!!.snapshot.flatId)
    }

    @Test
    fun outgoingDebitsAndPaidToSomeone_areStrictlyRejected() {
        val debit1 = UpiPaymentMatcher.parseNotification(
            packageName = "com.google.android.apps.nbu.paisa.user",
            title = "Google Pay",
            text = "You paid ₹15,000 to Ananya Rao"
        )
        val debit2 = UpiPaymentMatcher.parseNotification(
            packageName = "com.phonepe.app",
            title = "PhonePe",
            text = "Paid to Ananya Rao ₹15,000 from your SBI account"
        )
        val debit3 = UpiPaymentMatcher.parseNotification(
            packageName = "com.google.android.apps.messaging",
            title = "VM-HDFCBK",
            text = "HDFC Bank: Rs 12000.00 debited from A/c XX1234 via UPI/P2A/434512345678/RAMESH KUMAR"
        )
        assertNull(debit1)
        assertNull(debit2)
        assertNull(debit3)
    }

    @Test
    fun indianBankSmsFormats_withAxisP2A_concatenatedName_andAvlBalance_matchCorrectly() {
        // Axis/Kotak UPI/P2A format with concatenated sender name RAMESHKUMAR
        val axisSms = UpiPaymentMatcher.parseRawSmsText(
            rawMessage = "INR. 12,000.00 credited to your A/c XX4321 on 05-12-26. Info: UPI/P2A/434512345678/RAMESHKUMAR. Avl Bal INR. 1,45,000.00",
            senderHint = "AX-AXISBK"
        )
        assertNotNull(axisSms)
        assertEquals(12000L, axisSms!!.amountInr)
        val matchedAxis = UpiPaymentMatcher.matchTenant(axisSms, sampleTenants)
        assertNotNull(matchedAxis)
        assertEquals("flat-101", matchedAxis!!.snapshot.flatId)

        // HDFC SMS where balance appears before credit amount
        val hdfcSms = UpiPaymentMatcher.parseRawSmsText(
            rawMessage = "Avl Bal Rs. 2,50,000.00. Update: Rs: 25,000.00 credited to A/c XX9988 from VPA ananya@okhdfcbank (ANANYA ENTERPRISES)",
            senderHint = "AD-HDFCBK"
        )
        assertNotNull(hdfcSms)
        assertEquals(25000L, hdfcSms!!.amountInr)
        val matchedHdfc = UpiPaymentMatcher.matchTenant(hdfcSms, sampleTenants)
        assertNotNull(matchedHdfc)
        assertEquals("shop-1", matchedHdfc!!.snapshot.flatId)
    }

    @Test
    fun southIndianInitialReversedAndHonorificName_matchesBankSms() {
        val sbiSms = UpiPaymentMatcher.parseRawSmsText(
            rawMessage = "Dear SBI User, your A/c X1234-credited by Rs.15000 on 05Dec26 transfer from VENKATESH K Ref No 434500112233",
            senderHint = "VM-SBIPSG"
        )
        assertNotNull(sbiSms)
        assertEquals(15000L, sbiSms!!.amountInr)
        val matched = UpiPaymentMatcher.matchTenant(sbiSms, sampleTenants)
        assertNotNull("VENKATESH K should match K. Venkatesh / Sri K. Venkatesh", matched)
        assertEquals("flat-102", matched!!.snapshot.flatId)
    }

    @Test
    fun phoneNumberInUpiVpa_matchesEvenWhenBankHidesFullName() {
        val bankSms = UpiPaymentMatcher.parseRawSmsText(
            rawMessage = "Your A/c XX7890 is credited with Rs.12,000.00 via UPI from VPA 9618069300@ybl Ref 434599887766",
            senderHint = "JD-ICICIB"
        )
        assertNotNull(bankSms)
        assertEquals("9618069300@ybl", bankSms!!.senderUpiId)
        val matched = UpiPaymentMatcher.matchTenant(bankSms, sampleTenants)
        assertNotNull("9618069300@ybl should match tenant with phone 9618069300", matched)
        assertEquals("flat-101", matched!!.snapshot.flatId)
    }

    @Test
    fun truncatedBankName_matchesTenantFullName() {
        val truncatedSms = UpiPaymentMatcher.parseRawSmsText(
            rawMessage = "Rs/- 12000 credited to your account via IMPS/P2A/9988776655/RAMESH KUMAR RED",
            senderHint = "VM-KOTAKB"
        )
        assertNotNull(truncatedSms)
        assertEquals(12000L, truncatedSms!!.amountInr)
        val matched = UpiPaymentMatcher.matchTenant(truncatedSms, sampleTenants)
        assertNotNull("Truncated bank name 'RAMESH KUMAR RED' should match 'Ramesh Kumar Reddy'", matched)
        assertEquals("flat-101", matched!!.snapshot.flatId)
    }
}
