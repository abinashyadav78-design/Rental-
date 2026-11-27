package com.example.ai

import com.example.data.model.CommonBillTargetScope
import com.example.data.model.ExpenseCategory
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.data.model.MaintenanceCategory
import com.example.data.model.MaintenancePriority
import com.example.data.model.UnitCategory
import com.example.ui.components.formatInr
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

enum class AiLedgerActionType(val label: String) {
    ADD_COMMON_CURRENT_BILL("Common Current Bill"),
    ADD_EXPENSE("Expense Entry"),
    COLLECT_RENT_PAYMENT("Rent Received"),
    UPDATE_FLAT_METER("Electricity Meter"),
    ADD_OR_UPDATE_UNIT("Tenant / Unit"),
    ADD_MAINTENANCE_REQUEST("Maintenance Ticket"),
    GENERATE_CYCLE_BILLS("Billing Cycle"),
    UPDATE_PROPERTY_SETTINGS("Property Settings");

    companion object {
        fun fromRaw(raw: String?): AiLedgerActionType? =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
    }
}

enum class AiActionExecutionStatus {
    PENDING,
    EXECUTING,
    APPLIED,
    FAILED
}

data class AiLedgerAction(
    val id: String,
    val type: AiLedgerActionType,
    val summary: String,
    val detail: String = "",
    val amountInr: Long = 0L,
    val title: String = "",
    val vendorName: String = "",
    val expenseCategory: ExpenseCategory = ExpenseCategory.MISCELLANEOUS,
    val paymentMode: String = "UPI",
    val tagLabel: String = "",
    val flatNumber: String = "",
    val tenantName: String = "",
    val tenantPhone: String = "",
    val unitCategory: UnitCategory = UnitCategory.RESIDENTIAL,
    val unitSubtitle: String = "",
    val monthlyRent: Long = 0L,
    val depositHeld: Long = 0L,
    val pendingAmount: Long = 0L,
    val uscNumber: String = "",
    val tenantUpiId: String = "",
    val paymentSenderName: String = "",
    val rentDueDay: Int = 1,
    val prevMeterReading: Long? = null,
    val currMeterReading: Long? = null,
    val waterBillAmount: Long? = null,
    val splitEqually: Boolean = true,
    val targetScope: CommonBillTargetScope = CommonBillTargetScope.ALL,
    val addToPending: Boolean = true,
    val alsoLogExpense: Boolean = true,
    val commonMeterConsumerNo: String = "",
    val maintenanceCategory: MaintenanceCategory = MaintenanceCategory.GENERAL,
    val maintenancePriority: MaintenancePriority = MaintenancePriority.MEDIUM,
    val description: String = "",
    val cycleMonth: String = "",
    val propertyName: String = "",
    val monthlyBudget: Long? = null,
    val rentTarget: Long? = null,
    val upiId: String = "",
    val unitAlertThreshold: Long? = null,
    val status: AiActionExecutionStatus = AiActionExecutionStatus.PENDING,
    val resultMessage: String = ""
)

data class ParsedAiActionResponse(
    val reply: String,
    val actions: List<AiLedgerAction>
)

object AiLedgerActionParser {

    fun parseActionPlanJson(rawJson: String, idPrefix: String = "act_${System.currentTimeMillis()}"): ParsedAiActionResponse {
        val cleaned = rawJson.trim()
        if (cleaned.isBlank()) {
            return ParsedAiActionResponse(reply = "", actions = emptyList())
        }
        val root = try {
            JSONObject(cleaned)
        } catch (_: Exception) {
            // If model returned plain text instead of JSON, preserve it cleanly as reply
            return ParsedAiActionResponse(reply = cleaned, actions = emptyList())
        }

        val reply = root.optString("reply", "").trim()
        val actionsArray: JSONArray? = root.optJSONArray("actions")
        val parsedActions = buildList {
            if (actionsArray != null) {
                for (i in 0 until actionsArray.length()) {
                    val obj = actionsArray.optJSONObject(i) ?: continue
                    val action = parseSingleAction(obj, "${idPrefix}_$i") ?: continue
                    add(action)
                }
            }
        }
        return ParsedAiActionResponse(
            reply = reply.ifBlank {
                if (parsedActions.isNotEmpty()) {
                    "Prepared ${parsedActions.size} ledger update${if (parsedActions.size == 1) "" else "s"} from your request."
                } else {
                    ""
                }
            },
            actions = parsedActions
        )
    }

