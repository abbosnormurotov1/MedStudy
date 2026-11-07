package com.medstudy.app

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/** A word run being selected on one page (start may be after end while dragging backwards). */
private data class Selection(val page: Int, val anchor: Int, val focus: Int) {
    val start get() = minOf(anchor, focus)
    val end get() = maxOf(anchor, focus)
}

/** The panel at the bottom of the reader. */
private sealed interface Panel {
    data class Lookup(val page: Int, val word: Int) : Panel
    data class Mark(val id: String) : Panel
}

/**
 * Always-fullscreen reader: exit, page number (tap to jump), search, highlights and download in one bar;
 * pinch to zoom. With the PDF's text layer, a tap on a word opens its dictionary entry, a long press
 * starts a highlight (drag to extend), and highlights can carry notes.
 */
@Composable
internal fun PdfLessonViewer(path: String, language: String, progress: MediaProgressStore, marksStore: PdfMarkStore,
    engine: LessonPdfEngine, textLayer: suspend (String) -> List<PdfTextPage>?, dictionary: suspend () -> List<OnlineTerm>,
    clock: () -> Long, close: () -> Unit, reachedEnd: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val list = rememberLazyListState(progress.page(path), progress.pdfOffset(path))
    val horizontal = rememberScrollState()
    var zoom by rememberSaveable(path) { mutableFloatStateOf(1f) }
    var jump by remember { mutableStateOf(false) }
    var pageInput by remember { mutableStateOf("") }
    var file by remember(path) { mutableStateOf<File?>(null) }
    var count by remember(path) { mutableIntStateOf(0) }
    var failed by remember(path) { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    var text by remember(path) { mutableStateOf<List<PdfTextPage>?>(null) }
    var textMissing by remember(path) { mutableStateOf(false) }
    var terms by remember { mutableStateOf<List<OnlineTerm>?>(null) }
    var marks by remember(path) { mutableStateOf(marksStore.marks(path)) }
    var selection by remember(path) { mutableStateOf<Selection?>(null) }
    var panel by remember(path) { mutableStateOf<Panel?>(null) }
    var noteFor by remember { mutableStateOf<PdfMark?>(null) }
    var showMarks by remember { mutableStateOf(false) }
    var searching by rememberSaveable(path) { mutableStateOf(false) }
    var query by rememberSaveable(path) { mutableStateOf("") }
    var hitIndex by remember(path) { mutableIntStateOf(0) }
    val hits = remember(text, query) { text?.let { searchPdf(it, query) }.orEmpty() }
    val atEnd by rememberUpdatedState(reachedEnd)
    val dictLanguage = DictionaryLanguage.from(language)
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)

    LaunchedEffect(path, retry) {
        failed = false
        try {
            val result = withContext(Dispatchers.IO) { val f = LessonFiles.pdfFile(context, path); f to engine.pageCount(f) }
            check(result.second > 0)
            count = result.second; file = result.first
            list.scrollToItem(progress.page(path).coerceIn(0, count - 1), progress.pdfOffset(path))
        } catch (e: CancellationException) { throw e } catch (_: Exception) { failed = true }
    }
    LaunchedEffect(path, retry) {
        if (text != null) return@LaunchedEffect
        textMissing = false
        try { text = textLayer(path); textMissing = text == null } catch (e: CancellationException) { throw e } catch (_: Exception) { textMissing = true }
    }
    LaunchedEffect(panel) {
        if (panel is Panel.Lookup && terms == null) try { terms = dictionary() } catch (e: CancellationException) { throw e } catch (_: Exception) { terms = emptyList() }
    }
    LaunchedEffect(file) {
        if (file != null) snapshotFlow { list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset }.collect { (page, offset) ->
            progress.savePdfPosition(path, page, offset)
        }
    }
    LaunchedEffect(file, count) {
        if (file != null) snapshotFlow { list.layoutInfo.visibleItemsInfo.lastOrNull()?.index }.collect { if (it == count - 1) atEnd() }
    }
    var pagePixels by remember { mutableIntStateOf(0) }
    /** Scrolls to [page]; with [at] (0..1 down the page) the spot lands a little below the top of the view. */
    fun goTo(page: Int, at: Float = 0f) {
        val ratio = text?.getOrNull(page)?.ratio ?: (1f / 1.4142f)
        val offset = (at * pagePixels / ratio - pagePixels * 0.15f).roundToInt().coerceAtLeast(0)
        scope.launch { list.scrollToItem(page.coerceIn(0, (count - 1).coerceAtLeast(0)), if (at > 0f) offset else 0) }
    }
    fun goToHit(i: Int) { hits.getOrNull(i)?.let { h -> goTo(h.first, text?.getOrNull(h.first)?.words?.getOrNull(h.second)?.top ?: 0f) } }
    fun saveMark(mark: PdfMark) { marks = marksStore.upsert(path, mark) }
    fun highlight(colour: Int, withNote: Boolean) {
        val s = selection ?: return
        // A new highlight absorbs the ones it overlaps on the same page.
        val overlapping = marks.filter { it.page == s.page && it.start <= s.end && it.end >= s.start }
        overlapping.forEach { marks = marksStore.delete(path, it.id) }
        val mark = PdfMark("m${clock()}", s.page, minOf(s.start, overlapping.minOfOrNull { it.start } ?: s.start),
            maxOf(s.end, overlapping.maxOfOrNull { it.end } ?: s.end), colour, overlapping.joinToString("\n") { it.note }.trim(), clock())
        saveMark(mark); selection = null
        if (withNote) noteFor = mark
    }
    val visiblePage by remember { derivedStateOf { list.firstVisibleItemIndex + 1 } }

    Dialog(onDismissRequest = { if (selection != null) selection = null else if (panel != null) panel = null else close() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val view = androidx.compose.ui.platform.LocalView.current
        DisposableEffect(view) {
            val window = (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
            window?.let { immersive(it) }
            val controller = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, it.decorView) }
            controller?.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            onDispose { controller?.show(androidx.core.view.WindowInsetsCompat.Type.systemBars()) }
        }
        Surface(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars).testTag("pdf_fullscreen")) {
            Column(Modifier.fillMaxSize()) {
                // The reader bar stays dark in either app theme, framing the white pages.
                Surface(color = ReaderBar, contentColor = Color.White, modifier = Modifier.testTag("pdf_toolbar")) {
                    Column {
                        Box(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp)) {
                            IconButton(onClick = close, modifier = Modifier.align(Alignment.CenterStart)) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, tr("Chiqish", "Выйти", "Exit")) }
                            TextButton(onClick = { pageInput = visiblePage.toString(); jump = true }, enabled = count > 0,
                                colors = ButtonDefaults.textButtonColors(contentColor = ReaderAccent, disabledContentColor = ReaderAccent.copy(alpha = .6f)),
                                modifier = Modifier.align(Alignment.Center).testTag("pdf_page_counter")) {
                                Text(if (count > 0) "$visiblePage / $count" else "PDF", style = MaterialTheme.typography.titleLarge)
                            }
                            Row(Modifier.align(Alignment.CenterEnd)) {
                                if (text != null) {
                                    IconButton(onClick = { searching = !searching; if (!searching) query = "" }, modifier = Modifier.testTag("pdf_search")) {
                                        Icon(Icons.Outlined.Search, tr("PDF ichida qidirish", "Поиск в PDF", "Search in PDF"), tint = if (searching) ReaderAccent else Color.White) }
                                    IconButton(onClick = { showMarks = true }, modifier = Modifier.testTag("pdf_marks")) {
                                        BadgedBox(badge = { if (marks.isNotEmpty()) Badge { Text("${marks.size}") } }) {
                                            Icon(Icons.Outlined.BookmarkBorder, tr("Belgilar va izohlar", "Выделения и заметки", "Highlights and notes")) } }
                                }
                                PdfDownloadAction(path, language)
                            }
                        }
                        if (searching) Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(query, { query = it; hitIndex = 0 }, Modifier.weight(1f).testTag("pdf_search_field"), singleLine = true,
                                placeholder = { Text(tr("So‘z yoki ibora", "Слово или фраза", "Word or phrase"), color = Color.White.copy(alpha = .6f)) },
                                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = ReaderAccent,
                                    focusedBorderColor = ReaderAccent, unfocusedBorderColor = Color.White.copy(alpha = .4f)),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { goToHit(hitIndex) }))
                            Text(if (hits.isEmpty()) (if (query.isBlank()) "" else "0") else "${hitIndex + 1}/${hits.size}",
                                Modifier.padding(horizontal = 8.dp).testTag("pdf_search_count"), color = ReaderAccent)
                            IconButton(onClick = { hitIndex = (hitIndex - 1 + hits.size) % hits.size; goToHit(hitIndex) }, enabled = hits.isNotEmpty()) {
                                Icon(Icons.Outlined.KeyboardArrowUp, tr("Oldingisi", "Предыдущее", "Previous"), tint = Color.White) }
                            IconButton(onClick = { hitIndex = (hitIndex + 1) % hits.size; goToHit(hitIndex) }, enabled = hits.isNotEmpty(), modifier = Modifier.testTag("pdf_search_next")) {
                                Icon(Icons.Outlined.KeyboardArrowDown, tr("Keyingisi", "Следующее", "Next"), tint = Color.White) }
                        }
                    }
                }
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().background(Color(0xFFE4E9E7))) {
                    val pageWidth = maxWidth * zoom
                    val pixels = with(LocalDensity.current) { maxWidth.toPx().roundToInt().coerceIn(800, 1440) }
                    val widthPixels = with(LocalDensity.current) { pageWidth.toPx().roundToInt() }
                    SideEffect { pagePixels = widthPixels }
                    when {
                        failed -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(tr("PDFni ochib bo‘lmadi", "Не удалось открыть PDF", "Could not open PDF"))
                            TextButton(onClick = { retry++ }) { Text(tr("Qayta urinish", "Повторить", "Retry")) }
                        }
                        file == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                        else -> Box(Modifier.fillMaxSize()
                            .semantics { stateDescription = "${(zoom * 100).roundToInt()}%" }.testTag("pdf_zoom")
                            .pointerInput(Unit) {
                                // Two fingers zoom around their midpoint; one finger keeps scrolling the pages.
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                    do {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        if (event.changes.count { it.pressed } >= 2) {
                                            val next = (zoom * event.calculateZoom()).coerceIn(1f, 4f)
                                            if (next != zoom) {
                                                val factor = next / zoom
                                                val centre = event.calculateCentroid()
                                                zoom = next
                                                horizontal.dispatchRawDelta((horizontal.value + centre.x) * (factor - 1f))
                                                list.dispatchRawDelta((list.firstVisibleItemScrollOffset + centre.y) * (factor - 1f))
                                            }
                                            event.changes.forEach { it.consume() }
                                        }
                                    } while (event.changes.any { it.pressed })
                                }
                            }
                            .horizontalScroll(horizontal)) {
                            LazyColumn(state = list, modifier = Modifier.width(pageWidth).fillMaxHeight().testTag("pdf_continuous_list"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                items(count, key = { it }) { index ->
                                    val pageText = text?.getOrNull(index)
                                    val overlays = buildList {
                                        marks.filter { it.page == index }.forEach { m -> add(Triple(m.start, m.end, Color(m.color).copy(alpha = .42f))) }
                                        hits.forEachIndexed { i, h -> if (h.first == index) add(Triple(h.second, h.third, if (i == hitIndex) Color(0xFFFF9800).copy(alpha = .55f) else Color(0xFFFFC107).copy(alpha = .3f))) }
                                        selection?.takeIf { it.page == index }?.let { add(Triple(it.start, it.end, ReaderAccent.copy(alpha = .45f))) }
                                        (panel as? Panel.Lookup)?.takeIf { it.page == index }?.let { add(Triple(it.word, it.word, ReaderAccent.copy(alpha = .35f))) }
                                    }
                                    PdfPage(file!!, index, pixels, pageWidth, language, engine, pageText, overlays,
                                        doubleTap = { zoom = if (zoom < 1.5f) 2f else 1f },
                                        tapWord = { word ->
                                            selection = null
                                            val mark = marks.firstOrNull { word != null && it.covers(index, word) }
                                            panel = when { mark != null -> Panel.Mark(mark.id); word != null -> Panel.Lookup(index, word); else -> null }
                                        },
                                        select = { anchor, focus -> panel = null; selection = Selection(index, anchor, focus) })
                                }
                            }
                        }
                    }
                    if (textMissing && file != null) Text(tr("Belgilash va lug‘at uchun internetga ulaning", "Для выделения и словаря подключитесь к интернету", "Connect to the internet for highlights and the dictionary"),
                        Modifier.align(Alignment.BottomCenter).padding(12.dp).background(ReaderBar.copy(alpha = .85f), MaterialTheme.shapes.small).padding(horizontal = 12.dp, vertical = 6.dp),
                        color = Color.White, style = MaterialTheme.typography.labelMedium)
                }
                // Bottom panels: selection actions, a dictionary entry or a highlight with its note.
                selection?.let { s ->
                    val selected = text?.getOrNull(s.page)?.let { pageText(it, s.start, s.end) }.orEmpty()
                    ReaderPanel(Modifier.testTag("pdf_selection")) {
                        Text("“$selected”", maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            markColours.forEachIndexed { i, c ->
                                Box(Modifier.size(34.dp).clip(CircleShape).background(Color(c)).border(1.dp, Color.Black.copy(alpha = .15f), CircleShape)
                                    .clickable { highlight(c, withNote = false) }.testTag("pdf_colour_$i"))
                            }
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = { highlight(markColours[0], withNote = true) }, modifier = Modifier.testTag("pdf_note")) { Icon(Icons.AutoMirrored.Outlined.StickyNote2, tr("Izoh yozish", "Заметка", "Add note")) }
                            IconButton(onClick = { clipboard.setText(AnnotatedString(selected)); selection = null }) { Icon(Icons.Outlined.ContentCopy, tr("Nusxa olish", "Копировать", "Copy")) }
                            IconButton(onClick = { selection = null }) { Icon(Icons.Outlined.Close, tr("Bekor qilish", "Отмена", "Cancel")) }
                        }
                    }
                }
                when (val p = panel) {
                    is Panel.Lookup -> {
                        val page = text?.getOrNull(p.page)
                        val word = page?.words?.getOrNull(p.word)?.let { cleanWord(it.text) }.orEmpty()
                        val found = remember(terms, p) { terms?.let { t -> page?.let { lookupWord(t, it, p.word, dictLanguage) } } }
                        ReaderPanel(Modifier.testTag("pdf_lookup")) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Translate, null, tint = MaterialTheme.colorScheme.primary)
                                Text(word, Modifier.weight(1f).padding(start = 8.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                IconButton(onClick = { panel = null }) { Icon(Icons.Outlined.Close, tr("Yopish", "Закрыть", "Close")) }
                            }
                            when {
                                found == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                                found.isEmpty() -> Text(tr("Lug‘atda topilmadi. Belgilash uchun so‘zni bosib turing.", "В словаре не найдено. Чтобы выделить, нажмите и удерживайте слово.", "Not in the dictionary. Press and hold a word to highlight."),
                                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("pdf_lookup_empty"))
                                else -> Column(Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    found.forEach { t ->
                                        Column(Modifier.testTag("pdf_term")) {
                                            Text(t.latin, fontStyle = FontStyle.Italic, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                                            Text(t.translation(dictLanguage).ifBlank { t.uzbek }, style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    is Panel.Mark -> marks.find { it.id == p.id }?.let { m ->
                        val excerpt = text?.getOrNull(m.page)?.let { pageText(it, m.start, m.end) }.orEmpty()
                        ReaderPanel(Modifier.testTag("pdf_mark_panel")) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(14.dp).clip(CircleShape).background(Color(m.color)))
                                Text(tr("${m.page + 1}-bet", "Стр. ${m.page + 1}", "Page ${m.page + 1}"), Modifier.weight(1f).padding(start = 8.dp), style = MaterialTheme.typography.labelLarge)
                                IconButton(onClick = { noteFor = m }, modifier = Modifier.testTag("pdf_edit_note")) { Icon(Icons.AutoMirrored.Outlined.StickyNote2, tr("Izoh", "Заметка", "Note")) }
                                IconButton(onClick = { marks = marksStore.delete(path, m.id); panel = null }, modifier = Modifier.testTag("pdf_delete_mark")) { Icon(Icons.Outlined.Delete, tr("O‘chirish", "Удалить", "Delete")) }
                                IconButton(onClick = { panel = null }) { Icon(Icons.Outlined.Close, tr("Yopish", "Закрыть", "Close")) }
                            }
                            Text("“$excerpt”", maxLines = 3, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                            if (m.note.isNotBlank()) Text(m.note, style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic, modifier = Modifier.testTag("pdf_mark_note"))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                markColours.forEach { c -> Box(Modifier.size(26.dp).clip(CircleShape).background(Color(c)).clickable { saveMark(m.copy(color = c)) }) }
                            }
                        }
                    }
                    null -> {}
                }
            }
            if (jump) AlertDialog(onDismissRequest = { jump = false }, title = { Text(tr("Bet raqami", "Номер страницы", "Page number")) },
                text = { OutlinedTextField(pageInput, { pageInput = it.filter(Char::isDigit).take(6) }, label = { Text("1–$count") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)) },
                confirmButton = { TextButton(enabled = (pageInput.toIntOrNull() ?: 0) in 1..count, onClick = { val target = pageInput.toInt() - 1; jump = false; goTo(target) }) { Text(tr("Ochish", "Открыть", "Open")) } },
                dismissButton = { TextButton(onClick = { jump = false }) { Text(tr("Bekor qilish", "Отмена", "Cancel")) } })
            noteFor?.let { m ->
                var draft by remember(m.id) { mutableStateOf(m.note) }
                AlertDialog(onDismissRequest = { noteFor = null }, title = { Text(tr("Izoh", "Заметка", "Note")) },
                    text = { OutlinedTextField(draft, { draft = it.take(2000) }, Modifier.fillMaxWidth().heightIn(min = 120.dp).testTag("pdf_note_field"),
                        placeholder = { Text(tr("O‘z fikringizni yozing…", "Ваша заметка…", "Your note…")) }) },
                    confirmButton = { TextButton(onClick = { saveMark(m.copy(note = draft.trim())); noteFor = null; panel = Panel.Mark(m.id) }, modifier = Modifier.testTag("pdf_note_save")) { Text(tr("Saqlash", "Сохранить", "Save")) } },
                    dismissButton = { TextButton(onClick = { noteFor = null }) { Text(tr("Bekor qilish", "Отмена", "Cancel")) } })
            }
            if (showMarks) AlertDialog(onDismissRequest = { showMarks = false },
                confirmButton = { TextButton(onClick = { showMarks = false }) { Text(tr("Yopish", "Закрыть", "Close")) } },
                title = { Text(tr("Belgilar va izohlar", "Выделения и заметки", "Highlights and notes")) },
                text = {
                    if (marks.isEmpty()) Text(tr("Hali belgi yo‘q. Matnni belgilash uchun so‘zni bosib turing va barmog‘ingizni suring.",
                        "Выделений пока нет. Нажмите и удерживайте слово, затем проведите пальцем.",
                        "No highlights yet. Press and hold a word, then drag to select."), modifier = Modifier.testTag("pdf_marks_empty"))
                    else LazyColumn(Modifier.heightIn(max = 440.dp).testTag("pdf_marks_list"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(marks, key = { it.id }) { m ->
                            Row(Modifier.fillMaxWidth().clickable { showMarks = false; goTo(m.page, text?.getOrNull(m.page)?.words?.getOrNull(m.start)?.top ?: 0f); panel = Panel.Mark(m.id) }.padding(vertical = 4.dp).testTag("pdf_mark_${m.id}"),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(Modifier.padding(top = 4.dp).size(12.dp).clip(CircleShape).background(Color(m.color)))
                                Column(Modifier.weight(1f)) {
                                    Text(tr("${m.page + 1}-bet", "Стр. ${m.page + 1}", "Page ${m.page + 1}"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    Text(text?.getOrNull(m.page)?.let { pageText(it, m.start, m.end) }.orEmpty(), maxLines = 3, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                                    if (m.note.isNotBlank()) Text(m.note, maxLines = 3, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic)
                                }
                            }
                        }
                    }
                })
        }
    }
}

@Composable
private fun ReaderPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(tonalElevation = 3.dp, shadowElevation = 8.dp, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

/**
 * One lazily rendered page. With a text layer it reports taps on words and long-press-and-drag
 * selections (as word indexes), and draws highlight, search and selection overlays on the words.
 */
@Composable
private fun PdfPage(file: File, index: Int, pixels: Int, pageWidth: androidx.compose.ui.unit.Dp, language: String, engine: LessonPdfEngine,
    text: PdfTextPage?, overlays: List<Triple<Int, Int, Color>>, doubleTap: () -> Unit, tapWord: (Int?) -> Unit, select: (Int, Int) -> Unit) {
    var bitmap by remember(file, index, pixels) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(file, index, pixels) { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(file, index, pixels, retry) {
        failed = false
        try { bitmap = withContext(Dispatchers.IO) { pdfPageRenderMutex.withLock { kotlinx.coroutines.currentCoroutineContext().ensureActive(); engine.renderPage(file, index, pixels) } } }
        catch (e: CancellationException) { throw e } catch (_: Exception) { failed = true }
    }
    val image = bitmap
    val ratio = image?.let { it.width.toFloat() / it.height } ?: text?.ratio ?: (1f / 1.4142f)
    val words by rememberUpdatedState(text)
    val onTap by rememberUpdatedState(tapWord)
    val onSelect by rememberUpdatedState(select)
    val onDouble by rememberUpdatedState(doubleTap)
    Box(Modifier.width(pageWidth).aspectRatio(ratio).background(Color.White).testTag("pdf_page_$index")) {
        if (image != null) Image(image.asImageBitmap(), localized(language, "PDF: ${index + 1}-bet", "PDF: страница ${index + 1}", "PDF: page ${index + 1}"), modifier = Modifier.fillMaxSize())
        else if (failed) TextButton(onClick = { retry++ }, modifier = Modifier.align(Alignment.Center)) { Text(localized(language, "Qayta urinish", "Повторить", "Retry")) }
        else CircularProgressIndicator(Modifier.align(Alignment.Center))
        if (text != null && overlays.isNotEmpty()) Canvas(Modifier.fillMaxSize()) {
            overlays.forEach { (start, end, colour) ->
                for (i in start..end) text.words.getOrNull(i)?.let { w ->
                    drawRect(colour, Offset(w.left * size.width, w.top * size.height), Size((w.right - w.left) * size.width, (w.bottom - w.top) * size.height))
                }
            }
        }
        Box(Modifier.fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { onDouble() }, onTap = { p ->
                    val page = words ?: return@detectTapGestures
                    onTap(wordAt(page, p.x / size.width, p.y / size.height))
                })
            }
            .pointerInput(Unit) {
                var anchor = -1
                detectDragGesturesAfterLongPress(
                    onDragStart = { p -> val page = words ?: return@detectDragGesturesAfterLongPress
                        wordAt(page, p.x / size.width, p.y / size.height)?.let { anchor = it; onSelect(it, it) } },
                    onDrag = { change, _ -> val page = words ?: return@detectDragGesturesAfterLongPress
                        change.consume()
                        if (anchor >= 0) wordAt(page, change.position.x / size.width, change.position.y / size.height)?.let { onSelect(anchor, it) } },
                    onDragEnd = { anchor = -1 }, onDragCancel = { anchor = -1 })
            })
    }
}
