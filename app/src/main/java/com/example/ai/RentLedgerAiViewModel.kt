package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import androidx.core.graphics.scale
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ElectricityDiscom
import com.example.data.IndiaElectricityCatalog
import com.example.data.model.ExpenseCategory
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyConfig
import com.example.ui.RentLedgerDashboardData
import com.example.ui.components.formatInr
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "RentLedgerAiViewModel"
private const val MODEL_NAME = "gemini-3.8-flash"
private const val AI_TIMEOUT_MS = 60_000L

sealed interface AiAssistantUiState {
    data object Idle : AiAssistantUiState
    data object Loading : AiAssistantUiState
    data class Streaming(val text: String) : AiAssistantUiState
    data class Success(val text: String) : AiAssistantUiState
    data class Error(val message: String) : AiAssistantUiState
}

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val isError: Boolean = false,
    val actions: List<AiLedgerAction> = emptyList()
)

data class ExtractedReceiptData(
    val title: String,
    val vendorName: String,
    val amountInr: Long,
    val category: ExpenseCategory,
    val paymentMode: String,
    val tagLabel: String,
    val summaryNote: String
)

sealed interface ReceiptScanUiState {
    data object Idle : ReceiptScanUiState
    data object Scanning : ReceiptScanUiState
    data class Success(val result: ExtractedReceiptData) : ReceiptScanUiState
    data class Error(val message: String) : ReceiptScanUiState
}

data class ExtractedElectricityBillData(
    val billAmountInr: Long,
    val unitsConsumed: Long,
    val prevReading: Long,
    val currReading: Long,
    val consumerNumber: String,
    val boardName: String,
    val summaryNote: String
)

sealed interface ElectricityBillScanUiState {
    data object Idle : ElectricityBillScanUiState
    data object Scanning : ElectricityBillScanUiState
    data class Success(val result: ExtractedElectricityBillData) : ElectricityBillScanUiState
    data class Error(val message: String) : ElectricityBillScanUiState
}

class RentLedgerAiViewModel : ViewModel() {

