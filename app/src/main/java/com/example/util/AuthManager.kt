package com.example.util

import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object AuthManager {
    suspend fun signInWithGoogle(context: Context): Result<com.google.firebase.auth.FirebaseUser?> {
        return try {
            val webClientId = context.getString(R.string.default_web_client_id)
            val googleIdOption = GetSignInWithGoogleOption.Builder(webClientId)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val credentialManager = CredentialManager.create(context)
            val result = credentialManager.getCredential(context, request)
            val credential = result.credential

            if (credential is androidx.credentials.CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val authCredential: AuthCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
                
                val user = suspendCancellableCoroutine { continuation ->
                    Firebase.auth.signInWithCredential(authCredential)
                        .addOnSuccessListener { authResult ->
                            continuation.resume(authResult.user)
                        }
                        .addOnFailureListener { exception ->
                            continuation.resumeWithException(exception)
                        }
                }
                Result.success(user)
            } else {
                Result.failure(Exception("Credencial de Google no válida"))
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("AuthManager", "El inicio de sesión fue cancelado por el usuario", e)
            Result.failure(e)
        } catch (e: Exception) {
            Log.e("AuthManager", "Error en inicio de sesión con Google", e)
            Result.failure(e)
        }
    }

    suspend fun signOut() {
        try {
            withContext(NonCancellable) {
                Firebase.auth.signOut()
            }
        } catch (e: Exception) {
            Log.e("AuthManager", "Error al cerrar sesión", e)
        }
    }
}
