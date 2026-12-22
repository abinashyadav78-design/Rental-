package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.example.data.RentLedgerRepository
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyConfig
import androidx.compose.ui.test.hasTestTag
import com.example.ui.DispatchQueueFilter
import com.example.ui.RentLedgerDashboardData
import com.example.ui.TenantFilterTab
import com.example.ui.components.CommonCurrentBillSheet
import com.example.ui.screens.BillsWhatsAppScreen
import com.example.ui.screens.TenantsScreen
import com.example.ui.theme.RentLedgerTheme
import com.example.util.PlatformActions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class CommonCurrentBillTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleProperty(): PropertyConfig = PropertyConfig(
        id = "prop_1",
        userId = "uid_1",
        name = "Lakshmi Residency",
        cycleMonth = "May 2026"
    )

    private fun sampleFlats(): List<FlatUnit> = listOf(
        FlatUnit(
            id = "f1",
            propertyId = "prop_1",
            userId = "uid_1",
            flatNumber = "101",
            tenantName = "Ananya Rao",
            tenantPhone = "9876543210",
            status = FlatStatus.PENDING.name,
            monthlyRent = 15000L,
            electricityBillAmount = 800L,
            commonElectricityAmount = 400L,
            waterBillAmount = 300L,
            pendingAmount = 16500L,
            dueLabel = "Pending",
            billStatusDetail = "Ready"
        ),
        FlatUnit(
            id = "f2",
            propertyId = "prop_1",
            userId = "uid_1",
            flatNumber = "102",
            tenantName = "Karthik Nair",
            tenantPhone = "9876543211",
            status = FlatStatus.PAID.name,
            monthlyRent = 14000L,
            electricityBillAmount = 600L,
            commonElectricityAmount = 400L,
            waterBillAmount = 300L,
            pendingAmount = 0L,
            dueLabel = "Paid",
            billStatusDetail = "Settled"
        ),
        FlatUnit(
            id = "f3",
            propertyId = "prop_1",
            userId = "uid_1",
            flatNumber = "103",
            tenantName = "",
            status = FlatStatus.VACANT.name
        )
    )

    private fun dashboardData(property: PropertyConfig, flats: List<FlatUnit>): RentLedgerDashboardData {
        val occupied = flats.count { it.flatStatusEnum != FlatStatus.VACANT }
        val vacant = flats.count { it.flatStatusEnum == FlatStatus.VACANT }
        return RentLedgerDashboardData(
            properties = listOf(property),
            activeProperty = property,
            flats = flats,
            expenses = emptyList(),
            cashFlows = emptyList(),
            pastTenants = emptyList(),
            availableCycleMonths = listOf(property.cycleMonth),
            showAllCycles = false,
            occupiedCount = occupied,
            vacantCount = vacant,
            totalCollected = 0L,
            paidFlatsCount = flats.count { it.flatStatusEnum == FlatStatus.PAID },
            totalExpenses = 0L,
            expenseCount = 0,
            verifiedExpenseCount = 0,
            netBalance = 0L,
            netMarginPercent = 0,
            budgetStatusLabel = "No Spend Yet",
            pendingRentTotal = flats.sumOf { it.pendingAmount },
            pendingFlatsCount = flats.count { it.pendingAmount > 0L },
            rentTargetPercent = 0,
            utilitiesTotal = 0L,
            maintenanceTotal = 0L,
            staffTotal = 0L,
            miscTotal = 0L,
            readyToSendCount = 1,
            sentAndPaidCount = 1,
            failedCount = 0
        )
    }

    @Test
    fun `computeCommonCurrentPerFlat handles equal split, rounding, fixed, and edge cases`() {
        assertEquals(400L, RentLedgerRepository.computeCommonCurrentPerFlat(1200L, 3, true))
        assertEquals(333L, RentLedgerRepository.computeCommonCurrentPerFlat(1000L, 3, true))
        assertEquals(334L, RentLedgerRepository.computeCommonCurrentPerFlat(1001L, 3, true))
        assertEquals(250L, RentLedgerRepository.computeCommonCurrentPerFlat(250L, 3, false))
        assertEquals(0L, RentLedgerRepository.computeCommonCurrentPerFlat(1200L, 0, true))
        assertEquals(0L, RentLedgerRepository.computeCommonCurrentPerFlat(0L, 3, true))
        assertEquals(0L, RentLedgerRepository.computeCommonCurrentPerFlat(-500L, 3, false))
    }

    @Test
    fun `flat totalPayableBill and bill message include commonElectricityAmount when positive`() {
        val property = sampleProperty()
        val pendingFlat = sampleFlats().first()
        val zeroCommonFlat = pendingFlat.copy(commonElectricityAmount = 0L)

        // Individual electricityBillAmount (800) is tracked in Tenants only and excluded from rent bill total:
        // 15000 (rent) + 400 (residential common) + 300 (water) = 15700; without common = 15300
        assertEquals(15700L, pendingFlat.totalPayableBill)
        assertEquals(15300L, zeroCommonFlat.totalPayableBill)

        val messageWithCommon = PlatformActions.buildBillMessageText(property, pendingFlat)
        assertTrue(messageWithCommon.contains("• Common Current Bill: ₹400"))
        assertFalse(messageWithCommon.contains("₹800"))

        val messageWithoutCommon = PlatformActions.buildBillMessageText(property, zeroCommonFlat)
        assertFalse(messageWithoutCommon.contains("Common Current Bill"))
    }

    @Test
    fun `bills quick shortcut opens common current modal and expanded flat shows common share`() {
        var modalOpened = false
        val property = sampleProperty().copy(
            commonCurrentBillTotal = 800L,
            commonCurrentBillSplitEqual = true
        )
        val data = dashboardData(property, sampleFlats())

        composeTestRule.setContent {
            RentLedgerTheme {
                BillsWhatsAppScreen(
                    data = data,
                    queueFilter = DispatchQueueFilter.ALL,
                    onCycleQueueFilter = {},
                    onOpenNewCycleModal = {},
                    onDispatchBill = { _, _ -> },
                    onOpenTsspdclModal = {},
                    onViewDispatchReceipt = {},
                    onOpenCommonCurrentModal = { modalOpened = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("bills_whatsapp_list")
            .performScrollToNode(hasTestTag("bills_quick_common_current"))
        composeTestRule.onNodeWithTag("bills_quick_common_current").assertIsDisplayed()
        composeTestRule.onNodeWithText("₹400/flat").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bills_quick_common_current").performClick()
        assertTrue(modalOpened)
    }

    @Test
    fun `tenants screen accordion displays common current share for residential flat`() {
        val property = sampleProperty().copy(
            commonCurrentBillTotal = 800L,
            commonCurrentBillSplitEqual = true
        )
        val data = dashboardData(property, sampleFlats())

        composeTestRule.setContent {
            RentLedgerTheme {
                TenantsScreen(
                    data = data,
                    searchQuery = "",
                    activeFilter = TenantFilterTab.ALL,
                    onSearchQueryChange = {},
                    onFilterChange = {},
                    onSyncPortalNow = {},
                    onOpenReceiveModal = {},
                    onOpenVacateModal = {},
                    onOpenTsspdclModal = {},
                    onOpenAddFlatModal = {},
                    onDeleteFlat = {},
                    onShareBill = {},
                    onSendWhatsApp = {},
                    onOpenPastTenants = {},
                    onOpenStatement = {},
                    onSwitchPropertyClick = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("tenants_list")
            .performScrollToNode(hasTestTag("tenant_card_accordion_101"))
        composeTestRule.onNodeWithTag("tenant_card_accordion_101").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("tenants_list")
            .performTouchInput { swipeUp() }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Common Current: ₹400").assertIsDisplayed()
    }

    @Test
    fun `common current bill sheet computes equal and fixed shares and submits options`() {
        var capturedAmount: Long? = null
        var capturedSplitEqual: Boolean? = null
        var capturedAddToPending: Boolean? = null
        var capturedLogExpense: Boolean? = null

        composeTestRule.setContent {
            RentLedgerTheme {
                CommonCurrentBillSheet(
                    property = sampleProperty(),
                    flats = sampleFlats(),
                    onApplyCommonCurrentBill = { amount, splitEqual, addPending, logExpense ->
                        capturedAmount = amount
                        capturedSplitEqual = splitEqual
                        capturedAddToPending = addPending
                        capturedLogExpense = logExpense
                    },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // 2 occupied flats -> 1000 split equally = 500 per flat
        composeTestRule.onNodeWithTag("common_current_amount_input")
            .performScrollTo()
            .performTextReplacement("1000")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Add ₹500 to Bills")
            .performScrollTo()
            .assertIsDisplayed()

        // Switch to fixed per flat -> 300 per flat -> total 600
        composeTestRule.onNodeWithTag("common_bill_mode_fixed")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag("common_current_amount_input")
            .performScrollTo()
            .performTextReplacement("300")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Add ₹300 to Bills")
            .performScrollTo()
            .assertIsDisplayed()

        // Toggle also log expense checkbox on
        composeTestRule.onNodeWithTag("common_bill_log_expense_checkbox")
            .performScrollTo()
            .performClick()

        composeTestRule.onNodeWithTag("apply_common_current_button")
            .performScrollTo()
            .performClick()

        assertEquals(300L, capturedAmount)
        assertEquals(false, capturedSplitEqual)
        assertEquals(true, capturedAddToPending)
        assertEquals(true, capturedLogExpense)
    }

    @Test
    fun `filterFlatsForCommonBillScope separates residential and commercial occupied units`() {
        val mixedFlats = sampleFlats() + listOf(
            FlatUnit(
                id = "s1",
                propertyId = "prop_1",
                userId = "uid_1",
                flatNumber = "S-01",
                tenantName = "Apollo Pharmacy",
                status = FlatStatus.PENDING.name,
                unitCategory = com.example.data.model.UnitCategory.COMMERCIAL.name,
                monthlyRent = 25000L
            ),
            FlatUnit(
                id = "s2",
                propertyId = "prop_1",
                userId = "uid_1",
                flatNumber = "S-02",
                tenantName = "Fresh Mart",
                status = FlatStatus.PAID.name,
                unitCategory = com.example.data.model.UnitCategory.COMMERCIAL.name,
                monthlyRent = 20000L
            ),
            FlatUnit(
                id = "s3",
                propertyId = "prop_1",
                userId = "uid_1",
                flatNumber = "S-03",
                tenantName = "",
                status = FlatStatus.VACANT.name,
                unitCategory = com.example.data.model.UnitCategory.COMMERCIAL.name
            )
        )

        val allOccupied = RentLedgerRepository.filterFlatsForCommonBillScope(
            mixedFlats,
            com.example.data.model.CommonBillTargetScope.ALL
        )
        assertEquals(listOf("f1", "f2", "s1", "s2"), allOccupied.map { it.id })

        val resOnly = RentLedgerRepository.filterFlatsForCommonBillScope(
            mixedFlats,
            com.example.data.model.CommonBillTargetScope.RESIDENTIAL
        )
        assertEquals(listOf("f1", "f2"), resOnly.map { it.id })

        val comOnly = RentLedgerRepository.filterFlatsForCommonBillScope(
            mixedFlats,
            com.example.data.model.CommonBillTargetScope.COMMERCIAL
        )
        assertEquals(listOf("s1", "s2"), comOnly.map { it.id })
    }

    @Test
    fun `common current bill sheet splits equally for Residential Only and Commercial Only`() {
        val mixedFlats = sampleFlats() + listOf(
            FlatUnit(
                id = "s1",
                propertyId = "prop_1",
                userId = "uid_1",
                flatNumber = "S-01",
                tenantName = "Apollo Pharmacy",
                status = FlatStatus.PENDING.name,
                unitCategory = com.example.data.model.UnitCategory.COMMERCIAL.name,
                monthlyRent = 25000L
            ),
            FlatUnit(
                id = "s2",
                propertyId = "prop_1",
                userId = "uid_1",
                flatNumber = "S-02",
                tenantName = "Fresh Mart",
                status = FlatStatus.PAID.name,
                unitCategory = com.example.data.model.UnitCategory.COMMERCIAL.name,
                monthlyRent = 20000L
            ),
            FlatUnit(
                id = "s3",
                propertyId = "prop_1",
                userId = "uid_1",
                flatNumber = "S-03",
                tenantName = "City Optics",
                status = FlatStatus.PENDING.name,
                unitCategory = com.example.data.model.UnitCategory.COMMERCIAL.name,
                monthlyRent = 18000L
            )
        )
        var capturedScope: com.example.data.model.CommonBillTargetScope? = null
        var capturedAmount: Long? = null
        var capturedSplitEqual: Boolean? = null

        composeTestRule.setContent {
            RentLedgerTheme {
                CommonCurrentBillSheet(
                    property = sampleProperty(),
                    flats = mixedFlats,
                    onApplyCommonCurrentBill = { _, _, _, _ -> },
                    onApplyWithScope = { amount, splitEqual, _, _, _, scope ->
                        capturedAmount = amount
                        capturedSplitEqual = splitEqual
                        capturedScope = scope
                    },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Enter ₹1,200 total common bill:
        // All Units (5 occupied: 2 res + 3 com) -> ₹240/unit
        composeTestRule.onNodeWithTag("common_current_amount_input")
            .performScrollTo()
            .performTextReplacement("1200")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Add ₹240 to Bills")
            .performScrollTo()
            .assertIsDisplayed()

        // Switch to Residential Only (2 occupied flats) -> ₹600/unit
        composeTestRule.onNodeWithTag("common_bill_scope_residential")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Add ₹600 to Bills")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Flat 101: +₹600")
            .performScrollTo()
            .assertIsDisplayed()

        // Switch to Commercial Only (3 occupied shops) -> ₹400/unit
        composeTestRule.onNodeWithTag("common_bill_scope_commercial")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Add ₹400 to Bills")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Shop S-01: +₹400")
            .performScrollTo()
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag("apply_common_current_button")
            .performScrollTo()
            .performClick()

        assertEquals(1200L, capturedAmount)
        assertEquals(true, capturedSplitEqual)
        assertEquals(com.example.data.model.CommonBillTargetScope.COMMERCIAL, capturedScope)
    }
}
