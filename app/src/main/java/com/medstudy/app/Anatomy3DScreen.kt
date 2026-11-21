package com.medstudy.app

import android.opengl.GLSurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

private val SELECTED = 0xFF2EC4B6.toInt()
private val RIGHT = 0xFF34C759.toInt()
private val WRONG = 0xFFFF453A.toInt()
private val SHOWN = 0xFFFFC300.toInt()

/** The 3D view: draws [scene] and reports taps as a part/pin index (or null for empty space). */
typealias AnatomyViewport = @Composable (mesh: AnatomyMesh, model: AnatomyModel, scene: AnatomyScene,
    onScene: (AnatomyScene) -> Unit, onPick: (Int?) -> Unit, modifier: Modifier) -> Unit

@Composable
internal fun AnatomyModelCard(model: AnatomyModel, language: String, store: AnatomyStore, open: () -> Unit) {
    val count = model.parts.size + model.pins.distinctBy { it.latin }.size
    ActionCard(model.title.text(language),
        localized(language, "3D model · $count tuzilma", "3D-модель · структур: $count", "3D model · $count structures") +
            (store.best(model.id)?.let { localized(language, " · Eng yaxshi: $it%", " · Лучший: $it%", " · Best: $it%") } ?: ""),
        Icons.Outlined.ViewInAr, open)
}

@Composable
internal fun Anatomy3DListScreen(state: HostedListState<AnatomyModel>, language: String, store: AnatomyStore, subjectTitle: (String) -> String,
    modifier: Modifier = Modifier, open: (String) -> Unit) {
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    LazyColumn(modifier.fillMaxSize().testTag("atlas3d_list"), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.large) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Outlined.ViewInAr, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(tr("3D anatomiya", "3D-анатомия", "3D anatomy"), style = MaterialTheme.typography.titleLarge)
                        Text(tr("Modelni aylantiring, kattalashtiring, qismini bosing — nomi uch tilda chiqadi.", "Вращайте и увеличивайте модель, нажмите на часть — появится её название.", "Rotate and zoom the model, tap a part to see its name."), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        if (state.loading && state.items.isEmpty()) item {
            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) { CircularProgressIndicator() }
        }
        if (state.failed && state.items.isEmpty()) item {
            EmptyMessage(tr("Modellar yuklanmadi", "Модели не загрузились", "Models did not load"), tr("Internetni tekshirib, qayta urining.", "Проверьте интернет и повторите.", "Check the connection and retry."))
            TextButton(onClick = state.retry) { Text(tr("Qayta urinish", "Повторить", "Retry")) }
        }
        // Body systems in sections (whole body, musculoskeletal, circulatory…), then other subjects' models.
        val known = anatomyGroups.map { it.first }.toSet()
        anatomyGroups.forEach { (key, title) ->
            val models = state.items.filter { it.group == key }
            if (models.isNotEmpty()) {
                item(key = "group_$key") { Text(title.text(language), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp).testTag("atlas3d_group_$key")) }
                items(models, key = { "model_${it.id}" }) { m -> Box(Modifier.testTag("atlas3d_${m.id}")) { AnatomyModelCard(m, language, store) { open(m.id) } } }
            }
        }
        state.items.filter { it.group !in known }.groupBy { it.subjectUz }.forEach { (subject, models) ->
            item(key = "subject_$subject") { Text(subjectTitle(subject), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp)) }
            items(models, key = { "model_${it.id}" }) { m -> Box(Modifier.testTag("atlas3d_${m.id}")) { AnatomyModelCard(m, language, store) { open(m.id) } } }
        }
    }
}

