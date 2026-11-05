
package com.medstudy.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MedicalDao {

    @Insert
    suspend fun insertSubject(subject: SubjectEntity): Long

    @Insert
    suspend fun insertTopic(topic: TopicEntity): Long

    @Insert
    suspend fun insertMaterial(
        material: MedicalMaterialEntity
    ): Long

    @Update
    suspend fun updateSubject(subject: SubjectEntity)

    @Update
    suspend fun updateTopic(topic: TopicEntity)

    @Update
    suspend fun updateMaterial(material: MedicalMaterialEntity)

    @Query("SELECT * FROM subjects ORDER BY titleUz ASC")
    fun getAllSubjects(): Flow<List<SubjectEntity>>

    @Query("SELECT * FROM topics WHERE subjectId = :subjectId ORDER BY sortOrder, id")
    fun getTopicsBySubject(subjectId: Int): Flow<List<TopicEntity>>

    @Query("SELECT * FROM medical_materials WHERE topicId = :topicId ORDER BY titleUz")
    fun getMaterialsByTopic(topicId: Int): Flow<List<MedicalMaterialEntity>>

    @Query("""
        SELECT * FROM medical_materials
        WHERE titleUz LIKE '%' || :query || '%'
        OR titleRu LIKE '%' || :query || '%'
        OR titleEn LIKE '%' || :query || '%'
        OR contentUz LIKE '%' || :query || '%'
        OR contentRu LIKE '%' || :query || '%'
        OR contentEn LIKE '%' || :query || '%'
    """)
    fun searchMaterials(query: String): Flow<List<MedicalMaterialEntity>>

    @Query("SELECT COUNT(*) FROM subjects")
    suspend fun getSubjectCount(): Int

    @Query("SELECT id FROM subjects WHERE titleUz = :titleUz LIMIT 1")
    suspend fun getSubjectIdByUzTitle(titleUz: String): Int?

    @Query("""
    SELECT COUNT(*) FROM topics
    WHERE subjectId = :subjectId AND titleUz = :titleUz
""")
    suspend fun getTopicCount(subjectId: Int, titleUz: String): Int


    @Query("SELECT id FROM topics WHERE titleUz = :titleUz LIMIT 1")
    suspend fun getTopicIdByUzTitle(titleUz: String): Int?

    @Query("""
    SELECT COUNT(*) FROM medical_materials
    WHERE topicId = :topicId AND titleUz = :titleUz
""")
    suspend fun getMaterialCount(topicId: Int, titleUz: String): Int

    @Query("""
        SELECT m.*, t.subjectId, s.titleUz AS subjectUz,
            s.titleRu AS subjectRu, s.titleEn AS subjectEn
        FROM medical_materials m
        INNER JOIN topics t ON m.topicId = t.id
        INNER JOIN subjects s ON t.subjectId = s.id
        ORDER BY s.titleUz, m.titleUz
    """)
    fun observeResources(): Flow<List<ResourceItem>>

    @Query("SELECT id FROM topics WHERE subjectId = :subjectId AND titleUz = :title AND parentId IS NULL LIMIT 1")
    suspend fun findTopicId(subjectId: Int, title: String): Int?

    @Query("SELECT id FROM topics WHERE parentId = :parentId AND titleUz = :title LIMIT 1")
    suspend fun findChildTopicId(parentId: Int, title: String): Int?

    @Query("SELECT id FROM medical_materials WHERE topicId = :topicId AND assetPath = :assetPath LIMIT 1")
    suspend fun findBundledMaterialId(topicId: Int, assetPath: String): Int?

    @Query("UPDATE medical_materials SET topicId = :topicId WHERE assetPath = :assetPath")
    suspend fun moveMaterialByAssetPath(assetPath: String, topicId: Int): Int

    @Query("DELETE FROM medical_materials WHERE assetPath IN (:assetPaths)")
    suspend fun deleteMaterialsByAssetPath(assetPaths: List<String>): Int

    @Query("DELETE FROM medical_materials WHERE topicId IN (SELECT id FROM topics WHERE subjectId = :subjectId AND titleUz = :title AND parentId IS NULL)")
    suspend fun deleteMaterialsOfTopic(subjectId: Int, title: String): Int

    @Query("DELETE FROM topics WHERE subjectId = :subjectId AND titleUz = :title AND parentId IS NULL")
    suspend fun deleteTopic(subjectId: Int, title: String): Int

}
