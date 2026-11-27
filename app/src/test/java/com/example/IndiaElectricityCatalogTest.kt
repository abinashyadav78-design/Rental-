package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import com.example.ai.ElectricityBillScanUiState
import com.example.ai.ExtractedElectricityBillData
import com.example.data.ElectricityDiscom
import com.example.data.IndiaElectricityCatalog
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyConfig
import com.example.data.model.UnitCategory
import com.example.ui.RentLedgerDashboardData
import com.example.ui.TenantFilterTab
import com.example.ui.components.ElectricityBillFetchSheet
import com.example.ui.components.ElectricityBoardPickerSheet
import com.example.ui.screens.TenantsScreen
import com.example.ui.theme.RentLedgerTheme
import com.example.util.PlatformActions
import com.example.util.PortalAccessStatus
import com.example.util.PortalCheckResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class IndiaElectricityCatalogTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `catalog covers all 28 Indian states 8 union territories and All India fallback`() {
        val states = IndiaElectricityCatalog.allStates
        assertEquals("All India", states.first())
        assertTrue("Expected at least 37 entries (All India + 28 States + 8 UTs), got ${states.size}", states.size >= 37)

        val expectedRepresentativeRegions = listOf(
            "Andhra Pradesh", "Arunachal Pradesh", "Assam", "Bihar", "Chhattisgarh",
            "Delhi", "Goa", "Gujarat", "Haryana", "Himachal Pradesh", "Jharkhand",
            "Karnataka", "Kerala", "Madhya Pradesh", "Maharashtra", "Manipur",
            "Meghalaya", "Mizoram", "Nagaland", "Odisha", "Punjab", "Rajasthan",
            "Sikkim", "Tamil Nadu", "Telangana", "Tripura", "Uttar Pradesh",
            "Uttarakhand", "West Bengal", "Chandigarh", "Jammu & Kashmir",
            "Ladakh", "Puducherry", "Andaman & Nicobar Islands", "Lakshadweep"
        )
        expectedRepresentativeRegions.forEach { region ->
            assertTrue("Missing region in catalog: $region", states.contains(region))
        }

        val uniqueIds = IndiaElectricityCatalog.allDiscoms.map { it.id }.distinct()
        assertEquals(IndiaElectricityCatalog.allDiscoms.size, uniqueIds.size)
    }

    @Test
    fun `searchDiscoms matches cities places states and board codes across India`() {
        assertEquals("MSEDCL", IndiaElectricityCatalog.searchDiscoms("Pune").first().id)
        assertEquals("BESCOM", IndiaElectricityCatalog.searchDiscoms("Bengaluru").first().id)
        assertEquals("JVVNL", IndiaElectricityCatalog.searchDiscoms("Jaipur").first().id)
        assertEquals("SBPDCL", IndiaElectricityCatalog.searchDiscoms("Patna").first().id)
        assertEquals("KSEB", IndiaElectricityCatalog.searchDiscoms("Kochi").first().id)
        assertEquals("APDCL", IndiaElectricityCatalog.searchDiscoms("Guwahati").first().id)
        assertEquals("TANGEDCO", IndiaElectricityCatalog.searchDiscoms("Chennai").first().id)
        assertEquals("TGSPDCL", IndiaElectricityCatalog.searchDiscoms("Hyderabad").first().id)
        assertEquals("CESC_KOLKATA", IndiaElectricityCatalog.searchDiscoms("Kolkata").first().id)
        assertEquals("TPCODL", IndiaElectricityCatalog.searchDiscoms("Bhubaneswar").first().id)

        val delhiBoards = IndiaElectricityCatalog.searchDiscoms("", stateFilter = "Delhi")
        assertTrue(delhiBoards.isNotEmpty())
        assertTrue(delhiBoards.all { it.stateName == "Delhi" })
    }

    @Test
    fun `resolveForProperty prioritizes explicit boardId then state then address city then All India`() {
        val explicitBoardProp = PropertyConfig(
            id = "p1",
            name = "Mumbai Heights",
            address = "Pune, Maharashtra",
            electricityState = "Karnataka",
            electricityBoardId = "ADANI_MUMBAI"
        )
        assertEquals("ADANI_MUMBAI", IndiaElectricityCatalog.resolveForProperty(explicitBoardProp).id)

        val explicitStateProp = PropertyConfig(
            id = "p2",
            name = "Green Residency",
            address = "Main Road",
            electricityState = "Kerala",
            electricityBoardId = ""
        )
        assertEquals("KSEB", IndiaElectricityCatalog.resolveForProperty(explicitStateProp).id)

        val cityAutoDetectProp = PropertyConfig(
            id = "p3",
            name = "Whitefield Towers",
            address = "Whitefield, Bengaluru",
            electricityState = "",
            electricityBoardId = ""
        )
        assertEquals("BESCOM", IndiaElectricityCatalog.resolveForProperty(cityAutoDetectProp).id)

        val genericProp = PropertyConfig(
            id = "p4",
            name = "Sunrise Apartments",
            address = "Block A, Main Street",
            electricityState = "",
            electricityBoardId = ""
        )
        assertEquals(
            IndiaElectricityCatalog.ALL_INDIA_STANDARD.id,
            IndiaElectricityCatalog.resolveForProperty(genericProp).id
        )
    }

    @Test
    fun `calculateBill computes state specific domestic slabs and higher commercial tariff`() {
        val tangedco = IndiaElectricityCatalog.findById("TANGEDCO")!!
        val bescom = IndiaElectricityCatalog.findById("BESCOM")!!
        val msedcl = IndiaElectricityCatalog.findById("MSEDCL")!!

        // Zero units produces zero bill
        val zeroBill = IndiaElectricityCatalog.calculateBill(bescom, 0L, UnitCategory.RESIDENTIAL)
        assertEquals(0L, zeroBill.totalBill)

        // Tamil Nadu first 100 domestic units have 0 energy charge
        val tn100 = IndiaElectricityCatalog.calculateBill(tangedco, 100L, UnitCategory.RESIDENTIAL)
        assertEquals(0L, tn100.energyCharges)
        assertEquals("LT-1 Domestic", tn100.tariffCategoryLabel)

        // Maharashtra MSEDCL 250 domestic units = 100*4.41 + 150*9.64 = 441 + 1446 = 1887
        val mh250 = IndiaElectricityCatalog.calculateBill(msedcl, 250L, UnitCategory.RESIDENTIAL)
        assertEquals(1887L, mh250.energyCharges)
        assertTrue(mh250.totalBill > mh250.energyCharges)

        // Commercial tariff for shops exceeds domestic tariff for same consumption
        val bescomDom = IndiaElectricityCatalog.calculateBill(bescom, 200L, UnitCategory.RESIDENTIAL)
        val bescomCom = IndiaElectricityCatalog.calculateBill(bescom, 200L, UnitCategory.COMMERCIAL)
        assertEquals("LT-2 Commercial", bescomCom.tariffCategoryLabel)
        assertTrue(bescomCom.totalBill > bescomDom.totalBill)
    }

    @Test
    fun `bill message text reflects active Indian state electricity board dynamically`() {
        val property = PropertyConfig(
            id = "prop_blr",
            name = "Indiranagar Residency",
            cycleMonth = "June 2026",
            electricityState = "Karnataka",
            electricityBoardId = "BESCOM"
        )
        val flat = FlatUnit(
            id = "f101",
            propertyId = "prop_blr",
            flatNumber = "101",
            unitCategory = UnitCategory.RESIDENTIAL.name,
            tenantName = "Karthik Nair",
            monthlyRent = 18000L,
            electricityBillAmount = 1450L,
            unitsConsumed = 190L,
            uscNumber = "RR-882210",
            pendingAmount = 19450L
        )
        val message = PlatformActions.buildBillMessageText(property, flat)
        assertTrue(message.contains("BESCOM"))
        assertTrue(message.contains("Account ID / RR No"))
        assertTrue(message.contains("RR-882210"))
    }

    @Test
    fun `electricity board picker sheet searches by Indian city and selects matching board`() {
        var selectedBoard: ElectricityDiscom? = null

        composeTestRule.setContent {
            RentLedgerTheme {
                ElectricityBoardPickerSheet(
                    selectedDiscom = IndiaElectricityCatalog.ALL_INDIA_STANDARD,
                    onSelectDiscom = { selectedBoard = it },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("electricity_board_search_input")
            .performTextReplacement("Pune")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("electricity_board_item_MSEDCL")
            .assertIsDisplayed()
            .performClick()

        assertEquals("MSEDCL", selectedBoard?.id)
        assertEquals("Maharashtra", selectedBoard?.stateName)
    }

    @Test
    fun `tenants screen shows active Indian electricity board and triggers board picker`() {
        var pickerOpened = false
        val property = PropertyConfig(
            id = "prop_blr",
            userId = "uid_1",
            name = "Koramangala Enclave",
            address = "Koramangala, Bengaluru",
            cycleMonth = "June 2026",
            electricityState = "Karnataka",
            electricityBoardId = "BESCOM"
        )
        val data = RentLedgerDashboardData(
            properties = listOf(property),
            activeProperty = property,
            flats = emptyList(),
            expenses = emptyList(),
            cashFlows = emptyList(),
            pastTenants = emptyList(),
            availableCycleMonths = listOf("June 2026"),
            showAllCycles = false,
            occupiedCount = 0,
            vacantCount = 0,
            totalCollected = 0L,
            paidFlatsCount = 0,
            totalExpenses = 0L,
            expenseCount = 0,
            verifiedExpenseCount = 0,
            netBalance = 0L,
            netMarginPercent = 0,
            budgetStatusLabel = "No Spend Yet",
            pendingRentTotal = 0L,
            pendingFlatsCount = 0,
            rentTargetPercent = 0,
            utilitiesTotal = 0L,
            maintenanceTotal = 0L,
            staffTotal = 0L,
            miscTotal = 0L,
            readyToSendCount = 0,
            sentAndPaidCount = 0,
            failedCount = 0
        )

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
                    onOpenElectricityBoardPicker = { pickerOpened = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("tenants_list")
            .performScrollToNode(hasTestTag("change_electricity_board_button"))
        composeTestRule.onNodeWithText("BESCOM Bill Auto-Fetch").assertIsDisplayed()
        composeTestRule.onNodeWithTag("change_electricity_board_button").performClick()

        assertTrue(pickerOpened)
    }

    @Test
    fun `portal HTTP 403 classification and BBPS fallback URLs handle blocked state portals`() {
        val blocked403 = PlatformActions.classifyPortalHttpCode(403)
        assertEquals(PortalAccessStatus.BLOCKED_403, blocked403.status)
        assertEquals(403, blocked403.httpCode)
        assertTrue(blocked403.message.contains("403"))

        val reachable = PlatformActions.classifyPortalHttpCode(200)
        assertEquals(PortalAccessStatus.REACHABLE, reachable.status)

        val unreachable = PlatformActions.classifyPortalHttpCode(503)
        assertEquals(PortalAccessStatus.UNREACHABLE, unreachable.status)

        assertTrue(IndiaElectricityCatalog.ALL_INDIA_STANDARD.portalUrl.startsWith("https://"))
        assertTrue(!IndiaElectricityCatalog.ALL_INDIA_STANDARD.portalUrl.contains("bharatbillpay.com"))
        assertTrue(IndiaElectricityCatalog.BBPS_PAYTM_URL.startsWith("https://"))
        assertTrue(IndiaElectricityCatalog.BBPS_AMAZON_URL.startsWith("https://"))

        val bescom = IndiaElectricityCatalog.findById("BESCOM")!!
        val googleUrl = IndiaElectricityCatalog.googlePortalSearchUrl(bescom)
        assertTrue(googleUrl.startsWith("https://www.google.com/search?q="))
        assertTrue(googleUrl.contains("BESCOM"))
    }

    @Test
    fun `bill fetch sheet handles HTTP 403 cleanly with meter calculator and BBPS fallback`() {
        val bescom = IndiaElectricityCatalog.findById("BESCOM")!!
        var appliedAmount: Long? = null
        var openedUrl: String? = null
        var copiedConsumerId: String? = null

        composeTestRule.setContent {
            RentLedgerTheme {
                ElectricityBillFetchSheet(
                    discom = bescom,
                    consumerNumber = "RR-908877",
                    portalStatusOverride = PlatformActions.classifyPortalHttpCode(403),
                    onPickBillPhotoToScan = {},
                    onApplyScannedBill = {},
                    onApplyCalculatedBill = { amount, _, _, _ -> appliedAmount = amount },
                    onOpenUrlWithCopy = { url, _, idToCopy ->
                        openedUrl = url
                        copiedConsumerId = idToCopy
                    },
                    onCopyConsumerNo = {},
                    onChangeBoardClick = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Shows friendly HTTP 403 notice instead of failing blindly
        composeTestRule.onNodeWithTag("portal_reachability_banner")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("BESCOM Portal Blocked (HTTP 403)")
            .assertIsDisplayed()

        // BBPS fallback opens Paytm BBPS and passes consumer ID for clipboard copy
        composeTestRule.onNodeWithTag("fetch_bbps_paytm_button")
            .performScrollTo()
            .performClick()
        assertEquals(IndiaElectricityCatalog.BBPS_PAYTM_URL, openedUrl)
        assertEquals("RR-908877", copiedConsumerId)

        // In-app state tariff meter calculator works offline with zero 403
        composeTestRule.onNodeWithTag("fetch_calc_prev_input")
            .performScrollTo()
            .performTextReplacement("1000")
        composeTestRule.onNodeWithTag("fetch_calc_curr_input")
            .performScrollTo()
            .performTextReplacement("1200")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("apply_calculated_bill_button")
            .performScrollTo()
            .performClick()

        val expectedBescom200 = IndiaElectricityCatalog.calculateBill(bescom, 200L, UnitCategory.RESIDENTIAL).totalBill
        assertEquals(expectedBescom200, appliedAmount)
    }

    @Test
    fun `bill fetch sheet applies AI scanned electricity bill data directly`() {
        val msedcl = IndiaElectricityCatalog.findById("MSEDCL")!!
        var appliedExtracted: ExtractedElectricityBillData? = null
        val scanned = ExtractedElectricityBillData(
            billAmountInr = 2460L,
            unitsConsumed = 240L,
            prevReading = 5100L,
            currReading = 5340L,
            consumerNumber = "170022994411",
            boardName = "MSEDCL",
            summaryNote = "Extracted MSEDCL bill for ₹2,460."
        )

        composeTestRule.setContent {
            RentLedgerTheme {
                ElectricityBillFetchSheet(
                    discom = msedcl,
                    consumerNumber = "",
                    billScanState = ElectricityBillScanUiState.Success(scanned),
                    portalStatusOverride = PortalCheckResult(PortalAccessStatus.BLOCKED_403, 403, "Blocked"),
                    onPickBillPhotoToScan = {},
                    onApplyScannedBill = { appliedExtracted = it },
                    onApplyCalculatedBill = { _, _, _, _ -> },
                    onOpenUrlWithCopy = { _, _, _ -> },
                    onCopyConsumerNo = {},
                    onChangeBoardClick = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("apply_scanned_bill_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        assertEquals(2460L, appliedExtracted?.billAmountInr)
        assertEquals("170022994411", appliedExtracted?.consumerNumber)
    }
}
