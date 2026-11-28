package com.example.data.remote

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import org.json.JSONObject

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE
}

data class FirestoreErrorInfo(
    val error: String,
    val operationType: OperationType,
    val path: String?,
    val authInfo: AuthDebugInfo
) {
    data class AuthDebugInfo(
        val userId: String?,
        val email: String?,
        val emailVerified: Boolean?
    )

    fun toJsonString(): String = JSONObject().apply {
        put("error", error)
        put("operationType", operationType.name)
        put("path", path ?: JSONObject.NULL)
        put("authInfo", JSONObject().apply {
            put("userId", authInfo.userId ?: JSONObject.NULL)
            put("email", authInfo.email ?: JSONObject.NULL)
            put("emailVerified", authInfo.emailVerified ?: JSONObject.NULL)
        })
    }.toString()
}

fun handleFirestoreError(
    e: Throwable,
    operationType: OperationType,
    path: String?
): Nothing {
    val user = runCatching { Firebase.auth.currentUser }.getOrNull()
    val info = FirestoreErrorInfo(
        error = e.message ?: "Unknown Firestore error",
        operationType = operationType,
        path = path,
        authInfo = FirestoreErrorInfo.AuthDebugInfo(
            userId = user?.uid,
            email = user?.email,
            emailVerified = user?.isEmailVerified
        )
    )
    val errMsg = info.toJsonString()
    Log.e("FirestoreError", errMsg, e)
    throw if (e is FirebaseFirestoreException) e else RuntimeException(errMsg, e)
}