    private val receiptSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short, clear expense title such as BESCOM Electricity Bill or Water Tank Motor Repair"),
            "vendorName" to Schema.string(description = "Merchant, utility provider, staff member, or contractor name on the receipt"),
            "amountInr" to Schema.integer(description = "Total paid amount in whole Indian Rupees (INR), 0 if unreadable"),
            "category" to Schema.enumeration(
                values = listOf("UTILITIES", "MAINTENANCE", "STAFF", "MISCELLANEOUS"),
                description = "Best matching property expense category"
            ),
            "paymentMode" to Schema.enumeration(
                values = listOf("UPI (HDFC)", "Cash", "Bank Transfer (IMPS)", "NEFT (Corporate A/C)"),
                description = "Detected or most likely payment mode"
            ),
            "tagLabel" to Schema.string(description = "Short invoice, meter, or building wing reference tag if visible"),
            "summaryNote" to Schema.string(description = "Brief 1-sentence summary of what was detected on the receipt")
        ),
        optionalProperties = listOf("tagLabel", "summaryNote")
    )

    private val receiptScannerModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = receiptSchema
                temperature = 0.1f
            },
            systemInstruction = content {
                text(
                    "You are an Indian apartment property accounting assistant. " +
                        "Extract structured expense details from receipts, invoices, or payment vouchers accurately. " +
                        "Never invent amounts that are not visible; return 0 if the total is unreadable."
                )
            }
        )
    }

    private val ledgerActionItemSchema = Schema.obj(
        properties = mapOf(
            "actionType" to Schema.enumeration(
                values = listOf(
                    "ADD_COMMON_CURRENT_BILL",
                    "ADD_EXPENSE",
                    "COLLECT_RENT_PAYMENT",
                    "UPDATE_FLAT_METER",
                    "ADD_OR_UPDATE_UNIT",
                    "ADD_MAINTENANCE_REQUEST",
                    "GENERATE_CYCLE_BILLS",
                    "UPDATE_PROPERTY_SETTINGS"
                ),
                description = "The exact ledger operation to perform."
            ),
            "summary" to Schema.string(description = "Short 1-line summary of the ledger update, e.g. 'Common Current Bill ₹4,500 (Split • Residential)'"),
            "amountInr" to Schema.integer(description = "Whole INR amount for common current bill, expense, rent payment, or repair estimate"),
            "title" to Schema.string(description = "Title for expense or maintenance repair ticket"),
            "vendorName" to Schema.string(description = "Vendor, contractor, or utility board name"),
            "expenseCategory" to Schema.enumeration(
                values = listOf("UTILITIES", "MAINTENANCE", "STAFF", "MISCELLANEOUS"),
                description = "Category for ADD_EXPENSE"
            ),
            "paymentMode" to Schema.string(description = "Payment mode such as UPI, GPay, PhonePe, Cash, IMPS, Bank Transfer"),
            "tagLabel" to Schema.string(description = "Optional short reference tag for expense"),
            "flatNumber" to Schema.string(description = "Unit/Flat/Shop number matching ledger, e.g. '101' or 'S-01'"),
            "tenantName" to Schema.string(description = "Tenant name for matching or adding a unit"),
            "tenantPhone" to Schema.string(description = "Tenant phone number when adding/updating a unit"),
            "unitCategory" to Schema.enumeration(
                values = listOf("RESIDENTIAL", "COMMERCIAL"),
                description = "RESIDENTIAL for flats/apartments, COMMERCIAL for shops/offices"
            ),
            "unitSubtitle" to Schema.string(description = "Unit description like '2BHK East' or 'Ground Floor Shop'"),
            "monthlyRent" to Schema.integer(description = "Monthly rent in INR for ADD_OR_UPDATE_UNIT"),
            "depositHeld" to Schema.integer(description = "Security deposit in INR for ADD_OR_UPDATE_UNIT"),
            "pendingAmount" to Schema.integer(description = "Opening pending dues in INR if explicitly mentioned"),
            "uscNumber" to Schema.string(description = "Electricity consumer / USC number"),
            "tenantUpiId" to Schema.string(description = "Tenant UPI ID like name@okhdfcbank"),
            "paymentSenderName" to Schema.string(description = "Notification sender name alias(es) for UPI auto-sync"),
            "rentDueDay" to Schema.integer(description = "Day of month rent is due (1-31)"),
            "prevMeterReading" to Schema.integer(description = "Previous electricity meter reading for UPDATE_FLAT_METER"),
            "currMeterReading" to Schema.integer(description = "Current electricity meter reading for UPDATE_FLAT_METER"),
            "waterBillAmount" to Schema.integer(description = "Water bill amount in INR"),
            "splitEqually" to Schema.boolean(description = "For ADD_COMMON_CURRENT_BILL: true to split total equally across units, false for fixed per-unit amount"),
            "targetScope" to Schema.enumeration(
                values = listOf("ALL", "RESIDENTIAL", "COMMERCIAL"),
                description = "For ADD_COMMON_CURRENT_BILL: ALL occupied units, RESIDENTIAL flats only, or COMMERCIAL shops only"
            ),
            "addToPending" to Schema.boolean(description = "Whether to add the bill amount to tenant pending dues (default true)"),
            "alsoLogExpense" to Schema.boolean(description = "For ADD_COMMON_CURRENT_BILL: whether to also record property utility expense (default true)"),
            "commonMeterConsumerNo" to Schema.string(description = "Common meter USC/consumer number if given"),
            "maintenanceCategory" to Schema.enumeration(
                values = listOf("PLUMBING", "ELECTRICAL", "APPLIANCE", "CARPENTRY", "GENERAL"),
                description = "Category for ADD_MAINTENANCE_REQUEST"
            ),
            "maintenancePriority" to Schema.enumeration(
                values = listOf("LOW", "MEDIUM", "HIGH", "URGENT"),
                description = "Priority for ADD_MAINTENANCE_REQUEST"
            ),
            "description" to Schema.string(description = "Details for maintenance ticket"),
            "cycleMonth" to Schema.string(description = "Billing cycle label like 'Dec 2026' for GENERATE_CYCLE_BILLS"),
            "propertyName" to Schema.string(description = "Property name for UPDATE_PROPERTY_SETTINGS"),
            "monthlyBudget" to Schema.integer(description = "Monthly expense budget in INR for UPDATE_PROPERTY_SETTINGS"),
            "rentTarget" to Schema.integer(description = "Monthly rent collection target in INR for UPDATE_PROPERTY_SETTINGS"),
            "upiId" to Schema.string(description = "Owner UPI ID for UPDATE_PROPERTY_SETTINGS"),
            "unitAlertThreshold" to Schema.integer(description = "High electricity unit threshold (kWh)")
        ),
        optionalProperties = listOf(
            "summary", "amountInr", "title", "vendorName", "expenseCategory", "paymentMode",
            "tagLabel", "flatNumber", "tenantName", "tenantPhone", "unitCategory", "unitSubtitle",
            "monthlyRent", "depositHeld", "pendingAmount", "uscNumber", "tenantUpiId",
            "paymentSenderName", "rentDueDay", "prevMeterReading", "currMeterReading",
            "waterBillAmount", "splitEqually", "targetScope", "addToPending", "alsoLogExpense",
            "commonMeterConsumerNo", "maintenanceCategory", "maintenancePriority", "description",
            "cycleMonth", "propertyName", "monthlyBudget", "rentTarget", "upiId", "unitAlertThreshold"
        )
    )

    private val assistantActionSchema = Schema.obj(
        properties = mapOf(
            "reply" to Schema.string(
                description = "Clear, concise natural-language reply to the property owner in INR (₹). If actions are included, summarize what is being updated in the ledger."
            ),
            "actions" to Schema.array(
                items = ledgerActionItemSchema,
                description = "List of concrete ledger write actions requested by the owner. Leave empty [] if the user is only asking a question, summary, or message draft."
            )
        ),
        optionalProperties = listOf("actions")
    )

    private val assistantActionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = assistantActionSchema
                temperature = 0.2f
            },
            systemInstruction = content {
                text(
                    "You are RentLedger AI, an action-capable property accounting assistant for apartment and commercial shop owners in India. " +
                        "You have full access to the live property ledger provided in context and can BOTH answer questions AND execute ledger actions by returning structured objects in `actions`. " +
                        "Rules:\n" +
                        "1. Only populate `actions` when the user asks to add, record, log, update, split, collect, or generate something in the ledger (common current bills, expenses, rent payments, flat/shop electricity meter readings, adding/updating tenants or flats/shops, maintenance tickets, billing cycles, or property settings).\n" +
                        "2. For pure questions, summaries, analysis, or WhatsApp notice drafts, return `actions: []` and put the complete helpful response in `reply`.\n" +
                        "3. Always match existing flatNumber / tenantName values from the Live Property Ledger Context when updating a flat, meter, or recording rent.\n" +
                        "4. For common current bills: if user says 'residential only' or 'flats only', set targetScope='RESIDENTIAL'; if 'commercial' or 'shops only', set targetScope='COMMERCIAL'; otherwise 'ALL'. Default splitEqually=true, addToPending=true, alsoLogExpense=true unless the user says otherwise.\n" +
                        "5. Support multiple actions in one prompt (e.g. adding both a common current bill and an expense in one message).\n" +
                        "6. Never fabricate numbers not present in the user prompt or live ledger context. Format money with ₹ in `reply`."
                )
            }
        )
    }

    private val noticeDraftModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.4f
            },
            systemInstruction = content {
                text(
                    "You are RentLedger AI, a concise, practical assistant for apartment and rental property owners in India. " +
                        "Use Indian Rupee (INR / ₹) formatting, reference only the real ledger numbers provided in the prompt context, " +
                        "and output clean WhatsApp-ready messages without markdown wrappers."
                )
            }
        )
    }

    private val electricityBillSchema = Schema.obj(
        properties = mapOf(
            "billAmountInr" to Schema.integer(description = "Total electricity bill payable amount in whole Indian Rupees (INR), 0 if unreadable"),
            "unitsConsumed" to Schema.integer(description = "Total electricity units (kWh) billed, 0 if not visible"),
            "prevReading" to Schema.integer(description = "Previous meter reading number if visible, else 0"),
            "currReading" to Schema.integer(description = "Present / current meter reading number if visible, else 0"),
            "consumerNumber" to Schema.string(description = "Consumer No, CA Number, USC Number, Account ID, RR No, K Number, or IVRS No printed on the bill"),
            "boardName" to Schema.string(description = "Indian electricity board or DISCOM name printed on the bill (e.g. BESCOM, MSEDCL, TGSPDCL, TANGEDCO, BSES, UPPCL)"),
            "summaryNote" to Schema.string(description = "Brief 1-sentence summary of the extracted electricity bill")
        ),
        optionalProperties = listOf("unitsConsumed", "prevReading", "currReading", "consumerNumber", "boardName", "summaryNote")
    )

    private val electricityBillScannerModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = electricityBillSchema
                temperature = 0.1f
            },
            systemInstruction = content {
                text(
                    "You are an Indian electricity bill extraction assistant supporting all 28 Indian States and 8 Union Territories. " +
                        "Extract exact payable amount in INR, consumer/CA/USC/K/RR number, units consumed, and meter readings from paper bills, SMS screenshots, or UPI/BBPS bill previews. " +
                        "Never fabricate numbers; return 0 or empty string for fields not visible in the image."
                )
            }
        )
    }

    private val _assistantState = MutableStateFlow<AiAssistantUiState>(AiAssistantUiState.Idle)
    val assistantState: StateFlow<AiAssistantUiState> = _assistantState.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<AiChatMessage>> = _chatMessages.asStateFlow()

    private val _receiptScanState = MutableStateFlow<ReceiptScanUiState>(ReceiptScanUiState.Idle)
    val receiptScanState: StateFlow<ReceiptScanUiState> = _receiptScanState.asStateFlow()

    private val _electricityBillScanState = MutableStateFlow<ElectricityBillScanUiState>(ElectricityBillScanUiState.Idle)
    val electricityBillScanState: StateFlow<ElectricityBillScanUiState> = _electricityBillScanState.asStateFlow()

    private var assistantJob: Job? = null
    private var scanJob: Job? = null
    private var electricityScanJob: Job? = null
    private var lastSubmittedPrompt: String = ""

    fun scanReceiptBitmap(bitmap: Bitmap) {
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            _receiptScanState.value = ReceiptScanUiState.Scanning
            try {
                val boundedBitmap = downscaleBitmapForAi(bitmap, maxDim = 1280)
                val response = withTimeout(AI_TIMEOUT_MS) {
                    receiptScannerModel.generateContent(
                        content {
                            image(boundedBitmap)
                            text(
                                "Extract the expense title, vendor/payee name, total amount in INR, " +
                                    "category (UTILITIES, MAINTENANCE, STAFF, or MISCELLANEOUS), payment mode, " +
                                    "and an optional invoice/reference tag from this receipt."
                            )
                        }
                    )
                }
                val jsonString = response.text
                if (jsonString.isNullOrBlank()) {
                    _receiptScanState.value = ReceiptScanUiState.Error(
                        "Gemini returned an empty response while scanning this receipt."
                    )
                    return@launch
                }

                val json = JSONObject(jsonString)
                val title = json.optString("title", "").trim().ifBlank { "Scanned Receipt Expense" }
                val vendorName = json.optString("vendorName", "").trim()
                val amountInr = json.optLong("amountInr", 0L).coerceAtLeast(0L)
                val categoryRaw = json.optString("category", "MISCELLANEOUS")
                val category = ExpenseCategory.fromRaw(categoryRaw)
                val paymentModeRaw = json.optString("paymentMode", "UPI (HDFC)")
                val validModes = listOf("UPI (HDFC)", "Cash", "Bank Transfer (IMPS)", "NEFT (Corporate A/C)")
                val paymentMode = validModes.firstOrNull { it.equals(paymentModeRaw, ignoreCase = true) }
                    ?: "UPI (HDFC)"
                val tagLabel = json.optString("tagLabel", "").trim()
                val summaryNote = json.optString("summaryNote", "").trim()
                    .ifBlank { "Fields extracted from receipt image via Gemini." }

                _receiptScanState.value = ReceiptScanUiState.Success(
                    ExtractedReceiptData(
                        title = title,
                        vendorName = vendorName,
                        amountInr = amountInr,
                        category = category,
                        paymentMode = paymentMode,
                        tagLabel = tagLabel,
                        summaryNote = summaryNote
                    )
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Receipt scan timed out", e)
                _receiptScanState.value = ReceiptScanUiState.Error(
                    "Receipt scan timed out after 60 seconds. Please check connectivity and retry."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Receipt scan failed", e)
                _receiptScanState.value = ReceiptScanUiState.Error(
                    formatAiErrorMessage(e, "Failed to analyze receipt with Gemini.")
                )
            }
        }
    }

    fun clearReceiptScanState() {
        scanJob?.cancel()
        _receiptScanState.value = ReceiptScanUiState.Idle
    }

    fun scanElectricityBillBitmap(bitmap: Bitmap, discom: ElectricityDiscom) {
        electricityScanJob?.cancel()
        electricityScanJob = viewModelScope.launch {
            _electricityBillScanState.value = ElectricityBillScanUiState.Scanning
            try {
                val boundedBitmap = downscaleBitmapForAi(bitmap, maxDim = 1280)
                val response = withTimeout(AI_TIMEOUT_MS) {
                    electricityBillScannerModel.generateContent(
                        content {
                            image(boundedBitmap)
                            text(
                                "Extract the payable electricity bill amount (INR), units consumed (kWh), " +
                                    "previous reading, present reading, ${discom.consumerIdLabel} / consumer number, " +
                                    "and electricity board name from this Indian electricity bill image " +
                                    "(expected board: ${discom.shortName}, ${discom.stateName})."
                            )
                        }
                    )
                }
                val jsonString = response.text
                if (jsonString.isNullOrBlank()) {
                    _electricityBillScanState.value = ElectricityBillScanUiState.Error(
                        "Could not read bill details from this image. Try a clearer photo or enter meter readings."
                    )
                    return@launch
                }

                val json = JSONObject(jsonString)
                val amount = json.optLong("billAmountInr", 0L).coerceAtLeast(0L)
                val units = json.optLong("unitsConsumed", 0L).coerceAtLeast(0L)
                val prev = json.optLong("prevReading", 0L).coerceAtLeast(0L)
                val curr = json.optLong("currReading", 0L).coerceAtLeast(0L)
                val consumerNo = json.optString("consumerNumber", "").trim().take(40)
                val board = json.optString("boardName", "").trim().ifBlank { discom.shortName }
                val note = json.optString("summaryNote", "").trim()
                    .ifBlank { "Extracted electricity bill details for $board." }

                _electricityBillScanState.value = ElectricityBillScanUiState.Success(
                    ExtractedElectricityBillData(
                        billAmountInr = amount,
                        unitsConsumed = units,
                        prevReading = prev,
                        currReading = curr,
                        consumerNumber = consumerNo,
                        boardName = board,
                        summaryNote = note
                    )
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Electricity bill scan timed out", e)
                _electricityBillScanState.value = ElectricityBillScanUiState.Error(
                    "Bill scan timed out. Please retry or use the in-app meter tariff calculator."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Electricity bill scan failed", e)
                _electricityBillScanState.value = ElectricityBillScanUiState.Error(
                    formatAiErrorMessage(e, "Failed to scan electricity bill image.")
                )
            }
        }
    }

    fun clearElectricityBillScanState() {
        electricityScanJob?.cancel()
        _electricityBillScanState.value = ElectricityBillScanUiState.Idle
    }

    fun askAssistant(
        userPrompt: String,
        dashboardData: RentLedgerDashboardData,
        autoApplyActions: Boolean = true,
        executeAction: (suspend (AiLedgerAction, RentLedgerDashboardData) -> Result<String>)? = null
    ) {
        val trimmed = userPrompt.trim()
        if (trimmed.isEmpty()) return
        lastSubmittedPrompt = trimmed

        assistantJob?.cancel()
        val now = System.currentTimeMillis()
        val userMsgId = "u_$now"
        val modelMsgId = "m_${now + 1}"

        // Build strictly alternating user->model history BEFORE appending the new turn
        val sanitizedHistory = AiLedgerActionParser.buildSanitizedChatHistory(_chatMessages.value, maxPairs = 4)

        val currentNonErrorTrail = _chatMessages.value.dropLastWhile { it.isError }
        _chatMessages.value = currentNonErrorTrail + listOf(
            AiChatMessage(id = userMsgId, isUser = true, text = trimmed),
            AiChatMessage(id = modelMsgId, isUser = false, text = "")
        )

        val contextBlock = buildLedgerContext(dashboardData)
        val fullPrompt = buildString {
            appendLine("Live Property Ledger Context:")
            appendLine(contextBlock)
            appendLine()
            appendLine("Owner Request:")
            appendLine(trimmed)
        }

        assistantJob = viewModelScope.launch {
            _assistantState.value = AiAssistantUiState.Loading
            try {
                val response = withTimeout(AI_TIMEOUT_MS) {
                    if (sanitizedHistory.isEmpty()) {
                        assistantActionModel.generateContent(fullPrompt)
                    } else {
                        val historyContents = sanitizedHistory.map { (isUser, msgText) ->
                            content(if (isUser) "user" else "model") { text(msgText) }
                        }
                        val chat = assistantActionModel.startChat(history = historyContents)
                        chat.sendMessage(fullPrompt)
                    }
                }

                val rawText = response.text.orEmpty().trim()
                if (rawText.isEmpty()) {
                    val emptyMsg = "Gemini returned an empty response. Please try again."
                    _assistantState.value = AiAssistantUiState.Error(emptyMsg)
                    updateModelMessage(modelMsgId, emptyMsg, isError = true)
                    return@launch
                }

                val parsed = AiLedgerActionParser.parseActionPlanJson(rawText, idPrefix = "act_$now")
                val replyText = parsed.reply.ifBlank { "Done." }
                val actions = parsed.actions

                updateModelMessage(modelMsgId, replyText, isError = false, actions = actions)

                if (actions.isNotEmpty() && autoApplyActions && executeAction != null) {
                    actions.forEach { action ->
                        runSingleLedgerAction(
                            messageId = modelMsgId,
                            action = action,
                            dashboardData = dashboardData,
                            executeAction = executeAction
                        )
                    }
                }
                _assistantState.value = AiAssistantUiState.Success(replyText)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI assistant request timed out", e)
                val timeoutMsg = "Request timed out after 60 seconds. Please check connectivity and tap Retry."
                _assistantState.value = AiAssistantUiState.Error(timeoutMsg)
                updateModelMessage(modelMsgId, timeoutMsg, isError = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Firebase AI assistant failed", e)
                val errMsg = formatAiErrorMessage(e, "Failed to get response from Gemini.")
                _assistantState.value = AiAssistantUiState.Error(errMsg)
                updateModelMessage(modelMsgId, errMsg, isError = true)
            }
        }
    }

    fun executePendingAction(
        messageId: String,
        actionId: String,
        dashboardData: RentLedgerDashboardData,
        executeAction: suspend (AiLedgerAction, RentLedgerDashboardData) -> Result<String>
    ) {
        val targetAction = _chatMessages.value
            .firstOrNull { it.id == messageId }
            ?.actions
            ?.firstOrNull { it.id == actionId }
            ?: return
        if (targetAction.status == AiActionExecutionStatus.EXECUTING ||
            targetAction.status == AiActionExecutionStatus.APPLIED
        ) {
            return
        }
        viewModelScope.launch {
            runSingleLedgerAction(
                messageId = messageId,
                action = targetAction,
                dashboardData = dashboardData,
                executeAction = executeAction
            )
        }
    }

    fun retryLastPrompt(
        dashboardData: RentLedgerDashboardData,
        autoApplyActions: Boolean = true,
        executeAction: (suspend (AiLedgerAction, RentLedgerDashboardData) -> Result<String>)? = null
    ) {
        val prompt = lastSubmittedPrompt.ifBlank {
            _chatMessages.value.lastOrNull { it.isUser }?.text.orEmpty()
        }
        if (prompt.isNotBlank()) {
            // Remove the failed assistant error bubble and duplicate user bubble before retrying cleanly
            val trimmedList = _chatMessages.value.toMutableList()
            if (trimmedList.lastOrNull()?.isError == true) {
                trimmedList.removeAt(trimmedList.lastIndex)
            }
            if (trimmedList.lastOrNull()?.isUser == true && trimmedList.lastOrNull()?.text == prompt) {
                trimmedList.removeAt(trimmedList.lastIndex)
            }
            _chatMessages.value = trimmedList
            askAssistant(
                userPrompt = prompt,
                dashboardData = dashboardData,
                autoApplyActions = autoApplyActions,
                executeAction = executeAction
            )
        }
    }

    private suspend fun runSingleLedgerAction(
        messageId: String,
        action: AiLedgerAction,
        dashboardData: RentLedgerDashboardData,
        executeAction: suspend (AiLedgerAction, RentLedgerDashboardData) -> Result<String>
    ) {
        updateActionStatus(messageId, action.id, AiActionExecutionStatus.EXECUTING, "Applying to ledger...")
        val result = try {
            executeAction(action, dashboardData)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
        result.onSuccess { confirmation ->
            updateActionStatus(messageId, action.id, AiActionExecutionStatus.APPLIED, confirmation)
        }.onFailure { err ->
            updateActionStatus(
                messageId,
                action.id,
                AiActionExecutionStatus.FAILED,
                err.localizedMessage?.takeIf { it.isNotBlank() } ?: "Could not apply update to ledger"
            )
        }
    }

    fun draftTenantNotice(flat: FlatUnit, property: PropertyConfig, tone: String = "polite") {
        val displayPrompt = "Draft $tone WhatsApp rent notice for ${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber} (${flat.tenantName.ifBlank { "Tenant" }})"
        val modelPrompt = buildString {
            appendLine("Draft a ready-to-send WhatsApp rent & utility reminder message in a $tone tone.")
            appendLine("Property: ${property.name} (${property.address})")
            appendLine("Cycle Month: ${property.cycleMonth}")
            appendLine("Unit: ${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber} (${flat.unitSubtitle})")
            appendLine("Tenant Name: ${flat.tenantName.ifBlank { "Resident" }}")
            appendLine("Monthly Rent: ${formatInr(flat.monthlyRent)}")
            appendLine("Electricity Bill: ${formatInr(flat.electricityBillAmount)} (${flat.unitsConsumed} units, USC ${flat.uscNumber.ifBlank { "N/A" }})")
            if (flat.commonElectricityAmount > 0L) {
                appendLine("Common Current Bill: ${formatInr(flat.commonElectricityAmount)}")
            }
            appendLine("Water Bill: ${formatInr(flat.waterBillAmount)}")
            appendLine("Current Balance Due: ${formatInr(flat.pendingAmount)}")
            appendLine("Total Cycle Bill: ${formatInr(flat.totalPayableBill)}")
            if (flat.nextDueLabel.isNotBlank()) appendLine("Due Schedule: ${flat.nextDueLabel}")
            if (property.upiId.isNotBlank()) appendLine("Owner UPI ID: ${property.upiId}")
            appendLine()
            appendLine("Output ONLY the message text ready to send on WhatsApp (no meta-commentary or markdown wrappers).")
        }
        streamNoticeDraftTurn(displayPrompt = displayPrompt, modelPrompt = modelPrompt)
    }

    fun clearAssistantConversation() {
        assistantJob?.cancel()
        lastSubmittedPrompt = ""
        _chatMessages.value = emptyList()
        _assistantState.value = AiAssistantUiState.Idle
    }

    private fun streamNoticeDraftTurn(displayPrompt: String, modelPrompt: String) {
        assistantJob?.cancel()
        val now = System.currentTimeMillis()
        val userMsgId = "u_$now"
        val modelMsgId = "m_${now + 1}"
        val priorHistory = _chatMessages.value.dropLastWhile { it.isError }

        _chatMessages.value = priorHistory + listOf(
            AiChatMessage(id = userMsgId, isUser = true, text = displayPrompt),
            AiChatMessage(id = modelMsgId, isUser = false, text = "")
        )

        assistantJob = viewModelScope.launch {
            _assistantState.value = AiAssistantUiState.Loading
            val accumulated = StringBuilder()
            try {
                withTimeout(AI_TIMEOUT_MS) {
                    noticeDraftModel.generateContentStream(modelPrompt).collect { chunk ->
                        val chunkText = chunk.text.orEmpty()
                        if (chunkText.isNotEmpty()) {
                            accumulated.append(chunkText)
                            val currentText = accumulated.toString()
                            _assistantState.value = AiAssistantUiState.Streaming(currentText)
                            updateModelMessage(modelMsgId, currentText, isError = false)
                        }
                    }
                }

                val finalText = accumulated.toString().trim()
                if (finalText.isNotEmpty()) {
                    _assistantState.value = AiAssistantUiState.Success(finalText)
                    updateModelMessage(modelMsgId, finalText, isError = false)
                } else {
                    val emptyMsg = "Gemini returned an empty response."
                    _assistantState.value = AiAssistantUiState.Error(emptyMsg)
                    updateModelMessage(modelMsgId, emptyMsg, isError = true)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Streaming generation timed out", e)
                val timeoutMsg = "Request timed out after 60 seconds. Please try again."
                _assistantState.value = AiAssistantUiState.Error(timeoutMsg)
                updateModelMessage(modelMsgId, timeoutMsg, isError = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Firebase AI notice draft failed", e)
                val errMsg = formatAiErrorMessage(e, "Failed to draft notice with Gemini.")
                _assistantState.value = AiAssistantUiState.Error(errMsg)
                updateModelMessage(modelMsgId, errMsg, isError = true)
            }
        }
    }

    private fun updateModelMessage(
        messageId: String,
        text: String,
        isError: Boolean,
        actions: List<AiLedgerAction>? = null
    ) {
        _chatMessages.value = _chatMessages.value.map { msg ->
            if (msg.id == messageId) {
                msg.copy(
                    text = text,
                    isError = isError,
                    actions = actions ?: msg.actions
                )
            } else msg
        }
    }

    private fun updateActionStatus(
        messageId: String,
        actionId: String,
        status: AiActionExecutionStatus,
        resultMessage: String
    ) {
        _chatMessages.value = _chatMessages.value.map { msg ->
            if (msg.id == messageId) {
                msg.copy(
                    actions = msg.actions.map { act ->
                        if (act.id == actionId) {
                            act.copy(status = status, resultMessage = resultMessage)
                        } else act
                    }
                )
            } else msg
        }
    }

    private fun buildLedgerContext(data: RentLedgerDashboardData): String = buildString {
        val prop = data.activeProperty
        val discom = IndiaElectricityCatalog.resolveForProperty(prop)
        appendLine("Property: ${prop.name} (${prop.subTitle}) | Address: ${prop.address.ifBlank { "Not set" }} | Cycle: ${if (data.showAllCycles) "All Cycles" else prop.cycleMonth}")
        appendLine("Electricity Board: ${discom.shortName} (${discom.stateName}) | Common Current Total: ${formatInr(prop.commonCurrentBillTotal)} (${prop.commonBillScopeEnum.label}) | Owner UPI: ${prop.upiId.ifBlank { "Not set" }}")
        appendLine("Units Summary: ${data.occupiedCount} occupied (${data.residentialOccupiedCount} residential flats, ${data.commercialOccupiedCount} commercial shops), ${data.vacantCount} vacant")
        appendLine("Total Expected (Flats + Shops): ${formatInr(data.totalExpectedAmount)} (Residential ${formatInr(data.residentialExpectedAmount)} + Commercial ${formatInr(data.commercialExpectedAmount)})")
        appendLine("Rent Collected: ${formatInr(data.totalCollected)} (${data.paidFlatsCount} paid units) | Pending Dues: ${formatInr(data.pendingRentTotal)} (${data.pendingFlatsCount} units)")
        appendLine("Total Expenses: ${formatInr(data.totalExpenses)} (${data.expenseCount} entries) | Net Balance: ${formatInr(data.netBalance)} (${data.netMarginPercent}% margin)")
        appendLine("Monthly Budget: ${if (prop.monthlyBudget > 0L) formatInr(prop.monthlyBudget) else "Not configured"} (${data.budgetStatusLabel})")
        appendLine("Expense Breakdown -> Utilities: ${formatInr(data.utilitiesTotal)}, Maintenance: ${formatInr(data.maintenanceTotal)}, Staff: ${formatInr(data.staffTotal)}, Misc: ${formatInr(data.miscTotal)}")

        if (data.flats.isNotEmpty()) {
            appendLine("All Units (${data.flats.size}):")
            data.flats.take(30).forEach { f ->
                val prefix = f.unitCategoryEnum.unitPrefix
                val tenantDesc = if (f.flatStatusEnum == FlatStatus.VACANT) "VACANT" else f.tenantName.ifBlank { "Tenant" }
                appendLine(
                    "- $prefix ${f.flatNumber} [${f.unitCategoryEnum.name}/${f.status}] ($tenantDesc): " +
                        "Rent ${formatInr(f.monthlyRent)}, Elec ${formatInr(f.electricityBillAmount)} (${f.prevMeterReading}->${f.currMeterReading}=${f.unitsConsumed}U), " +
                        "CommonElec ${formatInr(f.commonElectricityAmount)}, Water ${formatInr(f.waterBillAmount)}, Pending ${formatInr(f.pendingAmount)}"
                )
            }
        } else {
            appendLine("All Units: None added yet")
        }

        if (data.expenses.isNotEmpty()) {
            appendLine("Recent Expenses (${data.expenses.size}):")
            data.expenses.take(8).forEach { e ->
                appendLine("- ${e.title} (${e.categoryEnum.label}): ${formatInr(e.amount)} via ${e.paymentMode} on ${e.dateLabel}")
            }
        }

        val activeRepairs = data.maintenanceRequests.filter { !it.isResolved }
        if (activeRepairs.isNotEmpty()) {
            appendLine("Active Maintenance Tickets (${activeRepairs.size}):")
            activeRepairs.take(8).forEach { r ->
                appendLine("- [${r.categoryEnum.label}/${r.priorityEnum.label}] ${r.title} (${r.unitLabel}) - Status: ${r.statusEnum.label}, Est: ${formatInr(r.estimatedCost)}")
            }
        } else {
            appendLine("Active Maintenance Tickets: 0 (${data.resolvedMaintenanceCount} resolved)")
        }
    }

    private fun downscaleBitmapForAi(source: Bitmap, maxDim: Int): Bitmap {
        val largest = max(source.width, source.height)
        if (largest <= maxDim) return source
        val scale = maxDim.toFloat() / largest.toFloat()
        val targetW = (source.width * scale).roundToInt().coerceAtLeast(1)
        val targetH = (source.height * scale).roundToInt().coerceAtLeast(1)
        return source.scale(targetW, targetH)
    }

    companion object {
        internal fun formatAiErrorMessage(error: Throwable, fallback: String): String {
            val raw = generateSequence(error) { it.cause }
                .mapNotNull { it.message }
                .joinToString(" | ")
            val lower = raw.lowercase()
            return when {
                lower.contains("403") || lower.contains("app check") || lower.contains("attestation") ->
                    "AI verification error (HTTP 403 / App Check). Please reopen the app and try again."
                lower.contains("429") || lower.contains("resource_exhausted") || lower.contains("quota") ->
                    "AI service is temporarily busy (quota limit). Please wait a few seconds and tap Retry."
                lower.contains("unable to resolve host") || lower.contains("network") || lower.contains("timeout") ->
                    "Network issue reaching Gemini AI. Check your internet connection and tap Retry."
                else -> error.localizedMessage?.takeIf { it.isNotBlank() } ?: fallback
            }
        }
    }
}
