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
        // Individual electricityBillAmount (1450) is excluded; only residential commonElectricityAmount (300) is included
        assertEquals(300L, breakdown.electricity)
        assertEquals(500L, breakdown.maintenance)
        assertEquals(3450L, breakdown.previousBalance)
        assertEquals(19250L, breakdown.totalAmount)
        assertEquals("05 Nov 2026", breakdown.dueDate)

        val message = WhatsAppBillingFormatter.buildOfficialWhatsAppBillMessage(flat, property, "Nov 2026")
        val expected = """
            Dear Aarav Sharma,

            Your rental bill for Nov 2026 is ready.

            Property: Sri Lakshmi Residency (Flat 101)

            Monthly Rent: ₹15,000
            Electricity: ₹300
            Maintenance: ₹500
            Previous Balance: ₹3,450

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

    @Test
    fun customTemplateConfig_appliesOrderLabelsDefaultsAndFraming() {
        val property = PropertyConfig(id = "prop_1", name = "Green Residency", cycleMonth = "Nov 2026")
        val flat = FlatUnit(
            id = "flat_202",
            propertyId = "prop_1",
            flatNumber = "202",
            tenantName = "Priya Verma",
            status = FlatStatus.PENDING.name,
            monthlyRent = 14000L,
            electricityBillAmount = 0L,
            waterBillAmount = 0L,
            commonElectricityAmount = 0L,
            pendingAmount = 14000L,
            nextDueLabel = "Due 5th"
        )
        val customConfig = com.example.data.model.WhatsAppAutomationConfig(
            templateVariablesOrder = listOf("tenant_name", "billing_month", "electricity", "rent", "total_amount"),
            templateVariableLabels = mapOf(
                "rent" to "Base Rent",
                "electricity" to "Power Charges",
                "total_amount" to "Net Payable"
            ),
            templateVariableDefaults = mapOf(
                "electricity" to "350"
            ),
            templateCurrencySymbol = "INR ",
            templateGreetingPrefix = "Hello",
            templateFooterText = "Regards,\nAdmin Desk"
        )

        val params = WhatsAppBillingFormatter.resolveTemplateParameters(flat, property, "Nov 2026", customConfig)
        assertEquals(listOf("tenant_name", "billing_month", "electricity", "rent", "total_amount"), params.map { it.first })
        assertEquals("350", params[2].second)
        assertEquals("14,000", params[3].second)

        val message = WhatsAppBillingFormatter.buildOfficialWhatsAppBillMessage(flat, property, "Nov 2026", customConfig)
        assertTrue(message.startsWith("Hello Priya Verma,"))
        assertTrue(message.contains("Power Charges: INR 350"))
        assertTrue(message.contains("Base Rent: INR 14,000"))
        assertTrue(message.contains("Net Payable: INR 14,000"))
        assertTrue(message.endsWith("Regards,\nAdmin Desk"))
        assertFalse(message.contains("Previous Balance"))
    }

    @Test
    fun buildMessagePreviewForType_rendersAllTypesRoutingAndEligibility() {
        val property = PropertyConfig(id = "prop_1", name = "Maple Heights", cycleMonth = "Nov 2026")
        val pendingTenant = FlatUnit(
            id = "flat_301",
            propertyId = "prop_1",
            flatNumber = "301",
            unitCategory = UnitCategory.RESIDENTIAL.name,
            tenantName = "Rohan Desai",
            status = FlatStatus.PENDING.name,
            monthlyRent = 18000L,
            electricityBillAmount = 1200L,
            waterBillAmount = 400L,
            commonElectricityAmount = 200L,
            pendingAmount = 19800L,
            nextDueLabel = "Due 5th",
            whatsappCountryCode = "+91",
            whatsappNumber = "9876543210",
            whatsappOptIn = true,
            whatsappNotificationsEnabled = true,
            whatsappSendBills = true,
            whatsappSendReminders = true,
            whatsappSendReceipts = true
        )
        val liveConfig = com.example.data.model.WhatsAppAutomationConfig(testMode = false)

        val billPreview = WhatsAppBillingFormatter.buildMessagePreviewForType(
            flat = pendingTenant,
            property = property,
            billingMonth = "Nov 2026",
            messageType = com.example.data.model.WhatsAppMessageType.MONTHLY_BILL,
            config = liveConfig
        )
        assertTrue(billPreview.isEligible)
        assertEquals("+919876543210", billPreview.recipientDisplay)
        assertEquals("RentBill_2026-11_301.pdf", billPreview.pdfFileName)
        assertEquals("rental_monthly_bill_pdf", billPreview.templateName)
        assertTrue(billPreview.messageBody.contains("Rohan Desai"))
        assertTrue(billPreview.messageBody.contains("₹19,800"))
        assertEquals(9, billPreview.resolvedParameters.size)

        val reminderPreview = WhatsAppBillingFormatter.buildMessagePreviewForType(
            flat = pendingTenant,
            property = property,
            billingMonth = "Nov 2026",
            messageType = com.example.data.model.WhatsAppMessageType.PAYMENT_REMINDER,
            config = liveConfig
        )
        assertTrue(reminderPreview.isEligible)
        assertEquals(null, reminderPreview.pdfFileName)
        assertTrue(reminderPreview.messageBody.contains("Outstanding Amount: ₹19,800"))

        val paidTenant = pendingTenant.copy(status = FlatStatus.PAID.name, pendingAmount = 0L)
        val paidOverduePreview = WhatsAppBillingFormatter.buildMessagePreviewForType(
            flat = paidTenant,
            property = property,
            billingMonth = "Nov 2026",
            messageType = com.example.data.model.WhatsAppMessageType.OVERDUE_REMINDER,
            config = liveConfig
        )
        assertFalse(paidOverduePreview.isEligible)
        assertTrue(paidOverduePreview.eligibilityReason.contains("Payment already confirmed"))

        val receiptPreview = WhatsAppBillingFormatter.buildMessagePreviewForType(
            flat = paidTenant,
            property = property,
            billingMonth = "Nov 2026",
            messageType = com.example.data.model.WhatsAppMessageType.PAYMENT_CONFIRMATION,
            config = liveConfig
        )
        assertTrue(receiptPreview.isEligible)
        assertTrue(receiptPreview.messageBody.contains("Receipt Ref: RL-2026-11"))

        val testConfigWithPhone = com.example.data.model.WhatsAppAutomationConfig(
            testMode = true,
            testPhoneNumber = "9123456789"
        )
        val testRouted = WhatsAppBillingFormatter.buildMessagePreviewForType(
            flat = pendingTenant,
            property = property,
            billingMonth = "Nov 2026",
            messageType = com.example.data.model.WhatsAppMessageType.MONTHLY_BILL,
            config = testConfigWithPhone
        )
        assertTrue(testRouted.isEligible)
        assertTrue(testRouted.isTestMode)
        assertEquals("TEST → +919123456789", testRouted.recipientDisplay)

        val testConfigMissingPhone = com.example.data.model.WhatsAppAutomationConfig(
            testMode = true,
            testPhoneNumber = ""
        )
        val blockedTestMode = WhatsAppBillingFormatter.buildMessagePreviewForType(
            flat = pendingTenant,
            property = property,
            billingMonth = "Nov 2026",
            messageType = com.example.data.model.WhatsAppMessageType.MONTHLY_BILL,
            config = testConfigMissingPhone
        )
        assertFalse(blockedTestMode.isEligible)
        assertTrue(blockedTestMode.eligibilityReason.contains("Meta test phone"))
    }

    @Test
    fun buildMessagePreviewForType_prefersRealFirestoreMonthlyBillRecordWhenAvailable() {
        val property = PropertyConfig(id = "prop_1", name = "Maple Heights", cycleMonth = "Nov 2026")
        val flat = FlatUnit(
            id = "flat_401",
            propertyId = "prop_1",
            flatNumber = "401",
            unitCategory = UnitCategory.RESIDENTIAL.name,
            tenantName = "Sneha Kulkarni",
            status = FlatStatus.PENDING.name,
            monthlyRent = 15000L,
            electricityBillAmount = 900L,
            waterBillAmount = 300L,
            commonElectricityAmount = 100L,
            pendingAmount = 16300L,
            nextDueLabel = "Due 5th",
            whatsappCountryCode = "+91",
            whatsappNumber = "9876543210",
            whatsappOptIn = true,
            whatsappNotificationsEnabled = true,
            whatsappSendBills = true,
            whatsappSendReminders = true,
            whatsappSendReceipts = true
        )
        val savedBill = com.example.data.model.MonthlyBillRecord(
            id = "2026-11_flat_401",
            userId = "uid_admin",
            propertyId = "prop_1",
            propertyName = "Maple Heights Tower A",
            flatId = "flat_401",
            flatNumber = "401",
            tenantName = "Sneha Kulkarni",
            billingMonth = "Nov 2026",
            monthKey = "2026-11",
            monthlyRent = 16000L,
            electricityAmount = 1420L,
            maintenanceAmount = 650L,
            previousBalance = 1200L,
            totalAmount = 19270L,
            dueDateLabel = "07 Nov 2026",
            paid = false,
            pdfFileName = "MapleHeights_Nov2026_Flat401.pdf",
            generatedAtMillis = 1762000000000L
        )
        val liveConfig = com.example.data.model.WhatsAppAutomationConfig(testMode = false)

        val estimatePreview = WhatsAppBillingFormatter.buildMessagePreviewForType(
            flat = flat,
            property = property,
            billingMonth = "Nov 2026",
            messageType = com.example.data.model.WhatsAppMessageType.MONTHLY_BILL,
            config = liveConfig,
            billRecord = null
        )
        assertFalse(estimatePreview.hasSavedBillRecord)
        assertEquals(16300L, estimatePreview.totalAmount)
        assertEquals("RentBill_2026-11_401.pdf", estimatePreview.pdfFileName)

        val syncedPreview = WhatsAppBillingFormatter.buildMessagePreviewForType(
            flat = flat,
            property = property,
            billingMonth = "Nov 2026",
            messageType = com.example.data.model.WhatsAppMessageType.MONTHLY_BILL,
            config = liveConfig,
            billRecord = savedBill
        )
        assertTrue(syncedPreview.hasSavedBillRecord)
        assertEquals("2026-11_flat_401", syncedPreview.billId)
        assertEquals(19270L, syncedPreview.totalAmount)
        assertEquals("MapleHeights_Nov2026_Flat401.pdf", syncedPreview.pdfFileName)
        assertTrue(syncedPreview.messageBody.contains("Monthly Rent: ₹16,000"))
        assertTrue(syncedPreview.messageBody.contains("Electricity: ₹1,420"))
        assertTrue(syncedPreview.messageBody.contains("Maintenance: ₹650"))
        assertTrue(syncedPreview.messageBody.contains("Previous Balance: ₹1,200"))
        assertTrue(syncedPreview.messageBody.contains("Total Amount: ₹19,270"))
        assertTrue(syncedPreview.messageBody.contains("Due Date: 07 Nov 2026"))
        assertTrue(syncedPreview.messageBody.contains("Maple Heights Tower A (Flat 401)"))

        val paidBillReminder = WhatsAppBillingFormatter.buildMessagePreviewForType(
            flat = flat,
            property = property,
            billingMonth = "Nov 2026",
            messageType = com.example.data.model.WhatsAppMessageType.PAYMENT_REMINDER,
            config = liveConfig,
            billRecord = savedBill.copy(paid = true)
        )
        assertTrue(paidBillReminder.isPaid)
        assertFalse(paidBillReminder.isEligible)
        assertTrue(paidBillReminder.eligibilityReason.contains("Payment already confirmed"))
    }
}

