package com.medstudy.app

import android.content.Context
import androidx.work.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/** Only catalog-owned HTTPS paths are accepted. No storage/API secret is shipped to clients. */
fun lessonUrl(path: String, base: String = BuildConfig.MEDIA_BASE_URL): String {
    lessonFileSpec(path)
    return hostedUrl(path, base)
}

/** Public R2 object URL for an app-owned relative path; the base must be a plain HTTPS root. */
fun hostedUrl(path: String, base: String = BuildConfig.MEDIA_BASE_URL): String {
    require(path.isNotBlank() && !path.startsWith("/") && ".." !in path.split('/'))
    check(base.isNotBlank()) { "Media hosting is not configured" }
    val root = URL(base)
    require(root.protocol == "https" && root.host.isNotBlank() && root.userInfo == null && root.query == null && root.ref == null)
    return base.trimEnd('/') + "/" + path
}

fun lessonSize(bytes: Long): String = java.lang.String.format(java.util.Locale.ROOT, "%.1f MB", bytes / 1_000_000.0)

object LessonDownloads {
    const val TAG = "lesson-download"
    fun workName(path: String) = "lesson-download:$path"
    fun directory(context: Context) = File(context.noBackupFilesDir, "lessons").apply { mkdirs() }
    fun target(context: Context, path: String): File {
        val spec = lessonFileSpec(path)
        return File(directory(context), spec.sha256 + "." + File(path).extension)
    }
    fun available(context: Context, path: String): File? = target(context, path).takeIf { it.isFile && it.length() == lessonFileSpec(path).bytes }
    fun start(context: Context, path: String) {
        lessonUrl(path)
        if (available(context, path) != null) return
        val request = OneTimeWorkRequestBuilder<LessonDownloadWorker>()
            .setInputData(workDataOf("path" to path))
            .addTag(TAG)
            .addTag("lesson-path:$path")
            .addTag("enqueued:${System.currentTimeMillis()}")
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(workName(path), ExistingWorkPolicy.KEEP, request)
    }
    fun cancel(context: Context, path: String) { WorkManager.getInstance(context).cancelUniqueWork(workName(path)) }
    fun delete(context: Context, path: String): Boolean {
        val f = target(context, path)
        val removed = !f.exists() || f.delete()
        if (removed && path.endsWith(".pdf")) File(context.cacheDir, "preview-${lessonFileSpec(path).sha256}.pdf").delete()
        return removed
    }
    /** Frees space held by lessons no longer in the catalog (offline copies and PDF previews). */
    fun pruneRetired(context: Context) {
        val current = lessonFileSpecs.map { it.sha256 }.toSet()
        // Only finished files: an in-flight ".part" belongs to a running download.
        directory(context).listFiles()?.filter { it.isFile && it.extension in setOf("pdf", "mp4") && it.nameWithoutExtension !in current }
            ?.forEach { it.delete() }
        context.cacheDir.listFiles { f -> f.name.startsWith("preview-") && f.name.removePrefix("preview-").removeSuffix(".pdf") !in current }
            ?.forEach { it.delete() }
    }
}

class LessonIntegrityException : IOException("Incomplete or damaged lesson")

/** Atomic install: partial/error/cancelled responses never become an offline lesson. */
suspend fun transferLesson(url: String, spec: LessonFileSpec, target: File,
    open: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
    progress: suspend (Long) -> Unit = {}) {
    require(URL(url).protocol == "https")
    target.parentFile?.mkdirs()
    // Unique Work per lesson / PDF preview mutex guarantee a single writer in each directory.
    // Remove a previous process's orphan before retrying, so killed downloads do not accumulate.
    val prefix = "lesson-${spec.sha256.take(12)}-"
    target.parentFile?.listFiles { f -> f.name.startsWith(prefix) && f.name.endsWith(".part") }?.forEach { it.delete() }
    val partial = File.createTempFile(prefix, ".part", target.parentFile)
    var connection: HttpURLConnection? = null
    try {
        val active = open(URL(url)).also { connection = it }
        active.connectTimeout = 20_000
        active.readTimeout = 30_000
        active.instanceFollowRedirects = false
        active.setRequestProperty("Accept-Encoding", "identity")
        if (active.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${active.responseCode}")
        val length = active.getHeaderFieldLong("Content-Length", -1)
        if (length != -1L && length != spec.bytes) throw LessonIntegrityException()
        val digest = MessageDigest.getInstance("SHA-256")
        var total = 0L
        var lastReport = 0L
        active.inputStream.use { input ->
            partial.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val read = input.read(buffer)
                    if (read == -1) break
                    total += read
                    if (total > spec.bytes) throw LessonIntegrityException()
                    digest.update(buffer, 0, read)
                    output.write(buffer, 0, read)
                    val now = System.nanoTime()
                    if (now - lastReport >= 1_000_000_000L) { progress(total); lastReport = now }
                }
            }
        }
        currentCoroutineContext().ensureActive()
        val hash = digest.digest().joinToString("") { "%02x".format(it) }
        if (total != spec.bytes || hash != spec.sha256) throw LessonIntegrityException()
        if (!partial.renameTo(target)) throw IOException("Could not save lesson")
        progress(total)
    } finally { connection?.disconnect(); partial.delete() }
}

class LessonDownloadWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val path = inputData.getString("path") ?: return@withContext Result.failure()
        val spec = lessonFileSpecs.find { it.path == path } ?: return@withContext Result.failure()
        try {
            if (LessonDownloads.available(applicationContext, path) == null) {
                transferLesson(lessonUrl(path), spec, LessonDownloads.target(applicationContext, path)) {
                    setProgress(workDataOf("bytes" to it))
                }
            }
            Result.success()
        } catch (e: CancellationException) { throw e }
        catch (_: LessonIntegrityException) { Result.failure() }
        catch (_: IOException) { if (runAttemptCount < 3) Result.retry() else Result.failure() }
        catch (_: Exception) { Result.failure() }
    }
}

fun List<WorkInfo>.lessonWork(path: String): WorkInfo? = filter { "lesson-path:$path" in it.tags }.let { entries ->
    entries.firstOrNull { !it.state.isFinished } ?: entries.maxByOrNull { info -> info.tags.firstOrNull { it.startsWith("enqueued:") }?.substringAfter(":")?.toLongOrNull() ?: 0L }
}
