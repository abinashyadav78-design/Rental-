package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyConfig
import com.example.data.model.UnitCategory
import com.example.notifications.PendingAutoUpiPayment
import com.example.notifications.TenantUpiSnapshot
import com.example.notifications.UpiPaymentAutoSyncStore
import com.example.notifications.UpiPaymentMatcher
import com.example.ui.components.AddFlatTenantSheet
import com.example.ui.components.TenantFormSubmission
import com.example.ui.components.TenantStatementSheet
import com.example.ui.theme.RentLedgerTheme
import com.example.util.TenantDocumentManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TenantKycAndUpiAutoSyncTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun rentalAgreementFilename_allocatesCleanlyForResidentialAndCommercial() {
        val residential = TenantDocumentManager.allocateRentalAgreementFileName(
            unitCategory = UnitCategory.RESIDENTIAL,
            flatNumber = "101",
            tenantName = "Ananya Rao"
        )
        assertEquals("Rental_Agreement_Flat_101_Ananya_Rao.pdf", residential)

        val commercial = TenantDocumentManager.allocateRentalAgreementFileName(
            unitCategory = UnitCategory.COMMERCIAL,
            flatNumber = "S-01",
            tenantName = "Apollo Pharmacy & Labs"
        )
        assertEquals("Rental_Agreement_Shop_S_01_Apollo_Pharmacy_Labs.pdf", commercial)
    }

    @Test
    fun aadhaarFormattingMaskingAndUpiValidation_workCorrectly() {
        assertEquals("2345 6789 0123", TenantDocumentManager.formatAadhaarNumber("234567890123999"))
        assertEquals("XXXX-XXXX-0123", TenantDocumentManager.maskAadhaarNumber("2345 6789 0123"))
        assertTrue(TenantDocumentManager.isValidAadhaarNumber("2345 6789 0123"))
        assertFalse(TenantDocumentManager.isValidAadhaarNumber("12345"))

        assertTrue(TenantDocumentManager.isValidUpiId("ananya.rao@okhdfcbank"))
        assertTrue(TenantDocumentManager.isValidUpiId("shop01_pay@ybl"))
        assertFalse(TenantDocumentManager.isValidUpiId("invalid-upi-without-at"))
        assertFalse(TenantDocumentManager.isValidUpiId(""))
    }

    @Test
    fun generateRentalAgreementPdf_writesNonEmptyAllocatedFile() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val property = PropertyConfig(
            id = "prop_1",
            name = "Emerald Heights",
            address = "Jubilee Hills, Hyderabad",
            upiId = "owner@okicici",
            cycleMonth = "Nov 2026"
        )
        val file = TenantDocumentManager.generateRentalAgreementPdf(
            context = context,
            property = property,
            flatNumber = "302",
            unitCategory = UnitCategory.RESIDENTIAL,
            unitSubtitle = "2BHK East Facing",
            tenantName = "Meera Sen",
            tenantPhone = "+91 98765 43210",
            aadhaarNumber = "2345 6789 0123",
            tenantUpiId = "meera.sen@okhdfcbank",
            monthlyRent = 18000L,
            depositHeld = 36000L,
            rentDueDay = 5,
            uscNumber = "104829104",
            ownerName = "Rajesh Sharma"
        )
        assertNotNull(file)
        assertEquals("Rental_Agreement_Flat_302_Meera_Sen.pdf", file!!.name)
        assertEquals("agreements", file.parentFile?.name)
        assertTrue(file.exists())
        assertEquals(
            file.absolutePath,
            TenantDocumentManager.getAgreementFile(context, file.name)?.absolutePath
        )
    }

    @Test
    fun upiPaymentMatcher_matchesByUpiIdNameAndUnitAndRejectsDebits() {
        val tenants = listOf(
            TenantUpiSnapshot(
                flatId = "flat_101",
                propertyId = "prop_1",
                propertyName = "Emerald Heights",
                flatNumber = "101",
                unitPrefix = "Flat",
                tenantName = "Ananya Rao",
                tenantUpiId = "ananya.rao@okhdfcbank",
                monthlyRent = 15000L,
                pendingAmount = 15000L,
                cycleMonth = "Nov 2026"
            ),
            TenantUpiSnapshot(
                flatId = "shop_s01",
                propertyId = "prop_1",
                propertyName = "Emerald Heights",
                flatNumber = "S-01",
                unitPrefix = "Shop",
                tenantName = "Apollo Pharmacy",
                tenantUpiId = "apollo.med@ybl",
                monthlyRent = 25000L,
                pendingAmount = 25000L,
                cycleMonth = "Nov 2026"
            )
        )

        // 1. Exact UPI ID match from Google Pay
        val gpay = UpiPaymentMatcher.parseNotification(
            packageName = "com.google.android.apps.nbu.paisa.user",
            title = "Google Pay",
            text = "Received ₹15,000 from ananya.rao@okhdfcbank"
        )
        assertNotNull(gpay)
        assertEquals(15000L, gpay!!.amountInr)
        assertEquals("ananya.rao@okhdfcbank", gpay.senderUpiId)
        val matchedGpay = UpiPaymentMatcher.matchTenant(gpay, tenants)
        assertNotNull(matchedGpay)
        assertEquals("flat_101", matchedGpay!!.snapshot.flatId)

        // 2. PhonePe credit matched by tenant name
        val phonePe = UpiPaymentMatcher.parseNotification(
            packageName = "com.phonepe.app",
            title = "Money Received!",
            text = "Ananya Rao paid you Rs. 15,000.00 via PhonePe"
        )
        assertNotNull(phonePe)
        val matchedPhonePe = UpiPaymentMatcher.matchTenant(phonePe!!, tenants)
        assertNotNull(matchedPhonePe)
        assertEquals("flat_101", matchedPhonePe!!.snapshot.flatId)

        // 3. Bank alert matched by unit note ("Shop S-01")
        val hdfc = UpiPaymentMatcher.parseNotification(
            packageName = "com.snapwork.hdfc",
            title = "HDFC Bank UPI Alert",
            text = "INR 25,000 credited to A/c XX4210 - Rent for Shop S-01"
        )
        assertNotNull(hdfc)
        val matchedShop = UpiPaymentMatcher.matchTenant(hdfc!!, tenants)
        assertNotNull(matchedShop)
        assertEquals("shop_s01", matchedShop!!.snapshot.flatId)

        // 4. Outgoing payment / debit MUST be rejected
        val outgoing = UpiPaymentMatcher.parseNotification(
            packageName = "com.google.android.apps.nbu.paisa.user",
            title = "Google Pay",
            text = "You paid ₹15,000 to Ananya Rao (ananya.rao@okhdfcbank)"
        )
        assertNull(outgoing)

        val bankDebit = UpiPaymentMatcher.parseNotification(
            packageName = "com.snapwork.hdfc",
            title = "HDFC Bank",
            text = "Rs. 5,000 debited from A/c XX4210 via UPI"
        )
        assertNull(bankDebit)
    }

    @Test
    fun upiAutoSyncStore_deduplicatesAndClearsSyncedPayments() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        UpiPaymentAutoSyncStore.clearAll(context)

        val payment = PendingAutoUpiPayment(
            eventId = "evt_101",
            flatId = "flat_101",
            propertyId = "prop_1",
            flatNumber = "101",
            unitPrefix = "Flat",
            tenantName = "Ananya Rao",
            matchedUpiId = "ananya.rao@okhdfcbank",
            amountInr = 15000L,
            sourceAppLabel = "Google Pay",
            matchReason = "Matched UPI ID",
            detectedAtMillis = 1730000000000L
        )
        assertTrue(UpiPaymentAutoSyncStore.enqueueDetectedPayment(context, payment, "dedup_key_1"))
        // Duplicate key within window should be rejected
        assertFalse(UpiPaymentAutoSyncStore.enqueueDetectedPayment(context, payment, "dedup_key_1"))
        assertEquals(1, UpiPaymentAutoSyncStore.getPendingPayments(context).size)

        UpiPaymentAutoSyncStore.markPaymentSynced(context, "evt_101")
        assertTrue(UpiPaymentAutoSyncStore.getPendingPayments(context).isEmpty())
    }

    @Test
    fun addFlatTenantSheet_allocatesRentalAgreementNameAndSubmitsAadhaarAndUpiId() {
        var submitted: TenantFormSubmission? = null

        composeRule.setContent {
            RentLedgerTheme {
                AddFlatTenantSheet(
                    prefillFlat = null,
                    defaultCategory = UnitCategory.RESIDENTIAL,
                    onDismiss = {},
                    onSaveFlat = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                    property = PropertyConfig(id = "prop_1", name = "Green Residency", address = "Pune"),
                    ownerName = "Vikram Mehta",
                    onSaveFlatWithKyc = { submission -> submitted = submission }
                )
            }
        }

        composeRule.onNodeWithTag("flat_number_input").performScrollTo().performTextInput("204")
        composeRule.onNodeWithTag("tenant_name_input").performScrollTo().performTextInput("Ananya Rao")
        composeRule.onNodeWithTag("tenant_sender_name_input").performScrollTo().performTextInput("ANANYA RAO, Vikram Rao")
        composeRule.onNodeWithTag("tenant_upi_id_input").performScrollTo().performTextInput("ananya@okhdfcbank")
        composeRule.onNodeWithTag("tenant_aadhaar_input").performScrollTo().performTextInput("234567890123")

        composeRule.onNodeWithTag("rental_agreement_filename").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Rental_Agreement_Flat_204_Ananya_Rao.pdf").assertIsDisplayed()

        composeRule.onNodeWithTag("save_flat_button").performScrollTo().performClick()

        assertNotNull(submitted)
        assertEquals("204", submitted!!.flatNumber)
        assertEquals("Ananya Rao", submitted!!.tenantName)
        assertEquals("ANANYA RAO, Vikram Rao", submitted!!.paymentSenderName)
        assertEquals("ananya@okhdfcbank", submitted!!.tenantUpiId)
        assertEquals("2345 6789 0123", submitted!!.aadhaarNumber)
        assertEquals("Rental_Agreement_Flat_204_Ananya_Rao.pdf", submitted!!.rentalAgreementName)
    }

    @Test
    fun tenantStatementSheet_displaysMaskedAadhaarSenderNameUpiIdAndAgreementButtons() {
        val flat = FlatUnit(
            id = "flat_204",
            propertyId = "prop_1",
            flatNumber = "204",
            tenantName = "Ananya Rao",
            status = FlatStatus.PENDING.name,
            monthlyRent = 15000L,
            pendingAmount = 15000L,
            aadhaarNumber = "2345 6789 0123",
            rentalAgreementName = "Rental_Agreement_Flat_204_Ananya_Rao.pdf",
            tenantUpiId = "ananya@okhdfcbank",
            paymentSenderName = "ANANYA RAO, Vikram Rao"
        )

        composeRule.setContent {
            RentLedgerTheme {
                TenantStatementSheet(
                    flat = flat,
                    property = PropertyConfig(id = "prop_1", name = "Green Residency"),
                    cashFlows = emptyList(),
                    onEditFlat = {},
                    onCollectRent = {},
                    onOpenMeterBreakdown = {},
                    onShareStatement = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("statement_kyc_upi_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("XXXX-XXXX-0123").assertIsDisplayed()
        composeRule.onNodeWithText("ANANYA RAO, Vikram Rao").assertIsDisplayed()
        composeRule.onNodeWithText("ananya@okhdfcbank").assertIsDisplayed()
        composeRule.onNodeWithText("Rental_Agreement_Flat_204_Ananya_Rao.pdf").assertIsDisplayed()
        composeRule.onNodeWithTag("statement_preview_agreement_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("statement_share_agreement_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun senderNamePlacedInTenantsForm_matchesGpayTitleBankSmsAndMultiAliasNotifications() {
        val tenants = listOf(
            TenantUpiSnapshot(
                flatId = "flat_301",
                propertyId = "prop_1",
                propertyName = "Emerald Heights",
                flatNumber = "301",
                unitPrefix = "Flat",
                tenantName = "Ramesh",
                tenantUpiId = "",
                monthlyRent = 14000L,
                pendingAmount = 14000L,
                cycleMonth = "Nov 2026",
                paymentSenderName = "RAMESH KUMAR SHARMA, Sunita Devi"
            ),
            TenantUpiSnapshot(
                flatId = "shop_g2",
                propertyId = "prop_1",
                propertyName = "Emerald Heights",
                flatNumber = "G-02",
                unitPrefix = "Shop",
                tenantName = "Balaji Kirana",
                tenantUpiId = "",
                monthlyRent = 22000L,
                pendingAmount = 22000L,
                cycleMonth = "Nov 2026",
                paymentSenderName = "VENKATESH ENTERPRISES"
            )
        )

        // 1. GPay notification where Sender Name is in the notification title (no UPI handle present)
        val gpayByTitle = UpiPaymentMatcher.parseNotification(
            packageName = "com.google.android.apps.nbu.paisa.user",
            title = "Sunita Devi",
            text = "Paid you ₹14,000"
        )
        assertNotNull(gpayByTitle)
        assertEquals(14000L, gpayByTitle!!.amountInr)
        assertEquals("Sunita Devi", gpayByTitle.senderNameHint)
        val matchedGpay = UpiPaymentMatcher.matchTenant(gpayByTitle, tenants)
        assertNotNull(matchedGpay)
        assertEquals("flat_301", matchedGpay!!.snapshot.flatId)
        assertEquals("Sunita Devi", matchedGpay.matchedSenderName)

        // 2. Bank SMS notification via Google Messages with UPI/ref/SenderName format
        val bankSms = UpiPaymentMatcher.parseNotification(
            packageName = "com.google.android.apps.messaging",
            title = "AX-HDFCBK",
            text = "Rs. 22,000.00 credited to A/c XX9912 via UPI/432198765/VENKATESH ENTERPRISES on 20-Nov."
        )
        assertNotNull(bankSms)
        assertEquals(22000L, bankSms!!.amountInr)
        assertEquals("Bank SMS", bankSms.sourceAppLabel)
        val matchedSms = UpiPaymentMatcher.matchTenant(bankSms, tenants)
        assertNotNull(matchedSms)
        assertEquals("shop_g2", matchedSms!!.snapshot.flatId)
        assertEquals("VENKATESH ENTERPRISES", matchedSms.matchedSenderName)

        // 3. Grouped inbox notification using EXTRA_TEXT_LINES
        val groupedPhonePe = UpiPaymentMatcher.parseNotification(
            packageName = "com.phonepe.app.business",
            title = "PhonePe Business",
            text = "2 new payments",
            textLines = listOf("Received ₹14,000 from RAMESH KUMAR SHARMA")
        )
        assertNotNull(groupedPhonePe)
        val matchedGrouped = UpiPaymentMatcher.matchTenant(groupedPhonePe!!, tenants)
        assertNotNull(matchedGrouped)
        assertEquals("flat_301", matchedGrouped!!.snapshot.flatId)
    }

    @Test
    fun upiAutoSyncStore_persistsPaymentSenderNameAndMatchedSenderName() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        UpiPaymentAutoSyncStore.clearAll(context)

        val snap = TenantUpiSnapshot(
            flatId = "flat_301",
            propertyId = "prop_1",
            propertyName = "Emerald Heights",
            flatNumber = "301",
            unitPrefix = "Flat",
            tenantName = "Ramesh",
            tenantUpiId = "",
            monthlyRent = 14000L,
            pendingAmount = 14000L,
            cycleMonth = "Nov 2026",
            paymentSenderName = "RAMESH KUMAR SHARMA, Sunita Devi"
        )
        UpiPaymentAutoSyncStore.saveTenantSnapshots(context, listOf(snap))
        val loadedSnaps = UpiPaymentAutoSyncStore.getTenantSnapshots(context)
        assertEquals(1, loadedSnaps.size)
        assertEquals("RAMESH KUMAR SHARMA, Sunita Devi", loadedSnaps.first().paymentSenderName)

        val payment = PendingAutoUpiPayment(
            eventId = "evt_sender_301",
            flatId = "flat_301",
            propertyId = "prop_1",
            flatNumber = "301",
            unitPrefix = "Flat",
            tenantName = "Ramesh",
            matchedUpiId = "",
            amountInr = 14000L,
            sourceAppLabel = "Bank SMS",
            matchReason = "Matched sender name (Sunita Devi)",
            detectedAtMillis = 1730000000000L,
            matchedSenderName = "Sunita Devi"
        )
        assertTrue(UpiPaymentAutoSyncStore.enqueueDetectedPayment(context, payment, "dedup_sender_301"))
        val queued = UpiPaymentAutoSyncStore.getPendingPayments(context)
        assertEquals(1, queued.size)
        assertEquals("Sunita Devi", queued.first().matchedSenderName)
    }

    @Test
    fun computeCategoryCollected_updatesDashboardRentReceivedForPartialFullAndAdvancePayments() {
        val flatWithUtilitiesPending = FlatUnit(
            id = "f1",
            propertyId = "p1",
            flatNumber = "101",
            tenantName = "Ananya Rao",
            status = FlatStatus.PENDING.name,
            monthlyRent = 15000L,
            electricityBillAmount = 2000L,
            pendingAmount = 12000L, // started at 17000, paid 5000 via notification
            advanceAmount = 0L
        )
        val flatAlreadyPaidPlusAdvance = FlatUnit(
            id = "f2",
            propertyId = "p1",
            flatNumber = "102",
            tenantName = "Ramesh",
            status = FlatStatus.ADVANCE.name,
            monthlyRent = 10000L,
            pendingAmount = 0L,
            advanceAmount = 10000L // paid extra 10000 via notification
        )
        val inflows = listOf(
            com.example.data.model.CashFlowEntry(
                id = "cf1",
                propertyId = "p1",
                title = "Ananya Rao (Flat 101)",
                amount = 5000L,
                inflow = true
            )
        )
        val collected = com.example.ui.RentLedgerViewModel.computeCategoryCollected(
            occupiedFlats = listOf(flatWithUtilitiesPending, flatAlreadyPaidPlusAdvance),
            inflowCashFlows = inflows
        )
        // Flat 101: max(15000-12000=3000, recorded inflow=5000) = 5000
        // Flat 102: (10000-0) + 10000 advance = 20000
        assertEquals(25000L, collected)
    }
}
