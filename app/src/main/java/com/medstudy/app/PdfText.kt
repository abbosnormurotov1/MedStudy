package com.medstudy.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Working inside a PDF: each lesson PDF has a hosted text layer (`<name>.words.json` next to it on R2)
 * listing every word with its box on the page, normalised to 0..1 from the top-left corner. It lets the
 * reader look words up in the dictionary, highlight passages with notes and search the text.
 */
data class PdfWord(val left: Float, val top: Float, val right: Float, val bottom: Float, val text: String) {
    fun contains(x: Float, y: Float) = x in left..right && y in top..bottom
}
data class PdfTextPage(val ratio: Float, val words: List<PdfWord>)

fun parsePdfText(json: String): List<PdfTextPage> {
    val document = JSONObject(json)
    require(document.getInt("schema") == 1) { "Unsupported text layer" }
    val pages = document.getJSONArray("pages")
    return (0 until pages.length()).map { p ->
        val page = pages.getJSONObject(p)
        val words = page.getJSONArray("words")
        PdfTextPage(page.getDouble("ratio").toFloat(), (0 until words.length()).map { i ->
            val w = words.getJSONArray(i)
            PdfWord(w.getDouble(0).toFloat(), w.getDouble(1).toFloat(), w.getDouble(2).toFloat(), w.getDouble(3).toFloat(), w.getString(4))
                .also { require(it.left <= it.right && it.top <= it.bottom && it.text.isNotBlank()) { "Bad word box" } }
        })
    }
}

/** Text layers of the catalog PDFs, checked like the PDFs themselves. */
val textLayerSpecs = listOf(
    LessonFileSpec("lessons/human_body_uz.words.json", 128767L, "5dae05918e32876beecba6f98eca086467a7fc7e2ab21c25c4f2a58378f117b5"),
    LessonFileSpec("lessons/human_body_ru.words.json", 147653L, "137fc2b8ae4f2c18b8a2ff5bb6c50c79e1d9ee9703404225e5c75858e34eadfb"),
    LessonFileSpec("lessons/human_body_en.words.json", 144358L, "420598d2f90e264e8b3e272445100fcad6297e5ae6fbb59bf3b731e5abab7f7d"),
    LessonFileSpec("lessons/osteology_uz.words.json", 114828L, "555ea21cd222bb4a72db68568cd7466b1b5a6765cbfd7a1302aadeecbb8e12ab"),
    LessonFileSpec("lessons/osteology_ru.words.json", 129803L, "be7c4ded0d32950e18bf94a0d927cbc5e3936074744e4d4bc37c60d00911a74a"),
    LessonFileSpec("lessons/osteology_en.words.json", 128841L, "a6e47bbc7a8764f6a5e351283694ad7ee49a39290aa175a231c503ca22b773b8"),
    LessonFileSpec("lessons/cardiac_pathology_uz.words.json", 298850L, "c25153ce1aecdad4417d77ff37982ea0ba3bae2b5b916ea359d3496bd76c3421"),
    LessonFileSpec("lessons/cardiac_pathology_ru.words.json", 345234L, "5eac4389c16ac3063144b6387ae0d78b58278f7f90df8cd324857152611b8a3b"),
    LessonFileSpec("lessons/cardiac_pathology_en.words.json", 313628L, "9101684d5189e049837db62262a31036bcab05d99625172e5778e3f64413347d"),
)
fun textLayerPath(pdfPath: String) = pdfPath.removeSuffix(".pdf") + ".words.json"

object PdfTextLayers {
    fun target(context: Context, spec: LessonFileSpec) = File(File(context.noBackupFilesDir, "pdf-text"), "${spec.sha256}.json")

    /** The text layer only if it is already on the phone (never downloads), e.g. for note excerpts in the profile. */
    fun cached(context: Context, pdfPath: String): List<PdfTextPage>? {
        val spec = textLayerSpecs.find { it.path == textLayerPath(pdfPath) } ?: return null
        val file = target(context, spec)
        return if (file.isFile && file.length() == spec.bytes) try { parsePdfText(file.readText()) } catch (_: Exception) { null } else null
    }

    /** The PDF's text layer, downloaded once and kept for offline use; null when the PDF has none. */
    suspend fun load(context: Context, pdfPath: String): List<PdfTextPage>? = withContext(Dispatchers.IO) {
        val spec = textLayerSpecs.find { it.path == textLayerPath(pdfPath) } ?: return@withContext null
        val file = target(context, spec)
        if (!(file.isFile && file.length() == spec.bytes)) {
            file.parentFile?.mkdirs()
            transferLesson(hostedUrl(spec.path), spec, file)
        }
        try { parsePdfText(file.readText()) } catch (e: Exception) { file.delete(); throw e }
    }
}

/** A highlighted run of words on one page, with an optional note. */
data class PdfMark(val id: String, val page: Int, val start: Int, val end: Int, val color: Int, val note: String, val created: Long) {
    fun covers(page: Int, word: Int) = page == this.page && word in start..end
}

