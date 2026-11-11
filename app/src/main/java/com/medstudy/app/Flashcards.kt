package com.medstudy.app

import android.content.Context
import kotlin.random.Random

/**
 * Latin flashcards. Topic decks live on R2 as flashcards/decks.json (every translation in UZ, RU and EN);
 * the whole dictionary is offered as one more deck built from the bundled catalog.
 */
data class FlashTerm(val id: String, val latin: String, val meaning: TopicTitle)

data class FlashDeck(val id: String, val subjectUz: String, val topicUz: String, val title: TopicTitle,
    val terms: List<FlashTerm>, val newPerDay: Int)

const val DICTIONARY_DECK_ID = "dictionary-all"

fun parseDeckCatalog(payload: String): List<FlashDeck> {
    val document = org.json.JSONObject(payload)
    require(document.getInt("schema") == 1) { "Unsupported deck schema" }
    fun trilingual(json: org.json.JSONObject, what: String) = TopicTitle(json.getString("uz").trim(), json.getString("ru").trim(), json.getString("en").trim()).also {
        require(it.uz.isNotEmpty() && it.ru.isNotEmpty() && it.en.isNotEmpty()) { "$what needs UZ, RU and EN" }
    }
    val decks = document.getJSONArray("decks")
    val result = (0 until decks.length()).map { d ->
        val deck = decks.getJSONObject(d)
        val id = deck.getString("id")
        require(Regex("[a-z0-9][a-z0-9-]{0,63}").matches(id) && id != DICTIONARY_DECK_ID) { "Bad deck id: $id" }
        val terms = deck.getJSONArray("terms")
        val parsed = (0 until terms.length()).map { i ->
            val term = terms.getJSONObject(i)
            val latin = term.getString("latin").trim()
            require(latin.isNotEmpty()) { "Empty Latin term in $id" }
            FlashTerm(term.getString("id"), latin, trilingual(term, "Term $latin"))
        }
        require(parsed.isNotEmpty()) { "Deck $id has no terms" }
        require(parsed.map { it.id }.toSet().size == parsed.size) { "Duplicate term id in $id" }
        require(parsed.map { it.latin.lowercase() }.toSet().size == parsed.size) { "Duplicate Latin term in $id" }
        FlashDeck(id, deck.getString("subject").trim(), deck.optString("topic", "").trim(), trilingual(deck.getJSONObject("title"), "Deck title"),
            parsed, deck.optInt("newPerDay", 10).coerceIn(1, 100))
    }
    require(result.map { it.id }.toSet().size == result.size) { "Duplicate deck id" }
    return result
}

object DeckCatalog : HostedCatalog<List<FlashDeck>>("flashcards/decks.json", ::parseDeckCatalog)

/** The whole Latin dictionary as a deck; meanings fall back to Uzbek where a language is missing. */
internal fun dictionaryDeck(terms: List<OnlineTerm>) = FlashDeck(DICTIONARY_DECK_ID, "", "",
    TopicTitle("Butun lug‘at", "Весь словарь", "Whole dictionary"),
    terms.distinctBy { it.latin.lowercase() }.map { FlashTerm("d:" + it.latin.lowercase(), it.latin, TopicTitle(it.uzbek, it.russian, it.english)) }, 20)

/** Leitner boxes: a known card moves up a box and waits longer; a missed card restarts from box 1 today. */
val leitnerIntervals = listOf(1, 3, 7, 14, 30, 60)

data class CardState(val box: Int, val due: Long)

/** Local calendar day number, so "today" follows the phone's time zone. */
/** Monday-to-Sunday week number of a [studyDay] (day 0, 1970-01-01, was a Thursday). */
fun studyWeek(day: Long): Long = Math.floorDiv(day + 3, 7L)

fun studyDay(millis: Long, zone: java.util.TimeZone = java.util.TimeZone.getDefault()): Long = Math.floorDiv(millis + zone.getOffset(millis), 86_400_000L)

fun review(state: CardState?, knew: Boolean, today: Long): CardState =
    if (!knew) CardState(1, today)
    else { val box = ((state?.box ?: 0) + 1).coerceAtMost(leitnerIntervals.size); CardState(box, today + leitnerIntervals[box - 1]) }