    private fun parseSingleAction(obj: JSONObject, id: String): AiLedgerAction? {
        val type = AiLedgerActionType.fromRaw(obj.optString("actionType", "")) ?: return null
        val amount = obj.optLong("amountInr", 0L).coerceAtLeast(0L)
        val title = obj.optString("title", "").trim()
        val vendor = obj.optString("vendorName", "").trim()
        val expCat = ExpenseCategory.fromRaw(obj.optString("expenseCategory", "MISCELLANEOUS"))
        val payMode = obj.optString("paymentMode", "UPI").trim().ifBlank { "UPI" }
        val tagLabel = obj.optString("tagLabel", "").trim()
        val flatNo = obj.optString("flatNumber", "").trim()
        val tenantName = obj.optString("tenantName", "").trim()
        val tenantPhone = obj.optString("tenantPhone", "").trim()
        val unitCategory = UnitCategory.fromRaw(obj.optString("unitCategory", "RESIDENTIAL"))
        val unitSubtitle = obj.optString("unitSubtitle", "").trim()
        val monthlyRent = obj.optLong("monthlyRent", 0L).coerceAtLeast(0L)
        val depositHeld = obj.optLong("depositHeld", 0L).coerceAtLeast(0L)
        val pendingAmount = obj.optLong("pendingAmount", 0L).coerceAtLeast(0L)
        val uscNumber = obj.optString("uscNumber", "").trim()
        val tenantUpiId = obj.optString("tenantUpiId", "").trim()
        val senderName = obj.optString("paymentSenderName", "").trim()
        val rentDueDay = obj.optInt("rentDueDay", 1).coerceIn(1, 31)
        val prevReading = if (obj.has("prevMeterReading") && !obj.isNull("prevMeterReading")) {
            obj.optLong("prevMeterReading", -1L).takeIf { it >= 0L }
        } else null
        val currReading = if (obj.has("currMeterReading") && !obj.isNull("currMeterReading")) {
            obj.optLong("currMeterReading", -1L).takeIf { it >= 0L }
        } else null
        val waterBill = if (obj.has("waterBillAmount") && !obj.isNull("waterBillAmount")) {
            obj.optLong("waterBillAmount", -1L).takeIf { it >= 0L }
        } else null
        val splitEqually = obj.optBoolean("splitEqually", true)
        val targetScope = CommonBillTargetScope.fromRaw(obj.optString("targetScope", "ALL"))
        val addToPending = obj.optBoolean("addToPending", true)
        val alsoLogExpense = obj.optBoolean("alsoLogExpense", true)
        val commonMeterNo = obj.optString("commonMeterConsumerNo", "").trim()
        val maintCat = MaintenanceCategory.fromRaw(obj.optString("maintenanceCategory", "GENERAL"))
        val maintPrio = MaintenancePriority.fromRaw(obj.optString("maintenancePriority", "MEDIUM"))
        val description = obj.optString("description", "").trim()
        val cycleMonth = obj.optString("cycleMonth", "").trim()
        val propertyName = obj.optString("propertyName", "").trim()
        val monthlyBudget = if (obj.has("monthlyBudget") && !obj.isNull("monthlyBudget")) {
            obj.optLong("monthlyBudget", -1L).takeIf { it >= 0L }
        } else null
        val rentTarget = if (obj.has("rentTarget") && !obj.isNull("rentTarget")) {
            obj.optLong("rentTarget", -1L).takeIf { it >= 0L }
        } else null
        val upiId = obj.optString("upiId", "").trim()
        val unitAlertThreshold = if (obj.has("unitAlertThreshold") && !obj.isNull("unitAlertThreshold")) {
            obj.optLong("unitAlertThreshold", -1L).takeIf { it >= 1L }
        } else null

        val rawSummary = obj.optString("summary", "").trim()
        val computedSummary = rawSummary.ifBlank {
            buildDefaultSummary(
                type = type,
                amount = amount,
                title = title,
                flatNo = flatNo,
                tenantName = tenantName,
                unitCategory = unitCategory,
                monthlyRent = monthlyRent,
                splitEqually = splitEqually,
                targetScope = targetScope,
                cycleMonth = cycleMonth,
                prevReading = prevReading,
                currReading = currReading
            )
        }
        val computedDetail = buildDefaultDetail(
            type = type,
            vendor = vendor,
            expCat = expCat,
            payMode = payMode,
            splitEqually = splitEqually,
            targetScope = targetScope,
            alsoLogExpense = alsoLogExpense,
            addToPending = addToPending,
            maintCat = maintCat,
            maintPrio = maintPrio,
            waterBill = waterBill
        )

        // Filter out malformed/empty actions that have no actionable payload
        val isActionable = when (type) {
            AiLedgerActionType.ADD_COMMON_CURRENT_BILL -> amount >= 0L
            AiLedgerActionType.ADD_EXPENSE -> amount > 0L && title.isNotBlank()
            AiLedgerActionType.COLLECT_RENT_PAYMENT -> amount > 0L && (flatNo.isNotBlank() || tenantName.isNotBlank())
            AiLedgerActionType.UPDATE_FLAT_METER -> (flatNo.isNotBlank() || tenantName.isNotBlank()) &&
                (currReading != null || waterBill != null)
            AiLedgerActionType.ADD_OR_UPDATE_UNIT -> flatNo.isNotBlank()
            AiLedgerActionType.ADD_MAINTENANCE_REQUEST -> title.isNotBlank()
            AiLedgerActionType.GENERATE_CYCLE_BILLS -> cycleMonth.isNotBlank()
            AiLedgerActionType.UPDATE_PROPERTY_SETTINGS -> propertyName.isNotBlank() ||
                monthlyBudget != null || rentTarget != null || upiId.isNotBlank() || unitAlertThreshold != null
        }
        if (!isActionable) return null

        return AiLedgerAction(
            id = id,
            type = type,
            summary = computedSummary,
            detail = computedDetail,
            amountInr = amount,
            title = title,
            vendorName = vendor,
            expenseCategory = expCat,
            paymentMode = payMode,
            tagLabel = tagLabel,
            flatNumber = flatNo,
            tenantName = tenantName,
            tenantPhone = tenantPhone,
            unitCategory = unitCategory,
            unitSubtitle = unitSubtitle,
            monthlyRent = monthlyRent,
            depositHeld = depositHeld,
            pendingAmount = pendingAmount,
            uscNumber = uscNumber,
            tenantUpiId = tenantUpiId,
            paymentSenderName = senderName,
            rentDueDay = rentDueDay,
            prevMeterReading = prevReading,
            currMeterReading = currReading,
            waterBillAmount = waterBill,
            splitEqually = splitEqually,
            targetScope = targetScope,
            addToPending = addToPending,
            alsoLogExpense = alsoLogExpense,
            commonMeterConsumerNo = commonMeterNo,
            maintenanceCategory = maintCat,
            maintenancePriority = maintPrio,
            description = description,
            cycleMonth = cycleMonth,
            propertyName = propertyName,
            monthlyBudget = monthlyBudget,
            rentTarget = rentTarget,
            upiId = upiId,
            unitAlertThreshold = unitAlertThreshold
        )
    }