/** Downloads (once) and shows one model with "Learn" and "Find it" modes. */
@Composable
internal fun Anatomy3DScreen(model: AnatomyModel, language: String, store: AnatomyStore, flashStore: FlashStore, modifier: Modifier = Modifier,
    clock: () -> Long = System::currentTimeMillis, load: (suspend ((Float) -> Unit) -> AnatomyMesh)? = null,
    viewport: AnatomyViewport = { mesh, m, scene, onScene, onPick, mod -> GlViewport(mesh, m, scene, onScene, onPick, mod) }) {
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    val context = LocalContext.current
    val loader = load ?: { progress -> AnatomyFiles.load(context, model, progress = progress) }
    var mesh by remember(model.id) { mutableStateOf<AnatomyMesh?>(null) }
    var progress by remember(model.id) { mutableFloatStateOf(0f) }
    var failed by remember(model.id) { mutableStateOf(false) }
    var attempt by remember(model.id) { mutableIntStateOf(0) }
    LaunchedEffect(model.id, attempt) {
        failed = false
        try { mesh = loader { progress = it } } catch (e: CancellationException) { throw e } catch (_: Exception) { failed = true }
    }
    val loaded = mesh
    if (loaded == null) {
        Column(modifier.fillMaxSize().padding(24.dp).testTag("atlas3d_loading"), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            if (failed) {
                Text(tr("Modelni yuklab bo‘lmadi", "Не удалось загрузить модель", "Could not load the model"), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text(tr("Internetni tekshirib, qayta urining. Bir marta yuklangan model internetsiz ham ochiladi.", "Проверьте интернет и повторите. Загруженная модель открывается и без сети.", "Check the connection and retry. Once downloaded, the model opens offline."), textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Button(onClick = { attempt++ }) { Text(tr("Qayta urinish", "Повторить", "Retry")) }
            } else {
                CircularProgressIndicator(progress = { progress }, modifier = Modifier.size(56.dp))
                Spacer(Modifier.height(12.dp))
                Text(tr("3D model yuklanmoqda… ${(progress * 100).toInt()}%", "Загрузка 3D-модели… ${(progress * 100).toInt()}%", "Loading 3D model… ${(progress * 100).toInt()}%"))
                Text("${"%.1f".format(model.bytes / 1_048_576f)} MB", style = MaterialTheme.typography.bodySmall)
            }
        }
        return
    }
    AnatomyExplorer(model, loaded, language, store, flashStore, modifier, clock, viewport)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AnatomyExplorer(model: AnatomyModel, mesh: AnatomyMesh, language: String, store: AnatomyStore, flashStore: FlashStore,
    modifier: Modifier, clock: () -> Long, viewport: AnatomyViewport) {
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    val partCount = model.parts.size
    val ids = remember(model) { model.parts.map { it.id } + model.pins.map { it.id } }
    val background = MaterialTheme.colorScheme.surfaceVariant.toArgb()
    var scene by remember(model.id) { mutableStateOf(AnatomyScene(yaw = 0f, pitch = 0f)) }
    var finding by rememberSaveable(model.id) { mutableStateOf(false) }
    var selected by rememberSaveable(model.id) { mutableStateOf("") }
    var hiddenText by rememberSaveable(model.id) { mutableStateOf("") }
    var showList by remember { mutableStateOf(false) }
    var listQuery by remember { mutableStateOf("") }
    // Combined models: body systems (layers) the student has switched off.
    var hiddenLayersText by rememberSaveable(model.id) { mutableStateOf("") }
    var showLayers by remember { mutableStateOf(false) }
    val hiddenLayers = hiddenLayersText.split(',').filter { it.isNotBlank() }.toSet()
    val layerHidden = remember(model, hiddenLayersText) { hiddenLayers.flatMap { model.layerIds(it) }.toSet() }
    // Models with pathology parts open in the Normal view; Pathology adds the abnormal findings in red.
    var pathology by rememberSaveable(model.id) { mutableStateOf(false) }
    val pathologyHidden = if (pathology) emptySet() else model.pathologyIds
    // "Find it" round state.
    var seed by rememberSaveable(model.id) { mutableLongStateOf(0L) }
    var step by rememberSaveable(model.id) { mutableIntStateOf(0) }
    var score by rememberSaveable(model.id) { mutableIntStateOf(0) }
    var feedback by remember { mutableStateOf<Pair<String, Boolean>?>(null) }  // picked id, right?
    val round = remember(model, seed, pathology, layerHidden) { findRound(model, seed, pathology, layerHidden) }
    val hidden = hiddenText.split(',').filter { it.isNotBlank() }.toSet()
    fun indexOf(id: String) = ids.indexOf(id)

    val highlight = buildMap {
        if (!finding) { if (selected.isNotEmpty()) model.latinOf(selected)?.let { latin ->
            ids.forEachIndexed { i, id -> if (model.latinOf(id) == latin) put(i, SELECTED) } } }
        else feedback?.let { (picked, right) ->
            if (picked.isNotEmpty()) put(indexOf(picked), if (right) RIGHT else WRONG)
            if (!right) round.getOrNull(step)?.let { target -> ids.forEachIndexed { i, id -> if (model.latinOf(id) == model.latinOf(target)) put(i, SHOWN) } }
        }
    }
    val shown = scene.copy(background = background, highlight = highlight,
        hidden = ((if (finding) emptySet() else hidden) + pathologyHidden + layerHidden).map { indexOf(it) }.filter { it >= 0 }.toSet())

    LaunchedEffect(feedback) {
        val f = feedback ?: return@LaunchedEffect
        delay(if (f.second) 700 else 1600)
        feedback = null
        step++
        if (step >= round.size) {
            store.record(model.id, score * 100 / round.size.coerceAtLeast(1))
            flashStore.markStudied(studyDay(clock()))
        }
    }

    fun onPick(index: Int?) {
        val id = index?.let { ids.getOrNull(it) }
        if (finding) {
            if (feedback != null || step >= round.size) return
            val target = round[step]
            val right = findCorrect(model, target, id)
            if (right) score++
            feedback = (id ?: "") to right
        } else selected = id ?: ""
    }

    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = !finding, onClick = { finding = false; feedback = null }, label = { Text(tr("O‘rganish", "Изучение", "Learn")) },
                leadingIcon = { Icon(Icons.Outlined.School, null, Modifier.size(18.dp)) }, modifier = Modifier.testTag("atlas3d_learn"))
            FilterChip(selected = finding, onClick = { finding = true; seed = clock(); step = 0; score = 0; feedback = null; selected = "" },
                label = { Text(tr("Topib ber", "Найди", "Find it")) }, leadingIcon = { Icon(Icons.Outlined.TouchApp, null, Modifier.size(18.dp)) }, modifier = Modifier.testTag("atlas3d_find"))
            Spacer(Modifier.weight(1f))
            if (model.layers.isNotEmpty()) IconButton(onClick = { showLayers = true }, modifier = Modifier.testTag("atlas3d_layers")) {
                Icon(Icons.Outlined.Layers, tr("Tizimlar", "Системы", "Systems"),
                    tint = if (hiddenLayers.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) }
            if (!finding) IconButton(onClick = { scene = scene.copy(xray = !scene.xray) }, modifier = Modifier.testTag("atlas3d_xray")) {
                Icon(if (scene.xray) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff, tr("Rentgen", "Рентген", "X-ray"),
                    tint = if (scene.xray) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) }
            IconButton(onClick = { scene = AnatomyScene(yaw = 0f, pitch = 0f, xray = scene.xray, showPins = scene.showPins) }, modifier = Modifier.testTag("atlas3d_reset")) {
                Icon(Icons.Outlined.CenterFocusStrong, tr("Ko‘rinishni tiklash", "Сбросить вид", "Reset view")) }
        }
        if (model.hasPathology) SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 6.dp).testTag("atlas3d_mode")) {
            SegmentedButton(selected = !pathology, onClick = { pathology = false; if (selected in model.pathologyIds) selected = ""; seed = clock(); step = 0; score = 0; feedback = null },
                shape = SegmentedButtonDefaults.itemShape(0, 2), modifier = Modifier.testTag("atlas3d_normal")) { Text(tr("Norma", "Норма", "Normal")) }
            SegmentedButton(selected = pathology, onClick = { pathology = true; seed = clock(); step = 0; score = 0; feedback = null },
                shape = SegmentedButtonDefaults.itemShape(1, 2), modifier = Modifier.testTag("atlas3d_pathology")) { Text(tr("Patologiya", "Патология", "Pathology")) }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            viewport(mesh, model, shown, { scene = scene.copy(yaw = it.yaw, pitch = it.pitch, zoom = it.zoom, panX = it.panX, panY = it.panY) },
                { onPick(it) }, Modifier.fillMaxSize())
            if (finding && step < round.size) Surface(Modifier.align(Alignment.TopCenter).padding(10.dp), shape = MaterialTheme.shapes.large, tonalElevation = 3.dp, shadowElevation = 3.dp) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp).testTag("atlas3d_prompt"), horizontalAlignment = Alignment.CenterHorizontally) {
                    val target = round[step]
                    Text(tr("Toping:", "Найдите:", "Find:") + " " + (model.nameOf(target)?.text(language) ?: ""), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                    Text(model.latinOf(target) ?: "", style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.primary)
                    Text("${step + 1} / ${round.size} · " + tr("To‘g‘ri: $score", "Верно: $score", "Correct: $score"), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        Surface(tonalElevation = 2.dp) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    finding && step >= round.size -> {
                        Text(tr("Natija: $score / ${round.size}", "Результат: $score / ${round.size}", "Result: $score / ${round.size}"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.testTag("atlas3d_result"))
                        store.best(model.id)?.let { Text(tr("Eng yaxshi natija: $it%", "Лучший результат: $it%", "Best result: $it%"), style = MaterialTheme.typography.bodyMedium) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { seed = clock(); step = 0; score = 0 }) { Text(tr("Yana bir bor", "Ещё раз", "Play again")) }
                            OutlinedButton(onClick = { finding = false }) { Text(tr("O‘rganishga qaytish", "К изучению", "Back to learning")) }
                        }
                    }
                    finding -> Text(feedback?.let { (_, right) -> if (right) tr("To‘g‘ri!", "Верно!", "Correct!") else tr("Noto‘g‘ri — to‘g‘ri javob sariq rangda", "Неверно — правильный ответ жёлтым", "Not quite — the right answer is in yellow") }
                        ?: tr("Modelni aylantirib, kerakli tuzilmani bosing.", "Поверните модель и нажмите на нужную структуру.", "Rotate the model and tap the structure."),
                        style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("atlas3d_feedback"))
                    selected.isNotEmpty() -> {
                        Text(model.latinOf(selected) ?: "", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, fontStyle = FontStyle.Italic, modifier = Modifier.testTag("atlas3d_latin"))
                        Text(model.nameOf(selected)?.text(language) ?: "", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag("atlas3d_name"))
                        model.parts.find { it.id == selected }?.let { part -> PartTags(part, language) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (indexOf(selected) < partCount) {
                                AssistChip(onClick = { hiddenText = (hidden + selected).joinToString(","); selected = "" }, label = { Text(tr("Yashirish", "Скрыть", "Hide")) },
                                    leadingIcon = { Icon(Icons.Outlined.VisibilityOff, null, Modifier.size(18.dp)) }, modifier = Modifier.testTag("atlas3d_hide"))
                                AssistChip(onClick = { hiddenText = model.parts.map { it.id }.filter { it != selected }.joinToString(",") }, label = { Text(tr("Faqat shu", "Только это", "Only this")) },
                                    leadingIcon = { Icon(Icons.Outlined.FilterCenterFocus, null, Modifier.size(18.dp)) }, modifier = Modifier.testTag("atlas3d_isolate"))
                            }
                            AssistChip(onClick = { showList = true }, label = { Text(tr("Ro‘yxat", "Список", "List")) }, leadingIcon = { Icon(Icons.AutoMirrored.Outlined.List, null, Modifier.size(18.dp)) })
                        }
                    }
                    else -> {
                        Text(tr("Qismni bosing — nomi chiqadi. Bir barmoq bilan aylantiring, ikki barmoq bilan kattalashtiring va suring.",
                            "Нажмите на часть, чтобы увидеть название. Одним пальцем — вращение, двумя — масштаб и сдвиг.",
                            "Tap a part to see its name. One finger rotates; two fingers zoom and move."), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("atlas3d_hint"))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AssistChip(onClick = { showList = true }, label = { Text(tr("Ro‘yxat", "Список", "List")) }, leadingIcon = { Icon(Icons.AutoMirrored.Outlined.List, null, Modifier.size(18.dp)) }, modifier = Modifier.testTag("atlas3d_list_button"))
                            if (hidden.isNotEmpty()) AssistChip(onClick = { hiddenText = "" }, label = { Text(tr("Hammasini ko‘rsatish", "Показать все", "Show all")) },
                                leadingIcon = { Icon(Icons.Outlined.Visibility, null, Modifier.size(18.dp)) }, modifier = Modifier.testTag("atlas3d_show_all"))
                        }
                    }
                }
                if (!finding && hidden.isNotEmpty() && selected.isNotEmpty()) TextButton(onClick = { hiddenText = "" }) { Text(tr("Hammasini ko‘rsatish", "Показать все", "Show all")) }
                Text(model.credit, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    if (showList) AlertDialog(onDismissRequest = { showList = false }, confirmButton = { TextButton(onClick = { showList = false }) { Text(tr("Yopish", "Закрыть", "Close")) } },
        title = { Text(model.title.text(language)) },
        text = {
          Column {
            // Whole-system models have a hundred parts or more, so the list can be searched in any language or Latin.
            if (model.parts.size > 20) OutlinedTextField(listQuery, { listQuery = it }, singleLine = true,
                placeholder = { Text(tr("Qidirish", "Поиск", "Search")) }, leadingIcon = { Icon(Icons.Outlined.Search, null) },
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("atlas3d_search"))
            val q = listQuery.trim().lowercase()
            LazyColumn(Modifier.heightIn(max = 420.dp).testTag("atlas3d_parts")) {
                items(model.targets.filter { pathology || it.first !in model.pathologyIds }.distinctBy { it.second }
                    .filter { (id, latin) -> q.isEmpty() || latin.lowercase().contains(q) ||
                        model.nameOf(id)?.let { n -> listOf(n.uz, n.ru, n.en).any { it.lowercase().contains(q) } } == true }, key = { it.first }) { (id, latin) ->
                    Column(Modifier.fillMaxWidth().clickable {
                        selected = id; hiddenText = (hidden - id).joinToString(",")
                        model.parts.find { it.id == id }?.layer?.let { l -> hiddenLayersText = (hiddenLayers - l).joinToString(",") }
                        showList = false }.padding(vertical = 8.dp).testTag("atlas3d_item_$id")) {
                        Text(latin, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Medium)
                        Text(model.nameOf(id)?.text(language) ?: "", style = MaterialTheme.typography.bodySmall)
                        model.parts.find { it.id == id }?.let { part -> PartTags(part, language) }
                    }
                }
            }
          }
        })

    if (showLayers) AlertDialog(onDismissRequest = { showLayers = false },
        confirmButton = { TextButton(onClick = { showLayers = false }) { Text(tr("Tayyor", "Готово", "Done")) } },
        dismissButton = { TextButton(onClick = { hiddenLayersText = "" }) { Text(tr("Hammasini ko‘rsatish", "Показать все", "Show all")) } },
        title = { Text(tr("Tizimlar", "Системы", "Systems")) },
        text = {
            LazyColumn(Modifier.heightIn(max = 440.dp).testTag("atlas3d_layer_list")) {
                items(model.layers, key = { it.id }) { layer ->
                    val on = layer.id !in hiddenLayers
                    fun toggle() { hiddenLayersText = (if (on) hiddenLayers + layer.id else hiddenLayers - layer.id).joinToString(",")
                        if (on && model.parts.find { it.id == selected }?.layer == layer.id) selected = "" }
                    Row(Modifier.fillMaxWidth().clickable { toggle() }.padding(vertical = 2.dp).testTag("atlas3d_layer_${layer.id}"),
                        verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = on, onCheckedChange = { toggle() })
                        Text(layer.name.text(language), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        // "Only": show this system alone.
                        TextButton(onClick = { hiddenLayersText = model.layers.map { it.id }.filter { it != layer.id }.joinToString(",") }) {
                            Text(tr("Faqat", "Только", "Only")) }
                    }
                }
            }
        })
}

/** Small labels under a part's name: drawn as a scheme, and/or a pathology finding. */
@Composable
private fun PartTags(part: AnatomyPart, language: String) {
    if (!part.schematic && !part.pathology) return
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 2.dp)) {
        if (part.pathology) Text(localized(language, "Patologiya", "Патология", "Pathology"), style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFB3261E), modifier = Modifier.background(Color(0x1FB3261E), RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 2.dp).testTag("atlas3d_tag_pathology"))
        if (part.schematic) Text(localized(language, "Sxema", "Схема", "Schematic"), style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(50))
                .padding(horizontal = 8.dp, vertical = 2.dp).testTag("atlas3d_tag_schematic"))
    }
}

