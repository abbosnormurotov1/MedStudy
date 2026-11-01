package com.medstudy.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28])
class DictionaryReview130Test {
    private fun document()=JSONObject(ApplicationProvider.getApplicationContext<Context>().assets.open("dictionary/catalog-v4.json").bufferedReader().use { it.readText() })
    @Test fun everyMissingUzbekTranslationIsAddedWithoutChangingSuppliedRussian() {
        val doc=document();val terms=OnlineDictionary.parseCatalog(doc.toString());val by=terms.associateBy {it.latin}
        val fixture=JSONArray(javaClass.getResource("/missing-uz-130-fixture.json")!!.readText())
        assertEquals(1554,fixture.length())
        repeat(fixture.length()) { n ->
            val row=fixture.getJSONObject(n);val term=by.getValue(row.getString("latin"))
            assertEquals(term.latin,row.getString("ru"),term.russian)
            assertEquals(term.latin,row.getString("uz"),term.uzbek)
            assertTrue(searchDictionary(terms,term.latin,DictionaryLanguage.UZ).contains(term))
            assertTrue(searchDictionary(terms,term.uzbek,DictionaryLanguage.UZ,true).contains(term))
        }
        val entries=doc.getJSONArray("entries")
        repeat(entries.length()) { n ->
            val row=entries.getJSONObject(n)
            if(row.has("userRu")) assertTrue(row.getString("uz").isNotBlank())
        }
    }
    @Test fun rejectedHeadsAreAbsentAndClearedLanguagesAreNotSearchable() {
        val terms=OnlineDictionary.parseCatalog(document().toString());val heads=terms.map {it.latin}.toSet()
        val removed=JSONArray(javaClass.getResource("/removed-130-fixture.json")!!.readText())
        assertEquals(1150,removed.length())
        repeat(removed.length()) { n ->
            val row=removed.getJSONObject(n).getJSONObject("entry")
            assertFalse(row.has("userUz"));assertFalse(row.has("userRu"));assertNotEquals("book",row.getString("origin"))
            assertFalse(heads.contains(row.getString("latin")))
        }
        assertFalse(heads.contains("nervus cardiacus cervicalis inferior"))
        val nape=terms.single {it.latin=="nucha"}
        assertTrue(nape.russian.isBlank());assertTrue(nape.uzbek.isNotBlank());assertEquals("nape",nape.english)
        assertFalse(searchDictionary(terms,"nucha",DictionaryLanguage.RU).contains(nape))
        assertTrue(searchDictionary(terms,"nucha",DictionaryLanguage.UZ).contains(nape))
        val scabies=terms.single {it.latin=="scabies"}
        assertTrue(scabies.russian.isBlank());assertTrue(scabies.uzbek.isNotBlank())
        assertEquals(8318,terms.size);assertEquals(8318,terms.count {it.uzbek.isNotBlank()})
        assertEquals(8074,terms.count {it.russian.isNotBlank()});assertEquals(6659,terms.count {it.english.isNotBlank()})
    }
    @Test fun assistantReviewRejectsTamperedTranslationsMetadataAndLanguageAvailability() {
        for(mode in listOf("value","duplicate-id","method","expert-claim","languages","review-count")) {
            val doc=document();val rows=doc.getJSONArray("entries")
            val reviewed=(0 until rows.length()).map { rows.getJSONObject(it) }.filter {it.has("assistantReviewedTranslations")}
            val row=reviewed.first();val translations=row.getJSONObject("assistantReviewedTranslations");val lang=translations.keys().next();val item=translations.getJSONObject(lang)
            when(mode) {
                "value" -> row.put(lang,"tampered")
                "duplicate-id" -> reviewed[1].getJSONObject("assistantReviewedTranslations").let {it.getJSONObject(it.keys().next()).put("reviewId",item.getString("reviewId"))}
                "method" -> item.put("method","unchecked")
                "expert-claim" -> doc.getJSONObject("assistantReview").put("expertValidated",true)
                "languages" -> row.put("availableLanguages",JSONArray().put("RU"))
                else -> doc.getJSONObject("assistantReview").put("activeReviewedCells",0)
            }
            try {OnlineDictionary.parseCatalog(doc.toString());fail("Expected rejection: $mode")} catch(_:IllegalArgumentException) {}
        }
    }
    @Test fun badgeFollowsRequestedThresholds() {
        assertEquals("5000+",dictionarySizeLabel(6000))
        assertEquals("5000+",dictionarySizeLabel(6899))
        assertEquals("7000",dictionarySizeLabel(6900))
        assertEquals("7000",dictionarySizeLabel(7000))
        assertEquals("7000+",dictionarySizeLabel(7001))
        assertEquals("7000+",dictionarySizeLabel(7100))
        assertEquals("7000+",dictionarySizeLabel(OnlineDictionary.CATALOG_SIZE))
    }
}
