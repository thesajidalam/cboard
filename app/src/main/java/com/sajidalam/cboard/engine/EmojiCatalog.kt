package com.sajidalam.cboard.engine

/**
 * Unicode Emoji & Kaomoji catalog with keyword search index for CBoard.
 */
object EmojiCatalog {

    data class Category(val id: String, val label: String, val items: List<String>)

    val categories: List<Category> = listOf(
        Category(
            "smileys", "Smileys",
            listOf(
                "😀","😃","😄","😁","😆","😅","🤣","😂","🙂","🙃","🫠","😉","😊","😇","🥰","😍",
                "🤩","😘","😗","😚","😙","😋","😛","😜","🤪","😝","🤑","🤗","🤭","🤫","🤔","🫡",
                "🤐","🤨","😐","😑","😶","😏","😒","🙄","😬","😌","😔","😪","🤤","😴","😷","🤒",
                "🤕","🤢","🤮","🤧","🥵","🥶","🥴","😵","🤯","🤠","🥳","🥸","😎","🤓","🧐","😕",
                "🫤","😟","🙁","😮","😯","😲","😳","🥺","🥹","😦","😧","😨","😰","😥","😢","😭",
                "😱","😖","😣","😞","😓","😩","😫","🥱","😤","😡","😠","🤬","😈","👿","💀","☠️"
            )
        ),
        Category(
            "gestures", "Gestures",
            listOf(
                "👍","👎","👌","🤌","🤏","✌️","🤞","🫰","🤟","🤘","🤙","👈","👉","👆","👇","☝️",
                "✋","🤚","🖐️","🖖","👋","🤝","👏","🙌","🫶","👐","🤲","🙏","✍️","💅","💪","🦾",
                "👀","🧠","🫀","🫂","🧑‍💻","🫡"
            )
        ),
        Category(
            "hearts", "Hearts",
            listOf(
                "❤️","🧡","💛","💚","💙","🩵","💜","🖤","🩶","🤍","🤎","💔","❤️‍🔥","❣️","💕","💞",
                "💓","💗","💖","💘","💝","💟","💯","✨","🔥","⭐","🌟","💫","⚡","💎","🎉","🎊"
            )
        ),
        Category(
            "tech", "Objects",
            listOf(
                "📱","💻","⌨️","🖥️","🖱️","🔋","🔌","💡","🔦","🔒","🔓","🛡️","🔑","⚙️","🧰","🔧",
                "🧮","📋","📌","📎","📝","✏️","📂","📁","🚀","🛰️","🌐","📡","🎯","🏆","🥇","🎵",
                "🎧","📷","🎬","🕹️","⌚","💰","💳","📧"
            )
        ),
        Category(
            "nature", "Nature",
            listOf(
                "🌿","🍃","🍀","🌱","🌲","🌴","🌵","🌸","🌺","🌻","🌹","🌷","🌙","☀️","🌤️","⛅",
                "🌧️","⛈️","🌈","❄️","🌊","💧","🦋","🐾","🐱","🐶","🦁","🐯","🦅","🐬","☕","🍵",
                "🍕","🍔","🍟","🍜","🍩","🎂"
            )
        ),
        Category(
            "symbols", "Symbols",
            listOf(
                "✅","☑️","✔️","❌","❎","➕","➖","✖️","➗","♾️","‼️","⁉️","❓","❔","❗","⚠️",
                "♻️","🔔","🔕","💬","💭","🕒","📅","📍","➡️","⬅️","⬆️","⬇️","↗️","↘️","🔄","™️"
            )
        ),
        Category(
            "kaomoji", "Kaomoji",
            listOf(
                "(◕‿◕)","(╯°□°)╯︵ ┻━┻","¯\\_(ツ)_/¯","(づ｡◕‿‿◕｡)づ","( •_•)>⌐■-■","(⌐■_■)",
                "(つ✧ω✧)つ","(｡♥‿♥｡)","(¬‿¬)","(ಥ﹏ಥ)","(ง'̀-'́)ง","(°o°)","(☞ﾟヮﾟ)☞","♡(ŐωŐ人)",
                "✧*｡٩(ˊᗜˋ*)و✧*｡","( ´ ▽ ` )ﾉ","(￣▽￣*)ゞ","(._.)"
            )
        )
    )

    private val KEYWORDS: Map<String, List<String>> = mapOf(
        "smile" to listOf("😀","😃","😄","😁","😊","🙂","🥰"),
        "happy" to listOf("😀","😄","🥳","😊","✨","🎉"),
        "laugh" to listOf("😂","🤣","😆","😅"),
        "love" to listOf("❤️","😍","🥰","💖","💕","🫶","😘"),
        "heart" to listOf("❤️","💙","💚","💜","🖤","🤍","💖","🩵"),
        "fire" to listOf("🔥","⚡","💥","💯"),
        "lit" to listOf("🔥","💯","⚡","🚀"),
        "cool" to listOf("😎","🔥","👌","✨"),
        "ok" to listOf("👌","👍","✅","💯"),
        "yes" to listOf("👍","✅","✔️","🙏"),
        "no" to listOf("👎","❌","🚫"),
        "thanks" to listOf("🙏","❤️","😊","🤝"),
        "thank" to listOf("🙏","❤️","😊","🤝"),
        "clap" to listOf("👏","🙌","🎉"),
        "cry" to listOf("😢","😭","🥺","🥹"),
        "sad" to listOf("😔","😢","😭","💔"),
        "angry" to listOf("😠","😡","😤","🤬"),
        "think" to listOf("🤔","🧐","💭"),
        "party" to listOf("🥳","🎉","🎊","✨"),
        "star" to listOf("⭐","🌟","✨","💫"),
        "phone" to listOf("📱","📞","💬"),
        "code" to listOf("💻","⌨️","🧑‍💻","🚀"),
        "lock" to listOf("🔒","🛡️","🔑"),
        "money" to listOf("💰","💳","🤑"),
        "food" to listOf("🍕","🍔","🍟","🍜","☕"),
        "coffee" to listOf("☕","🍵"),
        "moon" to listOf("🌙","⭐","✨"),
        "sun" to listOf("☀️","🌤️","🌈"),
        "check" to listOf("✅","✔️","☑️"),
        "calc" to listOf("🧮","➕","➖","✖️","➗"),
        "clip" to listOf("📋","📌","📎")
    )

    fun suggestForWord(word: String): List<String> {
        val key = word.trim().lowercase()
        if (key.length < 2) return emptyList()
        return KEYWORDS[key] ?: emptyList()
    }

    fun search(query: String): List<String> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return categories.first().items
        val hits = LinkedHashSet<String>()
        for ((kw, emojis) in KEYWORDS) {
            if (kw.contains(q) || q.contains(kw)) hits.addAll(emojis)
        }
        return hits.toList()
    }
}
