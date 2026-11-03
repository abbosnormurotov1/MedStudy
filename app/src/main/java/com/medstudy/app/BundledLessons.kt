package com.medstudy.app

/**
 * One catalog lesson per topic; [files] maps each interface language to its own hosted file,
 * so switching the language in Settings opens the matching edition automatically.
 */
data class BundledLesson(val type: String, val assetPath: String, val title: TopicTitle, val description: TopicTitle,
    val files: Map<String, String> = emptyMap())
val introductoryLessons = listOf(
    BundledLesson("PDF", "lessons/human_body.pdf",
        TopicTitle("Odam organizmi — PDF", "Организм человека — PDF", "The human body — PDF"),
        TopicTitle("16 betli qo‘llanma: yosh davrlari, sathlar va anatomik atamalar, hujayra va to‘qimalar, a’zolar tizimi.",
            "Пособие на 16 страниц: возрастные периоды, плоскости и анатомические термины, клетки и ткани, системы органов.",
            "16-page guide: age periods, planes and anatomical terms, cells and tissues, organ systems."),
        mapOf("UZ" to "lessons/human_body_uz.pdf", "RU" to "lessons/human_body_ru.pdf", "EN" to "lessons/human_body_en.pdf"))
)

/** Lessons removed from the catalog; their rows and offline copies are deleted on upgrade. */
val retiredLessonPaths = listOf("lessons/anatomy_intro.pdf", "lessons/anatomy_intro.mp4")

/** The hosted file to open for a catalog lesson in the given interface language. */
fun lessonPath(assetPath: String, language: String): String =
    introductoryLessons.firstOrNull { it.assetPath == assetPath }?.files?.let { it[language] ?: it["UZ"] } ?: assetPath

data class LessonFileSpec(val path: String, val bytes: Long, val sha256: String)
val lessonFileSpecs = listOf(
    LessonFileSpec("lessons/human_body_uz.pdf", 287204L, "0c601064a97b58bb4cd804b2cfca03e0a5be363cf98d6a0f0ab49d34ac8f35c5"),
    LessonFileSpec("lessons/human_body_ru.pdf", 310968L, "80f0a5e99b141cc33e52c17388028e635b0e8fead9f6f26d569b282b372f021a"),
    LessonFileSpec("lessons/human_body_en.pdf", 285941L, "bd0e364434b5a21b4665136828a9d50c339af5bd00e7e0361a59bcf3ed356842")
)
fun lessonFileSpec(path: String) = lessonFileSpecs.single { it.path == path }
