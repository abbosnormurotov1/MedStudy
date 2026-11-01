package com.medstudy.app

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28])
class OnlineDictionaryTest {
    private fun terms(): List<OnlineTerm> {
        val context=androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        return OnlineDictionary.parseCatalog(context.assets.open("dictionary/catalog-v4.json").bufferedReader().use {it.readText()})
    }
    private fun authorGlosses(): Map<String,String> {
        val result=mutableMapOf<String,String>()
        listOf("user-anatomy-fixture.json","user-anatomy-123-fixture.json","user-anatomy-124-fixture.json","user-anatomy-125-fixture.json","user-anatomy-126-fixture.json","user-anatomy-127-fixture.json","user-anatomy-128-fixture.json").forEach { name ->
            val fixture=org.json.JSONArray(javaClass.getResource("/$name")!!.readText())
            repeat(fixture.length()) { i -> fixture.getJSONObject(i).let { result[dictionaryQuery(it.getString("latin"))]=it.getString("uz") } }
        }
        return result
    }
    private fun authorRussianGlosses(): Map<String,String> {
        val result=mutableMapOf<String,String>()
        listOf("user-russian-129-fixture.json","user-russian-1210-fixture.json","user-russian-1211-fixture.json","user-russian-1212-fixture.json","user-russian-1213-fixture.json").forEach { name ->
            val rows=org.json.JSONArray(javaClass.getResource("/$name")!!.readText())
            repeat(rows.length()) { n -> val row=rows.getJSONObject(n);result[dictionaryQuery(row.getString("latin"))]=row.getString("ru") }
        }
        return result
    }
    @Test fun expandedCatalogPreservesBookEvidenceAndAuthorCorrections() {
        val result=terms()
        val context=androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        assertFalse(context.assets.list("dictionary")!!.contains("translations-v1.json"))
        assertEquals(8318,result.size)
        assertEquals(8318,result.map { dictionaryQuery(it.latin) }.distinct().size)
        assertEquals(8074,result.count { it.russian.isNotBlank() })
        assertEquals(6659,result.count { it.uzbek.isNotBlank() && it.english.isNotBlank() })
        assertTrue(result.flatMap { it.bookSenses }.all { it.pages.all { page -> page in 117..147 } })
        assertEquals(6659,result.count { it.english.isNotBlank() })
        assertEquals(1256,result.count { it.bookSenses.isNotEmpty() })
        assertEquals("Umurtqa pog‘onasi",result.single { it.latin=="columna vertebralis" }.uzbek)
        assertEquals(listOf(120),result.single {it.latin=="columna vertebralis"}.bookSenses.single().pages)
    }
    @Test fun phrasesMatchCaseWhitespaceAndUzbekApostrophes() {
        val terms=terms()
        assertEquals("columna vertebralis",searchDictionary(terms," COLUMNA   VERTEBRALIS ").first().latin)
        assertEquals("columna vertebralis",searchDictionary(terms,"umurtqa pog'onasi",DictionaryLanguage.UZ,true).first().latin)
        assertTrue(searchDictionary(terms,"vertebral column",DictionaryLanguage.EN,true).any {it.latin=="columna vertebralis"})
        assertTrue(searchDictionary(terms,"aer").any {it.latin=="aër"})
        assertTrue(searchDictionary(terms,"zzzznonexistent").isEmpty())
        assertEquals(8074,searchDictionary(terms,"",DictionaryLanguage.RU,true).size)
    }
    @Test fun malformedBookDataFailsRatherThanShowingInventedFallbackGlosses() {
        try { OnlineDictionary.parseCatalog("{\"schema\":1}");fail("Expected rejection") } catch(_:Exception) {}
    }
    @Test fun videoSeekingClampsAtBothEndsAndBookmarkIsAccountSpecific() {
        assertEquals(0L,videoSeekTarget(4000,-10000,15000))
        assertEquals(15000L,videoSeekTarget(10000,10000,15000))
        assertEquals(12000L,videoSeekTarget(2000,10000,-1))
        val ctx=androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val first=MediaProgressStore(ctx,"first");first.saveVideoBookmark("test.mp4",45000)
        assertEquals(45000L,MediaProgressStore(ctx,"first").videoBookmark("test.mp4"))
        assertNull(MediaProgressStore(ctx,"other").videoBookmark("test.mp4"))
    }
    @Test fun originalBookEvidenceIsRetainedWhileAuthorGlossesTakePrecedence() {
        val original=org.json.JSONObject(javaClass.getResource("/book-glossary-v2-fixture.json")!!.readText()).getJSONArray("entries")
        val result=terms().associateBy { dictionaryQuery(it.latin) }
        val supplied=authorGlosses()
        repeat(original.length()) { i ->
            val row=original.getJSONObject(i);val senses=row.getJSONArray("senses")
            val expected=(0 until senses.length()).map {senses.getJSONObject(it).getString("uz")}.distinct().joinToString("; ")
            val term=result.getValue(dictionaryQuery(row.getString("latin")))
            assertEquals(row.getString("latin"),expected,term.bookSenses.map { it.uzbek }.distinct().joinToString("; "))
            assertEquals(row.getString("latin"),supplied[dictionaryQuery(row.getString("latin"))] ?: expected,term.uzbek)
        }
    }
    @Test fun everySuppliedTermHasExactUzbekGlossAndWorksInBothDirections() {
        val fixture=org.json.JSONArray(javaClass.getResource("/user-anatomy-fixture.json")!!.readText())
        val result=terms()
        val currentGlosses=authorGlosses()
        assertEquals(473,fixture.length())
        repeat(fixture.length()) { i ->
            val row=fixture.getJSONObject(i);val latin=row.getString("latin");val uz=currentGlosses.getValue(dictionaryQuery(latin))
            val term=result.single { dictionaryQuery(it.latin)==dictionaryQuery(latin) }
            assertEquals(latin,uz,term.uzbek)
            assertTrue(searchDictionary(result,latin).contains(term))
            assertTrue(searchDictionary(result,uz,DictionaryLanguage.UZ,true).contains(term))
        }
        assertFalse(result.any { it.latin=="fat pad" || it.latin=="contr actio muscularis" || it.latin=="tendon" })
        assertEquals("Pay",result.single { it.latin=="tendo" }.uzbek)
        assertEquals("Suyak",result.single { it.latin=="os" }.uzbek)
    }
    @Test fun secondBatchUsesAuthorGlossesAndSupportsMultilingualReverseSearch() {
        val fixture=org.json.JSONArray(javaClass.getResource("/user-anatomy-123-fixture.json")!!.readText())
        val result=terms()
        val currentGlosses=authorGlosses()
        assertEquals(497,fixture.length())
        repeat(fixture.length()) { i ->
            val row=fixture.getJSONObject(i);val latin=row.getString("latin");val uz=currentGlosses.getValue(dictionaryQuery(latin))
            val term=result.single { dictionaryQuery(it.latin)==dictionaryQuery(latin) }
            assertEquals(latin,uz,term.uzbek)
            assertTrue(searchDictionary(result,latin).contains(term))
            assertTrue(searchDictionary(result,uz,DictionaryLanguage.UZ,true).contains(term))
        }
        val vagus=result.single { it.latin=="nervus vagus" }
        assertEquals("Adashgan nerv",vagus.uzbek)
        assertTrue(searchDictionary(result,"vagus nerve",DictionaryLanguage.EN,true).contains(vagus))
        assertTrue(searchDictionary(result,"блуждающий нерв",DictionaryLanguage.RU,true).contains(vagus))
        assertFalse(result.any { it.latin.contains("nod us") })
        assertTrue(result.any { it.latin=="nodus sinuatrialis" })
    }
    @Test fun thirdBatchKeepsEveryAuthorGlossAndForeignLanguageComparison() {
        val fixture=org.json.JSONArray(javaClass.getResource("/user-anatomy-124-fixture.json")!!.readText())
        val result=terms()
        val currentGlosses=authorGlosses()
        assertEquals(500,fixture.length())
        repeat(fixture.length()) { i ->
            val row=fixture.getJSONObject(i);val latin=row.getString("latin");val uz=currentGlosses.getValue(dictionaryQuery(latin))
            val term=result.single { dictionaryQuery(it.latin)==dictionaryQuery(latin) }
            assertEquals(latin,uz,term.uzbek)
            assertTrue(searchDictionary(result,latin).contains(term))
            assertTrue(searchDictionary(result,uz,DictionaryLanguage.UZ,true).contains(term))
        }
        val bladder=result.single { it.latin=="vesica urinaria" }
        assertTrue(searchDictionary(result,"urinary bladder",DictionaryLanguage.EN,true).contains(bladder))
        assertTrue(searchDictionary(result,"мочевой пузырь",DictionaryLanguage.RU,true).contains(bladder))
        assertEquals("O‘t suyuqligi",result.single { it.latin=="bilis" }.uzbek)
        assertFalse(result.any { it.latin=="bile" })
    }
    @Test fun newestArthrologyGlossesTakePrecedenceAndRemainSearchable() {
        val fixture=org.json.JSONArray(javaClass.getResource("/user-anatomy-125-fixture.json")!!.readText())
        val result=terms()
        val currentGlosses=authorGlosses()
        assertEquals(100,fixture.length())
        assertEquals(3512,authorGlosses().size)
        repeat(fixture.length()) { i ->
            val row=fixture.getJSONObject(i);val latin=row.getString("latin");val uz=currentGlosses.getValue(dictionaryQuery(latin))
            val term=result.single { dictionaryQuery(it.latin)==dictionaryQuery(latin) }
            assertEquals(latin,uz,term.uzbek)
            assertTrue(searchDictionary(result,latin).contains(term))
            assertTrue(searchDictionary(result,uz,DictionaryLanguage.UZ,true).contains(term))
        }
        val laxity=result.single { it.latin=="laxitas articularis" }
        assertTrue(searchDictionary(result,"joint laxity",DictionaryLanguage.EN,true).contains(laxity))
        val sprain=result.single { it.latin=="distorsio" }
        assertTrue(searchDictionary(result,"растяжение связок",DictionaryLanguage.RU,true).contains(sprain))
        assertEquals("Bo‘shlig‘ida disk yoki menisk bo‘lgan bo‘g‘im",result.single { it.latin=="articulatio complexa" }.uzbek)
        assertEquals("Bloksimon bo‘g‘im",result.single { it.latin=="ginglymus" }.uzbek)
    }
    @Test fun largeBatchPreservesDifferentMeaningsAndAllNewTranslations() {
        val fixture=org.json.JSONArray(javaClass.getResource("/user-anatomy-126-fixture.json")!!.readText())
        val result=terms()
        val currentGlosses=authorGlosses()
        assertEquals(890,fixture.length())
        repeat(fixture.length()) { i ->
            val row=fixture.getJSONObject(i);val latin=row.getString("latin");val uz=currentGlosses.getValue(dictionaryQuery(latin))
            val term=result.single { dictionaryQuery(it.latin)==dictionaryQuery(latin) }
            assertEquals(latin,uz,term.uzbek)
            val meanings=row.getJSONArray("providedMeanings")
            if(uz==row.getString("uz")) repeat(meanings.length()) { n -> assertTrue(term.uzbek.split("; ").contains(meanings.getString(n))) }
            assertTrue(searchDictionary(result,latin).contains(term))
            assertTrue(searchDictionary(result,uz,DictionaryLanguage.UZ,true).contains(term))
        }
        val axis=result.single { it.latin=="axis" }
        assertEquals("O‘q; Ikkinchi bo‘yin umurtqasi",axis.uzbek)
        assertTrue(searchDictionary(result,"O‘q",DictionaryLanguage.UZ,true).contains(axis))
        assertTrue(searchDictionary(result,"Ikkinchi bo‘yin umurtqasi",DictionaryLanguage.UZ,true).contains(axis))
        assertTrue(searchDictionary(result,"magnetic resonance imaging",DictionaryLanguage.EN,true).any { it.latin=="imaginatio resonantiae magneticae" })
        assertTrue(searchDictionary(result,"роговица",DictionaryLanguage.RU,true).any { it.latin=="cornea" })
        assertFalse(result.any { it.latin.contains("&#") || it.uzbek.contains("&#") || it.latin=="tendon" })
        assertTrue(result.any { it.latin=="reconstructio multiplanaris" })
    }
    @Test fun finalLargeBatchRetainsAllProvidedMeaningsAndSearchDirections() {
        val fixture=org.json.JSONArray(javaClass.getResource("/user-anatomy-127-fixture.json")!!.readText())
        val result=terms()
        val indexed=result.associateBy { dictionaryQuery(it.latin) }
        val currentGlosses=authorGlosses()
        assertEquals(1381,fixture.length())
        repeat(fixture.length()) { i ->
            val row=fixture.getJSONObject(i);val latin=row.getString("latin");val uz=currentGlosses.getValue(dictionaryQuery(latin))
            val term=indexed.getValue(dictionaryQuery(latin))
            assertEquals(latin,uz,term.uzbek)
            val meanings=row.getJSONArray("providedMeanings")
            if(uz==row.getString("uz")) repeat(meanings.length()) { n -> assertTrue(term.uzbek.split("; ").contains(meanings.getString(n))) }
            assertTrue(searchDictionary(result,latin).contains(term))
            assertTrue(searchDictionary(result,uz,DictionaryLanguage.UZ,true).contains(term))
        }
        val muscle=indexed.getValue("musculus abductor digiti minimi")
        assertTrue(muscle.uzbek.contains("Jimjiloqni uzoqlashtiruvchi mushak"))
        assertTrue(muscle.uzbek.contains("Oyoqning kichik barmog‘ini uzoqlashtiruvchi mushak"))
        assertTrue(searchDictionary(result,"cardiac conduction system",DictionaryLanguage.EN,true).any { it.latin=="systema conducens cordis" })
        assertTrue(searchDictionary(result,"рефлекс мочеиспускания",DictionaryLanguage.RU,true).any { it.latin=="reflexus micturitionis" })
        assertTrue(indexed.containsKey("conductio excitationis"))
        assertTrue(indexed.containsKey("rigiditas muscularis"))
        assertTrue(indexed.containsKey("nodi lymphatici parasternales"))
        assertFalse(result.any { it.latin.contains("condu c tio") || it.latin.contains("rig iditas") })
    }
    @Test fun sensoryAndVisceralBatchSupportsAllSearchDirections() {
        val fixture=org.json.JSONArray(javaClass.getResource("/user-anatomy-128-fixture.json")!!.readText())
        val result=terms();val indexed=result.associateBy { dictionaryQuery(it.latin) }
        assertEquals(1031,fixture.length())
        repeat(fixture.length()) { i ->
            val row=fixture.getJSONObject(i);val latin=row.getString("latin");val uz=row.getString("uz")
            val term=indexed.getValue(dictionaryQuery(latin))
            assertEquals(latin,uz,term.uzbek)
            assertTrue(searchDictionary(result,latin).contains(term))
            assertTrue(searchDictionary(result,uz,DictionaryLanguage.UZ,true).contains(term))
        }
        val apparatus=indexed.getValue("apparatus lacrimalis")
        assertTrue(searchDictionary(result,"lacrimal apparatus",DictionaryLanguage.EN,true).contains(apparatus))
        assertTrue(searchDictionary(result,"слёзный аппарат",DictionaryLanguage.RU,true).contains(apparatus))
        val lymph=indexed.getValue("vasa lymphatica afferentia")
        assertTrue(searchDictionary(result,"afferent lymphatic",DictionaryLanguage.EN,true).contains(lymph))
        assertTrue(searchDictionary(result,"приносящие лимфатические",DictionaryLanguage.RU,true).contains(lymph))
        assertEquals("Ko‘z olmasi ekvatori",indexed.getValue("aequator bulbi").uzbek)
        assertFalse(indexed.containsKey("equator bulbi"))
        assertTrue(indexed.containsKey("terminologia anatomica"))
    }
    @Test fun russianAuthorGlossesRemainSearchableWithoutReplacingUzbekOrEnglish() {
        val fixture=org.json.JSONArray(javaClass.getResource("/user-russian-129-fixture.json")!!.readText())
        val result=terms();val indexed=result.associateBy { dictionaryQuery(it.latin) }
        val currentRussian=authorRussianGlosses()
        assertEquals(952,fixture.length())
        repeat(fixture.length()) { i ->
            val row=fixture.getJSONObject(i);val latin=row.getString("latin");val ru=currentRussian.getValue(dictionaryQuery(latin))
            val term=indexed.getValue(dictionaryQuery(latin))
            assertEquals(latin,ru,term.russian)
            assertTrue(searchDictionary(result,latin,DictionaryLanguage.RU).contains(term))
            assertTrue(searchDictionary(result,ru,DictionaryLanguage.RU,true).contains(term))
            val meanings=row.getJSONArray("providedMeanings")
            if(ru==row.getString("ru")) repeat(meanings.length()) { n ->
                assertTrue(searchDictionary(result,meanings.getString(n),DictionaryLanguage.RU,true).contains(term))
            }
        }
        val axis=indexed.getValue("axis")
        assertEquals("O‘q; Ikkinchi bo‘yin umurtqasi",axis.uzbek)
        assertTrue(axis.russian.contains("Ось"))
        assertTrue(axis.russian.contains("Осевой позвонок"))
        assertFalse(indexed.containsKey("sut ura"))
        assertTrue(indexed.getValue("sutura").russian.contains("Шов"))
        val human=indexed.getValue("anatomia humana")
        assertTrue(searchDictionary(result,"human anatomy",DictionaryLanguage.EN,true).contains(human))
        assertTrue(searchDictionary(result,"Odam anatomiyasi",DictionaryLanguage.UZ,true).contains(human))
    }
    @Test fun russianOverridesRejectCorruptedGlossesAndWrongLanguageProvenance() {
        val ctx=androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val original=ctx.assets.open("dictionary/catalog-v4.json").bufferedReader().use { it.readText() }
        for(field in listOf("ru","userRuSourceSha256")) {
            val doc=org.json.JSONObject(original);val rows=doc.getJSONArray("entries")
            val target=(0 until rows.length()).map {rows.getJSONObject(it)}.first {it.has("userRu")}
            target.put(field,if(field=="ru") "corrupted" else OnlineDictionary.SOURCE_SHA256)
            try { OnlineDictionary.parseCatalog(doc.toString());fail("Expected rejection for $field") } catch(_:IllegalArgumentException) {}
        }
    }
    @Test fun secondRussianBatchKeepsEditsAndNowHasReviewedUzbek() {
        val fixture=org.json.JSONArray(javaClass.getResource("/user-russian-1210-fixture.json")!!.readText())
        val result=terms();val by=result.associateBy {dictionaryQuery(it.latin)}
        val currentRussian=authorRussianGlosses()
        assertEquals(984,fixture.length())
        repeat(fixture.length()) { i ->
            val row=fixture.getJSONObject(i);val term=by.getValue(dictionaryQuery(row.getString("latin")))
            assertEquals(currentRussian.getValue(dictionaryQuery(term.latin)),term.russian)
            assertTrue(searchDictionary(result,term.latin,DictionaryLanguage.RU).contains(term))
            assertTrue(searchDictionary(result,term.russian,DictionaryLanguage.RU,true).contains(term))
        }
        val russianOnly=result.filter {it.english.isBlank() && it.uzbek.isBlank()}
        assertEquals(0,russianOnly.size)
        assertEquals(8318,searchDictionary(result,"",DictionaryLanguage.UZ).size)
        assertEquals(6659,searchDictionary(result,"",DictionaryLanguage.EN).size)
        val tendon=by.getValue("tendo musculi bicipitis brachii")
        assertFalse(russianOnly.contains(tendon))
        assertTrue(searchDictionary(result,"сухожилие двуглавой мышцы плеча",DictionaryLanguage.RU,true).contains(tendon))
        assertTrue(searchDictionary(result,tendon.latin,DictionaryLanguage.EN).isEmpty())
        assertTrue(searchDictionary(result,tendon.latin,DictionaryLanguage.UZ).contains(tendon))
        assertEquals("Голосовой аппарат",by.getValue("glottis").russian)
        assertEquals("Голосовая щель",by.getValue("rima glottidis").russian)
        assertEquals("Пращевидная связка полового члена",by.getValue("ligamentum fundiforme penis").russian)
        assertEquals("Сумка пяточного сухожилия",by.getValue("bursa tendinis calcanei").russian)
        assertFalse(result.any {it.latin.startsWith("tendon musculi") || it.latin=="spleen" || it.latin=="testosterone"})
    }
    @Test fun partialTranslationsRequireAccurateScopeAndAuthor() {
        val ctx=androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val original=ctx.assets.open("dictionary/catalog-v4.json").bufferedReader().use {it.readText()}
        for(mode in listOf("missing-scope","unexpected-english","missing-author")) {
            val doc=org.json.JSONObject(original);val rows=doc.getJSONArray("entries")
            val row=(0 until rows.length()).map {rows.getJSONObject(it)}.first {it.optString("translationScope")=="UZ_RU"}
            when(mode) { "missing-scope" -> row.remove("translationScope"); "unexpected-english" -> row.put("en","invented"); else -> row.remove("userRu") }
            try {OnlineDictionary.parseCatalog(doc.toString());fail("Expected rejection: $mode")} catch(_:IllegalArgumentException) {}
        }
    }
    @Test fun thirdRussianBatchPreservesDistinctSensesAndRemovesHiddenCharacters() {
        val fixture=org.json.JSONArray(javaClass.getResource("/user-russian-1211-fixture.json")!!.readText())
        val result=terms();val by=result.associateBy {dictionaryQuery(it.latin)}
        val currentRussian=authorRussianGlosses()
        assertEquals(993,fixture.length())
        assertEquals(4115,authorRussianGlosses().size)
        repeat(fixture.length()) { i ->
            val row=fixture.getJSONObject(i);val term=by.getValue(dictionaryQuery(row.getString("latin")))
            assertEquals(currentRussian.getValue(dictionaryQuery(term.latin)),term.russian)
            assertTrue(searchDictionary(result,term.latin,DictionaryLanguage.RU).contains(term))
            assertTrue(searchDictionary(result,term.russian,DictionaryLanguage.RU,true).contains(term))
            val senses=row.getJSONArray("providedMeanings")
            if(term.russian==row.getString("ru")) repeat(senses.length()) { n -> assertTrue(searchDictionary(result,senses.getString(n),DictionaryLanguage.RU,true).contains(term)) }
        }
        assertEquals("Ногтевой валик",by.getValue("vallum unguis").russian)
        assertEquals("Глазная ветвь тройничного нерва",by.getValue("ramus ophthalmicus nervi trigemini").russian)
        assertTrue(by.getValue("positio anatomica").russian.contains("Анатомическое положение тела"))
        assertTrue(searchDictionary(result,"Шея",DictionaryLanguage.RU,true).contains(by.getValue("collum")))
        assertTrue(searchDictionary(result,"Голова",DictionaryLanguage.RU,true).contains(by.getValue("caput")))
        assertTrue(by.containsKey("lutropinum"))
        assertTrue(by.containsKey("formatio reticularis"))
        assertTrue(by.containsKey("axillaris"))
        assertFalse(result.any {it.latin.any {ch -> Character.getType(ch)==Character.FORMAT.toInt()} || it.latin=="tendon" || it.latin=="valium unguis" || it.latin=="equator bulbi"})
        assertEquals(0,result.count {it.english.isBlank() && it.uzbek.isBlank()})
        assertEquals(6659,searchDictionary(result,"",DictionaryLanguage.EN).size)
        assertEquals(8318,searchDictionary(result,"",DictionaryLanguage.UZ).size)
    }
    @Test fun fourthRussianBatchKeepsHemorrhageSensesAndPriorCorrections() {
        val fixture=org.json.JSONArray(javaClass.getResource("/user-russian-1212-fixture.json")!!.readText())
        val result=terms();val by=result.associateBy {dictionaryQuery(it.latin)}
        val currentRussian=authorRussianGlosses()
        assertEquals(983,fixture.length())
        repeat(fixture.length()) { i ->
            val row=fixture.getJSONObject(i);val term=by.getValue(dictionaryQuery(row.getString("latin")))
            assertEquals(currentRussian.getValue(dictionaryQuery(term.latin)),term.russian)
            assertTrue(searchDictionary(result,term.latin,DictionaryLanguage.RU).contains(term))
            assertTrue(searchDictionary(result,term.russian,DictionaryLanguage.RU,true).contains(term))
        }
        val hemorrhage=by.getValue("haemorrhagia")
        assertTrue(searchDictionary(result,"Кровотечение",DictionaryLanguage.RU,true).contains(hemorrhage))
        assertTrue(searchDictionary(result,"Кровоизлияние",DictionaryLanguage.RU,true).contains(hemorrhage))
        assertEquals("Голосовой аппарат",by.getValue("glottis").russian)
        assertEquals("Эндопротез",by.getValue("endoprothesis").russian)
        assertEquals("Кровяное давление",by.getValue("pressio sanguinis").russian)
        assertEquals("Оседание эритроцитов",by.getValue("sedimentatio erythrocytorum").russian)
        assertTrue(by.containsKey("frequentia cardiaca"))
        assertTrue(by.containsKey("cellula dendritica"))
        assertTrue(by.containsKey("effectus therapeuticus"))
        assertTrue(by.containsKey("secretum pancreaticum"))
        assertFalse(result.any {it.latin.any {ch -> Character.getType(ch)==Character.FORMAT.toInt()}})
        assertEquals(0,result.count {it.english.isBlank() && it.uzbek.isBlank()})
        assertEquals(8318,searchDictionary(result,"",DictionaryLanguage.UZ).size)
        assertEquals(6659,searchDictionary(result,"",DictionaryLanguage.EN).size)
    }
    @Test fun fifthRussianBatchCorrectsSplitWordsAndKeepsOtherLanguages() {
        val fixture=org.json.JSONArray(javaClass.getResource("/user-russian-1213-fixture.json")!!.readText())
        val result=terms();val by=result.associateBy {dictionaryQuery(it.latin)}
        assertEquals(993,fixture.length())
        assertEquals(4115,authorRussianGlosses().size)
        repeat(fixture.length()) { i ->
            val row=fixture.getJSONObject(i);val term=by.getValue(dictionaryQuery(row.getString("latin")))
            assertEquals(row.getString("ru"),term.russian)
            assertTrue(searchDictionary(result,term.latin,DictionaryLanguage.RU).contains(term))
            assertTrue(searchDictionary(result,term.russian,DictionaryLanguage.RU,true).contains(term))
        }
        assertEquals("Почечный каналец",by.getValue("tubulus renalis").russian)
        assertEquals("Пращевидная связка полового члена",by.getValue("ligamentum fundiforme penis").russian)
        assertEquals("Смещение",by.getValue("dislocatio").russian)
        assertTrue(by.containsKey("sutura sagittalis"))
        assertTrue(by.containsKey("frequentia cordis neonati"))
        assertTrue(by.containsKey("suctio"))
        assertTrue(by.containsKey("gypsum"))
        assertTrue(by.containsKey("pulsoxymetrum"))
        assertTrue(by.containsKey("discus embryonicus"))
        assertTrue(searchDictionary(result,"Вход в малый таз",DictionaryLanguage.RU,true).contains(by.getValue("apertura pelvis superior")))
        assertFalse(result.any {it.latin.contains("sut ura") || it.latin.contains("frequ entia") || it.latin=="gyp sum" || it.latin.contains("inv asio")})
        assertEquals(0,result.count {it.english.isBlank() && it.uzbek.isBlank()})
        assertEquals(8318,searchDictionary(result,"",DictionaryLanguage.UZ).size)
        assertEquals(6659,searchDictionary(result,"",DictionaryLanguage.EN).size)
    }
    @Test fun homographsKeepTheirGrammarAndSourceSpecificMeanings() {
        val os=terms().single { it.latin=="os" }
        assertTrue(os.bookSenses.any {it.uzbek=="og‘iz" && it.form.contains("oris")})
        assertTrue(os.bookSenses.any {it.uzbek=="suyak" && it.form.contains("ossis")})
        assertEquals("Lunj",terms().single {it.latin=="bucca"}.uzbek)
        assertEquals("lunjga oid",terms().single {it.latin=="buccalis"}.uzbek)
        assertEquals("sut",terms().single {it.latin=="lac"}.uzbek)
        assertFalse(terms().any {it.latin.contains("crassum duodenum")})
    }
}
