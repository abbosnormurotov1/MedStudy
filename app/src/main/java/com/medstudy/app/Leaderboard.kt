package com.medstudy.app

import android.content.Context
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await

/**
 * The weekly course leaderboard. Students who join publish one small public card
 * (`leaderboard/{uid}`: name, avatar, course group, this week's numbers); everyone signed in can read the cards
 * of their course and of the whole app. Weeks run Monday to Sunday.
 */
data class LeaderEntry(val uid: String, val name: String, val avatar: String, val group: String, val groupLabel: String,
    val week: Long, val days: Int, val quizzes: Int, val cards: Int, val streak: Int) {
    val points get() = leaderPoints(days, quizzes, cards)
}

/** A study day is worth 20, a finished quiz 10, a reviewed card 1 (cards capped so tapping cannot win alone). */
fun leaderPoints(days: Int, quizzes: Int, cards: Int) = days * 20 + quizzes * 10 + cards.coerceAtMost(MAX_LEADER_CARDS)
const val MAX_LEADER_CARDS = 500
const val MAX_LEADER_QUIZZES = 100

/**
 * Students type their university and course freely, so the group key ignores case, spacing and punctuation
 * ("TTA", "t.t.a.") and keeps only the course number ("2-kurs" → 2). Null when either is missing.
 */
fun leaderGroup(university: String, course: String): String? {
    val uni = university.lowercase(java.util.Locale.ROOT).filter { it.isLetterOrDigit() }
    val year = course.filter { it.isDigit() }.trimStart('0').take(2)
    return if (uni.isEmpty() || year.isEmpty()) null else "$uni|$year".take(120)
}

/** This week's own numbers, read from the stores on the phone. */
fun myLeaderEntry(context: Context, uid: String, today: Long, name: String, avatar: String, university: String, course: String): LeaderEntry {
    val week = studyWeek(today)
    val flash = FlashStore(context, uid)
    return LeaderEntry(uid, name.trim().take(60).ifBlank { "Talaba" }, MedStudyAvatars.normalize(avatar), leaderGroup(university, course).orEmpty(),
        listOf(university.trim(), course.trim()).filter { it.isNotEmpty() }.joinToString(" · ").take(200), week,
        flash.studyDays().count { studyWeek(it) == week }.coerceIn(0, 7),
        QuizStore(context, uid).finishedThisWeek(today).coerceIn(0, MAX_LEADER_QUIZZES),
        flash.reviewsThisWeek(today).coerceIn(0, 100_000).coerceAtMost(MAX_LEADER_CARDS), flash.streak(today).coerceIn(0, 3650))
}

/** Ranks: highest points first; ties go to the longer streak, then the name. */
fun rankLeaders(entries: List<LeaderEntry>): List<LeaderEntry> =
    entries.sortedWith(compareByDescending<LeaderEntry> { it.points }.thenByDescending { it.streak }.thenBy { it.name.lowercase() })

/** Whether this account chose to appear on the leaderboard (kept with the profile on this phone). */
fun leaderboardJoined(context: Context, uid: String) =
    context.getSharedPreferences("medstudy_profile_$uid", Context.MODE_PRIVATE).getBoolean("leaderboard_joined", false)
fun setLeaderboardJoined(context: Context, uid: String, joined: Boolean) {
    context.getSharedPreferences("medstudy_profile_$uid", Context.MODE_PRIVATE).edit().putBoolean("leaderboard_joined", joined).apply()
}

interface LeaderboardRemote {
    suspend fun publish(entry: LeaderEntry)
    suspend fun remove(uid: String)
    /** This week's cards, of one course group or (null) of everyone. */
    suspend fun fetch(week: Long, group: String?): List<LeaderEntry>
}

class FirestoreLeaderboard(private val db: FirebaseFirestore = FirebaseFirestore.getInstance()) : LeaderboardRemote {
    private val cards get() = db.collection("leaderboard")
    override suspend fun publish(entry: LeaderEntry) {
        cards.document(entry.uid).set(mapOf("name" to entry.name, "avatar" to entry.avatar, "group" to entry.group, "groupLabel" to entry.groupLabel,
            "week" to entry.week, "days" to entry.days, "quizzes" to entry.quizzes, "cards" to entry.cards, "streak" to entry.streak,
            "points" to entry.points)).await()
    }
    override suspend fun remove(uid: String) { cards.document(uid).delete().await() }
    override suspend fun fetch(week: Long, group: String?): List<LeaderEntry> {
        // Equality filters only, so no composite index is needed; ranking happens on the phone.
        var query = cards.whereEqualTo("week", week)
        if (group != null) query = query.whereEqualTo("group", group)
        return query.limit(300).get(Source.SERVER).await().documents.mapNotNull { d ->
            LeaderEntry(d.id, d.getString("name") ?: return@mapNotNull null, d.getString("avatar") ?: "portrait_1", d.getString("group").orEmpty(),
                d.getString("groupLabel").orEmpty(), d.getLong("week") ?: return@mapNotNull null, (d.getLong("days") ?: 0).toInt(),
                (d.getLong("quizzes") ?: 0).toInt(), (d.getLong("cards") ?: 0).toInt(), (d.getLong("streak") ?: 0).toInt())
        }
    }
}
