package com.sajidalam.cboard.ime

/**
 * Key definitions and keyboard layout matrices for CBoard.
 * Supports QWERTY, AZERTY, QWERTZ, optional number row, Symbols 1, Symbols 2, and Numpad.
 */
object KeyboardLayouts {

    const val CODE_SHIFT = -1
    const val CODE_BACKSPACE = -2
    const val CODE_SYMBOLS_1 = -3
    const val CODE_SYMBOLS_2 = -4
    const val CODE_ALPHA = -5
    const val CODE_ENTER = -6
    const val CODE_SPACE = -7
    const val CODE_EMOJI = -8
    const val CODE_GLOBE = -9

    enum class Mode { ALPHA, SYMBOLS_1, SYMBOLS_2, NUMPAD }

    data class KeyDef(
        val label: String,
        val code: Int,
        val weight: Float = 1f,
        val isFunction: Boolean = false,
        val isEnter: Boolean = false,
        val hint: String? = null,
        val alts: List<String> = emptyList()
    )

    private val ALT_MAP = mapOf(
        "a" to listOf("à","á","â","ã","ä","å","æ","ā"),
        "c" to listOf("ç","ć","č"),
        "e" to listOf("è","é","ê","ë","ē","ė","ę"),
        "i" to listOf("ì","í","î","ï","ī"),
        "n" to listOf("ñ","ń"),
        "o" to listOf("ò","ó","ô","õ","ö","ø","ō","œ"),
        "s" to listOf("ß","ś","š"),
        "u" to listOf("ù","ú","û","ü","ū"),
        "y" to listOf("ÿ","¥"),
        "z" to listOf("ž","ź","ż"),
        "0" to listOf("°","∅"),
        "1" to listOf("¹","½","⅓","¼"),
        "2" to listOf("²","⅔"),
        "3" to listOf("³","¾"),
        "$" to listOf("₹","€","£","¥","¢","₿"),
        "." to listOf(",","?","!","…",":",";"),
        "?" to listOf("¿"),
        "!" to listOf("¡"),
        "-" to listOf("—","–","_","•"),
        "+" to listOf("±","×","÷")
    )

    private val NUMBER_ROW_HINTS = listOf("1","2","3","4","5","6","7","8","9","0")

    fun buildRows(
        mode: Mode,
        layoutType: String,
        showNumberRow: Boolean,
        enterLabel: String
    ): List<List<KeyDef>> = when (mode) {
        Mode.ALPHA -> buildAlphaRows(layoutType, showNumberRow, enterLabel)
        Mode.SYMBOLS_1 -> buildSymbols1(enterLabel)
        Mode.SYMBOLS_2 -> buildSymbols2(enterLabel)
        Mode.NUMPAD -> buildNumpad(enterLabel)
    }

    private fun buildAlphaRows(
        layoutType: String,
        showNumberRow: Boolean,
        enterLabel: String
    ): List<List<KeyDef>> {
        val rows = ArrayList<List<KeyDef>>()
        if (showNumberRow) {
            rows.add((listOf("1","2","3","4","5","6","7","8","9","0")).map { d ->
                KeyDef(d, d[0].code, alts = ALT_MAP[d] ?: emptyList())
            })
        }

        val (r1, r2, r3) = when (layoutType) {
            "azerty" -> Triple("azertyuiop", "qsdfghjklm", "wxcvbn")
            "qwertz" -> Triple("qwertzuiop", "asdfghjkl", "yxcvbnm")
            else -> Triple("qwertyuiop", "asdfghjkl", "zxcvbnm")
        }

        rows.add(r1.mapIndexed { idx, ch ->
            val s = ch.toString()
            val hint = if (!showNumberRow && idx < NUMBER_ROW_HINTS.size) NUMBER_ROW_HINTS[idx] else null
            val alts = buildList {
                if (hint != null) add(hint)
                addAll(ALT_MAP[s] ?: emptyList())
            }
            KeyDef(s, ch.code, hint = hint, alts = alts)
        })

        rows.add(r2.map { ch ->
            val s = ch.toString()
            KeyDef(s, ch.code, alts = ALT_MAP[s] ?: emptyList())
        })

        val row3 = ArrayList<KeyDef>()
        row3.add(KeyDef("⇧", CODE_SHIFT, weight = 1.45f, isFunction = true))
        r3.forEach { ch ->
            val s = ch.toString()
            row3.add(KeyDef(s, ch.code, alts = ALT_MAP[s] ?: emptyList()))
        }
        row3.add(KeyDef("⌫", CODE_BACKSPACE, weight = 1.45f, isFunction = true))
        rows.add(row3)

        rows.add(
            listOf(
                KeyDef("?123", CODE_SYMBOLS_1, weight = 1.45f, isFunction = true),
                KeyDef(",", ','.code, weight = 1.0f, alts = listOf(";", ":", "₹")),
                KeyDef("☺", CODE_EMOJI, weight = 1.0f, isFunction = true),
                KeyDef("CBoard", CODE_SPACE, weight = 4.2f),
                KeyDef(".", '.'.code, weight = 1.0f, alts = ALT_MAP["."] ?: emptyList()),
                KeyDef(enterLabel, CODE_ENTER, weight = 1.55f, isEnter = true)
            )
        )
        return rows
    }

