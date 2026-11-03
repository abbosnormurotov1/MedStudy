package com.medstudy.app

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.NavigateBefore
import androidx.compose.material.icons.automirrored.outlined.NavigateNext
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.medstudy.app.data.ResourceItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

@Composable
fun MediaLessonScreen(resource: ResourceItem, language: String, accountId: String?, completed: Boolean,
    modifier: Modifier = Modifier, pdfEngine: LessonPdfEngine = AndroidLessonPdfEngine, finish: () -> Unit) {
    val context = LocalContext.current
    val progress = remember(accountId) { MediaProgressStore(context, accountId) }
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    val title = tr(resource.titleUz, resource.titleRu, resource.titleEn).ifBlank { resource.titleUz }
    val description = tr(resource.contentUz, resource.contentRu, resource.contentEn).ifBlank { resource.contentUz }
    // The catalog lesson stays the same; its file follows the interface language.
    val file = lessonPath(resource.assetPath, language)
    if (lessonFileSpecs.none { it.path == file }) {
        Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(tr("Manba hozir mavjud emas. Keyinroq qayta urinib ko‘ring.", "Материал сейчас недоступен. Повторите позже.", "This resource is unavailable. Please try again later."))
        }
        return
    }
    val work = rememberLessonWork()
    val downloaded = LessonDownloads.available(context, file) != null
    var viewing by rememberSaveable(resource.assetPath) { mutableStateOf(downloaded) }
    val videoUri = remember(file, downloaded) {
        LessonDownloads.available(context, file)?.let { android.net.Uri.fromFile(it).toString() }
            ?: if (BuildConfig.MEDIA_BASE_URL.isNotBlank()) lessonUrl(file) else ""
    }
    var showDetails by rememberSaveable(resource.assetPath) { mutableStateOf(false) }
    Column(modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            IconButton(onClick = { showDetails = !showDetails }) { Icon(if(showDetails) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, tr("Dars ma’lumotlari va yuklab olish", "Сведения об уроке и загрузка", "Lesson details and download")) }
        }
        AnimatedVisibility(!viewing || showDetails) {
            Column(Modifier.heightIn(max = 160.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LessonDownloadControls(file, language, work, downloaded)
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (!viewing) Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(tr("Onlayn ko‘ring yoki internetsiz foydalanish uchun yuklab oling.", "Смотрите онлайн или скачайте для доступа без интернета.", "View online or download for offline access."))
                Button(onClick = { viewing = true }, enabled = downloaded || BuildConfig.MEDIA_BASE_URL.isNotBlank()) { Text(if (downloaded) tr("Ochish", "Открыть", "Open") else tr("Onlayn ko‘rish", "Смотреть онлайн", "View online")) }
                if (!downloaded && BuildConfig.MEDIA_BASE_URL.isBlank()) Text(tr("Manba hozir mavjud emas. Keyinroq qayta urinib ko‘ring.", "Материал сейчас недоступен. Повторите позже.", "This resource is unavailable. Please try again later."))
            } else when (resource.materialType) {
                "PDF" -> PdfLessonViewer(file, language, progress, pdfEngine)
                "VIDEO" -> VideoLessonViewer(file, videoUri, language, progress)
                else -> Text(tr("Fayl turi qo‘llab-quvvatlanmaydi", "Тип файла не поддерживается", "Unsupported file type"))
            }
        }
        Button(onClick = finish, enabled = !completed, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
            Text(if (completed) tr("O‘zlashtirilgan", "Завершено", "Completed")
                else if (resource.materialType == "VIDEO") tr("Ko‘rib bo‘ldim", "Просмотрено", "Mark as watched")
                else tr("O‘qib bo‘ldim", "Прочитано", "Mark as read"))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PdfLessonViewer(path: String, language: String, progress: MediaProgressStore, engine: LessonPdfEngine) {
    var fullscreen by rememberSaveable(path) { mutableStateOf(true) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val list = androidx.compose.foundation.lazy.rememberLazyListState(progress.page(path), progress.pdfOffset(path))
    var night by rememberSaveable(path) { mutableStateOf(false) }
    var zoom by rememberSaveable(path) { mutableFloatStateOf(1f) }
    var jump by remember { mutableStateOf(false) }
    var pageInput by remember { mutableStateOf("") }
    var file by remember(path) { mutableStateOf<File?>(null) }
    var count by remember(path) { mutableIntStateOf(0) }
    var failed by remember(path) { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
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
    LaunchedEffect(file) {
        if (file != null) snapshotFlow { list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset }.collect { (page, offset) ->
            progress.savePdfPosition(path, page, offset)
        }
    }
    val visiblePage by remember { derivedStateOf { list.firstVisibleItemIndex + 1 } }
    val reader: @Composable () -> Unit = {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FlowRow(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(0.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconButton(onClick = { fullscreen = !fullscreen }) { Icon(if (fullscreen) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen, tr("To'liq ekran", "Полный экран", "Fullscreen")) }
            Text(if (count > 0) "$visiblePage / $count" else "PDF", Modifier.padding(vertical = 14.dp).testTag("pdf_page_counter"), style = MaterialTheme.typography.labelLarge)
            TextButton(onClick = { pageInput = (list.firstVisibleItemIndex + 1).toString(); jump = true }, enabled = count > 0) { Text(tr("Betga o'tish", "Перейти к странице", "Go to page")) }
            FilterChip(night, onClick = { night = !night }, label = { Text(tr("Tungi rejim", "Ночной режим", "Night mode")) })
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            IconButton(onClick = { zoom = (zoom - .5f).coerceAtLeast(1f) }, enabled = zoom > 1f) { Icon(Icons.Outlined.Remove, tr("Kichraytirish", "Уменьшить", "Zoom out")) }
            Text("${(zoom * 100).roundToInt()}%", Modifier.widthIn(min = 52.dp))
            IconButton(onClick = { zoom = (zoom + .5f).coerceAtMost(3f) }, enabled = zoom < 3f) { Icon(Icons.Outlined.Add, tr("Kattalashtirish", "Увеличить", "Zoom in")) }
        }
        if (jump) AlertDialog(onDismissRequest = { jump = false }, title = { Text(tr("Bet raqami", "Номер страницы", "Page number")) },
            text = { OutlinedTextField(pageInput, { pageInput = it.filter(Char::isDigit).take(6) }, label = { Text("1–$count") }, singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)) },
            confirmButton = { TextButton(enabled = (pageInput.toIntOrNull() ?: 0) in 1..count, onClick = { val target = pageInput.toInt() - 1; jump = false; scope.launch { list.scrollToItem(target) } }) { Text(tr("Ochish", "Открыть", "Open")) } },
            dismissButton = { TextButton(onClick = { jump = false }) { Text(tr("Bekor qilish", "Отмена", "Cancel")) } })
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().background(if (night) Color(0xFF161818) else Color(0xFFE4E9E7))) {
            val pageWidth = maxWidth * zoom
            val pixels = with(LocalDensity.current) { maxWidth.toPx().roundToInt().coerceIn(800, 1440) }
            when {
                failed -> Column(Modifier.align(Alignment.Center)) {
                    Text(tr("PDFni ochib bo‘lmadi", "Не удалось открыть PDF", "Could not open PDF"))
                    TextButton(onClick = { retry++ }) { Text(tr("Qayta urinish", "Повторить", "Retry")) }
                }
                file == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                else -> Box(Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
                    androidx.compose.foundation.lazy.LazyColumn(state = list, modifier = Modifier.width(pageWidth).fillMaxHeight().testTag("pdf_continuous_list"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(count, key = { it }) { index ->
                            ContinuousPdfPage(file!!, index, pixels, pageWidth, night, language, engine) { zoom = if (zoom < 1.5f) 2f else 1f }
                        }
                    }
                }
            }
        }
    }
    }
    if (fullscreen) Dialog(onDismissRequest = { fullscreen = false }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val view = androidx.compose.ui.platform.LocalView.current
        DisposableEffect(view) {
            val window = (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
            window?.let { immersive(it) }
            val controller = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, it.decorView) }
            controller?.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            onDispose { controller?.show(androidx.core.view.WindowInsetsCompat.Type.systemBars()) }
        }
        // Bars are hidden, so only insets of bars swiped in transiently apply; no gap is kept for the cutout.
        Surface(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars).testTag("pdf_fullscreen")) { reader() }
    } else reader()

}

private val pdfPageRenderMutex = kotlinx.coroutines.sync.Mutex()

/** Lazy page tiles retain the PDF's original page content and proportions; only nearby pages render. */
@Composable
private fun ContinuousPdfPage(file: File, index: Int, pixels: Int, pageWidth: androidx.compose.ui.unit.Dp, night: Boolean,
    language: String, engine: LessonPdfEngine, doubleTap: () -> Unit) {
    var bitmap by remember(file, index, pixels) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(file, index, pixels) { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(file, index, pixels, retry) {
        failed = false
        try { bitmap = withContext(Dispatchers.IO) { pdfPageRenderMutex.withLock { kotlinx.coroutines.currentCoroutineContext().ensureActive(); engine.renderPage(file, index, pixels) } } }
        catch (e: CancellationException) { throw e } catch (_: Exception) { failed = true }
    }
    val image = bitmap
    val ratio = image?.let { it.width.toFloat() / it.height } ?: (1f / 1.4142f)
    Box(Modifier.width(pageWidth).aspectRatio(ratio).background(if (night) Color.Black else Color.White)) {
        if (image != null) Image(image.asImageBitmap(), localized(language, "PDF: ${index + 1}-bet", "PDF: страница ${index + 1}", "PDF: page ${index + 1}"),
            colorFilter = if (night) ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(-1f,0f,0f,0f,255f, 0f,-1f,0f,0f,255f, 0f,0f,-1f,0f,255f, 0f,0f,0f,1f,0f))) else null,
            modifier = Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures(onDoubleTap = { doubleTap() }) })
        else if (failed) TextButton(onClick = { retry++ }, modifier = Modifier.align(Alignment.Center)) { Text(localized(language, "Qayta urinish", "Повторить", "Retry")) }
        else CircularProgressIndicator(Modifier.align(Alignment.Center))
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun VideoLessonViewer(path: String, uri: String, language: String, progress: MediaProgressStore) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var fullscreen by rememberSaveable(path) { mutableStateOf(false) }
    var player by remember(path) { mutableStateOf<ExoPlayer?>(null) }
    var playbackError by remember(path) { mutableStateOf(false) }
    var speed by rememberSaveable(path) { mutableFloatStateOf(1f) }
    var loopA by rememberSaveable(path) { mutableStateOf<Long?>(null) }
    var loopB by rememberSaveable(path) { mutableStateOf<Long?>(null) }
    var bookmark by remember(path) { mutableStateOf(progress.videoBookmark(path)) }
    var loopMessage by remember { mutableStateOf("") }
    val currentUri by rememberUpdatedState(uri)
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    DisposableEffect(owner, path) {
        var active: ExoPlayer? = null
        fun start() {
            if (active != null) return
            val next = ExoPlayer.Builder(context).build()
            next.setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(), true)
            next.setHandleAudioBecomingNoisy(true)
            next.addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) { playbackError = true }
                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_READY) playbackError = false
                }
            })
            next.setMediaItem(MediaItem.fromUri(currentUri))
            next.seekTo(progress.position(path))
            next.setPlaybackSpeed(speed)
            next.playWhenReady = false
            next.prepare()
            active = next; player = next
        }
        fun stop() {
            active?.let { progress.savePosition(path, it.currentPosition); it.release() }
            active = null; player = null
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) start()
            if (event == Lifecycle.Event.ON_STOP) stop()
        }
        owner.lifecycle.addObserver(observer)
        if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) start()
        onDispose { owner.lifecycle.removeObserver(observer); stop() }
    }
    LaunchedEffect(player, uri) {
        val active = player ?: return@LaunchedEffect
        if (active.currentMediaItem?.localConfiguration?.uri.toString() != uri) {
            val position = active.currentPosition.coerceAtLeast(0)
            val playing = active.playWhenReady
            active.setMediaItem(MediaItem.fromUri(uri), position)
            active.prepare()
            active.playWhenReady = playing
        }
    }
    LaunchedEffect(owner, path) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(5000)
                player?.let { progress.savePosition(path, it.currentPosition) }
            }
        }
    }
    LaunchedEffect(player, loopA, loopB) {
        val active = player ?: return@LaunchedEffect
        val start = loopA; val end = loopB
        if(start != null && end != null) while(true) {
            delay(180)
            if(player !== active) break
            if((active.isPlaying || active.playbackState == Player.STATE_ENDED) && active.currentPosition >= end) {
                active.seekTo(start); active.playWhenReady = true
            }
        }
    }
    val controls: @Composable () -> Unit = {
        VideoStudyControls(language, loopA, loopB, bookmark,
            seek = { delta -> player?.let { it.seekTo(videoSeekTarget(it.currentPosition, delta, it.duration)) } },
            markA = { player?.let { loopA = it.currentPosition.coerceAtLeast(0); loopB = null; loopMessage = "" } },
            markB = { player?.let { active ->
                val start = loopA
                if(start != null && active.currentPosition >= start + 1000) { loopB = active.currentPosition; loopMessage = "" }
                else loopMessage = tr("B nuqtasi A dan kamida 1 soniya keyin bo‘lsin.", "Точка B должна быть минимум на секунду позже A.", "Set B at least one second after A.")
            } },
            clear = { loopA = null; loopB = null; loopMessage = "" },
            saveBookmark = { player?.let { bookmark = it.currentPosition.coerceAtLeast(0); progress.saveVideoBookmark(path, bookmark!!) } },
            jumpBookmark = { bookmark?.let { player?.seekTo(it) } }, available = player != null)
        if(loopMessage.isNotBlank()) Text(loopMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { fullscreen = true }) { Text(tr("To'liq ekran", "Полный экран", "Fullscreen")) }
        }
        if (fullscreen) Dialog(onDismissRequest = { fullscreen = false }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            val dialogView = androidx.compose.ui.platform.LocalView.current
            DisposableEffect(dialogView) {
                val window = (dialogView.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
                window?.let { immersive(it) }
                val controller = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, it.decorView) }
                controller?.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller?.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
                onDispose { controller?.show(androidx.core.view.WindowInsetsCompat.Type.systemBars()) }
            }
            Column(Modifier.fillMaxSize().background(Color.Black).windowInsetsPadding(WindowInsets.systemBars)) {
                TextButton(onClick = { fullscreen = false }, modifier = Modifier.align(Alignment.End)) { Text(tr("Yopish", "Закрыть", "Exit fullscreen"), color = Color.White) }
                AndroidView(factory = { ctx -> PlayerView(ctx).apply { useController = true; setShowNextButton(false); setShowPreviousButton(false); setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING); setBackgroundColor(android.graphics.Color.BLACK) } },
                    modifier = Modifier.fillMaxWidth().weight(1f).testTag("fullscreen_video_player"), update = { it.player = player }, onRelease = { it.player = null })
                Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.heightIn(max = 128.dp).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp)) { controls() }
                }
            }
        }
        if (!fullscreen) AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = true
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    setShowNextButton(false)
                    setShowPreviousButton(false)
                    setBackgroundColor(android.graphics.Color.BLACK)
                }
            },
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).testTag("video_player"),
            update = { it.player = player },
            onRelease = { it.player = null }
        )
        if (playbackError) {
            Text(tr("Videoni ochib bo‘lmadi. Qayta urinib ko‘ring.", "Не удалось открыть видео. Повторите попытку.", "Could not open the video. Please retry."), color = MaterialTheme.colorScheme.error)
            TextButton(onClick = { playbackError = false; player?.prepare() }) { Text(tr("Qayta urinish", "Повторить", "Retry")) }
        }
        if (!fullscreen) controls()
        Text(tr("Ijro tezligi", "Скорость воспроизведения", "Playback speed"), style = MaterialTheme.typography.labelLarge)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1f, 1.25f, 1.5f, 2f).forEach { value ->
                FilterChip(selected = speed == value, onClick = { speed = value; player?.setPlaybackSpeed(value) }, label = { Text("${value}×") })
            }
        }
        Text(tr("Ilovadan chiqsangiz, ijro to‘xtaydi va joyi saqlanadi.", "При выходе воспроизведение останавливается, позиция сохраняется.", "Leaving the app stops playback and saves your position."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Clamp jump controls even when the player has not discovered the duration yet. */
internal fun videoSeekTarget(position: Long, delta: Long, duration: Long): Long =
    (position + delta).coerceAtLeast(0).let { if(duration > 0) it.coerceAtMost(duration) else it }

private fun videoTime(milliseconds: Long): String = "%02d:%02d".format(milliseconds / 60_000, (milliseconds / 1000) % 60)

@Composable
private fun VideoStudyControls(language: String, a: Long?, b: Long?, bookmark: Long?, seek: (Long) -> Unit,
    markA: () -> Unit, markB: () -> Unit, clear: () -> Unit, saveBookmark: () -> Unit, jumpBookmark: () -> Unit, available: Boolean) {
    fun tr(uz: String, ru: String, en: String) = localized(language,uz,ru,en)
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(onClick = { seek(-10_000) }, enabled = available) { Text("−10 s") }
        OutlinedButton(onClick = { seek(10_000) }, enabled = available) { Text("+10 s") }
        TextButton(onClick = saveBookmark, enabled = available) { Text(tr("Belgi qo‘yish", "Сохранить момент", "Bookmark")) }
        if(bookmark != null) TextButton(onClick = jumpBookmark, enabled = available) { Text("↪ " + videoTime(bookmark)) }
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement = Arrangement.spacedBy(6.dp),verticalAlignment = Alignment.CenterVertically) {
        Text("A–B", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        FilterChip(a != null, onClick = markA, enabled = available, label = { Text(if(a == null) tr("Boshlanish A", "Начало A", "Start A") else "A · " + videoTime(a)) })
        FilterChip(b != null, onClick = markB, enabled = available && a != null, label = { Text(if(b == null) tr("Tugash B", "Конец B", "End B") else "B · " + videoTime(b)) })
        if(a != null) TextButton(onClick = clear) { Text(tr("Bekor", "Сброс", "Reset")) }
    }
    if(b != null) Text(tr("Tanlangan parcha takrorlanmoqda", "Выбранный фрагмент повторяется", "Repeating the selected segment"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
}

/** Lets a fullscreen dialog cover the whole display, including the camera cutout strip at the top. */
private fun immersive(window: android.view.Window) {
    window.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
    androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R)
                android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            else android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }
}
