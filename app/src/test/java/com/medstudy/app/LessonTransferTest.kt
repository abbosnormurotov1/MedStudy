package com.medstudy.app

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files
import java.security.MessageDigest

class LessonTransferTest {
    private val data = "actual lesson bytes".toByteArray()
    private val hash = MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it) }
    private val spec = LessonFileSpec("lessons/test.pdf", data.size.toLong(), hash)
    private class Response(url: URL, val bytes: ByteArray, val status: Int = 200) : HttpURLConnection(url) {
        override fun connect() {}
        override fun disconnect() {}
        override fun usingProxy() = false
        override fun getResponseCode() = status
        override fun getInputStream() = ByteArrayInputStream(bytes)
        override fun getHeaderFieldLong(name: String?, default: Long) = bytes.size.toLong()
    }
    private fun target() = File(Files.createTempDirectory("lesson-test").toFile(), "lesson.pdf")

    @Test fun verifiedBytesAreInstalledAtomically() = runBlocking {
        val f = target()
        try {
            File(f.parentFile, "lesson-${spec.sha256.take(12)}-abandoned.part").writeText("interrupted bytes")
            var reported = 0L
            transferLesson("https://media.example/lesson.pdf", spec, f, { Response(it, data) }) { reported = it }
            assertArrayEquals(data, f.readBytes())
            assertEquals(data.size.toLong(), reported)
            assertEquals(listOf("lesson.pdf"), f.parentFile!!.list()!!.toList())
        } finally { f.parentFile!!.deleteRecursively() }
    }

    @Test fun wrongHashNeverReplacesAnExistingDownload() = runBlocking {
        val f = target(); f.writeText("previous working file")
        try {
            try {
                transferLesson("https://media.example/lesson.pdf", spec.copy(sha256 = "bad"), f, { Response(it, data) })
                fail("Corrupted download accepted")
            } catch (_: LessonIntegrityException) { }
            assertEquals("previous working file", f.readText())
            assertEquals(listOf("lesson.pdf"), f.parentFile!!.list()!!.toList())
        } finally { f.parentFile!!.deleteRecursively() }
    }

    @Test fun truncatedAndHttpErrorResponsesLeaveNoDownloadedFile() = runBlocking {
        for (response in listOf(200, 403, 404, 429)) {
            val f = target()
            try {
                try {
                    transferLesson("https://media.example/lesson.pdf", spec, f, { Response(it, data.copyOf(3), response) })
                    fail("Invalid response accepted")
                } catch (_: java.io.IOException) { }
                assertFalse(f.exists())
                assertTrue(f.parentFile!!.list()!!.isEmpty())
            } finally { f.parentFile!!.deleteRecursively() }
        }
    }

    @Test fun cancelledDownloadLeavesNoPartialOrCompletedFile() = runBlocking {
        val f = target()
        try {
            try {
                transferLesson("https://media.example/lesson.pdf", spec, f, { Response(it, data) }) { throw kotlinx.coroutines.CancellationException() }
                fail("Cancellation ignored")
            } catch (_: kotlinx.coroutines.CancellationException) { }
            assertFalse(f.exists())
            assertTrue(f.parentFile!!.list()!!.isEmpty())
        } finally { f.parentFile!!.deleteRecursively() }
    }

    @Test fun catalogUrlsRequireHttpsAndRejectUnknownPaths() {
        assertEquals("https://media.example/lessons/human_body_uz.pdf", lessonUrl("lessons/human_body_uz.pdf", "https://media.example/"))
        for (base in listOf("http://media.example", "https://user:password@media.example", "https://media.example?token=x")) {
            try { lessonUrl("lessons/human_body_uz.pdf", base); fail("Unsafe base accepted") } catch (_: IllegalArgumentException) { }
        }
        try { lessonUrl("../private", "https://media.example"); fail("Unknown path accepted") } catch (_: NoSuchElementException) { }
    }
}
