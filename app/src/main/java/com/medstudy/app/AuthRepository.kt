package com.medstudy.app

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
    fun logout() {
        auth.signOut()
    }
}