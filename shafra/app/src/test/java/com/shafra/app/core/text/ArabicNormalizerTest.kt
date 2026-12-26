package com.shafra.app.core.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArabicNormalizerTest {

    @Test
    fun normalizesHamzasAndLetters() {
        assertEquals("احمد", ArabicNormalizer.normalize("أَحْمَد"))
        assertEquals("ابراهيم", ArabicNormalizer.normalize("إبراهيم"))
        assertEquals("امال", ArabicNormalizer.normalize("آمال"))
        assertEquals("الساعه", ArabicNormalizer.normalize("الساعة"))
        assertEquals("موسي", ArabicNormalizer.normalize("موسى"))
    }

    @Test
    fun stripsTatweelAndExtraSpaces() {
        assertEquals("القمر", ArabicNormalizer.normalize("  الـقـمــــر  "))
    }

    @Test
    fun matchesWithOrWithoutDefiniteArticle() {
        assertTrue(ArabicNormalizer.isMatch("قمر", listOf("القمر")))
        assertTrue(ArabicNormalizer.isMatch("الساعه", listOf("الساعة", "ساعة")))
    }

    @Test
    fun blankInputReturnsFalse() {
        assertFalse(ArabicNormalizer.isMatch("   ", listOf("القمر", "")))
    }
}
