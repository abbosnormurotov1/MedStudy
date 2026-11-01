package com.medstudy.app

import android.content.Context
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
        titleUz = "Anatomiyaga kirish — PDF", titleRu = "Введение в анатомию — PDF", titleEn = "Introduction to anatomy — PDF",
        contentUz = "", contentRu = "", contentEn = "", subjectUz = "Anatomiya", subjectRu = "Анатомия", subjectEn = "Anatomy",
        materialType = "PDF", assetPath = "lessons/anatomy_intro.pdf")

    @Test fun downloadedLessonOpensOfflineAndRequiresConfirmationToDelete() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(context, androidx.work.Configuration.Builder().setExecutor(androidx.work.testing.SynchronousExecutor()).build())
        installTestPdf(context)
        var opened = false
        compose.setContent { MedStudyTheme("LIGHT") { DownloadsScreen(listOf(resource), "UZ") { opened = true } } }
        compose.onNodeWithText("Anatomiyaga kirish — PDF").assertExists()
        compose.onNodeWithText("Ochish").performClick()
        compose.runOnIdle { assertTrue(opened) }
        compose.onNodeWithText("O‘chirish").performClick()
        compose.onNodeWithText("Yuklangan fayl o‘chirilsinmi?").assertExists()
        compose.runOnIdle { assertNotNull(LessonDownloads.available(context, resource.assetPath)) }
        compose.onNodeWithText("Bekor qilish").performClick()
        compose.runOnIdle { assertNotNull(LessonDownloads.available(context, resource.assetPath)) }
        compose.onNodeWithText("O‘chirish").performClick()
        compose.onAllNodesWithText("O‘chirish").onLast().performClick()
        compose.onNodeWithText("Hozircha yuklangan fayl yo‘q").assertExists()
        compose.onNodeWithText("Kerakli darsni ochib, «Yuklab olish»ni bosing. U shu yerda paydo bo‘ladi.").assertExists()
        compose.runOnIdle { assertNull(LessonDownloads.available(context, resource.assetPath)) }
    }
}
