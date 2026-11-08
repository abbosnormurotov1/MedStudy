package com.medstudy.app

import androidx.compose.ui.Alignment

import androidx.compose.ui.platform.testTag

import androidx.compose.material.icons.outlined.Delete

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.medstudy.app.data.ResourceItem

@Composable
fun rememberLessonWork(): List<WorkInfo> {
    val context = LocalContext.current
    val flow = remember(context) { WorkManager.getInstance(context).getWorkInfosByTagFlow(LessonDownloads.TAG) }
    return flow.collectAsStateWithLifecycle(emptyList()).value
}

@Composable
fun LessonDownloadControls(path: String, language: String, work: List<WorkInfo>, downloaded: Boolean) {
    val context = LocalContext.current
    val spec = lessonFileSpec(path)
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    val state = work.lessonWork(path)
    val busy = state?.state?.let { !it.isFinished } == true
    var startError by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (downloaded) {
            Text(tr("Yuklangan · ${lessonSize(spec.bytes)} · Internetsiz ochiladi", "Загружено · ${lessonSize(spec.bytes)} · Доступно офлайн", "Downloaded · ${lessonSize(spec.bytes)} · Available offline"), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
        } else if (busy) {
            val percent = ((state?.progress?.getLong("bytes", 0L) ?: 0L) * 100 / spec.bytes).toInt().coerceIn(0, 100)
            if (state?.state == WorkInfo.State.RUNNING) {
                LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth())
                Text(tr("Yuklanmoqda: $percent%", "Загрузка: $percent%", "Downloading: $percent%"))
            } else Text(tr("Navbatda · Internet kutilmoqda yoki qayta uriniladi", "В очереди · Ожидание сети или повторной попытки", "Queued · Waiting for network or retry"), style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = { LessonDownloads.cancel(context, path) }) { Text(tr("Bekor qilish", "Отменить", "Cancel")) }
        } else {
            OutlinedButton(onClick = {
                startError = false
                try { LessonDownloads.start(context, path) } catch (_: Exception) { startError = true }
            }, modifier = Modifier.fillMaxWidth()) {
                Text(tr("Yuklab olish · ${lessonSize(spec.bytes)}", "Скачать · ${lessonSize(spec.bytes)}", "Download · ${lessonSize(spec.bytes)}"))
            }
            if (startError || state?.state == WorkInfo.State.FAILED) Text(
                tr("Yuklab bo‘lmadi. Internetni tekshirib, qayta urinib ko‘ring.", "Не удалось скачать. Проверьте интернет и повторите.", "Download failed. Check your connection and retry."),
                color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(resources: List<ResourceItem>, language: String, modifier: Modifier = Modifier, open: (ResourceItem) -> Unit) {
    val context = LocalContext.current
    val work = rememberLessonWork()
    var refresh by remember { mutableIntStateOf(0) }
    var delete by remember { mutableStateOf<ResourceItem?>(null) }
    var deleteError by remember { mutableStateOf(false) }
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    // Each catalog lesson is shown with its file for the current interface language.
    fun file(r: ResourceItem) = lessonPath(r.assetPath, language)
    val downloadable = resources.filter { r -> lessonFileSpecs.any { it.path == file(r) } }
    // Read on each WorkManager update and after a deletion; partials never appear as completed.
    val downloaded = remember(work, refresh, downloadable, language) { downloadable.filter { LessonDownloads.available(context, file(it)) != null } }
    val inQueue = downloadable.filter { r -> work.lessonWork(file(r))?.state?.let { !it.isFinished } == true }
    val failed = downloadable.filter { r ->
        work.lessonWork(file(r))?.state == WorkInfo.State.FAILED
    }
    // Two shelves: PDFs and videos. Files live inside the app (not the phone's gallery or Downloads folder).
    var tab by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("PDF") }
    val all = (downloaded + inQueue + failed).distinctBy { it.id }
    val visible = all.filter { if (tab == "VIDEO") it.materialType == "VIDEO" else it.materialType != "VIDEO" }
    val shelf = downloaded.filter { it in visible }
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text(tr("Yuklanganlar", "Загрузки", "Downloads"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(tr("Bu qurilmaga yuklangan darslar internetsiz ochiladi.", "Загруженные на это устройство уроки доступны без интернета.", "Lessons downloaded to this device are available offline."), style = MaterialTheme.typography.bodySmall)
        }
        item {
            val pdfCount = all.count { it.materialType != "VIDEO" }
            val videoCount = all.count { it.materialType == "VIDEO" }
            SecondaryTabRow(selectedTabIndex = if (tab == "VIDEO") 1 else 0, containerColor = MaterialTheme.colorScheme.background) {
                Tab(selected = tab == "PDF", onClick = { tab = "PDF" }, modifier = Modifier.testTag("downloads_tab_pdf"),
                    icon = { Icon(Icons.Outlined.PictureAsPdf, null) }, text = { Text("PDF ($pdfCount)") })
                Tab(selected = tab == "VIDEO", onClick = { tab = "VIDEO" }, modifier = Modifier.testTag("downloads_tab_video"),
                    icon = { Icon(Icons.Outlined.PlayCircleOutline, null) }, text = { Text(tr("Videolar", "Видео", "Videos") + " ($videoCount)") })
            }
        }
        item {
            Text(tr("${shelf.size} fayl · ${lessonSize(shelf.sumOf { lessonFileSpec(file(it)).bytes })}", "Файлов: ${shelf.size} · ${lessonSize(shelf.sumOf { lessonFileSpec(file(it)).bytes })}",
                "${shelf.size} files · ${lessonSize(shelf.sumOf { lessonFileSpec(file(it)).bytes })}"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (visible.isEmpty()) item {
            if (tab == "VIDEO") StudyEmptyState(Icons.Outlined.PlayCircleOutline, tr("Yuklangan video yo‘q", "Нет загруженных видео", "No downloaded videos"),
                tr("Videodarsni ochib, pleerdagi yuklab olish belgisini bosing.", "Откройте видеоурок и нажмите значок загрузки в плеере.", "Open a video lesson and tap the download icon in the player."))
            else StudyEmptyState(Icons.Outlined.DownloadForOffline, tr("Yuklangan PDF yo‘q", "Нет загруженных PDF", "No downloaded PDFs"),
                tr("PDF’ni ochib, yuqoridagi yuklab olish belgisini bosing.", "Откройте PDF и нажмите значок загрузки вверху.", "Open a PDF and tap the download icon at the top."))
        }
        if (deleteError) item { Text(tr("Faylni o‘chirib bo‘lmadi. Qayta urinib ko‘ring.", "Не удалось удалить файл. Повторите.", "Could not delete file. Please retry."), color = MaterialTheme.colorScheme.error) }
        items(visible, key = { it.id }) { r ->
            val local = r in downloaded
            // A downloaded lesson opens with a tap on its card; the bin at the right edge deletes it.
            Card(onClick = { open(r) }, enabled = local, modifier = Modifier.testTag("download_${r.id}"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface, disabledContainerColor = MaterialTheme.colorScheme.surface, disabledContentColor = MaterialTheme.colorScheme.onSurface),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))) {
                Row(Modifier.fillMaxWidth().padding(start = 18.dp, top = 14.dp, bottom = 14.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(localized(language, r.titleUz, r.titleRu, r.titleEn).ifBlank { r.titleUz }, fontWeight = FontWeight.SemiBold)
                        LessonDownloadControls(file(r), language, work, local)
                    }
                    if (local) IconButton(onClick = { delete = r }, modifier = Modifier.testTag("download_delete_${r.id}")) {
                        Icon(Icons.Outlined.Delete, tr("O‘chirish", "Удалить", "Delete"), tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
    delete?.let { r -> AlertDialog(onDismissRequest = { delete = null },
        title = { Text(tr("Yuklangan fayl o‘chirilsinmi?", "Удалить загруженный файл?", "Delete downloaded file?")) },
        text = { Text(tr("Keyin uni yana yuklab olishingiz mumkin.", "Позже файл можно скачать снова.", "You can download it again later.")) },
        confirmButton = { TextButton(onClick = { deleteError = !LessonDownloads.delete(context, file(r)); refresh++; delete = null }) { Text(tr("O‘chirish", "Удалить", "Delete")) } },
        dismissButton = { TextButton(onClick = { delete = null }) { Text(tr("Bekor qilish", "Отмена", "Cancel")) } }) }
}
