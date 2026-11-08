package com.medstudy.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.medstudy.app.data.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class PathophysiologyStructureTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun oldSampleIsRemovedAndCardiacPdfSitsInTheIschemicSection() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, MedStudyDatabase::class.java).allowMainThreadQueries().build()
        try {
            val dao = db.medicalDao()
            // An existing install still has the former inflammation sample in Pathophysiology.
            val subjectId = dao.insertSubject(SubjectEntity(titleUz = "Patologik fiziologiya", titleRu = "Патологическая физиология", titleEn = "Pathophysiology")).toInt()
            val oldTopic = dao.insertTopic(TopicEntity(subjectId = subjectId, titleUz = "Yallig‘lanish: asosiy tushunchalar", titleRu = "", titleEn = "")).toInt()
            dao.insertMaterial(MedicalMaterialEntity(topicId = oldTopic, titleUz = "Yallig‘lanish: asosiy tushunchalar", titleRu = "", titleEn = "", contentUz = "Eski namuna", contentRu = "", contentEn = ""))
            initializeDatabase(db)

            val topics = dao.getTopicsBySubject(subjectId).first()
            assertTrue(topics.none { it.titleUz.startsWith("Yallig") })
            val root = topics.single { it.parentId == null }
            val pathology = topics.single { it.parentId == root.id }
            val ischemic = topics.single { it.parentId == pathology.id }
            assertEquals(3, topics.size)
            assertEquals(listOf("Yurak qon tomir kasalliklari", "Сердечно-сосудистые заболевания", "Cardiovascular diseases"), listOf(root.titleUz, root.titleRu, root.titleEn))
            assertEquals(listOf("Yurak patologiyasi", "Патология сердца", "Cardiac pathology"), listOf(pathology.titleUz, pathology.titleRu, pathology.titleEn))
            assertEquals(listOf("Yurak ishemik kasalliklari", "Ишемическая болезнь сердца", "Ischemic heart disease"), listOf(ischemic.titleUz, ischemic.titleRu, ischemic.titleEn))

            val materials = dao.observeResources().first().filter { it.subjectId == subjectId }
            // The PDF first, then its video lesson, both in the ischemic heart disease section.
            assertEquals(listOf("lessons/cardiac_pathology.pdf", "lessons/cardiac_pathology.mp4"), materials.map { it.assetPath })
            assertEquals(listOf("PDF", "VIDEO"), materials.map { it.materialType })
            assertTrue(materials.all { it.topicId == ischemic.id })

            initializeDatabase(db)
            assertEquals(topics, dao.getTopicsBySubject(subjectId).first())
            assertEquals(materials, dao.observeResources().first().filter { it.subjectId == subjectId })
        } finally { db.close() }
    }

    @Test fun cardiacQuizBelongsToTheIschemicSection() {
        val quiz = parseQuizCatalog(java.io.File("../hosting/quizzes/catalog.json").readText()).single { it.id == "pathophysiology-ischemic-heart" }
        assertEquals("Patologik fiziologiya", quiz.subjectUz)
        assertEquals(ischemicHeartTitle.uz, quiz.topicUz)
        assertTrue(quiz.questions.size >= 200)
        assertEquals(30, quiz.perAttempt)
    }
}
