package com.medstudy.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.random.Random

/** Quiz content lives on R2 as quizzes/catalog.json; every visible text must exist in UZ, RU and EN. */
enum class QuestionType(val code: String) { SINGLE("single"), MULTIPLE("multiple"), TRUE_FALSE("truefalse") }

data class QuizQuestion(val id: String, val type: QuestionType, val text: TopicTitle, val options: List<TopicTitle>,
    val correct: Set<Int>, val explanation: TopicTitle?, val source: String = "") {
    fun isCorrect(selected: Set<Int>) = selected == correct
}

/** A quiz is a question bank; each attempt shows [perAttempt] of its questions. */
data class Quiz(val id: String, val subjectUz: String, val topicUz: String, val title: TopicTitle, val questions: List<QuizQuestion>,
    val perAttempt: Int = questions.size)

fun TopicTitle.text(language: String) = localized(language, uz, ru, en).ifBlank { uz }

private val trueFalseOptions = listOf(TopicTitle("To‘g‘ri", "Верно", "True"), TopicTitle("Noto‘g‘ri", "Неверно", "False"))
private val quizIdPattern = Regex("[a-z0-9][a-z0-9-]{0,63}")

fun parseQuizCatalog(payload: String): List<Quiz> {
    val document = org.json.JSONObject(payload)
    require(document.getInt("schema") == 1) { "Unsupported quiz schema" }
    fun text(json: org.json.JSONObject, field: String): TopicTitle {
        val value = json.getJSONObject(field)
        val result = TopicTitle(value.getString("uz").trim(), value.getString("ru").trim(), value.getString("en").trim())
        require(result.uz.isNotEmpty() && result.ru.isNotEmpty() && result.en.isNotEmpty()) { "$field needs UZ, RU and EN" }
        return result
    }
    val quizzes = document.getJSONArray("quizzes")
    val result = (0 until quizzes.length()).map { q ->
        val quiz = quizzes.getJSONObject(q)
        val id = quiz.getString("id")
        require(quizIdPattern.matches(id)) { "Bad quiz id: $id" }
        val questions = quiz.getJSONArray("questions")
        require(questions.length() > 0) { "Quiz $id has no questions" }
        val parsed = (0 until questions.length()).map { i ->
            val row = questions.getJSONObject(i)
            val type = QuestionType.entries.firstOrNull { it.code == row.getString("type") } ?: error("Unknown question type in $id")
            val options: List<TopicTitle>
            val correct: Set<Int>
            if (type == QuestionType.TRUE_FALSE) {
                options = trueFalseOptions
                correct = setOf(if (row.getBoolean("answer")) 0 else 1)
            } else {
                val array = row.getJSONArray("options")
                options = (0 until array.length()).map { o ->
                    val option = array.getJSONObject(o)
                    TopicTitle(option.getString("uz").trim(), option.getString("ru").trim(), option.getString("en").trim()).also {
                        require(it.uz.isNotEmpty() && it.ru.isNotEmpty() && it.en.isNotEmpty()) { "Option needs UZ, RU and EN in $id" }
                    }
                }
                val indices = row.getJSONArray("correct")
                correct = (0 until indices.length()).map { indices.getInt(it) }.toSet()
                require(options.size in 2..8) { "2–8 options required in $id" }
                require(correct.isNotEmpty() && correct.all { it in options.indices }) { "Correct answer out of range in $id" }
                if (type == QuestionType.SINGLE) require(correct.size == 1) { "Single-choice needs exactly one answer in $id" }
            }
            QuizQuestion(row.getString("id"), type, text(row, "text"), options, correct,
                if (row.has("explanation")) text(row, "explanation") else null, row.optString("source", "").trim())
        }
        require(parsed.map { it.id }.toSet().size == parsed.size) { "Duplicate question id in $id" }
        val perAttempt = quiz.optInt("perAttempt", parsed.size)
        require(perAttempt in 1..parsed.size) { "perAttempt out of range in $id" }
        Quiz(id, quiz.getString("subject").trim(), quiz.optString("topic", "").trim(), text(quiz, "title"), parsed, perAttempt)
    }
    require(result.map { it.id }.toSet().size == result.size) { "Duplicate quiz id" }
    return result
}

/** Deterministic shuffles from one saved seed, so rotation/process death restore the same order. */
fun quizOrder(quiz: Quiz, seed: Long, only: Set<String> = emptySet()): List<QuizQuestion> =
    quiz.questions.filter { only.isEmpty() || it.id in only }.shuffled(Random(seed))

/** Picks one attempt: unseen questions first, then earlier mistakes, then the rest, so repeated attempts cover the bank. */
fun pickAttempt(quiz: Quiz, seed: Long, seen: Set<String>, wrong: Set<String>): List<String> {
    val random = Random(seed)
    val (fresh, met) = quiz.questions.partition { it.id !in seen }
    val (missed, known) = met.partition { it.id in wrong }
    return (fresh.shuffled(random) + missed.shuffled(random) + known.shuffled(random)).take(quiz.perAttempt).map { it.id }
}

fun optionOrder(question: QuizQuestion, seed: Long): List<Int> =
    if (question.type == QuestionType.TRUE_FALSE) question.options.indices.toList()
    else question.options.indices.shuffled(Random(seed xor question.id.hashCode().toLong()))

