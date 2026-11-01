package com.medstudy.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28],qualifiers="w411dp-h891dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DictionaryVisualTest {
    @org.junit.Before fun resetDictionaryPreference() {
        val context=androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        context.getSharedPreferences("medstudy_settings",android.content.Context.MODE_PRIVATE).edit().remove("dictionary_language").commit()
    }
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    @Test fun fullCorpusSearchDisplaysWordAndPhraseResults() {
        val data=OnlineDictionary.parseCatalog(compose.activity.assets.open("dictionary/catalog-v4.json").bufferedReader().use {it.readText()})
        compose.setContent { MedStudyTheme("LIGHT") { OnlineDictionaryScreen("UZ",onlineOverride=true,load={data}) } }
        compose.waitUntil(15000) { compose.onAllNodesWithText("EN · from").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("7000+ so‘z va iboralar · Onlayn").assertExists()
        compose.onNodeWithText("8318 natija").assertDoesNotExist()
        compose.onNodeWithText("So‘z va iboralar").assertExists()
        compose.onNodeWithTag("dictionary_query").performTextInput("columna vertebralis")
        compose.waitUntil(15000) { compose.onAllNodesWithText("Umurtqa pog‘onasi").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Umurtqa pog‘onasi").assertExists()
        compose.onNodeWithText("EN · vertebral column").assertExists()
        compose.onNodeWithText("Manba: Lotin tili · 2005 · 120-bet").assertDoesNotExist()
        compose.onNodeWithContentDescription("Manba haqida").assertDoesNotExist()
        compose.onNodeWithText("Kitobga asoslangan lug‘at · Onlayn").assertDoesNotExist()
        compose.onNodeWithText("Avtomatik tarjima").assertDoesNotExist()
        compose.runOnUiThread {
            val view=compose.activity.window.decorView
            val bitmap=android.graphics.Bitmap.createBitmap(view.width,view.height,android.graphics.Bitmap.Config.ARGB_8888)
            view.draw(android.graphics.Canvas(bitmap))
            val output=java.io.File("/tmp/medstudy10-preview/dictionary.png").apply { parentFile!!.mkdirs() }
            output.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it) }
            bitmap.recycle()
        }
    }
    @Test fun russianOnlyEntryDisplaysWithoutBlankComparison() {
        compose.activity.getSharedPreferences("medstudy_settings",android.content.Context.MODE_PRIVATE).edit().putString("dictionary_language","RU").commit()
        val data=OnlineDictionary.parseCatalog(compose.activity.assets.open("dictionary/catalog-v4.json").bufferedReader().use {it.readText()})
        compose.setContent { MedStudyTheme("LIGHT") { OnlineDictionaryScreen("UZ",onlineOverride=true,load={data}) } }
        compose.onNodeWithTag("dictionary_query").performTextInput("tendo musculi bicipitis brachii")
        compose.waitUntil(15000) {compose.onAllNodesWithText("Сухожилие двуглавой мышцы плеча").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Сухожилие двуглавой мышцы плеча").assertExists()
        compose.onNodeWithText("EN · ").assertDoesNotExist()
        compose.onNodeWithText("1 natija").assertExists()
    }

}
