package com.medstudy.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

internal data class QuizCatalogState(val quizzes: List<Quiz>, val loading: Boolean, val failed: Boolean, val retry: () -> Unit)
internal data class HostedListState<T>(val items: List<T>, val loading: Boolean, val failed: Boolean, val retry: () -> Unit)

/** Shows the offline copy of a hosted list at once, then refreshes from R2 whenever the network is available. */
@Composable
internal fun <T> rememberHostedList(catalog: HostedCatalog<List<T>>, onlineOverride: Boolean? = null, cached: (() -> List<T>?)? = null,
    refresh: (suspend () -> List<T>)? = null): HostedListState<T> {
    val context = LocalContext.current
    val connected = onlineOverride ?: rememberInternetConnection(context)
    var items by remember { mutableStateOf(cached?.invoke() ?: catalog.cached(context).orEmpty()) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var fresh by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(connected, retry) {
        if (!connected || fresh) return@LaunchedEffect
        loading = true; failed = false
        try { items = refresh?.invoke() ?: catalog.refresh(context); fresh = true }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { failed = true }
        finally { loading = false }
    }
    return HostedListState(items, loading, failed || (!connected && items.isEmpty())) { fresh = false; retry++ }
}

@Composable
internal fun rememberQuizCatalog(onlineOverride: Boolean? = null, cached: (() -> List<Quiz>?)? = null,
    refresh: (suspend () -> List<Quiz>)? = null): QuizCatalogState =
    rememberHostedList(QuizCatalog, onlineOverride, cached, refresh).let { QuizCatalogState(it.items, it.loading, it.failed, it.retry) }

@Composable
internal fun QuizListScreen(state: QuizCatalogState, language: String, store: QuizStore, subjectTitle: (String) -> String,
    modifier: Modifier = Modifier, open: (Quiz) -> Unit) {
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    LazyColumn(modifier.fillMaxSize().testTag("quiz_list"), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.large) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Outlined.Quiz, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(tr("Bilimingizni sinang", "Проверьте свои знания", "Test your knowledge"), style = MaterialTheme.typography.titleLarge)
                        Text(tr("Mashq rejimida har javobdan keyin izoh, imtihon rejimida vaqt bilan.", "Тренировка — с пояснением после ответа, экзамен — на время.", "Practice explains each answer; exam mode is timed."), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        if (state.loading && state.quizzes.isEmpty()) item {
            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(); Text(tr("Testlar yuklanmoqda…", "Загрузка тестов…", "Loading quizzes…"))
            }
        } else if (state.quizzes.isEmpty() && state.failed) item {
            StudyEmptyState(Icons.Outlined.CloudOff, tr("Testlarni yuklab bo‘lmadi", "Не удалось загрузить тесты", "Could not load quizzes"),
                tr("Birinchi marta ochish uchun internet kerak. Keyin testlar internetsiz ham ishlaydi.", "Для первого открытия нужен интернет. Потом тесты работают офлайн.", "The first load needs internet. After that quizzes work offline."))
            OutlinedButton(onClick = state.retry, modifier = Modifier.fillMaxWidth()) { Text(tr("Qayta urinish", "Повторить", "Retry")) }
        } else if (state.quizzes.isEmpty()) item {
            StudyEmptyState(Icons.Outlined.Quiz, tr("Testlar hali joylanmagan", "Тесты ещё не добавлены", "No quizzes yet"),
                tr("Yangi testlar qo‘shilganda shu yerda paydo bo‘ladi.", "Новые тесты появятся здесь.", "New quizzes will appear here."))
        }
        state.quizzes.groupBy { it.subjectUz }.forEach { (subject, group) ->
            item(key = "subject_$subject") { Text(subjectTitle(subject), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp)) }
            items(group, key = { it.id }) { quiz -> QuizCard(quiz, language, store) { open(quiz) } }
        }
    }
}

@Composable
internal fun QuizCard(quiz: Quiz, language: String, store: QuizStore, open: () -> Unit) {
    val best = store.best(quiz.id)
    val count = quiz.questions.size
    val per = quiz.perAttempt
    ActionCard(quiz.title.text(language),
        (if (per < count) localized(language, "$count ta savol · har safar $per ta", "Вопросов: $count · по $per за раз", "$count questions · $per per attempt")
        else localized(language, "$count ta savol", "Вопросов: $count", "$count questions")) + (best?.let {
            localized(language, " · Eng yaxshi: $it%", " · Лучший: $it%", " · Best: $it%") } ?: ""),
        Icons.Outlined.Quiz, open)
}

private const val SECONDS_PER_EXAM_QUESTION = 60

