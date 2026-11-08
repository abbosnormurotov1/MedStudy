package com.medstudy.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.medstudy.app.data.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class DatabaseInitializationTest {
    private val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), MedStudyDatabase::class.java).allowMainThreadQueries().build()
    @After fun close() = database.close()

    @Test fun secondStartupDoesNotDuplicateContent() = runBlocking {
        initializeDatabase(database)
        val first = database.medicalDao().observeResources().first()
        initializeDatabase(database)
        val second = database.medicalDao().observeResources().first()
        assertEquals(11, database.medicalDao().getSubjectCount())
        assertEquals(11, first.size)   // includes the Uzbek-only cardiac video
        assertEquals(first, second)
    }

    @Test fun resolvesExistingSubjectIdsAndRetainsCustomMaterial() = runBlocking {
        val dao = database.medicalDao()
        val id = dao.insertSubject(SubjectEntity(id = 42, titleUz = "Anatomiya", titleRu = "Анатомия", titleEn = "Anatomy")).toInt()
        val topic = dao.insertTopic(TopicEntity(subjectId = id, titleUz = "Osteologiya", titleRu = "Остеология", titleEn = "Osteology")).toInt()
        dao.insertMaterial(MedicalMaterialEntity(topicId = topic, titleUz = "Mening materialim", titleRu = "", titleEn = "", contentUz = "Shaxsiy material", contentRu = "", contentEn = ""))
        initializeDatabase(database)
        val rows = dao.observeResources().first()
        assertEquals(3, rows.count { it.subjectId == 42 })
        assertTrue(rows.any { it.titleUz == "Mening materialim" && it.contentUz == "Shaxsiy material" })
        assertEquals(12, rows.size)
    }
}
