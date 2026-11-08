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
class MediaMigrationTest {
    @Test fun versionTwoKeepsExistingMaterialAndSeedsTwoGeneralConceptsFilesOnce() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "media-upgrade-test.db"
        context.deleteDatabase(name)
        val old = context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null)
        old.execSQL("CREATE TABLE subjects (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, titleUz TEXT NOT NULL, titleRu TEXT NOT NULL, titleEn TEXT NOT NULL)")
        old.execSQL("CREATE TABLE topics (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, subjectId INTEGER NOT NULL, titleUz TEXT NOT NULL, titleRu TEXT NOT NULL, titleEn TEXT NOT NULL, parentId INTEGER DEFAULT NULL, sortOrder INTEGER NOT NULL DEFAULT 0)")
        old.execSQL("CREATE INDEX index_topics_subjectId_parentId ON topics (subjectId,parentId)")
        old.execSQL("CREATE TABLE medical_materials (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, topicId INTEGER NOT NULL, titleUz TEXT NOT NULL, titleRu TEXT NOT NULL, titleEn TEXT NOT NULL, contentUz TEXT NOT NULL, contentRu TEXT NOT NULL, contentEn TEXT NOT NULL)")
        old.execSQL("INSERT INTO subjects VALUES (42,'Anatomiya','Анатомия','Anatomy')")
        old.execSQL("INSERT INTO topics VALUES (1,42,'Osteologiya','Остеология','Osteology',NULL,0),(2,42,'Umurtqa pog‘onasi anatomiyasi','Анатомия позвоночного столба','Anatomy of the vertebral column',1,1),(3,42,'Umumiy tushunchalar','Общие сведения','General concepts',2,1)")
        old.execSQL("INSERT INTO medical_materials VALUES (77,3,'Shaxsiy konspekt','','','Saqlangan matn','','')")
        old.version = 2; old.close()
        val db = Room.databaseBuilder(context, MedStudyDatabase::class.java, name).addMigrations(MedStudyDatabase.MIGRATION_2_3).allowMainThreadQueries().build()
        try {
            initializeDatabase(db)
            val first = db.medicalDao().observeResources().first()
            val retained = first.single { it.id == 77 }
            assertEquals("Saqlangan matn", retained.contentUz)
            assertEquals("TEXT", retained.materialType)
            assertEquals("", retained.assetPath)
            val files = first.filter { it.assetPath.isNotBlank() }
            assertEquals(4, files.size)
            assertEquals(1, files.count { it.assetPath == "lessons/cardiac_pathology.mp4" })
            assertEquals(1, files.count { it.assetPath == "lessons/cardiac_pathology.pdf" })
            val introId = requireNotNull(db.medicalDao().findTopicId(42, "Anatomiyaga kirish"))
            assertEquals(introId, files.single { it.assetPath == "lessons/human_body.pdf" }.topicId)
            assertEquals(3, files.single { it.assetPath == "lessons/osteology.pdf" }.topicId)
            // A 1.4.0 install still holds the removed video/PDF rows; startup deletes them.
            db.medicalDao().insertMaterial(com.medstudy.app.data.MedicalMaterialEntity(topicId = 3, titleUz = "Umumiy tushunchalar — videodars", titleRu = "", titleEn = "",
                contentUz = "", contentRu = "", contentEn = "", materialType = "VIDEO", assetPath = "lessons/anatomy_intro.mp4"))
            // 1.4.1 kept the PDF under "Umumiy tushunchalar"; it moves with the same id.
            db.medicalDao().moveMaterialByAssetPath("lessons/human_body.pdf", 3)
            initializeDatabase(db)
            assertEquals(first, db.medicalDao().observeResources().first())
        } finally { db.close(); context.deleteDatabase(name) }
    }
}
