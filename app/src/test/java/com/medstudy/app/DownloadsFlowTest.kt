package com.medstudy.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class DownloadsFlowTest {
    @get:Rule val compose = createComposeRule()
    private val resource = ResourceItem(id = 10, topicId = 3, subjectId = 1,
        titleUz = "Odam organizmi — PDF", titleRu = "Организм человека — PDF", titleEn = "The human body — PDF",
        contentUz = "", contentRu = "", contentEn = "", subjectUz = "Anatomiya", subjectRu = "Анатомия", subjectEn = "Anatomy",
        materialType = "PDF", assetPath = "lessons/human_body.pdf")

    @Test fun downloadedLessonOpensOfflineAndRequiresConfirmationToDelete() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(context, androidx.work.Configuration.Builder().setExecutor(androidx.work.testing.SynchronousExecutor()).build())
        installTestPdf(context)
        var opened = false
        compose.setContent { MedStudyTheme("LIGHT") { DownloadsScreen(listOf(resource), "UZ") { opened = true } } }
        compose.onNodeWithText("Odam organizmi — PDF").assertExists()
        // No separate "Open" button: the card itself opens the lesson; the bin icon asks before deleting.
        compose.onNodeWithText("Ochish").assertDoesNotExist()
        compose.onNodeWithTag("download_10").performClick()
        compose.runOnIdle { assertTrue(opened) }
        compose.onNodeWithTag("download_delete_10").assertContentDescriptionEquals("O‘chirish").performClick()
        compose.onNodeWithText("Yuklangan fayl o‘chirilsinmi?").assertExists()
        compose.runOnIdle { assertNotNull(LessonDownloads.available(context, lessonPath(resource.assetPath, "UZ"))) }
        compose.onNodeWithText("Bekor qilish").performClick()
        compose.runOnIdle { assertNotNull(LessonDownloads.available(context, lessonPath(resource.assetPath, "UZ"))) }
        compose.onNodeWithTag("download_delete_10").performClick()
        compose.onNodeWithText("O‘chirish").performClick()
        compose.onNodeWithText("Yuklangan PDF yo‘q").assertExists()
        compose.runOnIdle { assertNull(LessonDownloads.available(context, lessonPath(resource.assetPath, "UZ"))) }
    }

    @Test fun downloadsFollowTheInterfaceLanguage() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(context, androidx.work.Configuration.Builder().setExecutor(androidx.work.testing.SynchronousExecutor()).build())
        listOf("UZ", "RU", "EN").forEach { LessonDownloads.delete(context, lessonPath(resource.assetPath, it)) }
        installTestPdf(context, "lessons/human_body_ru.pdf")
        var language by androidx.compose.runtime.mutableStateOf("RU")
        compose.setContent { MedStudyTheme("LIGHT") { DownloadsScreen(listOf(resource), language) { } } }
        compose.onNodeWithText("Организм человека — PDF").assertExists()
        compose.runOnIdle { language = "UZ" }
        compose.onNodeWithText("Yuklangan PDF yo‘q").assertExists()
        compose.runOnIdle { language = "EN" }
        compose.onNodeWithText("No downloaded PDFs").assertExists()
        LessonDownloads.delete(context, "lessons/human_body_ru.pdf")
    }

    private val video = ResourceItem(id = 20, topicId = 9, subjectId = 2,
        titleUz = "Yurak patologiyasi — videodars", titleRu = "Видео", titleEn = "Video",
        contentUz = "", contentRu = "", contentEn = "", subjectUz = "Patologik fiziologiya", subjectRu = "", subjectEn = "",
        materialType = "VIDEO", assetPath = "lessons/cardiac_pathology.mp4")

    @Test fun downloadsAreSplitIntoPdfAndVideoShelves() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(context, androidx.work.Configuration.Builder().setExecutor(androidx.work.testing.SynchronousExecutor()).build())
        installTestPdf(context)
        // A finished video download is a file of the exact catalogued size inside the app's own storage.
        val videoPath = "lessons/cardiac_pathology_uz.mp4"
        val target = LessonDownloads.target(context, videoPath)
        java.io.RandomAccessFile(target, "rw").use { it.setLength(lessonFileSpec(videoPath).bytes) }
        assertTrue(target.absolutePath.startsWith(context.noBackupFilesDir.absolutePath))
        var opened: ResourceItem? = null
        compose.setContent { MedStudyTheme("LIGHT") { DownloadsScreen(listOf(resource, video), "UZ") { opened = it } } }
        compose.onNodeWithText("PDF (1)").assertExists()
        compose.onNodeWithText("Videolar (1)").assertExists()
        compose.onAllNodesWithText("MB", substring = true).assertCountEquals(0)   // no file sizes on this screen
        compose.onNodeWithText("Odam organizmi — PDF").assertExists()
        compose.onNodeWithText("Yurak patologiyasi — videodars").assertDoesNotExist()
        compose.onNodeWithTag("downloads_tab_video").performClick()
        compose.onNodeWithText("Odam organizmi — PDF").assertDoesNotExist()
        compose.onNodeWithTag("download_20").performClick()
        compose.runOnIdle { assertEquals(video, opened) }
        compose.onNodeWithTag("download_delete_20").performClick()
        compose.onNodeWithText("O‘chirish").performClick()
        compose.onNodeWithText("Yuklangan video yo‘q").assertExists()
        compose.onNodeWithText("Videolar (0)").assertExists()
        compose.runOnIdle { assertFalse(target.exists()) }
        LessonDownloads.delete(context, lessonPath(resource.assetPath, "UZ"))
    }

    @Test fun videoOpensStraightIntoTheFullscreenPlayerWithoutExtraControls() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(context, androidx.work.Configuration.Builder().setExecutor(androidx.work.testing.SynchronousExecutor()).build())
        var closed = false
        compose.setContent { MedStudyTheme("LIGHT") { MediaLessonScreen(video, "UZ", "video-test", false, close = { closed = true }) {} } }
        compose.onNodeWithTag("video_player").assertExists()
        compose.onNodeWithTag("video_rotate").assertExists()
        compose.onNodeWithTag("video_download").assertDoesNotExist()   // download lives in the gear menu now
        listOf("Onlayn ko‘rish", "Yuklab olish · ", "To'liq ekran", "Belgi qo‘yish", "Boshlanish A", "Tugash B", "−10 s", "+10 s",
            "Ijro tezligi", "Ko‘rib bo‘ldim").forEach { compose.onAllNodesWithText(it, substring = true).assertCountEquals(0) }
        compose.onNodeWithTag("video_close").performClick()
        compose.runOnIdle { assertTrue(closed) }
    }

    @Test fun gearMenuHoldsSpeedAndDownload() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(context, androidx.work.Configuration.Builder().setExecutor(androidx.work.testing.SynchronousExecutor()).build())
        val path = "lessons/cardiac_pathology_uz.mp4"
        LessonDownloads.delete(context, path)
        var page by androidx.compose.runtime.mutableStateOf("main")
        var speed by androidx.compose.runtime.mutableStateOf(1f)
        compose.setContent { MedStudyTheme("DARK") { VideoSettingsMenu(path, "UZ", page, speed, androidx.compose.ui.Modifier, { page = it }) { speed = it; page = "main" } } }
        compose.onNodeWithText("Ijro tezligi").assertExists()
        compose.onNodeWithText("1.0×").assertExists()
        compose.onNodeWithText("Yuklab olish").assertExists()
        compose.onNodeWithTag("video_menu_speed").performClick()
        compose.onNodeWithTag("video_speed_1.5").performClick()
        compose.runOnIdle { assertEquals(1.5f, speed); assertEquals("main", page) }
        compose.onNodeWithText("1.5×").assertExists()
        val target = LessonDownloads.target(context, path)
        java.io.RandomAccessFile(target, "rw").use { it.setLength(lessonFileSpec(path).bytes) }
        compose.runOnIdle { page = "speed" }; compose.runOnIdle { page = "main" }
        compose.onNodeWithText("Yuklangan").assertExists()
        compose.onNodeWithText("Yuklanganlar → Videolar").assertExists()
        LessonDownloads.delete(context, path)
    }
}