/** The real OpenGL view, with one-finger rotation, pinch zoom, two-finger pan and tap picking. */
@Composable
private fun GlViewport(mesh: AnatomyMesh, model: AnatomyModel, scene: AnatomyScene, onScene: (AnatomyScene) -> Unit, onPick: (Int?) -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val renderer = remember(mesh) { AnatomyRenderer(mesh, model.parts.map { it.color }.toIntArray(), model.pins.map { floatArrayOf(it.x, it.y, it.z) },
        model.parts.map { it.material }) }
    val view = remember(mesh) {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(2)
            setEGLConfigChooser(AnatomyConfigChooser())
            preserveEGLContextOnPause = true
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, view) {
        val observer = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_PAUSE) view.onPause() else if (e == Lifecycle.Event.ON_RESUME) view.onResume() }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    SideEffect { renderer.scene = scene; view.requestRender() }
    val current by rememberUpdatedState(scene)
    val pick by rememberUpdatedState(onPick)
    val update by rememberUpdatedState(onScene)
    Box(modifier) {
        AndroidView({ view }, Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { p -> renderer.requestPick(p.x.toInt(), p.y.toInt()) { pick(it) }; view.requestRender() } }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        val s = current
                        if (pressed.size == 1) {
                            val d = pressed[0].positionChange()
                            if (d != Offset.Zero) update(s.copy(yaw = s.yaw + d.x * 0.35f, pitch = (s.pitch + d.y * 0.35f).coerceIn(-89f, 89f)))
                        } else if (pressed.size >= 2) {
                            val zoom = event.calculateZoom(); val pan = event.calculatePan()
                            val k = 2.4f / (size.height * s.zoom)
                            update(s.copy(zoom = (s.zoom * zoom).coerceIn(0.5f, 25f), panX = s.panX + pan.x * k, panY = s.panY - pan.y * k))
                        }
                        if (pressed.size > 1 || pressed.any { it.positionChange().getDistance() > 0.5f }) event.changes.forEach { if (it.positionChange() != Offset.Zero) it.consume() }
                    } while (event.changes.any { it.pressed })
                }
            })
    }
}
