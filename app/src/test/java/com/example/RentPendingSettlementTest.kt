package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.example.data.RentLedgerRepository
import com.example.data.model.BillDispatchStatus
import com.example.data.model.CashFlowEntry
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyConfig
import com.example.data.model.UnitCategory
import com.example.ui.DispatchQueueFilter
import com.example.ui.RentLedgerDashboardData
import com.example.ui.RentLedgerViewModel
import com.example.ui.TenantFilterTab
import com.example.ui.screens.BillsWhatsAppScreen
import com.example.ui.screens.TenantsScreen
import com.example.ui.theme.RentLedgerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RentPendingSettlementTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleProperty(): PropertyConfig = PropertyConfig(
        id = "prop_1",
        userId = "uid_1",
        name = "Lakshmi Residency",
        cycleMonth = "May 2026",
        rentTarget = 30000L
    )

    private fun buildDashboardData(flats: List<FlatUnit>): RentLedgerDashboardData {
        val property = sampleProperty()
        val totals = RentLedgerViewModel.computeDashboardTotals(flats, emptyList(), property.rentTarget)
        return RentLedgerDashboardData(
            properties = listOf(property),
            activeProperty = property,
            flats = flats,
            expenses = emptyList(),
            cashFlows = emptyList(),
            pastTenants = emptyList(),
            availableCycleMonths = listOf(property.cycleMonth),
            showAllCycles = false,
            occupiedCount = flats.count { it.flatStatusEnum != FlatStatus.VACANT },
            vacantCount = flats.count { it.flatStatusEnum == FlatStatus.VACANT },
            totalCollected = totals.totalCollected,
            paidFlatsCount = totals.paidFlatsCount,
            totalExpenses = 0L,
            expenseCount = 0,
            verifiedExpenseCount = 0,
            netBalance = totals.totalCollected,
            netMarginPercent = if (totals.totalCollected > 0L) 100 else 0,
            budgetStatusLabel = "No Spend Yet",
            pendingRentTotal = totals.pendingRentTotal,
            pendingFlatsCount = totals.pendingFlatsCount,
            rentTargetPercent = totals.rentTargetPercent,
            utilitiesTotal = 0L,
            maintenanceTotal = 0L,
            staffTotal = 0L,
            miscTotal = 0L,
            readyToSendCount = flats.count { it.dispatchStatusEnum == BillDispatchStatus.PENDING_SEND },
            sentAndPaidCount = flats.count { it.dispatchStatusEnum == BillDispatchStatus.PAID },
            failedCount = 0,
            residentialCount = totals.residentialCount,
            residentialOccupiedCount = totals.residentialOccupiedCount,
            residentialCollected = totals.residentialCollected,
            residentialPending = totals.residentialPending,
            residentialPaidCount = totals.residentialPaidCount,
            commercialCount = totals.commercialCount,
            commercialOccupiedCount = totals.commercialOccupiedCount,
            commercialCollected = totals.commercialCollected,
            commercialPending = totals.commercialPending,
            commercialPaidCount = totals.commercialPaidCount,
            totalExpectedAmount = totals.totalExpectedAmount,
            effectiveRentTarget = totals.effectiveRentTarget
        )
    }

    @Test
    fun `newly added occupied unit without Due input starts as Rent Pending and never Paid`() {
        val init = RentLedgerRepository.resolveFlatPaymentStateOnSave(
            isVacant = false,
            isNewOrOnboardingFromVacant = true,
            existingAlreadySettled = false,
            existingAdvanceAmount = 0L,
            existingDueLabel = "",
            existingBillDispatchStatus = "",
            existingBillStatusDetail = "",
            enteredPendingAmount = 0L,
            computedTotalBill = 16500L
        )
        assertEquals(FlatStatus.PENDING.name, init.status)
        assertEquals(16500L, init.pendingAmount)
        assertTrue(init.dueLabel.contains("Rent pending", ignoreCase = true))
        assertEquals(BillDispatchStatus.PENDING_SEND.name, init.billDispatchStatus)

        // Editing an already-settled flat without adding dues preserves its settled status
        val preserved = RentLedgerRepository.resolveFlatPaymentStateOnSave(
            isVacant = false,
            isNewOrOnboardingFromVacant = false,
            existingAlreadySettled = true,
            existingAdvanceAmount = 0L,
            existingDueLabel = "Settled via Auto GPay",
            existingBillDispatchStatus = BillDispatchStatus.PAID.name,
            existingBillStatusDetail = "Receipt RL-123456 (Auto GPay)",
            enteredPendingAmount = 0L,
            computedTotalBill = 16500L
        )
        assertEquals(FlatStatus.PAID.name, preserved.status)
        assertEquals(0L, preserved.pendingAmount)
        assertEquals("Settled via Auto GPay", preserved.dueLabel)
        assertEquals(BillDispatchStatus.PAID.name, preserved.billDispatchStatus)
    }

    @Test
    fun `legacy unpaid auto-active flat is treated as Rent Pending and not counted in Dashboard collected`() {
        val legacyUnpaidFlat = FlatUnit(
            id = "flat_legacy_101",
            propertyId = "prop_1",
            flatNumber = "101",
            tenantName = "Kiran Kumar",
            status = FlatStatus.PAID.name,
            monthlyRent = 15000L,
            waterBillAmount = 500L,
            pendingAmount = 0L,
            dueLabel = "Cycle 1st • Active",
            billDispatchStatus = BillDispatchStatus.PENDING_SEND.name
        )

        assertTrue(legacyUnpaidFlat.isUnpaidLegacyAutoActive)
        assertFalse(legacyUnpaidFlat.isRentSettled)
        assertEquals(15500L, legacyUnpaidFlat.effectivePendingAmount)

        val beforePaymentTotals = RentLedgerViewModel.computeDashboardTotals(
            flats = listOf(legacyUnpaidFlat),
            inflowCashFlows = emptyList()
        )
        assertEquals(0L, beforePaymentTotals.totalCollected)
        assertEquals(15500L, beforePaymentTotals.pendingRentTotal)
        assertEquals(0, beforePaymentTotals.paidFlatsCount)
        assertEquals(1, beforePaymentTotals.pendingFlatsCount)

        // After manual or UPI payment settles the flat
        val settledViaUpi = legacyUnpaidFlat.copy(
            status = FlatStatus.PAID.name,
            pendingAmount = 0L,
            dueLabel = "Settled via Auto GPay",
            billDispatchStatus = BillDispatchStatus.PAID.name,
            billStatusDetail = "Receipt RL-554321 (Auto GPay)"
        )
        assertFalse(settledViaUpi.isUnpaidLegacyAutoActive)
        assertTrue(settledViaUpi.isRentSettled)
        assertEquals(0L, settledViaUpi.effectivePendingAmount)

        val afterPaymentTotals = RentLedgerViewModel.computeDashboardTotals(
            flats = listOf(settledViaUpi),
            inflowCashFlows = listOf(
                CashFlowEntry(
                    id = "cf_1",
                    title = "Kiran Kumar (Flat 101)",
                    amount = 15500L,
                    inflow = true
                )
            )
        )
        assertEquals(15500L, afterPaymentTotals.totalCollected)
        assertEquals(0L, afterPaymentTotals.pendingRentTotal)
        assertEquals(1, afterPaymentTotals.paidFlatsCount)
        assertEquals(0, afterPaymentTotals.pendingFlatsCount)
    }

    @Test
    fun `tenants screen shows Rent Pending with manual collect button for unpaid flat and Rent Settled only after payment`() {
        var manualCollectFlat: FlatUnit? = null
        val unpaidLegacyFlat = FlatUnit(
            id = "f_unpaid",
            propertyId = "prop_1",
            flatNumber = "101",
            unitSubtitle = "2BHK",
            tenantName = "Suresh Reddy",
            tenantPhone = "9876543210",
            status = FlatStatus.PAID.name,
            monthlyRent = 14000L,
            pendingAmount = 0L,
            dueLabel = "Cycle 1st • Active",
            billDispatchStatus = BillDispatchStatus.PENDING_SEND.name
        )
        val paidFlat = FlatUnit(
            id = "f_paid",
            propertyId = "prop_1",
            flatNumber = "102",
            unitSubtitle = "2BHK",
            tenantName = "Priya Sharma",
            tenantPhone = "9876543211",
            status = FlatStatus.PAID.name,
            monthlyRent = 15000L,
            pendingAmount = 0L,
            dueLabel = "Settled via Auto PhonePe",
            billDispatchStatus = BillDispatchStatus.PAID.name
        )
        val data = buildDashboardData(listOf(unpaidLegacyFlat, paidFlat))

        composeTestRule.setContent {
            RentLedgerTheme {
                TenantsScreen(
                    data = data,
                    searchQuery = "",
                    activeFilter = TenantFilterTab.ALL,
                    onSearchQueryChange = {},
                    onFilterChange = {},
                    onSyncPortalNow = {},
                    onOpenReceiveModal = { manualCollectFlat = it },
                    onOpenVacateModal = {},
                    onOpenTsspdclModal = {},
                    onOpenAddFlatModal = {},
                    onDeleteFlat = {},
                    onShareBill = {},
                    onSendWhatsApp = {},
                    onOpenPastTenants = {},
                    onOpenStatement = {},
                    onSwitchPropertyClick = {},
                    activeCategory = UnitCategory.RESIDENTIAL,
                    onCategoryChange = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Unpaid flat exposes manual Mark Rent Received inside its overflow menu
        composeTestRule.onNodeWithTag("tenants_list")
            .performScrollToNode(hasTestTag("tenant_card_accordion_101"))
        composeTestRule.onNodeWithTag("tenant_menu_101", useUnmergedTree = true)
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("collect_rent_101")
            .assertIsDisplayed()
            .performClick()
        assertEquals("f_unpaid", manualCollectFlat?.id)

        // Settled flat does not expose Mark Rent Received inside its overflow menu
        composeTestRule.onNodeWithTag("tenants_list")
            .performScrollToNode(hasTestTag("tenant_card_accordion_102"))
        composeTestRule.onNodeWithTag("tenant_menu_102", useUnmergedTree = true)
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("collect_rent_102").assertDoesNotExist()
    }

    @Test
    fun `bills screen shows Rent Pending and Mark Rent Received for unpaid bill and Rent Settled for paid bill`() {
        var collectedFromBills: FlatUnit? = null
        val unpaidFlat = FlatUnit(
            id = "f_unpaid",
            propertyId = "prop_1",
            flatNumber = "201",
            tenantName = "Ramesh Babu",
            tenantPhone = "9876543220",
            status = FlatStatus.PENDING.name,
            monthlyRent = 12000L,
            pendingAmount = 12000L,
            dueLabel = "Rent pending • ₹12000",
            billDispatchStatus = BillDispatchStatus.PENDING_SEND.name
        )
        val paidFlat = FlatUnit(
            id = "f_paid",
            propertyId = "prop_1",
            flatNumber = "202",
            tenantName = "Divya Nair",
            tenantPhone = "9876543221",
            status = FlatStatus.PAID.name,
            monthlyRent = 13000L,
            pendingAmount = 0L,
            dueLabel = "Settled via UPI / QR",
            billDispatchStatus = BillDispatchStatus.PAID.name,
            billStatusDetail = "Receipt RL-998877 (UPI / QR)"
        )
        val data = buildDashboardData(listOf(unpaidFlat, paidFlat))

        composeTestRule.setContent {
            RentLedgerTheme {
                BillsWhatsAppScreen(
                    data = data,
                    queueFilter = DispatchQueueFilter.ALL,
                    onCycleQueueFilter = {},
                    onOpenNewCycleModal = {},
                    onSyncAllUscs = {},
                    onDispatchBill = { _, _ -> },
                    onOpenTsspdclModal = {},
                    onViewDispatchReceipt = {},
                    onCollectRent = { collectedFromBills = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Unpaid bill shows red Due text and manual Mark Rent Received button when expanded
        composeTestRule.onNodeWithTag("bills_whatsapp_list")
            .performScrollToNode(hasTestTag("bill_card_accordion_201"))
        composeTestRule.onNodeWithTag("bill_rent_status_201", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextContains("Due", substring = true)

        composeTestRule.onNodeWithTag("bill_card_accordion_201").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("bills_whatsapp_list")
            .performScrollToNode(hasTestTag("bill_mark_received_201"))
        composeTestRule.onNodeWithTag("bill_mark_received_201")
            .assertIsDisplayed()
            .performClick()
        assertEquals("f_unpaid", collectedFromBills?.id)

        // Paid bill shows Settled pill and no Mark Rent Received button even when expanded
        composeTestRule.onNodeWithTag("bills_whatsapp_list")
            .performScrollToNode(hasTestTag("bill_card_accordion_202"))
        composeTestRule.onNodeWithTag("bill_rent_status_202", useUnmergedTree = true)
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("bill_card_accordion_202")
            .assertTextContains("Settled", substring = true)
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("bill_mark_received_202").assertDoesNotExist()
    }
}
