package com.medstudy.app

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

class ProfileRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    suspend fun saveProfile(
        userId: String,
        profile: UserProfile
    ) {
        require(userId.isNotBlank()) {
            "Foydalanuvchi tizimga kirmagan"
        }

        require(profile.fullName.isNotBlank() && profile.fullName.length <= 100) { "Ismni tekshiring" }
        require(profile.university.length <= 180 && profile.course.length <= 30) { "Profil maydonlari juda uzun" }
        require(profile.avatarEmoji in MedStudyAvatars.options) {
            "Noto‘g‘ri avatar tanlangan"
        }

        db.collection("users")
            .document(userId)
            .set(
                mapOf(
                    "fullName" to profile.fullName,
                    "university" to profile.university,
                    "course" to profile.course,
                    "avatarEmoji" to profile.avatarEmoji
                ), SetOptions.merge()
            )
            .await()
    }

    suspend fun getProfile(userId: String): UserProfile? {
        val document = db.collection("users")
            .document(userId)
            .get()
            .await()

        if (!document.exists()) return null

        val avatar = document.getString("avatarEmoji") ?: "🧑‍⚕️"

        return UserProfile(
            fullName = document.getString("fullName") ?: "",
            university = document.getString("university") ?: "",
            course = document.getString("course") ?: "",
            avatarEmoji = MedStudyAvatars.normalize(avatar)
        )
    }
}