package com.medstudy.app

import android.content.Context
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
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
class PdfTextTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    /** First page: "Processus spinosus umurtqa suyagi" on one line, "Femur" below; second page: "suyagi femur". */
    private val layer = parsePdfText("""{"schema":1,"pages":[
        {"ratio":0.7071,"words":[[0.10,0.10,0.28,0.14,"Processus"],[0.30,0.10,0.48,0.14,"spinosus"],[0.50,0.10,0.66,0.14,"umurtqa"],[0.68,0.10,0.82,0.14,"suyagi."],
                                 [0.10,0.30,0.22,0.34,"Femur"]]},
        {"ratio":0.7071,"words":[[0.10,0.10,0.24,0.14,"suyagi"],[0.26,0.10,0.38,0.14,"femur"]]}]}""")
    private val terms = listOf(
        OnlineTerm("processus spinosus", "spinous process", "qirrali o‘siq", null, "остистый отросток"),
        OnlineTerm("processus", "process", "o‘siq", null, "отросток"),
        OnlineTerm("femur", "femur", "son suyagi", null, "бедренная кость"),
        OnlineTerm("vertebra", "vertebra", "umurtqa", null, "позвонок"))

    @Test fun hostedTextLayersMatchTheLessonPdfs() {
        assertEquals(lessonFileSpecs.filter { it.path.endsWith(".pdf") }.map { textLayerPath(it.path) }.toSet(), textLayerSpecs.map { it.path }.toSet())
        textLayerSpecs.forEach { assertTrue(it.bytes in 1..2_000_000); assertEquals(64, it.sha256.length) }
        assertEquals("lessons/osteology_ru.words.json", textLayerPath("lessons/osteology_ru.pdf"))
    }

    @Test fun wordsAreFoundUnderTheFingerOrNearbyOnTheLine() {
        val page = layer[0]
        assertEquals(1, wordAt(page, 0.35f, 0.12f))
        assertEquals(1, wordAt(page, 0.485f, 0.12f))    // in the gap, nearest is "spinosus"
        assertNull(wordAt(page, 0.5f, 0.6f))            // empty space
        assertEquals("Processus spinosus umurtqa", pageText(page, 0, 2))
        assertEquals("suyagi", cleanWord("«suyagi.»"))
    }

    @Test fun lookupPrefersTheTwoWordLatinTermThenTheWordThenItsTranslation() {
        val page = layer[0]
        assertEquals("processus spinosus", lookupWord(terms, page, 0, DictionaryLanguage.UZ).first().latin)
        assertEquals("femur", lookupWord(terms, page, 4, DictionaryLanguage.UZ).single().latin)
        // An Uzbek word finds the Latin term it translates.
        assertEquals("vertebra", lookupWord(terms, page, 2, DictionaryLanguage.UZ).first().latin)
    }

    @Test fun searchFindsWordsAndPhrasesAcrossPages() {
        assertEquals(listOf(Triple(0, 4, 4), Triple(1, 1, 1)), searchPdf(layer, "FEMUR"))
        assertEquals(listOf(Triple(0, 0, 1)), searchPdf(layer, "processus spin"))
        // A phrase may run on to the next line, as the text flows.
        assertEquals(listOf(Triple(0, 3, 4), Triple(1, 0, 1)), searchPdf(layer, "suyagi femur"))
        assertTrue(searchPdf(layer, "x").isEmpty())
    }

    @Test fun marksArePerAccountAndPerFile() {
        val store = PdfMarkStore(context, "marks-a")
        store.save("a.pdf", emptyList())
        store.upsert("a.pdf", PdfMark("m2", 1, 0, 1, markColours[1], "", 2))
        store.upsert("a.pdf", PdfMark("m1", 0, 2, 3, markColours[0], "eslatma", 1))
        assertEquals(listOf("m1", "m2"), store.marks("a.pdf").map { it.id })
        assertEquals("eslatma", store.marks("a.pdf").first().note)
        assertTrue(store.marks("b.pdf").isEmpty())
        assertTrue(PdfMarkStore(context, "marks-b").marks("a.pdf").isEmpty())
        assertEquals(listOf("m2"), store.delete("a.pdf", "m1").map { it.id })
        assertThrows(Exception::class.java) { parsePdfText("""{"schema":2,"pages":[]}""") }
    }

    private val resource = ResourceItem(id = 10, topicId = 3, subjectId = 1, titleUz = "Odam organizmi — PDF",
        titleRu = "", titleEn = "", contentUz = "", contentRu = "", contentEn = "",
        subjectUz = "Anatomiya", subjectRu = "Анатомия", subjectEn = "Anatomy", materialType = "PDF", assetPath = "lessons/human_body.pdf")

    private fun openReader(account: String) {
        val context = context
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(context, androidx.work.Configuration.Builder().setExecutor(androidx.work.testing.SynchronousExecutor()).build())
        context.getSharedPreferences("medstudy_media_$account", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("medstudy_pdfmarks_$account", Context.MODE_PRIVATE).edit().clear().commit()
        installTestPdf(context)
        var now = 1_000L
        compose.setContent { MedStudyTheme("LIGHT") {
            MediaLessonScreen(resource, "UZ", account, false, Modifier.fillMaxSize(), pdfEngine = HostPdfEngine,
                textLayer = { layer }, dictionary = { terms }, clock = { now++ }) { }
        } }
        compose.waitUntil(20_000) { compose.onAllNodesWithContentDescription("PDF: 1-bet").fetchSemanticsNodes().isNotEmpty() }
    }

    /** A single tap is reported once the double-tap timeout has passed. */
    private fun SemanticsNodeInteraction.at(x: Float, y: Float) { performTouchInput { click(Offset(width * x, height * y)) }; compose.mainClock.advanceTimeBy(500) }

    @Test fun tappingAWordShowsItsDictionaryEntry() {
        openReader("pdf-lookup")
        compose.onNodeWithTag("pdf_page_0").at(0.2f, 0.12f)
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("pdf_term").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("pdf_lookup").assertExists()
        compose.onAllNodesWithText("processus spinosus")[0].assertExists()
        compose.onNodeWithText("qirrali o‘siq").assertExists()
        compose.onNodeWithContentDescription("Yopish").performClick()
        compose.onNodeWithTag("pdf_lookup").assertDoesNotExist()
    }

    @Test fun longPressDragHighlightsWithANoteAndTheListOpensIt() {
        openReader("pdf-marks")
        compose.onNodeWithTag("pdf_marks").performClick()
        compose.onNodeWithTag("pdf_marks_empty").assertExists()
        compose.onNodeWithText("Yopish").performClick()
        compose.onNodeWithTag("pdf_page_0").performTouchInput {
            down(Offset(width * 0.2f, height * 0.12f)); advanceEventTime(1_000)
            moveTo(Offset(width * 0.5f, height * 0.12f)); moveTo(Offset(width * 0.6f, height * 0.12f)); up()
        }
        compose.onNodeWithTag("pdf_selection").assertExists()
        compose.onNodeWithText("“Processus spinosus umurtqa”").assertExists()
        compose.onNodeWithTag("pdf_note").performClick()
        compose.onNodeWithTag("pdf_note_field").performTextInput("O‘tkir o‘siq emas, qirrali!")
        compose.onNodeWithTag("pdf_note_save").performClick()
        compose.onNodeWithTag("pdf_mark_note").assertTextEquals("O‘tkir o‘siq emas, qirrali!")
        compose.runOnIdle {
            val saved = PdfMarkStore(context, "pdf-marks").marks(lessonPath(resource.assetPath, "UZ")).single()
            assertEquals(Triple(0, 0, 2), Triple(saved.page, saved.start, saved.end))
        }
        // Tapping a highlighted word opens the highlight, not the dictionary.
        compose.onNodeWithContentDescription("Yopish").performClick()
        compose.onNodeWithTag("pdf_page_0").at(0.55f, 0.12f)
        compose.onNodeWithTag("pdf_mark_panel").assertExists()
        compose.onNodeWithTag("pdf_marks").performClick()
        compose.onNodeWithTag("pdf_marks_list").assertExists()
        compose.onNodeWithText("Processus spinosus umurtqa").assertExists()
        compose.onNodeWithText("Yopish").performClick()
        compose.onNodeWithTag("pdf_delete_mark").performClick()
        compose.runOnIdle { assertTrue(PdfMarkStore(context, "pdf-marks").marks(lessonPath(resource.assetPath, "UZ")).isEmpty()) }
    }

    @Test fun searchCountsMatchesAndStepsThroughThem() {
        openReader("pdf-search")
        compose.onNodeWithTag("pdf_search").performClick()
        compose.onNodeWithTag("pdf_search_field").performTextInput("femur")
        compose.onNodeWithTag("pdf_search_count").assertTextEquals("1/2")
        compose.onNodeWithTag("pdf_search_next").performClick()
        compose.onNodeWithTag("pdf_search_count").assertTextEquals("2/2")
        compose.onNodeWithTag("pdf_search_field").performTextReplacement("yo‘q so‘z")
        compose.onNodeWithTag("pdf_search_count").assertTextEquals("0")
    }
}
