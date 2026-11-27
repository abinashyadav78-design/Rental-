package com.example.data

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

fun formatFirestoreErrorMessage(exception: Throwable, fallback: String): String {
    val firestoreError = generateSequence(exception) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    return when (firestoreError?.code) {
        FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ->
            "Cloud sync quota temporarily reached (Error 8). Please wait a moment and tap Retry Sync."
        FirebaseFirestoreException.Code.UNAVAILABLE ->
            "Unable to reach cloud ledger. Check your internet connection and tap Retry Sync."
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
            "Cloud sync timed out. Please check your connection and try again."
        FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "Permission denied while syncing ledger data. Verify your Google account sign-in or input bounds."
        FirebaseFirestoreException.Code.UNAUTHENTICATED ->
            "Your sign-in session expired. Open Account Options to sign in with Google again."
        else -> firestoreError?.localizedMessage?.takeIf { it.isNotBlank() }
            ?: exception.localizedMessage?.takeIf { it.isNotBlank() }
            ?: fallback
    }
}
