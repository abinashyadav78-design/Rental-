package com.example.data

import android.content.Context
import com.example.R
import com.example.data.model.BillDispatchStatus
import com.example.data.model.CashFlowEntry
import com.example.data.model.CommonBillTargetScope
import com.example.data.model.DEFAULT_TEMPLATE_VARIABLE_DEFAULTS
import com.example.data.model.DEFAULT_TEMPLATE_VARIABLE_LABELS
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseEntry
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.data.model.MaintenanceCategory
import com.example.data.model.MaintenancePriority
import com.example.data.model.MaintenanceRequest
import com.example.data.model.MaintenanceStatus
import com.example.data.model.MonthlyBillRecord
import com.example.data.model.PastTenantRecord
import com.example.data.model.PropertyConfig
import com.example.data.model.PropertyUnitType
import com.example.data.model.TenantDocumentCategory
import com.example.data.model.TenantDocumentItem
import com.example.data.model.UnitCategory
import com.example.data.model.UserAccountProfile
import com.example.data.model.WhatsAppAutomationConfig
import com.example.data.model.WhatsAppBillingFormatter
import com.example.data.model.WhatsAppMessageLog
import com.example.data.model.currentCycleMonthLabel
import com.example.notifications.AutoCycleBillScheduler
import com.example.notifications.DiscomMessageType
import com.example.notifications.PendingDiscomSmsEvent
import com.example.notifications.RentDueCalculator
import com.example.util.RentBillPdfGenerator
import com.google.firebase.Firebase
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

data class AuthTokenCheckResult(
    val ok: Boolean,
    val errorMessage: String? = null
)

data class SyncDiagnosticReport(
    val summaryText: String,
    val appCheckFailed: Boolean = false,
    val authTokenFailed: Boolean = false
)

class TaggedLedgerStreamException(
    val collectionName: String,
    cause: Throwable
) : RuntimeException("Ledger stream failed on $collectionName", cause)

class RentLedgerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val databaseIdLabel: String = ""
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        databaseIdLabel = context.applicationContext.getString(R.string.firestore_database_id)
    )

    private fun requireUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user access." }
        return uid
    }

    fun isCurrentUserActive(expectedUserId: String): Boolean =
        runCatching { auth.currentUser?.uid == expectedUserId }.getOrDefault(false)

    suspend fun ensureFreshAuthToken(
        expectedUserId: String,
        forceRefresh: Boolean = false
    ): AuthTokenCheckResult {
        val user = auth.currentUser
            ?: return AuthTokenCheckResult(ok = false, errorMessage = "No active FirebaseAuth user")
        if (user.uid != expectedUserId) {
            return AuthTokenCheckResult(ok = false, errorMessage = "Signed-in UID changed")
        }
        return try {
            user.getIdToken(forceRefresh).await()
            AuthTokenCheckResult(ok = true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "users/$expectedUserId/authToken")
            val codePrefix = (e as? com.google.firebase.auth.FirebaseAuthException)?.errorCode
                ?.takeIf { it.isNotBlank() }
                ?.let { "[$it] " }
                .orEmpty()
            AuthTokenCheckResult(
                ok = false,
                errorMessage = "$codePrefix${e.localizedMessage ?: e.javaClass.simpleName}"
            )
        }
    }

    suspend fun refreshFirestoreAuthConnection(expectedUserId: String): AuthTokenCheckResult {
        val tokenCheck = ensureFreshAuthToken(expectedUserId = expectedUserId, forceRefresh = true)
        if (!tokenCheck.ok) return tokenCheck
        try {
            db.disableNetwork().await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Best-effort channel reset
        }
        try {
            db.enableNetwork().await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Best-effort channel reset
        }
        return tokenCheck
    }

    suspend fun buildSyncDiagnosticReport(
        expectedUserId: String,
        failedCollection: String,
        error: Throwable
    ): SyncDiagnosticReport {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        val currentUser = runCatching { auth.currentUser }.getOrNull()
        val projectId = runCatching { db.app.options.projectId }.getOrNull().orEmpty().ifBlank { "unknown" }
        val dbLabel = databaseIdLabel.ifBlank { "(configured)" }

        var authTokenStatus = "NOT_SIGNED_IN"
        var authTokenFailed = currentUser == null || currentUser.uid != expectedUserId
        if (currentUser != null) {
            try {
                val tokenResult = currentUser.getIdToken(true).await()
                val provider = tokenResult.signInProvider ?: "unknown"
                authTokenStatus = "OK (provider=$provider)"
                authTokenFailed = currentUser.uid != expectedUserId
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errCode = (e as? com.google.firebase.auth.FirebaseAuthException)?.errorCode
                    ?.takeIf { it.isNotBlank() }
                    ?.let { "$it / " }
                    .orEmpty()
                authTokenStatus = "FAILED ($errCode${e.javaClass.simpleName}: ${(e.localizedMessage ?: "error").take(140)})"
                authTokenFailed = true
            }
        }

        var appCheckStatus = "UNAVAILABLE"
        var appCheckFailed = false
        try {
            val token = FirebaseAppCheck.getInstance().getAppCheckToken(false).await()
            appCheckStatus = if (token.token.isNotBlank()) "OK" else "EMPTY_TOKEN"
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            appCheckStatus = "FAILED (${(e.localizedMessage ?: e.javaClass.simpleName).take(120)})"
            appCheckFailed = true
        }

        val uidMatch = if (currentUser?.uid == expectedUserId) "MATCH" else "MISMATCH"
        val activeUidPrefix = currentUser?.uid?.take(8) ?: "none"
        val expectedUidPrefix = expectedUserId.take(8)
        val providers = currentUser?.providerData
            ?.mapNotNull { it.providerId?.takeIf { id -> id != "firebase" } }
            ?.distinct()
            ?.joinToString(",")
            .orEmpty()
            .ifBlank { "none" }
        val rawCode = firestoreError?.code?.name ?: error.javaClass.simpleName
        val rawMsg = (firestoreError?.message ?: error.message ?: "unknown").take(180)
        val buildType = if (com.example.BuildConfig.DEBUG) "DEBUG" else "RELEASE"

        val text = buildString {
            appendLine("Code: $rawCode ($buildType)")
            appendLine("Detail: $rawMsg")
            appendLine("Path: users/$expectedUidPrefix…/$failedCollection")
            appendLine("Project: $projectId")
            appendLine("DB: $dbLabel")
            appendLine("Account: ${currentUser?.email ?: "(none)"} (UID $uidMatch active=$activeUidPrefix expected=$expectedUidPrefix providers=$providers)")
            appendLine("Auth Token: $authTokenStatus")
            append("App Check: $appCheckStatus")
        }
        return SyncDiagnosticReport(
            summaryText = text,
            appCheckFailed = appCheckFailed,
            authTokenFailed = authTokenFailed
        )
    }

    fun observeUserProfile(userId: String): Flow<UserAccountProfile?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(
                        UserAccountProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else {
                    null
                }
            }

    suspend fun syncUserProfileOnLogin(
        userId: String,
        email: String?,
        displayName: String?,
        photoUrl: String?,
        authCreationTimestampMillis: Long?
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val userRef = db.collection("users").document(uid)
            val nowMillis = System.currentTimeMillis()
            val safeEmail = email.orEmpty().trim().lowercase(Locale.ENGLISH).take(160)
            val safeName = displayName.orEmpty().trim().take(100)
            val safePhoto = photoUrl.orEmpty().trim().take(500)
            val dayOneMillis = authCreationTimestampMillis
                ?.takeIf { it > 0L && it <= nowMillis }
                ?: nowMillis

            val existingSnap = userRef.get().await()
            if (!existingSnap.exists()) {
                userRef.set(
                    mapOf(
                        "userId" to uid,
                        "email" to safeEmail,
                        "displayName" to safeName,
                        "photoUrl" to safePhoto,
                        "registeredAtMillis" to dayOneMillis,
                        "lastLoginAtMillis" to nowMillis,
                        "loginCount" to 1L,
                        "registeredAt" to FieldValue.serverTimestamp(),
                        "lastLoginAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val existingEmail = existingSnap.getString("email").orEmpty()
                val existingName = existingSnap.getString("displayName").orEmpty()
                val existingPhoto = existingSnap.getString("photoUrl").orEmpty()
                userRef.update(
                    mapOf(
                        "email" to safeEmail.ifBlank { existingEmail },
                        "displayName" to safeName.ifBlank { existingName },
                        "photoUrl" to safePhoto.ifBlank { existingPhoto },
                        "lastLoginAtMillis" to nowMillis,
                        "loginCount" to FieldValue.increment(1L),
                        "lastLoginAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeProperties(userId: String): Flow<List<PropertyConfig>> =
        db.collection("users").document(userId).collection("properties")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    PropertyConfig::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }

    fun observeFlats(userId: String): Flow<List<FlatUnit>> =
        db.collection("users").document(userId).collection("flats")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    FlatUnit::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }

    fun observeExpenses(userId: String): Flow<List<ExpenseEntry>> =
        db.collection("users").document(userId).collection("expenses")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    ExpenseEntry::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }

    fun observeCashFlows(userId: String): Flow<List<CashFlowEntry>> =
        db.collection("users").document(userId).collection("cashflows")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    CashFlowEntry::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }

    fun observePastTenants(userId: String): Flow<List<PastTenantRecord>> =
        db.collection("users").document(userId).collection("pastTenants")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    PastTenantRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }

    fun observeMaintenanceRequests(userId: String): Flow<List<MaintenanceRequest>> =
        db.collection("users").document(userId).collection("maintenanceRequests")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    MaintenanceRequest::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }

    fun observeWhatsAppAutomationConfig(userId: String): Flow<WhatsAppAutomationConfig> =
        db.collection("users").document(userId).collection("whatsappAutomationConfig").document("settings")
            .snapshots()
            .map { snapshot ->
                snapshot.toObject(
                    WhatsAppAutomationConfig::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: WhatsAppAutomationConfig(userId = userId)
            }

    fun observeMonthlyBills(userId: String): Flow<List<MonthlyBillRecord>> =
        db.collection("users").document(userId).collection("monthlyBills")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    MonthlyBillRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.generatedAtMillis }
            }

    fun observeWhatsAppMessages(userId: String): Flow<List<WhatsAppMessageLog>> =
        db.collection("users").document(userId).collection("whatsappMessages")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    WhatsAppMessageLog::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { maxOf(it.sentAtMillis, it.failedAtMillis) }
            }

    suspend fun ensureCleanInitialSetup(userId: String): Result<Unit> {
        val basePath = "users/$userId/properties"
        return try {
            val uid = requireUserId(userId)
            val userDoc = db.collection("users").document(uid)
            val nowMonth = currentCycleMonthLabel()

            val existingProps = userDoc.collection("properties").get().await()
            val batch = db.batch()
            var hasBatchWrites = false

            // Remove any untouched legacy sample documents if present from earlier builds
            val legacyFlats = userDoc.collection("flats").get().await()
            legacyFlats.documents.forEach { doc ->
                if (doc.id in LEGACY_SEED_FLAT_IDS) {
                    batch.delete(doc.reference)
                    hasBatchWrites = true
                }
            }
            val legacyExpenses = userDoc.collection("expenses").get().await()
            legacyExpenses.documents.forEach { doc ->
                if (doc.id in LEGACY_SEED_EXPENSE_IDS) {
                    batch.delete(doc.reference)
                    hasBatchWrites = true
                }
            }
            val legacyCashFlows = userDoc.collection("cashflows").get().await()
            legacyCashFlows.documents.forEach { doc ->
                if (doc.id in LEGACY_SEED_CASHFLOW_IDS) {
                    batch.delete(doc.reference)
                    hasBatchWrites = true
                }
            }

            if (existingProps.isEmpty) {
                val propRef = userDoc.collection("properties").document("prop_default")
                batch.set(
                    propRef,
                    mapOf(
                        "userId" to uid,
                        "name" to "My Property",
                        "subTitle" to "Primary Building",
                        "address" to "Tap to configure property & targets",
                        "cycleMonth" to nowMonth,
                        "monthlyBudget" to 0L,
                        "rentTarget" to 0L,
                        "autoDispatchEnabled" to true,
                        "slabAlertEnabled" to true,
                        "unitAlertThreshold" to 250L,
                        "whatsappApiActive" to true,
                        "smsGatewayActive" to true,
                        "tsspdclSyncActive" to true,
                        "lastSyncLabel" to "Not synced yet",
                        "upiId" to "",
                        "commonCurrentBillTotal" to 0L,
                        "commonCurrentBillSplitEqual" to true,
                        "autoDispatchDay" to 1L,
                        "autoDispatchMonth" to nowMonth,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                hasBatchWrites = true
            } else {
                val legacyProp = existingProps.documents.firstOrNull {
                    it.id == "prop_rk_delhi" && it.getString("name") == "RK Apartment, Delhi"
                }
                if (legacyProp != null) {
                    batch.update(
                        legacyProp.reference,
                        mapOf(
                            "name" to "My Property",
                            "subTitle" to "Primary Building",
                            "address" to "Tap to configure property & targets",
                            "cycleMonth" to nowMonth,
                            "monthlyBudget" to 0L,
                            "rentTarget" to 0L,
                            "lastSyncLabel" to "Not synced yet",
                            "upiId" to "",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    hasBatchWrites = true
                }
            }

            if (hasBatchWrites) {
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, basePath)
            Result.failure(e)
        }
    }

    suspend fun resetAllUserData(userId: String): Result<Unit> {
        val basePath = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val userDoc = db.collection("users").document(uid)
            val nowMonth = currentCycleMonthLabel()

            val subcollections = listOf(
                "flats",
                "expenses",
                "cashflows",
                "pastTenants",
                "maintenanceRequests",
                "monthlyBills",
                "whatsappMessages",
                "whatsappAutomationConfig",
                "properties"
            )
            val refsToDelete = mutableListOf<com.google.firebase.firestore.DocumentReference>()
            subcollections.forEach { colName ->
                val snap = userDoc.collection(colName).get().await()
                snap.documents.forEach { refsToDelete.add(it.reference) }
            }

            refsToDelete.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }

            userDoc.collection("properties").document("prop_default").set(
                mapOf(
                    "userId" to uid,
                    "name" to "My Property",
                    "subTitle" to "Primary Building",
                    "address" to "Tap to configure property & targets",
                    "cycleMonth" to nowMonth,
                    "monthlyBudget" to 0L,
                    "rentTarget" to 0L,
                    "autoDispatchEnabled" to true,
                    "slabAlertEnabled" to true,
                    "unitAlertThreshold" to 250L,
                    "whatsappApiActive" to true,
                    "smsGatewayActive" to true,
                    "tsspdclSyncActive" to true,
                    "lastSyncLabel" to "Not synced yet",
                    "upiId" to "",
                    "autoDispatchDay" to 1L,
                    "autoDispatchMonth" to nowMonth,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, basePath)
            Result.failure(e)
        }
    }

    suspend fun collectRentPayment(
        userId: String,
        flat: FlatUnit,
        amountPaid: Long,
        paymentMode: String,
        cycleMonth: String
    ): Result<Unit> {
        val docPath = "users/$userId/flats/${flat.id}"
        return try {
            val uid = requireUserId(userId)
            require(flat.id.isNotBlank()) { "Flat ID cannot be blank" }
            require(amountPaid in 1L..50_000_000L) { "Amount must be between ₹1 and ₹5,00,00,000" }

            val dueBeforePayment = flat.effectivePendingAmount.coerceIn(0L, 10_000_000L)
            val remainingPending = (dueBeforePayment - amountPaid).coerceIn(0L, 10_000_000L)
            val newAdvance = if (amountPaid > dueBeforePayment) {
                (flat.advanceAmount + (amountPaid - dueBeforePayment)).coerceIn(0L, 10_000_000L)
            } else {
                flat.advanceAmount.coerceIn(0L, 10_000_000L)
            }
            val newStatus = when {
                remainingPending > 0L -> FlatStatus.PENDING.name
                newAdvance > 0L -> FlatStatus.ADVANCE.name
                else -> FlatStatus.PAID.name
            }
            val newDispatchStatus = if (remainingPending == 0L) {
                BillDispatchStatus.PAID.name
            } else {
                flat.dispatchStatusEnum.name
            }

            val nowMillis = System.currentTimeMillis()
            val receiptNo = "RL-${(nowMillis % 900000L) + 100000L}"
            val timeStr = SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH).format(Date(nowMillis))

            val safeMode = paymentMode.trim().take(24).ifBlank { "UPI" }
            val batch = db.batch()
            val flatRef = db.collection("users").document(uid).collection("flats").document(flat.id)
            batch.update(
                flatRef,
                mapOf(
                    "status" to newStatus,
                    "pendingAmount" to remainingPending,
                    "advanceAmount" to newAdvance,
                    "dueLabel" to (if (remainingPending == 0L) "Settled via $safeMode" else "Partial paid • ₹$remainingPending left").take(80),
                    "billDispatchStatus" to newDispatchStatus,
                    "billStatusDetail" to "Receipt $receiptNo ($safeMode)".take(120),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val cfRef = db.collection("users").document(uid).collection("cashflows").document()
            batch.set(
                cfRef,
                mapOf(
                    "userId" to uid,
                    "propertyId" to flat.propertyId,
                    "title" to "${flat.tenantName} (${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber})".take(100),
                    "categoryBadge" to "$safeMode • Settle".take(40),
                    "timeLabel" to timeStr,
                    "amount" to amountPaid,
                    "inflow" to true,
                    "proofLabel" to "Receipt #$receiptNo".take(60),
                    "sortOrderMillis" to nowMillis,
                    "cycleMonth" to cycleMonth.trim().take(30),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()

            // Mark deterministic monthly bill record as paid when rent is fully settled so reminders never fire
            if (remainingPending == 0L) {
                val monthKey = WhatsAppBillingFormatter.normalizeMonthKey(
                    cycleMonth.ifBlank { currentCycleMonthLabel() }
                )
                val billId = "${monthKey}_${flat.id}"
                runCatching {
                    val billRef = db.collection("users").document(uid)
                        .collection("monthlyBills").document(billId)
                    val billSnap = billRef.get().await()
                    if (billSnap.exists()) {
                        billRef.update(
                            mapOf(
                                "paid" to true,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun vacateTenant(
        userId: String,
        flat: FlatUnit,
        archiveNoc: Boolean = true
    ): Result<Unit> {
        val docPath = "users/$userId/flats/${flat.id}"
        return try {
            val uid = requireUserId(userId)
            require(flat.id.isNotBlank()) { "Flat ID cannot be blank" }
            val batch = db.batch()
            val flatRef = db.collection("users").document(uid).collection("flats").document(flat.id)
            batch.update(
                flatRef,
                mapOf(
                    "tenantName" to "",
                    "tenantPhone" to "",
                    "status" to FlatStatus.VACANT.name,
                    "advanceAmount" to 0L,
                    "pendingAmount" to 0L,
                    "depositHeld" to 0L,
                    "dueLabel" to "Ready to move-in",
                    "nextDueLabel" to if (archiveNoc) "NOC settled & vacated" else "Vacated unit",
                    "billDispatchStatus" to BillDispatchStatus.PAID.name,
                    "billStatusDetail" to "Vacant unit",
                    "idVerified" to false,
                    "autoDebit" to false,
                    "commonElectricityAmount" to 0L,
                    "electricityBillPaid" to false,
                    "electricityBillDueDate" to "",
                    "electricityPaymentDetail" to "",
                    "electricityLastUpdatedMillis" to 0L,
                    "avatarKey" to "",
                    "aadhaarNumber" to "",
                    "aadhaarDocName" to "",
                    "tenantDocuments" to emptyList<String>(),
                    "rentalAgreementName" to "",
                    "tenantUpiId" to "",
                    "paymentSenderName" to "",
                    "whatsappCountryCode" to "+91",
                    "whatsappNumber" to "",
                    "whatsappOptIn" to false,
                    "whatsappNotificationsEnabled" to false,
                    "whatsappSendBills" to true,
                    "whatsappSendReminders" to true,
                    "whatsappSendReceipts" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            if (flat.tenantName.isNotBlank()) {
                val nowMillis = System.currentTimeMillis()
                val dateLabel = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(nowMillis))
                val effectiveDueOnVacate = flat.effectivePendingAmount.coerceIn(0L, 10_000_000L)
                val netRefund = (flat.depositHeld - effectiveDueOnVacate).coerceAtLeast(0L)
                val ptRef = db.collection("users").document(uid).collection("pastTenants").document()
                batch.set(
                    ptRef,
                    mapOf(
                        "userId" to uid,
                        "propertyId" to flat.propertyId,
                        "flatId" to flat.id,
                        "flatNumber" to flat.flatNumber.trim().take(20),
                        "tenantName" to flat.tenantName.trim().take(80),
                        "tenantPhone" to flat.tenantPhone.trim().take(30),
                        "monthlyRent" to flat.monthlyRent.coerceIn(0L, 10_000_000L),
                        "depositHeld" to flat.depositHeld.coerceIn(0L, 50_000_000L),
                        "pendingDeducted" to effectiveDueOnVacate,
                        "netRefund" to netRefund.coerceIn(0L, 50_000_000L),
                        "vacatedDateLabel" to dateLabel,
                        "nocIssued" to archiveNoc,
                        "sortOrderMillis" to nowMillis,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addOrAssignFlat(
        userId: String,
        propertyId: String,
        existingFlatId: String?,
        flatNumber: String,
        unitSubtitle: String,
        tenantName: String,
        tenantPhone: String,
        monthlyRent: Long,
        depositHeld: Long,
        uscNumber: String,
        pendingAmount: Long = 0L,
        prevMeterReading: Long? = null,
        currMeterReading: Long? = null,
        waterBillAmount: Long? = null,
        commonElectricityAmount: Long? = null,
        rentDueDay: Int = 1,
        unitCategory: UnitCategory = UnitCategory.RESIDENTIAL,
        discom: ElectricityDiscom = IndiaElectricityCatalog.ALL_INDIA_STANDARD,
        aadhaarNumber: String = "",
        aadhaarDocName: String = "",
        rentalAgreementName: String = "",
        tenantUpiId: String = "",
        paymentSenderName: String = "",
        whatsappCountryCode: String = "+91",
        whatsappNumber: String = "",
        whatsappOptIn: Boolean = false,
        whatsappNotificationsEnabled: Boolean = false,
        whatsappSendBills: Boolean = true,
        whatsappSendReminders: Boolean = true,
        whatsappSendReceipts: Boolean = true,
        nextMonthRentIncrease: Long = 0L,
        rentIncreaseEffectiveMonth: String = ""
    ): Result<Unit> {
        val docPath = "users/$userId/flats/${existingFlatId ?: "new"}"
        return try {
            val uid = requireUserId(userId)
            require(propertyId.isNotBlank()) { "Property ID required" }
            val safeFlatNumber = flatNumber.trim().take(20)
            require(safeFlatNumber.isNotBlank()) { "Invalid unit number" }
            require(monthlyRent >= 0L) { "Rent must be non-negative" }
            val safeMonthlyRent = monthlyRent.coerceIn(0L, 10_000_000L)
            val safeDepositHeld = depositHeld.coerceIn(0L, 50_000_000L)
            val safePending = pendingAmount.coerceIn(0L, 10_000_000L)
            val normalizedDueDay = rentDueDay.coerceIn(1, 31)
            val formattedNextDue = RentDueCalculator.formatDueLabelForDay(normalizedDueDay).take(60)
            val isVacant = tenantName.isBlank()
            val safeRentIncrease = if (isVacant) 0L else nextMonthRentIncrease.coerceIn(0L, 10_000_000L)
            val safeRentIncreaseMonth = if (safeRentIncrease > 0L) {
                rentIncreaseEffectiveMonth.trim().take(30)
            } else {
                ""
            }
            val boardLabel = "${discom.shortName} • ${discom.stateName}".take(80)
            val safeAadhaar = if (isVacant) "" else aadhaarNumber.trim().take(20)
            val safeAadhaarDoc = if (isVacant) "" else aadhaarDocName.trim().take(120)
            val safeAgreement = if (isVacant) "" else rentalAgreementName.trim().take(120)
            val safeUpi = if (isVacant) "" else tenantUpiId.trim().lowercase(Locale.ENGLISH).take(80)
            val safeSenderName = if (isVacant) "" else paymentSenderName.trim().take(100)
            val safeWaCountryCode = WhatsAppBillingFormatter.normalizeCountryCode(whatsappCountryCode).take(8)
            val safeWaNumber = if (isVacant) "" else whatsappNumber.trim().take(20)
            val safeWaOptIn = !isVacant && whatsappOptIn
            val safeWaEnabled = !isVacant && whatsappNotificationsEnabled && safeWaOptIn

            val flatsCol = db.collection("users").document(uid).collection("flats")
            if (!existingFlatId.isNullOrBlank()) {
                val existingDoc = flatsCol.document(existingFlatId).get().await().toObject(FlatUnit::class.java)
                val updatedElec = if (prevMeterReading != null && currMeterReading != null) {
                    val safePrevM = prevMeterReading.coerceIn(0L, 10_000_000L)
                    val safeCurrM = currMeterReading.coerceIn(safePrevM, 10_000_000L)
                    val units = (safeCurrM - safePrevM).coerceIn(0L, 100_000L)
                    IndiaElectricityCatalog.calculateBill(
                        discom = discom,
                        units = units,
                        unitCategory = unitCategory
                    ).totalBill.coerceIn(0L, 10_000_000L)
                } else {
                    existingDoc?.electricityBillAmount ?: 0L
                }
                val updatedWater = if (isVacant) 0L else (waterBillAmount ?: existingDoc?.waterBillAmount ?: 0L).coerceIn(0L, 1_000_000L)
                val updatedCommonElec = if (isVacant || unitCategory != UnitCategory.RESIDENTIAL) {
                    0L
                } else {
                    (commonElectricityAmount ?: existingDoc?.commonElectricityAmount ?: 0L).coerceIn(0L, 1_000_000L)
                }
                val computedTotalBill = (safeMonthlyRent + updatedWater + updatedCommonElec).coerceIn(0L, 10_000_000L)
                val wasVacant = existingDoc == null || existingDoc.flatStatusEnum == FlatStatus.VACANT
                val paymentInit = resolveFlatPaymentStateOnSave(
                    isVacant = isVacant,
                    isNewOrOnboardingFromVacant = wasVacant,
                    existingAlreadySettled = existingDoc?.isRentSettled == true,
                    existingAdvanceAmount = existingDoc?.advanceAmount ?: 0L,
                    existingDueLabel = existingDoc?.dueLabel.orEmpty(),
                    existingBillDispatchStatus = existingDoc?.billDispatchStatus.orEmpty(),
                    existingBillStatusDetail = existingDoc?.billStatusDetail.orEmpty(),
                    enteredPendingAmount = safePending,
                    computedTotalBill = computedTotalBill
                )

                val updates = mutableMapOf<String, Any>(
                    "flatNumber" to safeFlatNumber,
                    "unitSubtitle" to unitSubtitle.trim().take(100),
                    "tenantName" to tenantName.trim().take(80),
                    "tenantPhone" to tenantPhone.trim().take(30),
                    "status" to paymentInit.status,
                    "monthlyRent" to safeMonthlyRent,
                    "depositHeld" to safeDepositHeld,
                    "pendingAmount" to paymentInit.pendingAmount,
                    "dueLabel" to paymentInit.dueLabel.take(80),
                    "nextDueLabel" to (if (isVacant) "Keys with guard" else formattedNextDue).take(60),
                    "uscNumber" to uscNumber.trim().take(30),
                    "eroName" to boardLabel,
                    "billDispatchStatus" to paymentInit.billDispatchStatus,
                    "billStatusDetail" to paymentInit.billStatusDetail.take(120),
                    "idVerified" to !isVacant,
                    "unitCategory" to unitCategory.name,
                    "aadhaarNumber" to safeAadhaar,
                    "aadhaarDocName" to safeAadhaarDoc,
                    "rentalAgreementName" to safeAgreement,
                    "tenantUpiId" to safeUpi,
                    "paymentSenderName" to safeSenderName,
                    "whatsappCountryCode" to safeWaCountryCode,
                    "whatsappNumber" to safeWaNumber,
                    "whatsappOptIn" to safeWaOptIn,
                    "whatsappNotificationsEnabled" to safeWaEnabled,
                    "whatsappSendBills" to whatsappSendBills,
                    "whatsappSendReminders" to whatsappSendReminders,
                    "whatsappSendReceipts" to whatsappSendReceipts,
                    "nextMonthRentIncrease" to safeRentIncrease,
                    "rentIncreaseEffectiveMonth" to safeRentIncreaseMonth,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (prevMeterReading != null && currMeterReading != null) {
                    val safePrevM = prevMeterReading.coerceIn(0L, 10_000_000L)
                    val safeCurrM = currMeterReading.coerceIn(safePrevM, 10_000_000L)
                    val units = (safeCurrM - safePrevM).coerceIn(0L, 100_000L)
                    updates["prevMeterReading"] = safePrevM
                    updates["currMeterReading"] = safeCurrM
                    updates["unitsConsumed"] = units
                    updates["electricityBillAmount"] = updatedElec
                }
                if (waterBillAmount != null) {
                    updates["waterBillAmount"] = updatedWater
                }
                if (isVacant || unitCategory != UnitCategory.RESIDENTIAL) {
                    updates["commonElectricityAmount"] = 0L
                } else if (commonElectricityAmount != null) {
                    updates["commonElectricityAmount"] = updatedCommonElec
                }
                flatsCol.document(existingFlatId).update(updates).await()
            } else {
                val prevM = (prevMeterReading ?: 0L).coerceIn(0L, 10_000_000L)
                val currM = (currMeterReading ?: prevM).coerceIn(prevM, 10_000_000L)
                val units = if (isVacant) 0L else (currM - prevM).coerceIn(0L, 100_000L)
                val elec = if (isVacant) 0L else IndiaElectricityCatalog.calculateBill(
                    discom = discom,
                    units = units,
                    unitCategory = unitCategory
                ).totalBill.coerceIn(0L, 10_000_000L)
                val water = if (isVacant) 0L else (waterBillAmount ?: 0L).coerceIn(0L, 1_000_000L)
                val commonElec = if (isVacant || unitCategory != UnitCategory.RESIDENTIAL) {
                    0L
                } else {
                    (commonElectricityAmount ?: 0L).coerceIn(0L, 1_000_000L)
                }
                val computedTotalBill = (safeMonthlyRent + water + commonElec).coerceIn(0L, 10_000_000L)
                val paymentInit = resolveFlatPaymentStateOnSave(
                    isVacant = isVacant,
                    isNewOrOnboardingFromVacant = true,
                    existingAlreadySettled = false,
                    existingAdvanceAmount = 0L,
                    existingDueLabel = "",
                    existingBillDispatchStatus = "",
                    existingBillStatusDetail = "",
                    enteredPendingAmount = safePending,
                    computedTotalBill = computedTotalBill
                )
                val docRef = flatsCol.document()
                val generatedUsc = uscNumber.trim().take(30)
                val defaultSubtitle = if (unitCategory == UnitCategory.COMMERCIAL) {
                    "Commercial Shop"
                } else {
                    "Residential Unit"
                }
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "propertyId" to propertyId,
                        "flatNumber" to safeFlatNumber,
                        "unitSubtitle" to unitSubtitle.trim().ifBlank { defaultSubtitle }.take(100),
                        "tenantName" to tenantName.trim().take(80),
                        "tenantPhone" to tenantPhone.trim().take(30),
                        "status" to paymentInit.status,
                        "monthlyRent" to safeMonthlyRent,
                        "advanceAmount" to 0L,
                        "pendingAmount" to paymentInit.pendingAmount,
                        "depositHeld" to safeDepositHeld,
                        "dueLabel" to paymentInit.dueLabel.take(80),
                        "nextDueLabel" to (if (isVacant) "Keys with guard" else formattedNextDue).take(60),
                        "uscNumber" to generatedUsc,
                        "eroName" to boardLabel,
                        "prevMeterReading" to prevM,
                        "currMeterReading" to currM,
                        "unitsConsumed" to units,
                        "electricityBillAmount" to elec,
                        "commonElectricityAmount" to commonElec,
                        "waterBillAmount" to water,
                        "billDispatchStatus" to paymentInit.billDispatchStatus,
                        "billStatusDetail" to paymentInit.billStatusDetail.take(120),
                        "idVerified" to !isVacant,
                        "autoDebit" to false,
                        "avatarKey" to "",
                        "unitCategory" to unitCategory.name,
                        "aadhaarNumber" to safeAadhaar,
                        "aadhaarDocName" to safeAadhaarDoc,
                        "rentalAgreementName" to safeAgreement,
                        "tenantUpiId" to safeUpi,
                        "paymentSenderName" to safeSenderName,
                        "whatsappCountryCode" to safeWaCountryCode,
                        "whatsappNumber" to safeWaNumber,
                        "whatsappOptIn" to safeWaOptIn,
                        "whatsappNotificationsEnabled" to safeWaEnabled,
                        "whatsappSendBills" to whatsappSendBills,
                        "whatsappSendReminders" to whatsappSendReminders,
                        "whatsappSendReceipts" to whatsappSendReceipts,
                        "nextMonthRentIncrease" to safeRentIncrease,
                        "rentIncreaseEffectiveMonth" to safeRentIncreaseMonth,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            if (safeRentIncrease > 0L) {
                runCatching {
                    db.collection("users").document(uid)
                        .collection("properties").document(propertyId)
                        .update(
                            mapOf(
                                "autoDispatchEnabled" to true,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTenantDocuments(
        userId: String,
        flat: FlatUnit,
        documents: List<TenantDocumentItem>,
        updatedAadhaarDocName: String
    ): Result<Unit> {
        val docPath = "users/$userId/flats/${flat.id}"
        return try {
            val uid = requireUserId(userId)
            require(flat.id.isNotBlank()) { "Flat ID cannot be blank" }
            val serialized = documents.take(25).map { it.serialize() }
            val safeAadhaarDoc = updatedAadhaarDocName.trim().take(120)
            val verified = flat.idVerified ||
                safeAadhaarDoc.isNotBlank() ||
                documents.any {
                    it.category == TenantDocumentCategory.AADHAAR ||
                        it.category == TenantDocumentCategory.ID_PROOF
                }
            db.collection("users").document(uid)
                .collection("flats").document(flat.id)
                .update(
                    mapOf(
                        "tenantDocuments" to serialized,
                        "aadhaarDocName" to safeAadhaarDoc,
                        "idVerified" to verified,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun applyDiscomSmsEvent(
        userId: String,
        flat: FlatUnit,
        event: PendingDiscomSmsEvent
    ): Result<Unit> {
        val docPath = "users/$userId/flats/${flat.id}"
        return try {
            val uid = requireUserId(userId)
            require(flat.id.isNotBlank()) { "Flat ID required" }

            val nowMillis = event.detectedAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
            val dateShort = SimpleDateFormat("dd MMM", Locale.ENGLISH).format(Date(nowMillis))
            val safeBoard = event.discomName.trim().ifBlank { "DISCOM" }.take(24)
            val safeAmount = event.amountInr.coerceIn(0L, 10_000_000L)
            val amountStr = if (safeAmount > 0L) "₹${WhatsAppBillingFormatter.formatInrDigits(safeAmount)}" else ""

            val updates = mutableMapOf<String, Any>(
                "electricityLastUpdatedMillis" to nowMillis,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            when (event.messageType) {
                DiscomMessageType.BILL_GENERATED -> {
                    require(safeAmount > 0L) { "Electricity bill amount must be positive" }
                    val safeDueDate = event.dueDateLabel.trim().take(40)
                    val dueSuffix = safeDueDate.takeIf { it.isNotBlank() }?.let { " • Due $it" }.orEmpty()
                    val detail = "Bill $amountStr • $safeBoard$dueSuffix".take(140)

                    updates["electricityBillAmount"] = safeAmount
                    updates["electricityBillPaid"] = false
                    updates["electricityBillDueDate"] = safeDueDate
                    updates["electricityPaymentDetail"] = detail

                    if (event.prevReading != null && event.currReading != null && event.currReading >= event.prevReading) {
                        val safePrev = event.prevReading.coerceIn(0L, 10_000_000L)
                        val safeCurr = event.currReading.coerceIn(safePrev, 10_000_000L)
                        val units = (safeCurr - safePrev).coerceIn(0L, 100_000L)
                        updates["prevMeterReading"] = safePrev
                        updates["currMeterReading"] = safeCurr
                        updates["unitsConsumed"] = units
                    } else if (event.unitsConsumed != null) {
                        updates["unitsConsumed"] = event.unitsConsumed.coerceIn(0L, 100_000L)
                    }

                    // Individual tenant TGSPDCL bills are tracked in the Tenants section only
                    // and are intentionally NOT added to the landlord's rent bill / pendingAmount.
                }

                DiscomMessageType.PAYMENT_DONE -> {
                    val refSuffix = event.paymentRef.trim().take(24)
                        .takeIf { it.isNotBlank() }?.let { " • Ref $it" }.orEmpty()
                    val paidPart = if (amountStr.isNotBlank()) "Paid $amountStr" else "Bill Paid"
                    val detail = "$paidPart • $safeBoard$refSuffix • $dateShort".take(140)

                    updates["electricityBillPaid"] = true
                    updates["electricityPaymentDetail"] = detail
                    if (flat.electricityBillAmount == 0L && safeAmount > 0L) {
                        updates["electricityBillAmount"] = safeAmount
                    }
                }
            }

            db.collection("users").document(uid)
                .collection("flats").document(flat.id)
                .update(updates)
                .await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Applies a TGSPDCL common meter message (USC starting with `111138003`) exclusively to
     * occupied RESIDENTIAL flats (never Commercial shops).
     */
    suspend fun applyCommonDiscomSmsEvent(
        userId: String,
        propertyId: String,
        flats: List<FlatUnit>,
        event: PendingDiscomSmsEvent,
        cycleMonth: String
    ): Result<Long> {
        val docPath = "users/$userId/properties/$propertyId"
        return try {
            val uid = requireUserId(userId)
            require(propertyId.isNotBlank()) { "Property ID required" }

            when (event.messageType) {
                DiscomMessageType.BILL_GENERATED -> {
                    val safeAmount = event.amountInr.coerceIn(1L, 10_000_000L)
                    applyCommonCurrentBill(
                        userId = uid,
                        propertyId = propertyId,
                        flats = flats,
                        amountInput = safeAmount,
                        splitEqually = true,
                        addToPending = true,
                        alsoLogExpense = false,
                        cycleMonth = cycleMonth,
                        commonMeterConsumerNo = event.matchedUscNumber,
                        targetScope = CommonBillTargetScope.RESIDENTIAL
                    )
                }

                DiscomMessageType.PAYMENT_DONE -> {
                    val amtText = if (event.amountInr > 0L) {
                        " ₹${WhatsAppBillingFormatter.formatInrDigits(event.amountInr)}"
                    } else ""
                    val syncLabel = "Common ${event.matchedUscNumber} Paid$amtText".take(60)
                    db.collection("users").document(uid)
                        .collection("properties").document(propertyId)
                        .update(
                            mapOf(
                                "commonMeterConsumerNo" to event.matchedUscNumber.trim().take(40),
                                "lastSyncLabel" to syncLabel,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        .await()
                    Result.success(0L)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setElectricityBillPaidStatus(
        userId: String,
        flat: FlatUnit,
        paid: Boolean,
        note: String = ""
    ): Result<Unit> {
        val docPath = "users/$userId/flats/${flat.id}"
        return try {
            val uid = requireUserId(userId)
            require(flat.id.isNotBlank()) { "Flat ID required" }
            val nowMillis = System.currentTimeMillis()
            val dateShort = SimpleDateFormat("dd MMM", Locale.ENGLISH).format(Date(nowMillis))
            val amtText = if (flat.electricityBillAmount > 0L) {
                "₹${WhatsAppBillingFormatter.formatInrDigits(flat.electricityBillAmount)}"
            } else ""
            val detail = note.trim().ifBlank {
                if (paid) {
                    "Paid ${amtText.ifBlank { "bill" }} • Marked by owner • $dateShort".trim()
                } else {
                    "Unpaid ${amtText.ifBlank { "bill" }} • Pending payment".trim()
                }
            }.take(140)

            db.collection("users").document(uid)
                .collection("flats").document(flat.id)
                .update(
                    mapOf(
                        "electricityBillPaid" to paid,
                        "electricityPaymentDetail" to detail,
                        "electricityLastUpdatedMillis" to nowMillis,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun applyCommonCurrentBill(
        userId: String,
        propertyId: String,
        flats: List<FlatUnit>,
        amountInput: Long,
        splitEqually: Boolean,
        addToPending: Boolean,
        alsoLogExpense: Boolean,
        cycleMonth: String,
        commonMeterConsumerNo: String? = null,
        targetScope: CommonBillTargetScope = CommonBillTargetScope.ALL
    ): Result<Long> {
        val docPath = "users/$userId/properties/$propertyId"
        return try {
            val uid = requireUserId(userId)
            require(propertyId.isNotBlank()) { "Property ID required" }
            val safeInput = amountInput.coerceIn(0L, 10_000_000L)
            val effectiveScope = if (!commonMeterConsumerNo.isNullOrBlank() &&
                com.example.notifications.DiscomSmsMatcher.isCommonBillUsc(commonMeterConsumerNo)
            ) {
                CommonBillTargetScope.RESIDENTIAL
            } else {
                targetScope
            }
            val targetFlats = filterFlatsForCommonBillScope(flats, effectiveScope)
            val targetFlatIds = targetFlats.map { it.id }.toSet()
            require(targetFlats.isNotEmpty() || safeInput == 0L) {
                "Add at least one occupied ${effectiveScope.unitWordPlural.removeSuffix("s")} before splitting a common current bill"
            }
            val perFlatShare = computeCommonCurrentPerFlat(
                amountInput = safeInput,
                occupiedCount = targetFlats.size,
                splitEqually = splitEqually
            ).coerceIn(0L, 1_000_000L)
            val propertyTotal = if (splitEqually) {
                safeInput
            } else {
                (perFlatShare * targetFlats.size).coerceIn(0L, 10_000_000L)
            }

            val batch = db.batch()
            val propRef = db.collection("users").document(uid).collection("properties").document(propertyId)
            val propUpdates = mutableMapOf<String, Any>(
                "commonCurrentBillTotal" to propertyTotal,
                "commonCurrentBillSplitEqual" to splitEqually,
                "commonCurrentBillTargetScope" to effectiveScope.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (commonMeterConsumerNo != null) {
                propUpdates["commonMeterConsumerNo"] = commonMeterConsumerNo.trim().take(40)
            }
            batch.update(propRef, propUpdates)

            targetFlats.forEach { flat ->
                val flatRef = db.collection("users").document(uid).collection("flats").document(flat.id)
                val delta = perFlatShare - flat.commonElectricityAmount
                val newPending = if (addToPending) {
                    (flat.pendingAmount + delta).coerceIn(0L, 10_000_000L)
                } else {
                    flat.pendingAmount
                }
                val newStatus = when {
                    newPending > 0L -> FlatStatus.PENDING.name
                    !addToPending -> flat.flatStatusEnum.name
                    flat.advanceAmount > 0L -> FlatStatus.ADVANCE.name
                    flat.isRentSettled -> FlatStatus.PAID.name
                    else -> flat.flatStatusEnum.name
                }
                val scopeTag = when (effectiveScope) {
                    CommonBillTargetScope.RESIDENTIAL -> " (Residential)"
                    CommonBillTargetScope.COMMERCIAL -> " (Commercial)"
                    CommonBillTargetScope.ALL -> ""
                }
                val newDetail = (if (perFlatShare > 0L) {
                    "Common current ₹$perFlatShare$scopeTag added to bill"
                } else {
                    "Common current cleared"
                }).take(120)
                val newDueLabel = (when {
                    addToPending && newPending > 0L -> "Dues pending ₹$newPending"
                    addToPending && newPending == 0L && flat.pendingAmount > 0L && flat.isRentSettled -> "Paid • Cycle clear"
                    else -> flat.dueLabel
                }).take(80)
                batch.update(
                    flatRef,
                    mapOf(
                        "commonElectricityAmount" to perFlatShare,
                        "pendingAmount" to newPending,
                        "status" to newStatus,
                        "dueLabel" to newDueLabel,
                        "billStatusDetail" to newDetail,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            // Clear commonElectricityAmount on any vacant or out-of-scope flats (e.g. Commercial when Residential-only)
            flats.filter { it.id !in targetFlatIds && it.commonElectricityAmount > 0L }
                .forEach { excludedFlat ->
                    val flatRef = db.collection("users").document(uid).collection("flats").document(excludedFlat.id)
                    val reducedPending = if (addToPending && excludedFlat.flatStatusEnum != FlatStatus.VACANT) {
                        (excludedFlat.pendingAmount - excludedFlat.commonElectricityAmount).coerceIn(0L, 10_000_000L)
                    } else {
                        excludedFlat.pendingAmount
                    }
                    batch.update(
                        flatRef,
                        mapOf(
                            "commonElectricityAmount" to 0L,
                            "pendingAmount" to reducedPending,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

            if (alsoLogExpense && propertyTotal > 0L) {
                val nowMillis = System.currentTimeMillis()
                val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(nowMillis))
                val timeStr = SimpleDateFormat("dd MMM", Locale.ENGLISH).format(Date(nowMillis))
                val safeCycle = cycleMonth.trim().ifBlank { currentCycleMonthLabel() }.take(30)
                val tagLabel = "Common Current • ${targetFlats.size} ${targetScope.label}".take(60)

                val expRef = db.collection("users").document(uid).collection("expenses").document()
                batch.set(
                    expRef,
                    mapOf(
                        "userId" to uid,
                        "propertyId" to propertyId,
                        "title" to "Common Area Current Bill",
                        "vendorName" to "DISCOM Common Meter",
                        "tagLabel" to tagLabel,
                        "category" to ExpenseCategory.UTILITIES.name,
                        "amount" to propertyTotal,
                        "dateLabel" to dateStr,
                        "sortOrderMillis" to nowMillis,
                        "paymentMode" to "Shared Tenant Bill",
                        "statusBadge" to "Added to Bills",
                        "attachmentName" to "",
                        "receiptVerified" to false,
                        "cycleMonth" to safeCycle,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val cfRef = db.collection("users").document(uid).collection("cashflows").document()
                batch.set(
                    cfRef,
                    mapOf(
                        "userId" to uid,
                        "propertyId" to propertyId,
                        "title" to "Common Area Current Bill",
                        "categoryBadge" to ExpenseCategory.UTILITIES.label,
                        "timeLabel" to timeStr,
                        "amount" to -propertyTotal,
                        "inflow" to false,
                        "proofLabel" to tagLabel,
                        "sortOrderMillis" to nowMillis,
                        "cycleMonth" to safeCycle,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(perFlatShare)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateSingleFlatMeter(
        userId: String,
        propertyId: String,
        flat: FlatUnit,
        newPrevReading: Long,
        newCurrReading: Long,
        newWaterBill: Long,
        addElectricityToPending: Boolean,
        unitThreshold: Long,
        discom: ElectricityDiscom = IndiaElectricityCatalog.ALL_INDIA_STANDARD
    ): Result<Long> {
        val docPath = "users/$userId/flats/${flat.id}"
        return try {
            val uid = requireUserId(userId)
            require(flat.id.isNotBlank()) { "Flat ID required" }
            val safePrev = newPrevReading.coerceIn(0L, 10_000_000L)
            val safeCurr = newCurrReading.coerceIn(safePrev, 10_000_000L)
            val units = (safeCurr - safePrev).coerceIn(0L, 100_000L)
            val safeWater = newWaterBill.coerceIn(0L, 1_000_000L)
            val elecBill = IndiaElectricityCatalog.calculateBill(
                discom = discom,
                units = units,
                unitCategory = flat.unitCategoryEnum
            ).totalBill.coerceIn(0L, 10_000_000L)
            val timeStr = SimpleDateFormat("hh:mm a", Locale.ENGLISH).format(Date())
            val detail = (if (units > unitThreshold) {
                "High Usage Alert: $units units (${discom.shortName})"
            } else {
                "Updated $timeStr • $units Units (${discom.shortName} ₹$elecBill)"
            }).take(120)
            // Individual tenant electricity is tracked in Tenants only and NOT added to rent pendingAmount.
            val newPending = (if (addElectricityToPending) {
                val deltaWater = (safeWater - flat.waterBillAmount).coerceAtLeast(0L)
                flat.pendingAmount + (if (flat.pendingAmount == 0L) safeWater else deltaWater)
            } else {
                flat.pendingAmount
            }).coerceIn(0L, 10_000_000L)
            val newStatus = if (newPending > 0L) FlatStatus.PENDING.name else flat.flatStatusEnum.name

            val batch = db.batch()
            val flatRef = db.collection("users").document(uid).collection("flats").document(flat.id)
            batch.update(
                flatRef,
                mapOf(
                    "prevMeterReading" to safePrev,
                    "currMeterReading" to safeCurr,
                    "unitsConsumed" to units,
                    "electricityBillAmount" to elecBill,
                    "eroName" to "${discom.shortName} • ${discom.stateName}".take(80),
                    "waterBillAmount" to safeWater,
                    "pendingAmount" to newPending,
                    "status" to newStatus,
                    "billStatusDetail" to detail,
                    "nextDueLabel" to (if (units > unitThreshold) "+${units - unitThreshold}U Over Cap" else flat.nextDueLabel).take(60),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val propRef = db.collection("users").document(uid).collection("properties").document(propertyId)
            batch.update(
                propRef,
                mapOf(
                    "lastSyncLabel" to "Today $timeStr",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(elecBill)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteFlat(userId: String, flatId: String): Result<Unit> {
        val docPath = "users/$userId/flats/$flatId"
        return try {
            val uid = requireUserId(userId)
            require(flatId.isNotBlank()) { "Flat ID must not be blank" }
            db.collection("users").document(uid).collection("flats").document(flatId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addExpense(
        userId: String,
        propertyId: String,
        title: String,
        vendorName: String,
        tagLabel: String,
        category: ExpenseCategory,
        amount: Long,
        paymentMode: String,
        attachmentName: String,
        cycleMonth: String
    ): Result<Unit> {
        val docPath = "users/$userId/expenses"
        return try {
            val uid = requireUserId(userId)
            val safeTitle = title.trim().take(100)
            require(safeTitle.isNotBlank()) { "Title is required" }
            require(amount in 1L..50000000L) { "Amount must be positive" }
            val safePaymentMode = paymentMode.trim().ifBlank { "UPI" }.take(60)

            val nowMillis = System.currentTimeMillis()
            val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(nowMillis))
            val timeStr = SimpleDateFormat("dd MMM", Locale.ENGLISH).format(Date(nowMillis))
            val hasSlip = attachmentName.isNotBlank()

            val batch = db.batch()
            val expRef = db.collection("users").document(uid).collection("expenses").document()
            batch.set(
                expRef,
                mapOf(
                    "userId" to uid,
                    "propertyId" to propertyId,
                    "title" to safeTitle,
                    "vendorName" to vendorName.trim().ifBlank { "General Vendor" }.take(80),
                    "tagLabel" to tagLabel.trim().ifBlank { "Common Area" }.take(60),
                    "category" to category.name,
                    "amount" to amount,
                    "dateLabel" to dateStr,
                    "sortOrderMillis" to nowMillis,
                    "paymentMode" to safePaymentMode,
                    "statusBadge" to if (hasSlip) "Receipt Verified" else "Logged",
                    "attachmentName" to attachmentName.trim().take(120),
                    "receiptVerified" to hasSlip,
                    "cycleMonth" to cycleMonth.trim().take(30),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val cfRef = db.collection("users").document(uid).collection("cashflows").document()
            batch.set(
                cfRef,
                mapOf(
                    "userId" to uid,
                    "propertyId" to propertyId,
                    "title" to safeTitle,
                    "categoryBadge" to category.label,
                    "timeLabel" to timeStr,
                    "amount" to -amount,
                    "inflow" to false,
                    "proofLabel" to (if (hasSlip) "Receipt Attached" else safePaymentMode).take(60),
                    "sortOrderMillis" to nowMillis,
                    "cycleMonth" to cycleMonth.trim().take(30),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateExpense(
        userId: String,
        expenseId: String,
        title: String,
        vendorName: String,
        tagLabel: String,
        category: ExpenseCategory,
        amount: Long,
        paymentMode: String
    ): Result<Unit> {
        val docPath = "users/$userId/expenses/$expenseId"
        return try {
            val uid = requireUserId(userId)
            require(expenseId.isNotBlank() && title.isNotBlank() && amount in 1L..50_000_000L) {
                "Valid expense fields required"
            }
            db.collection("users").document(uid).collection("expenses").document(expenseId)
                .update(
                    mapOf(
                        "title" to title.trim().take(100),
                        "vendorName" to vendorName.trim().ifBlank { "General Vendor" }.take(80),
                        "tagLabel" to tagLabel.trim().ifBlank { "Common Area" }.take(60),
                        "category" to category.name,
                        "amount" to amount.coerceIn(1L, 50_000_000L),
                        "paymentMode" to paymentMode.trim().ifBlank { "UPI" }.take(60),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(userId: String, expenseId: String): Result<Unit> {
        val docPath = "users/$userId/expenses/$expenseId"
        return try {
            val uid = requireUserId(userId)
            require(expenseId.isNotBlank()) { "Expense ID required" }
            db.collection("users").document(uid).collection("expenses").document(expenseId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCashFlow(userId: String, cashFlowId: String): Result<Unit> {
        val docPath = "users/$userId/cashflows/$cashFlowId"
        return try {
            val uid = requireUserId(userId)
            require(cashFlowId.isNotBlank()) { "CashFlow ID required" }
            db.collection("users").document(uid).collection("cashflows").document(cashFlowId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun attachExpenseReceipt(
        userId: String,
        expenseId: String,
        attachmentName: String
    ): Result<Unit> {
        val docPath = "users/$userId/expenses/$expenseId"
        return try {
            val uid = requireUserId(userId)
            require(expenseId.isNotBlank()) { "Expense ID required" }
            db.collection("users").document(uid).collection("expenses").document(expenseId)
                .update(
                    mapOf(
                        "attachmentName" to attachmentName.take(120),
                        "statusBadge" to "Receipt Verified",
                        "receiptVerified" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createMaintenanceRequest(
        userId: String,
        propertyId: String,
        flatId: String,
        unitLabel: String,
        title: String,
        description: String,
        category: MaintenanceCategory,
        priority: MaintenancePriority,
        assignedVendor: String,
        estimatedCost: Long
    ): Result<String> {
        val docPath = "users/$userId/maintenanceRequests"
        return try {
            val uid = requireUserId(userId)
            val safeTitle = title.trim().take(100)
            require(safeTitle.isNotBlank()) { "Repair issue title is required" }
            val safeCost = estimatedCost.coerceIn(0L, 50000000L)
            val nowMillis = System.currentTimeMillis()
            val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(nowMillis))
            val docRef = db.collection("users").document(uid)
                .collection("maintenanceRequests").document()

            docRef.set(
                mapOf(
                    "userId" to uid,
                    "propertyId" to propertyId,
                    "flatId" to flatId.trim().take(128),
                    "unitLabel" to unitLabel.trim().ifBlank { "Common Area" }.take(60),
                    "title" to safeTitle,
                    "description" to description.trim().take(500),
                    "category" to category.name,
                    "priority" to priority.name,
                    "status" to MaintenanceStatus.OPEN.name,
                    "assignedVendor" to assignedVendor.trim().take(80),
                    "estimatedCost" to safeCost,
                    "resolutionNotes" to "",
                    "reportedDateLabel" to dateStr,
                    "resolvedDateLabel" to "",
                    "sortOrderMillis" to nowMillis,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMaintenanceRequest(
        userId: String,
        requestId: String,
        flatId: String,
        unitLabel: String,
        title: String,
        description: String,
        category: MaintenanceCategory,
        priority: MaintenancePriority,
        assignedVendor: String,
        estimatedCost: Long
    ): Result<Unit> {
        val docPath = "users/$userId/maintenanceRequests/$requestId"
        return try {
            val uid = requireUserId(userId)
            val safeTitle = title.trim().take(100)
            require(requestId.isNotBlank() && safeTitle.isNotBlank()) {
                "Valid repair request details required"
            }
            val safeCost = estimatedCost.coerceIn(0L, 50000000L)
            db.collection("users").document(uid)
                .collection("maintenanceRequests").document(requestId)
                .update(
                    mapOf(
                        "flatId" to flatId.trim().take(128),
                        "unitLabel" to unitLabel.trim().ifBlank { "Common Area" }.take(60),
                        "title" to safeTitle,
                        "description" to description.trim().take(500),
                        "category" to category.name,
                        "priority" to priority.name,
                        "assignedVendor" to assignedVendor.trim().take(80),
                        "estimatedCost" to safeCost,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMaintenanceStatus(
        userId: String,
        request: MaintenanceRequest,
        newStatus: MaintenanceStatus,
        resolutionNotes: String = request.resolutionNotes,
        finalCost: Long = request.estimatedCost,
        logExpenseOnResolve: Boolean = false,
        cycleMonth: String = currentCycleMonthLabel()
    ): Result<Unit> {
        val docPath = "users/$userId/maintenanceRequests/${request.id}"
        return try {
            val uid = requireUserId(userId)
            require(request.id.isNotBlank()) { "Maintenance request ID required" }
            val safeCost = finalCost.coerceIn(0L, 50000000L)
            val nowMillis = System.currentTimeMillis()
            val resolvedDateStr = when (newStatus) {
                MaintenanceStatus.RESOLVED ->
                    SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(nowMillis))
                MaintenanceStatus.OPEN, MaintenanceStatus.IN_PROGRESS -> ""
            }
            val safeNotes = when (newStatus) {
                MaintenanceStatus.RESOLVED -> resolutionNotes.trim().take(300)
                MaintenanceStatus.OPEN, MaintenanceStatus.IN_PROGRESS -> ""
            }

            val batch = db.batch()
            val reqRef = db.collection("users").document(uid)
                .collection("maintenanceRequests").document(request.id)
            batch.update(
                reqRef,
                mapOf(
                    "status" to newStatus.name,
                    "estimatedCost" to safeCost,
                    "resolutionNotes" to safeNotes,
                    "resolvedDateLabel" to resolvedDateStr,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            if (newStatus == MaintenanceStatus.RESOLVED && logExpenseOnResolve && safeCost > 0L) {
                val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(nowMillis))
                val timeStr = SimpleDateFormat("dd MMM", Locale.ENGLISH).format(Date(nowMillis))
                val vendor = request.assignedVendor.trim().ifBlank { "${request.categoryEnum.label} Vendor" }.take(80)
                val unitTag = "${request.categoryEnum.label} • ${request.unitLabel}".take(60)
                val safeTitle = request.title.trim().take(100)
                val safeCycle = cycleMonth.trim().take(30)

                val expRef = db.collection("users").document(uid).collection("expenses").document()
                batch.set(
                    expRef,
                    mapOf(
                        "userId" to uid,
                        "propertyId" to request.propertyId,
                        "title" to safeTitle,
                        "vendorName" to vendor,
                        "tagLabel" to unitTag,
                        "category" to ExpenseCategory.MAINTENANCE.name,
                        "amount" to safeCost,
                        "dateLabel" to dateStr,
                        "sortOrderMillis" to nowMillis,
                        "paymentMode" to "Repair Settlement",
                        "statusBadge" to "Repair Resolved",
                        "attachmentName" to "",
                        "receiptVerified" to false,
                        "cycleMonth" to safeCycle,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val cfRef = db.collection("users").document(uid).collection("cashflows").document()
                batch.set(
                    cfRef,
                    mapOf(
                        "userId" to uid,
                        "propertyId" to request.propertyId,
                        "title" to safeTitle,
                        "categoryBadge" to ExpenseCategory.MAINTENANCE.label,
                        "timeLabel" to timeStr,
                        "amount" to -safeCost,
                        "inflow" to false,
                        "proofLabel" to "${request.categoryEnum.label} Repair",
                        "sortOrderMillis" to nowMillis,
                        "cycleMonth" to safeCycle,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMaintenanceRequest(userId: String, requestId: String): Result<Unit> {
        val docPath = "users/$userId/maintenanceRequests/$requestId"
        return try {
            val uid = requireUserId(userId)
            require(requestId.isNotBlank()) { "Maintenance request ID required" }
            db.collection("users").document(uid)
                .collection("maintenanceRequests").document(requestId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncTsspdclMeters(
        userId: String,
        propertyId: String,
        flats: List<FlatUnit>,
        unitThreshold: Long = 250L,
        discom: ElectricityDiscom = IndiaElectricityCatalog.ALL_INDIA_STANDARD
    ): Result<Int> {
        val docPath = "users/$userId/flats"
        return try {
            val uid = requireUserId(userId)
            val batch = db.batch()
            var updatedCount = 0
            val timeStr = SimpleDateFormat("hh:mm a", Locale.ENGLISH).format(Date())
            val boardLabel = "${discom.shortName} • ${discom.stateName}".take(80)

            flats.filter { it.flatStatusEnum != FlatStatus.VACANT && it.uscNumber.isNotBlank() }
                .forEach { flat ->
                    val units = (flat.currMeterReading - flat.prevMeterReading).coerceIn(0L, 100_000L)
                    val newElecBill = IndiaElectricityCatalog.calculateBill(
                        discom = discom,
                        units = units,
                        unitCategory = flat.unitCategoryEnum
                    ).totalBill.coerceIn(0L, 10_000_000L)
                    val newDetail = (if (units > unitThreshold) {
                        "High Usage Alert: $units units (${discom.shortName})"
                    } else {
                        "Synced $timeStr • ${discom.shortName} $units U (₹$newElecBill)"
                    }).take(120)
                    val flatRef = db.collection("users").document(uid).collection("flats").document(flat.id)
                    batch.update(
                        flatRef,
                        mapOf(
                            "unitsConsumed" to units,
                            "electricityBillAmount" to newElecBill,
                            "eroName" to boardLabel,
                            "billStatusDetail" to newDetail,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    updatedCount++
                }

            val propRef = db.collection("users").document(uid).collection("properties").document(propertyId)
            batch.update(
                propRef,
                mapOf(
                    "lastSyncLabel" to "Today $timeStr",
                    "electricityState" to discom.stateName.take(60),
                    "electricityBoardId" to discom.id.take(40),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()
            Result.success(updatedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun dispatchBill(
        userId: String,
        flatId: String,
        channel: String,
        detailOverride: String? = null
    ): Result<Unit> {
        val docPath = "users/$userId/flats/$flatId"
        return try {
            val uid = requireUserId(userId)
            require(flatId.isNotBlank()) { "Flat ID required" }
            val timeStr = SimpleDateFormat("hh:mm a", Locale.ENGLISH).format(Date())
            val statusDetail = detailOverride?.takeIf { it.isNotBlank() }
                ?: "Sent via $channel at $timeStr"
            db.collection("users").document(uid).collection("flats").document(flatId)
                .update(
                    mapOf(
                        "billDispatchStatus" to BillDispatchStatus.DELIVERED.name,
                        "billStatusDetail" to statusDetail.take(120),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun dispatchAllPendingBills(
        userId: String,
        pendingFlats: List<FlatUnit>,
        channelLabel: String = ""
    ): Result<Int> {
        val docPath = "users/$userId/flats"
        return try {
            val uid = requireUserId(userId)
            val batch = db.batch()
            var count = 0
            val timeStr = SimpleDateFormat("hh:mm a", Locale.ENGLISH).format(Date())
            val detail = if (channelLabel.isNotBlank()) {
                "Auto-sent via $channelLabel at $timeStr".take(120)
            } else {
                "Batch sent at $timeStr"
            }
            pendingFlats.forEach { flat ->
                val ref = db.collection("users").document(uid).collection("flats").document(flat.id)
                batch.update(
                    ref,
                    mapOf(
                        "billDispatchStatus" to BillDispatchStatus.DELIVERED.name,
                        "billStatusDetail" to detail,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                count++
            }
            if (count > 0) {
                batch.commit().await()
            }
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun generateCycleBills(
        userId: String,
        propertyId: String,
        newCycleMonth: String,
        occupiedFlats: List<FlatUnit>
    ): Result<Int> {
        val docPath = "users/$userId/properties/$propertyId"
        return try {
            val uid = requireUserId(userId)
            val batch = db.batch()
            val safeCycleMonth = newCycleMonth.trim().ifBlank { currentCycleMonthLabel() }.take(30)
            val propRef = db.collection("users").document(uid).collection("properties").document(propertyId)
            batch.update(
                propRef,
                mapOf(
                    "cycleMonth" to safeCycleMonth,
                    "autoDispatchMonth" to safeCycleMonth,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            var count = 0
            occupiedFlats.filter { it.flatStatusEnum != FlatStatus.VACANT }.forEach { flat ->
                val applyRentIncrease = flat.nextMonthRentIncrease > 0L &&
                    AutoCycleBillScheduler.isCycleAtOrAfter(safeCycleMonth, flat.rentIncreaseEffectiveMonth)
                val appliedIncrease = if (applyRentIncrease) {
                    flat.nextMonthRentIncrease.coerceIn(0L, 10_000_000L)
                } else {
                    0L
                }
                val effectiveMonthlyRent = (flat.monthlyRent + appliedIncrease).coerceIn(0L, 10_000_000L)
                val cycleCharge = effectiveMonthlyRent + flat.effectiveCommonElectricityForBill + flat.waterBillAmount
                val adjustedFromAdvance = (cycleCharge - flat.advanceAmount).coerceAtLeast(0L)
                val remainingAdvance = (flat.advanceAmount - cycleCharge).coerceIn(0L, 10_000_000L)
                val newPending = (flat.pendingAmount + adjustedFromAdvance).coerceIn(0L, 10_000_000L)
                val newStatus = when {
                    newPending > 0L -> FlatStatus.PENDING.name
                    remainingAdvance > 0L -> FlatStatus.ADVANCE.name
                    else -> FlatStatus.PAID.name
                }
                val dueDay = RentDueCalculator.parseRentDueDay(flat.nextDueLabel)
                val billDetail = if (applyRentIncrease) {
                    "Generated for $safeCycleMonth (+₹$appliedIncrease rent applied)"
                } else {
                    "Generated for $safeCycleMonth"
                }
                val flatRef = db.collection("users").document(uid).collection("flats").document(flat.id)
                val flatUpdates = mutableMapOf<String, Any>(
                    "monthlyRent" to effectiveMonthlyRent,
                    "status" to newStatus,
                    "pendingAmount" to newPending,
                    "advanceAmount" to remainingAdvance,
                    "dueLabel" to (if (newPending > 0L) "$safeCycleMonth Bill Due" else "Covered by Advance").take(80),
                    "nextDueLabel" to RentDueCalculator.formatDueLabelForDay(dueDay).take(60),
                    "billDispatchStatus" to BillDispatchStatus.PENDING_SEND.name,
                    "billStatusDetail" to billDetail.take(120),
                    "electricityBillPaid" to false,
                    "electricityPaymentDetail" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (applyRentIncrease) {
                    flatUpdates["nextMonthRentIncrease"] = 0L
                    flatUpdates["rentIncreaseEffectiveMonth"] = ""
                }
                batch.update(flatRef, flatUpdates)
                count++
            }
            batch.commit().await()
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePropertyToggles(
        userId: String,
        propertyId: String,
        autoDispatchEnabled: Boolean? = null,
        slabAlertEnabled: Boolean? = null,
        whatsappApiActive: Boolean? = null,
        smsGatewayActive: Boolean? = null,
        cycleMonth: String? = null,
        autoDispatchDay: Int? = null,
        autoDispatchMonth: String? = null
    ): Result<Unit> {
        val docPath = "users/$userId/properties/$propertyId"
        return try {
            val uid = requireUserId(userId)
            require(propertyId.isNotBlank()) { "Property ID required" }
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (autoDispatchEnabled != null) updates["autoDispatchEnabled"] = autoDispatchEnabled
            if (slabAlertEnabled != null) updates["slabAlertEnabled"] = slabAlertEnabled
            if (whatsappApiActive != null) updates["whatsappApiActive"] = whatsappApiActive
            if (smsGatewayActive != null) updates["smsGatewayActive"] = smsGatewayActive
            if (cycleMonth != null) updates["cycleMonth"] = cycleMonth.trim().take(30)
            if (autoDispatchDay != null) updates["autoDispatchDay"] = autoDispatchDay.coerceIn(1, 31)
            if (autoDispatchMonth != null) updates["autoDispatchMonth"] = autoDispatchMonth.trim().take(30)

            db.collection("users").document(uid).collection("properties").document(propertyId)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePropertyDetails(
        userId: String,
        propertyId: String,
        name: String,
        subTitle: String,
        address: String,
        monthlyBudget: Long,
        rentTarget: Long,
        unitAlertThreshold: Long,
        upiId: String,
        propertyUnitType: PropertyUnitType? = null
    ): Result<Unit> {
        val docPath = "users/$userId/properties/$propertyId"
        return try {
            val uid = requireUserId(userId)
            require(propertyId.isNotBlank() && name.isNotBlank()) { "Property name required" }
            val updates = buildMap<String, Any> {
                put("name", name.trim().take(80))
                put("subTitle", subTitle.trim().ifBlank { name.trim() }.take(80))
                put("address", address.trim().take(120))
                put("monthlyBudget", monthlyBudget.coerceIn(0L, 100_000_000L))
                put("rentTarget", rentTarget.coerceIn(0L, 100_000_000L))
                put("unitAlertThreshold", unitAlertThreshold.coerceIn(1L, 10000L))
                put("upiId", upiId.trim().take(80))
                if (propertyUnitType != null) {
                    put("propertyUnitType", propertyUnitType.name)
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("users").document(uid).collection("properties").document(propertyId)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addProperty(
        userId: String,
        name: String,
        subTitle: String,
        address: String,
        monthlyBudget: Long,
        rentTarget: Long,
        upiId: String = "",
        propertyUnitType: PropertyUnitType = PropertyUnitType.BOTH
    ): Result<String> {
        val docPath = "users/$userId/properties"
        return try {
            val uid = requireUserId(userId)
            val safeName = name.trim().take(80)
            require(safeName.isNotBlank()) { "Property name required" }
            val nowMonth = SimpleDateFormat("MMM yyyy", Locale.ENGLISH).format(Date())
            val docRef = db.collection("users").document(uid).collection("properties").document()
            val detectedDiscom = IndiaElectricityCatalog.resolveForProperty(
                PropertyConfig(name = safeName, subTitle = subTitle, address = address)
            )
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "name" to safeName,
                    "subTitle" to subTitle.trim().ifBlank { safeName }.take(80),
                    "address" to address.trim().take(120),
                    "cycleMonth" to nowMonth,
                    "monthlyBudget" to monthlyBudget.coerceIn(0L, 100_000_000L),
                    "rentTarget" to rentTarget.coerceIn(0L, 100_000_000L),
                    "autoDispatchEnabled" to true,
                    "slabAlertEnabled" to true,
                    "unitAlertThreshold" to 250L,
                    "whatsappApiActive" to true,
                    "smsGatewayActive" to true,
                    "tsspdclSyncActive" to true,
                    "lastSyncLabel" to "Not synced yet",
                    "upiId" to upiId.trim().take(80),
                    "commonCurrentBillTotal" to 0L,
                    "commonCurrentBillSplitEqual" to true,
                    "electricityState" to detectedDiscom.stateName.take(60),
                    "electricityBoardId" to detectedDiscom.id.take(40),
                    "commonMeterConsumerNo" to "",
                    "autoDispatchDay" to 1L,
                    "autoDispatchMonth" to nowMonth,
                    "propertyUnitType" to propertyUnitType.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Persists a brand-new user's first property during onboarding.
     * Updates the auto-bootstrapped `prop_default` document in place when present so no
     * placeholder "My Property" remains, or creates `prop_default` directly if bootstrap
     * has not yet completed.
     */
    suspend fun saveInitialProperty(
        userId: String,
        name: String,
        subTitle: String,
        address: String,
        monthlyBudget: Long,
        rentTarget: Long,
        upiId: String = "",
        propertyUnitType: PropertyUnitType = PropertyUnitType.BOTH
    ): Result<String> {
        val propertyId = "prop_default"
        val docPath = "users/$userId/properties/$propertyId"
        return try {
            val uid = requireUserId(userId)
            val safeName = name.trim().take(80)
            require(safeName.isNotBlank()) { "Property name required" }
            val safeSubTitle = subTitle.trim().ifBlank { safeName }.take(80)
            val safeAddress = address.trim().take(120)
            val safeBudget = monthlyBudget.coerceIn(0L, 100_000_000L)
            val safeTarget = rentTarget.coerceIn(0L, 100_000_000L)
            val safeUpi = upiId.trim().take(80)
            val nowMonth = currentCycleMonthLabel()
            val detectedDiscom = IndiaElectricityCatalog.resolveForProperty(
                PropertyConfig(name = safeName, subTitle = safeSubTitle, address = safeAddress)
            )

            val docRef = db.collection("users").document(uid).collection("properties").document(propertyId)
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                docRef.update(
                    mapOf(
                        "name" to safeName,
                        "subTitle" to safeSubTitle,
                        "address" to safeAddress,
                        "monthlyBudget" to safeBudget,
                        "rentTarget" to safeTarget,
                        "upiId" to safeUpi,
                        "propertyUnitType" to propertyUnitType.name,
                        "electricityState" to detectedDiscom.stateName.take(60),
                        "electricityBoardId" to detectedDiscom.id.take(40),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to safeName,
                        "subTitle" to safeSubTitle,
                        "address" to safeAddress,
                        "cycleMonth" to nowMonth,
                        "monthlyBudget" to safeBudget,
                        "rentTarget" to safeTarget,
                        "autoDispatchEnabled" to true,
                        "slabAlertEnabled" to true,
                        "unitAlertThreshold" to 250L,
                        "whatsappApiActive" to true,
                        "smsGatewayActive" to true,
                        "tsspdclSyncActive" to true,
                        "lastSyncLabel" to "Not synced yet",
                        "upiId" to safeUpi,
                        "commonCurrentBillTotal" to 0L,
                        "commonCurrentBillSplitEqual" to true,
                        "electricityState" to detectedDiscom.stateName.take(60),
                        "electricityBoardId" to detectedDiscom.id.take(40),
                        "commonMeterConsumerNo" to "",
                        "autoDispatchDay" to 1L,
                        "autoDispatchMonth" to nowMonth,
                        "propertyUnitType" to propertyUnitType.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(propertyId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProperty(
        userId: String,
        propertyId: String,
        recreateDefaultIfLast: Boolean = false
    ): Result<Unit> {
        val docPath = "users/$userId/properties/$propertyId"
        return try {
            val uid = requireUserId(userId)
            require(propertyId.isNotBlank()) { "Property ID required" }

            val userRef = db.collection("users").document(uid)
            val refsToDelete = mutableListOf(
                userRef.collection("properties").document(propertyId)
            )
            val childCollections = listOf(
                "flats",
                "expenses",
                "cashflows",
                "pastTenants",
                "maintenanceRequests"
            )
            for (collectionName in childCollections) {
                val snap = userRef.collection(collectionName)
                    .whereEqualTo("propertyId", propertyId)
                    .get()
                    .await()
                snap.documents.forEach { doc -> refsToDelete.add(doc.reference) }
            }

            // Respect Firestore's 500-operation write batch limit
            refsToDelete.chunked(450).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { ref -> batch.delete(ref) }
                batch.commit().await()
            }

            if (recreateDefaultIfLast) {
                val remaining = userRef.collection("properties").limit(1).get().await()
                if (remaining.isEmpty) {
                    ensureCleanInitialSetup(uid)
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateElectricityBoard(
        userId: String,
        propertyId: String,
        discom: ElectricityDiscom
    ): Result<Unit> {
        val docPath = "users/$userId/properties/$propertyId"
        return try {
            val uid = requireUserId(userId)
            require(propertyId.isNotBlank()) { "Property ID required" }
            db.collection("users").document(uid).collection("properties").document(propertyId)
                .update(
                    mapOf(
                        "electricityState" to discom.stateName.take(60),
                        "electricityBoardId" to discom.id.take(40),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun calculateElectricityBill(
        discom: ElectricityDiscom,
        units: Long,
        unitCategory: UnitCategory = UnitCategory.RESIDENTIAL
    ): Long = IndiaElectricityCatalog.calculateBill(discom, units, unitCategory).totalBill

    suspend fun updateTenantWhatsAppConfig(
        userId: String,
        flatId: String,
        countryCode: String,
        mobileNumber: String,
        notificationConsent: Boolean,
        existingTenantPhone: String = "",
        notificationsEnabled: Boolean = notificationConsent,
        sendBills: Boolean? = null,
        sendReminders: Boolean? = null,
        sendReceipts: Boolean? = null
    ): Result<Unit> {
        val docPath = "users/$userId/flats/$flatId"
        return try {
            val uid = requireUserId(userId)
            require(flatId.isNotBlank()) { "Tenant unit ID is required" }

            val normalizedCode = WhatsAppBillingFormatter.normalizeCountryCode(countryCode).take(8)
            val cleanedNumber = mobileNumber.trim().take(20)
            if (notificationConsent || cleanedNumber.isNotBlank()) {
                val validation = WhatsAppBillingFormatter.validatePhone(cleanedNumber, normalizedCode)
                require(validation.valid) {
                    validation.errorMessage.ifBlank { "Enter a valid WhatsApp mobile number" }
                }
            }

            val safeNotificationsEnabled = notificationConsent && notificationsEnabled
            val updates = mutableMapOf<String, Any>(
                "whatsappCountryCode" to normalizedCode,
                "whatsappNumber" to cleanedNumber,
                "whatsappOptIn" to notificationConsent,
                "whatsappNotificationsEnabled" to safeNotificationsEnabled,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (sendBills != null) updates["whatsappSendBills"] = sendBills
            if (sendReminders != null) updates["whatsappSendReminders"] = sendReminders
            if (sendReceipts != null) updates["whatsappSendReceipts"] = sendReceipts
            if (existingTenantPhone.isBlank() && cleanedNumber.isNotBlank()) {
                updates["tenantPhone"] = cleanedNumber.take(30)
            }

            db.collection("users").document(uid).collection("flats").document(flatId)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveWhatsAppAutomationConfig(
        userId: String,
        config: WhatsAppAutomationConfig
    ): Result<Unit> {
        val docPath = "users/$userId/whatsappAutomationConfig/settings"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid)
                .collection("whatsappAutomationConfig").document("settings")
            val existing = docRef.get().await()

            val safeBillGenDay = config.billGenerationDay.coerceIn(1, 28)
            val safeBillSendDay = config.billSendDay.coerceIn(1, 28)
            val safePayRemDay = config.paymentReminderDay.coerceIn(1, 28)
            val safeOverdueDay = config.overdueReminderDay.coerceIn(1, 28)
            val safeTz = config.timezone.trim().ifBlank { "Asia/Kolkata" }.take(40)
            val safeTestPhone = config.testPhoneNumber.trim().take(24)
            val safeBillTpl = config.billTemplateName.trim().ifBlank { "rental_monthly_bill_pdf" }.take(80)
            val safeRemTpl = config.reminderTemplateName.trim().ifBlank { "rental_payment_reminder" }.take(80)
            val safeOverdueTpl = config.overdueTemplateName.trim().ifBlank { "rental_overdue_reminder" }.take(80)
            val safeConfTpl = config.confirmationTemplateName.trim().ifBlank { "rental_payment_confirmation" }.take(80)
            val safeLang = config.templateLanguageCode.trim().ifBlank { "en" }.take(16)
            val safeUrl = config.effectiveFunctionsBaseUrl.take(200)
            val safeVarOrder = config.effectiveTemplateVariablesOrder.take(15)
            val safeVarLabels = DEFAULT_TEMPLATE_VARIABLE_LABELS.keys.associateWith { key ->
                config.effectiveLabelFor(key).take(40)
            }
            val safeVarDefaults = DEFAULT_TEMPLATE_VARIABLE_DEFAULTS.keys.associateWith { key ->
                config.effectiveDefaultFor(key).take(60)
            }
            val safeCurrency = config.effectiveCurrencySymbol.take(8)
            val safeGreeting = config.effectiveGreetingPrefix.take(40)
            val safeFooter = config.effectiveFooterText.take(300)

            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "automationEnabled" to config.automationEnabled,
                        "timezone" to safeTz,
                        "billGenerationDay" to safeBillGenDay,
                        "billSendDay" to safeBillSendDay,
                        "paymentReminderDay" to safePayRemDay,
                        "overdueReminderDay" to safeOverdueDay,
                        "testMode" to config.testMode,
                        "testPhoneNumber" to safeTestPhone,
                        "billTemplateName" to safeBillTpl,
                        "reminderTemplateName" to safeRemTpl,
                        "overdueTemplateName" to safeOverdueTpl,
                        "confirmationTemplateName" to safeConfTpl,
                        "templateLanguageCode" to safeLang,
                        "functionsBaseUrl" to safeUrl,
                        "templateVariablesOrder" to safeVarOrder,
                        "templateVariableLabels" to safeVarLabels,
                        "templateVariableDefaults" to safeVarDefaults,
                        "templateCurrencySymbol" to safeCurrency,
                        "templateGreetingPrefix" to safeGreeting,
                        "templateFooterText" to safeFooter,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "automationEnabled" to config.automationEnabled,
                        "timezone" to safeTz,
                        "billGenerationDay" to safeBillGenDay,
                        "billSendDay" to safeBillSendDay,
                        "paymentReminderDay" to safePayRemDay,
                        "overdueReminderDay" to safeOverdueDay,
                        "testMode" to config.testMode,
                        "testPhoneNumber" to safeTestPhone,
                        "billTemplateName" to safeBillTpl,
                        "reminderTemplateName" to safeRemTpl,
                        "overdueTemplateName" to safeOverdueTpl,
                        "confirmationTemplateName" to safeConfTpl,
                        "templateLanguageCode" to safeLang,
                        "functionsBaseUrl" to safeUrl,
                        "templateVariablesOrder" to safeVarOrder,
                        "templateVariableLabels" to safeVarLabels,
                        "templateVariableDefaults" to safeVarDefaults,
                        "templateCurrencySymbol" to safeCurrency,
                        "templateGreetingPrefix" to safeGreeting,
                        "templateFooterText" to safeFooter,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Generates deterministic monthly bill records (`${monthKey}_${flatId}`) in Firestore
     * without duplicating existing bills.
     */
    suspend fun ensureMonthlyBillsForProperty(
        userId: String,
        property: PropertyConfig,
        flats: List<FlatUnit>,
        billingMonth: String
    ): Result<Pair<Int, Int>> {
        val docPath = "users/$userId/monthlyBills"
        return try {
            val uid = requireUserId(userId)
            val safeMonth = billingMonth.trim().ifBlank { property.cycleMonth.ifBlank { currentCycleMonthLabel() } }.take(30)
            val monthKey = WhatsAppBillingFormatter.normalizeMonthKey(safeMonth)
            val occupied = flats.filter { it.flatStatusEnum != FlatStatus.VACANT && it.tenantName.isNotBlank() }
            val billsCol = db.collection("users").document(uid).collection("monthlyBills")
            var created = 0
            var reused = 0

            for (flat in occupied) {
                val billId = "${monthKey}_${flat.id}"
                val billRef = billsCol.document(billId)
                val snap = billRef.get().await()
                if (snap.exists()) {
                    reused += 1
                    continue
                }
                val b = WhatsAppBillingFormatter.computeBreakdown(flat, property, safeMonth)
                val fileName = RentBillPdfGenerator.buildBillFileName(flat, monthKey)
                val storagePath = "users/$uid/bills/$monthKey/${flat.id}.pdf"
                billRef.set(
                    mapOf(
                        "userId" to uid,
                        "propertyId" to property.id,
                        "propertyName" to b.propertyName.take(80),
                        "flatId" to flat.id,
                        "flatNumber" to flat.flatNumber.take(20),
                        "tenantName" to flat.tenantName.take(80),
                        "billingMonth" to b.billingMonth.take(30),
                        "monthKey" to monthKey.take(16),
                        "monthlyRent" to b.monthlyRent.coerceIn(0L, 10_000_000L),
                        "electricityAmount" to b.electricity.coerceIn(0L, 10_000_000L),
                        "maintenanceAmount" to b.maintenance.coerceIn(0L, 10_000_000L),
                        "previousBalance" to b.previousBalance.coerceIn(0L, 10_000_000L),
                        "totalAmount" to b.totalAmount.coerceIn(0L, 50_000_000L),
                        "dueDateLabel" to b.dueDate.take(60),
                        "paid" to flat.isRentSettled,
                        "pdfFileName" to fileName.take(160),
                        "storagePath" to storagePath.take(240),
                        "generatedAtMillis" to System.currentTimeMillis(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                created += 1
            }
            Result.success(created to reused)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    data class FlatPaymentInitState(
        val status: String,
        val pendingAmount: Long,
        val dueLabel: String,
        val billDispatchStatus: String,
        val billStatusDetail: String
    )

    companion object {
        /**
         * Guarantees that newly added or onboarded occupied flats/shops always begin as
         * Rent Pending (never falsely PAID/Settled) until rent is received manually or via UPI.
         */
        fun resolveFlatPaymentStateOnSave(
            isVacant: Boolean,
            isNewOrOnboardingFromVacant: Boolean,
            existingAlreadySettled: Boolean,
            existingAdvanceAmount: Long,
            existingDueLabel: String,
            existingBillDispatchStatus: String,
            existingBillStatusDetail: String,
            enteredPendingAmount: Long,
            computedTotalBill: Long
        ): FlatPaymentInitState {
            if (isVacant) {
                return FlatPaymentInitState(
                    status = FlatStatus.VACANT.name,
                    pendingAmount = 0L,
                    dueLabel = "Ready to move-in",
                    billDispatchStatus = BillDispatchStatus.PAID.name,
                    billStatusDetail = "Vacant unit"
                )
            }
            val safeEnteredPending = enteredPendingAmount.coerceIn(0L, 10_000_000L)
            if (safeEnteredPending > 0L) {
                return FlatPaymentInitState(
                    status = FlatStatus.PENDING.name,
                    pendingAmount = safeEnteredPending,
                    dueLabel = "Rent pending • ₹$safeEnteredPending",
                    billDispatchStatus = BillDispatchStatus.PENDING_SEND.name,
                    billStatusDetail = "Rent pending • Collect manually or via UPI"
                )
            }
            if (!isNewOrOnboardingFromVacant && existingAlreadySettled) {
                val settledStatus = if (existingAdvanceAmount > 0L) FlatStatus.ADVANCE.name else FlatStatus.PAID.name
                return FlatPaymentInitState(
                    status = settledStatus,
                    pendingAmount = 0L,
                    dueLabel = existingDueLabel.ifBlank { "Settled" },
                    billDispatchStatus = existingBillDispatchStatus.ifBlank { BillDispatchStatus.PAID.name },
                    billStatusDetail = existingBillStatusDetail.ifBlank { "Rent settled" }
                )
            }
            val initialPending = computedTotalBill.coerceIn(0L, 10_000_000L)
            return FlatPaymentInitState(
                status = FlatStatus.PENDING.name,
                pendingAmount = initialPending,
                dueLabel = if (initialPending > 0L) "Rent pending • ₹$initialPending" else "Rent pending",
                billDispatchStatus = BillDispatchStatus.PENDING_SEND.name,
                billStatusDetail = "Rent pending • Collect manually or via UPI"
            )
        }

        fun filterFlatsForCommonBillScope(
            flats: List<FlatUnit>,
            scope: CommonBillTargetScope
        ): List<FlatUnit> {
            val occupied = flats.filter { it.flatStatusEnum != FlatStatus.VACANT }
            return when (scope) {
                CommonBillTargetScope.ALL -> occupied
                CommonBillTargetScope.RESIDENTIAL -> occupied.filter { it.unitCategoryEnum == UnitCategory.RESIDENTIAL }
                CommonBillTargetScope.COMMERCIAL -> occupied.filter { it.unitCategoryEnum == UnitCategory.COMMERCIAL }
            }
        }

        fun computeCommonCurrentPerFlat(
            amountInput: Long,
            occupiedCount: Int,
            splitEqually: Boolean
        ): Long {
            val safe = amountInput.coerceAtLeast(0L)
            if (safe == 0L || occupiedCount <= 0) return 0L
            return if (splitEqually) {
                (safe.toDouble() / occupiedCount.toDouble()).roundToLong()
            } else {
                safe
            }
        }

        private val LEGACY_SEED_FLAT_IDS = setOf(
            "flat_01", "flat_1_1", "flat_302", "flat_02", "flat_2_1", "flat_04",
            "flat_104", "flat_201", "flat_202", "flat_102", "flat_103", "flat_203", "flat_301"
        )
        private val LEGACY_SEED_EXPENSE_IDS = setOf(
            "exp_bescom", "exp_motor", "exp_guard", "exp_sweeper", "exp_lift", "exp_cctv"
        )
        private val LEGACY_SEED_CASHFLOW_IDS = setOf(
            "cf_meera", "cf_bescom", "cf_valve", "cf_ramesh"
        )
    }
}