val markColours = listOf(0xFFFFE066.toInt(), 0xFF9BE58A.toInt(), 0xFFFFA8C5.toInt(), 0xFF8EC9FF.toInt())

/** Highlights and notes per account and per PDF file (each language edition keeps its own). */
class PdfMarkStore(context: Context, accountId: String?) {
    private val prefs = context.getSharedPreferences("medstudy_pdfmarks_${accountId ?: "guest"}", Context.MODE_PRIVATE)
    fun marks(path: String): List<PdfMark> = try {
        val array = JSONArray(prefs.getString(path, "[]"))
        (0 until array.length()).map { i -> array.getJSONObject(i).let {
            PdfMark(it.getString("id"), it.getInt("page"), it.getInt("start"), it.getInt("end"), it.getInt("color"), it.optString("note"), it.getLong("created")) } }
            .sortedWith(compareBy({ it.page }, { it.start }))
    } catch (_: Exception) { emptyList() }
    fun save(path: String, marks: List<PdfMark>) {
        val array = JSONArray()
        marks.forEach { m -> array.put(JSONObject().put("id", m.id).put("page", m.page).put("start", m.start).put("end", m.end)
            .put("color", m.color).put("note", m.note).put("created", m.created)) }
        prefs.edit().putString(path, array.toString()).apply()
    }
    /** Highlights across every PDF edition of this account. */
    fun allMarks(): List<PdfMark> = prefs.all.keys.flatMap { marks(it) }
    /** The PDF files that have at least one highlight. */
    fun paths(): List<String> = prefs.all.keys.filter { marks(it).isNotEmpty() }.sorted()
    fun upsert(path: String, mark: PdfMark): List<PdfMark> = (marks(path).filter { it.id != mark.id } + mark).also { save(path, it) }
    fun delete(path: String, id: String): List<PdfMark> = marks(path).filter { it.id != id }.also { save(path, it) }
}

/** The text of a word range, joined with spaces. */
fun pageText(page: PdfTextPage, start: Int, end: Int): String =
    page.words.subList(start.coerceAtLeast(0), (end + 1).coerceAtMost(page.words.size)).joinToString(" ") { it.text }

/** The word under (x, y) in page units, or the nearest one on that line when the finger lands between words. */
fun wordAt(page: PdfTextPage, x: Float, y: Float): Int? {
    page.words.indexOfFirst { it.contains(x, y) }.takeIf { it >= 0 }?.let { return it }
    val sameLine = page.words.withIndex().filter { y in it.value.top..it.value.bottom }
    return sameLine.minByOrNull { (_, w) -> minOf(kotlin.math.abs(x - w.left), kotlin.math.abs(x - w.right)) }
        ?.takeIf { (_, w) -> minOf(kotlin.math.abs(x - w.left), kotlin.math.abs(x - w.right)) < 0.04f }?.index
}

private val wordEdges = Regex("^[^\\p{L}\\p{N}]+|[^\\p{L}\\p{N}]+$")
fun cleanWord(text: String) = text.replace(wordEdges, "")

/**
 * Dictionary entries for the tapped word: a two-word Latin term starting here ("processus spinosus") first,
 * then the word itself in Latin, then the word as a translation in the interface language.
 */
internal fun lookupWord(terms: List<OnlineTerm>, page: PdfTextPage, index: Int, language: DictionaryLanguage): List<OnlineTerm> {
    val word = cleanWord(page.words[index].text)
    if (word.length < 2) return emptyList()
    val next = page.words.getOrNull(index + 1)?.let { cleanWord(it.text) }.orEmpty()
    val phrase = dictionaryQuery("$word $next")
    val single = dictionaryQuery(word)
    val byLatin = terms.filter { dictionaryQuery(it.latin) == phrase } + terms.filter { dictionaryQuery(it.latin) == single }
    val byTranslation = if (byLatin.isNotEmpty()) emptyList() else terms.filter { t ->
        dictionaryQuery(t.translation(language)).split(Regex("[;,]")).any { it.trim() == single }
    }
    val result = (byLatin + byTranslation).distinctBy { it.latin }
    return result.ifEmpty { searchDictionary(terms, word, language).take(3) }.take(6)
}

/** Where a query occurs: (page, first word, last word) for every run of words matching the query's words. */
fun searchPdf(pages: List<PdfTextPage>, query: String): List<Triple<Int, Int, Int>> {
    val tokens = dictionaryQuery(query).split(' ').filter { it.isNotBlank() }
    if (tokens.isEmpty() || tokens.joinToString("").length < 2) return emptyList()
    val hits = mutableListOf<Triple<Int, Int, Int>>()
    pages.forEachIndexed { p, page ->
        val words = page.words.map { dictionaryQuery(cleanWord(it.text)) }
        for (i in words.indices) {
            if (i + tokens.size > words.size) break
            val match = tokens.indices.all { k ->
                val w = words[i + k]
                if (tokens.size == 1) w.contains(tokens[k]) else if (k == tokens.lastIndex) w.startsWith(tokens[k]) else w == tokens[k]
            }
            if (match) hits += Triple(p, i, i + tokens.size - 1)
        }
    }
    return hits
}
