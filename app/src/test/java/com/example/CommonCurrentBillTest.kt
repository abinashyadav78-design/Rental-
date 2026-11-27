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
import com.example.data.IndiaElectricityCatalog
import com.example.data.RentLedgerRepository
import com.example.data.TgspdclBillFetcher
import com.example.data.TgspdclFetchResult
import com.example.data.TgspdclFetchedBill
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyConfig
import com.example.ui.RentLedgerDashboardData
import com.example.ui.TenantFilterTab
import com.example.ui.components.CommonCurrentBillSheet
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
@Config(sdk = [36])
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

        assertEquals(16500L, pendingFlat.totalPayableBill)
        assertEquals(16100L, zeroCommonFlat.totalPayableBill)

        val messageWithCommon = PlatformActions.buildBillMessageText(property, pendingFlat)
        assertTrue(messageWithCommon.contains("• Common Current Bill: ₹400"))

        val messageWithoutCommon = PlatformActions.buildBillMessageText(property, zeroCommonFlat)
        assertFalse(messageWithoutCommon.contains("Common Current Bill"))
    }

    @Test
    fun `tenants screen displays common current bill card and flat share badges`() {
        var modalOpened = false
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
                    onOpenCommonCurrentModal = { modalOpened = true },
                    onSwitchPropertyClick = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("tenants_list")
            .performScrollToNode(hasText("Common Current Bill"))
        composeTestRule.onNodeWithTag("common_current_bill_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Per Flat: ₹400").assertIsDisplayed()

        composeTestRule.onNodeWithTag("open_common_current_bill_button").performClick()
        assertTrue(modalOpened)

        composeTestRule.onNodeWithTag("tenants_list")
            .performScrollToNode(hasText("Common Current Added: ₹400"))
        composeTestRule.onNodeWithText("Common Current Added: ₹400").assertIsDisplayed()

        composeTestRule.onNodeWithTag("tenants_list")
            .performScrollToNode(hasText("Common Current: ₹400"))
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
    fun `tgspdcl bill fetcher validates USC and parses JSON and HTML bill responses cleanly`() {
        assertEquals("TGSPDCL", IndiaElectricityCatalog.resolveForCommonCurrentBill().id)
        assertEquals("USC Number", IndiaElectricityCatalog.resolveForCommonCurrentBill().consumerIdLabel)

        assertEquals("104829104", TgspdclBillFetcher.sanitizeUscNumber("1048-29104 "))
        assertTrue(TgspdclBillFetcher.isValidUscNumber("104829104"))
        assertFalse(TgspdclBillFetcher.isValidUscNumber("123"))

        // JSON response from TGSPDCL service
        val jsonBody = """
            {
              "uscNo": "104829104",
              "consumerName": "LAKSHMI RESIDENCY COMMON",
              "serviceNo": "S1234567",
              "billMonth": "Nov 2026",
              "dueDate": "28-Nov-2026",
              "billedUnits": 185,
              "totalAmount": "1,640.40"
            }
        """.trimIndent()
        val parsedJson = TgspdclBillFetcher.parseTgspdclResponse("104829104", jsonBody)
        assertEquals(1640L, parsedJson?.billAmountInr)
        assertEquals("LAKSHMI RESIDENCY COMMON", parsedJson?.consumerName)
        assertEquals(185L, parsedJson?.unitsConsumed)
        assertEquals("28-Nov-2026", parsedJson?.dueDate)

        // HTML table response from TGSPDCL online bill enquiry
        val htmlBody = """
            <html><body>
              <table>
                <tr><td>Consumer Name</td><td>SUNRISE APARTMENTS LIFT</td></tr>
                <tr><td>Bill Month</td><td>Nov-2026</td></tr>
                <tr><td>Billed Units</td><td>220</td></tr>
                <tr><td>Total Amount Payable</td><td>Rs. 2,180.00</td></tr>
                <tr><td>Due Date</td><td>30-11-2026</td></tr>
              </table>
            </body></html>
        """.trimIndent()
        val parsedHtml = TgspdclBillFetcher.parseTgspdclResponse("104829104", htmlBody)
        assertEquals(2180L, parsedHtml?.billAmountInr)
        assertEquals("SUNRISE APARTMENTS LIFT", parsedHtml?.consumerName)
        assertEquals(220L, parsedHtml?.unitsConsumed)

        // CAPTCHA / form-only page must return null (never fabricate fake amounts)
        val captchaPage = "<html><body><form>Enter USC Number and Captcha to proceed</form></body></html>"
        assertNull(TgspdclBillFetcher.parseTgspdclResponse("104829104", captchaPage))
    }

    @Test
    fun `common current bill sheet fetches live TGSPDCL bill by USC and splits equally across occupied units`() {
        var appliedAmount: Long? = null
        var appliedSplitEqual: Boolean? = null
        var appliedMeterNo: String? = null

        composeTestRule.setContent {
            RentLedgerTheme {
                CommonCurrentBillSheet(
                    property = sampleProperty().copy(
                        electricityState = "Karnataka",
                        electricityBoardId = "BESCOM"
                    ),
                    flats = sampleFlats(),
                    onApplyCommonCurrentBill = { _, _, _, _ -> },
                    onApplyWithCommonMeterNo = { amount, splitEqual, _, _, meterNo ->
                        appliedAmount = amount
                        appliedSplitEqual = splitEqual
                        appliedMeterNo = meterNo
                    },
                    onDismiss = {},
                    tgspdclFetcher = { usc ->
                        TgspdclFetchResult.Success(
                            TgspdclFetchedBill(
                                uscNumber = TgspdclBillFetcher.sanitizeUscNumber(usc),
                                billAmountInr = 1600L,
                                consumerName = "Lakshmi Residency Common",
                                billMonth = "Nov 2026",
                                dueDate = "28-Nov-2026",
                                unitsConsumed = 190L,
                                sourceLabel = "TGSPDCL Billing Info"
                            )
                        )
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Always uses TGSPDCL for common current bill
        composeTestRule.onNodeWithText("TGSPDCL • Telangana").assertIsDisplayed()

        composeTestRule.onNodeWithTag("common_meter_consumer_input")
            .performScrollTo()
            .performTextReplacement("104829104")
        composeTestRule.onNodeWithTag("common_bill_open_portal_button")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("common_bill_tgspdcl_success")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Add ₹800 to Bills")
            .performScrollTo()
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag("apply_common_current_button")
            .performScrollTo()
            .performClick()

        assertEquals(1600L, appliedAmount)
        assertEquals(true, appliedSplitEqual)
        assertEquals("104829104", appliedMeterNo)
    }

    @Test
    fun `common current bill sheet shows TGSPDCL BillDesk and scan actions when portal blocks direct fetch`() {
        var openedUrl: String? = null
        var copiedUsc: String? = null
        var scanRequestedUsc: String? = null

        composeTestRule.setContent {
            RentLedgerTheme {
                CommonCurrentBillSheet(
                    property = sampleProperty(),
                    flats = sampleFlats(),
                    onApplyCommonCurrentBill = { _, _, _, _ -> },
                    onDismiss = {},
                    onFetchBillClick = { usc -> scanRequestedUsc = usc },
                    onOpenUrlWithCopy = { url, _, usc ->
                        openedUrl = url
                        copiedUsc = usc
                    },
                    tgspdclFetcher = {
                        TgspdclFetchResult.PortalGateOrBlocked(
                            httpCode = 403,
                            portalUrl = TgspdclBillFetcher.TGSPDCL_BILLING_INFO_URL,
                            billDeskUrl = TgspdclBillFetcher.TGSPDCL_BILLDESK_URL,
                            message = "TGSPDCL portal returned HTTP 403 on direct fetch."
                        )
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("common_meter_consumer_input")
            .performScrollTo()
            .performTextReplacement("104829104")
        composeTestRule.onNodeWithTag("common_bill_open_portal_button")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("common_bill_tgspdcl_blocked")
            .performScrollTo()
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag("common_bill_tgspdcl_billdesk_button")
            .performScrollTo()
            .performClick()
        assertEquals(TgspdclBillFetcher.TGSPDCL_BILLDESK_URL, openedUrl)
        assertEquals("104829104", copiedUsc)

        composeTestRule.onNodeWithTag("common_bill_tgspdcl_scan_button")
            .performScrollTo()
            .performClick()
        assertEquals("104829104", scanRequestedUsc)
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
