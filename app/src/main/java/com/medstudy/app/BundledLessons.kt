package com.medstudy.app

/** Where a catalog lesson is shown: Anatomy sections or the Pathophysiology ischemic heart disease section. */
enum class LessonSection { ANATOMY_INTRO, SPINE_GENERAL, ISCHEMIC_HEART }

/**
 * One catalog lesson per topic; [files] maps each interface language to its own hosted file,
 * so switching the language in Settings opens the matching edition automatically.
 */
data class BundledLesson(val type: String, val assetPath: String, val title: TopicTitle, val description: TopicTitle,
    val files: Map<String, String> = emptyMap(), val section: LessonSection = LessonSection.ANATOMY_INTRO)
val introductoryLessons = listOf(
    BundledLesson("PDF", "lessons/human_body.pdf",
        TopicTitle("Odam organizmi — PDF", "Организм человека — PDF", "The human body — PDF"),
        TopicTitle("16 betli qo‘llanma: yosh davrlari, sathlar va anatomik atamalar, hujayra va to‘qimalar, a’zolar tizimi.",
            "Пособие на 16 страниц: возрастные периоды, плоскости и анатомические термины, клетки и ткани, системы органов.",
            "16-page guide: age periods, planes and anatomical terms, cells and tissues, organ systems."),
        mapOf("UZ" to "lessons/human_body_uz.pdf", "RU" to "lessons/human_body_ru.pdf", "EN" to "lessons/human_body_en.pdf")),
    BundledLesson("PDF", "lessons/osteology.pdf",
        TopicTitle("Osteologiya — PDF", "Остеология — PDF", "Osteology — PDF"),
        TopicTitle("15 betli qo‘llanma: tayanch-harakat apparati, skelet, suyak tuzilishi va tasnifi, suyak yuzasidagi hosilalar, umurtqa pog‘onasi va umurtqa tuzilishi.",
            "Пособие на 16 страниц: опорно-двигательный аппарат, скелет, строение и классификация костей, образования на поверхности костей, позвоночный столб и строение позвонка.",
            "15-page guide: the musculoskeletal system, the skeleton, bone structure and classification, bone surface features, the vertebral column and vertebral structure."),
        mapOf("UZ" to "lessons/osteology_uz.pdf", "RU" to "lessons/osteology_ru.pdf", "EN" to "lessons/osteology_en.pdf"),
        LessonSection.SPINE_GENERAL),
    BundledLesson("PDF", "lessons/cardiac_pathology.pdf",
        TopicTitle("Yurak patologiyasi. Yurakning ishemik kasalligi — PDF", "Патология сердца. Ишемическая болезнь сердца — PDF", "Cardiac pathology. Ischemic heart disease — PDF"),
        TopicTitle("Yurak xossalari, toj qon aylanishi, ateroskleroz, stenokardiya, miokard infarkti, aritmiyalar, yurak yetishmovchiligi, tug‘ma va klapan nuqsonlari.",
            "Свойства сердца, коронарное кровообращение, атеросклероз, стенокардия, инфаркт миокарда, аритмии, сердечная недостаточность, врождённые и клапанные пороки.",
            "Cardiac properties, coronary circulation, atherosclerosis, angina, myocardial infarction, arrhythmias, heart failure, congenital and valvular defects."),
        mapOf("UZ" to "lessons/cardiac_pathology_uz.pdf", "RU" to "lessons/cardiac_pathology_ru.pdf", "EN" to "lessons/cardiac_pathology_en.pdf"),
        LessonSection.ISCHEMIC_HEART),
    // Uzbek only for now: Russian and English interfaces do not list it until those editions are added to [files].
    BundledLesson("VIDEO", "lessons/cardiac_pathology.mp4",
        TopicTitle("Yurak patologiyasi. Yurakning ishemik kasalligi — videodars", "Патология сердца. Ишемическая болезнь сердца — видеолекция",
            "Cardiac pathology. Ischemic heart disease — video lesson"),
        TopicTitle("5,5 daqiqalik videodars (o‘zbek tilida). PDF qo‘llanmadan keyin ko‘rish tavsiya etiladi.",
            "Видеолекция на 5,5 минут (на узбекском языке). Смотрите после PDF-пособия.",
            "A 5.5-minute video lesson (in Uzbek). Watch it after the PDF guide."),
        mapOf("UZ" to "lessons/cardiac_pathology_uz.mp4"),
        LessonSection.ISCHEMIC_HEART)
)

/** A catalog lesson made only in some languages is hidden from the other interface languages until its edition is added. */
fun lessonAvailable(assetPath: String, language: String): Boolean =
    introductoryLessons.firstOrNull { it.assetPath == assetPath }?.files?.let { language in it } ?: true

/** Lessons removed from the catalog; their rows and offline copies are deleted on upgrade. */
val retiredLessonPaths = listOf("lessons/anatomy_intro.pdf", "lessons/anatomy_intro.mp4")

/** The hosted file to open for a catalog lesson in the given interface language. */
fun lessonPath(assetPath: String, language: String): String =
    introductoryLessons.firstOrNull { it.assetPath == assetPath }?.files?.let { it[language] ?: it["UZ"] } ?: assetPath

data class LessonFileSpec(val path: String, val bytes: Long, val sha256: String)
val lessonFileSpecs = listOf(
    LessonFileSpec("lessons/human_body_uz.pdf", 287204L, "0c601064a97b58bb4cd804b2cfca03e0a5be363cf98d6a0f0ab49d34ac8f35c5"),
    LessonFileSpec("lessons/human_body_ru.pdf", 310968L, "80f0a5e99b141cc33e52c17388028e635b0e8fead9f6f26d569b282b372f021a"),
    LessonFileSpec("lessons/human_body_en.pdf", 285941L, "bd0e364434b5a21b4665136828a9d50c339af5bd00e7e0361a59bcf3ed356842"),
    LessonFileSpec("lessons/osteology_uz.pdf", 603367L, "b586d2e23a592c7486ec8c1fb9226c555b2d92ad8f4293d644057058d2a6c77e"),
    LessonFileSpec("lessons/osteology_ru.pdf", 614957L, "73da252a52a0a72167cfdc21436d92066773711c0f23ed7b56122fa93ec559ca"),
    LessonFileSpec("lessons/osteology_en.pdf", 600574L, "cbd4d5fbe95f99dab400b50f6fe4bcce8c6720ce169b3ad8cea03ce2312f6dd9"),
    LessonFileSpec("lessons/cardiac_pathology_uz.pdf", 500226L, "5777ad6daa4684430e52938010f4fb7db1132a4b2c91da6ccf36039a0b5b0e16"),
    LessonFileSpec("lessons/cardiac_pathology_ru.pdf", 520409L, "5a226005221d1a20f0434be9bd40bf9a5d579cd21c5e808a9a1fbab86d64a7d4"),
    LessonFileSpec("lessons/cardiac_pathology_en.pdf", 498601L, "e1d3ab73494774873ca828e74c9734655ae8aaa2e8d4cc3b878e47687f276e61"),
    LessonFileSpec("lessons/cardiac_pathology_uz.mp4", 79897484L, "1680702882eb844a05308a6e0dc9861284cf89c7a38ad5e68247170eeb958cff")
)
fun lessonFileSpec(path: String) = lessonFileSpecs.single { it.path == path }
