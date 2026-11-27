package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.assertTextEquals
import com.example.data.model.CashFlowEntry
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyConfig
import com.example.data.model.UnitCategory
import com.example.ui.RentLedgerDashboardData
import com.example.ui.RentLedgerViewModel
import com.example.ui.TenantFilterTab
import com.example.ui.components.AddFlatTenantSheet
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.TenantsScreen
import com.example.ui.theme.RentLedgerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TenantCategoriesDashboardTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleProperty(): PropertyConfig = PropertyConfig(
        id = "prop_1",
        userId = "uid_1",
        name = "Sri Sai Arcade",
        cycleMonth = "May 2026",
        rentTarget = 50000L
    )

    private fun sampleMixedFlats(): List<FlatUnit> = listOf(
        FlatUnit(
            id = "res_101",
            propertyId = "prop_1",
            userId = "uid_1",
            flatNumber = "101",
            unitSubtitle = "2BHK",
            unitCategory = UnitCategory.RESIDENTIAL.name,
            tenantName = "Ananya Rao",
            tenantPhone = "9876543210",
            status = FlatStatus.PAID.name,
            monthlyRent = 15000L,
            pendingAmount = 0L,
            dueLabel = "Paid",
            billStatusDetail = "Settled"
        ),
        FlatUnit(
            id = "com_s01",
            propertyId = "prop_1",
            userId = "uid_1",
            flatNumber = "S-01",
            unitSubtitle = "Medical Store",
            unitCategory = UnitCategory.COMMERCIAL.name,
            tenantName = "Apollo Pharmacy",
            tenantPhone = "9876500001",
            status = FlatStatus.PAID.name,
            monthlyRent = 25000L,
            pendingAmount = 0L,
            dueLabel = "Paid",
            billStatusDetail = "Settled"
        ),
        FlatUnit(
            id = "com_s02",
            propertyId = "prop_1",
            userId = "uid_1",
            flatNumber = "S-02",
            unitSubtitle = "Bakery",
            unitCategory = UnitCategory.COMMERCIAL.name,
            tenantName = "Karachi Bakes",
            tenantPhone = "9876500002",
            status = FlatStatus.PENDING.name,
            monthlyRent = 18000L,
            pendingAmount = 18000L,
            dueLabel = "Pending",
            billStatusDetail = "Ready"
        )
    )

    private fun sampleDashboardData(flats: List<FlatUnit>): RentLedgerDashboardData {
        val residential = flats.filter { it.unitCategoryEnum == UnitCategory.RESIDENTIAL }
        val commercial = flats.filter { it.unitCategoryEnum == UnitCategory.COMMERCIAL }
        val resCollected = residential.filter { it.flatStatusEnum == FlatStatus.PAID }.sumOf { it.monthlyRent }
        val comCollected = commercial.filter { it.flatStatusEnum == FlatStatus.PAID }.sumOf { it.monthlyRent }
        val resPending = residential.sumOf { it.pendingAmount }
        val comPending = commercial.sumOf { it.pendingAmount }
        val property = sampleProperty()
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
            totalCollected = resCollected + comCollected,
            paidFlatsCount = flats.count { it.flatStatusEnum == FlatStatus.PAID },
            totalExpenses = 0L,
            expenseCount = 0,
            verifiedExpenseCount = 0,
            netBalance = resCollected + comCollected,
            netMarginPercent = 100,
            budgetStatusLabel = "No Spend Yet",
            pendingRentTotal = resPending + comPending,
            pendingFlatsCount = flats.count { it.pendingAmount > 0L },
            rentTargetPercent = 80,
            utilitiesTotal = 0L,
            maintenanceTotal = 0L,
            staffTotal = 0L,
            miscTotal = 0L,
            readyToSendCount = 1,
            sentAndPaidCount = 2,
            failedCount = 0,
            residentialCount = residential.size,
            residentialOccupiedCount = residential.count { it.flatStatusEnum != FlatStatus.VACANT },
            residentialCollected = resCollected,
            residentialPending = resPending,
            residentialPaidCount = residential.count { it.flatStatusEnum == FlatStatus.PAID },
            commercialCount = commercial.size,
            commercialOccupiedCount = commercial.count { it.flatStatusEnum != FlatStatus.VACANT },
            commercialCollected = comCollected,
            commercialPending = comPending,
            commercialPaidCount = commercial.count { it.flatStatusEnum == FlatStatus.PAID }
        )
    }

    @Test
    fun `UnitCategory fromRaw parses valid values and defaults safely to RESIDENTIAL`() {
        assertEquals(UnitCategory.RESIDENTIAL, UnitCategory.fromRaw("RESIDENTIAL"))
        assertEquals(UnitCategory.COMMERCIAL, UnitCategory.fromRaw("COMMERCIAL"))
        assertEquals(UnitCategory.COMMERCIAL, UnitCategory.fromRaw("commercial"))
        assertEquals(UnitCategory.RESIDENTIAL, UnitCategory.fromRaw(""))
        assertEquals(UnitCategory.RESIDENTIAL, UnitCategory.fromRaw("WAREHOUSE"))

        val legacyFlat = FlatUnit(id = "legacy", flatNumber = "201")
        assertEquals(UnitCategory.RESIDENTIAL, legacyFlat.unitCategoryEnum)
    }

    @Test
    fun `tenants screen switches between residential and commercial shops tabs`() {
        var selectedCategory: UnitCategory? = null
        val data = sampleDashboardData(sampleMixedFlats())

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
                    onSwitchPropertyClick = {},
                    activeCategory = UnitCategory.RESIDENTIAL,
                    onCategoryChange = { selectedCategory = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("tenants_list")
            .performScrollToNode(hasTestTag("tenant_category_tab_residential"))
        composeTestRule.onNodeWithTag("tenant_category_tab_residential").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tenant_category_tab_commercial").assertIsDisplayed()

        // Residential tenant is shown on Residential tab
        composeTestRule.onNodeWithTag("tenants_list")
            .performScrollToNode(hasText("Ananya Rao", substring = true))
        composeTestRule.onNodeWithText("Ananya Rao", substring = true).assertIsDisplayed()

        // Clicking Commercial Shops tab invokes onCategoryChange(UnitCategory.COMMERCIAL)
        composeTestRule.onNodeWithTag("tenants_list")
            .performScrollToNode(hasTestTag("tenant_category_tab_commercial"))
        composeTestRule.onNodeWithTag("tenant_category_tab_commercial").performClick()
        assertEquals(UnitCategory.COMMERCIAL, selectedCategory)
    }

    @Test
    fun `tenants screen commercial tab shows commercial shops and empty state when none exist`() {
        val mixedData = sampleDashboardData(sampleMixedFlats())
        composeTestRule.setContent {
            RentLedgerTheme {
                TenantsScreen(
                    data = mixedData,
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
                    onSwitchPropertyClick = {},
                    activeCategory = UnitCategory.COMMERCIAL,
                    onCategoryChange = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("tenants_list")
            .performScrollToNode(hasText("Apollo Pharmacy", substring = true))
        composeTestRule.onNodeWithText("Apollo Pharmacy", substring = true).assertIsDisplayed()

        composeTestRule.onNodeWithTag("tenants_list")
            .performScrollToNode(hasText("Karachi Bakes", substring = true))
        composeTestRule.onNodeWithText("Karachi Bakes", substring = true).assertIsDisplayed()
    }

    @Test
    fun `tenants screen commercial tab shows empty CTA when no commercial shops exist`() {
        val residentialOnly = sampleMixedFlats().filter { it.unitCategoryEnum == UnitCategory.RESIDENTIAL }
        val data = sampleDashboardData(residentialOnly)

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
                    onSwitchPropertyClick = {},
                    activeCategory = UnitCategory.COMMERCIAL,
                    onCategoryChange = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("tenants_list")
            .performScrollToNode(hasText("No commercial shops yet"))
        composeTestRule.onNodeWithText("No commercial shops yet").assertIsDisplayed()
        composeTestRule.onNodeWithText("Add First Commercial Shop").assertIsDisplayed()
    }

    @Test
    fun `add flat sheet allows selecting commercial shop category and submits COMMERCIAL`() {
        var capturedFlatNo: String? = null
        var capturedTenantName: String? = null
        var capturedCategory: UnitCategory? = null

        composeTestRule.setContent {
            RentLedgerTheme {
                AddFlatTenantSheet(
                    prefillFlat = null,
                    defaultCategory = UnitCategory.RESIDENTIAL,
                    onDismiss = {},
                    onSaveFlat = { _, flatNo, _, tenant, _, _, _, _, _, _, _, _, _, _, category ->
                        capturedFlatNo = flatNo
                        capturedTenantName = tenant
                        capturedCategory = category
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("unit_category_option_commercial")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Add Commercial Shop").assertIsDisplayed()

        composeTestRule.onNodeWithTag("flat_number_input")
            .performScrollTo()
            .performTextReplacement("S-04")
        composeTestRule.onNodeWithTag("tenant_name_input")
            .performScrollTo()
            .performTextReplacement("Metro Electronics")

        composeTestRule.onNodeWithTag("save_flat_button")
            .performScrollTo()
            .performClick()

        assertEquals("S-04", capturedFlatNo)
        assertEquals("Metro Electronics", capturedTenantName)
        assertEquals(UnitCategory.COMMERCIAL, capturedCategory)
    }

    @Test
    fun `dashboard screen displays residential and commercial collection breakdown and navigates on click`() {
        var clickedCategory: UnitCategory? = null
        val data = sampleDashboardData(sampleMixedFlats())

        composeTestRule.setContent {
            RentLedgerTheme {
                DashboardScreen(
                    data = data,
                    onChangeCycleMonth = {},
                    onOpenNewCycleModal = {},
                    onOpenAddExpense = {},
                    onOpenAddFlat = {},
                    onOpenReceiveRent = {},
                    onNavigateToBills = {},
                    onNavigateToExpenses = {},
                    onSendReminder = {},
                    onNotifyAllPending = {},
                    onOpenCashFlowDetail = {},
                    onOpenPropertySettings = {},
                    onOpenTenantCategory = { clickedCategory = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasTestTag("dashboard_category_collection_card"))
        composeTestRule.onNodeWithTag("dashboard_category_collection_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Collection by Category").assertIsDisplayed()
        composeTestRule.onNodeWithText("₹15,000").assertIsDisplayed()
        composeTestRule.onNodeWithText("₹25,000").assertIsDisplayed()
        composeTestRule.onNodeWithText("Residential 37%").assertIsDisplayed()
        composeTestRule.onNodeWithText("Commercial Shops 63%").assertIsDisplayed()

        composeTestRule.onNodeWithTag("dashboard_commercial_collection_tile").performClick()
        assertEquals(UnitCategory.COMMERCIAL, clickedCategory)

        composeTestRule.onNodeWithTag("dashboard_residential_collection_tile").performClick()
        assertEquals(UnitCategory.RESIDENTIAL, clickedCategory)

        composeTestRule.onNodeWithTag("dashboard_residential_total_text", useUnmergedTree = true)
            .assertTextEquals("Total: ₹15,000")
        composeTestRule.onNodeWithTag("dashboard_commercial_total_text", useUnmergedTree = true)
            .assertTextEquals("Total: ₹43,000")

        composeTestRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasTestTag("dashboard_total_expected_card"))
        composeTestRule.onNodeWithTag("dashboard_total_expected_amount", useUnmergedTree = true)
            .assertTextEquals("₹58,000")
    }

    @Test
    fun `computeDashboardTotals accurately sums flats, shops, utilities, partial payments, and excludes vacant units`() {
        val flats = listOf(
            // Paid flat with utilities: 12,000 + 1,000 + 500 + 500 = 14,000
            FlatUnit(
                id = "f1",
                flatNumber = "101",
                unitCategory = UnitCategory.RESIDENTIAL.name,
                tenantName = "Aarav",
                status = FlatStatus.PAID.name,
                monthlyRent = 12000L,
                electricityBillAmount = 1000L,
                commonElectricityAmount = 500L,
                waterBillAmount = 500L,
                pendingAmount = 0L
            ),
            // Partially paid flat: bill = 10,000 + 800 + 500 + 500 = 11,800; paid 5,000 -> pending 6,800
            FlatUnit(
                id = "f2",
                flatNumber = "102",
                unitCategory = UnitCategory.RESIDENTIAL.name,
                tenantName = "Meera",
                status = FlatStatus.PENDING.name,
                monthlyRent = 10000L,
                electricityBillAmount = 800L,
                commonElectricityAmount = 500L,
                waterBillAmount = 500L,
                pendingAmount = 6800L
            ),
            // Paid shop with utilities: 25,000 + 2,000 + 500 = 27,500
            FlatUnit(
                id = "s1",
                flatNumber = "S-01",
                unitCategory = UnitCategory.COMMERCIAL.name,
                tenantName = "Apollo Pharmacy",
                status = FlatStatus.PAID.name,
                monthlyRent = 25000L,
                electricityBillAmount = 2000L,
                commonElectricityAmount = 500L,
                pendingAmount = 0L
            ),
            // Unpaid shop with full bill pending: 20,000 + 1,500 + 500 = 22,000
            FlatUnit(
                id = "s2",
                flatNumber = "S-02",
                unitCategory = UnitCategory.COMMERCIAL.name,
                tenantName = "Karachi Bakes",
                status = FlatStatus.PENDING.name,
                monthlyRent = 20000L,
                electricityBillAmount = 1500L,
                commonElectricityAmount = 500L,
                pendingAmount = 22000L
            ),
            // Vacant flat must NOT be counted in expected/collected/pending totals
            FlatUnit(
                id = "f3",
                flatNumber = "103",
                unitCategory = UnitCategory.RESIDENTIAL.name,
                tenantName = "",
                status = FlatStatus.VACANT.name,
                monthlyRent = 15000L,
                pendingAmount = 0L
            )
        )

        val inflows = listOf(
            CashFlowEntry(
                id = "cf1",
                title = "Meera (Flat 102)",
                amount = 5000L,
                inflow = true
            )
        )

        // Stale manual property rentTarget (50,000) must NOT override actual flats + shops total (75,300)
        val totals = RentLedgerViewModel.computeDashboardTotals(
            flats = flats,
            inflowCashFlows = inflows,
            propertyRentTarget = 50000L
        )

        assertEquals(3, totals.residentialCount)
        assertEquals(2, totals.residentialOccupiedCount)
        assertEquals(2, totals.commercialCount)
        assertEquals(2, totals.commercialOccupiedCount)

        // Residential: 14,000 + 11,800 = 25,800
        assertEquals(25800L, totals.residentialExpectedAmount)
        // Commercial: 27,500 + 22,000 = 49,500
        assertEquals(49500L, totals.commercialExpectedAmount)
        // Total Expected = 25,800 + 49,500 = 75,300
        assertEquals(75300L, totals.totalExpectedAmount)
        assertEquals(67000L, totals.totalMonthlyRent)
        assertEquals(75300L, totals.effectiveRentTarget)

        // Collected: Residential (14,000 + 5,000 = 19,000) + Commercial (27,500 + 0 = 27,500) = 46,500
        assertEquals(19000L, totals.residentialCollected)
        assertEquals(27500L, totals.commercialCollected)
        assertEquals(46500L, totals.totalCollected)

        // Pending: Residential (6,800) + Commercial (22,000) = 28,800
        assertEquals(6800L, totals.residentialPending)
        assertEquals(22000L, totals.commercialPending)
        assertEquals(28800L, totals.pendingRentTotal)

        // Exact reconciliation: Collected + Pending == Total Expected
        assertEquals(totals.totalExpectedAmount, totals.totalCollected + totals.pendingRentTotal)

        // Target %: 46,500 * 100 / 75,300 = 61%
        assertEquals(61, totals.rentTargetPercent)
        assertEquals(2, totals.paidFlatsCount)
        assertEquals(2, totals.pendingFlatsCount)
    }

    @Test
    fun `computeUnitCollected handles newly added unpaid unit with utilities and paid unit with newly added common bill`() {
        // Newly added unit where Due == Rent (utilities not yet added to pending) & no inflows -> 0 collected
        val unpaidWithUtilities = FlatUnit(
            id = "u1",
            flatNumber = "201",
            unitCategory = UnitCategory.RESIDENTIAL.name,
            tenantName = "Ravi",
            status = FlatStatus.PENDING.name,
            monthlyRent = 15000L,
            waterBillAmount = 500L,
            commonElectricityAmount = 400L,
            pendingAmount = 15000L
        )
        assertEquals(0L, RentLedgerViewModel.computeUnitCollected(unpaidWithUtilities, emptyList()))

        // Previously paid unit that had Common Current ₹500 added to pending -> collected stays ₹15,000, pending ₹500
        val paidThenCommonAdded = FlatUnit(
            id = "u2",
            flatNumber = "202",
            unitCategory = UnitCategory.RESIDENTIAL.name,
            tenantName = "Sneha",
            status = FlatStatus.PENDING.name,
            monthlyRent = 15000L,
            commonElectricityAmount = 500L,
            pendingAmount = 500L
        )
        assertEquals(15000L, RentLedgerViewModel.computeUnitCollected(paidThenCommonAdded, emptyList()))
        assertEquals(15500L, RentLedgerViewModel.computeUnitExpectedTotal(paidThenCommonAdded))
    }
}
