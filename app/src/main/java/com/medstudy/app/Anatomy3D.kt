package com.medstudy.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

/**
 * Interactive 3D anatomy models. The catalog (`atlas3d/catalog.json` on R2) lists each model with its
 * selectable parts and surface pins; the geometry is a small binary mesh file (also on R2) that is
 * downloaded once, checked against its SHA-256 and kept for offline use.
 */
/**
 * [schematic]: drawn by MedStudy rather than scanned anatomy; [pathology]: shown only in the model's Pathology view;
 * [material]: how the surface is shaded (bone, muscle, vessel…); [context]: orientation only (e.g. the skeleton
 * behind a muscle model), never asked in "Find it".
 */
data class AnatomyPart(val id: String, val latin: String, val name: TopicTitle, val color: Int,
    val schematic: Boolean = false, val pathology: Boolean = false,
    val material: AnatomyMaterial = AnatomyMaterial.ORGAN, val context: Boolean = false,
    /** Id of the model layer (body system) this part belongs to; "" when the model has no layers. */
    val layer: String = "")

/** A body system inside a combined model that can be shown or hidden as a whole. */
data class AnatomyLayer(val id: String, val name: TopicTitle)

/** Surface looks for the renderer; unknown names in the catalog fall back to [ORGAN]. */
enum class AnatomyMaterial(val key: String) {
    BONE("bone"), CARTILAGE("cartilage"), TOOTH("tooth"), LIGAMENT("ligament"), MUSCLE("muscle"), TENDON("tendon"),
    ARTERY("artery"), VEIN("vein"), NERVE("nerve"), BRAIN("brain"), ORGAN("organ"), GLAND("gland"), LYMPH("lymph"),
    MUCOSA("mucosa"), FAT("fat"), SKIN("skin"), EYE("eye");
    companion object { fun of(key: String) = entries.find { it.key == key } ?: ORGAN }
}
data class AnatomyPin(val id: String, val latin: String, val name: TopicTitle, val x: Float, val y: Float, val z: Float)
data class AnatomyModel(val id: String, val subjectUz: String, val topicUz: String, val title: TopicTitle,
    val file: String, val bytes: Long, val sha256: String, val credit: String,
    val parts: List<AnatomyPart>, val pins: List<AnatomyPin>,
    /** Section of the 3D list (see [anatomyGroups]); "" lists the model under its subject. */
    val group: String = "", val layers: List<AnatomyLayer> = emptyList()) {
    /** Everything a student can pick: parts first, then pins, in one id space. */
    val targets: List<Pair<String, String>> get() = parts.map { it.id to it.latin } + pins.map { it.id to it.latin }
    fun latinOf(id: String) = parts.find { it.id == id }?.latin ?: pins.find { it.id == id }?.latin
    fun nameOf(id: String) = parts.find { it.id == id }?.name ?: pins.find { it.id == id }?.name
    val hasPathology: Boolean get() = parts.any { it.pathology }
    val pathologyIds: Set<String> get() = parts.filter { it.pathology }.map { it.id }.toSet()
    val contextIds: Set<String> get() = parts.filter { it.context }.map { it.id }.toSet()
    fun layerIds(layer: String): Set<String> = parts.filter { it.layer == layer }.map { it.id }.toSet()
}

/** Sections of the 3D list, in display order: the whole body first, then the body systems. */
val anatomyGroups: List<Pair<String, TopicTitle>> = listOf(
    "body" to TopicTitle("Butun tana", "Всё тело", "Whole body"),
    "locomotor" to TopicTitle("Tayanch-harakat tizimi", "Опорно-двигательный аппарат", "Musculoskeletal system"),
    "circulatory" to TopicTitle("Qon aylanish va limfa tizimi", "Кровеносная и лимфатическая системы", "Circulatory and lymphatic systems"),
    "nervous" to TopicTitle("Asab tizimi va sezgi a’zolari", "Нервная система и органы чувств", "Nervous system and sense organs"),
    "viscera" to TopicTitle("Ichki a’zolar", "Внутренние органы", "Internal organs"),
    "spine" to TopicTitle("Umurtqa pog‘onasi", "Позвоночный столб", "Vertebral column"),
)

private val modelIdPattern = Regex("[a-z0-9][a-z0-9-]{0,63}")
private val partIdPattern = Regex("[a-z0-9][a-z0-9_-]{0,63}")
private val sha256Pattern = Regex("[0-9a-f]{64}")
private const val MAX_MODEL_BYTES = 40_000_000L