@Composable
internal fun QuizScreen(quiz: Quiz, language: String, store: QuizStore, modifier: Modifier = Modifier,
    clock: () -> Long = System::currentTimeMillis, onRunningChange: (Boolean) -> Unit = {}, onFinished: () -> Unit = {}, startMistakes: Boolean = false, onExit: () -> Unit) {
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    var phase by rememberSaveable(quiz.id) { mutableStateOf("intro") }
    var exam by rememberSaveable(quiz.id) { mutableStateOf(false) }
    var seed by rememberSaveable(quiz.id) { mutableLongStateOf(0L) }
    var only by rememberSaveable(quiz.id) { mutableStateOf("") }
    var index by rememberSaveable(quiz.id) { mutableIntStateOf(0) }
    var answersText by rememberSaveable(quiz.id) { mutableStateOf("") }
    var checked by rememberSaveable(quiz.id) { mutableStateOf(false) }
    var deadline by rememberSaveable(quiz.id) { mutableLongStateOf(0L) }
    var review by rememberSaveable(quiz.id) { mutableStateOf(false) }
    var confirmFinish by remember { mutableStateOf(false) }
    val questions = remember(quiz, seed, only) { quizOrder(quiz, seed, only.split(',').filter { it.isNotBlank() }.toSet()) }
    val answers = remember(answersText) { decodeAnswers(answersText) }
    fun finish() {
        phase = "result"; checked = false
        store.record(quiz.id, scoreQuiz(questions, answers), questions.associate { it.id to it.isCorrect(answers[it.id].orEmpty()) },
            review = review, today = studyDay(clock()))
        onFinished()   // a finished quiz counts as a study day
    }
    /** A [subset] is a mistakes review: it fixes mistakes but does not count as a scored attempt. */
    fun start(examMode: Boolean, subset: Set<String> = emptySet()) {
        exam = examMode; seed = clock() xor quiz.id.hashCode().toLong(); review = subset.isNotEmpty()
        // The chosen ids are saved, so rotation or process death restores the same attempt.
        val picked = subset.ifEmpty { pickAttempt(quiz, seed, store.seen(quiz.id), store.wrong(quiz.id)).toSet() }
        only = picked.joinToString(",")
        index = 0; answersText = ""; checked = false; phase = "run"
        deadline = if (examMode) clock() + picked.size * SECONDS_PER_EXAM_QUESTION * 1000L else 0L
    }
    val mistakes = remember(quiz, phase) { store.wrong(quiz.id).intersect(quiz.questions.map { it.id }.toSet()) }
    // Opened from the profile's "my mistakes": go straight into practising them.
    LaunchedEffect(Unit) { if (startMistakes && phase == "intro" && mistakes.isNotEmpty()) start(false, mistakes) }
    LaunchedEffect(phase) { onRunningChange(phase == "run") }
    DisposableEffect(Unit) { onDispose { onRunningChange(false) } }

    Column(modifier.fillMaxSize().testTag("quiz_screen")) {
        when (phase) {
            "intro" -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item { Text(quiz.title.text(language), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
                item {
                    val best = store.best(quiz.id)
                    val total = quiz.questions.size
                    val seen = store.seen(quiz.id).count { id -> quiz.questions.any { it.id == id } }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text((if (quiz.perAttempt < total) tr("$total ta savol · har urinishda ${quiz.perAttempt} ta", "Вопросов: $total · по ${quiz.perAttempt} за попытку", "$total questions · ${quiz.perAttempt} per attempt")
                            else tr("$total ta savol", "Вопросов: $total", "$total questions")) +
                            (best?.let { tr(" · Eng yaxshi natija: $it%", " · Лучший результат: $it%", " · Best score: $it%") } ?: ""),
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (quiz.perAttempt < total) {
                            Text(tr("Ko‘rib chiqilgan: $seen / $total · Har safar avval yangi savollar beriladi", "Пройдено: $seen / $total · Сначала даются новые вопросы", "Covered: $seen / $total · New questions come first"),
                                style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("quiz_coverage"))
                            LinearProgressIndicator(progress = { seen.toFloat() / total }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
                item { ActionCard(tr("Mashq rejimi", "Режим тренировки", "Practice mode"),
                    tr("Har javobdan keyin to‘g‘ri javob va izoh ko‘rsatiladi", "После каждого ответа — правильный ответ и пояснение", "See the right answer and explanation after each question"),
                    Icons.Outlined.School) { start(false) } }
                item { val minutes = quiz.perAttempt * SECONDS_PER_EXAM_QUESTION / 60
                    ActionCard(tr("Imtihon rejimi", "Режим экзамена", "Exam mode"),
                    tr("$minutes daqiqa · Natija va izohlar oxirida", "$minutes мин · Результат и пояснения в конце", "$minutes min · Score and explanations at the end"),
                    Icons.Outlined.Timer) { start(true) } }
                if (mistakes.isNotEmpty()) item { Box(Modifier.testTag("quiz_mistakes")) {
                    ActionCard(tr("Xatolar ustida ishlash", "Работа над ошибками", "Practice mistakes"),
                        tr("${mistakes.size} ta savolda xato qilgansiz · natijaga ta’sir qilmaydi", "Ошибок: ${mistakes.size} · не влияет на результат", "${mistakes.size} questions missed · does not affect your score"),
                        Icons.Outlined.Replay) { start(false, mistakes) } } }
            }
            "run" -> {
                // Parser guarantees non-empty quizzes and mistake review only starts with wrong answers.
                val question = questions[index.coerceIn(questions.indices)]
                var now by remember { mutableLongStateOf(clock()) }
                val timeUp by rememberUpdatedState<() -> Unit> { finish() }
                if (exam) LaunchedEffect(deadline) {
                    while (true) { now = clock(); if (now >= deadline) { timeUp(); break }; delay(1000) }
                }
                val picked = answers[question.id].orEmpty()
                fun pick(option: Int) {
                    if (checked) return
                    val next = if (question.type == QuestionType.MULTIPLE) { if (option in picked) picked - option else picked + option } else setOf(option)
                    answersText = encodeAnswers(answers + (question.id to next))
                }
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(tr("Savol ${index + 1} / ${questions.size}", "Вопрос ${index + 1} из ${questions.size}", "Question ${index + 1} of ${questions.size}"),
                                Modifier.weight(1f).testTag("quiz_progress"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            if (exam) {
                                val left = ((deadline - now).coerceAtLeast(0) / 1000).toInt()
                                Icon(Icons.Outlined.Timer, null, Modifier.size(18.dp), tint = if (left < 60) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(" %d:%02d".format(left / 60, left % 60), style = MaterialTheme.typography.labelLarge,
                                    color = if (left < 60) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(progress = { (index + 1f) / questions.size }, modifier = Modifier.fillMaxWidth())
                    }
                    item { Text(question.text.text(language), style = MaterialTheme.typography.titleLarge, modifier = Modifier.testTag("quiz_question")) }
                    if (question.type == QuestionType.MULTIPLE) item {
                        Text(tr("Bir nechta to‘g‘ri javob bo‘lishi mumkin", "Может быть несколько правильных ответов", "More than one answer may be correct"),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    items(optionOrder(question, seed), key = { "option_$it" }) { option ->
                        QuizOption(question, option, language, option in picked, if (checked) question.isCorrect(picked) else null) { pick(option) }
                    }
                    if (checked) item { QuizFeedback(question, picked, language) }
                }
                Surface(color = MaterialTheme.colorScheme.surface) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        val last = index == questions.lastIndex
                        if (exam && index > 0) OutlinedButton(onClick = { index-- }, Modifier.weight(1f).heightIn(min = 52.dp)) { Text(tr("Oldingi", "Назад", "Previous")) }
                        Button(onClick = {
                            when {
                                !exam && !checked -> checked = true
                                last -> if (exam && questions.any { answers[it.id].isNullOrEmpty() }) confirmFinish = true else finish()
                                else -> { index++; checked = false }
                            }
                        }, enabled = exam || checked || picked.isNotEmpty(), modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("quiz_next")) {
                            Text(when {
                                !exam && !checked -> tr("Tekshirish", "Проверить", "Check")
                                last -> tr("Yakunlash", "Завершить", "Finish")
                                else -> tr("Keyingi", "Далее", "Next")
                            })
                        }
                    }
                }
            }
            else -> QuizResult(quiz, questions, answers, language, store, exam,
                retryWrong = { start(exam, questions.filterNot { it.isCorrect(answers[it.id].orEmpty()) }.map { it.id }.toSet()) },
                restart = { start(exam) }, exit = onExit)
        }
    }
    if (confirmFinish) AlertDialog(onDismissRequest = { confirmFinish = false },
        title = { Text(tr("Testni yakunlaysizmi?", "Завершить тест?", "Finish the quiz?")) },
        text = { Text(tr("Javob berilmagan savollar xato hisoblanadi.", "Вопросы без ответа будут засчитаны как ошибки.", "Unanswered questions will count as wrong.")) },
        confirmButton = { TextButton(onClick = { confirmFinish = false; finish() }) { Text(tr("Yakunlash", "Завершить", "Finish")) } },
        dismissButton = { TextButton(onClick = { confirmFinish = false }) { Text(tr("Davom etish", "Продолжить", "Continue")) } })
}

@Composable
internal fun answerColors(right: Boolean): Pair<Color, Color> {
    val dark = MaterialTheme.colorScheme.background.luminance() < .5f
    return if (right) { if (dark) Color(0xFF1E4630) to Color(0xFFB8F0C8) else Color(0xFFDDF4E4) to Color(0xFF1B5E37) }
    else MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
}

@Composable
private fun QuizOption(question: QuizQuestion, option: Int, language: String, selected: Boolean, answeredRight: Boolean?, pick: () -> Unit) {
    val reveal = answeredRight != null
    val correct = option in question.correct
    val (container, content) = when {
        reveal && correct -> answerColors(true)
        reveal && selected -> answerColors(false)
        selected -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.surface to MaterialTheme.colorScheme.onSurface
    }
    val multiple = question.type == QuestionType.MULTIPLE
    val interaction = if (multiple) Modifier.toggleable(selected, enabled = !reveal, role = Role.Checkbox) { pick() }
        else Modifier.selectable(selected, enabled = !reveal, role = Role.RadioButton, onClick = pick)
    Surface(shape = MaterialTheme.shapes.medium, color = container, contentColor = content,
        border = BorderStroke(1.dp, if (selected && !reveal) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().then(interaction).testTag("quiz_option_$option")) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp).heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (multiple) Checkbox(selected, null) else RadioButton(selected, null)
            Text(question.options[option].text(language), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            if (reveal && correct) Icon(Icons.Outlined.CheckCircle, null)
            else if (reveal && selected) Icon(Icons.Outlined.Cancel, null)
        }
    }
}

@Composable
private fun QuizFeedback(question: QuizQuestion, picked: Set<Int>, language: String) {
    val right = question.isCorrect(picked)
    val (container, content) = answerColors(right)
    Surface(shape = MaterialTheme.shapes.medium, color = container, contentColor = content) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(if (right) localized(language, "To‘g‘ri!", "Верно!", "Correct!") else localized(language, "Noto‘g‘ri", "Неверно", "Incorrect"),
                style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("quiz_feedback"))
            question.explanation?.let { Text(it.text(language), style = MaterialTheme.typography.bodyMedium) }
            if (question.source.isNotBlank()) Text(localized(language, "Manba: ", "Источник: ", "Source: ") + question.source, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun QuizResult(quiz: Quiz, questions: List<QuizQuestion>, answers: Map<String, Set<Int>>, language: String, store: QuizStore, exam: Boolean,
    retryWrong: () -> Unit, restart: () -> Unit, exit: () -> Unit) {
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    val score = scoreQuiz(questions, answers)
    val wrong = questions.count { !it.isCorrect(answers[it.id].orEmpty()) }
    LazyColumn(Modifier.fillMaxSize().testTag("quiz_result"), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer) {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${score.percent}%", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.testTag("quiz_score"))
                    Text(tr("${score.correct} / ${score.total} to‘g‘ri", "Верно: ${score.correct} из ${score.total}", "${score.correct} of ${score.total} correct"), style = MaterialTheme.typography.titleMedium)
                    Text(when {
                        score.percent >= 90 -> tr("A’lo! Mavzuni yaxshi bilasiz.", "Отлично! Вы хорошо знаете тему.", "Excellent! You know this topic well.")
                        score.percent >= 70 -> tr("Yaxshi natija. Xatolarni ko‘rib chiqing.", "Хороший результат. Разберите ошибки.", "Good result. Review your mistakes.")
                        else -> tr("Mavzuni yana bir bor takrorlang.", "Повторите тему ещё раз.", "Review the topic once more.")
                    }, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    store.best(quiz.id)?.let { Text(tr("Eng yaxshi natija: $it%", "Лучший результат: $it%", "Best score: $it%"), style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
        if (wrong > 0) item { Button(onClick = retryWrong, Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(tr("Xatolar ustida ishlash ($wrong)", "Работа над ошибками ($wrong)", "Practice mistakes ($wrong)")) } }
        item { Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = restart, Modifier.weight(1f).heightIn(min = 48.dp)) { Text(tr("Qaytadan", "Заново", "Restart")) }
            OutlinedButton(onClick = exit, Modifier.weight(1f).heightIn(min = 48.dp)) { Text(tr("Testlar", "Тесты", "Quizzes")) }
        } }
        if (exam || wrong > 0) {
            item { Text(tr("Javoblar tahlili", "Разбор ответов", "Answer review"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp)) }
            items(questions.filter { exam || !it.isCorrect(answers[it.id].orEmpty()) }, key = { "review_${it.id}" }) { question ->
                val picked = answers[question.id].orEmpty()
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(question.text.text(language), style = MaterialTheme.typography.titleMedium)
                        val yours = picked.sorted().joinToString("; ") { question.options[it].text(language) }
                        Text(tr("Sizning javobingiz: ", "Ваш ответ: ", "Your answer: ") + yours.ifEmpty { "—" },
                            color = if (question.isCorrect(picked)) answerColors(true).second else MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                        Text(tr("To‘g‘ri javob: ", "Правильный ответ: ", "Correct answer: ") + question.correct.sorted().joinToString("; ") { question.options[it].text(language) },
                            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        question.explanation?.let { Text(it.text(language), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
        }
    }
}
