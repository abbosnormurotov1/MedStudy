package com.medstudy.app

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchNormalizationTest {
    @Test fun acceptsUzbekApostropheVariantsAndWhitespace() {
        assertEquals("o'pka", normalizedSearch("  O‘PKA  "))
        assertEquals(normalizedSearch("o‘pka"), normalizedSearch("oʻpka"))
        assertEquals(normalizedSearch("bo’g’im"), normalizedSearch("BO'G'IM"))
    }
}
