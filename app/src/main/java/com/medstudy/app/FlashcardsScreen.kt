package com.medstudy.app

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException

private fun FlashTerm.meaning(language: String) = meaning.text(language)

@Composable
internal fun StreakBadge(store: FlashStore, today: Long, language: String) {
    val days = store.streak(today)
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.tertiaryContainer, contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier = Modifier.fillMaxWidth().testTag("flash_streak")) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Outlined.LocalFireDepartment, null, Modifier.size(32.dp))
            Column(Modifier.weight(1f)) {
                Text(localized(language, "$days kun ketma-ket", "Дней подряд: $days", "$days-day streak"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(if (days == 0) localized(language, "Bugun bitta karta bilan boshlang", "Начните сегодня хотя бы с одной карточки", "Start today with a single card")
                    else localized(language, "Eng uzun seriya: ${store.best()} kun", "Лучшая серия: ${store.best()}", "Best streak: ${store.best()} days"),
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
internal fun DeckCard(deck: FlashDeck?, title: String, size: Int, language: String, store: FlashStore, today: Long, open: () -> Unit) {
    val learned = deck?.let { store.learned(it.id) } ?: store.learned(DICTIONARY_DECK_ID)
    val due = deck?.let { d -> store.states(d.id).count { it.value.due <= today } } ?: store.states(DICTIONARY_DECK_ID).count { it.value.due <= today }
    val label = if (size >= 7000) dictionarySizeLabel(size) else size.toString()
    ActionCard(title, localized(language, "$label atama · O‘rganilgan: $learned · Takrorlash: $due", "Терминов: $label · Выучено: $learned · К повторению: $due",
        "$label terms · Learned: $learned · Due: $due"), Icons.Outlined.Style, open)
}

@Composable
internal fun FlashcardListScreen(state: HostedListState<FlashDeck>, language: String, store: FlashStore, subjectTitle: (String) -> String,
    modifier: Modifier = Modifier, today: Long = studyDay(System.currentTimeMillis()), open: (String) -> Unit) {
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    LazyColumn(modifier.fillMaxSize().testTag("flash_list"), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { StreakBadge(store, today, language) }
        item { Text(tr("Kartani ko‘ring, javobni eslang, so‘ng tekshiring. Bilgan kartalar kamroq, bilmaganlari tez-tez qaytadi.",
            "Посмотрите на карточку, вспомните ответ и проверьте себя. Знакомые карточки повторяются реже, трудные — чаще.",
            "Look at the card, recall the answer, then check. Known cards come back less often, hard ones more often."),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (state.loading && state.items.isEmpty()) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        else if (state.items.isEmpty() && state.failed) item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("Mavzu kartalarini yuklab bo‘lmadi. Internetni tekshiring.", "Не удалось загрузить карточки тем. Проверьте интернет.", "Could not load topic cards. Check your connection."))
                OutlinedButton(onClick = state.retry) { Text(tr("Qayta urinish", "Повторить", "Retry")) }
            }
        }
        state.items.groupBy { it.subjectUz }.forEach { (subject, decks) ->
            item(key = "subject_$subject") { Text(subjectTitle(subject), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp)) }
            items(decks, key = { it.id }) { deck -> DeckCard(deck, deck.title.text(language), deck.terms.size, language, store, today) { open(deck.id) } }
        }
        item { Text(tr("Lotin tili lug‘ati", "Латинский словарь", "Latin dictionary"), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp)) }
        item(key = DICTIONARY_DECK_ID) { DeckCard(null, tr("Butun lug‘at", "Весь словарь", "Whole dictionary"), OnlineDictionary.CATALOG_SIZE, language, store, today) { open(DICTIONARY_DECK_ID) } }
    }
}

/** A topic deck, or the whole dictionary loaded in the background; shows progress or "not found" until ready. */
@Composable
internal fun withDeck(deckId: String, topicDecks: List<FlashDeck>, language: String, modifier: Modifier,
    loadDictionary: (suspend () -> List<OnlineTerm>)?): FlashDeck? {
    val context = LocalContext.current
    var dictionary by remember { mutableStateOf<FlashDeck?>(null) }
    var failed by remember { mutableStateOf(false) }
    if (deckId == DICTIONARY_DECK_ID) LaunchedEffect(Unit) {
        try { dictionary = dictionaryDeck(loadDictionary?.invoke() ?: OnlineDictionary.load(context)) }
        catch (e: CancellationException) { throw e } catch (_: Exception) { failed = true }
    }
    val deck = if (deckId == DICTIONARY_DECK_ID) dictionary else topicDecks.find { it.id == deckId }
    if (deck == null) Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        if (failed || deckId != DICTIONARY_DECK_ID) Text(localized(language, "Kartalar topilmadi", "Карточки не найдены", "Cards not found")) else CircularProgressIndicator()
    }
    return deck
}

