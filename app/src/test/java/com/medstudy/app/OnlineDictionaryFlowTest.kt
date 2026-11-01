package com.medstudy.app

import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28],qualifiers="w411dp-h891dp-mdpi")
class OnlineDictionaryFlowTest {
    @org.junit.Before fun resetDictionaryPreference() {
        val context=androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        context.getSharedPreferences("medstudy_settings",android.content.Context.MODE_PRIVATE).edit().remove("dictionary_language").commit()
    }
    @get:Rule val compose=createComposeRule()
    private val entry=OnlineTerm("Columna vertebralis","vertebral column","umurtqa pog‘onasi",1001,"позвоночный столб")
    @Test fun corpusLabelIsApproximateInAllLanguagesWhileSearchKeepsResultCount() {
        var language by mutableStateOf("UZ")
        compose.setContent { MedStudyTheme("LIGHT") { OnlineDictionaryScreen(language,onlineOverride=true,load={listOf(entry)}) } }
        compose.waitUntil(15000) { compose.onAllNodesWithText(entry.latin).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("7000+ so‘z va iboralar · Onlayn").assertExists()
        compose.onNodeWithText("1 natija").assertDoesNotExist()
        compose.mainClock.autoAdvance=false
        compose.onNodeWithTag("dictionary_query").performTextInput("vertebralis")
        compose.mainClock.advanceTimeBy(32)
        compose.onNodeWithText("1 natija").assertDoesNotExist()
        compose.onNodeWithText("Qidirilmoqda…").assertExists()
        compose.mainClock.advanceTimeBy(300)
        compose.mainClock.autoAdvance=true
        compose.waitUntil(15000) { compose.onAllNodesWithText("1 natija").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Tozalash").performClick()
        compose.onNodeWithText("So‘z va iboralar").assertExists()
        compose.onNodeWithText("1 natija").assertDoesNotExist()
        compose.runOnIdle { language="RU" }
        compose.onNodeWithText("7000+ слов и словосочетаний · Онлайн").assertExists()
        compose.onNodeWithText("Слова и словосочетания").assertExists()
        compose.runOnIdle { language="EN" }
        compose.onNodeWithText("7000+ words and phrases · Online").assertExists()
        compose.onNodeWithText("Words and phrases").assertExists()
    }
    @Test fun networkLossHidesResultsAndReconnectReloadsWithPhraseSearch() {
        var online by mutableStateOf(false);var loads=0
        compose.setContent { MedStudyTheme("LIGHT") { OnlineDictionaryScreen("UZ",onlineOverride=online,load={ loads++;listOf(entry) }) } }
        compose.onNodeWithText("Tarmoqqa ulanishni tekshiring").assertExists()
        assertEquals(0,loads)
        compose.runOnIdle { online=true }
        compose.waitUntil(15000) { compose.onAllNodesWithText("Columna vertebralis").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("dictionary_reverse").performClick()
        compose.onNodeWithTag("dictionary_query").performTextInput("umurtqa pog'onasi")
        compose.waitForIdle()
        compose.onNodeWithText("Columna vertebralis").assertExists()
        compose.runOnIdle { online=false }
        compose.onNodeWithText("Tarmoqqa ulanishni tekshiring").assertExists()
        compose.onNodeWithText("Columna vertebralis").assertDoesNotExist()
        compose.runOnIdle { online=true }
        compose.waitUntil(15000) { loads==2 && compose.onAllNodesWithText("Columna vertebralis").fetchSemanticsNodes().isNotEmpty() }
    }
    @Test fun serviceFailureShowsRetryAndCanRecover() {
        var attempts=0
        compose.setContent { MedStudyTheme("LIGHT") { OnlineDictionaryScreen("UZ",onlineOverride=true,load={ attempts++;if(attempts==1) error("unavailable") else listOf(entry) }) } }
        compose.waitUntil(15000) { compose.onAllNodesWithText("Lug‘atni yuklab bo‘lmadi").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Qayta urinish").performScrollTo().performClick()
        compose.waitUntil(15000) { compose.onAllNodesWithText("Columna vertebralis").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(2,attempts)
    }
    @Test fun reverseAndLanguagePickerSearchAllThreeLanguages() {
        compose.setContent { MedStudyTheme("LIGHT") { OnlineDictionaryScreen("UZ",onlineOverride=true,load={listOf(entry)}) } }
        compose.waitUntil(15000) { compose.onAllNodesWithText("Columna vertebralis").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("dictionary_query").performTextInput("Columna vertebralis")
        compose.onNodeWithTag("dictionary_reverse").performClick()
        compose.onNodeWithTag("dictionary_query").assertTextContains("umurtqa pog‘onasi")
        compose.onNodeWithTag("dictionary_direction").assertTextEquals("O‘zbekcha → Lotincha")
        compose.onNodeWithTag("dictionary_language").performClick()
        compose.onNodeWithText("Русский").performClick()
        compose.onNodeWithTag("dictionary_query").performTextReplacement("позвоночный столб")
        compose.waitUntil(15000) { compose.onAllNodesWithText("Columna vertebralis").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("dictionary_reverse").performClick()
        compose.onNodeWithTag("dictionary_query").assertTextContains("Columna vertebralis")
        compose.onNodeWithTag("dictionary_direction").assertTextEquals("Lotincha → Русский")
        compose.onNodeWithTag("dictionary_language").performClick()
        compose.onNodeWithText("English").performClick()
        compose.onNodeWithTag("dictionary_reverse").performClick()
        compose.onNodeWithTag("dictionary_query").assertTextContains("vertebral column")
        compose.onNodeWithTag("dictionary_direction").assertTextEquals("English → Lotincha")
    }

}
