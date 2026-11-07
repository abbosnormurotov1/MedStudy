package com.medstudy.app

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.GoogleAuthProvider

import com.google.firebase.auth.FirebaseAuth
import android.util.Patterns
import kotlinx.coroutines.tasks.await

class AuthRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    val currentUser
        get() = auth.currentUser

    suspend fun register(
        email: String,
        password: String
    ) {
        require(Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) {
            "To‘g‘ri email manzilini kiriting"
        }
        require(password.length >= 6) {
            "Parol kamida 6 ta belgidan iborat bo‘lishi kerak"
        }

        auth.createUserWithEmailAndPassword(
            email.trim(),
            password
        ).await()
    }

    suspend fun login(
        email: String,
        password: String
    ) {
        require(Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) {
            "To‘g‘ri email manzilini kiriting"
        }
        require(password.isNotBlank()) {
            "Parolni kiriting"
        }

        auth.signInWithEmailAndPassword(
            email.trim(),
            password
        ).await()
    }

    suspend fun resetPassword(email: String) {
        require(Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) { "To‘g‘ri email manzilini kiriting" }
        auth.sendPasswordResetEmail(email.trim()).await()
    }
    /**
     * Sign in with Google: Android shows its account sheet, the chosen account's ID token is exchanged for a
     * Firebase session. Needs the Web client ID that google-services.json provides once the Google provider is
     * enabled in Firebase; without it [GoogleSignInUnavailableException] is thrown.
     */
    suspend fun signInWithGoogle(activity: Context) {
        val clientId = googleWebClientId(activity) ?: throw GoogleSignInUnavailableException()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(clientId).build())
            .build()
        val credential = CredentialManager.create(activity).getCredential(activity, request).credential
        if (credential !is CustomCredential || credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL)
            throw GoogleSignInUnavailableException()
        val google = GoogleIdTokenCredential.createFrom(credential.data)
        auth.signInWithCredential(GoogleAuthProvider.getCredential(google.idToken, null)).await()
    }

    fun logout() {
        auth.signOut()
    }
}

/** Google sign-in is not configured yet (no Web client ID in google-services.json). */
class GoogleSignInUnavailableException : Exception("Google sign-in is not configured")

/** The Web client ID generated from google-services.json, or null while the Google provider is not enabled. */
fun googleWebClientId(context: Context): String? {
    val id = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
    return if (id == 0) null else context.getString(id).takeIf { it.isNotBlank() }
}
