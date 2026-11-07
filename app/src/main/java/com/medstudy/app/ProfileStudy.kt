package com.medstudy.app

import android.content.Context
import com.medstudy.app.data.ResourceItem

/** A subject as the profile lists it: its id (to open it), Uzbek title (to match catalogs) and display title. */
data class SubjectRef(val id: Int, val titleUz: String, val title: String)

/** How far the student is in one subject: lessons read, quiz results and Latin cards learned. */
data class SubjectProgress(val subject: SubjectRef, val read: Int, val lessons: Int, val quizScore: Int, val quizzesTried: Int,
    val quizzes: Int, val cardsLearned: Int, val cards: Int) {
    /** The average of the parts the subject has (a subject with no quiz is not penalised for it). */
    val percent: Int get() {
        val parts = listOfNotNull(
            if (lessons > 0) read.toFloat() / lessons else null,
            if (quizzes > 0) quizScore / 100f else null,
            if (cards > 0) cardsLearned.toFloat() / cards else null)
        return if (parts.isEmpty()) 0 else (parts.average() * 100).toInt().coerceIn(0, 100)
    }
}

/**
 * Progress for every subject that has something to study. Library books are left out: they are reference
 * reading, not lessons to finish. An untried quiz counts as 0% towards the subject's quiz score.
 */
fun subjectProgress(subjects: List<SubjectRef>, resources: List<ResourceItem>, completed: Set<String>, quizzes: List<Quiz>,
    decks: List<FlashDeck>, quizStore: QuizStore, flash: FlashStore): List<SubjectProgress> {
    val books = libraryBooks(resources).map { it.id }.toSet()
    return subjects.mapNotNull { s ->
        val lessons = resources.filter { it.subjectId == s.id && it.id !in books }
        val subjectQuizzes = quizzes.filter { it.subjectUz == s.titleUz }
        val subjectDecks = decks.filter { it.subjectUz == s.titleUz }
        if (lessons.isEmpty() && subjectQuizzes.isEmpty() && subjectDecks.isEmpty()) return@mapNotNull null
        val bests = subjectQuizzes.map { quizStore.best(it.id) }
        SubjectProgress(s, lessons.count { it.id.toString() in completed }, lessons.size,
            if (subjectQuizzes.isEmpty()) 0 else bests.sumOf { it ?: 0 } / subjectQuizzes.size, bests.count { it != null }, subjectQuizzes.size,
            subjectDecks.sumOf { flash.learned(it.id) }, subjectDecks.sumOf { it.terms.size })
    }
}

/** Questions the student last answered wrongly in one quiz (only ids still in the quiz count). */
data class QuizMistakes(val quiz: Quiz, val ids: Set<String>)

fun quizMistakes(quizzes: List<Quiz>, store: QuizStore): List<QuizMistakes> = quizzes.mapNotNull { q ->
    store.wrong(q.id).intersect(q.questions.map { it.id }.toSet()).takeIf { it.isNotEmpty() }?.let { QuizMistakes(q, it) }
}

/** One highlight or note, with the lesson it belongs to and which language edition of the PDF it is in. */
data class NoteEntry(val path: String, val lesson: ResourceItem?, val language: String?, val mark: PdfMark)

/** The catalog lesson and edition language of a PDF file path ("lessons/osteology_ru.pdf" → osteology, RU). */
fun lessonForPdf(path: String, resources: List<ResourceItem>): Pair<ResourceItem, String?>? {
    val lesson = introductoryLessons.firstOrNull { it.assetPath == path || path in it.files.values }
    val resource = resources.firstOrNull { it.assetPath == (lesson?.assetPath ?: path) } ?: return null
    return resource to lesson?.files?.entries?.firstOrNull { it.value == path }?.key
}

/** Every highlight of this account, newest first, each tied to its lesson where it still exists. */
fun allNotes(store: PdfMarkStore, resources: List<ResourceItem>): List<NoteEntry> =
    store.paths().flatMap { path ->
        val lesson = lessonForPdf(path, resources)
        store.marks(path).map { NoteEntry(path, lesson?.first, lesson?.second, it) }
    }.sortedByDescending { it.mark.created }

/** Today's goal: Latin cards answered and quizzes finished. A target of 0 switches that part off. */
data class DailyGoal(val cards: Int, val cardTarget: Int, val quizzes: Int, val quizTarget: Int) {
    val active get() = cardTarget > 0 || quizTarget > 0
    val done get() = active && cards >= cardTarget && quizzes >= quizTarget
    /** 0..1, each enabled part weighing the same. */
    val fraction: Float get() {
        val parts = listOfNotNull(
            if (cardTarget > 0) (cards.toFloat() / cardTarget).coerceAtMost(1f) else null,
            if (quizTarget > 0) (quizzes.toFloat() / quizTarget).coerceAtMost(1f) else null)
        return if (parts.isEmpty()) 0f else parts.average().toFloat()
    }
}

/** The student's goal targets, per account like the rest of the study data. */
class DailyGoalStore(context: Context, private val accountId: String?) {
    private val appContext = context.applicationContext
    private val prefs = context.getSharedPreferences("medstudy_goal_${accountId ?: "guest"}", Context.MODE_PRIVATE)
    val cardTarget get() = prefs.getInt("cards", DEFAULT_CARD_GOAL)
    val quizTarget get() = prefs.getInt("quizzes", DEFAULT_QUIZ_GOAL)
    fun setTargets(cards: Int, quizzes: Int) {
        prefs.edit().putInt("cards", cards.coerceIn(0, MAX_CARD_GOAL)).putInt("quizzes", quizzes.coerceIn(0, MAX_QUIZ_GOAL)).apply()
    }
    fun today(today: Long) = DailyGoal(FlashStore(appContext, accountId).reviewsToday(today), cardTarget,
        QuizStore(appContext, accountId).finishedToday(today), quizTarget)
    companion object {
        const val DEFAULT_CARD_GOAL = 20
        const val DEFAULT_QUIZ_GOAL = 1
        const val MAX_CARD_GOAL = 200
        const val MAX_QUIZ_GOAL = 10
    }
}
