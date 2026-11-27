package com.example

import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.CashFlowEntry
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseEntry
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyConfig
import com.example.ui.RentLedgerDashboardData
import com.example.ui.screens.FinancialOverviewAggregator
import com.example.ui.screens.FinancialOverviewPeriod
import com.example.ui.screens.FinancialOverviewScreen
import com.example.ui.theme.RentLedgerTheme
import com.example.util.FinancialReportPdfExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FinancialReportPdfExporterTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun buildPopulatedData(flatCount: Int = 3, expenseCount: Int = 4): RentLedgerDashboardData {
        val prop = PropertyConfig(
            id = "prop_1",
            userId = "uid_1",
            name = "Sunrise Residency & Towers",
            subTitle = "Block A",
            address = "Madhapur, Hyderabad",
            cycleMonth = "Nov 2026"
        )
        val flats = (1..flatCount).map { idx ->
            FlatUnit(
                id = "flat_$idx",
                userId = "uid_1",
                propertyId = prop.id,
                flatNumber = "F-${100 + idx}",
                tenantName = "Tenant $idx",
                status = if (idx % 3 == 0) FlatStatus.PENDING.name else FlatStatus.PAID.name,
                monthlyRent = 22000L,
                pendingAmount = if (idx % 3 == 0) 22000L else 0L,
                depositHeld = 44000L,
                nextDueLabel = "Due: 5th"
            )
        }
        val expenses = (1..expenseCount).map { idx ->
            val cat = ExpenseCategory.entries[idx % ExpenseCategory.entries.size]
            ExpenseEntry(
                id = "exp_$idx",
                userId = "uid_1",
                propertyId = prop.id,
                title = "Maintenance Item $idx",
                vendorName = "Vendor $idx",
                category = cat.name,
                amount = 2500L * idx,
                dateLabel = "${10 + idx} Nov 2026",
                sortOrderMillis = 1700000000000L + idx * 1000L,
                paymentMode = "UPI",
                cycleMonth = if (idx % 2 == 0) "Nov 2026" else "Oct 2026"
            )
        }
        val cashFlows = listOf(
            CashFlowEntry(
                id = "cf_1",
                userId = "uid_1",
                propertyId = prop.id,
                amount = 44000L,
                inflow = true,
                cycleMonth = "Oct 2026",
                sortOrderMillis = 1700000001000L
            ),
            CashFlowEntry(
                id = "cf_2",
                userId = "uid_1",
                propertyId = prop.id,
                amount = 44000L,
                inflow = true,
                cycleMonth = "Nov 2026",
                sortOrderMillis = 1700000002000L
            )
        )
        return RentLedgerDashboardData(
            properties = listOf(prop),
            activeProperty = prop,
            flats = flats,
            expenses = expenses,
            cashFlows = cashFlows,
            pastTenants = emptyList(),
            availableCycleMonths = listOf("Nov 2026", "Oct 2026"),
            showAllCycles = false,
            occupiedCount = flats.size,
            vacantCount = 0,
            totalCollected = 44000L,
            paidFlatsCount = flats.count { it.pendingAmount == 0L },
            totalExpenses = expenses.sumOf { it.amount },
            expenseCount = expenses.size,
            verifiedExpenseCount = expenses.size,
            netBalance = 44000L - expenses.sumOf { it.amount },
            netMarginPercent = 70,
            budgetStatusLabel = "On Track",
            pendingRentTotal = flats.sumOf { it.pendingAmount },
            pendingFlatsCount = flats.count { it.pendingAmount > 0L },
            rentTargetPercent = 66,
            utilitiesTotal = 5000L,
            maintenanceTotal = 5000L,
            staffTotal = 5000L,
            miscTotal = 5000L,
            readyToSendCount = 0,
            sentAndPaidCount = 2,
            failedCount = 0,
            allPropertyExpenses = expenses,
            allPropertyCashFlows = cashFlows
        )
    }

    @Test
    fun `suggestedFileName sanitizes property name and appends pdf extension`() {
        val name = FinancialReportPdfExporter.suggestedFileName(
            propertyName = "RK Apartment / Phase-2!",
            period = FinancialOverviewPeriod.SIX_MONTHS,
            cycleMonth = "Nov 2026"
        )
        assertEquals("Owner_Financial_Summary_RK_Apartment_Phase_2_6M_Nov_2026.pdf", name)
    }

    @Test
    fun `generateCachedPdfFile creates valid multi-page PDF document for owner records`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val data = buildPopulatedData(flatCount = 20, expenseCount = 24)
        val snapshot = FinancialOverviewAggregator.buildSnapshot(
            allExpenses = data.allPropertyExpenses,
            allCashFlows = data.allPropertyCashFlows,
            activeCycleMonth = data.activeProperty.cycleMonth,
            activeCycleCollectedRent = data.totalCollected,
            period = FinancialOverviewPeriod.SIX_MONTHS
        )

        val pdfFile = FinancialReportPdfExporter.generateCachedPdfFile(
            context = context,
            data = data,
            snapshot = snapshot,
            period = FinancialOverviewPeriod.SIX_MONTHS,
            ownerName = "Abinash Yadav",
            ownerEmail = "abinashyadav78@gmail.com"
        )

        assertNotNull(pdfFile)
        val nonNullFile = pdfFile!!
        assertTrue(nonNullFile.exists())
        assertTrue(nonNullFile.length() > 500L)
        val pdfText = nonNullFile.readText(Charsets.US_ASCII)
        assertTrue("Expected valid PDF header", pdfText.startsWith("%PDF-"))
        assertTrue("Expected PDF EOF marker", pdfText.trimEnd().endsWith("%%EOF"))
        assertTrue("Expected property title in PDF", pdfText.contains("Sunrise Residency"))
    }

    @Test
    fun `savePdfToUri writes financial summary PDF for empty ledger cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prop = PropertyConfig(id = "prop_default", userId = "uid_1", cycleMonth = "Nov 2026")
        val emptyData = RentLedgerDashboardData(
            properties = listOf(prop),
            activeProperty = prop,
            flats = emptyList(),
            expenses = emptyList(),
            cashFlows = emptyList(),
            pastTenants = emptyList(),
            availableCycleMonths = listOf("Nov 2026"),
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
        val snapshot = FinancialOverviewAggregator.buildSnapshot(
            allExpenses = emptyList(),
            allCashFlows = emptyList(),
            activeCycleMonth = "Nov 2026",
            activeCycleCollectedRent = 0L,
            period = FinancialOverviewPeriod.THREE_MONTHS
        )

        val targetFile = File(context.cacheDir, "saved_owner_report_test.pdf")
        val targetUri = Uri.fromFile(targetFile)

        val ok = FinancialReportPdfExporter.savePdfToUri(
            context = context,
            targetUri = targetUri,
            data = emptyData,
            snapshot = snapshot,
            period = FinancialOverviewPeriod.THREE_MONTHS
        )

        assertTrue(ok)
        assertTrue(targetFile.exists() && targetFile.length() > 200L)
    }

    @Test
    fun `financial overview screen exposes Save and Export Owner PDF actions`() {
        val data = buildPopulatedData()
        var saveClicked = false
        var shareClicked = false
        var previewClicked = false

        composeTestRule.setContent {
            RentLedgerTheme {
                FinancialOverviewScreen(
                    data = data,
                    onOpenRecordRent = {},
                    onOpenAddExpense = {},
                    onNavigateToExpenses = {},
                    onSelectCycleMonth = {},
                    onSaveOwnerPdf = { _, _ -> saveClicked = true },
                    onShareOwnerPdf = { _, _ -> shareClicked = true },
                    onPreviewOwnerPdf = { _, _ -> previewClicked = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("financial_overview_list")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("owner_pdf_export_card"))
        composeTestRule.onNodeWithTag("owner_pdf_export_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("save_owner_pdf_button").performClick()
        assertTrue(saveClicked)

        composeTestRule.onNodeWithTag("export_financial_pdf_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Export Owner Financial Report").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sheet_share_owner_pdf_button").performClick()
        assertTrue(shareClicked)

        composeTestRule.onNodeWithTag("export_financial_pdf_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("sheet_preview_owner_pdf_button").performClick()
        assertTrue(previewClicked)
    }
}