fun parseAnatomyCatalog(text: String): List<AnatomyModel> {
    val document = JSONObject(text)
    require(document.getInt("schema") == 1) { "Unsupported 3D catalog schema" }
    fun title(o: JSONObject, field: String): TopicTitle {
        val t = o.getJSONObject(field)
        val result = TopicTitle(t.getString("uz").trim(), t.getString("ru").trim(), t.getString("en").trim())
        require(result.uz.isNotEmpty() && result.ru.isNotEmpty() && result.en.isNotEmpty()) { "$field needs UZ, RU and EN" }
        return result
    }
    val models = document.getJSONArray("models")
    val parsed = (0 until models.length()).map { i ->
        val m = models.getJSONObject(i)
        val id = m.getString("id")
        require(modelIdPattern.matches(id)) { "Bad model id: $id" }
        val file = m.getString("file")
        require(file.startsWith("atlas3d/") && file.endsWith(".msm") && ".." !in file && !file.contains("//")) { "Bad model file in $id" }
        val bytes = m.getLong("bytes")
        require(bytes in 1..MAX_MODEL_BYTES) { "Bad model size in $id" }
        val sha = m.getString("sha256")
        require(sha256Pattern.matches(sha)) { "Bad checksum in $id" }
        val partsJson = m.getJSONArray("parts")
        val parts = (0 until partsJson.length()).map { p ->
            val o = partsJson.getJSONObject(p)
            val color = o.optString("color", "#E9DFC9")
            require(Regex("#[0-9A-Fa-f]{6}").matches(color)) { "Bad colour in $id" }
            AnatomyPart(o.getString("id"), o.getString("latin").trim(), title(o, "name"), (0xFF000000 or color.substring(1).toLong(16)).toInt(),
                o.optBoolean("schematic", false), o.optBoolean("pathology", false),
                AnatomyMaterial.of(o.optString("material", "")), o.optBoolean("context", false), o.optString("layer", ""))
        }
        require(parts.isNotEmpty()) { "Model $id has no parts" }
        val pinsJson = m.optJSONArray("pins")
        val pins = (0 until (pinsJson?.length() ?: 0)).map { p ->
            val o = pinsJson!!.getJSONObject(p)
            AnatomyPin(o.getString("id"), o.getString("latin").trim(), title(o, "name"),
                o.getDouble("x").toFloat(), o.getDouble("y").toFloat(), o.getDouble("z").toFloat())
        }
        val ids = parts.map { it.id } + pins.map { it.id }
        require(ids.all { partIdPattern.matches(it) } && ids.toSet().size == ids.size) { "Bad or duplicate part id in $id" }
        require((parts.map { it.latin } + pins.map { it.latin }).all { it.isNotEmpty() }) { "Latin name missing in $id" }
        val layersJson = m.optJSONArray("layers")
        val layers = (0 until (layersJson?.length() ?: 0)).map { l ->
            val o = layersJson!!.getJSONObject(l); AnatomyLayer(o.getString("id"), title(o, "name"))
        }
        require(parts.all { it.layer.isEmpty() || layers.any { l -> l.id == it.layer } }) { "Unknown layer in $id" }
        AnatomyModel(id, m.getString("subject"), m.optString("topic", ""), title(m, "title"), file, bytes, sha,
            m.getString("credit").trim().also { require(it.isNotEmpty()) { "Credit missing in $id" } }, parts, pins,
            m.optString("group", ""), layers)
    }
    require(parsed.map { it.id }.toSet().size == parsed.size) { "Duplicate model id" }
    return parsed
}

/**
 * catalog2 lists MSZ1 and MSZ2 models; app versions before 1.18 keep reading catalog.json, which lists
 * only MSZ1 models they can open.
 */
object AnatomyCatalog : HostedCatalog<List<AnatomyModel>>("atlas3d/catalog2.json", ::parseAnatomyCatalog)

/** Floats per vertex: position (3), normal (3), ambient occlusion (1, 1 = fully open). */
const val MESH_STRIDE = 7

