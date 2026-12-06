package com.lexiflow.ui

/** Route names. Database ids can contain any character, so they are hex-encoded inside routes. */
object Routes {
    const val HOME = "home"
    const val LESSONS = "lessons"
    const val VOCABULARY = "vocabulary"
    const val PHRASES = "phrases"
    const val REVIEW = "review"
    const val QUIZZES = "quizzes"
    const val PROGRESS = "progress"
    // Not main sections: reached through Settings.
    const val SETTINGS = "settings"
    const val IMPORT = "import"
    const val BACKUP = "backup"
    const val LESSON = "lesson/{id}"
    const val ITEM = "item/{id}"

    /** The seven main navigation sections, in display order. Settings, Import and Backup are deliberately NOT here. */
    val MAIN = listOf(HOME, LESSONS, VOCABULARY, PHRASES, REVIEW, QUIZZES, PROGRESS)

    fun lesson(id: String) = "lesson/" + enc(id)
    fun item(id: String) = "item/" + enc(id)

    fun enc(s: String): String = s.toByteArray(Charsets.UTF_8).joinToString("") { "%02x".format(it) }
    fun dec(h: String): String {
        if (h.length % 2 != 0) return ""
        return try {
            ByteArray(h.length / 2) { h.substring(it * 2, it * 2 + 2).toInt(16).toByte() }.toString(Charsets.UTF_8)
        } catch (e: NumberFormatException) { "" }
    }
}
