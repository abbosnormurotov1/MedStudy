
package com.medstudy.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SubjectEntity::class,
        TopicEntity::class,
        MedicalMaterialEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class MedStudyDatabase : RoomDatabase() {

    abstract fun medicalDao(): MedicalDao

    companion object {
        /** Upgrade only the user-requested Osteology contents; preserve other subjects. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DELETE FROM medical_materials WHERE topicId IN (SELECT t.id FROM topics t JOIN subjects s ON t.subjectId = s.id WHERE s.titleUz = 'Anatomiya' AND t.titleUz = 'Osteologiya')")
                db.execSQL("ALTER TABLE topics ADD COLUMN parentId INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE topics ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_topics_subjectId_parentId ON topics (subjectId, parentId)")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE medical_materials ADD COLUMN materialType TEXT NOT NULL DEFAULT 'TEXT'")
                db.execSQL("ALTER TABLE medical_materials ADD COLUMN assetPath TEXT NOT NULL DEFAULT ''")
            }
        }

        @Volatile
        private var INSTANCE: MedStudyDatabase? = null

        fun getDatabase(context: Context): MedStudyDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MedStudyDatabase::class.java,
                    "medstudy_database"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { INSTANCE = it }
            }
        }
    }
}
