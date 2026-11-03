package com.medstudy.app

import android.content.Context
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.test.core.app.ApplicationProvider
import com.medstudy.app.data.ResourceItem
import org.junit.Assert.*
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
    private val resource = ResourceItem(id = 10, topicId = 3, subjectId = 1, titleUz = "Odam organizmi — PDF",
        titleRu = "Организм человека — PDF", titleEn = "The human body — PDF",
        contentUz = "16 betli PDF qo‘llanma", contentRu = "", contentEn = "",
        subjectUz = "Anatomiya", subjectRu = "Анатомия", subjectEn = "Anatomy",
        materialType = "PDF", assetPath = "lessons/human_body.pdf")
    private val file = lessonPath(resource.assetPath, "UZ")
    private fun zoom() = compose.onNodeWithTag("pdf_zoom").fetchSemanticsNode().config[SemanticsProperties.StateDescription]

    private fun prepare(): Context {
        val context = ApplicationProvider.getApplicationContext<Context>()
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(context, androidx.work.Configuration.Builder().setExecutor(androidx.work.testing.SynchronousExecutor()).build())
        context.getSharedPreferences("medstudy_media_pdf-test", Context.MODE_PRIVATE).edit().clear().commit()
        installTestPdf(context)
        return context
    }

    @Test fun pdfOpensFullscreenJumpsFromCounterPinchZoomsAndRestoresPosition() {
        val context = prepare()
        val tester = StateRestorationTester(compose)
        tester.setContent { MedStudyTheme("LIGHT") {
            MediaLessonScreen(resource, "UZ", "pdf-test", false, Modifier.fillMaxSize(), pdfEngine = HostPdfEngine) { }
        } }
        compose.waitUntil(20_000) { compose.onAllNodesWithContentDescription("PDF: 1-bet").fetchSemanticsNodes().isNotEmpty() }
        // Straight into the reader: no intro card, no small-screen mode and no extra reader controls.
        compose.onNodeWithTag("pdf_fullscreen").assertExists()
        listOf("Onlayn ko‘rish", "O‘qib bo‘ldim", "Betga o'tish", "Tungi rejim", "100%").forEach { compose.onNodeWithText(it).assertDoesNotExist() }
        listOf("Kattalashtirish", "Kichraytirish", "To'liq ekran").forEach { compose.onNodeWithContentDescription(it).assertDoesNotExist() }
        compose.onNodeWithContentDescription("Chiqish").assertExists()
        // The fixture is installed as an offline copy, so the toolbar shows the downloaded state.
        compose.onNodeWithContentDescription("Yuklangan").assertExists()
        compose.onNodeWithContentDescription("Yuklab olish").assertDoesNotExist()
        compose.onNodeWithTag("pdf_page_counter").assertTextEquals("1 / 16")
        compose.onNodeWithTag("pdf_page_counter").performClick()
        compose.onNodeWithText("1–16").performTextReplacement("2")
        compose.onNodeWithText("Ochish").performClick()
        compose.waitUntil(15_000) { compose.onAllNodesWithContentDescription("PDF: 2-bet").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("pdf_page_counter").assertTextEquals("2 / 16")
        assertEquals("100%", zoom())
        compose.onNodeWithTag("pdf_zoom").performTouchInput {
            pinch(center - Offset(40f, 0f), center - Offset(200f, 0f), center + Offset(40f, 0f), center + Offset(200f, 0f))
        }
        compose.runOnIdle { assertNotEquals("100%", zoom()) }
        val pinched = zoom()
        compose.waitUntil(15_000) { MediaProgressStore(context, "pdf-test").page(file) == 1 }
        tester.emulateSavedInstanceStateRestore()
        compose.waitUntil(20_000) { compose.onAllNodesWithContentDescription("PDF: 2-bet").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("pdf_page_counter").assertTextEquals("2 / 16")
        compose.onNodeWithTag("pdf_fullscreen").assertExists()
        assertEquals(pinched, zoom())
    }

    @Test fun toolbarDownloadIconQueuesTheOfflineCopy() {
        val context = prepare()
        // Read from the online preview cache only, so the lesson is not yet downloaded.
        val installed = LessonDownloads.target(context, file)
        installed.copyTo(java.io.File(context.cacheDir, "preview-${lessonFileSpec(file).sha256}.pdf"), overwrite = true)
        installed.delete()
        compose.setContent { MedStudyTheme("LIGHT") {
            MediaLessonScreen(resource, "UZ", "pdf-test", false, Modifier.fillMaxSize(), pdfEngine = HostPdfEngine) { }
        } }
        compose.waitUntil(20_000) { compose.onAllNodesWithContentDescription("PDF: 1-bet").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Yuklab olish").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithContentDescription("Yuklab olish").fetchSemanticsNodes().isEmpty() }
        compose.runOnIdle {
            val work = androidx.work.WorkManager.getInstance(context).getWorkInfosForUniqueWork(LessonDownloads.workName(file)).get()
            assertTrue(work.isNotEmpty())
        }
        LessonDownloads.cancel(context, file)
    }

    @Test fun exitClosesTheReaderAndTheLastPageMarksTheLessonRead() {
        prepare()
        var closed = false
        var finished = 0
        compose.setContent { MedStudyTheme("LIGHT") {
            MediaLessonScreen(resource, "UZ", "pdf-test", false, Modifier.fillMaxSize(), pdfEngine = HostPdfEngine, close = { closed = true }) { finished++ }
        } }
        compose.waitUntil(20_000) { compose.onAllNodesWithContentDescription("PDF: 1-bet").fetchSemanticsNodes().isNotEmpty() }
        compose.runOnIdle { assertEquals(0, finished) }
        compose.onNodeWithTag("pdf_continuous_list").performScrollToIndex(15)
        compose.waitUntil(15_000) { finished > 0 }
        compose.onNodeWithContentDescription("Chiqish").performClick()
        compose.runOnIdle { assertTrue(closed) }
    }
}
