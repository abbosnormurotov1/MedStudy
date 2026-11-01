package com.medstudy.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import java.text.Normalizer

internal enum class DictionaryLanguage(val code: String, val title: String) {
    UZ("UZ", "O‘zbekcha"), RU("RU", "Русский"), EN("EN", "English");
    companion object { fun from(code: String) = entries.firstOrNull { it.code == code } ?: UZ }
}
internal data class BookSense(val uzbek: String, val form: String, val pages: List<Int>)
internal data class OnlineTerm(val latin: String, val english: String, val uzbek: String, val sourceId: Int?,
    val russian: String = "", val bookSenses: List<BookSense> = emptyList()) {
    fun translation(language: DictionaryLanguage) = when(language) { DictionaryLanguage.UZ -> uzbek; DictionaryLanguage.RU -> russian; DictionaryLanguage.EN -> english }
}

/** Prepared, validated multilingual term catalog. Source bookkeeping is internal. */
internal fun dictionarySizeLabel(count: Int): String = when {
    count>7000 -> "7000+"
    count>=6900 -> "7000"
    else -> "5000+"
}

internal object OnlineDictionary {
    const val CATALOG_SIZE = 8318
    const val SOURCE_SHA256 = "579d8ce116d10e77772ef4d3945d9c1a0ae0dffee2943b4b5cd1e30da9bb864b"
    suspend fun load(context: Context): List<OnlineTerm> = withContext(Dispatchers.IO) {
        parseCatalog(context.assets.open("dictionary/catalog-v4.json").bufferedReader().use { it.readText() })
    }
    fun parseCatalog(payload: String): List<OnlineTerm> {
        val document=org.json.JSONObject(payload)
        require(document.getInt("schema")==4)
        require(document.getJSONObject("bookSource").getString("sha256")==SOURCE_SHA256) { "Unexpected textbook source" }
        val entries=document.getJSONArray("entries")
        require(entries.length()==CATALOG_SIZE)
        val userGlossaries=document.getJSONArray("userGlossaries")
        val sourceHashes=(0 until userGlossaries.length()).map { userGlossaries.getJSONObject(it).getString("sha256") }.toSet()
        require(sourceHashes==setOf(
            "cd57085edff82d33e687c98f78f201f1bffc2423399e566117373813d869cf27",
            "9c0f1047ead82d8aaf9c07b229a1e3b852d6faee49426848f8f93e8a050980f2",
            "c4002711330c299f351628bd4b8a1e84962d6c143a4cce6a3defd0185bd2eeb2",
            "9133e5b70a226a023c214907303599b90a5c7526479d3001dd76be890f78f484",
            "e941b6f8c8099a079e58ec7b7308c7d7b97c28cad2b788640efd162be9946083",
            "fbb0217802a71ee6981d4536ff1b349e0919d52ffca760af8fa916e22a9114ea",
            "c669b94a846ca61bff9f985abfba79580b57a49df3250901c791e3cbf7b4b867",
            "2af77d20c725e43ff78565bd779716613b880e1dee37c209da561de0aead3a14",
            "c156b78c3d25241423c6b565b5e1409a8b0525bee4f0374dcb9c3197890b4867",
            "5c33a74f89ac4786e0bfa1091800fc58f9deb0f2e7137070ee7495d2e7da810e",
            "4e44fca2557e71ff141048f04c8e844a168ebc2a413b7bf7ac0021b6c97275d0",
            "180d1fcc331b072d9a6a9df1cd9937a54489cbd02bd396efd21f198e7d5ea5a9"))
        val russianSourceHashes=(0 until userGlossaries.length()).filter {
            userGlossaries.getJSONObject(it).optString("language","UZ")=="RU"
        }.map { userGlossaries.getJSONObject(it).getString("sha256") }.toSet()
        val uzbekSourceHashes=sourceHashes-russianSourceHashes
        val review=document.getJSONObject("translationReview")
        require(review.getString("edition")=="1.2.14" && !review.getBoolean("expertValidated"))
        val reviewSourceIds=setOf("kolesnikov-ta98","qosimov-2006","usmanxodjayev-2021","author-glossary")
        val reviewIds=mutableSetOf<String>()
        var alignedCells=0
        var assistantCells=0
        val assistantReviewIds=mutableSetOf<String>()
        val assistantReview=document.getJSONObject("assistantReview")
        require(assistantReview.getString("edition")=="1.3.0" && !assistantReview.getBoolean("expertValidated"))
        require(assistantReview.getInt("reviewedOriginalEntries")==6991 && assistantReview.getInt("reviewedOriginalCells")==11323)
        require(assistantReview.getInt("addedUzbekTranslations")==1554 && assistantReview.getInt("removedEntries")==1150)
        val result=(0 until entries.length()).map { index ->
            val row=entries.getJSONObject(index)
            val latin=row.getString("latin").trim()
            require(latin.isNotBlank())
            val array=row.getJSONArray("senses")
            val origin=row.getString("origin")
            require(origin in listOf("book","english","user"))
            require((origin=="book" && array.length()>0) || (origin!="book" && array.length()==0))
            val raw=(0 until array.length()).map { i ->
                val sense=array.getJSONObject(i)
                val uz=sense.getString("uz").trim(); val page=sense.getInt("page"); val form=sense.getString("sourceForm").trim()
                require(uz.isNotBlank() && form.isNotBlank() && page in 117..147)
                val section=sense.getString("section")
                require((section=="latin-uzbek" && page in 117..134) || (section=="uzbek-latin" && page in 135..147))
                BookSense(uz,form,listOf(page))
            }
            val senses=raw.groupBy { dictionaryQuery(it.uzbek) to dictionaryQuery(it.form).replace(" ","") }.values.map { values ->
                values.first().copy(pages=values.flatMap { it.pages }.distinct().sorted())
            }
            val english=row.optString("en").trim()
            val sourceId=if(row.isNull("enSourceId")) null else row.getInt("enSourceId")
            val uzbek=row.getString("uz").trim();val russian=row.getString("ru").trim()
            val scope=row.optString("translationScope")
            val available=listOf("UZ" to uzbek,"RU" to russian,"EN" to english).filter { it.second.isNotBlank() }.map { it.first }
            require(uzbek.isNotBlank()) { "Missing Uzbek translation" }
            require(scope==if(available.size==3) "" else available.joinToString("_")) { "Invalid translation scope" }
            val declared=row.getJSONArray("availableLanguages")
            require((0 until declared.length()).map {declared.getString(it)}==available) { "Incorrect available languages" }
            // Explicit author corrections take precedence; retain the original book senses internally.
            val userUz=if(row.has("userUz")) row.getString("userUz").trim() else null
            if(userUz!=null) {
                require(userUz.isNotBlank() && uzbek==userUz) { "Author gloss was replaced" }
                require(row.getString("userSourceSha256") in uzbekSourceHashes)
            }
            else if(origin=="book") require(uzbek==senses.map { it.uzbek }.distinct().joinToString("; ")) { "Book gloss was replaced" }
            val userRu=if(row.has("userRu")) row.getString("userRu").trim() else null
            if(userRu!=null) {
                require(userRu.isNotBlank() && russian==userRu) { "Author Russian gloss was replaced" }
                require(row.getString("userRuSourceSha256") in russianSourceHashes)
            }
            row.optJSONObject("reviewedTranslations")?.let { translations ->
                val languages=translations.keys().asSequence().toList()
                require(languages.isNotEmpty() && languages.all { it=="uz" || it=="ru" })
                languages.forEach { language ->
                    val item=translations.getJSONObject(language)
                    val actual=if(language=="uz") uzbek else russian
                    require(actual.isNotBlank() && item.getString("value")==actual) { "Reviewed translation was replaced" }
                    require(item.getString("sourceId") in reviewSourceIds) { "Unknown review source" }
                    require(item.getString("reviewId").matches(Regex("Q1214-\\d{4}")) && reviewIds.add(item.getString("reviewId"))) { "Invalid or duplicate review id" }
                    require(if(language=="uz") userUz==null && origin!="book" else userRu==null) { "Review cannot override author or book" }
                    alignedCells++
                }
            }
            row.optJSONObject("assistantReviewedTranslations")?.let { translations ->
                translations.keys().forEach { language ->
                    require(language in listOf("uz","ru","en"))
                    val item=translations.getJSONObject(language)
                    val actual=when(language) { "uz"->uzbek; "ru"->russian; else->english }
                    require(actual.isNotBlank() && item.getString("value")==actual) { "Assistant-reviewed translation was replaced" }
                    require(item.getString("method")=="assistant-medical-semantic-review")
                    require(item.getString("reviewId").matches(Regex("A130-(?:new-)?[0-9]+-(?:uz|ru|en)")) && assistantReviewIds.add(item.getString("reviewId")))
                    require(when(language) { "uz"->userUz==null && origin!="book"; "ru"->userRu==null; else->sourceId==null }) { "Assistant review cannot overwrite supplied translations" }
                    assistantCells++
                }
            }
            require(origin!="user" || userUz!=null || userRu!=null)
            OnlineTerm(latin,english,uzbek,sourceId,russian,bookSenses=senses)
        }
        require(result.map { dictionaryQuery(it.latin) }.distinct().size==result.size) { "Duplicate textbook headword" }
        require(document.getJSONObject("coverage").getInt("entries")==result.size)
        require((0 until entries.length()).count { entries.getJSONObject(it).has("userUz") }==document.getInt("userOverrideCount"))
        require((0 until entries.length()).count { entries.getJSONObject(it).has("userRu") }==document.getInt("userRussianOverrideCount"))
        require((0 until entries.length()).count { entries.getJSONObject(it).optString("translationScope")=="RU" }==document.getInt("russianOnlyEntryCount"))
        require((0 until entries.length()).count { entries.getJSONObject(it).optString("translationScope")=="UZ_RU" }==document.getInt("uzbekRussianEntryCount"))
        require(alignedCells==review.getInt("alignedCells"))
        require(assistantCells==assistantReview.getInt("activeReviewedCells"))
        require(result.count { it.russian.isNotBlank() }==document.getJSONObject("coverage").getInt("russianEntries"))
        require(result.count { it.uzbek.isNotBlank() }==document.getJSONObject("coverage").getInt("uzbekEntries"))
        require(result.count { it.english.isNotBlank() }==document.getJSONObject("coverage").getInt("englishEntries"))
        return result
    }
}