/** One deck: intro with today's counts, a flip-card session, then a summary. */
@Composable
internal fun FlashcardDeckScreen(deckId: String, topicDecks: List<FlashDeck>, language: String, store: FlashStore, modifier: Modifier = Modifier,
    clock: () -> Long = System::currentTimeMillis, loadDictionary: (suspend () -> List<OnlineTerm>)? = null, onRunningChange: (Boolean) -> Unit = {}, onExit: () -> Unit) {
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    val deck = withDeck(deckId, topicDecks, language, modifier, loadDictionary) ?: return
    val today = studyDay(clock())
    var phase by rememberSaveable(deckId) { mutableStateOf("intro") }
    var reverse by rememberSaveable(deckId) { mutableStateOf(false) }
    var practice by rememberSaveable(deckId) { mutableStateOf(false) }
    var queue by rememberSaveable(deckId) { mutableStateOf("") }
    var position by rememberSaveable(deckId) { mutableIntStateOf(0) }
    var flipped by rememberSaveable(deckId) { mutableStateOf(false) }
    var knewCount by rememberSaveable(deckId) { mutableIntStateOf(0) }
    var missedCount by rememberSaveable(deckId) { mutableIntStateOf(0) }
    var refresh by remember { mutableIntStateOf(0) }
    val byId = remember(deck) { deck.terms.associateBy { it.id } }
    val order = queue.split('|').filter { it in byId }
    val todays = remember(deck, refresh, today) { sessionCards(deck, store.states(deck.id), today, store.newToday(deck.id, today), clock()) }
    fun start(cards: List<FlashTerm>, asPractice: Boolean) {
        queue = cards.joinToString("|") { it.id }; position = 0; flipped = false; knewCount = 0; missedCount = 0; practice = asPractice; phase = "run"
    }
    LaunchedEffect(phase) { onRunningChange(phase == "run") }
    DisposableEffect(Unit) { onDispose { onRunningChange(false) } }

    when (phase) {
        "intro" -> LazyColumn(modifier.fillMaxSize().testTag("flash_intro"), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item { Text(deck.title.text(language), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
            item {
                val states = store.states(deck.id)
                val due = deck.terms.count { states[it.id]?.let { s -> s.due <= today } == true }
                val fresh = todays.size - due
                Text(tr("${deck.terms.size} atama · O‘rganilgan: ${store.learned(deck.id)}", "Терминов: ${deck.terms.size} · Выучено: ${store.learned(deck.id)}", "${deck.terms.size} terms · Learned: ${store.learned(deck.id)}"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(tr("Bugun: $due ta takrorlash, $fresh ta yangi", "Сегодня: повторить $due, новых $fresh", "Today: $due to review, $fresh new"),
                    style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp).testTag("flash_today"))
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!reverse, onClick = { reverse = false }, label = { Text(tr("Lotincha → tarjima", "Латынь → перевод", "Latin → meaning")) })
                    FilterChip(reverse, onClick = { reverse = true }, label = { Text(tr("Tarjima → lotincha", "Перевод → латынь", "Meaning → Latin")) })
                }
            }
            if (todays.isNotEmpty()) item {
                Button(onClick = { start(todays, false) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("flash_start")) {
                    Text(tr("Boshlash · ${todays.size} ta karta", "Начать · карточек: ${todays.size}", "Start · ${todays.size} cards"))
                }
            } else item {
                StudyEmptyState(Icons.Outlined.TaskAlt, tr("Bugungi kartalar tugadi", "На сегодня всё", "All done for today"),
                    tr("Ertaga yangi va takrorlanadigan kartalar keladi. Xohlasangiz, hozir qo‘shimcha mashq qiling.", "Завтра появятся новые карточки и повторения. Можно потренироваться дополнительно.",
                        "New and due cards arrive tomorrow. You can practise more now if you like."))
            }
            item {
                OutlinedButton(onClick = { start(deck.terms.shuffled(kotlin.random.Random(clock())).take(10), true) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(tr("Erkin mashq · 10 ta karta (jadvalga ta’sir qilmaydi)", "Свободная тренировка · 10 карточек (без влияния на график)", "Free practice · 10 cards (does not change the schedule)"))
                }
            }
        }
        "run" -> {
            val term = order.getOrNull(position)?.let(byId::get)
            if (term == null) { LaunchedEffect(Unit) { phase = "done" }; return }
            val angle by animateFloatAsState(if (flipped) 180f else 0f, tween(320), label = "flip")
            val density = LocalDensity.current.density
            Column(modifier.fillMaxSize().padding(20.dp).testTag("flash_session"), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(tr("Karta ${position + 1} / ${order.size}", "Карточка ${position + 1} из ${order.size}", "Card ${position + 1} of ${order.size}"),
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.testTag("flash_progress"))
                LinearProgressIndicator(progress = { (position + 1f) / order.size }, modifier = Modifier.fillMaxWidth())
                Surface(onClick = { flipped = !flipped }, shape = MaterialTheme.shapes.extraLarge,
                    color = if (angle <= 90f) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().weight(1f).graphicsLayer { rotationY = angle; cameraDistance = 12f * density }.testTag("flash_card")) {
                    Box(Modifier.fillMaxSize().padding(24.dp).graphicsLayer { rotationY = if (angle > 90f) 180f else 0f }, contentAlignment = Alignment.Center) {
                        val showLatin = (angle <= 90f) != reverse
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (showLatin) Text(term.latin, style = MaterialTheme.typography.headlineLarge, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center, modifier = Modifier.testTag("flash_face"))
                            else Text(term.meaning(language), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center, modifier = Modifier.testTag("flash_face"))
                            if (angle > 90f) {
                                // The back also shows the other two languages for comparison.
                                listOf("UZ" to term.meaning.uz, "RU" to term.meaning.ru, "EN" to term.meaning.en).filter { it.first != language && it.second.isNotBlank() && !showLatin }
                                    .forEach { (code, text) -> Text("$code · $text", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center) }
                                if (showLatin) Text(term.meaning(language), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                            } else Text(tr("Bosib javobni ko‘ring", "Нажмите, чтобы увидеть ответ", "Tap to see the answer"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                fun answer(knew: Boolean) {
                    if (!practice) store.record(deck.id, term.id, knew, today) else store.markStudied(today)
                    if (knew) knewCount++ else { missedCount++; queue = queue + "|" + term.id }
                    flipped = false
                    if (position + 1 >= queue.split('|').filter { it in byId }.size) phase = "done" else position++
                }
                if (!flipped) Button(onClick = { flipped = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("flash_flip")) {
                    Text(tr("Javobni ko‘rish", "Показать ответ", "Show answer"))
                } else Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { answer(false) }, modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("flash_missed"),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text(tr("Bilmadim", "Не знаю", "Didn’t know")) }
                    Button(onClick = { answer(true) }, modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("flash_knew")) { Text(tr("Bildim", "Знаю", "Knew it")) }
                }
            }
        }
        else -> LazyColumn(modifier.fillMaxSize().testTag("flash_done"), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer) {
                    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Outlined.TaskAlt, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(tr("Sessiya tugadi", "Сессия завершена", "Session complete"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(tr("Bildim: $knewCount · Takrorlandi: $missedCount", "Знаю: $knewCount · Повторено: $missedCount", "Knew: $knewCount · Repeated: $missedCount"), modifier = Modifier.testTag("flash_summary"))
                        if (practice) Text(tr("Erkin mashq jadvalga ta’sir qilmadi", "Свободная тренировка не меняет график", "Free practice did not change the schedule"), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item { StreakBadge(store, today, language) }
            item { Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { refresh++; phase = "intro" }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(tr("Yana", "Ещё", "Again")) }
                Button(onClick = onExit, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(tr("Tayyor", "Готово", "Done")) }
            } }
        }
    }
}