/** A drawable piece of one part: interleaved [MESH_STRIDE] floats per vertex and 16-bit triangle indices. */
class MeshChunk(val vertices: FloatArray, val indices: ShortArray)
/** One selectable part; large parts are split into several chunks so 16-bit indices suffice. */
class MeshPart(val chunks: List<MeshChunk>)
class AnatomyMesh(val parts: List<MeshPart>) {
    /** Centre and radius of the whole model, so the camera can frame it. */
    val center: FloatArray
    /** Half the width, height and depth of the bounding box, in model units. */
    val halfExtent: FloatArray
    val radius: Float
    init {
        val all = parts.flatMap { it.chunks }
        var minX = Float.MAX_VALUE; var minY = Float.MAX_VALUE; var minZ = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE; var maxY = -Float.MAX_VALUE; var maxZ = -Float.MAX_VALUE
        all.forEach { c -> var i = 0; while (i < c.vertices.size) {
            val x = c.vertices[i]; val y = c.vertices[i + 1]; val z = c.vertices[i + 2]
            if (x < minX) minX = x; if (y < minY) minY = y; if (z < minZ) minZ = z
            if (x > maxX) maxX = x; if (y > maxY) maxY = y; if (z > maxZ) maxZ = z
            i += MESH_STRIDE } }
        center = floatArrayOf((minX + maxX) / 2, (minY + maxY) / 2, (minZ + maxZ) / 2)
        halfExtent = floatArrayOf((maxX - minX) / 2, (maxY - minY) / 2, (maxZ - minZ) / 2)
        var r = 0f
        all.forEach { c -> var i = 0; while (i < c.vertices.size) {
            val dx = c.vertices[i] - center[0]; val dy = c.vertices[i + 1] - center[1]; val dz = c.vertices[i + 2] - center[2]
            r = maxOf(r, kotlin.math.sqrt(dx * dx + dy * dy + dz * dz)); i += MESH_STRIDE } }
        radius = r.coerceAtLeast(1e-3f)
    }
}

/**
 * Reads an "MSZ1"/"MSZ2" file: the magic, then a zlib stream holding the part count and, per part, its chunks.
 * A chunk stores vertex and triangle counts, the position origin and scale, then:
 * - MSZ1: interleaved 16-bit quantised positions, interleaved 8-bit normals (padded to an even length),
 *   16-bit triangle indices;
 * - MSZ2: positions as three planes (x, y, z) of 16-bit deltas, normals as three 8-bit planes, one
 *   ambient-occlusion byte per vertex, and indices as 16-bit deltas (all deltas wrap at 2^16).
 */
fun parseAnatomyMesh(bytes: ByteArray, expectedParts: Int): AnatomyMesh {
    val magic = if (bytes.size > 4) String(bytes, 0, 4, Charsets.US_ASCII) else ""
    require(magic == "MSZ1" || magic == "MSZ2") { "Not a MedStudy mesh" }
    val withAo = magic == "MSZ2"
    val body = java.util.zip.InflaterInputStream(bytes.inputStream(4, bytes.size - 4)).use { input ->
        val out = java.io.ByteArrayOutputStream(); val buffer = ByteArray(64 * 1024)
        while (true) { val n = input.read(buffer); if (n == -1) break; out.write(buffer, 0, n)
            require(out.size() <= 200_000_000) { "Mesh too large" } }
        out.toByteArray()
    }
    val b = ByteBuffer.wrap(body).order(ByteOrder.LITTLE_ENDIAN)
    val count = b.int
    require(count == expectedParts) { "Mesh has $count parts, catalog lists $expectedParts" }
    val parts = (0 until count).map {
        val chunkCount = b.int
        require(chunkCount in 1..64) { "Bad chunk count" }
        MeshPart((0 until chunkCount).map {
            val vertexCount = b.int; val triangleCount = b.int
            require(vertexCount in 3..65_535 && triangleCount in 1..1_000_000) { "Bad mesh chunk" }
            val origin = FloatArray(3) { b.float }; val scale = FloatArray(3) { b.float }
            val vertices = FloatArray(vertexCount * MESH_STRIDE)
            val indices = ShortArray(triangleCount * 3)
            if (withAo) {
                for (k in 0 until 3) { var q = 0
                    for (v in 0 until vertexCount) { q = (q + b.short) and 0xFFFF; vertices[v * MESH_STRIDE + k] = origin[k] + q * scale[k] } }
                for (k in 0 until 3) for (v in 0 until vertexCount) vertices[v * MESH_STRIDE + 3 + k] = b.get() / 127f
                for (v in 0 until vertexCount) vertices[v * MESH_STRIDE + 6] = (b.get().toInt() and 0xFF) / 255f
                var i = 0
                for (t in indices.indices) { i = (i + b.short) and 0xFFFF; indices[t] = i.toShort() }
            } else {
                for (v in 0 until vertexCount) for (k in 0 until 3)
                    vertices[v * MESH_STRIDE + k] = origin[k] + (b.short.toInt() and 0xFFFF) * scale[k]
                for (v in 0 until vertexCount) for (k in 0 until 3) vertices[v * MESH_STRIDE + 3 + k] = b.get() / 127f
                for (v in 0 until vertexCount) vertices[v * MESH_STRIDE + 6] = 1f
                if (vertexCount * 3 % 2 == 1) b.get()
                for (t in indices.indices) indices[t] = b.short
            }
            require(indices.all { (it.toInt() and 0xFFFF) < vertexCount }) { "Index out of range" }
            MeshChunk(vertices, indices)
        })
    }
    require(!b.hasRemaining()) { "Trailing bytes in mesh" }
    return AnatomyMesh(parts)
}