/** Answers keyed by question id, as original option indices: "q1=0.2|q2=1". */
fun encodeAnswers(answers: Map<String, Set<Int>>) = answers.entries.joinToString("|") { (id, picked) -> id + "=" + picked.sorted().joinToString(".") }
fun decodeAnswers(value: String): Map<String, Set<Int>> = value.split('|').filter { '=' in it }.associate { entry ->
    entry.substringBefore('=') to entry.substringAfter('=').split('.').mapNotNull { it.toIntOrNull() }.toSet()
}

data class QuizScore(val correct: Int, val total: Int) { val percent get() = if (total == 0) 0 else correct * 100 / total }
fun scoreQuiz(questions: List<QuizQuestion>, answers: Map<String, Set<Int>>) =
    QuizScore(questions.count { it.isCorrect(answers[it.id].orEmpty()) }, questions.size)

/** Results are per account, like reading progress; guest results stay on the device. */
class QuizStore(context: Context, accountId: String?) {
    private val prefs = context.getSharedPreferences("medstudy_quiz_${accountId ?: "guest"}", Context.MODE_PRIVATE)
    fun best(quizId: String): Int? = prefs.getInt("best_$quizId", -1).takeIf { it >= 0 }
    fun attempts(quizId: String) = prefs.getInt("attempts_$quizId", 0)
    fun seen(quizId: String): Set<String> = prefs.getStringSet("seen_$quizId", emptySet())?.toSet().orEmpty()
    fun wrong(quizId: String): Set<String> = prefs.getStringSet("wrong_$quizId", emptySet())?.toSet().orEmpty()
    /**
     * [results] maps each answered question id to whether it was right; a later right answer clears a mistake.
     * A [review] (practising only earlier mistakes) updates the mistakes but not the best score or attempt count,
     * so redoing a few known questions cannot pass for a 100% quiz.
     */
    fun record(quizId: String, score: QuizScore, results: Map<String, Boolean> = emptyMap(), review: Boolean = false, today: Long? = null) {
        val editor = prefs.edit()
        if (!review) editor.putInt("best_$quizId", maxOf(best(quizId) ?: 0, score.percent)).putInt("attempts_$quizId", attempts(quizId) + 1)
        if (today != null) editor.putLong("finished_day", today).putInt("finished_count", finishedToday(today) + 1)
            .putLong("finished_week", studyWeek(today)).putInt("finished_week_count", finishedThisWeek(today) + 1)
        editor.putStringSet("seen_$quizId", seen(quizId) + results.keys)
            .putStringSet("wrong_$quizId", wrong(quizId) - results.filterValues { it }.keys + results.filterValues { !it }.keys)
            .apply()
    }
    /** Quizzes (including mistake reviews) finished today, for the daily goal. */
    fun finishedToday(today: Long) = if (prefs.getLong("finished_day", -1) == today) prefs.getInt("finished_count", 0) else 0
    /** Quizzes finished in the Monday-to-Sunday week of [today], for the course leaderboard. */
    fun finishedThisWeek(today: Long) = if (prefs.getLong("finished_week", Long.MIN_VALUE) == studyWeek(today)) prefs.getInt("finished_week_count", 0) else 0
}

/** A JSON catalog hosted on R2, validated before it replaces the offline copy. */
open class HostedCatalog<T>(val path: String, private val parse: (String) -> T, private val maxBytes: Int = 4_000_000) {
    fun cacheFile(context: Context) = File(context.noBackupFilesDir, path)
    fun cached(context: Context): T? = cacheFile(context).takeIf { it.isFile }?.let { file ->
        try { parse(file.readText()) } catch (_: Exception) { null }
    }
    /** Downloads, validates, then atomically replaces the offline copy; a bad upload never erases a good cache. */
    suspend fun refresh(context: Context, base: String = BuildConfig.MEDIA_BASE_URL,
        open: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection }): T = withContext(Dispatchers.IO) {
        val connection = open(URL(hostedUrl(path, base)))
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 20_000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Cache-Control", "no-cache")
            if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${connection.responseCode}")
            val bytes = connection.inputStream.use { input ->
                val data = input.readNBytesCompat(maxBytes + 1)
                if (data.size > maxBytes) throw IOException("Catalog too large: $path")
                data
            }
            val payload = bytes.toString(Charsets.UTF_8)
            val parsed = parse(payload)
            val target = cacheFile(context).apply { parentFile?.mkdirs() }
            val partial = File(target.parentFile, target.name + ".part")
            partial.writeText(payload)
            if (!partial.renameTo(target)) { target.delete(); if (!partial.renameTo(target)) throw IOException("Could not save $path") }
            parsed
        } finally { connection.disconnect() }
    }
}

object QuizCatalog : HostedCatalog<List<Quiz>>("quizzes/catalog.json", ::parseQuizCatalog)

private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
    val output = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(16 * 1024)
    while (output.size() < limit) {
        val read = read(buffer, 0, minOf(buffer.size, limit - output.size()))
        if (read == -1) break
        output.write(buffer, 0, read)
    }
    return output.toByteArray()
}
