package com.medstudy.app

import android.content.Context

/** Everything the profile shows, gathered from the per-account stores on this device. */
data class ProfileStats(
    val streak: Int = 0,
    val bestStreak: Int = 0,
    val studyDays: Set<Long> = emptySet(),
    val read: Int = 0,
    val saved: Int = 0,
    val quizzesTaken: Int = 0,
    val quizAverage: Int? = null,
    val quizBest: Int? = null,
    val cardsLearned: Int = 0,
    val cardsDue: Int = 0,
    val gameRecords: Int = 0,
    val atlasBest: Int? = null,
    val atlasModelsPlayed: Int = 0,
    val atlasModels: Int = 0,
    val highlights: Int = 0,
    val notes: Int = 0,
)

fun collectProfileStats(context: Context, accountId: String?, today: Long, read: Int, saved: Int,
    quizzes: List<Quiz>, decks: List<FlashDeck>, models: List<AnatomyModel>): ProfileStats {
    val flash = FlashStore(context, accountId)
    val quiz = QuizStore(context, accountId)
    val attempted = quizzes.filter { quiz.attempts(it.id) > 0 }
    val bests = attempted.mapNotNull { quiz.best(it.id) }
    val atlas = AnatomyStore(context, accountId)
    val atlasBests = models.mapNotNull { atlas.best(it.id) }
    val marks = PdfMarkStore(context, accountId).allMarks()
    val deckStates = decks.map { flash.states(it.id) }
    return ProfileStats(
        streak = flash.streak(today), bestStreak = flash.best(), studyDays = flash.studyDays(),
        read = read, saved = saved,
        quizzesTaken = attempted.sumOf { quiz.attempts(it.id) },
        quizAverage = bests.takeIf { it.isNotEmpty() }?.average()?.toInt(), quizBest = bests.maxOrNull(),
        cardsLearned = deckStates.sumOf { s -> s.values.count { it.box >= 3 } },
        cardsDue = deckStates.sumOf { s -> s.values.count { it.due <= today } },
        gameRecords = GameStore(context, accountId).recordCount(),
        atlasBest = atlasBests.maxOrNull(), atlasModelsPlayed = atlasBests.size, atlasModels = models.size,
        highlights = marks.size, notes = marks.count { it.note.isNotBlank() },
    )
}

/** A badge: [progress] of [target] reached, with its name and how to earn it in three languages. */
data class Achievement(val id: String, val title: TopicTitle, val how: TopicTitle, val progress: Int, val target: Int) {
    val earned get() = progress >= target
}

fun achievements(s: ProfileStats): List<Achievement> = listOf(
    Achievement("first_day", TopicTitle("Birinchi qadam", "Первый шаг", "First step"),
        TopicTitle("Birinchi o‘qish kuni", "Первый день учёбы", "Your first study day"), s.studyDays.size, 1),
    Achievement("week_streak", TopicTitle("Haftalik olov", "Неделя подряд", "Week on fire"),
        TopicTitle("7 kun ketma-ket o‘qing", "Занимайтесь 7 дней подряд", "Study 7 days in a row"), s.bestStreak, 7),
    Achievement("month_streak", TopicTitle("Oylik intizom", "Месяц дисциплины", "Month of discipline"),
        TopicTitle("30 kun ketma-ket o‘qing", "Занимайтесь 30 дней подряд", "Study 30 days in a row"), s.bestStreak, 30),
    Achievement("first_quiz", TopicTitle("Birinchi test", "Первый тест", "First quiz"),
        TopicTitle("Bitta testni yakunlang", "Завершите один тест", "Finish a quiz"), s.quizzesTaken, 1),
    Achievement("perfect_quiz", TopicTitle("A’lochi", "Отличник", "Top marks"),
        TopicTitle("Testda 100% natija oling", "Получите 100% в тесте", "Score 100% in a quiz"), s.quizBest ?: 0, 100),
    Achievement("latin_100", TopicTitle("Lotin bilimdoni", "Знаток латыни", "Latin expert"),
        TopicTitle("100 ta atamani o‘rganing", "Выучите 100 терминов", "Learn 100 terms"), s.cardsLearned, 100),
    Achievement("reader", TopicTitle("Kitobxon", "Читатель", "Reader"),
        TopicTitle("3 ta darsni oxirigacha o‘qing", "Дочитайте 3 урока до конца", "Finish reading 3 lessons"), s.read, 3),
    Achievement("annotator", TopicTitle("Faol o‘quvchi", "Активный читатель", "Active reader"),
        TopicTitle("PDF’da 10 ta joyni belgilang", "Выделите 10 мест в PDF", "Make 10 highlights in PDFs"), s.highlights, 10),
    Achievement("gamer", TopicTitle("O‘yinchi", "Игрок", "Player"),
        TopicTitle("3 ta o‘yinda rekord qo‘ying", "Поставьте рекорд в 3 играх", "Set records in 3 games"), s.gameRecords, 3),
    Achievement("anatomist", TopicTitle("3D anatom", "3D-анатом", "3D anatomist"),
        TopicTitle("«Topib ber»da 80% natija oling", "Наберите 80% в «Найди»", "Score 80% in Find it"), s.atlasBest ?: 0, 80),
)

/**
 * The calendar grid: [weeks] columns of Monday-to-Sunday days ending with the week of [today].
 * Days after today are null so the last column stops at today.
 */
fun calendarWeeks(today: Long, weeks: Int = 13): List<List<Long?>> {
    // Day 0 (1970-01-01) was a Thursday, so Monday-based weekday = (day + 3) mod 7.
    val weekday = Math.floorMod(today + 3, 7L)
    val firstMonday = today - weekday - (weeks - 1) * 7L
    return (0 until weeks).map { w -> (0 until 7).map { d -> (firstMonday + w * 7 + d).takeIf { it <= today } } }
}
