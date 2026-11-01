
package com.medstudy.app.data

import androidx.room.Entity
import androidx.room.ColumnInfo
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "subjects")
data class SubjectEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val titleUz: String,
    val titleRu: String,
    val titleEn: String
)

@Entity(tableName = "topics", indices = [Index(value = ["subjectId", "parentId"])])
data class TopicEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val subjectId: Int,
    val titleUz: String,
    val titleRu: String,
    val titleEn: String,
    @ColumnInfo(defaultValue = "NULL")
    val parentId: Int? = null,
    @ColumnInfo(defaultValue = "0")
    val sortOrder: Int = 0
)

@Entity(tableName = "medical_materials")
data class MedicalMaterialEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val topicId: Int,
    val titleUz: String,
    val titleRu: String,
    val titleEn: String,
    val contentUz: String,
    val contentRu: String,
    val contentEn: String,
    @ColumnInfo(defaultValue = "'TEXT'")
    val materialType: String = "TEXT",
    @ColumnInfo(defaultValue = "''")
    val assetPath: String = ""
)
