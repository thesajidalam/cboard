package com.sajidalam.cboard.engine

import kotlin.math.abs

/**
 * Lightweight, privacy-first word suggestion, autocorrect, next-word prediction,
 * and glide-path resolver with zero network access.
 * Includes common English + everyday Indian/Hinglish conversational words.
 */
class WordEngine(
    private val userDictionary: MutableMap<String, Int> = HashMap()
) {

    fun syncDictionary(entries: Map<String, Int>) {
        userDictionary.clear()
        userDictionary.putAll(entries)
    }

    fun clearUserDictionary() {
        userDictionary.clear()
    }

    fun learnWord(word: String, incognito: Boolean) {
        if (incognito) return
        val clean = word.trim().lowercase()
        if (clean.length < 2 || clean.length > 32) return
        if (!clean.all { it.isLetter() || it == '\'' }) return
        userDictionary[clean] = (userDictionary[clean] ?: 0) + 1
    }

    /** Returns an autocorrect replacement only when typed word is unknown and has a strong edit-distance-1 match. */
    fun autoCorrectCandidate(typed: String): String? {
        val raw = typed.trim()
        if (raw.length < 3 || raw.length > 20) return null
        val lower = raw.lowercase()
        if (userDictionary.containsKey(lower) || BASE_WORDS.contains(lower)) return null
        val hit = BASE_WORDS.firstOrNull { abs(it.length - lower.length) <= 1 && isEditDistanceOne(lower, it) }
            ?: return null
        return matchCase(hit, raw.first().isUpperCase(), raw.length > 1 && raw.all { it.isUpperCase() })
    }

    /** Returns up to [limit] ranked suggestions for the current word prefix. */
    fun suggest(prefix: String, previousWord: String = "", limit: Int = 3): List<String> {
        val raw = prefix.trim()
        if (raw.isEmpty()) {
            val next = NEXT_WORDS[previousWord.lowercase()] ?: DEFAULT_STARTERS
            return next.take(limit)
        }

        val lower = raw.lowercase()
        val isCapitalized = raw.first().isUpperCase()
        val isAllCaps = raw.length > 1 && raw.all { it.isUpperCase() }

        val ranked = LinkedHashMap<String, Int>()

        // 1. Exact prefix matches from user dictionary first (personalized)
        userDictionary.entries
            .filter { it.key.startsWith(lower) }
            .sortedByDescending { it.value }
            .forEach { ranked[it.key] = 1000 + it.value * 10 }

        // 2. Prefix matches from built-in frequency lexicon
        for ((index, word) in BASE_WORDS.withIndex()) {
            if (word.startsWith(lower)) {
                val baseScore = 900 - index
                ranked.putIfAbsent(word, baseScore)
            }
        }

        // 3. Edit-distance 1 fuzzy autocorrect candidates if few prefix matches
        if (ranked.size < limit && lower.length >= 3) {
            for ((index, word) in BASE_WORDS.withIndex()) {
                if (ranked.containsKey(word)) continue
                if (abs(word.length - lower.length) > 1) continue
                if (isEditDistanceOne(lower, word)) {
                    ranked[word] = 500 - index
                }
            }
        }

        return ranked.entries
            .sortedByDescending { it.value }
            .map { matchCase(it.key, isCapitalized, isAllCaps) }
            .distinct()
            .take(limit)
    }

    /**
     * Resolves a simplified glide-typing sequence of visited keys (e.g. "hheellloo")
     * against the built-in + user dictionary.
     */
    fun decodeGlide(visitedLetters: String): String? {
        val collapsed = collapseRuns(visitedLetters.lowercase().filter { it.isLetter() })
        if (collapsed.length < 2) return null
        val start = collapsed.first()
        val end = collapsed.last()

        val candidates = (userDictionary.keys + BASE_WORDS)
            .filter { it.length >= 2 && it.first() == start && it.last() == end }

        var bestWord: String? = null
        var bestScore = -1
        for (word in candidates) {
            val score = subsequenceMatchScore(word, collapsed)
            if (score > bestScore) {
                bestScore = score
                bestWord = word
            }
        }
        return bestWord
    }

    private fun collapseRuns(s: String): String {
        val sb = StringBuilder()
        var prev = '\u0000'
        for (c in s) {
            if (c != prev) {
                sb.append(c)
                prev = c
            }
        }
        return sb.toString()
    }

    private fun subsequenceMatchScore(word: String, path: String): Int {
        var pi = 0
        var matched = 0
        for (wc in word) {
            var found = false
            for (j in pi until path.length) {
                if (path[j] == wc) {
                    matched++
                    pi = j + 1
                    found = true
                    break
                }
            }
            if (!found && matched == 0) return -1
        }
        if (matched < (word.length * 0.65).toInt()) return -1
        return matched * 10 - abs(word.length - path.length)
    }

    private fun matchCase(word: String, capitalized: Boolean, allCaps: Boolean): String = when {
        allCaps -> word.uppercase()
        capitalized -> word.replaceFirstChar { it.uppercaseChar() }
        else -> word
    }

    private fun isEditDistanceOne(a: String, b: String): Boolean {
        if (abs(a.length - b.length) > 1) return false
        var i = 0
        var j = 0
        var edits = 0
        while (i < a.length && j < b.length) {
            if (a[i] == b[j]) {
                i++
                j++
            } else {
                edits++
                if (edits > 1) return false
                if (a.length > b.length) i++
                else if (b.length > a.length) j++
                else {
                    i++
                    j++
                }
            }
        }
        if (i < a.length || j < b.length) edits++
        return edits == 1
    }

    companion object {
        private val DEFAULT_STARTERS = listOf("I", "The", "Hey")

        private val NEXT_WORDS = mapOf(
            "i" to listOf("am", "will", "have"),
            "hey" to listOf("there", "bro", "how"),
            "hi" to listOf("there", "everyone", "how"),
            "hello" to listOf("world", "there", "everyone"),
            "thank" to listOf("you", "so", "god"),
            "thanks" to listOf("a", "for", "bro"),
            "how" to listOf("are", "is", "to"),
            "what" to listOf("is", "are", "about"),
            "good" to listOf("morning", "night", "work"),
            "see" to listOf("you", "ya", "later"),
            "let" to listOf("me", "us", "it"),
            "on" to listOf("my", "the", "time"),
            "happy" to listOf("to", "birthday", "new")
        )

        private val BASE_WORDS = listOf(
            "the", "be", "to", "of", "and", "a", "in", "that", "have", "it",
            "for", "not", "on", "with", "he", "as", "you", "do", "at", "this",
            "but", "his", "by", "from", "they", "we", "say", "her", "she", "or",
            "an", "will", "my", "one", "all", "would", "there", "their", "what", "so",
            "up", "out", "if", "about", "who", "get", "which", "go", "me", "when",
            "make", "can", "like", "time", "no", "just", "him", "know", "take", "people",
            "into", "year", "your", "good", "some", "could", "them", "see", "other", "than",
            "then", "now", "look", "only", "come", "its", "over", "think", "also", "back",
            "after", "use", "two", "how", "our", "work", "first", "well", "way", "even",
            "new", "want", "because", "any", "these", "give", "day", "most", "us", "hello",
            "hey", "hi", "thanks", "thank", "please", "sorry", "awesome", "beautiful", "great", "amazing",
            "happy", "morning", "night", "afternoon", "evening", "today", "tomorrow", "yesterday", "always", "never",
            "really", "maybe", "probably", "definitely", "actually", "literally", "already", "together", "between", "through",
            "cboard", "coloros", "keyboard", "clipboard", "calculator", "theme", "glass", "luminous", "android", "github",
            "telegram", "linkedin", "project", "build", "release", "secure", "privacy", "update", "version", "feature",
            "message", "phone", "number", "address", "email", "meeting", "schedule", "friend", "family", "brother",
            "bro", "bhai", "yaar", "accha", "theek", "hai", "nahi", "haan", "kya", "kaise",
            "chalo", "milte", "kal", "aaj", "bahut", "mast", "shukriya", "namaste", "salam", "inshallah",
            "send", "share", "copy", "paste", "edit", "delete", "clear", "save", "done", "ready",
            "working", "testing", "running", "building", "checking", "looking", "feeling", "going", "coming", "making",
            "taking", "getting", "having", "doing", "saying", "trying", "using", "finding", "calling", "asking",
            "code", "coding", "developer", "design", "visual", "smooth", "stable", "fast", "clean", "modern",
            "light", "dark", "mode", "settings", "custom", "unlimited", "history", "search", "pin", "unpin",
            "where", "while", "should", "before", "little", "right", "still", "never", "world", "house",
            "water", "money", "power", "music", "video", "photo", "camera", "screen", "sound", "touch",
            "quick", "smart", "super", "ultra", "best", "next", "last", "more", "less", "very",
            "much", "many", "every", "never", "here", "home", "life", "love", "care", "hope",
            "dream", "peace", "smile", "laugh", "focus", "learn", "write", "read", "talk", "listen",
            "start", "stop", "open", "close", "check", "watch", "wait", "later", "soon", "again"
        )
    }
}
