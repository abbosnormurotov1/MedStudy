package com.medstudy.app

import android.content.Context
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.test.core.app.ApplicationProvider
import com.medstudy.app.data.ResourceItem
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MediaLessonFlowTest {
    @get:Rule val compose = createComposeRule()
    @Test fun opensSuppliedPdfChangesPageZoomsAndRestoresPosition() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(context, androidx.work.Configuration.Builder().setExecutor(androidx.work.testing.SynchronousExecutor()).build())
        context.getSharedPreferences("medstudy_media_pdf-test", Context.MODE_PRIVATE).edit().clear().commit()
        installTestPdf(context)
        val tester = StateRestorationTester(compose)
        val resource = ResourceItem(id = 10, topicId = 3, subjectId = 1, titleUz = "Anatomiyaga kirish — PDF",
            titleRu = "Введение в анатомию — PDF", titleEn = "Introduction to anatomy — PDF",
            contentUz = "12 betli PDF konspekt", contentRu = "", contentEn = "",
            subjectUz = "Anatomiya", subjectRu = "Анатомия", subjectEn = "Anatomy",
            materialType = "PDF", assetPath = "lessons/anatomy_intro.pdf")
        tester.setContent { MedStudyTheme("LIGHT") {
            MediaLessonScreen(resource, "UZ", "pdf-test", false, Modifier.fillMaxSize(), pdfEngine = HostPdfEngine) { }
        } }
        compose.waitUntil(20_000) { compose.onAllNodesWithContentDescription("PDF: 1-bet").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("pdf_fullscreen").assertExists()
        compose.onNodeWithTag("pdf_page_counter").assertTextEquals("1 / 12")
        compose.onNodeWithText("Betga o'tish").performClick()
        compose.onNodeWithText("1–12").performTextReplacement("2")
        compose.onNodeWithText("Ochish").performClick()
        compose.waitUntil(15_000) { compose.onAllNodesWithContentDescription("PDF: 2-bet").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Tungi rejim").performClick()
        compose.onNodeWithTag("pdf_continuous_list").performScrollToIndex(0)
        compose.waitUntil(15_000) { compose.onAllNodesWithContentDescription("PDF: 1-bet").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Keyingi bet").assertDoesNotExist()
        compose.onNodeWithTag("pdf_continuous_list").performTouchInput { swipeUp(durationMillis = 1200) }
        compose.waitUntil(15_000) { val saved = MediaProgressStore(context, "pdf-test"); saved.page(resource.assetPath) > 0 || saved.pdfOffset(resource.assetPath) > 0 }
        compose.onNodeWithTag("pdf_continuous_list").performScrollToIndex(1)
        compose.waitUntil(15_000) { compose.onAllNodesWithContentDescription("PDF: 2-bet").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Kattalashtirish").performClick()
        compose.onNodeWithText("150%").assertExists()
        compose.onNodeWithContentDescription("To'liq ekran").performClick()
        compose.onNodeWithTag("pdf_fullscreen").assertDoesNotExist()
        compose.onNodeWithTag("pdf_continuous_list").assertExists()
        compose.onNodeWithContentDescription("To'liq ekran").performClick()
        compose.onNodeWithTag("pdf_fullscreen").assertExists()
        tester.emulateSavedInstanceStateRestore()
        compose.waitUntil(20_000) { compose.onAllNodesWithContentDescription("PDF: 2-bet").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("pdf_page_counter").assertTextEquals("2 / 12")
        compose.onNodeWithText("150%").assertExists()
        compose.onNodeWithTag("pdf_fullscreen").assertExists()
        compose.runOnIdle { assertEquals(1, MediaProgressStore(context, "pdf-test").page(resource.assetPath)) }
    }
}