/** Today's cards: everything due first, then up to the deck's daily allowance of new cards. */
fun sessionCards(deck: FlashDeck, states: Map<String, CardState>, today: Long, newToday: Int, seed: Long): List<FlashTerm> {
    val random = Random(seed)
    val due = deck.terms.filter { states[it.id]?.let { s -> s.due <= today } == true }.shuffled(random)
    val fresh = deck.terms.filter { it.id !in states }.let { if (deck.id == DICTIONARY_DECK_ID) it.shuffled(random) else it }
        .take((deck.newPerDay - newToday).coerceAtLeast(0))
    return due + fresh
}

/** Flashcard progress and the study streak, per account like other study data. */
class FlashStore(context: Context, accountId: String?) {
    private val prefs = context.getSharedPreferences("medstudy_flash_${accountId ?: "guest"}", Context.MODE_PRIVATE)
    fun states(deckId: String): Map<String, CardState> {
        val raw = prefs.getString("cards_$deckId", null) ?: return emptyMap()
        val json = org.json.JSONObject(raw)
        return json.keys().asSequence().associateWith { key -> json.getString(key).split(',').let { CardState(it[0].toInt(), it[1].toLong()) } }
    }
    fun newToday(deckId: String, today: Long) = if (prefs.getLong("new_day_$deckId", -1) == today) prefs.getInt("new_count_$deckId", 0) else 0
    fun record(deckId: String, termId: String, knew: Boolean, today: Long) {
        val states = states(deckId)
        val wasNew = termId !in states
        val updated = states + (termId to review(states[termId], knew, today))
        val json = org.json.JSONObject().apply { updated.forEach { (k, v) -> put(k, "${v.box},${v.due}") } }
        val editor = prefs.edit().putString("cards_$deckId", json.toString())
        if (wasNew) editor.putLong("new_day_$deckId", today).putInt("new_count_$deckId", newToday(deckId, today) + 1)
        editor.putLong("reviews_day", today).putInt("reviews_count", reviewsToday(today) + 1)
            .putLong("reviews_week", studyWeek(today)).putInt("reviews_week_count", reviewsThisWeek(today) + 1)
        editor.apply()
        markStudied(today)
    }
    /** Cards answered today across every deck, for the daily goal. */
    fun reviewsToday(today: Long) = if (prefs.getLong("reviews_day", -1) == today) prefs.getInt("reviews_count", 0) else 0
    fun reviewsThisWeek(today: Long) = if (prefs.getLong("reviews_week", Long.MIN_VALUE) == studyWeek(today)) prefs.getInt("reviews_week_count", 0) else 0
    /** Cards in box 3 or higher count as learned (remembered across at least a week). */
    fun learned(deckId: String) = states(deckId).values.count { it.box >= 3 }
    fun streak(today: Long): Int {
        val last = prefs.getLong("streak_last", Long.MIN_VALUE)
        return if (last == today || last == today - 1) prefs.getInt("streak_days", 0) else 0
    }
    fun markStudied(today: Long) {
        val studied = studyDays() + today
        val last = prefs.getLong("streak_last", Long.MIN_VALUE)
        if (last == today) { prefs.edit().putStringSet("study_days", keepRecent(studied, today)).apply(); return }
        val days = if (last == today - 1) prefs.getInt("streak_days", 0) + 1 else 1
        prefs.edit().putLong("streak_last", today).putInt("streak_days", days).putInt("streak_best", maxOf(days, best()))
            .putStringSet("study_days", keepRecent(studied, today)).apply()
    }
    /**
     * Every day with study activity (for the profile calendar). Installs from before this list existed
     * get the days of their current streak, which are known to be consecutive study days.
     */
    fun studyDays(): Set<Long> {
        prefs.getStringSet("study_days", null)?.let { stored -> return stored.mapNotNull { it.toLongOrNull() }.toSet() }
        val last = prefs.getLong("streak_last", Long.MIN_VALUE)
        if (last == Long.MIN_VALUE) return emptySet()
        val run = prefs.getInt("streak_days", 0).coerceIn(0, STUDY_DAYS_KEPT)
        return (0 until run).map { last - it }.toSet()
    }
    private fun keepRecent(days: Set<Long>, today: Long) = days.filter { it > today - STUDY_DAYS_KEPT }.map { it.toString() }.toSet()
    fun best() = prefs.getInt("streak_best", 0)
}

/** About a year of study days is kept; the calendar shows the last three months. */
const val STUDY_DAYS_KEPT = 400