    private fun buildSymbols1(enterLabel: String): List<List<KeyDef>> = listOf(
        listOf("1","2","3","4","5","6","7","8","9","0").map {
            KeyDef(it, it[0].code, alts = ALT_MAP[it] ?: emptyList())
        },
        listOf("@","#","₹","_","&","-","+","(",")","/").map {
            KeyDef(it, it[0].code, alts = if (it == "₹") listOf("$","€","£","¥","₿") else ALT_MAP[it] ?: emptyList())
        },
        buildList {
            add(KeyDef("=\\<", CODE_SYMBOLS_2, weight = 1.45f, isFunction = true))
            listOf("*","\"","'",":",";","!","?").forEach {
                add(KeyDef(it, it[0].code, alts = ALT_MAP[it] ?: emptyList()))
            }
            add(KeyDef("⌫", CODE_BACKSPACE, weight = 1.45f, isFunction = true))
        },
        listOf(
            KeyDef("ABC", CODE_ALPHA, weight = 1.45f, isFunction = true),
            KeyDef(",", ','.code, weight = 1.0f),
            KeyDef("$", '$'.code, weight = 1.0f, isFunction = true, alts = ALT_MAP["$"] ?: emptyList()),
            KeyDef("Space", CODE_SPACE, weight = 4.2f),
            KeyDef(".", '.'.code, weight = 1.0f),
            KeyDef(enterLabel, CODE_ENTER, weight = 1.55f, isEnter = true)
        )
    )

    private fun buildSymbols2(enterLabel: String): List<List<KeyDef>> = listOf(
        listOf("~","`","|","•","√","π","÷","×","§","Δ").map { KeyDef(it, it[0].code) },
        listOf("£","¢","€","¥","^","°","=","{","}","\\").map { KeyDef(it, it[0].code) },
        buildList {
            add(KeyDef("?123", CODE_SYMBOLS_1, weight = 1.45f, isFunction = true))
            listOf("%","©","®","™","✓","[","]").forEach { add(KeyDef(it, it[0].code)) }
            add(KeyDef("⌫", CODE_BACKSPACE, weight = 1.45f, isFunction = true))
        },
        listOf(
            KeyDef("ABC", CODE_ALPHA, weight = 1.45f, isFunction = true),
            KeyDef("<", '<'.code, weight = 1.0f),
            KeyDef(">", '>'.code, weight = 1.0f, isFunction = true),
            KeyDef("Space", CODE_SPACE, weight = 4.2f),
            KeyDef("…", '…'.code, weight = 1.0f),
            KeyDef(enterLabel, CODE_ENTER, weight = 1.55f, isEnter = true)
        )
    )

    private fun buildNumpad(enterLabel: String): List<List<KeyDef>> = listOf(
        listOf("1","2","3","-").map { KeyDef(it, it[0].code, isFunction = it == "-") },
        listOf("4","5","6"," ").map {
            if (it == " ") KeyDef("␣", CODE_SPACE, isFunction = true)
            else KeyDef(it, it[0].code)
        },
        listOf("7","8","9","⌫").map {
            if (it == "⌫") KeyDef("⌫", CODE_BACKSPACE, isFunction = true)
            else KeyDef(it, it[0].code)
        },
        listOf(
            KeyDef("ABC", CODE_ALPHA, isFunction = true),
            KeyDef("0", '0'.code),
            KeyDef(".", '.'.code),
            KeyDef(enterLabel, CODE_ENTER, isEnter = true)
        )
    )
}
