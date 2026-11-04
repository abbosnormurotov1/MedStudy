package com.medstudy.app

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w411dp-h891dp-mdpi")
class FlashcardsTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    /** The exact file uploaded to R2 as flashcards/decks.json. */
    private val hosted = File("../hosting/flashcards/decks.json").readText()
    private fun term(id: String, latin: String) = """{"id":"$id","latin":"$latin","uz":"uz-$latin","ru":"ru-$latin","en":"en-$latin"}"""
    private fun catalog(vararg terms: String, perDay: Int = 10) =
        """{"schema":1,"decks":[{"id":"d","subject":"Anatomiya","topic":"","title":{"uz":"D","ru":"Д","en":"D"},"newPerDay":$perDay,"terms":[${terms.joinToString(",")}]}]}"""

    @Test fun hostedDecksAreTrilingualAndAttachedToTheirTopics() {
        val decks = parseDeckCatalog(hosted)
        assertEquals(anatomyIntroTitle.uz, decks.single { it.id == "anatomy-intro-terms" }.topicUz)
        assertEquals(spineSections.first().uz, decks.single { it.id == "osteology-terms" }.topicUz)
        decks.forEach { deck ->
            assertTrue(deck.terms.size >= 40)
            assertTrue(deck.subjectUz in subjects.map { it.uz })
        }
    }

    @Test fun invalidDecksAreRejected() {
        assertEquals(2, parseDeckCatalog(catalog(term("a", "os"), term("b", "ossa"))).single().terms.size)
        listOf(
            catalog(term("a", "os"), term("a", "ossa")),
            catalog(term("a", "os"), term("b", "Os")),
            catalog(term("a", "os").replace("\"ru\":\"ru-os\"", "\"ru\":\"\"")),
            catalog(),
            catalog(term("a", "os")).replace("\"id\":\"d\"", "\"id\":\"$DICTIONARY_DECK_ID\""),
        ).forEach { bad -> try { parseDeckCatalog(bad); fail("Accepted: $bad") } catch (_: Exception) { } }
    }

    @Test fun leitnerMovesKnownCardsUpAndMissedCardsBack() {
        val first = review(null, true, 100)
        assertEquals(CardState(1, 101), first)
        val second = review(first, true, 101)
        assertEquals(CardState(2, 104), second)
        assertEquals(CardState(1, 104), review(second, false, 104))
        var top: CardState? = null
        repeat(10) { top = review(top, true, 0) }
        assertEquals(leitnerIntervals.size, top!!.box)
    }

    @Test fun sessionTakesDueCardsThenTodaysNewAllowance() {
        val deck = parseDeckCatalog(catalog(term("a", "a"), term("b", "b"), term("c", "c"), term("d", "d"), perDay = 2)).single()
        val states = mapOf("a" to CardState(1, 10), "b" to CardState(2, 12))
        val session = sessionCards(deck, states, today = 10, newToday = 0, seed = 1).map { it.id }
        assertEquals(listOf("a", "c", "d"), session)
        assertEquals(listOf("a", "c"), sessionCards(deck, states, 10, newToday = 1, seed = 1).map { it.id })
        assertEquals(listOf("a"), sessionCards(deck, states, 10, newToday = 2, seed = 1).map { it.id })
    }

    @Test fun storeKeepsProgressPerAccountAndCountsNewCardsPerDay() {
        val store = FlashStore(context, "flash-a")
        store.record("d", "a", true, 50); store.record("d", "b", false, 50); store.record("d", "a", true, 51)
        assertEquals(CardState(2, 54), store.states("d")["a"])
        assertEquals(CardState(1, 50), store.states("d")["b"])
        assertEquals(2, store.newToday("d", 50)); assertEquals(0, store.newToday("d", 51))
        assertTrue(FlashStore(context, "flash-b").states("d").isEmpty())
    }

    @Test fun streakGrowsOnConsecutiveDaysAndResetsAfterAGap() {
        val store = FlashStore(context, "streak")
        store.markStudied(200); store.markStudied(200); store.markStudied(201); store.markStudied(202)
        assertEquals(3, store.streak(202)); assertEquals(3, store.streak(203)); assertEquals(0, store.streak(204))
        store.markStudied(205)
        assertEquals(1, store.streak(205)); assertEquals(3, store.best())
    }

    @Test fun studyDayFollowsTheLocalTimeZone() {
        val tashkent = java.util.TimeZone.getTimeZone("Asia/Tashkent")
        // 20:00 UTC is already the next day in Tashkent (UTC+5).
        assertEquals(studyDay(20L * 3_600_000, java.util.TimeZone.getTimeZone("UTC")) + 1, studyDay(20L * 3_600_000, tashkent))
    }

    @Test fun cardFlipsAndMissedCardsComeBackInTheSameSession() {
        val deck = parseDeckCatalog(catalog(term("a", "os"), term("b", "ossa"))).single()
        val store = FlashStore(context, "flash-ui")
        compose.setContent { MedStudyTheme("LIGHT") { FlashcardDeckScreen("d", listOf(deck), "UZ", store, clock = { 0L }) {} } }
        compose.onNodeWithTag("flash_today").assertTextEquals("Bugun: 0 ta takrorlash, 2 ta yangi")
        compose.onNodeWithTag("flash_start").performClick()
        compose.onNodeWithTag("flash_progress").assertTextEquals("Karta 1 / 2")
        val first = compose.onNodeWithTag("flash_face", useUnmergedTree = true).fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].first().text
        assertTrue(first == "os" || first == "ossa")
        compose.onNodeWithTag("flash_flip").performClick()
        compose.onNodeWithText("uz-$first").assertExists()
        compose.onNodeWithTag("flash_missed").performClick()
        compose.onNodeWithTag("flash_progress").assertTextEquals("Karta 2 / 3")
        compose.onNodeWithTag("flash_flip").performClick(); compose.onNodeWithTag("flash_knew").performClick()
        compose.onNodeWithTag("flash_face", useUnmergedTree = true).assertTextEquals(first)
        compose.onNodeWithTag("flash_flip").performClick(); compose.onNodeWithTag("flash_knew").performClick()
        compose.onNodeWithTag("flash_summary").assertTextEquals("Bildim: 2 · Takrorlandi: 1")
        compose.onNodeWithText("1 kun ketma-ket").assertExists()
        compose.runOnIdle { assertEquals(2, store.states("d").size) }
    }

    @Test fun deckListFitsTheScreenWidth() {
        val decks = parseDeckCatalog(hosted)
        compose.setContent { MedStudyTheme("LIGHT") {
            FlashcardListScreen(HostedListState(decks, false, false) {}, "UZ", FlashStore(context, "flash-layout"), { it }) {}
        } }
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        listOf("flash_streak").forEach { tag ->
            val box = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
            println("LAYOUT $tag root=${root.right} right=${box.right} left=${box.left}")
            assertTrue("$tag must keep the right margin", box.right < root.right - 10)
        }
        val card = compose.onNodeWithText("Osteologiya — atamalar").fetchSemanticsNode().boundsInRoot
        println("LAYOUT card right=${card.right}")
        assertTrue(card.right < root.right - 10)
    }

    @Test fun reverseModeAsksForTheLatinTermAndPracticeKeepsTheSchedule() {
        val deck = parseDeckCatalog(catalog(term("a", "os"))).single()
        val store = FlashStore(context, "flash-reverse")
        compose.setContent { MedStudyTheme("LIGHT") { FlashcardDeckScreen("d", listOf(deck), "RU", store, clock = { 0L }) {} } }
        compose.onNodeWithText("Перевод → латынь").performClick()
        compose.onNodeWithText("Свободная тренировка", substring = true).performClick()
        compose.onNodeWithTag("flash_face", useUnmergedTree = true).assertTextEquals("ru-os")
        compose.onNodeWithTag("flash_flip").performClick()
        compose.onNodeWithTag("flash_face", useUnmergedTree = true).assertTextEquals("os")
        compose.onNodeWithTag("flash_knew").performClick()
        compose.onNodeWithText("Свободная тренировка не меняет график").assertExists()
        compose.runOnIdle { assertTrue(store.states("d").isEmpty()) }
    }
}
