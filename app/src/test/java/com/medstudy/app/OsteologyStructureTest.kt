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
class OsteologyStructureTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun orderedSpineHierarchyHasAllThreeLanguagesAndKeepsNewResources() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, MedStudyDatabase::class.java).allowMainThreadQueries().build()
        try {
            initializeDatabase(db)
            val dao = db.medicalDao()
            val anatomyId = requireNotNull(dao.getSubjectIdByUzTitle("Anatomiya"))
            val topics = dao.getTopicsBySubject(anatomyId).first()
            val roots = topics.filter { it.parentId == null }
            assertEquals(listOf("Anatomiyaga kirish", "Osteologiya"), roots.map { it.titleUz })
            assertEquals(listOf("Введение в анатомию", "Introduction to anatomy"), roots.first().let { listOf(it.titleRu, it.titleEn) })
            val intro = roots.first()
            val osteology = roots.last()
            val spine = topics.single { it.parentId == osteology.id }
            assertEquals(listOf("Umurtqa pog‘onasi anatomiyasi", "Анатомия позвоночного столба", "Anatomy of the vertebral column"), listOf(spine.titleUz, spine.titleRu, spine.titleEn))
            val children = topics.filter { it.parentId == spine.id }
            assertEquals(listOf("Umumiy tushunchalar", "Bo‘yin umurtqasi", "Ko‘krak umurtqasi", "Bel umurtqasi", "Dumg‘aza-dum umurtqasi"), children.map { it.titleUz })
            assertEquals(listOf("Общие сведения", "Шейные позвонки", "Грудные позвонки", "Поясничные позвонки", "Крестец и копчик"), children.map { it.titleRu })
            assertEquals(listOf("General concepts", "Cervical vertebrae", "Thoracic vertebrae", "Lumbar vertebrae", "Sacrum and coccyx"), children.map { it.titleEn })
            val bundled = dao.observeResources().first().filter { it.subjectId == anatomyId }
            assertEquals(2, bundled.size)
            val humanBody = bundled.single { it.assetPath == "lessons/human_body.pdf" }
            val osteologyPdf = bundled.single { it.assetPath == "lessons/osteology.pdf" }
            assertEquals(listOf("Odam organizmi — PDF", "Организм человека — PDF", "The human body — PDF"), listOf(humanBody.titleUz, humanBody.titleRu, humanBody.titleEn))
            assertEquals(listOf("Osteologiya — PDF", "Остеология — PDF", "Osteology — PDF"), listOf(osteologyPdf.titleUz, osteologyPdf.titleRu, osteologyPdf.titleEn))
            assertEquals(intro.id, humanBody.topicId)
            assertEquals(children.first().id, osteologyPdf.topicId)
            dao.insertMaterial(MedicalMaterialEntity(topicId = children.first().id, titleUz = "Yangi manba", titleRu = "", titleEn = "", contentUz = "Muallif joylagan manba", contentRu = "", contentEn = ""))
            initializeDatabase(db)
            assertEquals(topics, dao.getTopicsBySubject(anatomyId).first())
            assertTrue(dao.observeResources().first().any { it.titleUz == "Yangi manba" })
        } finally { db.close() }
    }

    @Test fun upgradesVersionOneAndOnlyClearsTheRequestedOsteologySection() = runBlocking {
        val name = "osteology-upgrade-test.db"
        context.deleteDatabase(name)
        val old = context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null)
        old.execSQL("CREATE TABLE subjects (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, titleUz TEXT NOT NULL, titleRu TEXT NOT NULL, titleEn TEXT NOT NULL)")
        old.execSQL("CREATE TABLE topics (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, subjectId INTEGER NOT NULL, titleUz TEXT NOT NULL, titleRu TEXT NOT NULL, titleEn TEXT NOT NULL)")
        old.execSQL("CREATE TABLE medical_materials (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, topicId INTEGER NOT NULL, titleUz TEXT NOT NULL, titleRu TEXT NOT NULL, titleEn TEXT NOT NULL, contentUz TEXT NOT NULL, contentRu TEXT NOT NULL, contentEn TEXT NOT NULL)")
        old.execSQL("INSERT INTO subjects VALUES (42,'Anatomiya','Анатомия','Anatomy'),(9,'Biokimyo','Биохимия','Biochemistry')")
        old.execSQL("INSERT INTO topics VALUES (7,42,'Osteologiya','Остеология','Osteology'),(11,9,'Boshqa fan','',''),(12,42,'Boshqa anatomiya bo‘limi','','')")
        old.execSQL("INSERT INTO medical_materials VALUES (101,7,'Eski namuna','','','Eski matn','',''),(104,7,'Eski namuna 2','','','Eski matn','',''),(105,7,'Eski namuna 3','','','Eski matn','',''),(102,11,'Boshqa fan manbasi','','','Saqlansin','',''),(103,12,'Anatomiyaning boshqa manbasi','','','Saqlansin','','')")
        old.version = 1
        old.close()
        val db = Room.databaseBuilder(context, MedStudyDatabase::class.java, name)
            .addMigrations(MedStudyDatabase.MIGRATION_1_2, MedStudyDatabase.MIGRATION_2_3).allowMainThreadQueries().build()
        try {
            initializeDatabase(db)
            val dao = db.medicalDao()
            val resources = dao.observeResources().first()
            assertTrue(resources.none { it.topicId == 7 })
            assertTrue(resources.any { it.id == 102 && it.contentUz == "Saqlansin" })
            assertTrue(resources.any { it.id == 103 && it.contentUz == "Saqlansin" })
            val topics = dao.getTopicsBySubject(42).first()
            val spine = topics.single { it.parentId == 7 }
            assertEquals(5, topics.count { it.parentId == spine.id })
            initializeDatabase(db)
            assertEquals(topics, dao.getTopicsBySubject(42).first())
            assertEquals(resources, dao.observeResources().first())
        } finally { db.close(); context.deleteDatabase(name) }
    }
}
