package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.example.ai.AiActionExecutionStatus
import com.example.ai.AiAssistantUiState
import com.example.ai.AiChatMessage
import com.example.ai.AiLedgerAction
import com.example.ai.AiLedgerActionParser
import com.example.ai.AiLedgerActionType
import com.example.data.model.CommonBillTargetScope
import com.example.data.model.ExpenseCategory
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.data.model.MaintenanceCategory
import com.example.data.model.MaintenancePriority
import com.example.data.model.PropertyConfig
import com.example.data.model.UnitCategory
import com.example.ui.RentLedgerDashboardData
import com.example.ui.components.RentLedgerAiAssistantSheet
import com.example.ui.theme.RentLedgerTheme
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
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class AiLedgerActionsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleDashboardData(flats: List<FlatUnit> = emptyList()): RentLedgerDashboardData {
        val prop = PropertyConfig(id = "prop_ai", userId = "uid_1", name = "Skyline Residency")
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
            budgetStatusLabel = "On Track",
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
    fun parseActionPlanJson_parsesAllEightLedgerActionTypesInOneResponse() {
        val json = """
            {
              "reply": "Prepared all requested ledger entries.",
              "actions": [
                {
                  "actionType": "ADD_COMMON_CURRENT_BILL",
                  "amountInr": 4500,
                  "splitEqually": true,
                  "targetScope": "RESIDENTIAL",
                  "addToPending": true,
                  "alsoLogExpense": true,
                  "commonMeterConsumerNo": "10987654"
                },
                {
                  "actionType": "ADD_EXPENSE",
                  "title": "Water motor repair",
                  "vendorName": "Raju Electricals",
                  "amountInr": 1200,
                  "expenseCategory": "MAINTENANCE",
                  "paymentMode": "UPI"
                },
                {
                  "actionType": "COLLECT_RENT_PAYMENT",
                  "flatNumber": "101",
                  "tenantName": "Ramesh Sharma",
                  "amountInr": 15000,
                  "paymentMode": "GPay"
                },
                {
                  "actionType": "UPDATE_FLAT_METER",
                  "flatNumber": "S-01",
                  "prevMeterReading": 1200,
                  "currMeterReading": 1380,
                  "waterBillAmount": 350,
                  "addToPending": true
                },
                {
                  "actionType": "ADD_OR_UPDATE_UNIT",
                  "flatNumber": "205",
                  "unitCategory": "COMMERCIAL",
                  "tenantName": "Balaji Medicals",
                  "monthlyRent": 22000,
                  "depositHeld": 50000
                },
                {
                  "actionType": "ADD_MAINTENANCE_REQUEST",
                  "title": "Leaking kitchen pipe",
                  "flatNumber": "101",
                  "maintenanceCategory": "PLUMBING",
                  "maintenancePriority": "HIGH",
                  "amountInr": 800
                },
                {
                  "actionType": "GENERATE_CYCLE_BILLS",
                  "cycleMonth": "Dec 2026"
                },
                {
                  "actionType": "UPDATE_PROPERTY_SETTINGS",
                  "monthlyBudget": 45000,
                  "upiId": "owner@okaxis",
                  "unitAlertThreshold": 350
                }
              ]
            }
        """.trimIndent()

        val parsed = AiLedgerActionParser.parseActionPlanJson(json, idPrefix = "test")
        assertEquals("Prepared all requested ledger entries.", parsed.reply)
        assertEquals(8, parsed.actions.size)

        val commonBill = parsed.actions[0]
        assertEquals(AiLedgerActionType.ADD_COMMON_CURRENT_BILL, commonBill.type)
        assertEquals(4500L, commonBill.amountInr)
        assertTrue(commonBill.splitEqually)
        assertEquals(CommonBillTargetScope.RESIDENTIAL, commonBill.targetScope)
        assertEquals("10987654", commonBill.commonMeterConsumerNo)

        val expense = parsed.actions[1]
        assertEquals(AiLedgerActionType.ADD_EXPENSE, expense.type)
        assertEquals("Water motor repair", expense.title)
        assertEquals(1200L, expense.amountInr)
        assertEquals(ExpenseCategory.MAINTENANCE, expense.expenseCategory)

        val rent = parsed.actions[2]
        assertEquals(AiLedgerActionType.COLLECT_RENT_PAYMENT, rent.type)
        assertEquals("101", rent.flatNumber)
        assertEquals(15000L, rent.amountInr)

        val meter = parsed.actions[3]
        assertEquals(AiLedgerActionType.UPDATE_FLAT_METER, meter.type)
        assertEquals(1200L, meter.prevMeterReading)
        assertEquals(1380L, meter.currMeterReading)
        assertEquals(350L, meter.waterBillAmount)

        val unit = parsed.actions[4]
        assertEquals(AiLedgerActionType.ADD_OR_UPDATE_UNIT, unit.type)
        assertEquals(UnitCategory.COMMERCIAL, unit.unitCategory)
        assertEquals(22000L, unit.monthlyRent)

        val repair = parsed.actions[5]
        assertEquals(AiLedgerActionType.ADD_MAINTENANCE_REQUEST, repair.type)
        assertEquals(MaintenanceCategory.PLUMBING, repair.maintenanceCategory)
        assertEquals(MaintenancePriority.HIGH, repair.maintenancePriority)

        val cycle = parsed.actions[6]
        assertEquals(AiLedgerActionType.GENERATE_CYCLE_BILLS, cycle.type)
        assertEquals("Dec 2026", cycle.cycleMonth)

        val settings = parsed.actions[7]
        assertEquals(AiLedgerActionType.UPDATE_PROPERTY_SETTINGS, settings.type)
        assertEquals(45000L, settings.monthlyBudget)
        assertEquals("owner@okaxis", settings.upiId)
        assertEquals(350L, settings.unitAlertThreshold)
    }

    @Test
    fun parseActionPlanJson_handlesPureQaMalformedActionsAndPlainTextFallback() {
        val qaJson = """{"reply":"Total pending rent is ₹18,000 across 1 unit.","actions":[]}"""
        val qaParsed = AiLedgerActionParser.parseActionPlanJson(qaJson)
        assertEquals("Total pending rent is ₹18,000 across 1 unit.", qaParsed.reply)
        assertTrue(qaParsed.actions.isEmpty())

        val malformedJson = """
            {
              "reply": "Checked entries.",
              "actions": [
                {"actionType": "ADD_EXPENSE", "title": "Invalid zero expense", "amountInr": 0},
                {"actionType": "COLLECT_RENT_PAYMENT", "amountInr": 5000},
                {"actionType": "UNKNOWN_TYPE", "amountInr": 500}
              ]
            }
        """.trimIndent()
        val malformedParsed = AiLedgerActionParser.parseActionPlanJson(malformedJson)
        assertTrue(malformedParsed.actions.isEmpty())

        val plainText = "Here is a quick summary of your property rent ledger."
        val fallbackParsed = AiLedgerActionParser.parseActionPlanJson(plainText)
        assertEquals(plainText, fallbackParsed.reply)
        assertTrue(fallbackParsed.actions.isEmpty())
    }

    @Test
    fun resolveTargetFlat_matchesFormattedUnitNumbersShopsTenantsAndSenderAliases() {
        val flats = listOf(
            FlatUnit(
                id = "f1",
                flatNumber = "101",
                tenantName = "Ramesh Sharma",
                paymentSenderName = "RAMESH KUMAR",
                status = FlatStatus.PENDING.name
            ),
            FlatUnit(
                id = "s1",
                flatNumber = "S-01",
                unitCategory = UnitCategory.COMMERCIAL.name,
                tenantName = "Balaji Medicals",
                paymentSenderName = "BALAJI PHARMA",
                status = FlatStatus.PAID.name
            ),
            FlatUnit(
                id = "v1",
                flatNumber = "302",
                tenantName = "",
                status = FlatStatus.VACANT.name
            )
        )

        assertEquals("f1", AiLedgerActionParser.resolveTargetFlat(flats, "Flat 101", "")?.id)
        assertEquals("f1", AiLedgerActionParser.resolveTargetFlat(flats, "101", "")?.id)
        assertEquals("s1", AiLedgerActionParser.resolveTargetFlat(flats, "Shop S-01", "")?.id)
        assertEquals("s1", AiLedgerActionParser.resolveTargetFlat(flats, "S01", "")?.id)
        assertEquals("f1", AiLedgerActionParser.resolveTargetFlat(flats, "", "Ramesh")?.id)
        assertEquals("s1", AiLedgerActionParser.resolveTargetFlat(flats, "", "BALAJI PHARMA")?.id)
        assertNull(AiLedgerActionParser.resolveTargetFlat(flats, "999", "Unknown Person"))
    }

    @Test
    fun buildSanitizedChatHistory_guaranteesStrictAlternatingUserModelPairs() {
        val messyMessages = listOf(
            AiChatMessage(id = "m0", isUser = false, text = "Orphan model message"),
            AiChatMessage(id = "u1", isUser = true, text = "First question"),
            AiChatMessage(id = "m1", isUser = false, text = "Error happened", isError = true),
            AiChatMessage(id = "u2", isUser = true, text = "Second question"),
            AiChatMessage(id = "m2", isUser = false, text = ""),
            AiChatMessage(id = "u3", isUser = true, text = "Third question"),
            AiChatMessage(id = "m3", isUser = false, text = "Third answer"),
            AiChatMessage(id = "u4", isUser = true, text = "Fourth question"),
            AiChatMessage(id = "m4", isUser = false, text = "Fourth answer"),
            AiChatMessage(id = "u5", isUser = true, text = "Unanswered trailing user message")
        )

        val history = AiLedgerActionParser.buildSanitizedChatHistory(messyMessages, maxPairs = 4)
        assertEquals(4, history.size)
        assertEquals(true to "Third question", history[0])
        assertEquals(false to "Third answer", history[1])
        assertEquals(true to "Fourth question", history[2])
        assertEquals(false to "Fourth answer", history[3])

        // Verify strict alternation starting with user
        history.forEachIndexed { index, (isUser, text) ->
            assertEquals(index % 2 == 0, isUser)
            assertTrue(text.isNotBlank())
        }
    }

    @Test
    fun aiAssistantSheet_supportsAutoApplyToggleQuickPrefillAndActionCardExecution() {
        var autoApply by mutableStateOf(true)
        var executedPair: Pair<String, String>? = null
        var retriedCount = 0

        val pendingAction = AiLedgerAction(
            id = "act_pending",
            type = AiLedgerActionType.ADD_COMMON_CURRENT_BILL,
            summary = "Common Current Bill ₹3,000 (Split • Residential)",
            detail = "Split equally across Residential • Add to Dues • Log Expense",
            amountInr = 3000L,
            status = AiActionExecutionStatus.PENDING
        )
        val appliedAction = AiLedgerAction(
            id = "act_applied",
            type = AiLedgerActionType.ADD_EXPENSE,
            summary = "Log Expense: Motor repair (₹1,200)",
            status = AiActionExecutionStatus.APPLIED,
            resultMessage = "Logged expense 'Motor repair' (₹1,200)"
        )
        val failedAction = AiLedgerAction(
            id = "act_failed",
            type = AiLedgerActionType.COLLECT_RENT_PAYMENT,
            summary = "Record Rent ₹15,000 • 999",
            status = AiActionExecutionStatus.FAILED,
            resultMessage = "Could not find unit '999'"
        )

        var messages by mutableStateOf(
            listOf(
                AiChatMessage(id = "u1", isUser = true, text = "Add bills and expenses"),
                AiChatMessage(
                    id = "m1",
                    isUser = false,
                    text = "I parsed 3 ledger updates.",
                    actions = listOf(pendingAction, appliedAction, failedAction)
                ),
                AiChatMessage(
                    id = "m_err",
                    isUser = false,
                    text = "Network error while contacting Gemini.",
                    isError = true
                )
            )
        )

        composeTestRule.setContent {
            RentLedgerTheme {
                RentLedgerAiAssistantSheet(
                    data = sampleDashboardData(),
                    assistantState = AiAssistantUiState.Idle,
                    messages = messages,
                    onSendPrompt = {},
                    onClearConversation = { messages = emptyList() },
                    onCopyFeedback = {},
                    onDismiss = {},
                    autoApplyActions = autoApply,
                    onToggleAutoApply = { autoApply = it },
                    onExecuteAction = { msgId, actionId -> executedPair = msgId to actionId },
                    onRetryLastPrompt = { retriedCount++ }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Toggle Auto-apply pill
        composeTestRule.onNodeWithTag("ai_auto_apply_toggle").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertFalse(autoApply)

        // Quick chip prefills prompt input
        composeTestRule.onNodeWithTag("ai_quick_prompt_0").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ai_prompt_input").assertTextContains("common current bill", substring = true)

        // Scroll to message m1 containing the action cards
        composeTestRule.onNodeWithTag("ai_messages_list")
            .performScrollToNode(hasTestTag("ai_action_apply_act_pending"))
        composeTestRule.waitForIdle()

        // Pending action card Apply button triggers callback
        composeTestRule.onNodeWithTag("ai_action_apply_act_pending")
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals("m1" to "act_pending", executedPair)

        // Applied action renders success message
        composeTestRule.onNodeWithTag("ai_messages_list")
            .performScrollToNode(hasTestTag("ai_action_card_act_applied"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Logged expense 'Motor repair' (₹1,200)").assertIsDisplayed()

        // Failed action Retry button triggers action callback
        composeTestRule.onNodeWithTag("ai_messages_list")
            .performScrollToNode(hasTestTag("ai_action_retry_act_failed"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ai_action_retry_act_failed")
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals("m1" to "act_failed", executedPair)

        // Error bubble Retry button triggers retryLastPrompt
        composeTestRule.onNodeWithTag("ai_messages_list")
            .performScrollToNode(hasTestTag("ai_retry_button"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ai_retry_button")
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, retriedCount)
    }
}
