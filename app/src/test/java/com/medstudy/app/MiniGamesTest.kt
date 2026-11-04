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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w411dp-h891dp-mdpi")
class MiniGamesTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val latin = listOf("os", "costae", "sternum", "femur", "tibia", "fibula", "ulna", "radius")
    private val deck = parseDeckCatalog("""{"schema":1,"decks":[{"id":"g","subject":"Anatomiya","topic":"","title":{"uz":"G","ru":"Г","en":"G"},"terms":[${
        latin.mapIndexed { i, l -> """{"id":"t$i","latin":"$l","uz":"uz-$l","ru":"ru-$l","en":"en-$l"}""" }.joinToString(",")}]}]}""").single()
    private fun term(id: String) = deck.terms.single { it.id == id }

    @Test fun spellingIgnoresCaseAccentsAndSpacing() {
        assertTrue(spellingCorrect("  Diploe ", "diploë"))
        assertTrue(spellingCorrect("processus   SPINOSUS", "processus spinosus"))
        assertFalse(spellingCorrect("processus spinosa", "processus spinosus"))
    }

    @Test fun maskKeepsWordStartsAndHintsRevealLettersButNeverTheWholeWord() {
        assertEquals("p________ s_______", maskLatin("processus spinosus", 0, 1))
        val hinted = maskLatin("processus spinosus", 3, 1)
        assertEquals(3, hinted.count { it != '_' && it != ' ' } - 2)
        assertEquals(14, maxHints("processus spinosus"))
        assertEquals(0, maxHints("os"))
        assertEquals(maskLatin("femur", 2, 9), maskLatin("femur", 2, 9))
    }

    @Test fun playableTermsSkipLongAndRepeatedMeanings() {
        val mixed = deck.copy(terms = deck.terms + FlashTerm("long", "longus", TopicTitle("x".repeat(60), "r", "e")) +
            FlashTerm("dup", "ossis", TopicTitle("uz-os", "r", "e")))
        val ids = playableTerms(mixed, "UZ").map { it.id }
        assertFalse("long" in ids); assertFalse("dup" in ids); assertEquals(latin.size, ids.size)
    }

    @Test fun gameMeaningsDoNotGiveTheLatinAway() {
        val echo = FlashTerm("p", "promontorium", TopicTitle("promontorium — dumg‘aza do‘ngligi", "мыс", "promontory"))
        assertEquals("dumg‘aza do‘ngligi", echo.gameMeaning("UZ"))
        assertEquals("мыс", echo.gameMeaning("RU"))
        assertEquals("diafiz — suyak tanasi", FlashTerm("d", "diaphysis", TopicTitle("diafiz — suyak tanasi", "", "")).gameMeaning("UZ"))
        val hosted = parseDeckCatalog(java.io.File("../hosting/flashcards/decks.json").readText())
        hosted.forEach { d -> listOf("UZ", "RU", "EN").forEach { lang -> playableTerms(d, lang).forEach { t ->
            assertFalse("${t.latin} shows itself in $lang", t.gameMeaning(lang).lowercase().startsWith(t.latin.lowercase() + " —"))
        } } }
    }

    @Test fun speedOffersFourDistinctMeaningsIncludingTheRightOne() {
        val pool = playableTerms(deck, "RU")
        repeat(20) { i ->
            val options = speedOptions(pool[i % pool.size], pool, "RU", i.toLong())
            assertEquals(4, options.size); assertEquals(4, options.toSet().size)
            assertTrue(pool[i % pool.size].meaning.ru in options)
        }
    }

    @Test fun bestResultsArePerAccountAndOnlyImprove() {
        val store = GameStore(context, "games-a")
        store.recordMatch("g", 30, 2); store.recordMatch("g", 45, 0); store.recordMatch("g", 20, 1)
        assertEquals(25, store.bestMatchSeconds("g"))
        store.recordScore(MiniGame.SPEED, "g", 12); store.recordScore(MiniGame.SPEED, "g", 9)
        assertEquals(12, store.best(MiniGame.SPEED, "g"))
        assertNull(GameStore(context, "games-b").best(MiniGame.SPEED, "g"))
    }

    @Test fun matchCountsMistakesAndRecordsTheTime() {
        var now = 0L
        val store = GameStore(context, "match-ui"); val flash = FlashStore(context, "match-ui")
        compose.setContent { MedStudyTheme("LIGHT") { MiniGameScreen(MiniGame.MATCH, "g", listOf(deck), "UZ", store, flash, clock = { now }) {} } }
        val shown = deck.terms.filter { compose.onAllNodesWithTag("match_latin_${it.id}").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(MATCH_PAIRS, shown.size)
        compose.onNodeWithTag("match_latin_${shown[0].id}").performClick()
        compose.onNodeWithTag("match_meaning_${shown[1].id}").performClick()
        compose.onNodeWithText("Xatolar: 1").assertExists()
        shown.forEach { t ->
            compose.onNodeWithTag("match_meaning_${t.id}").performClick()
            if (t == shown.last()) compose.runOnIdle { now = 40_000 }
            compose.onNodeWithTag("match_latin_${t.id}").performClick()
        }
        compose.onNodeWithTag("game_score").assertTextEquals("40 soniya")
        compose.runOnIdle { assertEquals(45, store.bestMatchSeconds("g")); assertEquals(1, flash.streak(studyDay(40_000))) }
    }

    @Test fun spellingScoresTypedAnswersAndHintsRevealLetters() {
        val store = GameStore(context, "spell-ui")
        compose.setContent { MedStudyTheme("LIGHT") { MiniGameScreen(MiniGame.SPELLING, "g", listOf(deck), "EN", store, FlashStore(context, "spell-ui"), clock = { 7L }) {} } }
        repeat(latin.size) { round ->
            val meaning = compose.onNodeWithTag("spelling_meaning").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].first().text
            val answer = deck.terms.single { it.meaning.en == meaning }.latin
            if (round == 0 && maxHints(answer) > 0) {
                val before = compose.onNodeWithTag("spelling_mask").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].first().text
                compose.onNodeWithTag("spelling_hint").performClick()
                val after = compose.onNodeWithTag("spelling_mask").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].first().text
                assertEquals(before.count { it == '_' } - 1, after.count { it == '_' })
            }
            // Every answer is right except the second one.
            compose.onNodeWithTag("spelling_input").performTextInput(if (round == 1) "wrong" else answer.uppercase())
            compose.onNodeWithTag("spelling_check").performClick()
            compose.onNodeWithTag("spelling_feedback").assertTextContains(if (round == 1) "Not quite" else "Correct!", substring = true)
            compose.onNodeWithTag("spelling_next").performClick()
        }
        compose.onNodeWithTag("game_score").assertTextEquals("${latin.size - 1} / ${latin.size}")
        compose.runOnIdle { assertEquals(latin.size - 1, store.best(MiniGame.SPELLING, "g")) }
    }

    @Test fun speedCountsAnswersUntilTheTimerEnds() {
        var now = 0L
        val store = GameStore(context, "speed-ui")
        compose.setContent { MedStudyTheme("LIGHT") { MiniGameScreen(MiniGame.SPEED, "g", listOf(deck), "UZ", store, FlashStore(context, "speed-ui"), clock = { now }) {} } }
        compose.onNodeWithTag("speed_start").performClick()
        repeat(3) {
            val shown = compose.onNodeWithTag("speed_term").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].first().text
            compose.onNodeWithText(deck.terms.single { it.latin == shown }.meaning.uz).performClick()
        }
        val shown = compose.onNodeWithTag("speed_term").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].first().text
        (0 until 4).map { compose.onNodeWithTag("speed_option_$it") }.first {
            it.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].first().text != deck.terms.single { t -> t.latin == shown }.meaning.uz
        }.performClick()
        compose.onNodeWithTag("speed_score").assertTextEquals("To‘g‘ri: 3")
        compose.runOnIdle { now = SPEED_SECONDS * 1000L + 1 }
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("game_result").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("game_score").assertTextEquals("3 ta to‘g‘ri")
        compose.onNodeWithText("Xato: 1").assertExists()
        compose.runOnIdle { assertEquals(3, store.best(MiniGame.SPEED, "g")) }
    }

    @Test fun menuListsTheThreeGamesForTheChosenDeck() {
        var opened: Pair<MiniGame, String>? = null
        compose.setContent { MedStudyTheme("LIGHT") { MiniGamesScreen(HostedListState(listOf(deck), false, false) {}, "UZ", GameStore(context, "menu"), open = { g, d -> opened = g to d }) } }
        listOf("Juftlik", "Imlo", "Tezlik raundi").forEach { compose.onNodeWithText(it).assertExists() }
        compose.onNodeWithTag("games_deck_$DICTIONARY_DECK_ID").performClick()
        compose.onNodeWithTag("game_speed").performClick()
        compose.runOnIdle { assertEquals(MiniGame.SPEED to DICTIONARY_DECK_ID, opened) }
    }
}