private val dictionarySpaces = Regex("\\s+")
private val dictionaryMarks = Regex("\\p{M}+")
internal fun dictionaryQuery(value: String): String = normalizedSearch(Normalizer.normalize(value, Normalizer.Form.NFD).replace(dictionaryMarks, "")).replace('ё','е').replace(dictionarySpaces, " ").trim()
internal fun searchDictionary(terms: List<OnlineTerm>, query: String, language: DictionaryLanguage = DictionaryLanguage.UZ, reverse: Boolean = false): List<OnlineTerm> {
    val phrase=dictionaryQuery(query)
    val available=terms.filter { it.translation(language).isNotBlank() }
    if(phrase.isBlank()) return available
    val words=phrase.split(' ').filter { it.isNotBlank() }
    fun source(term: OnlineTerm)=dictionaryQuery(if(reverse) term.translation(language) else term.latin)
    return available.filter { term -> val input=source(term); words.all { it in input } }.sortedWith(
        compareBy<OnlineTerm> { val input=source(it);when { input==phrase->0;input.startsWith(phrase)->1;phrase in input->2;else->3 } }
            .thenBy { source(it) }.thenBy { it.latin.lowercase(Locale.ROOT) })
}

@Composable
internal fun rememberInternetConnection(context: Context): Boolean {
    val manager=remember(context) { context.getSystemService(ConnectivityManager::class.java) }
    fun connected(): Boolean = manager?.getNetworkCapabilities(manager.activeNetwork)?.let {
        it.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) && it.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    } ?: false
    var online by remember { mutableStateOf(connected()) }
    DisposableEffect(manager) {
        val callback=object:ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { online=connected() }
            override fun onLost(network: Network) { online=connected() }
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) { online=connected() }
        }
        manager?.registerDefaultNetworkCallback(callback)
        online=connected()
        onDispose { manager?.unregisterNetworkCallback(callback) }
    }
    return online
}
