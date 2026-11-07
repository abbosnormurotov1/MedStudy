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
        compose.onNodeWithText("Hozircha yuklangan fayl yo‘q").assertExists()
        compose.onNodeWithText("Kerakli darsni ochib, «Yuklab olish»ni bosing. U shu yerda paydo bo‘ladi.").assertExists()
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
        compose.onNodeWithText("Hozircha yuklangan fayl yo‘q").assertExists()
        compose.runOnIdle { language = "EN" }
        compose.onNodeWithText("No downloads yet").assertExists()
        LessonDownloads.delete(context, "lessons/human_body_ru.pdf")
    }
}
