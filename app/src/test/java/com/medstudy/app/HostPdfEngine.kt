package com.medstudy.app

import android.graphics.Bitmap
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.rendering.ImageType
import org.apache.pdfbox.rendering.PDFRenderer
import java.io.File

/** Robolectric 4.14 does not implement PdfRenderer's native methods. Parse actual
 * bundled bytes with PDFBox for host UI tests; no synthetic page counts or images. */
object HostPdfEngine : LessonPdfEngine {
    override fun pageCount(file: File): Int = PDDocument.load(file).use { it.numberOfPages }
    override fun renderPage(file: File, index: Int, width: Int): Bitmap = PDDocument.load(file).use { document ->
        val page = document.getPage(index)
        // Android's compile boot classpath excludes java.desktop; this host-only
        // reflection keeps BufferedImage out of the Android compiler's signatures.
        val renderer = PDFRenderer(document)
        val image = PDFRenderer::class.java.getMethod("renderImage", Int::class.javaPrimitiveType, Float::class.javaPrimitiveType, ImageType::class.java)
            .invoke(renderer, index, width / page.cropBox.width, ImageType.RGB)
        val imageWidth = image.javaClass.getMethod("getWidth").invoke(image) as Int
        val imageHeight = image.javaClass.getMethod("getHeight").invoke(image) as Int
        val pixels = image.javaClass.getMethod("getRGB", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, IntArray::class.java, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
            .invoke(image, 0, 0, imageWidth, imageHeight, null, 0, imageWidth) as IntArray
        Bitmap.createBitmap(pixels, imageWidth, imageHeight, Bitmap.Config.ARGB_8888)
    }
}