    private fun buildDefaultSummary(
        type: AiLedgerActionType,
        amount: Long,
        title: String,
        flatNo: String,
        tenantName: String,
        unitCategory: UnitCategory,
        monthlyRent: Long,
        splitEqually: Boolean,
        targetScope: CommonBillTargetScope,
        cycleMonth: String,
        prevReading: Long?,
        currReading: Long?
    ): String = when (type) {
        AiLedgerActionType.ADD_COMMON_CURRENT_BILL ->
            if (amount == 0L) "Clear Common Current Bill (${targetScope.label})"
            else "Common Current Bill ${formatInr(amount)} (${if (splitEqually) "Split" else "Fixed"} • ${targetScope.label})"
        AiLedgerActionType.ADD_EXPENSE ->
            "Log Expense: $title (${formatInr(amount)})"
        AiLedgerActionType.COLLECT_RENT_PAYMENT ->
            "Record Rent ${formatInr(amount)} • ${flatNo.ifBlank { tenantName }}"
        AiLedgerActionType.UPDATE_FLAT_METER -> {
            val unitsLabel = if (prevReading != null && currReading != null && currReading >= prevReading) {
                " (${currReading - prevReading}U)"
            } else ""
            "Update Meter • ${flatNo.ifBlank { tenantName }}$unitsLabel"
        }
        AiLedgerActionType.ADD_OR_UPDATE_UNIT -> {
            val prefix = unitCategory.unitPrefix
            val rentPart = if (monthlyRent > 0L) " • ${formatInr(monthlyRent)}/mo" else ""
            val namePart = if (tenantName.isNotBlank()) " — $tenantName" else " (Vacant)"
            "Save $prefix $flatNo$namePart$rentPart"
        }
        AiLedgerActionType.ADD_MAINTENANCE_REQUEST ->
            "Log Repair: $title${if (flatNo.isNotBlank()) " ($flatNo)" else ""}"
        AiLedgerActionType.GENERATE_CYCLE_BILLS ->
            "Generate $cycleMonth Monthly Bills"
        AiLedgerActionType.UPDATE_PROPERTY_SETTINGS ->
            "Update Property Settings"
    }

