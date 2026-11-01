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

    @Test fun suppliedPdfHasTwelveRenderablePages() {
        val file = installTestPdf(context)
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }
        assertEquals("165e87ed86624373528353f6b1f8c3c594bdbc895cd08a6896910a24faac7e51", digest)
        assertEquals(12, HostPdfEngine.pageCount(file))
        for (index in listOf(0, 11)) {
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
        assertEquals(77752728L, lessonFileSpec("lessons/anatomy_intro.mp4").bytes)
    }

    @Test fun mediaPositionsPersistAndAreIsolatedBetweenAccounts() {
        val path = "lessons/anatomy_intro.mp4"
        MediaProgressStore(context, "student-one").savePosition(path, 245000L)
        MediaProgressStore(context, "student-one").savePage("lessons/anatomy_intro.pdf", 7)
        assertEquals(245000L, MediaProgressStore(context, "student-one").position(path))
        assertEquals(7, MediaProgressStore(context, "student-one").page("lessons/anatomy_intro.pdf"))
        assertEquals(0L, MediaProgressStore(context, "student-two").position(path))
        assertEquals(0, MediaProgressStore(context, null).page("lessons/anatomy_intro.pdf"))
    }
}

fun installTestPdf(context: Context): java.io.File {
    val file = LessonDownloads.target(context, "lessons/anatomy_intro.pdf")
    requireNotNull(BundledMediaTest::class.java.classLoader?.getResourceAsStream("lessons/anatomy_intro.pdf")).use { input ->
        file.outputStream().use { input.copyTo(it) }
    }
    return file
}
