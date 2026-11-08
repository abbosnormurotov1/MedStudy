package com.medstudy.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BundledMediaTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun suppliedPdfHasSixteenRenderablePages() {
        val file = installTestPdf(context)
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }
        assertEquals("0c601064a97b58bb4cd804b2cfca03e0a5be363cf98d6a0f0ab49d34ac8f35c5", digest)
        assertEquals(16, HostPdfEngine.pageCount(file))
        for (index in listOf(0, 15)) {
            val bitmap = HostPdfEngine.renderPage(file, index, 600)
            try {
                assertEquals(600, bitmap.width)
                assertTrue(bitmap.height > bitmap.width)
                var ink = 0
                for (x in 0 until bitmap.width step 8) for (y in 0 until bitmap.height step 8) {
                    if ((bitmap.getPixel(x, y) and 0xFFFFFF) != 0xFFFFFF) ink++
                }
                assertTrue("PDF page must contain visible scanned content", ink > 20)
            } finally { bitmap.recycle() }
        }
    }

    @Test fun mediaBytesAreNotPackagedInTheApplication() {
        assertFalse(context.assets.list("lessons").orEmpty().any { it.endsWith(".mp4") || it.endsWith(".pdf") })
        assertEquals(287204L, lessonFileSpec("lessons/human_body_uz.pdf").bytes)
        assertTrue(lessonFileSpecs.none { it.path in retiredLessonPaths })
    }

    @Test fun mediaPositionsPersistAndAreIsolatedBetweenAccounts() {
        val path = "lessons/test.mp4"
        MediaProgressStore(context, "student-one").savePosition(path, 245000L)
        MediaProgressStore(context, "student-one").savePage("lessons/human_body_uz.pdf", 7)
        assertEquals(245000L, MediaProgressStore(context, "student-one").position(path))
        assertEquals(7, MediaProgressStore(context, "student-one").page("lessons/human_body_uz.pdf"))
        assertEquals(0L, MediaProgressStore(context, "student-two").position(path))
        assertEquals(0, MediaProgressStore(context, null).page("lessons/human_body_uz.pdf"))
    }

    @Test fun lessonFileFollowsTheInterfaceLanguage() {
        val lesson = "lessons/human_body.pdf"
        assertEquals("lessons/human_body_uz.pdf", lessonPath(lesson, "UZ"))
        assertEquals("lessons/human_body_ru.pdf", lessonPath(lesson, "RU"))
        assertEquals("lessons/human_body_en.pdf", lessonPath(lesson, "EN"))
        assertEquals("lessons/human_body_uz.pdf", lessonPath(lesson, "DE"))
        assertEquals("lessons/other.pdf", lessonPath("lessons/other.pdf", "RU"))
        assertEquals("lessons/osteology_ru.pdf", lessonPath("lessons/osteology.pdf", "RU"))
        assertEquals("lessons/osteology_en.pdf", lessonPath("lessons/osteology.pdf", "EN"))
        assertEquals("lessons/cardiac_pathology_ru.pdf", lessonPath("lessons/cardiac_pathology.pdf", "RU"))
        assertEquals("lessons/cardiac_pathology_en.pdf", lessonPath("lessons/cardiac_pathology.pdf", "EN"))
        introductoryLessons.filter { it.type == "PDF" }.forEach { l -> assertEquals(setOf("UZ", "RU", "EN"), l.files.keys) }
        introductoryLessons.forEach { l -> assertTrue("UZ" in l.files); l.files.values.forEach { lessonFileSpec(it) } }
    }

    @Test fun uzbekOnlyVideoFollowsThePdfAndIsHiddenInOtherLanguages() {
        val video = introductoryLessons.single { it.type == "VIDEO" }
        val pdf = introductoryLessons.single { it.assetPath == "lessons/cardiac_pathology.pdf" }
        assertEquals(LessonSection.ISCHEMIC_HEART, video.section)
        assertTrue(pdf.title.uz < video.title.uz)          // resources are listed by title, so the PDF comes first
        assertEquals("lessons/cardiac_pathology_uz.mp4", lessonPath(video.assetPath, "UZ"))
        assertTrue(lessonAvailable(video.assetPath, "UZ"))
        assertFalse(lessonAvailable(video.assetPath, "RU")); assertFalse(lessonAvailable(video.assetPath, "EN"))
        assertTrue(lessonAvailable(pdf.assetPath, "RU")); assertTrue(lessonAvailable("lessons/other.pdf", "EN"))
        assertEquals(79897484L, lessonFileSpec("lessons/cardiac_pathology_uz.mp4").bytes)
    }

    @Test fun upgradeFreesRetiredOfflineLessons() {
        val dir = LessonDownloads.directory(context)
        val kept = installTestPdf(context)
        val oldVideo = java.io.File(dir, "ae60d9be1b66e78c530bc1705a000844f5b382b1adf7c8f56b66c4ad2fef85c9.mp4").apply { writeText("old") }
        val inFlight = java.io.File(dir, "lesson-0c601064a97b-1.part").apply { writeText("partial") }
        val oldPreview = java.io.File(context.cacheDir, "preview-165e87ed86624373528353f6b1f8c3c594bdbc895cd08a6896910a24faac7e51.pdf").apply { writeText("old") }
        LessonDownloads.pruneRetired(context)
        assertTrue(kept.isFile); assertTrue(inFlight.isFile)
        assertFalse(oldVideo.exists()); assertFalse(oldPreview.exists())
        inFlight.delete()
    }
}

fun installTestPdf(context: Context, path: String = "lessons/human_body_uz.pdf"): java.io.File {
    val file = LessonDownloads.target(context, path)
    requireNotNull(BundledMediaTest::class.java.classLoader?.getResourceAsStream(path)).use { input ->
        file.outputStream().use { input.copyTo(it) }
    }
    return file
}
