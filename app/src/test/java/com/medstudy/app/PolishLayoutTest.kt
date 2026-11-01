package com.medstudy.app

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28], qualifiers="w320dp-h640dp-mdpi", application=MedStudyTestApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PolishLayoutTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()

    @Test fun compactRussianSettingsKeepAllChoicesAndReminderReachable() {
        compose.setContent { CompositionLocalProvider(LocalDensity provides Density(1f, 1.3f)) { MedStudyTheme("DARK") { Surface { SettingsScreen("RU", {}, "DARK", {}) } } } }
        compose.onNodeWithText("Русский").assertIsDisplayed()
        compose.onNodeWithText("Тёмная").performScrollTo().assertIsDisplayed()
        capture("settings-ru-compact-dark")
        compose.onNodeWithText("Время напоминания",substring=true).performScrollTo().assertIsDisplayed()
    }

    @Test fun dictionarySearchRemainsAccessibleAfterScrollingResults() {
        val data=(1..80).map { OnlineTerm("Term $it", "meaning $it", "izoh $it", null) }
        compose.setContent { MedStudyTheme("LIGHT") { Surface { OnlineDictionaryScreen("UZ",onlineOverride=true,load={data}) } } }
        compose.waitUntil(15000) { compose.onAllNodesWithText("Term 1").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("online_dictionary").performScrollToNode(hasText("Term 20"))
        compose.onNodeWithTag("dictionary_query").assertIsDisplayed().performTextInput("Term 20")
        compose.waitUntil(15000) { compose.onAllNodesWithText("1 natija").fetchSemanticsNodes().isNotEmpty() }
        capture("dictionary-compact")
    }

    @Test @Config(qualifiers="w1000dp-h700dp-mdpi")
    fun tabletOnboardingStaysCenteredAndCanFinishAllSteps() {
        var finished=false
        compose.setContent { MedStudyTheme("LIGHT") { Surface { OnboardingScreen("EN", {}) {finished=true} } } }
        val form=compose.onNodeWithTag("onboarding").fetchSemanticsNode().boundsInRoot
        org.junit.Assert.assertTrue(form.width <= 560.5f)
        org.junit.Assert.assertTrue(form.left > 100f)
        capture("onboarding-tablet")
        compose.onNodeWithText("Next").performClick()
        compose.onNodeWithText("Next").performClick()
        compose.onNodeWithText("Get started").performClick()
        compose.runOnIdle { org.junit.Assert.assertTrue(finished) }
    }

    private fun capture(name:String) {
        compose.waitForIdle()
        compose.runOnUiThread {
            val view=compose.activity.window.decorView
            val image=android.graphics.Bitmap.createBitmap(view.width,view.height,android.graphics.Bitmap.Config.ARGB_8888)
            view.draw(android.graphics.Canvas(image))
            val output=java.io.File("/tmp/medstudy-ui-preview/$name.png").apply {parentFile!!.mkdirs()}
            output.outputStream().use {image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
            image.recycle()
        }
    }
}