object AnatomyFiles {
    fun target(context: Context, model: AnatomyModel) = File(File(context.noBackupFilesDir, "atlas3d"), "${model.sha256}.msm")
    fun available(context: Context, model: AnatomyModel): File? = target(context, model).takeIf { it.isFile && it.length() == model.bytes }

    /** Returns the offline copy, downloading and verifying it first when needed; [progress] gets 0..1. */
    suspend fun load(context: Context, model: AnatomyModel, base: String = BuildConfig.MEDIA_BASE_URL,
        open: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
        progress: (Float) -> Unit = {}): AnatomyMesh = withContext(Dispatchers.IO) {
        val file = available(context, model) ?: download(context, model, base, open, progress)
        try { parseAnatomyMesh(file.readBytes(), model.parts.size) }
        catch (e: Exception) { file.delete(); throw e }
    }

    private fun download(context: Context, model: AnatomyModel, base: String, open: (URL) -> HttpURLConnection, progress: (Float) -> Unit): File {
        val target = target(context, model).apply { parentFile?.mkdirs() }
        val partial = File(target.parentFile, target.name + ".part")
        val connection = open(URL(hostedUrl(model.file, base)))
        try {
            connection.connectTimeout = 15_000; connection.readTimeout = 30_000
            connection.instanceFollowRedirects = false
            if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${connection.responseCode}")
            val digest = MessageDigest.getInstance("SHA-256")
            var read = 0L
            connection.inputStream.use { input -> partial.outputStream().use { out ->
                val buffer = ByteArray(32 * 1024)
                while (true) {
                    val n = input.read(buffer); if (n == -1) break
                    read += n; if (read > model.bytes) throw IOException("Model larger than expected")
                    digest.update(buffer, 0, n); out.write(buffer, 0, n); progress(read.toFloat() / model.bytes)
                }
            } }
            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            if (read != model.bytes || hash != model.sha256) throw IOException("Model checksum mismatch")
            // Older copies of this model are replaced, so storage never grows with updates.
            target.parentFile?.listFiles()?.filter { it.name.endsWith(".msm") && it.name != target.name &&
                it.name.removeSuffix(".msm") !in AnatomyKnownHashes.current }?.forEach { it.delete() }
            if (!partial.renameTo(target)) { target.delete(); if (!partial.renameTo(target)) throw IOException("Could not save model") }
            return target
        } finally { partial.delete(); connection.disconnect() }
    }
}

/** Hashes of models in the latest catalog; files not listed here are stale and may be removed. */
object AnatomyKnownHashes { @Volatile var current: Set<String> = emptySet() }

/** Best "find it" score per model and account; finishing a round also counts as a study day. */
class AnatomyStore(context: Context, accountId: String?) {
    private val prefs = context.getSharedPreferences("medstudy_atlas3d_${accountId ?: "guest"}", Context.MODE_PRIVATE)
    fun best(modelId: String): Int? = prefs.getInt("find_$modelId", -1).takeIf { it >= 0 }
    fun record(modelId: String, percent: Int) {
        if ((best(modelId) ?: -1) < percent) prefs.edit().putInt("find_$modelId", percent).apply()
    }
}

const val FIND_ROUND = 10

/**
 * A "find it" round: up to [FIND_ROUND] targets in a seeded order. Paired pins (left and right transverse
 * process) share a Latin name, so a round asks for each name once and either side counts as correct.
 */
/**
 * A "Find it" round; pathology parts take part only while the Pathology view is on; context parts never;
 * [exclude] removes parts the student has hidden (layers that are switched off).
 */
fun findRound(model: AnatomyModel, seed: Long, withPathology: Boolean = false, exclude: Set<String> = emptySet()): List<String> =
    model.targets.filter { (withPathology || it.first !in model.pathologyIds) && it.first !in model.contextIds && it.first !in exclude }.distinctBy { it.second }.map { it.first }
        .shuffled(kotlin.random.Random(seed)).take(FIND_ROUND)

fun findCorrect(model: AnatomyModel, target: String, picked: String?): Boolean =
    picked != null && model.latinOf(picked) == model.latinOf(target)
