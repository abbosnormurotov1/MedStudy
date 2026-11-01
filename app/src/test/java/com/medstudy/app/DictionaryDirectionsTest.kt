package com.medstudy.app

import org.junit.Assert.*
import org.junit.Test

class DictionaryDirectionsTest {
    private val entries=listOf(
        OnlineTerm("Ren","kidney","buyrak",1,"почка"),
        OnlineTerm("Columna vertebralis","vertebral column","umurtqa pog‘onasi",2,"позвоночный столб"),
        OnlineTerm("Hepar","liver","jigar",3,"печень"))
    @Test fun eachLanguageSupportsBothDirectionsWithoutSearchingOtherLanguages() {
        DictionaryLanguage.entries.forEach { language ->
            assertEquals("Ren",searchDictionary(entries,"REN",language,false).single().latin)
            assertEquals("Ren",searchDictionary(entries,entries.first().translation(language),language,true).single().latin)
        }
        assertTrue(searchDictionary(entries,"kidney",DictionaryLanguage.UZ,false).isEmpty())
        assertTrue(searchDictionary(entries,"buyrak",DictionaryLanguage.RU,true).isEmpty())
        assertTrue(searchDictionary(entries,"почка",DictionaryLanguage.EN,true).isEmpty())
    }
    @Test fun phrasesNormalizeSpacingApostrophesAndRussianYo() {
        assertEquals("Columna vertebralis",searchDictionary(entries," UMURTQA  POG'ONASI ",DictionaryLanguage.UZ,true).single().latin)
        assertEquals("Hepar",searchDictionary(entries,"ПЕЧЕНЬ",DictionaryLanguage.RU,true).single().latin)
        assertEquals(dictionaryQuery("нёбо"),dictionaryQuery("небо"))
    }
}
