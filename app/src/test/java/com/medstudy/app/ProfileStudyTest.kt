package com.medstudy.app

import android.content.Context
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.medstudy.app.data.ResourceItem
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w411dp-h891dp-mdpi")
class ProfileStudyTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    @Before fun reset() {
        if (com.google.firebase.FirebaseApp.getApps(context).isEmpty()) com.google.firebase.FirebaseApp.initializeApp(context,
            com.google.firebase.FirebaseOptions.Builder().setApplicationId("1:1:android:1").setApiKey("test-key").setProjectId("medstudy-test").build())
        listOf("flash", "quiz", "games", "atlas3d", "pdfmarks", "goal", "profile", "media").forEach {
            context.getSharedPreferences("medstudy_${it}_guest", Context.MODE_PRIVATE).edit().clear().commit()
        }
    }

    private fun t(s: String) = TopicTitle(s, "$s-ru", "$s-en")
    private fun question(id: String) = QuizQuestion(id, QuestionType.SINGLE, t("Savol $id"), listOf(t("A"), t("B")), setOf(0), null)
    private fun quiz(id: String, subject: String, vararg ids: String) = Quiz(id, subject, "", t("Test $id"), ids.map { question(it) })
    private fun lesson(id: Int, subjectId: Int, subject: String, path: String = "") =
        ResourceItem(id, 1, subjectId, "Dars $id", "Урок $id", "Lesson $id", "", "", "", subject, subject, subject, if (path.isEmpty()) "TEXT" else "PDF", path)

    @Test fun subjectProgressAveragesLessonsQuizzesAndCards() {
        val anatomy = SubjectRef(1, "Anatomiya", "Anatomy")
        val empty = SubjectRef(2, "Gistologiya", "Histology")
        val resources = listOf(lesson(10, 1, "Anatomiya"), lesson(11, 1, "Anatomiya"), lesson(12, 1, "Anatomiya"), lesson(13, 1, "Anatomiya"))
        val quizzes = listOf(quiz("a1", "Anatomiya", "q1"), quiz("a2", "Anatomiya", "q1"))
        val deck = FlashDeck("d1", "Anatomiya", "", t("Deck"), (1..4).map { FlashTerm("t$it", "Os $it", t("suyak $it")) }, 10)
        val qs = QuizStore(context, null).apply { record("a1", QuizScore(1, 1)) }      // 100% + untried 0% → 50%
        val flash = FlashStore(context, null).apply { repeat(3) { record("d1", "t1", true, 100) } }   // 1 of 4 learned
        val list = subjectProgress(listOf(anatomy, empty), resources, setOf("10", "11"), quizzes, listOf(deck), qs, flash)
        val p = list.single()                                                        // a subject with nothing to study is left out
        assertEquals(anatomy, p.subject)
        assertEquals(2, p.read); assertEquals(4, p.lessons)
        assertEquals(50, p.quizScore); assertEquals(1, p.quizzesTried); assertEquals(2, p.quizzes)
        assertEquals(1, p.cardsLearned); assertEquals(4, p.cards)
        assertEquals((0.5 + 0.5 + 0.25) / 3 * 100, p.percent.toDouble(), 1.0)
        assertEquals(100, SubjectProgress(anatomy, 3, 3, 0, 0, 0, 0, 0).percent)   // only lessons → lessons decide
    }

    @Test fun mistakeReviewFixesMistakesWithoutRaisingTheBestScore() {
        val store = QuizStore(context, null)
        val q = quiz("m", "Anatomiya", "q1", "q2", "q3")
        store.record("m", QuizScore(1, 3), mapOf("q1" to true, "q2" to false, "q3" to false), today = 50)
        assertEquals(setOf("q2", "q3"), quizMistakes(listOf(q), store).single().ids)
        store.record("m", QuizScore(2, 2), mapOf("q2" to true, "q3" to true), review = true, today = 50)
        assertEquals(33, store.best("m")); assertEquals(1, store.attempts("m"))
        assertTrue(quizMistakes(listOf(q), store).isEmpty())
        assertEquals(2, store.finishedToday(50)); assertEquals(0, store.finishedToday(51))
        // Mistakes on questions no longer in the quiz are ignored.
        store.record("m", QuizScore(0, 1), mapOf("gone" to false))
        assertTrue(quizMistakes(listOf(q), store).isEmpty())
    }

    @Test fun dailyGoalCountsTodaysCardsAndQuizzes() {
        val goals = DailyGoalStore(context, null)
        assertEquals(DailyGoal(0, 20, 0, 1), goals.today(7))
        goals.setTargets(4, 1)
        val flash = FlashStore(context, null)
        flash.record("d", "x", false, 6)                         // yesterday does not count
        assertEquals(1, flash.reviewsToday(6))
        repeat(2) { flash.record("d", "t$it", true, 7) }
        var g = goals.today(7)
        assertEquals(2, g.cards); assertEquals(0.25f, g.fraction, 0.001f); assertFalse(g.done)
        QuizStore(context, null).record("q", QuizScore(1, 1), today = 7)
        repeat(3) { flash.record("d", "y$it", true, 7) }
        g = goals.today(7)
        assertTrue(g.done); assertEquals(1f, g.fraction, 0.001f)
        goals.setTargets(999, -3)
        assertEquals(DailyGoalStore.MAX_CARD_GOAL, goals.cardTarget); assertEquals(0, goals.quizTarget)
        goals.setTargets(0, 0)
        assertFalse(goals.today(7).active); assertFalse(goals.today(7).done)
    }

    @Test fun notesAreTiedToTheirLessonAndEdition() {
        val osteology = lesson(5, 1, "Anatomiya", "lessons/osteology.pdf")
        val marks = PdfMarkStore(context, null)
        marks.upsert("lessons/osteology_ru.pdf", PdfMark("a", 3, 0, 2, markColours[0], "", 10))
        marks.upsert("lessons/osteology_uz.pdf", PdfMark("b", 1, 0, 2, markColours[1], "muhim", 20))
        marks.upsert("lessons/unknown.pdf", PdfMark("c", 0, 0, 0, markColours[2], "", 5))
        assertEquals(osteology to "RU", lessonForPdf("lessons/osteology_ru.pdf", listOf(osteology)))
        val notes = allNotes(marks, listOf(osteology))
        assertEquals(listOf("b", "a", "c"), notes.map { it.mark.id })             // newest first
        assertEquals("UZ", notes[0].language); assertEquals(osteology, notes[1].lesson); assertNull(notes[2].lesson)
        marks.delete("lessons/unknown.pdf", "c")
        assertEquals(listOf("lessons/osteology_ru.pdf", "lessons/osteology_uz.pdf"), marks.paths())
    }

    @Test fun headerIconsGoalMistakesNotesAndSupportWork() {
        val q = quiz("m", "Anatomiya", "q1", "q2")
        QuizStore(context, null).record("m", QuizScore(0, 2), mapOf("q1" to false, "q2" to false))
        val osteology = lesson(5, 1, "Anatomiya", "lessons/osteology.pdf")
        PdfMarkStore(context, null).upsert("lessons/osteology_ru.pdf", PdfMark("n1", 2, 0, 1, markColours[0], "Atlant izohi", 1))
        var saved = 0
        var opened: Pair<String, Boolean>? = null
        var note: NoteEntry? = null
        var subject = -1
        compose.setContent { MedStudyTheme("LIGHT") {
            androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.verticalScroll(rememberScrollState())) {
                ProfileScreen("UZ", completedCount = 0, savedCount = 3, onExit = {}, onSaved = { saved++ }, quizzes = listOf(q),
                    subjects = listOf(SubjectRef(1, "Anatomiya", "Anatomiya")), resources = listOf(osteology),
                    openQuiz = { id, m -> opened = id to m }, openNote = { note = it }, openSubject = { subject = it })
            }
        } }
        // Saved and edit sit in the header's top-right corner; the old cards are gone.
        compose.onNodeWithTag("profile_saved").assertContentDescriptionEquals("Saqlangan materiallar").performClick()
        compose.runOnIdle { assertEquals(1, saved) }
        compose.onNodeWithText("3").assertExists()
        compose.onNodeWithText("Avatar, ism, universitet va kurs").assertDoesNotExist()
        compose.onNodeWithText("Yordam va ilova haqida").assertDoesNotExist()

        compose.onNodeWithTag("goal_cards", useUnmergedTree = true).assertTextEquals("🃏 0 / 20 karta")
        compose.onNodeWithTag("daily_goal").performClick()
        compose.onNodeWithTag("goal_dialog").assertExists()
        compose.onAllNodesWithContentDescription("−")[0].performClick()
        compose.onNodeWithTag("goal_cards_value").assertTextEquals("15")
        compose.onNodeWithTag("goal_save").performClick()
        compose.onNodeWithTag("goal_cards", useUnmergedTree = true).assertTextEquals("🃏 0 / 15 karta")

        compose.onNodeWithTag("subject_progress_1").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, subject) }

        compose.onNodeWithTag("profile_support").performScrollTo().performClick()
        compose.onNodeWithTag("support_dialog").assertExists()
        compose.onNodeWithText("Yopish").performClick()

        compose.onNodeWithTag("profile_mistakes").performScrollTo().assertTextContains("2 savol · 1 test", substring = true).performClick()
        compose.onNodeWithTag("mistakes_m").performClick()
        compose.runOnIdle { assertEquals("m" to true, opened) }
        compose.onNodeWithText("Profilga qaytish").performClick()

        compose.onNodeWithTag("profile_notes").performScrollTo().assertTextContains("1 belgi · 1 dars", substring = true).performClick()
        compose.onNodeWithText("✎ Atlant izohi").assertExists()
        compose.onNodeWithText("3-bet").assertExists()
        compose.onNodeWithTag("note_n1").performClick()
        compose.runOnIdle { assertEquals("lessons/osteology_ru.pdf", note!!.path); assertEquals(2, note!!.mark.page) }
        compose.onNodeWithText("Profilga qaytish").performClick()

        compose.onNodeWithTag("profile_edit").performScrollTo().performClick()
        compose.onNodeWithText("Shaxsiy ma’lumotlar").assertExists()
    }

    @Test fun quizOpenedForMistakesStartsWithThemAndKeepsTheBestScore() {
        val q = quiz("m", "Anatomiya", "q1", "q2", "q3")
        val store = QuizStore(context, "mistake-start")
        store.record("m", QuizScore(1, 3), mapOf("q1" to true, "q2" to false, "q3" to true))
        compose.setContent { MedStudyTheme("LIGHT") { QuizScreen(q, "UZ", store, clock = { 0L }, startMistakes = true) {} } }
        compose.onNodeWithTag("quiz_progress").assertTextEquals("Savol 1 / 1")
        compose.onNodeWithTag("quiz_question").assertTextEquals("Savol q2")
        compose.onNodeWithTag("quiz_option_0").performClick()
        compose.onNodeWithTag("quiz_next").performClick()
        compose.onNodeWithTag("quiz_next").performClick()
        compose.onNodeWithTag("quiz_score").assertTextEquals("100%")
        compose.runOnIdle {
            assertEquals(33, store.best("m")); assertEquals(1, store.attempts("m"))
            assertTrue(store.wrong("m").isEmpty())
        }
    }

    @Test fun quizIntroOffersMistakesWhenThereAreSome() {
        val q = quiz("m", "Anatomiya", "q1", "q2")
        val store = QuizStore(context, "mistake-intro")
        store.record("m", QuizScore(0, 2), mapOf("q1" to false, "q2" to true))
        compose.setContent { MedStudyTheme("LIGHT") { QuizScreen(q, "UZ", store, clock = { 0L }) {} } }
        compose.onNodeWithTag("quiz_mistakes").performScrollTo()
        compose.onNodeWithText("1 ta savolda xato qilgansiz", substring = true).performClick()
        compose.onNodeWithTag("quiz_progress").assertTextEquals("Savol 1 / 1")
        compose.onNodeWithTag("quiz_question").assertTextEquals("Savol q1")
    }
}
