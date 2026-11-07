package com.medstudy.app

import android.graphics.Bitmap
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.DownloadDone
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
internal fun MediaLessonScreen(resource: ResourceItem, language: String, accountId: String?, completed: Boolean,
    modifier: Modifier = Modifier, pdfEngine: LessonPdfEngine = AndroidLessonPdfEngine,
    textLayer: (suspend (String) -> List<PdfTextPage>?)? = null, dictionary: (suspend () -> List<OnlineTerm>)? = null,
    clock: () -> Long = System::currentTimeMillis, close: () -> Unit = {}, pdfPath: String? = null, finish: () -> Unit) {
    val context = LocalContext.current
    val progress = remember(accountId) { MediaProgressStore(context, accountId) }
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    val title = tr(resource.titleUz, resource.titleRu, resource.titleEn).ifBlank { resource.titleUz }
    val description = tr(resource.contentUz, resource.contentRu, resource.contentEn).ifBlank { resource.contentUz }
    // The catalog lesson stays the same; its file follows the interface language.
    // A note from the profile may point to another language edition of the same PDF.
    val file = pdfPath?.takeIf { p -> lessonFileSpecs.any { it.path == p } } ?: lessonPath(resource.assetPath, language)
    if (lessonFileSpecs.none { it.path == file }) {
        Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(tr("Manba hozir mavjud emas. Keyinroq qayta urinib ko‘ring.", "Материал сейчас недоступен. Повторите позже.", "This resource is unavailable. Please try again later."))
        }
        return
    }
    // A PDF opens straight into the fullscreen reader; reaching the last page marks it as read.
    if (resource.materialType == "PDF") {
        val marks = remember(accountId) { PdfMarkStore(context, accountId) }
        PdfLessonViewer(file, language, progress, marks, pdfEngine, textLayer ?: { PdfTextLayers.load(context, it) },
            dictionary ?: { OnlineDictionary.load(context) }, clock, close) { if (!completed) finish() }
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
            } else if (resource.materialType == "VIDEO") VideoLessonViewer(file, videoUri, language, progress)
            else Text(tr("Fayl turi qo‘llab-quvvatlanmaydi", "Тип файла не поддерживается", "Unsupported file type"))
        }
        Button(onClick = finish, enabled = !completed, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
            Text(if (completed) tr("O‘zlashtirilgan", "Завершено", "Completed") else tr("Ko‘rib bo‘ldim", "Просмотрено", "Mark as watched"))
        }
    }
}

internal val ReaderBar = Color(0xFF14232D)
internal val ReaderAccent = Color(0xFF6ED9CB)

/** Download state as a single toolbar icon: download, progress (tap to cancel), or downloaded. */
@Composable
internal fun PdfDownloadAction(path: String, language: String) {
    val context = LocalContext.current
    val work = rememberLessonWork()
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    val state = work.lessonWork(path)
    val busy = state?.state?.let { !it.isFinished } == true
    val downloaded = remember(work, path) { LessonDownloads.available(context, path) != null }
    var startError by remember { mutableStateOf(false) }
    when {
        downloaded -> IconButton(onClick = {}, enabled = false) {
            Icon(Icons.Outlined.DownloadDone, tr("Yuklangan", "Загружено", "Downloaded"), tint = ReaderAccent)
        }
        busy -> IconButton(onClick = { LessonDownloads.cancel(context, path) }) {
            val bytes = state?.progress?.getLong("bytes", 0L) ?: 0L
            CircularProgressIndicator(progress = { (bytes.toFloat() / lessonFileSpec(path).bytes).coerceIn(0f, 1f) },
                modifier = Modifier.size(24.dp).semantics { stateDescription = tr("Yuklanmoqda", "Загрузка", "Downloading") }, color = ReaderAccent, strokeWidth = 3.dp)
        }
        else -> IconButton(onClick = {
            startError = false
            try { LessonDownloads.start(context, path) } catch (_: Exception) { startError = true }
        }) {
            Icon(Icons.Outlined.Download, tr("Yuklab olish", "Скачать", "Download"),
                tint = if (startError || state?.state == androidx.work.WorkInfo.State.FAILED) MaterialTheme.colorScheme.error else LocalContentColor.current)
        }
    }
}

internal val pdfPageRenderMutex = kotlinx.coroutines.sync.Mutex()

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
internal fun immersive(window: android.view.Window) {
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
