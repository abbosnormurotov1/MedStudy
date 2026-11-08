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
    // A video opens straight into the fullscreen player and starts playing; finishing it marks the lesson as watched.
    if (resource.materialType == "VIDEO") {
        val work = rememberLessonWork()
        val local = remember(work, file) { LessonDownloads.available(context, file) }
        val uri = local?.let { android.net.Uri.fromFile(it).toString() } ?: lessonUrl(file)
        VideoLessonPlayer(file, uri, title, language, progress, close) { if (!completed) finish() }
        return
    }
    Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(tr("Fayl turi qo‘llab-quvvatlanmaydi", "Тип файла не поддерживается", "Unsupported file type"))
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

/**
 * The video lesson: fullscreen from the first tap, playing at once. Everything lives in the player itself:
 * speed in its settings menu, and the download button right beside that menu. Back (or the arrow) leaves.
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun VideoLessonPlayer(path: String, uri: String, title: String, language: String, progress: MediaProgressStore,
    close: () -> Unit, ended: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var player by remember(path) { mutableStateOf<ExoPlayer?>(null) }
    var playbackError by remember(path) { mutableStateOf(false) }
    var controls by remember { mutableStateOf(true) }
    // Survives rotation and leaving the app: comes back playing only if it was playing.
    var playing by rememberSaveable(path) { mutableStateOf(true) }
    var speed by rememberSaveable(path) { mutableFloatStateOf(1f) }
    val currentUri by rememberUpdatedState(uri)
    val onEnded by rememberUpdatedState(ended)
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
                    if (state == Player.STATE_ENDED) { progress.savePosition(path, 0L); onEnded() }
                }
                override fun onPlaybackParametersChanged(parameters: androidx.media3.common.PlaybackParameters) { speed = parameters.speed }
            })
            next.setMediaItem(MediaItem.fromUri(currentUri))
            next.seekTo(progress.position(path))
            next.setPlaybackSpeed(speed)
            next.playWhenReady = playing
            next.prepare()
            active = next; player = next
        }
        fun stop() {
            active?.let {
                playing = it.playWhenReady && it.playbackState != Player.STATE_ENDED
                progress.savePosition(path, it.currentPosition); it.release()
            }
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
    // A download finishing mid-lesson switches to the offline file without losing the place.
    LaunchedEffect(player, uri) {
        val active = player ?: return@LaunchedEffect
        if (active.currentMediaItem?.localConfiguration?.uri.toString() != uri) {
            val position = active.currentPosition.coerceAtLeast(0)
            val wasPlaying = active.playWhenReady
            active.setMediaItem(MediaItem.fromUri(uri), position)
            active.prepare()
            active.playWhenReady = wasPlaying
        }
    }
    LaunchedEffect(owner, path) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) { delay(5000); player?.let { progress.savePosition(path, it.currentPosition) } }
        }
    }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val dialogView = androidx.compose.ui.platform.LocalView.current
        DisposableEffect(dialogView) {
            val window = (dialogView.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
            window?.let { immersive(it) }
            val controller = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, it.decorView) }
            controller?.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            onDispose { controller?.show(androidx.core.view.WindowInsetsCompat.Type.systemBars()) }
        }
        Box(Modifier.fillMaxSize().background(Color.Black).testTag("video_player")) {
            AndroidView(factory = { ctx -> PlayerView(ctx).apply {
                    useController = true; setShowNextButton(false); setShowPreviousButton(false)
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING); setBackgroundColor(android.graphics.Color.BLACK)
                    setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { controls = it == android.view.View.VISIBLE })
                } },
                modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars), update = { it.player = player }, onRelease = { it.player = null })
            if (controls) {
                Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.systemBars).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = close, modifier = Modifier.testTag("video_close")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, tr("Orqaga", "Назад", "Back"), tint = Color.White)
                    }
                    Text(title, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                }
                // Sits in the player's bottom bar, just left of its settings (speed) button.
                Box(Modifier.align(Alignment.BottomEnd).windowInsetsPadding(WindowInsets.systemBars).padding(end = 52.dp, bottom = 6.dp).testTag("video_download")) {
                    CompositionLocalProvider(LocalContentColor provides Color.White) { PdfDownloadAction(path, language) }
                }
            }
            if (playbackError) Column(Modifier.align(Alignment.Center).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(tr("Videoni ochib bo‘lmadi. Internetni tekshiring.", "Не удалось открыть видео. Проверьте интернет.", "Could not open the video. Check your connection."), color = Color.White)
                TextButton(onClick = { playbackError = false; player?.prepare() }) { Text(tr("Qayta urinish", "Повторить", "Retry"), color = ReaderAccent) }
            }
        }
    }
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
