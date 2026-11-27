package com.example

import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyConfig
import com.example.data.model.UnitCategory
import com.example.data.model.WhatsAppBillingFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatsAppBillingFormatterTest {

    @Test
    fun validatePhone_handlesIndianAndInternationalFormats() {
        val localIndia = WhatsAppBillingFormatter.validatePhone("9876543210", "+91")
        assertTrue(localIndia.valid)
        assertEquals("+919876543210", localIndia.e164)

        val leadingZero = WhatsAppBillingFormatter.validatePhone("098765 43210", "+91")
        assertTrue(leadingZero.valid)
        assertEquals("+919876543210", leadingZero.e164)

        val e164Explicit = WhatsAppBillingFormatter.validatePhone("+91 91234-56789", "+91")
        assertTrue(e164Explicit.valid)
        assertEquals("+919123456789", e164Explicit.e164)

        val intl = WhatsAppBillingFormatter.validatePhone("+14155550199", "+1")
        assertTrue(intl.valid)
        assertEquals("+14155550199", intl.e164)

        val invalidIndianStart = WhatsAppBillingFormatter.validatePhone("1234567890", "+91")
        assertFalse(invalidIndianStart.valid)

        val tooShort = WhatsAppBillingFormatter.validatePhone("98765", "+91")
        assertFalse(tooShort.valid)
    }

    @Test
    fun computeBreakdown_andOfficialMessage_matchExactTemplate() {
        val property = PropertyConfig(
            id = "prop_1",
            name = "Sri Lakshmi Residency",
            cycleMonth = "Nov 2026"
        )
        val flat = FlatUnit(
            id = "flat_101",
            propertyId = "prop_1",
            flatNumber = "101",
            unitCategory = UnitCategory.RESIDENTIAL.name,
            tenantName = "Aarav Sharma",
            tenantPhone = "9876543210",
            status = FlatStatus.PENDING.name,
            monthlyRent = 15000L,
            electricityBillAmount = 1450L,
            waterBillAmount = 500L,
            commonElectricityAmount = 300L,
            pendingAmount = 19250L,
            nextDueLabel = "Due 5th",
            whatsappCountryCode = "+91",
            whatsappNumber = "9876543210",
            whatsappOptIn = true,
            whatsappNotificationsEnabled = true
        )

        val breakdown = WhatsAppBillingFormatter.computeBreakdown(flat, property, "Nov 2026")
        assertEquals("Sri Lakshmi Residency (Flat 101)", breakdown.propertyName)
        assertEquals("2026-11", breakdown.monthKey)
        assertEquals(15000L, breakdown.monthlyRent)
        assertEquals(1450L, breakdown.electricity)
        assertEquals(800L, breakdown.maintenance)
        assertEquals(2000L, breakdown.previousBalance)
        assertEquals(19250L, breakdown.totalAmount)
        assertEquals("05 Nov 2026", breakdown.dueDate)

        val message = WhatsAppBillingFormatter.buildOfficialWhatsAppBillMessage(flat, property, "Nov 2026")
        val expected = """
            Dear Aarav Sharma,

            Your rental bill for Nov 2026 is ready.

            Property: Sri Lakshmi Residency (Flat 101)

            Monthly Rent: ₹15,000
            Electricity: ₹1,450
            Maintenance: ₹800
            Previous Balance: ₹2,000

            Total Amount: ₹19,250

            Due Date: 05 Nov 2026

            Please find your rental bill PDF attached.

            Thank you.
            Rental Management Team.
        """.trimIndent()
        assertEquals(expected, message)
    }

    @Test
    fun eligibilityGuards_enforceOptInAndBlockRemindersForPaidTenants() {
        val optedInPending = FlatUnit(
            id = "flat_1",
            flatNumber = "101",
            tenantName = "Aarav",
            status = FlatStatus.PENDING.name,
            monthlyRent = 12000L,
            pendingAmount = 12000L,
            whatsappCountryCode = "+91",
            whatsappNumber = "9876543210",
            whatsappOptIn = true,
            whatsappNotificationsEnabled = true,
            whatsappSendBills = true,
            whatsappSendReminders = true
        )
        assertTrue(optedInPending.isWhatsAppEligibleForBills)
        assertTrue(optedInPending.isWhatsAppEligibleForReminders)

        val paidTenant = optedInPending.copy(
            status = FlatStatus.PAID.name,
            pendingAmount = 0L,
            dueLabel = "Paid on 02 Nov"
        )
        assertTrue(paidTenant.isWhatsAppEligibleForBills)
        assertFalse(paidTenant.isWhatsAppEligibleForReminders)

        val notOptedIn = optedInPending.copy(whatsappOptIn = false)
        assertFalse(notOptedIn.isWhatsAppEligibleForBills)
        assertFalse(notOptedIn.isWhatsAppEligibleForReminders)

        val vacantUnit = optedInPending.copy(status = FlatStatus.VACANT.name)
        assertFalse(vacantUnit.isWhatsAppEligibleForBills)
        assertFalse(vacantUnit.isWhatsAppEligibleForReminders)
    }
}
