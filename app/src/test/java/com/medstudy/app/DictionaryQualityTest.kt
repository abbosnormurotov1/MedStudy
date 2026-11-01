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
class DictionaryQualityTest {
    private fun document()=JSONObject(ApplicationProvider.getApplicationContext<Context>().assets.open("dictionary/catalog-v4.json").bufferedReader().use { it.readText() })
    private fun fixture()=JSONArray(javaClass.getResource("/quality-1214-fixture.json")!!.readText())

    @Test fun everyCorrectionIsPresentAndSearchableInBothDirections() {
        val terms=OnlineDictionary.parseCatalog(document().toString())
        val by=terms.associateBy { it.latin }
        val rows=fixture()
        assertEquals(896,rows.length())
        repeat(rows.length()) { n ->
            val row=rows.getJSONObject(n);val term=by.getValue(row.getString("latin"))
            val language=DictionaryLanguage.from(row.getString("language").uppercase())
            val expected=row.getString("after")
            assertEquals(term.latin,expected,term.translation(language))
            assertTrue(searchDictionary(terms,term.latin,language).contains(term))
            assertTrue(searchDictionary(terms,expected,language,true).contains(term))
        }
    }
    @Test fun sourcedUzbekCanExistWithoutInventedEnglishAndRetainsAuthorRussian() {
        val doc=document();val terms=OnlineDictionary.parseCatalog(doc.toString());val by=terms.associateBy { it.latin }
        val rows=doc.getJSONArray("entries")
        val partial=(0 until rows.length()).map {rows.getJSONObject(it)}.filter {it.optString("translationScope")=="UZ_RU"}
        assertEquals(1655,partial.size)
        partial.forEach { row ->
            val term=by.getValue(row.getString("latin"))
            assertTrue(term.english.isEmpty());assertTrue(term.uzbek.isNotBlank())
            assertEquals(row.getString("userRu"),term.russian)
            assertTrue(searchDictionary(terms,term.uzbek,DictionaryLanguage.UZ,true).contains(term))
            assertFalse(searchDictionary(terms,term.latin,DictionaryLanguage.EN).contains(term))
        }
        assertEquals(8318,searchDictionary(terms,"",DictionaryLanguage.UZ).size)
        assertEquals(6659,searchDictionary(terms,"",DictionaryLanguage.EN).size)
        assertEquals(8074,searchDictionary(terms,"",DictionaryLanguage.RU).size)
    }
    @Test fun reviewMetadataRejectsTamperingMissingEvidenceAndUnknownScopes() {
        for(mode in listOf("value","source","duplicate-id","scope","missing-evidence","expert-claim")) {
            val doc=document();val rows=doc.getJSONArray("entries")
            val reviewed=(0 until rows.length()).map {rows.getJSONObject(it)}.filter {it.optJSONObject("reviewedTranslations")?.has("uz")==true}
            val row=reviewed.first();val item=row.getJSONObject("reviewedTranslations").getJSONObject("uz")
            when(mode) {
                "value" -> row.put("uz","corrupted")
                "source" -> item.put("sourceId","unapproved-translation-service")
                "duplicate-id" -> reviewed[1].getJSONObject("reviewedTranslations").getJSONObject("uz").put("reviewId",item.getString("reviewId"))
                "scope" -> row.put("translationScope","anything")
                "missing-evidence" -> (0 until rows.length()).map {rows.getJSONObject(it)}.first {it.has("assistantReviewedTranslations")}.remove("assistantReviewedTranslations")
                else -> doc.getJSONObject("translationReview").put("expertValidated",true)
            }
            try {OnlineDictionary.parseCatalog(doc.toString());fail("Expected rejection for $mode")} catch(_:IllegalArgumentException) {}
        }
    }
    @Test fun anatomicalMachineTranslationRegressionsStayFixed() {
        val by=OnlineDictionary.parseCatalog(document().toString()).associateBy { it.latin }
        assertEquals("Отводящая мышца",by.getValue("abductor").russian)
        assertEquals("Мышца-разгибатель",by.getValue("extensor").russian)
        assertEquals("Мышца, поднимающая яичко",by.getValue("cremaster").russian)
        assertEquals("Короткая мышца, отводящая большой палец кисти",by.getValue("abductor brevis pollicis").russian)
        assertEquals("Отверстие улитки; геликотрема",by.getValue("helicotrema").russian)
        assertFalse(by.containsKey("corona radiata"))
        assertEquals("Шейное утолщение",by.getValue("intumescentia cervicalis").russian)
        assertEquals("Bosh bronx",by.getValue("bronchus principalis").uzbek)
        assertEquals("Qosh",by.getValue("supercilium").uzbek)
        assertEquals("Jarrohlik",by.getValue("chirurgia").uzbek)
        // Ambiguous or medically misleading extracted glosses were held, not promoted.
        for(latin in listOf("sepsis","scarlatina","enuresis","laparotomia")) {
            val doc=document();val rows=doc.getJSONArray("entries")
            val row=(0 until rows.length()).map {rows.getJSONObject(it)}.single {it.getString("latin")==latin}
            assertFalse(row.optJSONObject("reviewedTranslations")?.has("uz")==true)
        }
    }
}
