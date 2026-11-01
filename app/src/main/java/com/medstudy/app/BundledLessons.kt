package com.medstudy.app

/** Stable content keys preserve bookmarks/progress from 0.4; bytes now live on HTTPS storage. */
data class BundledLesson(val type: String, val assetPath: String, val title: TopicTitle, val description: TopicTitle)
val introductoryLessons = listOf(
    BundledLesson("PDF", "lessons/anatomy_intro.pdf",
        TopicTitle("Anatomiyaga kirish — PDF", "Введение в анатомию — PDF", "Introduction to anatomy — PDF"),
        TopicTitle("12 betli PDF konspekt. Asl fayl: Anat. Kirish.pdf.", "PDF-конспект, 12 страниц. Исходный файл: Anat. Kirish.pdf.", "12-page PDF notes. Original file: Anat. Kirish.pdf.")),
    BundledLesson("VIDEO", "lessons/anatomy_intro.mp4",
        TopicTitle("Umumiy tushunchalar — videodars", "Общие сведения — видеолекция", "General concepts — video lesson"),
        TopicTitle("Umurtqa pog‘onasi bo‘yicha videodars. Davomiyligi: 19:19.", "Видеолекция о позвоночном столбе. Продолжительность: 19:19.", "A video lesson about the vertebral column. Duration: 19:19."))
)

data class LessonFileSpec(val path: String, val bytes: Long, val sha256: String)
val lessonFileSpecs = listOf(
    LessonFileSpec("lessons/anatomy_intro.pdf", 2327946L, "165e87ed86624373528353f6b1f8c3c594bdbc895cd08a6896910a24faac7e51"),
    LessonFileSpec("lessons/anatomy_intro.mp4", 77752728L, "ae60d9be1b66e78c530bc1705a000844f5b382b1adf7c8f56b66c4ad2fef85c9")
)
fun lessonFileSpec(path: String) = lessonFileSpecs.single { it.path == path }
