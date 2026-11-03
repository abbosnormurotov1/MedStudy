package com.medstudy.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.File
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** PDF rendering requires a local seekable file. Preview cache is separate from explicit downloads. */
object LessonFiles {
    private val pdfMutex = Mutex()
    suspend fun pdfFile(context: Context, assetPath: String): File = pdfMutex.withLock {
        require(assetPath.endsWith(".pdf") && lessonFileSpecs.any { it.path == assetPath })
        LessonDownloads.available(context, assetPath)?.let { return@withLock it }
        val spec = lessonFileSpec(assetPath)
        val target = File(context.cacheDir, "preview-${spec.sha256}.pdf")
        if (target.isFile && target.length() == spec.bytes) return@withLock target
        transferLesson(lessonUrl(assetPath), spec, target)
        target
    }

    private fun <T> withPdf(file: File, block: (PdfRenderer) -> T): T {
        val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = try { PdfRenderer(descriptor) } catch (e: Exception) { descriptor.close(); throw e }
        return renderer.use(block)
    }

    fun pageCount(file: File): Int = withPdf(file) { it.pageCount }

    fun renderPage(file: File, index: Int, width: Int): Bitmap = withPdf(file) { renderer ->
        require(index in 0 until renderer.pageCount)
        renderer.openPage(index).use { page ->
            val safeWidth = width.coerceIn(400, 1440)
            val height = (safeWidth.toLong() * page.height / page.width).toInt().coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(safeWidth, height, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Color.WHITE)
            try { page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY) }
            catch (e: Exception) { bitmap.recycle(); throw e }
            bitmap
        }
    }
}

class MediaProgressStore(context: Context, accountId: String?) {
    private val prefs = context.getSharedPreferences("medstudy_media_${accountId ?: "guest"}", Context.MODE_PRIVATE)
    fun pdfOffset(path: String): Int = prefs.getInt("offset:$path", 0).coerceAtLeast(0)
    fun savePdfPosition(path: String, page: Int, offset: Int) { prefs.edit().putInt("page:$path", page.coerceAtLeast(0)).putInt("offset:$path", offset.coerceAtLeast(0)).apply() }
    fun page(path: String): Int = prefs.getInt("page:$path", 0).coerceAtLeast(0)
    fun savePage(path: String, page: Int) { prefs.edit().putInt("page:$path", page.coerceAtLeast(0)).apply() }
    fun videoBookmark(path: String): Long? = if(prefs.contains("bookmark:$path")) prefs.getLong("bookmark:$path",0).coerceAtLeast(0) else null
    fun saveVideoBookmark(path: String, position: Long) { prefs.edit().putLong("bookmark:$path",position.coerceAtLeast(0)).apply() }
    fun position(path: String): Long = prefs.getLong("position:$path", 0).coerceAtLeast(0)
    fun savePosition(path: String, position: Long) { prefs.edit().putLong("position:$path", position.coerceAtLeast(0)).apply() }
}

/** The Android implementation is separate so host UI tests can use a real PDF parser. */
interface LessonPdfEngine {
    fun pageCount(file: File): Int
    fun renderPage(file: File, index: Int, width: Int): Bitmap
}
object AndroidLessonPdfEngine : LessonPdfEngine {
    override fun pageCount(file: File) = LessonFiles.pageCount(file)
    override fun renderPage(file: File, index: Int, width: Int) = LessonFiles.renderPage(file, index, width)
}
