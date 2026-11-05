package com.medstudy.app.data

import androidx.room.withTransaction
import com.medstudy.app.subjects
import com.medstudy.app.studyResources
import com.medstudy.app.anatomyIntroTitle
import com.medstudy.app.spineTitle
import com.medstudy.app.spineSections
import com.medstudy.app.LessonSection
import com.medstudy.app.introductoryLessons
import com.medstudy.app.retiredLessonPaths
import com.medstudy.app.retiredSampleTopics
import com.medstudy.app.cardiovascularTitle
import com.medstudy.app.cardiacPathologyTitle
import com.medstudy.app.ischemicHeartTitle
import com.medstudy.app.TopicTitle

/** Atomic bootstrap; preserve existing content and resolve actual database IDs. */
suspend fun initializeDatabase(database: MedStudyDatabase) {
    database.withTransaction {
        val dao = database.medicalDao()
        subjects.forEach { s ->
            if (dao.getSubjectIdByUzTitle(s.uz) == null)
                dao.insertSubject(SubjectEntity(titleUz = s.uz, titleRu = s.ru, titleEn = s.en))
        }
        val anatomyId = requireNotNull(dao.getSubjectIdByUzTitle("Anatomiya"))
        // sortOrder -1 keeps the introduction above Osteology on existing installs too.
        val introId = dao.findTopicId(anatomyId, anatomyIntroTitle.uz) ?: dao.insertTopic(
            TopicEntity(subjectId = anatomyId, sortOrder = -1,
                titleUz = anatomyIntroTitle.uz, titleRu = anatomyIntroTitle.ru, titleEn = anatomyIntroTitle.en)
        ).toInt()
        val osteologyId = dao.findTopicId(anatomyId, "Osteologiya") ?: dao.insertTopic(
            TopicEntity(subjectId = anatomyId, titleUz = "Osteologiya", titleRu = "Остеология", titleEn = "Osteology")
        ).toInt()
        val spineId = dao.findChildTopicId(osteologyId, spineTitle.uz) ?: dao.insertTopic(
            TopicEntity(subjectId = anatomyId, parentId = osteologyId, sortOrder = 1,
                titleUz = spineTitle.uz, titleRu = spineTitle.ru, titleEn = spineTitle.en)
        ).toInt()
        spineSections.forEachIndexed { index, title ->
            if (dao.findChildTopicId(spineId, title.uz) == null) {
                dao.insertTopic(TopicEntity(subjectId = anatomyId, parentId = spineId, sortOrder = index + 1,
                    titleUz = title.uz, titleRu = title.ru, titleEn = title.en))
            }
        }
        val generalId = requireNotNull(dao.findChildTopicId(spineId, spineSections.first().uz))
        retiredSampleTopics.forEach { (subject, title) ->
            val subjectId = dao.getSubjectIdByUzTitle(subject) ?: return@forEach
            dao.deleteMaterialsOfTopic(subjectId, title)
            dao.deleteTopic(subjectId, title)
        }
        val pathophysiologyId = requireNotNull(dao.getSubjectIdByUzTitle("Patologik fiziologiya"))
        suspend fun child(parentId: Int?, title: TopicTitle): Int =
            (if (parentId == null) dao.findTopicId(pathophysiologyId, title.uz) else dao.findChildTopicId(parentId, title.uz))
                ?: dao.insertTopic(TopicEntity(subjectId = pathophysiologyId, parentId = parentId,
                    titleUz = title.uz, titleRu = title.ru, titleEn = title.en)).toInt()
        val ischemicId = child(child(child(null, cardiovascularTitle), cardiacPathologyTitle), ischemicHeartTitle)
        dao.deleteMaterialsByAssetPath(retiredLessonPaths)
        introductoryLessons.forEach { lesson ->
            val topicId = when (lesson.section) { LessonSection.ANATOMY_INTRO -> introId; LessonSection.SPINE_GENERAL -> generalId
                LessonSection.ISCHEMIC_HEART -> ischemicId }
            // A lesson that moved between sections keeps its id, so bookmarks and progress follow it.
            dao.moveMaterialByAssetPath(lesson.assetPath, topicId)
            if (dao.findBundledMaterialId(topicId, lesson.assetPath) == null) {
                dao.insertMaterial(MedicalMaterialEntity(topicId = topicId,
                    titleUz = lesson.title.uz, titleRu = lesson.title.ru, titleEn = lesson.title.en,
                    contentUz = lesson.description.uz, contentRu = lesson.description.ru, contentEn = lesson.description.en,
                    materialType = lesson.type, assetPath = lesson.assetPath))
            }
        }
        studyResources.forEach { r ->
            val subjectId = dao.getSubjectIdByUzTitle(r.subject) ?: return@forEach
            val title = r.title
            val topicId = dao.findTopicId(subjectId, title) ?: dao.insertTopic(
                TopicEntity(subjectId = subjectId, titleUz = title,
                    titleRu = "", titleEn = "")
            ).toInt()
            if (dao.getMaterialCount(topicId, r.title) == 0)
                dao.insertMaterial(MedicalMaterialEntity(topicId = topicId,
                    titleUz = r.title, titleRu = "", titleEn = "",
                    contentUz = r.summary, contentRu = "", contentEn = ""))
        }
    }
}
