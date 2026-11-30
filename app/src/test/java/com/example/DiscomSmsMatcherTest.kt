package com.example

import com.example.notifications.DiscomMessageType
import com.example.notifications.DiscomSmsMatcher
import com.example.notifications.TenantUscSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DiscomSmsMatcherTest {

    private val snapshots = listOf(
        TenantUscSnapshot(
            flatId = "flat_101",
            propertyId = "prop_1",
            propertyName = "Sai Residency",
            flatNumber = "101",
            unitPrefix = "Flat",
            tenantName = "Suresh Rao",
            uscNumber = "104528391",
            discomShortName = "TGSPDCL",
            cycleMonth = "Nov 2026"
        ),
        TenantUscSnapshot(
            flatId = "flat_202",
            propertyId = "prop_1",
            propertyName = "Sai Residency",
            flatNumber = "202",
            unitPrefix = "Flat",
            tenantName = "Kavya Nair",
            uscNumber = "4521890123",
            discomShortName = "BESCOM",
            cycleMonth = "Nov 2026"
        ),
        TenantUscSnapshot(
            flatId = "shop_01",
            propertyId = "prop_1",
            propertyName = "Sai Residency",
            flatNumber = "S1",
            unitPrefix = "Shop",
            tenantName = "Ramesh Traders",
            uscNumber = "170012345678",
            discomShortName = "MSEDCL",
            cycleMonth = "Nov 2026"
        )
    )

    @Test
    fun tgspdclBillGeneratedSms_parsesBillReadingsAndMatchesTenantUsc() {
        val sms = "TGSPDCL: Bill generated for USC No 104528391 for Rs.1,420.00. Prev Reading: 4120 Curr Reading: 4305 Units: 185. Due date: 15-12-2026. If already paid, ignore."
        val parsed = DiscomSmsMatcher.parseMessageText(sms, knownUscNumbers = snapshots.map { it.uscNumber })
        assertNotNull(parsed)
        assertEquals(DiscomMessageType.BILL_GENERATED, parsed!!.messageType)
        assertEquals("TGSPDCL", parsed.discomName)
        assertEquals(1420L, parsed.amountInr)
        assertEquals(4120L, parsed.prevReading)
        assertEquals(4305L, parsed.currReading)
        assertEquals(185L, parsed.unitsConsumed)
        assertEquals("15-12-2026", parsed.dueDateLabel)

        val matched = DiscomSmsMatcher.matchTenantByUsc(parsed, snapshots)
        assertNotNull(matched)
        assertEquals("flat_101", matched!!.snapshot.flatId)
        assertEquals("104528391", matched.matchedUscNumber)
    }

    @Test
    fun tgspdclPaymentDoneSms_parsesPaidStatusRefAndMatchesTenantUsc() {
        val sms = "TGSPDCL: Payment of Rs.1,420 received for USC No 104528391 on 28-11-2026. Receipt No: TXN8839201. Thank you."
        val parsed = DiscomSmsMatcher.parseMessageText(sms, knownUscNumbers = snapshots.map { it.uscNumber })
        assertNotNull(parsed)
        assertEquals(DiscomMessageType.PAYMENT_DONE, parsed!!.messageType)
        assertEquals("TGSPDCL", parsed.discomName)
        assertEquals(1420L, parsed.amountInr)
        assertEquals("TXN8839201", parsed.paymentRef)

        val matched = DiscomSmsMatcher.matchTenantByUsc(parsed, snapshots)
        assertNotNull(matched)
        assertEquals("flat_101", matched!!.snapshot.flatId)
    }

    @Test
    fun otherStateBescomAndMsedclMessages_matchAccountAndConsumerNumbers() {
        val bescomBill = "BESCOM: Your Electricity Bill for Account ID 4521890123 is Rs.980 due on 20-12-2026. Kindly pay before due date."
        val parsedBescom = DiscomSmsMatcher.parseMessageText(bescomBill, knownUscNumbers = snapshots.map { it.uscNumber })
        assertNotNull(parsedBescom)
        assertEquals(DiscomMessageType.BILL_GENERATED, parsedBescom!!.messageType)
        assertEquals("BESCOM", parsedBescom.discomName)
        assertEquals(980L, parsedBescom.amountInr)
        val matchedBescom = DiscomSmsMatcher.matchTenantByUsc(parsedBescom, snapshots)
        assertEquals("flat_202", matchedBescom?.snapshot?.flatId)

        val msedclPaid = "MSEDCL: Bill payment of ₹3,250 successfully paid for Consumer No 170012345678. Ref: MSED99410."
        val parsedMsedcl = DiscomSmsMatcher.parseMessageText(msedclPaid, knownUscNumbers = snapshots.map { it.uscNumber })
        assertNotNull(parsedMsedcl)
        assertEquals(DiscomMessageType.PAYMENT_DONE, parsedMsedcl!!.messageType)
        assertEquals("MSEDCL", parsedMsedcl.discomName)
        assertEquals(3250L, parsedMsedcl.amountInr)
        val matchedMsedcl = DiscomSmsMatcher.matchTenantByUsc(parsedMsedcl, snapshots)
        assertEquals("shop_01", matchedMsedcl?.snapshot?.flatId)
    }

    @Test
    fun failedPaymentSms_isIgnored() {
        val failedSms = "TGSPDCL: Payment failed for USC No 104528391 of Rs.1420. Please try again."
        val parsed = DiscomSmsMatcher.parseMessageText(failedSms, knownUscNumbers = snapshots.map { it.uscNumber })
        assertNull(parsed)
    }

    @Test
    fun leadingZeroPaddedUsc_matchesNormalizedTenantUsc() {
        val sms = "TSSPDCL: Electricity Bill for USC 00104528391 Net Amt Rs 1650 Due 18-12-2026"
        val parsed = DiscomSmsMatcher.parseMessageText(sms, knownUscNumbers = snapshots.map { it.uscNumber })
        assertNotNull(parsed)
        val matched = DiscomSmsMatcher.matchTenantByUsc(parsed!!, snapshots)
        assertNotNull(matched)
        assertEquals("flat_101", matched!!.snapshot.flatId)
    }

    @Test
    fun tgspdclCommonBillStartingWith111138003_fromGoogleMessages_detectedEvenWithoutTenantUscs() {
        val parsed = DiscomSmsMatcher.parseNotification(
            title = "JD-TGSPDC",
            text = "TGSPDCL: Current Bill for USC No 111138003456 is Rs.1,800.00 due on 16-12-2026.",
            knownUscNumbers = emptyList(),
            packageName = DiscomSmsMatcher.GOOGLE_MESSAGES_PACKAGE
        )
        assertNotNull(parsed)
        assertEquals(true, parsed!!.isCommonBill)
        assertEquals("111138003456", parsed.matchedCommonBillUsc)
        assertEquals("Google Messages", parsed.sourceAppLabel)
        assertEquals("TGSPDCL", parsed.discomName)
        assertEquals(DiscomMessageType.BILL_GENERATED, parsed.messageType)
        assertEquals(1800L, parsed.amountInr)

        val event = DiscomSmsMatcher.buildCommonBillEvent(
            parsed = parsed,
            propertyId = "prop_1",
            propertyName = "Sai Residency"
        )
        assertNotNull(event)
        assertEquals(true, event!!.isCommonBill)
        assertEquals("111138003456", event.matchedUscNumber)
        assertEquals("Google Messages", event.sourceAppLabel)
    }

    @Test
    fun individualElectricityExcludedFromRentBill_andCommonElectricityIncludedOnlyForResidential() {
        val residentialFlat = com.example.data.model.FlatUnit(
            id = "f1",
            flatNumber = "101",
            tenantName = "Suresh",
            unitCategory = com.example.data.model.UnitCategory.RESIDENTIAL.name,
            monthlyRent = 15000L,
            electricityBillAmount = 1420L,
            commonElectricityAmount = 600L,
            waterBillAmount = 300L
        )
        // 15000 (rent) + 600 (residential common) + 300 (water) = 15900 (individual 1420 excluded!)
        assertEquals(600L, residentialFlat.effectiveCommonElectricityForBill)
        assertEquals(15900L, residentialFlat.totalPayableBill)

        val commercialShop = com.example.data.model.FlatUnit(
            id = "s1",
            flatNumber = "S-1",
            tenantName = "Ramesh Traders",
            unitCategory = com.example.data.model.UnitCategory.COMMERCIAL.name,
            monthlyRent = 25000L,
            electricityBillAmount = 3250L,
            commonElectricityAmount = 600L, // Must be ignored for commercial units!
            waterBillAmount = 200L
        )
        // 25000 (rent) + 0 (no common for commercial) + 200 (water) = 25200 (individual 3250 & common 600 both excluded!)
        assertEquals(0L, commercialShop.effectiveCommonElectricityForBill)
        assertEquals(25200L, commercialShop.totalPayableBill)
    }
}
