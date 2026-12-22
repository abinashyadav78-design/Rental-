package com.example.data

import com.example.data.model.AutoPayMethod
import com.example.data.model.DEFAULT_RAZORPAY_PAYMENT_LINK
import com.example.data.model.PaymentGatewayConfig
import com.example.data.model.PaymentGatewayMode
import com.example.data.model.SubscriptionPaymentRecord
import com.example.data.model.SubscriptionRecord
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Firestore repository for owner Payment Gateway configuration, server-verified Subscriptions,
 * and AutoPay billing receipts. Always receives the named Firestore database instance.
 */
class PaymentSubscriptionRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in before accessing payment settings.")
        check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user access." }
        return uid
    }

    fun observePaymentGatewayConfig(userId: String): Flow<PaymentGatewayConfig> =
        db.collection("users").document(userId)
            .collection("paymentGatewayConfig")
            .document("settings")
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(
                        PaymentGatewayConfig::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: PaymentGatewayConfig(userId = userId)
                } else {
                    PaymentGatewayConfig(userId = userId)
                }
            }

    fun observeActiveSubscription(userId: String): Flow<SubscriptionRecord?> =
        db.collection("users").document(userId)
            .collection("subscriptions")
            .document("active")
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(
                        SubscriptionRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else {
                    null
                }
            }

    fun observeSubscriptionPayments(userId: String): Flow<List<SubscriptionPaymentRecord>> =
        db.collection("users").document(userId)
            .collection("subscriptionPayments")
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        SubscriptionPaymentRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.sortedByDescending { it.paidAtMillis }
            }

    suspend fun savePaymentGatewayConfig(
        userId: String,
        mode: PaymentGatewayMode,
        autoPayDefaultEnabled: Boolean,
        preferredAutoPayMethod: AutoPayMethod,
        functionsBaseUrl: String,
        monthlyPlanId: String,
        quarterlyPlanId: String,
        halfYearlyPlanId: String,
        yearlyPlanId: String,
        monthlyPriceInr: Long,
        quarterlyPriceInr: Long,
        halfYearlyPriceInr: Long,
        yearlyPriceInr: Long
    ): Result<Unit> {
        val docPath = "users/$userId/paymentGatewayConfig/settings"
        return try {
            val uid = requireUserId(userId)
            val cleanUrl = functionsBaseUrl.trim().trimEnd('/').ifBlank {
                DEFAULT_RAZORPAY_PAYMENT_LINK
            }
            if (cleanUrl.isNotBlank() && !PaymentGatewayClient.isValidFunctionsHttpsBaseUrl(cleanUrl)) {
                return Result.failure(
                    IllegalArgumentException("Functions Base URL must be a valid public HTTPS URL.")
                )
            }

            val ref = db.collection("users").document(uid)
                .collection("paymentGatewayConfig")
                .document("settings")

            val commonFields = mapOf(
                "provider" to "RAZORPAY",
                "mode" to mode.name,
                "currency" to "INR",
                "autoPayDefaultEnabled" to autoPayDefaultEnabled,
                "preferredAutoPayMethod" to preferredAutoPayMethod.name,
                "functionsBaseUrl" to cleanUrl.take(200),
                "monthlyPlanId" to monthlyPlanId.trim().take(80),
                "quarterlyPlanId" to quarterlyPlanId.trim().take(80),
                "halfYearlyPlanId" to halfYearlyPlanId.trim().take(80),
                "yearlyPlanId" to yearlyPlanId.trim().take(80),
                "monthlyPriceInr" to monthlyPriceInr.coerceIn(1L, 1_000_000L),
                "quarterlyPriceInr" to quarterlyPriceInr.coerceIn(1L, 1_000_000L),
                "halfYearlyPriceInr" to halfYearlyPriceInr.coerceIn(1L, 1_000_000L),
                "yearlyPriceInr" to yearlyPriceInr.coerceIn(1L, 1_000_000L),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val existing = ref.get().await()
            if (!existing.exists()) {
                ref.set(
                    commonFields + mapOf(
                        "userId" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(commonFields).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