    private fun buildDefaultDetail(
        type: AiLedgerActionType,
        vendor: String,
        expCat: ExpenseCategory,
        payMode: String,
        splitEqually: Boolean,
        targetScope: CommonBillTargetScope,
        alsoLogExpense: Boolean,
        addToPending: Boolean,
        maintCat: MaintenanceCategory,
        maintPrio: MaintenancePriority,
        waterBill: Long?
    ): String = when (type) {
        AiLedgerActionType.ADD_COMMON_CURRENT_BILL -> buildList {
            add(if (splitEqually) "Split equally across ${targetScope.label}" else "Fixed per unit for ${targetScope.label}")
            if (addToPending) add("Add to Dues")
            if (alsoLogExpense) add("Log Expense")
        }.joinToString(" • ")
        AiLedgerActionType.ADD_EXPENSE -> listOfNotNull(
            expCat.label,
            vendor.takeIf { it.isNotBlank() },
            payMode
        ).joinToString(" • ")
        AiLedgerActionType.COLLECT_RENT_PAYMENT -> "Mode: $payMode • Updates Dashboard & Cash Flow"
        AiLedgerActionType.UPDATE_FLAT_METER -> buildList {
            add("Recalculates DISCOM tariff")
            if (waterBill != null) add("Water ${formatInr(waterBill)}")
            if (addToPending) add("Adds to Dues")
        }.joinToString(" • ")
        AiLedgerActionType.ADD_OR_UPDATE_UNIT -> "Updates Tenants Ledger & Dashboard Totals"
        AiLedgerActionType.ADD_MAINTENANCE_REQUEST -> "${maintCat.label} • ${maintPrio.label} Priority"
        AiLedgerActionType.GENERATE_CYCLE_BILLS -> "Adds rent & utilities to all occupied units"
        AiLedgerActionType.UPDATE_PROPERTY_SETTINGS -> "Saves active property configuration"
    }

    /**
     * Resolves a target unit by unit number (tolerating "Flat 101", "Shop S-01", "101", "S01")
     * or by tenant name / payment sender alias.
     */
    fun resolveTargetFlat(
        flats: List<FlatUnit>,
        flatNumber: String,
        tenantName: String
    ): FlatUnit? {
        val cleanFlatNo = normalizeUnitCode(flatNumber)
        if (cleanFlatNo.isNotBlank()) {
            flats.firstOrNull { normalizeUnitCode(it.flatNumber) == cleanFlatNo }?.let { return it }
            flats.firstOrNull {
                val stripped = normalizeUnitCode(it.flatNumber).replace("-", "").replace(" ", "")
                stripped == cleanFlatNo.replace("-", "").replace(" ", "")
            }?.let { return it }
        }
        val cleanTenant = tenantName.trim().lowercase(Locale.ENGLISH)
        if (cleanTenant.length >= 2) {
            val occupied = flats.filter { it.flatStatusEnum != FlatStatus.VACANT }
            occupied.firstOrNull { it.tenantName.trim().equals(cleanTenant, ignoreCase = true) }?.let { return it }
            occupied.firstOrNull {
                it.tenantName.lowercase(Locale.ENGLISH).contains(cleanTenant) ||
                    cleanTenant.contains(it.tenantName.trim().lowercase(Locale.ENGLISH).takeIf { n -> n.length >= 3 } ?: "\u0000") ||
                    it.paymentSenderName.lowercase(Locale.ENGLISH).contains(cleanTenant)
            }?.let { return it }
        }
        return null
    }

    fun normalizeUnitCode(raw: String): String {
        return raw.trim()
            .lowercase(Locale.ENGLISH)
            .replace(Regex("^(flat|shop|unit|room|apt|no\\.?)\\s*[-#:]?\\s*"), "")
            .trim()
    }

    /**
     * Guarantees strict alternating (user -> model) history pairs with non-blank text
     * so Gemini multi-turn chat requests never fail with 400 INVALID_ARGUMENT.
     */
    fun buildSanitizedChatHistory(
        messages: List<AiChatMessage>,
        maxPairs: Int = 4
    ): List<Pair<Boolean, String>> {
        val pairs = mutableListOf<Pair<String, String>>()
        var pendingUser: String? = null
        for (msg in messages) {
            if (msg.isError || msg.text.isBlank()) {
                if (!msg.isUser) pendingUser = null
                continue
            }
            if (msg.isUser) {
                pendingUser = msg.text.trim()
            } else if (pendingUser != null) {
                pairs.add(pendingUser to msg.text.trim())
                pendingUser = null
            }
        }
        return pairs.takeLast(maxPairs).flatMap { (userText, modelText) ->
            listOf(true to userText, false to modelText)
        }
    }
}
