package com.medstudy.app

import android.content.Context
import java.text.Normalizer
import kotlin.random.Random

/** Latin mini-games played on a flashcard deck's terms: Match, Spelling and a 60-second Speed round. */
enum class MiniGame(val id: String) { MATCH("match"), SPELLING("spelling"), SPEED("speed") }

const val MATCH_PAIRS = 6
const val SPELLING_ROUND = 10
const val SPEED_SECONDS = 60

/**
 * Terms suitable for a round: short enough meanings to fit a tile, and distinct meanings in the
 * chosen language, so two tiles never show the same answer.
 */
fun playableTerms(deck: FlashDeck, language: String, maxMeaning: Int = 48): List<FlashTerm> =
    deck.terms.filter { it.gameMeaning(language).length <= maxMeaning }.distinctBy { it.gameMeaning(language).lowercase() }

/**
 * The meaning shown in games. Some deck meanings repeat the Latin word first ("promontorium — dumg‘aza
 * do‘ngligi"), which is helpful on a flashcard but gives the answer away in a game, so that prefix is dropped.
 */
fun FlashTerm.gameMeaning(language: String): String {
    val text = meaning.text(language)
    val dash = text.indexOf(" — ")
    return if (dash > 0 && normalizeLatin(text.substring(0, dash)) == normalizeLatin(latin)) text.substring(dash + 3).trim() else text
}

fun pickTerms(deck: FlashDeck, language: String, count: Int, seed: Long): List<FlashTerm> =
    playableTerms(deck, language).shuffled(Random(seed)).take(count)

/** Lowercase, diacritics removed, spacing collapsed: "Diploë" and "diploe " are the same answer. */
fun normalizeLatin(value: String): String =
    Normalizer.normalize(value, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
        .lowercase(java.util.Locale.ROOT).replace('æ', 'e').replace(Regex("\\s+"), " ").trim()

fun spellingCorrect(input: String, latin: String) = normalizeLatin(input) == normalizeLatin(latin)

/**
 * Shows the first letter of every word plus [revealed] more letters (chosen by [seed]) and hides
 * the rest as underscores; spaces stay visible so the word count is a hint too.
 */
fun maskLatin(latin: String, revealed: Int, seed: Long): String {
    val hidden = hideable(latin).toSet()
    val shown = hidden.shuffled(Random(seed)).take(revealed.coerceAtLeast(0)).toSet()
    return latin.mapIndexed { i, c -> if (i in hidden && i !in shown) '_' else c }.joinToString("")
}

/** Letters that start the mask hidden: every letter except the first of each word. */
private fun hideable(latin: String) = latin.indices.filter { latin[it].isLetter() && it > 0 && latin[it - 1].isLetter() }

/** How many letters a hint may reveal; one always stays hidden so the word is never simply given away. */
fun maxHints(latin: String) = (hideable(latin).size - 1).coerceAtLeast(0)

/** Four answers for a Speed question: the right meaning and three other meanings from the deck. */
fun speedOptions(term: FlashTerm, pool: List<FlashTerm>, language: String, seed: Long): List<String> {
    val right = term.gameMeaning(language)
    val others = pool.asSequence().map { it.gameMeaning(language) }.filter { it.lowercase() != right.lowercase() }.distinct().toList()
        .shuffled(Random(seed)).take(3)
    return (others + right).shuffled(Random(seed xor 0x5EED))
}

/** Best results per account, game and deck; games also count as a study day for the streak. */
class GameStore(context: Context, accountId: String?) {
    private val prefs = context.getSharedPreferences("medstudy_games_${accountId ?: "guest"}", Context.MODE_PRIVATE)
    /** Match: best time in seconds, with five seconds added per mistake (lower is better). */
    fun bestMatchSeconds(deckId: String): Int? = prefs.getInt("match_$deckId", -1).takeIf { it >= 0 }
    fun recordMatch(deckId: String, seconds: Int, mistakes: Int) {
        val score = seconds + mistakes * 5 // each wrong pair costs five seconds
        if (bestMatchSeconds(deckId)?.let { score < it } != false) prefs.edit().putInt("match_$deckId", score).apply()
    }
    /** How many game and deck combinations have a record. */
    fun recordCount() = prefs.all.size
    fun best(game: MiniGame, deckId: String): Int? = prefs.getInt("${game.id}_$deckId", -1).takeIf { it >= 0 }
    /** Spelling and Speed: most correct answers (higher is better). */
    fun recordScore(game: MiniGame, deckId: String, score: Int) {
        require(game != MiniGame.MATCH)
        if ((best(game, deckId) ?: -1) < score) prefs.edit().putInt("${game.id}_$deckId", score).apply()
    }
}
