package com.sajidalam.cboard

import com.sajidalam.cboard.engine.WordEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WordEngineTest {

    @Test
    fun suggestsPrefixWithCasePreservation() {
        val engine = WordEngine()
        val lower = engine.suggest("col")
        assertTrue(lower.any { it.equals("coloros", ignoreCase = true) })

        val cap = engine.suggest("Col")
        assertTrue(cap.first().first().isUpperCase())
    }

    @Test
    fun respectsIncognitoModeForLearning() {
        val engine = WordEngine()
        engine.learnWord("sajidcustom", incognito = true)
        assertTrue(engine.suggest("sajidcu").isEmpty())

        engine.learnWord("sajidcustom", incognito = false)
        assertEquals("sajidcustom", engine.suggest("sajidcu").first())
    }

    @Test
    fun fuzzyAutocorrectAndGlideDecode() {
        val engine = WordEngine()
        val typo = engine.suggest("helo")
        assertTrue(typo.contains("hello"))

        val glide = engine.decodeGlide("hheerrllooo")
        assertEquals("hello", glide)
    }

    @Test
    fun autocorrectAndDictionarySync() {
        val engine = WordEngine()
        assertEquals("hello", engine.autoCorrectCandidate("helo"))
        assertEquals("Hello", engine.autoCorrectCandidate("Helo"))
        engine.syncDictionary(mapOf("coloroslab" to 5))
        assertEquals("coloroslab", engine.suggest("colorosl").first())
        engine.clearUserDictionary()
        assertTrue(engine.suggest("colorosl").none { it.equals("coloroslab", ignoreCase = true) })
    }
}
