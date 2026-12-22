package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.ai.AiAssistantUiState
import com.example.ai.AiChatMessage
import com.example.ai.ExtractedReceiptData
import com.example.ai.ReceiptScanUiState
import com.example.ai.RentLedgerAiViewModel
import com.example.data.model.ExpenseCategory
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyConfig
import com.example.ui.DispatchQueueFilter
import com.example.ui.RentLedgerDashboardData
import com.example.ui.components.AddOrEditExpenseSheet
import com.example.ui.components.RentLedgerAiAssistantSheet
import com.example.ui.screens.BillsWhatsAppScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.theme.RentLedgerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RentLedgerAiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleData(flats: List<FlatUnit> = emptyList()): RentLedgerDashboardData {
        val prop = PropertyConfig(id = "prop_default", userId = "test_uid", name = "Greenview Residency")
        return RentLedgerDashboardData(
            properties = listOf(prop),
            activeProperty = prop,
            flats = flats,
            expenses = emptyList(),
            cashFlows = emptyList(),
            pastTenants = emptyList(),
            availableCycleMonths = listOf(prop.cycleMonth),
            showAllCycles = false,
            occupiedCount = flats.count { it.flatStatusEnum != FlatStatus.VACANT },
            vacantCount = flats.count { it.flatStatusEnum == FlatStatus.VACANT },
            totalCollected = 0L,
            paidFlatsCount = 0,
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
            readyToSendCount = flats.size,
            sentAndPaidCount = 0,
            failedCount = 0
        )
    }

    @Test
    fun `ai viewModel initializes with idle states and lazy models`() {
        val vm = RentLedgerAiViewModel()
        assertEquals(AiAssistantUiState.Idle, vm.assistantState.value)
        assertEquals(ReceiptScanUiState.Idle, vm.receiptScanState.value)
        assertTrue(vm.chatMessages.value.isEmpty())

        vm.clearReceiptScanState()
        vm.clearAssistantConversation()
        assertEquals(AiAssistantUiState.Idle, vm.assistantState.value)
        assertEquals(ReceiptScanUiState.Idle, vm.receiptScanState.value)
    }

    @Test
    fun `ai assistant sheet renders quick prompts streaming messages and error banner`() {
        val data = sampleData()
        var sentPrompt = ""
        var aiState by mutableStateOf<AiAssistantUiState>(AiAssistantUiState.Idle)
        var messages by mutableStateOf<List<AiChatMessage>>(emptyList())

        composeTestRule.setContent {
            RentLedgerTheme {
                RentLedgerAiAssistantSheet(
                    data = data,
                    assistantState = aiState,
                    messages = messages,
                    onSendPrompt = { sentPrompt = it },
                    onClearConversation = { messages = emptyList() },
                    onCopyFeedback = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Rent Hisab Gemini AI").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_quick_prompt_0").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ai_send_button").performClick()
        assertTrue(sentPrompt.contains("common current bill", ignoreCase = true))

        // Enter custom prompt
        composeTestRule.onNodeWithTag("ai_prompt_input").performTextInput("List overdue flats")
        composeTestRule.onNodeWithTag("ai_send_button").performClick()
        assertEquals("List overdue flats", sentPrompt)

        // Verify streaming response renders
        messages = listOf(
            AiChatMessage(id = "u1", isUser = true, text = "List overdue flats"),
            AiChatMessage(id = "m1", isUser = false, text = "Currently 0 flats have overdue rent.")
        )
        aiState = AiAssistantUiState.Success("Currently 0 flats have overdue rent.")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Currently 0 flats have overdue rent.").assertIsDisplayed()

        // Verify error state surfaces explicitly
        aiState = AiAssistantUiState.Error("App Check attestation failed (HTTP 403)")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ai_error_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("App Check attestation failed (HTTP 403)").assertIsDisplayed()
    }

    @Test
    fun `expense modal prefills fields from gemini receipt scan success and shows error banner`() {
        var scanState by mutableStateOf<ReceiptScanUiState>(ReceiptScanUiState.Scanning)
        var savedTitle = ""
        var savedAmount = -1L
        var savedCategory: ExpenseCategory? = null

        composeTestRule.setContent {
            RentLedgerTheme {
                AddOrEditExpenseSheet(
                    editingExpense = null,
                    initialAttachmentLabel = "receipt_test.jpg",
                    onLaunchPhotoPicker = {},
                    onDismiss = {},
                    onSaveExpense = { title, _, _, category, amount, _, _ ->
                        savedTitle = title
                        savedCategory = category
                        savedAmount = amount
                    },
                    onUpdateExpense = { _, _, _, _, _, _, _ -> },
                    onDeleteExpense = {},
                    receiptScanState = scanState
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("expense_gemini_scan_card").performScrollTo()
        composeTestRule.onNodeWithText("Scanning receipt with Gemini...").assertIsDisplayed()

        scanState = ReceiptScanUiState.Success(
            ExtractedReceiptData(
                title = "BESCOM Common Meter Bill",
                vendorName = "BESCOM",
                amountInr = 4250L,
                category = ExpenseCategory.UTILITIES,
                paymentMode = "UPI (HDFC)",
                tagLabel = "RR# 9912",
                summaryNote = "Detected BESCOM utility invoice for ₹4,250."
            )
        )
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Fields prefilled by Gemini").assertIsDisplayed()
        composeTestRule.onNodeWithTag("save_expense_button").performScrollTo().performClick()

        assertEquals("BESCOM Common Meter Bill", savedTitle)
        assertEquals(4250L, savedAmount)
        assertEquals(ExpenseCategory.UTILITIES, savedCategory)

        scanState = ReceiptScanUiState.Error("Receipt scan timed out after 60 seconds.")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Gemini scan failed").assertIsDisplayed()
    }

    @Test
    fun `dashboard screen does not show ask ai card`() {
        val flat = FlatUnit(
            id = "flat_101",
            flatNumber = "101",
            tenantName = "Ananya Rao",
            monthlyRent = 18000L,
            pendingAmount = 18000L
        )
        val data = sampleData(listOf(flat))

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
                    onOpenPropertySettings = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("dashboard_ai_assistant_card").assertDoesNotExist()
    }

    @Test
    fun `bills whatsapp screen preview whatsapp and sms actions trigger dispatch callback`() {
        var dispatchedFlatNumber = ""
        var dispatchedChannel = ""
        val flat = FlatUnit(
            id = "flat_201",
            flatNumber = "201",
            tenantName = "Karan Mehta",
            monthlyRent = 20000L,
            pendingAmount = 20000L
        )
        val data = sampleData(listOf(flat))

        composeTestRule.setContent {
            RentLedgerTheme {
                BillsWhatsAppScreen(
                    data = data,
                    queueFilter = DispatchQueueFilter.ALL,
                    onCycleQueueFilter = {},
                    onOpenNewCycleModal = {},
                    onSyncAllUscs = {},
                    onDispatchBill = { unit, channel ->
                        dispatchedFlatNumber = unit.flatNumber
                        dispatchedChannel = channel
                    },
                    onOpenTsspdclModal = {},
                    onViewDispatchReceipt = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("bills_whatsapp_list")
            .performScrollToNode(hasTestTag("preview_send_whatsapp_button"))
        composeTestRule.onNodeWithTag("preview_send_whatsapp_button")
            .assertIsDisplayed()
            .performClick()
        assertEquals("201", dispatchedFlatNumber)
        assertEquals("WhatsApp", dispatchedChannel)
    }
}
