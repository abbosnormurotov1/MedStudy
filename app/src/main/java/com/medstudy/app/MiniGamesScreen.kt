package com.medstudy.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private fun MiniGame.title(language: String) = when (this) {
    MiniGame.MATCH -> localized(language, "Juftlik", "Пары", "Match")
    MiniGame.SPELLING -> localized(language, "Imlo", "Правописание", "Spelling")
    MiniGame.SPEED -> localized(language, "Tezlik raundi", "Скоростной раунд", "Speed round")
}
private val MiniGame.icon: ImageVector get() = when (this) {
    MiniGame.MATCH -> Icons.Outlined.Extension
    MiniGame.SPELLING -> Icons.Outlined.Keyboard
    MiniGame.SPEED -> Icons.Outlined.Timer
}

/** Game menu: choose a deck, then one of the three games; best results are shown per deck. */
@Composable
internal fun MiniGamesScreen(state: HostedListState<FlashDeck>, language: String, store: GameStore, modifier: Modifier = Modifier,
    open: (MiniGame, String) -> Unit) {
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    val choices = state.items.map { it.id to it.title.text(language) } + (DICTIONARY_DECK_ID to tr("Butun lug‘at", "Весь словарь", "Whole dictionary"))
    var deckId by rememberSaveable { mutableStateOf("") }
    val selected = choices.firstOrNull { it.first == deckId }?.first ?: choices.first().first
    LazyColumn(modifier.fillMaxSize().testTag("games_menu"), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text(tr("Lotincha atamalarni o‘ynab mustahkamlang", "Закрепляйте латинские термины в игре", "Practise Latin terms by playing"),
            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        item { Text(tr("Atamalar to‘plami", "Набор терминов", "Term set"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                choices.forEach { (id, title) ->
                    FilterChip(id == selected, onClick = { deckId = id }, label = { Text(title) }, modifier = Modifier.testTag("games_deck_$id"))
                }
            }
        }
        items(MiniGame.entries.toList(), key = { it.id }) { game ->
            val best = if (game == MiniGame.MATCH) store.bestMatchSeconds(selected)?.let { tr("Rekord: $it soniya", "Рекорд: $it с", "Best: $it s") }
                else store.best(game, selected)?.let { tr("Rekord: $it", "Рекорд: $it", "Best: $it") }
            val about = when (game) {
                MiniGame.MATCH -> tr("$MATCH_PAIRS ta atamani tarjimasi bilan ulang", "Соедините $MATCH_PAIRS терминов с переводом", "Pair $MATCH_PAIRS terms with their meanings")
                MiniGame.SPELLING -> tr("Tarjimaga qarab lotincha atamani yozing", "Напишите латинский термин по переводу", "Type the Latin term for each meaning")
                MiniGame.SPEED -> tr("$SPEED_SECONDS soniyada iloji boricha ko‘p to‘g‘ri javob", "Как можно больше верных ответов за $SPEED_SECONDS с", "As many right answers as you can in $SPEED_SECONDS s")
            }
            Card(onClick = { open(game, selected) }, modifier = Modifier.fillMaxWidth().testTag("game_${game.id}"),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f)), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primaryContainer) {
                        Icon(game.icon, null, Modifier.padding(13.dp).size(28.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(game.title(language), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(about, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (best != null) Text(best, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Icon(Icons.Outlined.PlayArrow, null, tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

/** Opens one game on one deck. */
@Composable
internal fun MiniGameScreen(game: MiniGame, deckId: String, topicDecks: List<FlashDeck>, language: String, store: GameStore, flashStore: FlashStore,
    modifier: Modifier = Modifier, clock: () -> Long = System::currentTimeMillis, loadDictionary: (suspend () -> List<OnlineTerm>)? = null,
    onRunningChange: (Boolean) -> Unit = {}, onExit: () -> Unit) {
    val deck = withDeck(deckId, topicDecks, language, modifier, loadDictionary) ?: return
    if (playableTerms(deck, language).size < 4) {
        Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(localized(language, "Bu to‘plamda o‘yin uchun atamalar yetarli emas", "В этом наборе мало терминов для игры", "Not enough terms in this set to play"))
        }
        return
    }
    DisposableEffect(Unit) { onRunningChange(true); onDispose { onRunningChange(false) } }
    val finished: () -> Unit = { flashStore.markStudied(studyDay(clock())) }
    when (game) {
        MiniGame.MATCH -> MatchGame(deck, language, store, modifier, clock, finished, onExit)
        MiniGame.SPELLING -> SpellingGame(deck, language, store, modifier, clock, finished, onExit)
        MiniGame.SPEED -> SpeedGame(deck, language, store, modifier, clock, finished, onExit)
    }
}

@Composable
private fun GameResult(language: String, headline: String, detail: String, best: String?, again: () -> Unit, exit: () -> Unit, modifier: Modifier) {
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    Column(modifier.fillMaxSize().padding(20.dp).testTag("game_result"), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer) {
            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Outlined.EmojiEvents, null, Modifier.size(44.dp), tint = MaterialTheme.colorScheme.primary)
                Text(headline, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("game_score"))
                Text(detail, textAlign = TextAlign.Center)
                if (best != null) Text(best, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = exit, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) { Text(tr("O‘yinlar", "Игры", "Games")) }
            Button(onClick = again, modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("game_again")) { Text(tr("Yana o‘ynash", "Ещё раз", "Play again")) }
        }
    }
}

/** Match: Latin terms on the left, meanings on the right; a wrong pair flashes red and counts as a mistake. */
@Composable
private fun MatchGame(deck: FlashDeck, language: String, store: GameStore, modifier: Modifier, clock: () -> Long, finished: () -> Unit, exit: () -> Unit) {
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    var seed by rememberSaveable { mutableLongStateOf(clock()) }
    var matched by rememberSaveable(seed) { mutableStateOf("") }
    var mistakes by rememberSaveable(seed) { mutableIntStateOf(0) }
    var left by rememberSaveable(seed) { mutableStateOf("") }
    var right by rememberSaveable(seed) { mutableStateOf("") }
    var wrong by remember(seed) { mutableStateOf<Pair<String, String>?>(null) }
    var startedAt by rememberSaveable(seed) { mutableLongStateOf(clock()) }
    var seconds by rememberSaveable(seed) { mutableIntStateOf(-1) }
    val terms = remember(deck, seed) { pickTerms(deck, language, MATCH_PAIRS, seed) }
    val lefts = remember(terms) { terms.shuffled(kotlin.random.Random(seed + 1)) }
    val rights = remember(terms) { terms.shuffled(kotlin.random.Random(seed + 2)) }
    val done = matched.split('|').filter { it.isNotEmpty() }.toSet()
    LaunchedEffect(wrong) { if (wrong != null) { delay(600); wrong = null } }
    fun attempt() {
        if (left.isEmpty() || right.isEmpty()) return
        if (left == right) {
            matched = (done + left).joinToString("|")
            if (done.size + 1 == terms.size) {
                seconds = ((clock() - startedAt) / 1000).toInt()
                store.recordMatch(deck.id, seconds, mistakes); finished()
            }
        } else { mistakes++; wrong = left to right }
        left = ""; right = ""
    }
    if (seconds >= 0) {
        GameResult(language, tr("$seconds soniya", "$seconds с", "$seconds s"), tr("Xatolar: $mistakes", "Ошибок: $mistakes", "Mistakes: $mistakes"),
            store.bestMatchSeconds(deck.id)?.let { tr("Rekord (xato uchun +5 soniya): $it soniya", "Рекорд (ошибка +5 с): $it с", "Best (+5 s per mistake): $it s") },
            again = { seed = clock() }, exit = exit, modifier = modifier)
        return
    }
    Column(modifier.fillMaxSize().padding(16.dp).testTag("match_game"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(tr("Juftlar: ${done.size} / ${terms.size}", "Пары: ${done.size} из ${terms.size}", "Pairs: ${done.size} / ${terms.size}"), Modifier.weight(1f).testTag("match_progress"),
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(tr("Xatolar: $mistakes", "Ошибок: $mistakes", "Mistakes: $mistakes"), style = MaterialTheme.typography.labelLarge)
        }
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(lefts to true, rights to false).forEach { (column, latinSide) ->
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    column.forEach { term ->
                        val chosen = if (latinSide) left == term.id else right == term.id
                        val isWrong = wrong?.let { if (latinSide) it.first == term.id else it.second == term.id } == true
                        val (container, content) = when {
                            term.id in done -> answerColors(true)
                            isWrong -> answerColors(false)
                            chosen -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
                            else -> MaterialTheme.colorScheme.surface to MaterialTheme.colorScheme.onSurface
                        }
                        Surface(onClick = { if (latinSide) left = term.id else right = term.id; attempt() }, enabled = term.id !in done,
                            shape = MaterialTheme.shapes.medium, color = container, contentColor = content,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth().weight(1f).testTag("match_${if (latinSide) "latin" else "meaning"}_${term.id}")) {
                            Box(Modifier.padding(8.dp), contentAlignment = Alignment.Center) {
                                Text(if (latinSide) term.latin else term.gameMeaning(language), textAlign = TextAlign.Center,
                                    fontStyle = if (latinSide) FontStyle.Italic else FontStyle.Normal, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Spelling: the meaning and a masked Latin term; hints reveal letters, the answer ignores case and accents. */
@Composable
private fun SpellingGame(deck: FlashDeck, language: String, store: GameStore, modifier: Modifier, clock: () -> Long, finished: () -> Unit, exit: () -> Unit) {
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    var seed by rememberSaveable { mutableLongStateOf(clock()) }
    var index by rememberSaveable(seed) { mutableIntStateOf(0) }
    var score by rememberSaveable(seed) { mutableIntStateOf(0) }
    var hints by rememberSaveable(seed, index) { mutableIntStateOf(0) }
    var input by rememberSaveable(seed, index) { mutableStateOf("") }
    var checked by rememberSaveable(seed, index) { mutableStateOf(false) }
    val terms = remember(deck, seed) { pickTerms(deck, language, SPELLING_ROUND, seed) }
    if (index >= terms.size) {
        LaunchedEffect(seed) { store.recordScore(MiniGame.SPELLING, deck.id, score); finished() }
        GameResult(language, "$score / ${terms.size}", tr("To‘g‘ri yozilgan atamalar", "Правильно написанные термины", "Terms spelled correctly"),
            store.best(MiniGame.SPELLING, deck.id)?.let { tr("Rekord: $it", "Рекорд: $it", "Best: $it") }, again = { seed = clock() }, exit = exit, modifier = modifier)
        return
    }
    val term = terms[index]
    val right = spellingCorrect(input, term.latin)
    fun check() { if (!checked && input.isNotBlank()) { checked = true; if (right) score++ } }
    LazyColumn(modifier.fillMaxSize().imePadding().testTag("spelling_game"), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text(tr("Atama ${index + 1} / ${terms.size} · To‘g‘ri: $score", "Термин ${index + 1} из ${terms.size} · Верно: $score", "Term ${index + 1} of ${terms.size} · Correct: $score"),
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.testTag("spelling_progress"))
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(progress = { (index + 1f) / terms.size }, modifier = Modifier.fillMaxWidth())
        }
        item { Text(term.gameMeaning(language), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("spelling_meaning")) }
        item {
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                Text(if (checked) term.latin else maskLatin(term.latin, hints, seed + index), Modifier.padding(16.dp).testTag("spelling_mask"),
                    fontFamily = FontFamily.Monospace, fontSize = 22.sp, letterSpacing = 2.sp, textAlign = TextAlign.Center)
            }
        }
        item {
            OutlinedTextField(input, { if (!checked) input = it.take(80) }, Modifier.fillMaxWidth().testTag("spelling_input"), singleLine = true,
                label = { Text(tr("Lotincha yozing", "Напишите по-латыни", "Type it in Latin")) }, readOnly = checked,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { check() }))
        }
        if (checked) item {
            val (container, content) = answerColors(right)
            Surface(shape = MaterialTheme.shapes.medium, color = container, contentColor = content, modifier = Modifier.fillMaxWidth()) {
                Text(if (right) tr("To‘g‘ri!", "Верно!", "Correct!") else tr("Noto‘g‘ri. To‘g‘risi: ${term.latin}", "Неверно. Правильно: ${term.latin}", "Not quite. Correct: ${term.latin}"),
                    Modifier.padding(14.dp).testTag("spelling_feedback"), style = MaterialTheme.typography.titleMedium)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!checked) {
                    OutlinedButton(onClick = { hints++ }, enabled = hints < maxHints(term.latin), modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("spelling_hint")) {
                        Icon(Icons.Outlined.Lightbulb, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Maslahat", "Подсказка", "Hint"))
                    }
                    Button(onClick = { check() }, enabled = input.isNotBlank(), modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("spelling_check")) { Text(tr("Tekshirish", "Проверить", "Check")) }
                } else Button(onClick = { index++ }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("spelling_next")) {
                    Text(if (index + 1 == terms.size) tr("Natija", "Результат", "Result") else tr("Keyingi", "Далее", "Next"))
                }
            }
        }
    }
}

/** Speed: a Latin term and four meanings, as many as possible before the timer runs out. */
@Composable
private fun SpeedGame(deck: FlashDeck, language: String, store: GameStore, modifier: Modifier, clock: () -> Long, finished: () -> Unit, exit: () -> Unit) {
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    var seed by rememberSaveable { mutableLongStateOf(clock()) }
    var started by rememberSaveable(seed) { mutableStateOf(false) }
    var deadline by rememberSaveable(seed) { mutableLongStateOf(0L) }
    var index by rememberSaveable(seed) { mutableIntStateOf(0) }
    var score by rememberSaveable(seed) { mutableIntStateOf(0) }
    var misses by rememberSaveable(seed) { mutableIntStateOf(0) }
    var over by rememberSaveable(seed) { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(clock()) }
    val pool = remember(deck) { playableTerms(deck, language) }
    val order = remember(pool, seed) { pool.shuffled(kotlin.random.Random(seed)) }
    if (started && !over) LaunchedEffect(deadline) {
        while (true) { now = clock(); if (now >= deadline) { over = true; break }; delay(250) }
    }
    if (over) {
        LaunchedEffect(seed) { store.recordScore(MiniGame.SPEED, deck.id, score); finished() }
        GameResult(language, tr("$score ta to‘g‘ri", "Верно: $score", "$score correct"), tr("Xato: $misses", "Ошибок: $misses", "Wrong: $misses"),
            store.best(MiniGame.SPEED, deck.id)?.let { tr("Rekord: $it", "Рекорд: $it", "Best: $it") }, again = { seed = clock() }, exit = exit, modifier = modifier)
        return
    }
    if (!started) {
        Column(modifier.fillMaxSize().padding(24.dp).testTag("speed_intro"), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
            Icon(Icons.Outlined.Timer, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
            Text(tr("$SPEED_SECONDS soniya", "$SPEED_SECONDS секунд", "$SPEED_SECONDS seconds"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(tr("Lotincha atamaning to‘g‘ri tarjimasini tanlang. Xato javob vaqt olmaydi, lekin hisoblanadi.", "Выберите правильный перевод латинского термина. Ошибка не отнимает время, но учитывается.",
                "Pick the right meaning of each Latin term. A wrong answer costs no time but is counted."), textAlign = TextAlign.Center)
            Button(onClick = { started = true; deadline = clock() + SPEED_SECONDS * 1000L; now = clock() }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("speed_start")) {
                Text(tr("Boshlash", "Начать", "Start"))
            }
        }
        return
    }
    val term = order[index % order.size]
    val options = remember(term, index) { speedOptions(term, pool, language, seed + index) }
    val left = ((deadline - now).coerceAtLeast(0) / 1000).toInt()
    Column(modifier.fillMaxSize().padding(20.dp).testTag("speed_game"), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(tr("To‘g‘ri: $score", "Верно: $score", "Correct: $score"), Modifier.weight(1f).testTag("speed_score"), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Icon(Icons.Outlined.Timer, null, Modifier.size(20.dp), tint = if (left < 10) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            Text(" $left", style = MaterialTheme.typography.titleMedium, color = if (left < 10) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("speed_timer"))
        }
        LinearProgressIndicator(progress = { left / SPEED_SECONDS.toFloat() }, modifier = Modifier.fillMaxWidth())
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Text(term.latin, style = MaterialTheme.typography.headlineLarge, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center, modifier = Modifier.testTag("speed_term"))
        }
        options.forEachIndexed { i, option ->
            OutlinedButton(onClick = { if (option == term.gameMeaning(language)) score++ else misses++; index++ },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("speed_option_$i"), shape = MaterialTheme.shapes.medium) {
                Text(option, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
