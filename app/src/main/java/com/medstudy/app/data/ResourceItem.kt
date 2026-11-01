package com.medstudy.app.data

/** A read model joining the material, topic and subject from the same Room source. */
data class ResourceItem(
    val id: Int,
    val topicId: Int,
    val subjectId: Int,
    val titleUz: String,
    val titleRu: String,
    val titleEn: String,
    val contentUz: String,
    val contentRu: String,
    val contentEn: String,
    val subjectUz: String,
    val subjectRu: String,
    val subjectEn: String,
    val materialType: String = "TEXT",
    val assetPath: String = ""
)
