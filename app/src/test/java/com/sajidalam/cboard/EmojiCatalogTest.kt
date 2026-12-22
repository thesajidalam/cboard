package com.sajidalam.cboard

import com.sajidalam.cboard.engine.EmojiCatalog
import org.junit.Assert.assertTrue
import org.junit.Test

class EmojiCatalogTest {

    @Test
    fun suggestsMatchingEmojisForCommonWords() {
        assertTrue(EmojiCatalog.suggestForWord("fire").contains("🔥"))
        assertTrue(EmojiCatalog.suggestForWord("thanks").contains("🙏"))
        assertTrue(EmojiCatalog.suggestForWord("a").isEmpty())
    }

    @Test
    fun searchesEmojiKeywords() {
        val hits = EmojiCatalog.search("heart")
        assertTrue(hits.contains("❤️"))
    }
}
