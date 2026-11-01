package com.medstudy.app

data class UserProfile(
    val fullName: String = "",
    val university: String = "",
    val course: String = "",
    val avatarEmoji: String = "portrait_1")

object MedStudyAvatars {
    val options = (1..6).map { "portrait_$it" }
    fun normalize(value: String): String = if (value in options) value else when(value) {
        "👩‍⚕️", "👩‍🎓" -> "portrait_2"
        else -> "portrait_1"
    }
    fun drawable(value: String): Int = when(normalize(value)) {
        "portrait_2" -> R.drawable.avatar_2
        "portrait_3" -> R.drawable.avatar_3
        "portrait_4" -> R.drawable.avatar_4
        "portrait_5" -> R.drawable.avatar_5
        "portrait_6" -> R.drawable.avatar_6
        else -> R.drawable.avatar_1
    }
}
