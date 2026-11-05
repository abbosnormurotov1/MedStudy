package com.medstudy.app

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w411dp-h891dp-mdpi")
class QuizTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    /** The exact file uploaded to R2 as quizzes/catalog.json. */
    private val hosted = File("../hosting/quizzes/catalog.json").readText()

    private fun catalog(question: String) = """{"schema":1,"quizzes":[{"id":"t","subject":"Anatomiya","topic":"","title":{"uz":"T","ru":"Т","en":"T"},"questions":[$question]}]}"""
    private val single = """{"id":"a","type":"single","text":{"uz":"Savol","ru":"Вопрос","en":"Question"},
        "options":[{"uz":"Bir","ru":"Один","en":"One"},{"uz":"Ikki","ru":"Два","en":"Two"}],"correct":[1],
        "explanation":{"uz":"Izoh","ru":"Пояснение","en":"Explanation"}}"""
    private val truth = """{"id":"b","type":"truefalse","text":{"uz":"Rost","ru":"Правда","en":"Truth"},"answer":false}"""

    private class Response(url: URL, val bytes: ByteArray, val status: Int = 200) : HttpURLConnection(url) {
        override fun connect() {}
        override fun disconnect() {}
        override fun usingProxy() = false
        override fun getResponseCode() = status
        override fun getInputStream() = ByteArrayInputStream(bytes)
    }

    @Test fun hostedCatalogIsTrilingualAndAttachedToTheSpineTopic() {
        val quizzes = parseQuizCatalog(hosted)
        assertTrue(quizzes.isNotEmpty())
        quizzes.forEach { quiz ->
            assertTrue(quiz.subjectUz in subjects.map { it.uz })
            // Banks stay separate per PDF and are large enough for several fresh 30-question attempts.
            assertTrue(quiz.questions.size >= 100)
            assertEquals(30, quiz.perAttempt)
            assertEquals(quiz.questions.size, quiz.questions.map { it.text.uz }.toSet().size)
        }
        assertEquals(anatomyIntroTitle.uz, quizzes.single { it.id == "anatomy-human-body-intro" }.topicUz)
        assertEquals(spineSections.first().uz, quizzes.single { it.id == "anatomy-osteology-general" }.topicUz)
        assertEquals(ischemicHeartTitle.uz, quizzes.single { it.id == "pathophysiology-ischemic-heart" }.topicUz)
        assertEquals(3, quizzes.size)
    }

    @Test fun invalidContentIsRejected() {
        parseQuizCatalog(catalog("$single,$truth")).single().questions.let {
            assertEquals(setOf(1), it[0].correct)
            assertEquals(setOf(1), it[1].correct)
            assertEquals("Верно", it[1].options[0].ru)
        }
        listOf(
            single.replace("\"ru\":\"Вопрос\"", "\"ru\":\" \""),
            single.replace("\"correct\":[1]", "\"correct\":[0,1]"),
            single.replace("\"correct\":[1]", "\"correct\":[2]"),
            single.replace("\"single\"", "\"essay\""),
            "$single,$single"
        ).forEach { bad ->
            try { parseQuizCatalog(catalog(bad)); fail("Accepted: $bad") } catch (_: Exception) { }
        }
    }

    @Test fun shufflesAreStableAndAnswersRoundTrip() {
        val quiz = parseQuizCatalog(hosted).first()
        assertEquals(quizOrder(quiz, 42).map { it.id }, quizOrder(quiz, 42).map { it.id })
        assertEquals(quiz.questions.map { it.id }.toSet(), quizOrder(quiz, 7).map { it.id }.toSet())
        assertEquals(listOf("q03", "q09"), quizOrder(quiz, 7, setOf("q09", "q03")).map { it.id }.sorted())
        quiz.questions.forEach { assertEquals(it.options.indices.toSet(), optionOrder(it, 99).toSet()) }
        val answers = mapOf("q01" to setOf(2), "q09" to setOf(0, 1, 2), "q02" to emptySet())
        assertEquals(answers - "q02", decodeAnswers(encodeAnswers(answers)).filterValues { it.isNotEmpty() })
        val picked = quiz.questions.associate { it.id to it.correct } + ("q01" to setOf(0, 1, 2, 3))
        assertEquals(QuizScore(quiz.questions.size - 1, quiz.questions.size), scoreQuiz(quiz.questions, picked))
    }

    @Test fun attemptsShowNewQuestionsFirstThenMistakes() {
        val quiz = parseQuizCatalog(hosted).first()
        val all = quiz.questions.map { it.id }
        val first = pickAttempt(quiz, 1, emptySet(), emptySet())
        assertEquals(30, first.size); assertEquals(30, first.toSet().size)
        // After one attempt, the next one is drawn from questions not yet seen.
        val second = pickAttempt(quiz, 2, first.toSet(), emptySet())
        assertTrue(second.none { it in first })
        // Once every question was seen, earlier mistakes come back first.
        val mistakes = all.take(5).toSet()
        val later = pickAttempt(quiz, 3, all.toSet(), mistakes)
        assertEquals(mistakes, later.take(5).toSet())
        assertEquals(first, pickAttempt(quiz, 1, emptySet(), emptySet()))
        val small = parseQuizCatalog(catalog("$single,$truth")).single()
        assertEquals(2, small.perAttempt)
        val limited = parseQuizCatalog(catalog("$single,$truth").replace("\"title\":", "\"perAttempt\":1,\"title\":")).single()
        assertEquals(1, pickAttempt(limited, 5, emptySet(), emptySet()).size)
        try { parseQuizCatalog(catalog(single).replace("\"title\":", "\"perAttempt\":3,\"title\":")); fail() } catch (_: IllegalArgumentException) { }
    }

    @Test fun seenAndMistakesAreRecordedPerQuestion() {
        val store = QuizStore(context, "coverage")
        store.record("t", QuizScore(1, 2), mapOf("a" to true, "b" to false))
        assertEquals(setOf("a", "b"), store.seen("t")); assertEquals(setOf("b"), store.wrong("t"))
        store.record("t", QuizScore(2, 2), mapOf("b" to true, "c" to false))
        assertEquals(setOf("a", "b", "c"), store.seen("t")); assertEquals(setOf("c"), store.wrong("t"))
    }

    @Test fun introShowsBankSizeAndCoverage() {
        val quiz = parseQuizCatalog(hosted).first()
        val store = QuizStore(context, "intro-coverage")
        store.record(quiz.id, QuizScore(0, 2), mapOf("q01" to false, "q02" to false))
        compose.setContent { MedStudyTheme("LIGHT") { QuizScreen(quiz, "UZ", store) {} } }
        compose.onNodeWithText("${quiz.questions.size} ta savol · har urinishda 30 ta", substring = true).assertExists()
        compose.onNodeWithTag("quiz_coverage").assertTextContains("2 / ${quiz.questions.size}", substring = true)
        compose.onNodeWithText("30 daqiqa", substring = true).assertExists()
        compose.onNodeWithText("Mashq rejimi").performClick()
        compose.onNodeWithTag("quiz_progress").assertTextEquals("Savol 1 / 30")
    }

    @Test fun resultsAreKeptPerAccount() {
        val student = QuizStore(context, "student-quiz")
        student.record("t", QuizScore(3, 4)); student.record("t", QuizScore(1, 4))
        assertEquals(75, student.best("t")); assertEquals(2, student.attempts("t"))
        assertNull(QuizStore(context, null).best("t"))
    }

    @Test fun badDownloadNeverReplacesTheOfflineCopy() = runBlocking {
        QuizCatalog.cacheFile(context).delete()
        val good = catalog(single).toByteArray()
        QuizCatalog.refresh(context, "https://media.example") { Response(it, good) }
        assertEquals("t", QuizCatalog.cached(context)!!.single().id)
        try { QuizCatalog.refresh(context, "https://media.example") { Response(it, "{\"schema\":2}".toByteArray()) }; fail() } catch (_: Exception) { }
        try { QuizCatalog.refresh(context, "https://media.example") { Response(it, good, 404) }; fail() } catch (_: IOException) { }
        assertEquals("t", QuizCatalog.cached(context)!!.single().id)
        var requested = ""
        QuizCatalog.refresh(context, "https://media.example/") { requested = it.toString(); Response(it, good) }
        assertEquals("https://media.example/quizzes/catalog.json", requested)
    }

    @Test fun practiceExplainsAnswersAndOffersMistakeReview() {
        val quiz = parseQuizCatalog(catalog("$single,$truth")).single()
        val store = QuizStore(context, "practice-flow")
        var running = false
        compose.setContent { MedStudyTheme("LIGHT") { QuizScreen(quiz, "UZ", store, clock = { 0L }, onRunningChange = { running = it }) {} } }
        compose.onNodeWithText("Mashq rejimi").performClick()
        compose.runOnIdle { assertTrue(running) }
        compose.onNodeWithTag("quiz_next").assertIsNotEnabled()
        repeat(2) {
            val first = compose.onAllNodesWithText("Savol").fetchSemanticsNodes().isNotEmpty()
            compose.onNodeWithTag(if (first) "quiz_option_0" else "quiz_option_1").performClick()
            compose.onNodeWithTag("quiz_next").performClick()
            compose.onNodeWithTag("quiz_feedback").assertTextEquals(if (first) "Noto‘g‘ri" else "To‘g‘ri!")
            if (first) compose.onNodeWithText("Izoh").assertExists()
            compose.onNodeWithTag("quiz_next").performClick()
        }
        compose.onNodeWithTag("quiz_score").assertTextEquals("50%")
        compose.runOnIdle { assertFalse(running); assertEquals(50, store.best(quiz.id)) }
        compose.onNodeWithText("Xatolar ustida ishlash (1)").performClick()
        compose.onNodeWithTag("quiz_progress").assertTextEquals("Savol 1 / 1")
        compose.onNodeWithTag("quiz_question").assertTextEquals("Savol")
    }

    @Test fun examIsTimedAndReviewedInTheChosenLanguage() {
        val quiz = parseQuizCatalog(catalog("$single,$truth")).single()
        var now = 0L
        compose.setContent { MedStudyTheme("LIGHT") { QuizScreen(quiz, "RU", QuizStore(context, "exam-flow"), clock = { now }) {} } }
        compose.onNodeWithText("Режим экзамена").performClick()
        compose.onNodeWithText("2:00", substring = true).assertExists()
        compose.onNodeWithTag("quiz_option_1").performClick()
        compose.runOnIdle { now = 121_000L }
        compose.mainClock.advanceTimeBy(1_500)
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("quiz_result").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Разбор ответов").assertExists()
        compose.onAllNodesWithText("Правильный ответ: ", substring = true).onFirst().assertExists()
    }
}
